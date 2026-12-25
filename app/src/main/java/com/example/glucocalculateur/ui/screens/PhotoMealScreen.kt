package com.example.glucocalculateur.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.FoodNames
import com.example.glucocalculateur.data.MealItemDraft
import com.example.glucocalculateur.data.RecipeWithComponents
import com.example.glucocalculateur.data.io.CsvCodec
import com.example.glucocalculateur.domain.CarbCalculator
import com.example.glucocalculateur.photo.FoodMatcher
import com.example.glucocalculateur.photo.PhotoTrialLog
import com.example.glucocalculateur.photo.PlateAnalysisException
import com.example.glucocalculateur.photo.PlateAnalyzer
import com.example.glucocalculateur.photo.PlateAnswer
import com.example.glucocalculateur.photo.PlateItem
import com.example.glucocalculateur.photo.PlateSource
import com.example.glucocalculateur.photo.RecognizedFood
import com.example.glucocalculateur.photo.TrialLogLine
import com.example.glucocalculateur.ui.Formatter
import com.example.glucocalculateur.ui.components.CarbTotalBar
import com.example.glucocalculateur.ui.components.DecimalField
import com.example.glucocalculateur.ui.components.DecimalInput
import com.example.glucocalculateur.ui.components.DiscardChangesDialog
import com.example.glucocalculateur.ui.components.ItemPicker
import com.example.glucocalculateur.ui.components.WeightInputDialog
import com.example.glucocalculateur.ui.components.lineCarbs
import com.example.glucocalculateur.ui.components.validateDecimal
import com.example.glucocalculateur.ui.currentLocale
import com.example.glucocalculateur.ui.formatCarbsPer100g
import com.example.glucocalculateur.ui.formatGrams
import com.example.glucocalculateur.ui.formatNumber
import com.example.glucocalculateur.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import java.io.File
import java.io.IOException

/** Ligne à vérifier. [seen] est nul pour un aliment ajouté à la main ; [removed] garde sa trace dans le journal. */
@Parcelize
private data class PlateLine(
    val seen: RecognizedFood?,
    val source: PlateSource?,
    val ambiguous: Boolean = false,
    val weightGrams: Double?,
    val weightChecked: Boolean = false,
    val removed: Boolean = false
) : Parcelable {
    val complete get() = source != null && weightGrams != null
}

@Parcelize
private data class PlateResult(
    val lines: List<PlateLine>,
    val answer: String,
    val model: String,
    val durationMillis: Long
) : Parcelable

/** Aliment ou recette de l'application, candidat au rapprochement. */
private data class Candidate(val source: PlateSource, val name: String, val carbsPer100g: Double)

