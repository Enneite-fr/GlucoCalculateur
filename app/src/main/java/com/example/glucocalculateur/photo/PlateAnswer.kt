package com.example.glucocalculateur.photo

import android.os.Parcelable
import com.example.glucocalculateur.domain.TextSearch
import kotlinx.parcelize.Parcelize

enum class FoodState { RAW, COOKED, DRY }

/** Aliment décrit par l'IA. Le poids et les glucides sont des estimations, absentes si elles sont illisibles. */
@Parcelize
data class RecognizedFood(
    val name: String,
    val state: FoodState?,
    val weightGrams: Double?,
    val carbsPer100g: Double?
) : Parcelable

/** Consigne donnée à l'IA et lecture de sa réponse, une ligne par aliment. */
object PlateAnswer {
    const val PROMPT = """## Tâche
Liste les aliments visibles sur cette photo de repas.

## Format
Une ligne par aliment, sans aucun autre texte :
nom ; état ; poids ; glucides

## Règles
- nom : nom courant et précis de l'aliment, en français.
- état : cru, cuit ou sec.
- poids : poids estimé de la portion visible, en grammes.
- glucides : glucides estimés pour 100 g de cet aliment, en grammes.
- Sépare les aliments distincts d'une même assiette.
- Ne cite que ce qui est visible.
- Si la photo ne montre aucun aliment, réponds : AUCUN

## Exemple de format
boulgour ; cuit ; 120 ; 20
radis rouge ; cru ; 40 ; 2"""

    private const val MAX_WEIGHT_GRAMS = 10_000.0
    private const val MAX_CARBS_PER_100G = 100.0
    private const val MAX_ITEMS = 20

    private val separator = Regex("[;|]")
    private val bullet = Regex("^\\s*(?:[-*•]+|\\d+[.)])\\s*")
    private val number = Regex("\\d+(?:[.,]\\d+)?")
    private val states = mapOf(
        "cru" to FoodState.RAW, "crue" to FoodState.RAW, "crus" to FoodState.RAW, "crues" to FoodState.RAW,
        "cuit" to FoodState.COOKED, "cuite" to FoodState.COOKED, "cuits" to FoodState.COOKED, "cuites" to FoodState.COOKED,
        "sec" to FoodState.DRY, "seche" to FoodState.DRY, "secs" to FoodState.DRY, "seches" to FoodState.DRY
    )

    fun parse(text: String): List<RecognizedFood> = text.lines().mapNotNull(::parseLine).take(MAX_ITEMS)

    private fun parseLine(line: String): RecognizedFood? {
        val fields = line.replace(bullet, "").trim().trim('|').split(separator).map { it.replace("*", "").trim() }
        val name = fields.first()
        if (fields.size < 2 || name.none { it.isLetter() }) return null
        val others = fields.drop(1)
        val state = others.firstNotNullOfOrNull { states[TextSearch.normalize(it)] }
        // L'état peut manquer ou être inattendu (« grillé ») : poids et glucides sont alors les deux champs suivants.
        val numeric = if (others.size >= 3) others.drop(1) else others.filter { states[TextSearch.normalize(it)] == null }
        if (state == null && others.none { field -> field.any { it.isDigit() } }) return null
        return RecognizedFood(
            name = name.replaceFirstChar { it.uppercase() },
            state = state,
            weightGrams = numeric.getOrNull(0).toNumber()?.takeIf { it > 0.0 && it <= MAX_WEIGHT_GRAMS },
            carbsPer100g = numeric.getOrNull(1).toNumber()?.takeIf { it <= MAX_CARBS_PER_100G }
        )
    }

    private fun String?.toNumber(): Double? =
        this?.let { number.find(it) }?.value?.replace(',', '.')?.toDoubleOrNull()
}
