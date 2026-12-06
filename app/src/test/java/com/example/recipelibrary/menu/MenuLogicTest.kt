package com.example.recipelibrary.menu

import com.example.recipelibrary.data.Recipe
import com.example.recipelibrary.data.menu.MenuEntry
import com.example.recipelibrary.data.menu.MenuLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Règles du menu (spec 002, T010). */
class MenuLogicTest {

    private val withServings = Recipe(id = "a", title = "Crêpes", servings = 4, servingsSource = Recipe.SERVINGS_USER)
    private val noServings = Recipe(id = "b", title = "Quiche")

    @Test fun defaultServings_recipeThenEstimateThenNull() {
        assertEquals(4, MenuLogic.defaultServings(withServings, estimated = 6))
        assertEquals(6, MenuLogic.defaultServings(noServings, estimated = 6))
        assertNull(MenuLogic.defaultServings(noServings, estimated = null))
        assertNull(MenuLogic.defaultServings(noServings, estimated = 0))
        assertEquals(1, MenuEntry(recipeId = "b").times)
    }

    @Test fun factor_servingsRatioElseTimes() {
        assertEquals(2.0, MenuLogic.factor(MenuEntry(recipeId = "a", servings = 8), 4), 1e-9)
        assertEquals(0.5, MenuLogic.factor(MenuEntry(recipeId = "a", servings = 2), 4), 1e-9)
        assertEquals(1.0, MenuLogic.factor(MenuEntry(recipeId = "b", servings = null), null), 1e-9)
        assertEquals(3.0, MenuLogic.factor(MenuEntry(recipeId = "b", servings = null, times = 3), null), 1e-9)
        // Parts prévues mais recette sans parts : le nombre de fois s'applique
        assertEquals(2.0, MenuLogic.factor(MenuEntry(recipeId = "b", servings = 6, times = 2), null), 1e-9)
    }

    @Test fun bounds() {
        assertTrue(MenuLogic.isValidTimes(1)); assertTrue(MenuLogic.isValidTimes(10))
        assertFalse(MenuLogic.isValidTimes(0)); assertFalse(MenuLogic.isValidTimes(11))
        assertTrue(MenuLogic.isValidServings(1)); assertTrue(MenuLogic.isValidServings(100))
        assertFalse(MenuLogic.isValidServings(0)); assertFalse(MenuLogic.isValidServings(101)); assertFalse(MenuLogic.isValidServings(null))
    }

    @Test fun groupByDay_mondayToSundayThenNoDay() {
        val e = listOf(
            MenuEntry(id = "1", recipeId = "a", day = null, position = 0),
            MenuEntry(id = "2", recipeId = "a", day = 7, position = 1),
            MenuEntry(id = "3", recipeId = "b", day = 1, position = 2),
            MenuEntry(id = "4", recipeId = "b", day = 7, position = 3),
            MenuEntry(id = "5", recipeId = "b", day = null, position = 4)
        )
        val g = MenuLogic.groupByDay(e.shuffled(java.util.Random(1)))
        assertEquals(listOf(1, 7, null), g.map { it.day })
        assertEquals(listOf(listOf("3"), listOf("2", "4"), listOf("1", "5")), g.map { gr -> gr.entries.map { it.id } })
        assertEquals("Lundi", MenuLogic.dayName(1))
        assertEquals("Dimanche", MenuLogic.dayName(7))
        assertEquals("Sans jour", MenuLogic.dayName(null))
        assertEquals(emptyList<Any>(), MenuLogic.groupByDay(emptyList()))
    }

    // ── Spec 004, US5 : bandeau du mode « choix » (T020) ──

    @Test fun pickBanner_withoutCell() {
        assertEquals("Choisis une recette pour le menu", MenuLogic.pickBannerLabel(null, null))
    }

    @Test fun pickBanner_dayAndMeal() {
        assertEquals("Choisis une recette pour Mercredi · Soir", MenuLogic.pickBannerLabel(3, 3))
        assertEquals("Choisis une recette pour Lundi · Petit-déjeuner", MenuLogic.pickBannerLabel(1, 1))
    }

    @Test fun pickBanner_dayOnly() {
        assertEquals("Choisis une recette pour Mercredi", MenuLogic.pickBannerLabel(3, null))
    }

    @Test fun pickBanner_invalidValuesIgnored() {
        assertEquals("Choisis une recette pour le menu", MenuLogic.pickBannerLabel(0, 2))
        assertEquals("Choisis une recette pour le menu", MenuLogic.pickBannerLabel(8, 2))
        assertEquals("Choisis une recette pour le menu", MenuLogic.pickBannerLabel(-1, -1))
        assertEquals("Choisis une recette pour Mardi", MenuLogic.pickBannerLabel(2, 4))
        assertEquals("Choisis une recette pour Mardi", MenuLogic.pickBannerLabel(2, -1))
    }

    // ── Spec 004 : repas, placement, semaine (T004) ──

    private fun e(id: String, day: Int? = null, meal: Int? = null, position: Int = 0, createdAt: Long = 0) =
        MenuEntry(id = id, recipeId = "r$id", day = day, meal = meal, position = position, createdAt = createdAt)

