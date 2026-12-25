package com.example.glucocalculateur.photo

import com.example.glucocalculateur.data.FoodNames
import com.example.glucocalculateur.domain.TextSearch

/**
 * Rapproche un nom donné par l'IA des aliments et recettes de l'application.
 *
 * Volontairement prudent : tous les mots significatifs doivent être présents, et un aliment cuit
 * n'est jamais rapproché d'un aliment cru ou sec (la lentille sèche a près de trois fois plus de glucides
 * que la lentille cuite). Sans correspondance sûre, c'est à l'utilisateur de choisir.
 */
class FoodMatcher<T>(items: List<T>, nameOf: (T) -> String, private val carbsOf: (T) -> Double) {

    /** [ambiguous] : d'autres éléments conviennent aussi, avec des glucides nettement différents. */
    data class Match<T>(val item: T, val ambiguous: Boolean)

    private class Entry<T>(val item: T, val name: String) {
        val key = FoodNames.key(name)
        val head: Set<String> = tokens(name.substringBefore(',')).toSet()
        val all: Set<String> = tokens(name).toSet()
        val state: FoodState? = stateOf(name)
        val flavours: Set<String> = flavour.findAll(TextSearch.normalize(name)).map { stem(it.groupValues[1]) }.toSet()
        val average = "aliment moyen" in key
    }

    private val entries = items.map { Entry(it, nameOf(it)) }

    fun match(name: String, state: FoodState?): Match<T>? {
        val key = FoodNames.key(name)
        entries.firstOrNull { it.key == key }?.let { return Match(it.item, ambiguous = false) }

        val query = tokens(name).filter { it !in optionalWords }
        val head = query.firstOrNull() ?: return null
        val wantedState = state ?: stateOf(name)
        val candidates = entries.filter { entry ->
            head in entry.head &&
                entry.all.containsAll(query) &&
                entry.all.none { it in formWords && it !in query } &&
                compatible(wantedState, entry.state)
        }
        val scores = candidates.associateWith { score(it, query, wantedState) }
        val best = candidates.minWithOrNull(
            compareBy<Entry<T>> { scores.getValue(it) }.thenBy { it.name.length }.thenBy { it.name }
        ) ?: return null
        val carbs = carbsOf(best.item)
        // Les variantes parfumées (« pain au chocolat » pour « pain ») ne rendent pas le résultat douteux.
        val ambiguous = candidates.any { entry ->
            (entry.flavours - query.toSet()).isEmpty() && kotlin.math.abs(carbsOf(entry.item) - carbs) > AMBIGUITY_CARBS
        }
        return Match(best.item, ambiguous)
    }

    private fun score(entry: Entry<T>, query: List<String>, state: FoodState?): Double {
        val extras = entry.all.filter { it !in query && it !in optionalWords }
        var score = extras.sumOf { if (it in entry.flavours) 10.0 else 1.0 }
        if (state != null && entry.state == state) score -= 0.5
        if (entry.average) score -= 1.0
        return score
    }

    private companion object {
        /** Écart (g / 100 g) à partir duquel deux aliments possibles ne sont plus interchangeables. */
        const val AMBIGUITY_CARBS = 5.0

        val notAlphanumeric = Regex("[^a-z0-9]+")
        val flavour = Regex("\\b(?:au|aux|a la)\\s+(?!four\\b|vapeur\\b)([a-z]+)")

        /** Noms composés dont un mot seul désigne un autre aliment. */
        val compounds = listOf(
            Regex("pommes? de terre") to "pommedeterre",
            Regex("patates? douces?") to "patatedouce",
            Regex("petits?[ -]pois") to "petitpois",
            Regex("pois chiches?") to "poischiche",
            Regex("pois casses?") to "poiscasse",
            Regex("noix de coco") to "noixdecoco",
            Regex("fruits? a pain") to "fruitapain",
            Regex("choux?[ -]fleurs?") to "choufleur"
        )

        val cookedWords = setOf(
            "cuit", "cuite", "bouilli", "bouillie", "roti", "rotie", "saute", "sautee", "poele", "poelee", "appertise", "appertisee"
        )
        val rawWords = setOf("cru", "crue")
        val dryWords = setOf("sec", "seche", "sechee", "deshydrate", "deshydratee")

        /** Mots sans effet sur le choix de l'aliment. */
        val optionalWords = cookedWords + rawWords + dryWords + listOf(
            "a", "au", "aux", "de", "du", "des", "d", "l", "la", "le", "en", "et", "ou", "sans", "avec",
            "chair", "peau", "noyau", "pepin", "sel", "ajoute", "aliment", "moyen", "precision", "eau", "vapeur", "four",
            "etouffee", "estime", "estimated", "frais", "fraiche", "maison", "nature", "tranche", "morceau",
            "rondelle", "rape", "rapee", "cube", "grille", "grillee", "artisanal", "artisanale"
        ).map(::stem)

        /** Transformations qui changent les glucides : à ne retenir que si l'IA les cite. */
        val formWords = listOf(
            "farine", "poudre", "puree", "chips", "jus", "graine", "zeste", "concentre", "coulis", "sirop", "germee", "galette", "glace"
        ).map(::stem).toSet()

        fun stem(word: String): String = when {
            // « Pâtes » (le plat) et « pâte » (brisée, feuilletée) sont deux aliments différents.
            word == "pates" -> word
            word.length > 2 && (word.endsWith('s') || word.endsWith('x')) -> word.dropLast(1)
            else -> word
        }

        fun tokens(text: String): List<String> =
            compounds.fold(TextSearch.normalize(text)) { acc, (regex, word) -> acc.replace(regex, word) }
                .split(notAlphanumeric)
                .filter { it.isNotEmpty() }
                .map(::stem)

        fun stateOf(text: String): FoodState? {
            val words = tokens(text)
            return when {
                // Avant « sec » : « Pâtes sèches, cuites » est un aliment cuit.
                words.any { it in cookedWords } -> FoodState.COOKED
                words.any { it in rawWords } -> FoodState.RAW
                words.any { it in dryWords } -> FoodState.DRY
                else -> null
            }
        }

        fun compatible(wanted: FoodState?, actual: FoodState?): Boolean = when {
            actual == null -> true
            wanted == null -> actual != FoodState.DRY
            else -> wanted == actual
        }
    }
}
