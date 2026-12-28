package com.example.glucocalculateur.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.glucocalculateur.ui.components.ButtonPair
import com.example.glucocalculateur.ui.components.WrappingRow
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.FoodNames
import com.example.glucocalculateur.data.MealItemDraft
import com.example.glucocalculateur.data.RecipeWithComponents
import com.example.glucocalculateur.data.io.CsvCodec
import com.example.glucocalculateur.domain.CarbCalculator
import com.example.glucocalculateur.photo.AiErrorCard
import com.example.glucocalculateur.photo.AiFailure
import com.example.glucocalculateur.photo.AiFix
import com.example.glucocalculateur.photo.ConnectedAi
import com.example.glucocalculateur.photo.FoodMatcher
import com.example.glucocalculateur.photo.PlateAnalysisException
import com.example.glucocalculateur.photo.PlateAnalyzer
import com.example.glucocalculateur.photo.PlateAnswer
import com.example.glucocalculateur.photo.PlateItem
import com.example.glucocalculateur.photo.PlateKind
import com.example.glucocalculateur.photo.PlateSource
import com.example.glucocalculateur.photo.RecognizedFood
import com.example.glucocalculateur.photo.retryAfterBackground
import com.example.glucocalculateur.photo.setup.NanoWarning
import com.example.glucocalculateur.photo.setup.OpenPageButton
import com.example.glucocalculateur.photo.setup.SetupGoal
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
import com.example.glucocalculateur.ui.theme.Dimens
import com.example.glucocalculateur.ui.theme.carbColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import java.io.File
import java.io.IOException

/** Ligne à vérifier. [seen] est nul pour un aliment ajouté à la main. */
@Parcelize
private data class PlateLine(
    val seen: RecognizedFood?,
    val source: PlateSource?,
    val ambiguous: Boolean = false,
    val weightGrams: Double?,
    val weightChecked: Boolean = false
) : Parcelable {
    val complete get() = source != null && weightGrams != null
}

@Parcelize
private data class PlateResult(val lines: List<PlateLine>) : Parcelable

/** Aliment ou recette de l'application, candidat au rapprochement. */
private data class Candidate(val source: PlateSource, val name: String, val carbsPer100g: Double)

