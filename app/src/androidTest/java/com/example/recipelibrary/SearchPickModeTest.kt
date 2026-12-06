package com.example.recipelibrary

import androidx.compose.material.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.recipelibrary.data.Recipe
import com.example.recipelibrary.ui.SearchPick
import com.example.recipelibrary.ui.SearchScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Page Recherche en mode « choix » pour le menu (spec 004, US5, T021). */
@RunWith(AndroidJUnit4::class)
class SearchPickModeTest {

    @get:Rule
    val rule = createComposeRule()

    private val recipes = listOf(
        Recipe(id = "quiche", title = "Quiche lorraine", category = "Plats",
            tags = listOf("rapide"), ingredients = listOf("3 oeufs", "200 g de lardons")),
        Recipe(id = "mousse", title = "Mousse au chocolat", category = "Desserts",
            tags = listOf("chocolat"), ingredients = listOf("200 g chocolat", "4 oeufs")),
        Recipe(id = "soupe", title = "Soupe de légumes", category = "Soupes",
            tags = listOf("healthy"), ingredients = listOf("Carottes", "Poireaux"))
    )

    private val picked = mutableListOf<String>()
    private var cancelled = 0

    private fun show(pick: SearchPick?) {
        rule.setContent {
            MaterialTheme {
                SearchScreen(
                    recipes = recipes,
                    onRecipeClick = { picked += it.id },
                    onBack = {},
                    pick = pick,
                    onCancel = { cancelled++ }
                )
            }
        }
    }

    private fun search(text: String) {
        rule.onNode(hasSetTextAction()).performTextInput(text)
        rule.waitForIdle()
    }

    @Test fun pickMode_showsBannerWithLabelAndCancel() {
        show(SearchPick("Choisis une recette pour le menu"))
        rule.onNodeWithTag("pick_banner").assertIsDisplayed()
        rule.onNodeWithTag("pick_label", useUnmergedTree = true).assertTextEquals("Choisis une recette pour le menu")
        rule.onNodeWithTag("pick_cancel").assertIsDisplayed()
        // la recherche habituelle est là
        rule.onNodeWithText("Parcourir par catégorie").assertIsDisplayed()
    }

    @Test fun pickMode_clickResult_callsOnRecipeClickOnce() {
        show(SearchPick("Choisis une recette pour le menu"))
        search("quiche")
        rule.onNodeWithTag("search_result_quiche").assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(listOf("quiche"), picked)
        assertEquals(0, cancelled)
    }

    @Test fun pickMode_cancel_addsNothing() {
        show(SearchPick("Choisis une recette pour le menu"))
        search("quiche")
        rule.onNodeWithTag("pick_cancel").performClick()
        rule.waitForIdle()
        assertEquals(1, cancelled)
        assertEquals(emptyList<String>(), picked)
    }

    @Test fun pickMode_recipeAlreadyInMenu_flagged_butStillPickable() {
        show(SearchPick("Choisis une recette pour le menu", alreadyInMenu = setOf("mousse")))
        search("oeufs") // recherche par ingrédient : quiche et mousse
        rule.onNodeWithTag("pick_in_menu_mousse", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("pick_in_menu_quiche", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("search_result_mousse").performClick()
        rule.waitForIdle()
        assertEquals(listOf("mousse"), picked)
    }

    @Test fun pickMode_searchByTagStillWorks() {
        show(SearchPick("Choisis une recette pour le menu"))
        search("healthy")
        rule.onNodeWithTag("search_result_soupe").assertIsDisplayed()
        rule.onNodeWithTag("search_result_quiche").assertDoesNotExist()
    }

    @Test fun normalMode_noBanner_noBadge() {
        show(null)
        rule.onNodeWithTag("pick_banner").assertDoesNotExist()
        rule.onNodeWithTag("pick_cancel").assertDoesNotExist()
        search("quiche")
        rule.onNodeWithTag("pick_in_menu_quiche", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("search_result_quiche").performClick()
        rule.waitForIdle()
        assertEquals(listOf("quiche"), picked)
    }
}