    @Test fun mealName_knownAndUnknown() {
        assertEquals("Petit-déjeuner", MenuLogic.mealName(1))
        assertEquals("Midi", MenuLogic.mealName(2))
        assertEquals("Soir", MenuLogic.mealName(3))
        assertNull(MenuLogic.mealName(null))
        assertNull(MenuLogic.mealName(0))
        assertNull(MenuLogic.mealName(4))
    }

    @Test fun dayMealLabel_dayMealOrNone() {
        assertEquals("Lundi · Midi", MenuLogic.dayMealLabel(1, 2))
        assertEquals("Lundi", MenuLogic.dayMealLabel(1, null))
        assertEquals("Sans jour", MenuLogic.dayMealLabel(null, null))
        // un repas sans jour n'existe pas : ignoré
        assertEquals("Sans jour", MenuLogic.dayMealLabel(null, 2))
        // valeurs invalides ignorées
        assertEquals("Lundi", MenuLogic.dayMealLabel(1, 9))
        assertEquals("Sans jour", MenuLogic.dayMealLabel(8, 2))
    }

    @Test fun normalizePlacement_rules() {
        assertEquals(3 to 2, MenuLogic.normalizePlacement(3, 2))
        assertEquals(3 to null, MenuLogic.normalizePlacement(3, null))
        // FR-002 : pas de repas sans jour
        assertEquals(null to null, MenuLogic.normalizePlacement(null, 2))
        // jour invalide : sans jour, donc sans repas
        assertEquals(null to null, MenuLogic.normalizePlacement(0, 2))
        assertEquals(null to null, MenuLogic.normalizePlacement(8, 2))
        // repas invalide : ignoré, le jour reste
        assertEquals(3 to null, MenuLogic.normalizePlacement(3, 0))
        assertEquals(3 to null, MenuLogic.normalizePlacement(3, 4))
    }

    @Test fun groupByDay_sortsByMealInsideADay_thenPosition() {
        val g = MenuLogic.groupByDay(listOf(
            e("sans", day = 1, meal = null, position = 0),
            e("soir", day = 1, meal = 3, position = 1),
            e("pdj", day = 1, meal = 1, position = 2),
            e("midi2", day = 1, meal = 2, position = 4),
            e("midi1", day = 1, meal = 2, position = 3)
        ))
        assertEquals(listOf("pdj", "midi1", "midi2", "soir", "sans"), g.single().entries.map { it.id })
    }

    @Test fun groupByDay_mealOfNoDayEntryDoesNotChangeItsGroup() {
        val g = MenuLogic.groupByDay(listOf(e("a", day = null, meal = 2), e("b", day = 2)))
        assertEquals(listOf(2, null), g.map { it.day })
    }

    @Test fun groupByWeek_exampleOfTheSpec() {
        val plan = MenuLogic.groupByWeek(listOf(
            e("quiche", day = 1, meal = 2), e("soupe", day = 1, meal = 3),
            e("crepes", day = 2, meal = null), e("salade", day = null)
        ))
        assertEquals(listOf("quiche"), plan.cells[1 to 2]!!.map { it.id })
        assertEquals(listOf("soupe"), plan.cells[1 to 3]!!.map { it.id })
        assertEquals(listOf("crepes"), plan.noMeal[2]!!.map { it.id })
        assertEquals(listOf("salade"), plan.unplaced.map { it.id })
    }

    @Test fun groupByWeek_everyEntryExactlyOnce_evenWithImpossibleData() {
        val all = listOf(
            e("a", 1, 1), e("b", 1, 1), e("c", 7, 3), e("d", 3, null), e("e", null, null),
            e("f", null, 2),      // état impossible : repas sans jour
            e("g", 0, 2),         // jour hors limites
            e("h", 9, null),      // jour hors limites
            e("i", 2, 4),         // repas hors limites : sur la ligne du jour
            e("j", 2, 0)
        )
        val plan = MenuLogic.groupByWeek(all)
        val seen = plan.cells.values.flatten() + plan.noMeal.values.flatten() + plan.unplaced
        assertEquals(all.map { it.id }.sorted(), seen.map { it.id }.sorted())
        assertEquals(all.size, seen.size)
        assertEquals(listOf("e", "f", "g", "h"), plan.unplaced.map { it.id }.sorted())
        assertEquals(listOf("i", "j"), plan.noMeal[2]!!.map { it.id }.sorted())
        assertEquals(listOf("d"), plan.noMeal[3]!!.map { it.id })
    }

    @Test fun groupByWeek_orderPositionThenCreatedAt_sameRecipeTwiceInACell() {
        val plan = MenuLogic.groupByWeek(listOf(
            MenuEntry(id = "x2", recipeId = "q", day = 4, meal = 3, position = 1, createdAt = 5),
            MenuEntry(id = "x1", recipeId = "q", day = 4, meal = 3, position = 1, createdAt = 2),
            MenuEntry(id = "x0", recipeId = "q", day = 4, meal = 3, position = 0, createdAt = 9)
        ))
        assertEquals(listOf("x0", "x1", "x2"), plan.cells[4 to 3]!!.map { it.id })
        assertEquals(3, plan.cells[4 to 3]!!.count { it.recipeId == "q" })
    }

    @Test fun groupByWeek_emptyMenu() {
        val plan = MenuLogic.groupByWeek(emptyList())
        assertTrue(plan.cells.isEmpty() && plan.noMeal.isEmpty() && plan.unplaced.isEmpty())
    }
}