/**
 * Repas par photo : l'IA propose les aliments et un poids, l'utilisateur vérifie chaque ligne,
 * et les glucides sont calculés par l'application à partir de ses propres aliments.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMealScreen(
    analyzer: PlateAnalyzer,
    foods: List<FoodEntity>,
    recipes: List<RecipeWithComponents>,
    foodMap: Map<Long, FoodEntity>,
    recipeMap: Map<Long, RecipeWithComponents>,
    preparePlate: suspend (items: List<PlateItem>, recipeName: String?) -> List<MealItemDraft>,
    onAdd: (List<MealItemDraft>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trialLog = remember { PhotoTrialLog(context) }

    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var result by rememberSaveable { mutableStateOf<PlateResult?>(null) }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    var pickingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var creatingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var weighingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var asRecipe by rememberSaveable { mutableStateOf(false) }
    var recipeName by rememberSaveable { mutableStateOf("") }
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var logEmpty by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val candidates = remember(foods, recipes, foodMap) {
        recipes.map {
            Candidate(PlateSource.Recipe(it.recipe.id), it.recipe.name, CarbCalculator.recipeCarbsPer100g(it.components, foodMap))
        } + foods.map { Candidate(PlateSource.Food(it.id), it.name, it.carbsPer100g) }
    }
    val bitmap by produceState<Bitmap?>(null, photo) {
        value = null
        value = photo?.let { uri ->
            try {
                withContext(Dispatchers.IO) { decodePhoto(context, uri) }
            } catch (e: IOException) {
                errorRes = R.string.photo_error_unreadable
                null
            } catch (e: SecurityException) {
                errorRes = R.string.photo_error_unreadable
                null
            }
        }
    }

    // Relancée après une rotation si la réponse n'est pas encore arrivée.
    LaunchedEffect(bitmap, attempt) {
        val image = bitmap ?: return@LaunchedEffect
        if (result != null) return@LaunchedEffect
        errorRes = null
        try {
            val analysis = analyzer.analyze(image)
            val lines = withContext(Dispatchers.Default) {
                val matcher = FoodMatcher(candidates, { it.name }, { it.carbsPer100g })
                PlateAnswer.parse(analysis.text).map { seen ->
                    val match = matcher.match(seen.name, seen.state)
                    PlateLine(seen, match?.item?.source, match?.ambiguous == true, seen.weightGrams)
                }
            }
            result = PlateResult(lines, analysis.text, analysis.model, analysis.durationMillis)
        } catch (e: PlateAnalysisException) {
            errorRes = errorMessage(e.reason)
        }
    }

    val leave = {
        photoFile(context).delete()
        onClose()
    }
    val requestClose = { if (result?.lines.isNullOrEmpty()) leave() else confirmClose = true }
    BackHandler(onBack = requestClose)

    fun startWith(uri: Uri) {
        result = null
        errorRes = null
        asRecipe = false
        recipeName = ""
        photo = uri
        attempt++
    }

    fun update(index: Int, change: (PlateLine) -> PlateLine) {
        result = result?.let { r -> r.copy(lines = r.lines.mapIndexed { i, line -> if (i == index) change(line) else line }) }
    }

    fun nameOf(source: PlateSource): String? = when (source) {
        is PlateSource.Food -> foodMap[source.foodId]?.name
        is PlateSource.Recipe -> recipeMap[source.recipeId]?.recipe?.name
        is PlateSource.New -> source.name
    }

    fun carbsOf(source: PlateSource): Double? = when (source) {
        is PlateSource.Food -> foodMap[source.foodId]?.carbsPer100g
        is PlateSource.Recipe -> recipeMap[source.recipeId]?.let { CarbCalculator.recipeCarbsPer100g(it.components, foodMap) }
        is PlateSource.New -> source.carbsPer100g
    }

    val current = result
    val lines = current?.lines.orEmpty()
    val kept = lines.filterNot { it.removed }
    val canBeRecipe = kept.none { it.source is PlateSource.Recipe }
    val recipeNameTaken = remember(recipeName, recipes) {
        FoodNames.key(recipeName).let { key -> recipes.any { FoodNames.key(it.recipe.name) == key } }
    }
    val savesRecipe = asRecipe && canBeRecipe
    val canAdd = kept.isNotEmpty() && kept.all { it.complete } && !saving &&
        (!savesRecipe || (recipeName.isNotBlank() && !recipeNameTaken))

    val confirm = {
        saving = true
        scope.launch {
            val items = kept.map { PlateItem(checkNotNull(it.source), checkNotNull(it.weightGrams)) }
            val drafts = preparePlate(items, recipeName.trim().takeIf { savesRecipe })
            if (current != null) {
                withContext(Dispatchers.IO) {
                    trialLog.append(
                        current.model,
                        current.durationMillis,
                        lines.map { line ->
                            val source = line.source.takeUnless { line.removed }
                            TrialLogLine(
                                seen = line.seen,
                                keptName = source?.let(::nameOf),
                                keptCarbsPer100g = source?.let(::carbsOf),
                                keptWeightGrams = line.weightGrams.takeUnless { line.removed },
                                weightChecked = line.weightChecked
                            )
                        }
                    )
                }
            }
            photoFile(context).delete()
            onAdd(drafts)
        }
        Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.photo_title)) },
                navigationIcon = {
                    IconButton(onClick = requestClose) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                    }
                }
            )
        },
        bottomBar = {
            if (kept.isNotEmpty()) {
                CarbTotalBar(
                    totalCarbs = kept.sumOf { line ->
                        line.source?.let { lineCarbs(carbsOf(it), line.weightGrams ?: 0.0) } ?: 0.0
                    },
                    totalWeight = kept.sumOf { it.weightGrams ?: 0.0 }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceM)
        ) {
            item {
                CaptureSection(
                    analyzer = analyzer,
                    hasPhoto = photo != null,
                    analyzing = photo != null && current == null && errorRes == null,
                    onPhoto = ::startWith
                )
            }
            bitmap?.let { image ->
                item {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                }
            }
            if (photo != null && current == null && errorRes == null) {
                item { Progress(stringResource(R.string.photo_analyzing), null) }
            }
            errorRes?.let { message ->
                item {
                    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                    if (bitmap != null) {
                        TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.photo_retry)) }
                    }
                }
            }
            if (current != null) {
                item {
                    Text(
                        stringResource(if (current.lines.isEmpty()) R.string.photo_nothing_found else R.string.photo_check_notice),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                itemsIndexed(lines) { index, line ->
                    if (!line.removed) {
                        PlateLineCard(
                            line = line,
                            name = line.source?.let(::nameOf),
                            carbsPer100g = line.source?.let(::carbsOf),
                            onPick = { pickingIndex = index },
                            onCreate = { creatingIndex = index },
                            onWeigh = { weighingIndex = index },
                            onRemove = { update(index) { it.copy(removed = true) } }
                        )
                    }
                }
                item {
                    OutlinedButton(onClick = { pickingIndex = NEW_LINE }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(Dimens.spaceS))
                        Text(stringResource(R.string.photo_add_missing))
                    }
                }
                if (kept.isNotEmpty()) {
                    item {
                        RecipeOption(
                            checked = savesRecipe,
                            enabled = canBeRecipe,
                            onCheckedChange = { asRecipe = it },
                            name = recipeName,
                            onNameChange = { recipeName = it },
                            nameTaken = recipeNameTaken
                        )
                    }
                    item {
                        Button(onClick = confirm, enabled = canAdd, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.photo_add_to_meal))
                        }
                        if (kept.any { !it.complete }) {
                            Text(
                                stringResource(R.string.photo_unresolved),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                item { RawAnswer(current) }
            }
            item {
                TextButton(
                    onClick = {
                        scope.launch {
                            val text = withContext(Dispatchers.IO) { trialLog.read() }
                            logEmpty = text == null
                            text?.let { shareText(context, it) }
                        }
                    }
                ) { Text(stringResource(R.string.photo_share_log)) }
                if (logEmpty) {
                    Text(stringResource(R.string.photo_log_empty), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    pickingIndex?.let { index ->
        val line = lines.getOrNull(index)
        ItemPicker(
            title = line?.seen?.name ?: stringResource(R.string.add_to_meal_title),
            foods = foods,
            recipes = recipes,
            foodMap = foodMap,
            onAdd = { item ->
                val source = when (item) {
                    is MealItemDraft.Food -> PlateSource.Food(item.foodId)
                    is MealItemDraft.Recipe -> PlateSource.Recipe(item.recipeId)
                    is MealItemDraft.Snapshot -> null
                }
                if (line == null) {
                    result = result?.let {
                        it.copy(lines = it.lines + PlateLine(null, source, weightGrams = item.weightGrams, weightChecked = true))
                    }
                } else {
                    update(index) {
                        it.copy(source = source, ambiguous = false, weightGrams = item.weightGrams, weightChecked = true)
                    }
                }
                pickingIndex = null
            },
            onDone = { pickingIndex = null },
            // Le premier mot suffit souvent à trouver l'aliment ; la recherche reste modifiable.
            initialQuery = line?.seen?.name?.substringBefore(' ').orEmpty(),
            initialWeight = line?.weightGrams
        )
    }
    creatingIndex?.let { index ->
        lines.getOrNull(index)?.seen?.let { seen ->
            NewFoodDialog(
                seen = seen,
                onConfirm = { source ->
                    update(index) { it.copy(source = source, ambiguous = false) }
                    creatingIndex = null
                },
                onDismiss = { creatingIndex = null }
            )
        }
    }
    weighingIndex?.let { index ->
        lines.getOrNull(index)?.let { line ->
            WeightInputDialog(
                title = line.source?.let(::nameOf) ?: line.seen?.name.orEmpty(),
                initialWeight = line.weightGrams,
                carbsPer100g = line.source?.let(::carbsOf),
                onDismiss = { weighingIndex = null },
                onConfirm = { weight ->
                    update(index) { it.copy(weightGrams = weight, weightChecked = true) }
                    weighingIndex = null
                }
            )
        }
    }
    if (confirmClose) {
        DiscardChangesDialog(onDiscard = { confirmClose = false; leave() }, onKeepEditing = { confirmClose = false })
    }
}

private const val NEW_LINE = -1
private const val MAX_PHOTO_SIDE = 1024

private sealed interface ModelState {
    data object Checking : ModelState
    data object Ready : ModelState
    data object Downloadable : ModelState
    data object Unavailable : ModelState
    data class Downloading(val progress: Float?) : ModelState
    data class Failed(val messageRes: Int) : ModelState
}

/** État du modèle d'IA, puis prise ou choix de la photo. */
@Composable
private fun CaptureSection(analyzer: PlateAnalyzer, hasPhoto: Boolean, analyzing: Boolean, onPhoto: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ModelState>(ModelState.Checking) }
    var check by remember { mutableIntStateOf(0) }
    var noCamera by remember { mutableStateOf(false) }

    LaunchedEffect(check) {
        state = ModelState.Checking
        state = try {
            when (analyzer.status()) {
                PlateAnalyzer.Status.READY -> ModelState.Ready
                PlateAnalyzer.Status.DOWNLOADABLE -> ModelState.Downloadable
                PlateAnalyzer.Status.UNAVAILABLE -> ModelState.Unavailable
            }
        } catch (e: PlateAnalysisException) {
            ModelState.Failed(errorMessage(e.reason))
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) onPhoto(photoUri(context))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPhoto)
    }

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
        if (!hasPhoto) Text(stringResource(R.string.photo_intro), style = MaterialTheme.typography.bodyMedium)
        when (val model = state) {
            ModelState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            ModelState.Ready -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                    OutlinedButton(
                        enabled = !analyzing,
                        onClick = {
                            noCamera = try {
                                camera.launch(photoUri(context))
                                false
                            } catch (e: ActivityNotFoundException) {
                                true
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                        Spacer(Modifier.width(Dimens.spaceS))
                        Text(stringResource(R.string.photo_take))
                    }
                    OutlinedButton(
                        enabled = !analyzing,
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(Dimens.spaceS))
                        Text(stringResource(R.string.photo_choose))
                    }
                }
                if (noCamera) Text(stringResource(R.string.photo_no_camera), color = MaterialTheme.colorScheme.error)
            }
            ModelState.Downloadable -> {
                Text(stringResource(R.string.photo_download_info))
                Button(
                    onClick = {
                        state = ModelState.Downloading(null)
                        scope.launch {
                            try {
                                analyzer.download().collect { state = ModelState.Downloading(it) }
                                check++
                            } catch (e: PlateAnalysisException) {
                                state = ModelState.Failed(errorMessage(e.reason))
                            }
                        }
                    }
                ) { Text(stringResource(R.string.photo_download)) }
            }
            is ModelState.Downloading -> Progress(stringResource(R.string.photo_downloading), model.progress)
            ModelState.Unavailable -> Text(stringResource(R.string.photo_unavailable), color = MaterialTheme.colorScheme.error)
            is ModelState.Failed -> {
                Text(stringResource(model.messageRes), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { check++ }) { Text(stringResource(R.string.photo_retry)) }
            }
        }
    }
}

