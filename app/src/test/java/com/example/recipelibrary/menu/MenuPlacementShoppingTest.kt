package com.example.recipelibrary.menu

import com.example.recipelibrary.data.Recipe
import com.example.recipelibrary.data.menu.MenuEntry
import com.example.recipelibrary.nutrition.TestFoods
import com.example.recipelibrary.ui.MenuViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La liste de courses ne dépend ni du jour ni du repas (spec 004, FR-006, SC-005), avec la vraie table d'aliments. */
class MenuPlacementShoppingTest {

    private val crepes = Recipe(
        id = "crepes", title = "Crêpes", servings = 4, servingsSource = Recipe.SERVINGS_USER,
        ingredients = listOf("250 g de farine", "4 oeufs", "50 cl de lait", "1 noix de beurre")
    )
    private val quiche = Recipe(
        id = "quiche", title = "Quiche", servings = 6, servingsSource = Recipe.SERVINGS_USER,
        ingredients = listOf("3 oeufs", "200 g de lardons", "20 cl de crème fraîche")
    )
    private val salade = Recipe(id = "salade", title = "Salade", ingredients = listOf("1 salade verte", "2 tomates"))
    private val byId = listOf(crepes, quiche, salade).associateBy { it.id }

    private fun entry(id: String, recipe: String, servings: Int?, day: Int? = null, meal: Int? = null, pos: Int = 0) =
        MenuEntry(id = id, recipeId = recipe, servings = servings, times = 2, day = day, meal = meal, position = pos, createdAt = pos.toLong())

    private fun shopping(entries: List<MenuEntry>) = MenuViewModel.buildList(entries, byId, TestFoods.table)

    private val unplaced = listOf(
        entry("a", "crepes", 8, pos = 0), entry("b", "quiche", 6, pos = 1), entry("c", "salade", null, pos = 2), entry("d", "crepes", 2, pos = 3)
    )

    @Test fun listIsNotEmpty_soTheComparisonMeansSomething() {
        assertTrue(shopping(unplaced).isNotEmpty())
    }

    @Test fun allPlaced_sameShoppingList() {
        val placed = unplaced.mapIndexed { i, e -> e.copy(day = i % 7 + 1, meal = i % 3 + 1) }
        assertEquals(shopping(unplaced), shopping(placed))
    }

    @Test fun mixed_sameShoppingList() {
        val mixed = listOf(
            unplaced[0].copy(day = 3, meal = 3), unplaced[1].copy(day = 3),
            unplaced[2], unplaced[3].copy(day = 7, meal = 1)
        )
        assertEquals(shopping(unplaced), shopping(mixed))
    }

    @Test fun movedToAnotherCell_orBackToUnplaced_sameShoppingList() {
        val base = unplaced.map { it.copy(day = 2, meal = 2) }
        val moved = base.map { it.copy(day = 5, meal = 3) }
        val cleared = base.map { it.copy(day = null, meal = null) }
        assertEquals(shopping(base), shopping(moved))
        assertEquals(shopping(base), shopping(cleared))
        assertEquals(shopping(unplaced), shopping(cleared))
    }

    @Test fun sameRecipeInTwoCells_countedTwice_likeTwoUnplacedEntries() {
        val two = listOf(entry("x", "quiche", 6, pos = 0), entry("y", "quiche", 6, pos = 1))
        val twoPlaced = listOf(two[0].copy(day = 3, meal = 3), two[1].copy(day = 4, meal = 1))
        val one = shopping(listOf(entry("x", "quiche", 6)))
        assertEquals(shopping(two), shopping(twoPlaced))
        assertTrue(shopping(two) != one)
    }
}
