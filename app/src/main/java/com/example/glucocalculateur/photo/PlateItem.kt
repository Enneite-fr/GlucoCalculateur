package com.example.glucocalculateur.photo

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** Aliment retenu pour un élément de l'assiette. */
sealed interface PlateSource : Parcelable {
    @Parcelize
    data class Food(val foodId: Long) : PlateSource

    @Parcelize
    data class Recipe(val recipeId: Long) : PlateSource

    /** Aliment absent de l'application, à créer avec une valeur estimée. */
    @Parcelize
    data class New(val name: String, val carbsPer100g: Double) : PlateSource
}

data class PlateItem(val source: PlateSource, val weightGrams: Double)
