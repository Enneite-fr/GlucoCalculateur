package com.example.glucocalculateur.photo

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Ligne du journal : ce que l'IA a proposé ([seen], absent pour un ajout manuel) et ce qui a été retenu. */
data class TrialLogLine(
    val seen: RecognizedFood?,
    val keptName: String?,
    val keptCarbsPer100g: Double?,
    val keptWeightGrams: Double?,
    val weightChecked: Boolean
)

/**
 * Journal d'essai (CSV), conservé dans l'espace privé de l'application : il permet de comparer
 * les propositions de l'IA aux valeurs corrigées. Il ne sort du téléphone que si l'utilisateur le partage.
 */
class PhotoTrialLog(context: Context) {
    private val file = File(context.filesDir, "essai-photo.csv")

    fun read(): String? = file.takeIf { it.exists() }?.readText()

    fun append(model: String, durationMillis: Long, lines: List<TrialLogLine>) {
        if (!file.exists()) file.writeText(HEADER)
        val time = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString()
        file.appendText(lines.joinToString("") { format(time, model, durationMillis, it) })
    }

    companion object {
        internal const val HEADER = "date;modele;duree_ms;ia_nom;ia_etat;ia_poids;ia_glucides_100g;" +
            "retenu_nom;retenu_glucides_100g;retenu_poids;poids_verifie\n"

        internal fun format(time: String, model: String, durationMillis: Long, line: TrialLogLine): String = listOf(
            time, model, durationMillis,
            line.seen?.name, line.seen?.state, line.seen?.weightGrams, line.seen?.carbsPer100g,
            line.keptName, line.keptCarbsPer100g, line.keptWeightGrams, if (line.weightChecked) "oui" else "non"
        ).joinToString(";", postfix = "\n") { it?.toString().orEmpty().replace(Regex("[;\r\n\"]"), " ") }
    }
}