@Composable
private fun Progress(label: String, progress: Float?) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        if (progress == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PlateLineCard(
    line: PlateLine,
    name: String?,
    carbsPer100g: Double?,
    onPick: () -> Unit,
    onCreate: () -> Unit,
    onWeigh: () -> Unit,
    onRemove: () -> Unit
) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = Dimens.spaceL, top = Dimens.spaceS, bottom = Dimens.spaceS)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name ?: line.seen?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    if (carbsPer100g != null) {
                        Text(formatCarbsPer100g(carbsPer100g), style = MaterialTheme.typography.bodySmall, color = secondary)
                    }
                    if (name != null && line.seen != null) {
                        Text(
                            stringResource(R.string.photo_recognized_as, line.seen.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondary
                        )
                    }
                }
                lineCarbs(carbsPer100g, line.weightGrams ?: 0.0)?.let {
                    Text(formatGrams(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.remove_item, name ?: line.seen?.name.orEmpty())
                    )
                }
            }
            val notice = when {
                line.source == null -> R.string.photo_not_in_foods
                line.ambiguous -> R.string.photo_ambiguous
                line.source is PlateSource.New -> R.string.photo_new_food
                else -> null
            }
            notice?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (line.source is PlateSource.New) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
            }
            Row {
                TextButton(onClick = onWeigh) {
                    Text(
                        when {
                            line.weightGrams == null -> stringResource(R.string.photo_weight_missing)
                            line.weightChecked -> stringResource(R.string.photo_weight, formatGrams(line.weightGrams))
                            else -> stringResource(R.string.photo_weight_estimated, formatGrams(line.weightGrams))
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onPick) {
                    Text(stringResource(if (line.source == null) R.string.photo_pick else R.string.photo_change))
                }
                if (line.source == null) {
                    TextButton(onClick = onCreate) { Text(stringResource(R.string.photo_create)) }
                }
            }
        }
    }
}

