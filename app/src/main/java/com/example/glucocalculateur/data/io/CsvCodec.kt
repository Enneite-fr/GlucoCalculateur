package com.example.glucocalculateur.data.io

import com.example.glucocalculateur.data.FoodNames
import com.example.glucocalculateur.domain.CarbCalculator
import com.example.glucocalculateur.domain.DateUtils
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * CSV des aliments (« nom ; glucides pour 100 g ») et des recettes (« recette ; ingrédient ; poids »).
 * Repas : une ligne par élément, voir [writeMeals] et [parseMeals].
 * Fonctions pures : texte → lignes, lignes → texte.
 *
 * Lecture : séparateur `;` (ou tabulation), champs entre guillemets, virgule décimale,
 * ligne d'en-tête et lignes commençant par `#` ignorées.
 * Écriture : BOM UTF-8 et ligne d'en-tête (pour Excel), champs mis entre guillemets si besoin.
 */
object CsvCodec {
    const val MAX_CARBS_PER_100G = 100.0

    fun parseFoods(text: String): Parsed<FoodRow> = parse(text, columns = 2) { fields, lineNumber, raw ->
        val name = FoodNames.clean(fields[0])
        val carbs = FileNumbers.parse(fields[1])
        when {
            carbs == null -> LineResult.BadNumber
            name.isEmpty() -> LineResult.Issue(ImportIssue(ImportIssue.Type.MALFORMED_LINE, lineNumber, raw))
            carbs < 0.0 || carbs > MAX_CARBS_PER_100G ->
                LineResult.Issue(ImportIssue(ImportIssue.Type.INVALID_NUMBER, lineNumber, raw))
            else -> LineResult.Row(FoodRow(name, carbs))
        }
    }

    fun parseRecipes(text: String): Parsed<RecipeRow> = parse(text, columns = 3) { fields, lineNumber, raw ->
        val recipeName = FoodNames.clean(fields[0])
        val foodName = FoodNames.clean(fields[1])
        val weight = FileNumbers.parse(fields[2])
        when {
            weight == null -> LineResult.BadNumber
            recipeName.isEmpty() || foodName.isEmpty() ->
                LineResult.Issue(ImportIssue(ImportIssue.Type.MALFORMED_LINE, lineNumber, raw))
            weight <= 0.0 -> LineResult.Issue(ImportIssue(ImportIssue.Type.INVALID_NUMBER, lineNumber, raw))
            else -> LineResult.Row(RecipeRow(recipeName, foodName, weight))
        }
    }

    /**
     * Lit le format écrit par [writeMeals]. Les lignes de même date, heure et nom forment un repas.
     * La colonne des glucides pour 100 g peut être vide ou absente ; celle des glucides, calculée, est ignorée.
     *
     * Les dates réécrites par un tableur (`11/11/2026`) sont acceptées. L'ordre jour/mois est déduit de
     * l'ensemble du fichier et, s'il reste ambigu, de [monthFirst].
     *
     * Un repas dont une ligne est invalide est écarté en entier : l'importer incomplet fausserait son total
     * de glucides, et il serait ensuite considéré comme déjà présent.
     */
    fun parseMeals(
        text: String,
        monthFirst: Boolean,
        zone: ZoneId = ZoneId.systemDefault()
    ): Parsed<BackupMeal> {
        val dates = FileDates(FileDates.detectMonthFirst(text) ?: monthFirst)
        val invalidMeals = mutableSetOf<Pair<LocalDateTime, String>>()
        val parsed = parse(text, columns = 5) { fields, lineNumber, raw ->
            val date = dates.parseDate(fields[0])
            val time = FileDates.parseTime(fields[1])
            val mealName = FoodNames.clean(fields[2])
            val itemName = FoodNames.clean(fields[3])
            val weight = FileNumbers.parse(fields[4])
            val carbsText = fields.getOrNull(5).orEmpty()
            val carbs = FileNumbers.parse(carbsText)
            if (date == null && weight == null) return@parse LineResult.BadNumber
            val issueType = when {
                date == null || time == null || mealName.isEmpty() || itemName.isEmpty() ->
                    ImportIssue.Type.MALFORMED_LINE
                weight == null || weight <= 0.0 -> ImportIssue.Type.INVALID_NUMBER
                carbsText.isNotEmpty() && (carbs == null || carbs < 0.0 || carbs > MAX_CARBS_PER_100G) ->
                    ImportIssue.Type.INVALID_NUMBER
                else -> null
            }
            if (issueType != null || date == null || time == null || weight == null) {
                if (date != null && time != null) invalidMeals += LocalDateTime.of(date, time) to FoodNames.key(mealName)
                return@parse LineResult.Issue(
                    ImportIssue(issueType ?: ImportIssue.Type.MALFORMED_LINE, lineNumber, raw)
                )
            }
            LineResult.Row(MealRow(LocalDateTime.of(date, time), mealName, itemName, weight, carbs))
        }
        val meals = parsed.rows
            .groupBy { it.dateTime to FoodNames.key(it.mealName) }
            .filterKeys { it !in invalidMeals }
            .map { (key, rows) ->
                BackupMeal(
                    name = rows.first().mealName,
                    timestamp = DateUtils.at(key.first.toLocalDate(), key.first.toLocalTime(), zone),
                    // Le fichier ne dit pas si l'élément est un aliment ou une recette : les deux sont proposés.
                    items = rows.map {
                        BackupMealItem(
                            foodName = it.itemName,
                            recipeName = it.itemName,
                            label = it.itemName,
                            carbsPer100g = it.carbsPer100g,
                            weightGrams = it.weightGrams
                        )
                    }
                )
            }
        return Parsed(meals, parsed.issues)
    }

