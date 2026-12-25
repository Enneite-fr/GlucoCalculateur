package com.example.glucocalculateur.data.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class CsvCodecTest {

    @Test
    fun excelFileWithBomHeaderAndDecimalComma() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "Nom;Glucides\r\nPomme;12,5\r\n\"Pâte; fraîche\";30\r\n".toByteArray(Charsets.UTF_8)
        val parsed = CsvCodec.parseFoods(TextDecoding.decode(bytes))
        assertEquals(listOf(FoodRow("Pomme", 12.5), FoodRow("Pâte; fraîche", 30.0)), parsed.rows)
        assertTrue(parsed.issues.isEmpty())
    }

    @Test
    fun bomDoesNotSurviveWithoutHeader() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Pomme;12".toByteArray()
        assertEquals("Pomme", CsvCodec.parseFoods(TextDecoding.decode(bytes)).rows.single().name)
    }

    @Test
    fun latin1FallbackKeepsAccents() {
        val bytes = "Pâté;1,5\nÉpinard;2\n".toByteArray(Charsets.ISO_8859_1)
        val rows = CsvCodec.parseFoods(TextDecoding.decode(bytes)).rows
        assertEquals(listOf("Pâté", "Épinard"), rows.map { it.name })
    }

    @Test
    fun invalidLinesAreReportedWithLineNumbers() {
        val text = "Pomme;12\nPoire\nKiwi;abc\nFraise;150\n# commentaire\n\n  Banane ; 20  "
        val parsed = CsvCodec.parseFoods(text)
        assertEquals(listOf(FoodRow("Pomme", 12.0), FoodRow("Banane", 20.0)), parsed.rows)
        assertEquals(listOf(2, 3, 4), parsed.issues.map { it.line })
        assertEquals(
            listOf(ImportIssue.Type.MALFORMED_LINE, ImportIssue.Type.INVALID_NUMBER, ImportIssue.Type.INVALID_NUMBER),
            parsed.issues.map { it.type }
        )
    }

    @Test
    fun wholeLineQuotedAsInOldExports() {
        assertEquals(FoodRow("Pomme", 12.0), CsvCodec.parseFoods("\"Pomme;12\"").rows.single())
    }

    @Test
    fun recipesParse() {
        val parsed = CsvCodec.parseRecipes("Recette;Ingrédient;Poids\nGratin;Pomme de terre;500\nGratin;Crème;0\n")
        assertEquals(listOf(RecipeRow("Gratin", "Pomme de terre", 500.0)), parsed.rows)
        assertEquals(1, parsed.issues.size)
    }

    @Test
    fun writeThenReadRoundTrip() {
        val foods = listOf(FoodRow("Pomme", 12.5), FoodRow("Sauce \"maison\"; tomate", 7.0))
        val text = CsvCodec.writeFoods(foods, listOf("Aliment", "Glucides"), ',')
        assertTrue(text.startsWith("\uFEFFAliment;Glucides\r\n"))
        assertTrue(text.contains("Pomme;12,5\r\n"))
        assertEquals(foods, CsvCodec.parseFoods(TextDecoding.decode(text.toByteArray())).rows)

        val recipes = listOf(RecipeRow("Gratin", "Crème", 200.0))
        val recipeText = CsvCodec.writeRecipes(recipes, listOf("R", "I", "P"), '.')
        assertEquals(recipes, CsvCodec.parseRecipes(recipeText).rows)
    }

    @Test
    fun mealsAreWrittenOneLinePerItemInLocalTime() {
        // 2026-11-11T23:30Z : déjà le lendemain à Paris.
        val meals = listOf(
            BackupMeal(
                "Dîner; tardif", 1_794_439_800_000L,
                listOf(
                    BackupMealItem(recipeName = "Pain", label = "Pain", carbsPer100g = 130.0 / 3, weightGrams = 150.0),
                    BackupMealItem(label = "Ancien aliment", weightGrams = 12.5)
                )
            )
        )
        val header = listOf("Date", "Heure", "Repas", "Élément", "Poids", "Glucides pour 100 g", "Glucides")
        assertEquals(
            "\uFEFFDate;Heure;Repas;Élément;Poids;Glucides pour 100 g;Glucides\r\n" +
                "2026-11-12;00:30;\"Dîner; tardif\";Pain;150;43,33;65\r\n" +
                "2026-11-12;00:30;\"Dîner; tardif\";Ancien aliment;12,5;;\r\n",
            CsvCodec.writeMeals(meals, header, ',', ZoneId.of("Europe/Paris"))
        )
    }

    private val paris = ZoneId.of("Europe/Paris")

    private fun item(name: String, weight: Double, carbs: Double?) =
        BackupMealItem(foodName = name, recipeName = name, label = name, carbsPer100g = carbs, weightGrams = weight)

    @Test
    fun exportedMealsAreReadBack() {
        val meals = listOf(
            BackupMeal("Dîner; tardif", 1_794_439_800_000L, listOf(item("Pain", 150.0, 43.33), item("Eau", 12.5, null))),
            BackupMeal("Collation", 1_794_439_800_000L, listOf(item("Pomme", 100.0, 12.0)))
        )
        val header = listOf("Date", "Heure", "Repas", "Élément", "Poids", "Glucides pour 100 g", "Glucides")
        val parsed = CsvCodec.parseMeals(CsvCodec.writeMeals(meals, header, ',', paris), monthFirst = false, zone = paris)
        assertEquals(meals, parsed.rows)
        assertTrue(parsed.issues.isEmpty())
    }

    @Test
    fun mealDatesRewrittenBySpreadsheets() {
        fun dates(text: String, monthFirst: Boolean) = CsvCodec.parseMeals(text, monthFirst, ZoneId.of("UTC")).rows
            .map { java.time.Instant.ofEpochMilli(it.timestamp).toString() }

        val ambiguous = "05/11/2026;12:30:00;Midi;Pomme;100"
        assertEquals(listOf("2026-11-05T12:30:00Z"), dates(ambiguous, monthFirst = false))
        assertEquals(listOf("2026-05-11T12:30:00Z"), dates(ambiguous, monthFirst = true))
        // Une seule date sans ambiguïté fixe l'ordre de tout le fichier.
        assertEquals(
            listOf("2026-11-05T12:30:00Z", "2026-11-25T13:05:00Z"),
            dates("$ambiguous\n25/11/26;1:05 PM;Midi;Pomme;100", monthFirst = true)
        )
        assertTrue(FileDates.isMonthFirst(Locale.US))
        assertEquals(false, FileDates.isMonthFirst(Locale.FRANCE))
    }

    @Test
    fun mealWithAnInvalidLineIsSkippedEntirely() {
        val text = "Date;Heure;Repas;Élément;Poids;Glucides pour 100 g\n" +
            "2026-11-11;12:30;Midi;Pomme;100;12\n" +
            "2026-11-11;12:30;midi;Pain;abc;50\n" +
            "2026-11-11;19:00;Soir;Riz;200;28\n" +
            "2026-02-30;19:00;Soir;Riz;200;28\n" +
            "2026-11-12;19:00;Soir;Riz;200;150"
        val parsed = CsvCodec.parseMeals(text, monthFirst = false, zone = paris)
        assertEquals(listOf(listOf(item("Riz", 200.0, 28.0))), parsed.rows.map { it.items })
        assertEquals(
            listOf(3 to ImportIssue.Type.INVALID_NUMBER, 5 to ImportIssue.Type.MALFORMED_LINE, 6 to ImportIssue.Type.INVALID_NUMBER),
            parsed.issues.map { it.line to it.type }
        )
    }

    @Test
    fun numbers() {
        assertEquals(1234.5, FileNumbers.parse(" 1 234,5 ")!!, 1e-9)
        assertEquals(null, FileNumbers.parse("NaN"))
        assertEquals("12,5", FileNumbers.format(12.50, ','))
        assertEquals("100", FileNumbers.format(100.0, ','))
        assertEquals("0.001", FileNumbers.format(0.001, '.'))
    }
}