/** Création d'un aliment absent, avec la valeur estimée par l'IA à confirmer. */
@Composable
private fun NewFoodDialog(seen: RecognizedFood, onConfirm: (PlateSource.New) -> Unit, onDismiss: () -> Unit) {
    val locale = currentLocale()
    val estimatedName = stringResource(R.string.photo_estimated_name, seen.name)
    var name by rememberSaveable { mutableStateOf(estimatedName) }
    var carbsText by rememberSaveable {
        mutableStateOf(seen.carbsPer100g?.let { Formatter.formatNumber(it, locale) }.orEmpty())
    }
    val carbs = validateDecimal(carbsText, max = CsvCodec.MAX_CARBS_PER_100G, allowZero = true)
    val valid = (carbs as? DecimalInput.Valid)?.value?.takeIf { name.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.photo_new_food)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.food_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DecimalField(
                    value = carbsText,
                    onValueChange = { carbsText = it },
                    label = stringResource(R.string.carbs_label),
                    suffix = stringResource(R.string.per_100g_suffix),
                    error = (carbs as? DecimalInput.Invalid)?.message
                )
            }
        },
        confirmButton = {
            Button(onClick = { valid?.let { onConfirm(PlateSource.New(name.trim(), it)) } }, enabled = valid != null) {
                Text(stringResource(R.string.photo_create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun RecipeOption(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    nameTaken: Boolean
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.minTouchTarget)
                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
        ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            Text(stringResource(if (enabled) R.string.photo_save_recipe else R.string.photo_save_recipe_unavailable))
        }
        if (checked) {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.recipe_name_label)) },
                isError = nameTaken,
                supportingText = if (nameTaken) { { Text(stringResource(R.string.recipe_name_taken)) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Réponse brute, repliée : utile pour comprendre une erreur pendant l'essai. */
@Composable
private fun RawAnswer(result: PlateResult) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        TextButton(onClick = { open = !open }) { Text(stringResource(R.string.photo_raw_answer)) }
        if (open) {
            Text(
                stringResource(R.string.photo_raw_details, result.model, formatNumber(result.durationMillis / 1000.0)),
                style = MaterialTheme.typography.labelMedium
            )
            Text(result.answer, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun errorMessage(reason: PlateAnalysisException.Reason): Int = when (reason) {
    PlateAnalysisException.Reason.BUSY -> R.string.photo_error_busy
    PlateAnalysisException.Reason.QUOTA -> R.string.photo_error_quota
    PlateAnalysisException.Reason.STORAGE -> R.string.photo_error_storage
    PlateAnalysisException.Reason.UPDATE_NEEDED -> R.string.photo_error_update
    PlateAnalysisException.Reason.OTHER -> R.string.photo_error_other
}

private fun photoFile(context: Context) = File(context.cacheDir, "photos/repas.jpg")

private fun photoUri(context: Context): Uri {
    val file = photoFile(context)
    file.parentFile?.mkdirs()
    return FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
}

/** Photo redressée et réduite : l'IA n'a pas besoin de la pleine résolution. */
private fun decodePhoto(context: Context, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val scale = MAX_PHOTO_SIDE.toFloat() / maxOf(info.size.width, info.size.height)
        if (scale < 1f) {
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1)
            )
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
