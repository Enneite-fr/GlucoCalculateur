package com.example.glucocalculateur.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.AppDatabase
import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.FoodNames
import com.example.glucocalculateur.data.SaveFoodResult
import com.example.glucocalculateur.data.GlucoRepository
import com.example.glucocalculateur.data.MealItemDraft
import com.example.glucocalculateur.data.MealWithItems
import com.example.glucocalculateur.data.RecipeComponentDraft
import com.example.glucocalculateur.data.RecipeWithComponents
import com.example.glucocalculateur.data.backup.AutoBackup
import com.example.glucocalculateur.data.backup.AutoBackupState
import com.example.glucocalculateur.data.backup.AvailableBackup
import com.example.glucocalculateur.data.backup.BackupError
import com.example.glucocalculateur.data.backup.BackupFrequency
import com.example.glucocalculateur.data.io.CsvCodec
import com.example.glucocalculateur.data.io.FileDates
import com.example.glucocalculateur.data.io.ImportReport
import com.example.glucocalculateur.data.io.JsonBackupCodec
import com.example.glucocalculateur.data.io.RecipeRow
import com.example.glucocalculateur.data.io.TextDecoding
import com.example.glucocalculateur.photo.PlateItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class ThemeMode {
    LIGHT, DARK, AUTO
}

/** Événements ponctuels à afficher (Snackbar). */
sealed interface UiEvent {
    data class ImportFinished(val report: ImportReport) : UiEvent
    data class ExportFinished(val itemCount: Int) : UiEvent
    data class OperationFailed(val operation: FileOperation, val detail: String?) : UiEvent
    /** Sauvegarde demandée dans les paramètres : [error] est nul si elle est à jour. */
    data class BackupFinished(val error: BackupError?) : UiEvent
    /** Au démarrage : la dernière sauvegarde automatique a échoué. */
    data object AutoBackupFailing : UiEvent
    data class MealDeleted(val meal: MealWithItems) : UiEvent
}

enum class FileOperation { IMPORT, EXPORT }

class GlucoCalculateurViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GlucoRepository(AppDatabase.getDatabase(application))
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    // --- Préférences ---

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "") }.getOrDefault(ThemeMode.AUTO)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString("theme_mode", mode.name) }
        _themeMode.value = mode
    }

    // --- Données ---

    val allFood: StateFlow<List<FoodEntity>> = repository.foods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecipes: StateFlow<List<RecipeWithComponents>> = repository.recipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMeals: StateFlow<List<MealWithItems>> = repository.meals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Crée (`id == null`) ou modifie un aliment. */
    fun saveFood(id: Long?, name: String, carbsPer100g: Double) {
        viewModelScope.launch { repository.saveFood(id, name, carbsPer100g) }
    }

    /** Comme [saveFood], pour utiliser aussitôt l'aliment ; si le nom est déjà pris, renvoie l'aliment qui le porte. */
    suspend fun saveFoodNow(id: Long?, name: String, carbsPer100g: Double): FoodEntity =
        when (val result = repository.saveFood(id, name, carbsPer100g)) {
            is SaveFoodResult.Saved -> FoodEntity(result.id, FoodNames.clean(name), carbsPer100g)
            is SaveFoodResult.NameTaken -> result.existing
        }

    fun deleteFood(foodId: Long) {
        viewModelScope.launch { repository.deleteFood(foodId) }
    }

    suspend fun countRecipesUsingFood(foodId: Long): Int = repository.countRecipesUsingFood(foodId)

    fun saveRecipe(id: Long?, name: String, components: List<RecipeComponentDraft>) {
        viewModelScope.launch { repository.saveRecipe(id, name, components) }
    }

    fun deleteRecipe(recipeId: Long) {
        viewModelScope.launch { repository.deleteRecipe(recipeId) }
    }

    suspend fun countMealsUsingRecipe(recipeId: Long): Int = repository.countMealsUsingRecipe(recipeId)

    fun saveMeal(id: Long?, name: String, timestamp: Long, items: List<MealItemDraft>) {
        viewModelScope.launch { repository.saveMeal(id, name, timestamp, items) }
    }

    suspend fun preparePlate(items: List<PlateItem>, recipeName: String?): List<MealItemDraft> =
        repository.preparePlate(items, recipeName)

    fun deleteMeal(mealId: Long) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)?.let { _events.send(UiEvent.MealDeleted(it)) }
        }
    }

    fun restoreMeal(meal: MealWithItems) {
        viewModelScope.launch { runCatching { repository.restoreMeal(meal) } }
    }

    // --- Import / export ---

    fun exportFoodsCsv(uri: Uri) = export(uri) {
        val foods = repository.exportBackup().foods
        val header = listOf(string(R.string.csv_header_food), string(R.string.csv_header_carbs))
        CsvCodec.writeFoods(foods, header, decimalSeparator()) to foods.size
    }

    fun exportRecipesCsv(uri: Uri) = export(uri) {
        val recipes = repository.exportBackup().recipes
        val rows = recipes.flatMap { recipe ->
            recipe.components.map { RecipeRow(recipe.name, it.foodName, it.weightGrams) }
        }
        val header = listOf(
            string(R.string.csv_header_recipe),
            string(R.string.csv_header_ingredient),
            string(R.string.csv_header_weight)
        )
        CsvCodec.writeRecipes(rows, header, decimalSeparator()) to recipes.size
    }

    fun exportMealsCsv(uri: Uri) = export(uri) {
        val meals = repository.exportBackup().meals
        val header = listOf(
            string(R.string.csv_header_date),
            string(R.string.csv_header_time),
            string(R.string.csv_header_meal),
            string(R.string.csv_header_item),
            string(R.string.csv_header_weight),
            string(R.string.csv_header_carbs),
            string(R.string.csv_header_item_carbs)
        )
        CsvCodec.writeMeals(meals, header, decimalSeparator()) to meals.size
    }

    fun exportBackup(uri: Uri) = export(uri) {
        val backup = repository.exportBackup()
        JsonBackupCodec.encode(backup) to (backup.foods.size + backup.recipes.size + backup.meals.size)
    }

    fun importFoodsCsv(uri: Uri) = import(uri) { text ->
        val parsed = CsvCodec.parseFoods(text)
        repository.importFoods(parsed.rows).let { it.copy(issues = parsed.issues + it.issues) }
    }

    fun importRecipesCsv(uri: Uri) = import(uri) { text ->
        val parsed = CsvCodec.parseRecipes(text)
        repository.importRecipes(parsed.rows).let { it.copy(issues = parsed.issues + it.issues) }
    }

    fun importMealsCsv(uri: Uri) = import(uri) { text ->
        val parsed = CsvCodec.parseMeals(text, FileDates.isMonthFirst(appLocale()))
        repository.importMeals(parsed.rows).let { it.copy(issues = parsed.issues + it.issues) }
    }

    fun importBackup(uri: Uri) = import(uri) { text ->
        val decoded = JsonBackupCodec.decode(text)
        repository.importBackup(decoded.backup).let { it.copy(issues = decoded.issues + it.issues) }
    }

    // --- Sauvegarde automatique ---

    private val backup = AutoBackup(application)
    val autoBackup: StateFlow<AutoBackupState> = backup.state

    private val _backupRunning = MutableStateFlow(false)
    val backupRunning: StateFlow<Boolean> = _backupRunning.asStateFlow()

    init {
        if (autoBackup.value.enabled && autoBackup.value.error != null) _events.trySend(UiEvent.AutoBackupFailing)
    }

    fun chooseBackupFolder(uri: Uri) = runBackup { backup.chooseFolder(uri) }

    fun setAutoBackupEnabled(enabled: Boolean) {
        backup.setEnabled(enabled)
        if (enabled) backupNow()
    }

    fun setBackupFrequency(frequency: BackupFrequency) = backup.setFrequency(frequency)

    fun backupNow() = runBackup {}

    /** Sauvegardes du dossier ; s'il est inaccessible, la liste est vide et l'erreur est affichée. */
    suspend fun availableBackups(): List<AvailableBackup> =
        backup.available() ?: emptyList<AvailableBackup>().also {
            _events.trySend(UiEvent.BackupFinished(BackupError.FOLDER_UNAVAILABLE))
        }

    private fun runBackup(prepare: suspend () -> Unit) {
        viewModelScope.launch {
            _backupRunning.value = true
            // La préparation échoue si le dossier choisi n'accorde pas d'autorisation durable.
            val error = runCatching { prepare() }.fold(
                onSuccess = { backup.run() },
                onFailure = { BackupError.FOLDER_UNAVAILABLE }
            )
            _backupRunning.value = false
            _events.send(UiEvent.BackupFinished(error))
        }
    }

    private fun export(uri: Uri, build: suspend () -> Pair<String, Int>) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val (text, count) = build()
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: error("Flux d'écriture indisponible")
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    count
                }
            }
            _events.send(
                result.fold(
                    onSuccess = { UiEvent.ExportFinished(it) },
                    onFailure = { UiEvent.OperationFailed(FileOperation.EXPORT, it.message) }
                )
            )
        }
    }

    private fun import(uri: Uri, apply: suspend (String) -> ImportReport) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: error("Flux de lecture indisponible")
                    apply(TextDecoding.decode(bytes))
                }
            }
            _events.send(
                result.fold(
                    onSuccess = { UiEvent.ImportFinished(it) },
                    onFailure = { UiEvent.OperationFailed(FileOperation.IMPORT, it.message) }
                )
            )
        }
    }

    /** Avant Android 13, le contexte de l'application garde la langue du téléphone et non celle choisie dans l'app. */
    private fun localizedContext(): Context = ContextCompat.getContextForLanguage(getApplication())

    private fun string(id: Int): String = localizedContext().getString(id)

    private fun appLocale(): Locale = localizedContext().resources.configuration.locales[0]

    private fun decimalSeparator(): Char = DecimalFormatSymbols.getInstance(appLocale()).decimalSeparator
}
