package com.example.recipelibrary.menu

import com.example.recipelibrary.ui.defaultMeal
import org.junit.Assert.assertEquals
import org.junit.Test

/** Repas proposé d'office dans la fenêtre « Ajouter une recette » de la vue Semaine (spec 004). */
class AddWhenTest {
    @Test fun morning_breakfast() { assertEquals(1, defaultMeal(0)); assertEquals(1, defaultMeal(9)) }
    @Test fun daytime_lunch() { assertEquals(2, defaultMeal(10)); assertEquals(2, defaultMeal(15)) }
    @Test fun evening_dinner() { assertEquals(3, defaultMeal(16)); assertEquals(3, defaultMeal(23)) }
}