/**
 * Repas ou recette par photo : l'IA propose les aliments et un poids, l'utilisateur vérifie chaque ligne,
 * et les glucides sont calculés par l'application à partir de ses propres aliments.
 * Pour une recette ([kind]), [recipes] est vide : une recette ne contient que des aliments.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMealScreen(
    analyzer: PlateAnalyzer,
    kind: PlateKind,
    foods: List<FoodEntity>,
    recipes: List<RecipeWithComponents>,
    foodMap: Map<Long, FoodEntity>,
    recipeMap: Map<Long, RecipeWithComponents>,
    preparePlate: suspend (items: List<PlateItem>, recipeName: String?) -> List<MealItemDraft>,
    saveFood: suspend (id: Long?, name: String, carbsPer100g: Double) -> FoodEntity,
    onAdd: (List<MealItemDraft>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var result by rememberSaveable { mutableStateOf<PlateResult?>(null) }
    val connectedTo by analyzer.connectedTo.collectAsStateWithLifecycle()
    // Le choix de l'IA s'ouvre au premier usage ; ensuite, seulement sur demande.
    var setupGoal by rememberSaveable { mutableStateOf(SetupGoal.CONNECT.takeIf { analyzer.connectedTo.value == null }) }
    var askingConsent by rememberSaveable { mutableStateOf(false) }
    var failure by rememberSaveable { mutableStateOf<AiFailure?>(null) }
    var unreadable by rememberSaveable { mutableStateOf(false) }
    var description by rememberSaveable { mutableStateOf("") }
    var analyzedDescription by rememberSaveable { mutableStateOf("") }
    var analyzing by rememberSaveable { mutableStateOf(false) }
    var pickingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var creatingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var weighingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var asRecipe by rememberSaveable { mutableStateOf(false) }
    var recipeName by rememberSaveable { mutableStateOf("") }
    var confirmClose by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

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
                unreadable = true
                null
            } catch (e: SecurityException) {
                unreadable = true
                null
            }
        }
    }

    // L'écran éteint mettrait l'application en arrière-plan, et Android couperait sa connexion.
    if (analyzing) KeepScreenOn()

    // Relancée après une rotation si la réponse n'est pas encore arrivée.
    LaunchedEffect(bitmap, analyzing) {
        val image = bitmap ?: return@LaunchedEffect
        if (!analyzing) return@LaunchedEffect
        try {
            val answer = retryAfterBackground(lifecycle) { analyzer.analyze(image, PlateAnswer.prompt(kind, analyzedDescription)) }
            val lines = withContext(Dispatchers.Default) {
                val matcher = FoodMatcher(candidates, { it.name }, { it.carbsPer100g })
                PlateAnswer.parse(answer).map { seen ->
                    val match = matcher.match(seen.name, seen.state)
                    PlateLine(seen, match?.item?.source, match?.ambiguous == true, seen.weightGrams)
                }
            }
            result = PlateResult(lines)
        } catch (e: PlateAnalysisException) {
            failure = AiFailure(e)
        }
        analyzing = false
    }

    val leave = {
        photoFile(context).delete()
        onClose()
    }
    val requestClose = { if (result?.lines.isNullOrEmpty()) leave() else confirmClose = true }
    BackHandler(onBack = requestClose)

    fun startWith(uri: Uri) {
        result = null
        failure = null
        unreadable = false
        asRecipe = false
        recipeName = ""
        analyzing = false
        photo = uri
    }

    fun analyze() {
        result = null
        failure = null
        analyzedDescription = description
        analyzing = true
    }

    /** Le premier envoi à un service demande l'accord de l'utilisateur. */
    fun requestAnalysis() {
        if (connectedTo?.hasConsent == true) analyze() else askingConsent = true
    }

    fun fix(fix: AiFix) {
        when (fix) {
            AiFix.RETRY -> requestAnalysis()
            AiFix.PASTE_KEY -> setupGoal = SetupGoal.PASTE_KEY
            AiFix.CHOOSE_MODEL -> setupGoal = SetupGoal.CHOOSE_MODEL
            AiFix.SEE_HELP -> setupGoal = SetupGoal.HELP
            AiFix.OPEN_ACCOUNT -> connectedTo?.provider?.accountUrl?.let { runCatching { uriHandler.openUri(it) } }
        }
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

    val recipeKind = kind == PlateKind.RECIPE
    val current = result
    val lines = current?.lines.orEmpty()
    val canBeRecipe = lines.none { it.source is PlateSource.Recipe }
    val recipeNameTaken = remember(recipeName, recipes) {
        FoodNames.key(recipeName).let { key -> recipes.any { FoodNames.key(it.recipe.name) == key } }
    }
    val savesRecipe = asRecipe && canBeRecipe
    val canAdd = lines.isNotEmpty() && lines.all { it.complete } && !saving &&
        (!savesRecipe || (recipeName.isNotBlank() && !recipeNameTaken))

    val confirm = {
        saving = true
        scope.launch {
            val items = lines.map { PlateItem(checkNotNull(it.source), checkNotNull(it.weightGrams)) }
            val drafts = preparePlate(items, recipeName.trim().takeIf { savesRecipe })
            photoFile(context).delete()
            onAdd(drafts)
        }
        Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (recipeKind) R.string.photo_recipe_title else R.string.photo_title)) },
                navigationIcon = {
                    IconButton(onClick = requestClose) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                    }
                }
            )
        },
        bottomBar = {
            if (lines.isNotEmpty()) {
                CarbTotalBar(
                    totalCarbs = lines.sumOf { line ->
                        line.source?.let { lineCarbs(carbsOf(it), line.weightGrams ?: 0.0) } ?: 0.0
                    },
                    totalWeight = lines.sumOf { it.weightGrams ?: 0.0 }
                )
            }
        },
        // La description reste visible au-dessus du clavier.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceM)
        ) {
            item {
                if (photo == null) {
                    Text(
                        stringResource(if (recipeKind) R.string.photo_recipe_intro else R.string.photo_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Dimens.spaceM)
                    )
                }
                CaptureSection(
                    connectedTo = connectedTo,
                    analyzing = analyzing,
                    onConnect = { setupGoal = SetupGoal.CONNECT },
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
            if (bitmap != null) {
                item {
                    DescriptionField(
                        value = description,
                        onValueChange = { description = it },
                        enabled = !analyzing,
                        hint = if (recipeKind) R.string.photo_recipe_description_hint else R.string.photo_description_hint
                    )
                    // Relancer remplace les lignes : proposé seulement si la description a changé.
                    if (!analyzing && failure == null && (current == null || description != analyzedDescription)) {
                        Button(
                            onClick = ::requestAnalysis,
                            enabled = connectedTo != null,
                            modifier = Modifier.fillMaxWidth().padding(top = Dimens.spaceS)
                        ) {
                            Text(stringResource(if (current == null) R.string.photo_start else R.string.photo_restart))
                        }
                    }
                }
            }
            if (analyzing) {
                item { Progress(stringResource(R.string.photo_analyzing)) }
            }
            if (unreadable) {
                item { Text(stringResource(R.string.photo_error_unreadable), color = MaterialTheme.colorScheme.error) }
            }
            failure?.let { current ->
                item { connectedTo?.let { AiErrorCard(current, it.provider, onFix = ::fix) } }
            }
            if (current != null) {
                item {
                    Text(
                        stringResource(if (current.lines.isEmpty()) R.string.photo_nothing_found else R.string.photo_check_notice),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                itemsIndexed(lines) { index, line ->
                    PlateLineCard(
                        line = line,
                        name = line.source?.let(::nameOf),
                        carbsPer100g = line.source?.let(::carbsOf),
                        onPick = { pickingIndex = index },
                        onCreate = { creatingIndex = index },
                        onWeigh = { weighingIndex = index },
                        onRemove = { result = PlateResult(lines.filterIndexed { i, _ -> i != index }) }
                    )
                }
                item {
                    OutlinedButton(onClick = { pickingIndex = NEW_LINE }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(Dimens.spaceS))
                        Text(stringResource(R.string.photo_add_missing))
                    }
                }
                if (lines.isNotEmpty()) {
                    if (!recipeKind) {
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
                    }
                    item {
                        Button(onClick = confirm, enabled = canAdd, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(if (recipeKind) R.string.photo_add_to_recipe else R.string.photo_add_to_meal))
                        }
                        if (lines.any { !it.complete }) {
                            Text(
                                stringResource(R.string.photo_unresolved),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    pickingIndex?.let { index ->
        val line = lines.getOrNull(index)
        ItemPicker(
            title = line?.seen?.name ?: stringResource(if (recipeKind) R.string.add_ingredient_dialog_title else R.string.add_to_meal_title),
            foods = foods,
            recipes = recipes.takeUnless { recipeKind },
            foodMap = foodMap,
            saveFood = saveFood,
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
    val ai = connectedTo
    if (askingConsent && ai != null) {
        if (ai.onDevice) {
            NanoWarning(
                onAccept = {
                    askingConsent = false
                    analyzer.giveConsent()
                    analyze()
                },
                onDismiss = { askingConsent = false }
            )
        } else {
            ConsentDialog(
                ai = ai,
                onAccept = {
                    askingConsent = false
                    analyzer.giveConsent()
                    analyze()
                },
                onDismiss = { askingConsent = false }
            )
        }
    }
    setupGoal?.let { goal ->
        analyzer.ConnectionScreen(goal) { connected ->
            setupGoal = null
            failure = null
            // « Continuer sans IA » : cet écran n'a plus d'utilité.
            if (!connected && photo == null) leave()
        }
    }
    if (confirmClose) {
        DiscardChangesDialog(onDiscard = { confirmClose = false; leave() }, onKeepEditing = { confirmClose = false })
    }
}

private const val NEW_LINE = -1
private const val MAX_PHOTO_SIDE = 1024

/** IA connectée, puis prise ou choix de la photo. */
@Composable
private fun CaptureSection(connectedTo: ConnectedAi?, analyzing: Boolean, onConnect: () -> Unit, onPhoto: (Uri) -> Unit) {
    val context = LocalContext.current
    var noCamera by remember { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) onPhoto(photoUri(context))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPhoto)
    }

    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
        if (connectedTo == null) {
            Text(stringResource(R.string.photo_connect_info), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onConnect) { Text(stringResource(R.string.photo_connect)) }
            return@Column
        }
        ButtonPair {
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
                contentPadding = PaddingValues(Dimens.spaceM)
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
                contentPadding = PaddingValues(Dimens.spaceM)
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(Dimens.spaceS))
                Text(stringResource(R.string.photo_choose))
            }
        }
        if (noCamera) Text(stringResource(R.string.photo_no_camera), color = MaterialTheme.colorScheme.error)
        Text(
            stringResource(
                if (connectedTo.onDevice) R.string.photo_connected_on_device else R.string.photo_connected_to,
                nameWithCountry(connectedTo)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onConnect, enabled = !analyzing) { Text(stringResource(R.string.photo_change_ai)) }
    }
}

/** Accord demandé avant le premier envoi à chaque service. */
@Composable
private fun ConsentDialog(ai: ConnectedAi, onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_consent_title, ai.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                Text(stringResource(R.string.ai_consent_text, nameWithCountry(ai)))
                ai.provider.privacyUrl?.let { OpenPageButton(it, stringResource(R.string.ai_privacy_policy)) }
            }
        },
        confirmButton = { Button(onClick = onAccept) { Text(stringResource(R.string.ai_consent_accept)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun nameWithCountry(ai: ConnectedAi): String =
    ai.provider.country?.let { "${ai.name} (${stringResource(it)})" } ?: ai.name

/** Précisions facultatives, envoyées à l'IA avec la photo. */
@Composable
private fun DescriptionField(value: String, onValueChange: (String) -> Unit, enabled: Boolean, @StringRes hint: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(PlateAnswer.MAX_DESCRIPTION_LENGTH)) },
        enabled = enabled,
        label = { Text(stringResource(R.string.photo_description)) },
        supportingText = { Text(stringResource(hint)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Progress(label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(Modifier.fillMaxWidth())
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
                    Text(formatGrams(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.carbColor)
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
            WrappingRow(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onWeigh) {
                    Text(
                        when {
                            line.weightGrams == null -> stringResource(R.string.photo_weight_missing)
                            line.weightChecked -> stringResource(R.string.photo_weight, formatGrams(line.weightGrams))
                            else -> stringResource(R.string.photo_weight_estimated, formatGrams(line.weightGrams))
                        }
                    )
                }
                Row {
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