    fun writeFoods(foods: List<FoodRow>, header: List<String>, decimalSeparator: Char): String =
        write(header, foods.map { listOf(it.name, FileNumbers.format(it.carbsPer100g, decimalSeparator)) })

    fun writeRecipes(rows: List<RecipeRow>, header: List<String>, decimalSeparator: Char): String =
        write(header, rows.map { listOf(it.recipeName, it.foodName, FileNumbers.format(it.weightGrams, decimalSeparator)) })

    /**
     * Une ligne par élément de repas : date ; heure ; repas ; élément ; poids ; glucides pour 100 g ; glucides.
     * La date (`2026-11-11`) et l'heure (`12:30`) sont celles du fuseau [zone], dans un format que les
     * tableurs reconnaissent quelle que soit la langue. Les glucides sont arrondis à deux décimales, et
     * laissés vides s'ils sont inconnus.
     */
    fun writeMeals(
        meals: List<BackupMeal>,
        header: List<String>,
        decimalSeparator: Char,
        zone: ZoneId = ZoneId.systemDefault()
    ): String = write(header, meals.flatMap { meal ->
        val date = DateUtils.localDate(meal.timestamp, zone).toString()
        val time = DateUtils.localTime(meal.timestamp, zone).format(TIME_FORMAT)
        meal.items.map { item ->
            val carbs = item.carbsPer100g?.let { CarbCalculator.componentCarbs(it, item.weightGrams) }
            listOf(
                date,
                time,
                meal.name,
                item.label.orEmpty(),
                FileNumbers.format(item.weightGrams, decimalSeparator),
                item.carbsPer100g?.let { FileNumbers.formatRounded(it, decimalSeparator) }.orEmpty(),
                carbs?.let { FileNumbers.formatRounded(it, decimalSeparator) }.orEmpty()
            )
        }
    })

    // --- Implémentation ---

    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    private const val SEPARATOR = ';'
    private const val LINE_END = "\r\n"

    private data class MealRow(
        val dateTime: LocalDateTime,
        val mealName: String,
        val itemName: String,
        val weightGrams: Double,
        val carbsPer100g: Double?
    )

    private sealed interface LineResult<out T> {
        data class Row<T>(val row: T) : LineResult<T>
        data class Issue(val issue: ImportIssue) : LineResult<Nothing>
        /** Valeur numérique illisible : en-tête si c'est la première ligne utile, erreur sinon. */
        data object BadNumber : LineResult<Nothing>
    }

    private fun <T> parse(
        text: String,
        columns: Int,
        readLine: (fields: List<String>, lineNumber: Int, raw: String) -> LineResult<T>
    ): Parsed<T> {
        val separator = detectSeparator(text)
        val rows = mutableListOf<T>()
        val issues = mutableListOf<ImportIssue>()
        var firstUsefulLine = true
        text.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.replace("\uFEFF", "").trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val lineNumber = index + 1
            val isFirst = firstUsefulLine
            firstUsefulLine = false

            val fields = splitLine(line, separator)
            if (fields.size < columns) {
                issues += ImportIssue(ImportIssue.Type.MALFORMED_LINE, lineNumber, line)
                return@forEachIndexed
            }
            when (val result = readLine(fields, lineNumber, line)) {
                is LineResult.Row -> rows += result.row
                is LineResult.Issue -> issues += result.issue
                LineResult.BadNumber ->
                    if (!isFirst) issues += ImportIssue(ImportIssue.Type.INVALID_NUMBER, lineNumber, line)
            }
        }
        return Parsed(rows, issues)
    }

    private fun detectSeparator(text: String): Char =
        if (!text.contains(SEPARATOR) && text.contains('\t')) '\t' else SEPARATOR

    /** Découpe une ligne en respectant les guillemets (`""` = guillemet littéral). */
    internal fun splitLine(line: String, separator: Char = SEPARATOR): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == separator && !inQuotes -> {
                    fields += current.toString().trim()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        fields += current.toString().trim()
        // Ligne entière entre guillemets (« "Pomme;12" ») : on découpe son contenu.
        if (fields.size == 1 && fields[0].contains(separator)) return splitLine(fields[0], separator)
        return fields
    }

    private fun write(header: List<String>, rows: List<List<String>>): String = buildString {
        append('\uFEFF')
        append(header.joinToString(SEPARATOR.toString(), transform = ::escape)).append(LINE_END)
        rows.forEach { append(it.joinToString(SEPARATOR.toString(), transform = ::escape)).append(LINE_END) }
    }

    private fun escape(field: String): String =
        if (field.any { it == SEPARATOR || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }
}
