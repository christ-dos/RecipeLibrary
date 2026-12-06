package com.example.recipelibrary

import androidx.activity.ComponentActivity
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.recipelibrary.data.Recipe
import com.example.recipelibrary.data.menu.MenuEntry
import com.example.recipelibrary.ui.MenuActions
import com.example.recipelibrary.ui.MenuScreen
import com.example.recipelibrary.ui.MenuViewMode
import com.example.recipelibrary.ui.ShoppingActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Vue Semaine et placement des recettes (spec 004, US1, US2, US3, US4). Le menu est tenu en mémoire par le test. */
@RunWith(AndroidJUnit4::class)
class MenuWeekViewTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val recipes = listOf(
        Recipe(id = "quiche", title = "Quiche lorraine", servings = 6, servingsSource = Recipe.SERVINGS_USER),
        Recipe(id = "soupe", title = "Soupe de légumes", servings = 4, servingsSource = Recipe.SERVINGS_USER),
        Recipe(id = "crepes", title = "Crêpes", servings = 4, servingsSource = Recipe.SERVINGS_USER),
        Recipe(id = "salade", title = "Salade verte"),
        Recipe(id = "long", title = "Gratin dauphinois aux champignons des bois et à la crème fraîche épaisse du fermier voisin, servi bien chaud", servings = 4, servingsSource = Recipe.SERVINGS_USER)
    )
    private val entries = mutableStateListOf<MenuEntry>()
    private val view = mutableStateOf(MenuViewMode.WEEK)

    private val picks = mutableListOf<Pair<Int?, Int?>>()
    private val placed = mutableListOf<Triple<String, Int?, Int?>>()
    private val opened = mutableListOf<String>()
    private var clearedDays = 0
    /** Appels qui toucheraient à la liste de courses : doivent rester à zéro (US3, FR-006). */
    private var shoppingCalls = 0

    private fun e(id: String, recipe: String, day: Int? = null, meal: Int? = null, servings: Int? = 4, pos: Int = entries.size) =
        MenuEntry(id = id, recipeId = recipe, servings = servings, day = day, meal = meal, position = pos, createdAt = pos.toLong())

    private fun update(id: String, f: (MenuEntry) -> MenuEntry) {
        val i = entries.indexOfFirst { it.id == id }
        entries[i] = f(entries[i])
    }

    private fun show(recipeList: List<Recipe> = recipes) {
        rule.setContent {
            MaterialTheme {
                MenuScreen(
                    entries = entries.toList(),
                    recipesById = recipeList.associateBy { it.id },
                    allRecipes = recipeList,
                    shopping = emptyList(),
                    viewMode = view.value,
                    onViewMode = { view.value = it },
                    actions = MenuActions(
                        onPickRecipe = { d, m -> picks += d to m },
                        onServings = { id, s -> update(id) { it.copy(servings = s) } },
                        onTimes = { id, t -> update(id) { it.copy(times = t) } },
                        // Comme MenuDao.setDay : « Sans jour » efface le repas
                        onDay = { id, d -> update(id) { it.copy(day = d, meal = if (d == null) null else it.meal) } },
                        onPlace = { id, d, m ->
                            placed += Triple(id, d, m)
                            update(id) { it.copy(day = d, meal = if (d == null) null else m) }
                        },
                        onClearDays = { clearedDays++; entries.replaceAll { it.copy(day = null, meal = null) } },
                        onRemove = { id -> entries.removeAll { it.id == id } },
                        onClear = { entries.clear() },
                        onOpenRecipe = { opened += it.id }
                    ),
                    shoppingActions = ShoppingActions(
                        onCheck = { _, _ -> shoppingCalls++ },
                        onAddExtra = { shoppingCalls++ },
                        onEditExtra = { _, _ -> shoppingCalls++ },
                        onExtraChecked = { _, _ -> shoppingCalls++ },
                        onRemoveExtra = { shoppingCalls++ },
                        onShare = { shoppingCalls++ },
                        onChronodrive = { shoppingCalls++ }
                    )
                )
            }
        }
        rule.waitForIdle()
    }

    private fun top(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top
    private fun bounds(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** Ouvre le détail d'un jour dans la bande (spec 004 : un seul jour ouvert à la fois). */
    private fun openDay(d: Int) {
        rule.onNodeWithTag("week_day_$d").performClick()
        rule.waitForIdle()
    }

    /** L'entrée est affichée sous l'en-tête du repas [meal] (et avant le suivant) dans le détail du jour. */
    private fun assertUnderMeal(entryId: String, meal: Int) {
        val t = top("week_entry_$entryId")
        assertTrue("entrée $entryId au-dessus du repas $meal", t > top("week_meal_$meal"))
        if (meal < 3) assertTrue("entrée $entryId sous le repas ${meal + 1}", t < top("week_meal_${meal + 1}"))
    }

    private fun sampleMenu() {
        entries += e("quiche", "quiche", day = 1, meal = 2)
        entries += e("soupe", "soupe", day = 1, meal = 3)
        entries += e("crepes", "crepes", day = 2, meal = null)
        entries += e("salade", "salade", day = null, servings = null)
    }

    // ── US1 : voir son menu en semaine ─────────────────────────────────────

    @Test fun week_exampleOfTheSpec() {
        sampleMenu(); show()
        openDay(1)
        assertUnderMeal("quiche", 2)
        assertUnderMeal("soupe", 3)
        rule.onNodeWithTag("week_entry_quiche").assertTextEquals("Quiche lorraine")
        // Crêpes : mardi, « Sans repas »
        openDay(2)
        rule.onNodeWithTag("week_nomeal_2").assertExists()
        rule.onNodeWithTag("week_entry_crepes").assertTextEquals("Crêpes")
        // Salade : « À placer », visible quel que soit le jour ouvert
        rule.onNodeWithTag("week_unplaced").assertExists()
        rule.onNodeWithTag("week_entry_salade").assertTextEquals("Salade verte")
        rule.onNodeWithTag("week_empty").assertDoesNotExist()
    }

    @Test fun strip_checksMarkTheFilledDays() {
        sampleMenu(); show()
        fun check(d: Int) = rule.onNodeWithTag("week_check_$d", useUnmergedTree = true)
        check(1).assertTextEquals("✓")
        check(2).assertTextEquals("✓")   // jour sans repas : rempli aussi
        check(3).assertTextEquals(" ")
        check(7).assertTextEquals(" ")
    }

    @Test fun strip_oneDayOpenAtATime_detailReplaced() {
        sampleMenu(); show()
        openDay(1)
        rule.onNodeWithTag("week_day_1").assertIsSelected()
        rule.onNodeWithTag("week_entry_quiche").assertExists()
        openDay(2)
        rule.onNodeWithTag("week_day_2").assertIsSelected()
        rule.onNodeWithTag("week_day_1").assertIsNotSelected()
        rule.onNodeWithTag("week_entry_quiche").assertDoesNotExist()
        rule.onNodeWithTag("week_entry_crepes").assertExists()
    }

    @Test fun switch_listAndWeek_showSameRecipes() {
        sampleMenu(); view.value = MenuViewMode.LIST; show()
        rule.onNodeWithTag("view_list").assertIsSelected()
        rule.onNodeWithTag("view_week").assertIsNotSelected()
        listOf("quiche", "soupe", "crepes", "salade").forEach {
            rule.onNodeWithTag("menu_list").performScrollToNode(hasTestTag("entry_$it"))
            rule.onNodeWithTag("entry_$it").assertExists()
        }
        rule.onNodeWithTag("view_week").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("view_week").assertIsSelected()
        openDay(1); listOf("quiche", "soupe").forEach { rule.onNodeWithTag("week_entry_$it").assertExists() }
        openDay(2); rule.onNodeWithTag("week_entry_crepes").assertExists()
        rule.onNodeWithTag("week_entry_salade").assertExists()
        rule.onNodeWithTag("view_list").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("menu_list").assertExists()
        rule.onNodeWithTag("week_strip").assertDoesNotExist()
    }

    @Test fun week_everyEntryVisibleSomewhere_evenWithOddData() {
        entries += e("a", "quiche", day = null, meal = 2)   // repas sans jour : état impossible
        entries += e("b", "soupe", day = 9, meal = 1)       // jour hors limites
        entries += e("c", "crepes", day = 3, meal = 7)      // repas hors limites
        entries += e("d", "salade", day = 4, meal = 0)
        show()
        listOf("a", "b").forEach { rule.onNodeWithTag("week_entry_$it").assertExists() }
        rule.onNodeWithTag("week_unplaced").assertExists()
        openDay(3); rule.onNodeWithTag("week_nomeal_3").assertExists(); rule.onNodeWithTag("week_entry_c").assertExists()
        openDay(4); rule.onNodeWithTag("week_nomeal_4").assertExists(); rule.onNodeWithTag("week_entry_d").assertExists()
    }

    @Test fun week_manyRecipesInOneMeal_allVisible() {
        entries += e("x1", "quiche", day = 3, meal = 3)
        entries += e("x2", "soupe", day = 3, meal = 3)
        entries += e("x3", "crepes", day = 3, meal = 3)
        show(); openDay(3)
        listOf("x1", "x2", "x3").forEach { assertUnderMeal(it, 3) }
    }

    @Test fun week_emptyMenu_showsMessage_stripAndThreeMeals() {
        show()
        rule.onNodeWithTag("week_empty").assertTextEquals("Touche un jour pour voir son menu, puis le bouton + pour ajouter une recette")
        for (d in 1..7) rule.onNodeWithTag("week_day_$d").assertExists()
        for (m in 1..3) rule.onNodeWithTag("week_meal_$m").assertExists()
        val strip = bounds("week_strip")
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("la bande déborde de l'écran : $strip / $root", strip.left >= root.left - 1 && strip.right <= root.right + 1)
        rule.onNodeWithTag("week_unplaced").assertDoesNotExist()
    }

    /** Jour ouvert au départ : aujourd'hui. */
    private fun selectedDay(): Int = (1..7).first {
        rule.onNodeWithTag("week_day_$it").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true
    }

    @Test fun week_opensOnToday() {
        show()
        val today = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1
        assertEquals(today, selectedDay())
    }

    @Test fun week_deletedRecipe_isShown() {
        entries += e("ghost", "inconnue", day = 5, meal = 2)
        show(); openDay(5)
        rule.onNodeWithTag("week_entry_ghost").assertTextEquals("Recette supprimée")
    }

    @Test fun week_longTitle_isShortened() {
        entries += e("l", "long", day = 6, meal = 1)
        show(); openDay(6)
        val b = bounds("week_entry_l")
        assertTrue("titre trop haut : ${b.height}", b.height < 110f * rule.density.density)
        assertUnderMeal("l", 1)
    }

    @Test fun week_trashOnTheCard_removesWithoutOpeningTheSheet() {
        entries += e("q", "quiche", day = 3, meal = 3)
        entries += e("s", "soupe", day = 3, meal = 3)
        show(); openDay(3)
        rule.onNodeWithTag("week_remove_q").performClick()
        rule.waitForIdle()
        assertEquals(listOf("s"), entries.map { it.id })
        rule.onNodeWithTag("entry_sheet").assertDoesNotExist()
        rule.onNodeWithTag("week_entry_q").assertDoesNotExist()
    }

    @Test fun list_showsMealNextToDay_andOrdersMealsInADay() {
        entries += e("sans", "crepes", day = 1, meal = null)
        entries += e("soir", "soupe", day = 1, meal = 3)
        entries += e("pdj", "salade", day = 1, meal = 1, servings = null)
        entries += e("midi", "quiche", day = 1, meal = 2)
        view.value = MenuViewMode.LIST
        show()
        fun desc(id: String) = rule.onNodeWithTag("day_$id").fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        assertEquals("Jour : Lundi · Petit-déjeuner", desc("pdj"))
        assertEquals("Jour : Lundi · Midi", desc("midi"))
        assertEquals("Jour : Lundi · Soir", desc("soir"))
        assertEquals("Jour : Lundi", desc("sans"))
        val order = listOf("pdj", "midi", "soir", "sans").map { top("entry_$it") }
        assertEquals(order.sorted(), order)
        rule.onNodeWithTag("meal_midi", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("meal_sans", useUnmergedTree = true).assertDoesNotExist()
    }

    // ── US2 : placer, déplacer, retirer ────────────────────────────────────

    @Test fun week_floatingButton_asksWhen_thenAsksForAPick() {
        show(); openDay(3)
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_when").assertExists()
        // le jour ouvert est proposé d'office
        rule.onNodeWithTag("add_day_3").assertIsSelected()
        rule.onNodeWithTag("add_meal_3").performClick()
        rule.onNodeWithTag("add_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Pair<Int?, Int?>>(3 to 3), picks)
        rule.onNodeWithTag("add_when").assertDoesNotExist()
        assertEquals(0, entries.size)
    }

    @Test fun week_floatingButton_otherDayAndMeal() {
        show(); openDay(3)
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_day_6").performClick()
        rule.onNodeWithTag("add_meal_1").performClick()
        rule.onNodeWithTag("add_meal_1").assertIsSelected()
        rule.onNodeWithTag("add_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Pair<Int?, Int?>>(6 to 1), picks)
    }

    @Test fun week_floatingButton_dayWithoutMeal_andNoDay() {
        show(); openDay(2)
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_meal_0").performClick()
        rule.onNodeWithTag("add_confirm").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_day_0").performClick()
        // un repas sans jour n'existe pas : le repas choisi n'est pas pris en compte
        rule.onNodeWithTag("add_meal_2").performClick()
        rule.onNodeWithTag("add_meal_0").assertIsSelected()
        rule.onNodeWithTag("add_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Pair<Int?, Int?>>(2 to null, null to null), picks)
    }

    @Test fun week_floatingButton_cancel_asksNothing() {
        show()
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_cancel").performClick()
        rule.waitForIdle()
        assertEquals(emptyList<Pair<Int?, Int?>>(), picks)
        rule.onNodeWithTag("add_when").assertDoesNotExist()
    }

    @Test fun week_floatingButton_closeCross_closesLikeCancel() {
        show()
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_close").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_when").assertDoesNotExist()
        assertEquals(emptyList<Pair<Int?, Int?>>(), picks)
    }

    @Test fun week_floatingButton_singleChoicePerSection_independent() {
        show(); openDay(3)
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        (1..7).forEach { d -> if (d == 3) rule.onNodeWithTag("add_day_$d").assertIsSelected() else rule.onNodeWithTag("add_day_$d").assertIsNotSelected() }
        rule.onNodeWithTag("add_day_0").assertIsNotSelected()
        rule.onNodeWithTag("add_day_7").performClick()
        rule.onNodeWithTag("add_day_7").assertIsSelected()
        rule.onNodeWithTag("add_day_3").assertIsNotSelected()
        rule.onNodeWithTag("add_meal_1").performClick()
        rule.onNodeWithTag("add_meal_3").performClick()
        rule.onNodeWithTag("add_meal_3").assertIsSelected()
        rule.onNodeWithTag("add_meal_1").assertIsNotSelected()
        // changer le jour ne change pas le repas
        rule.onNodeWithTag("add_day_2").performClick()
        rule.onNodeWithTag("add_meal_3").assertIsSelected()
        // les icônes « aucun » ont un libellé explicite
        rule.onNodeWithContentDescription("Aucun jour défini").assertExists()
        rule.onNodeWithContentDescription("Aucun repas défini").assertExists()
    }

    @Test fun list_floatingButton_goesStraightToThePick() {
        view.value = MenuViewMode.LIST
        show()
        rule.onNodeWithTag("add_recipe").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("add_when").assertDoesNotExist()
        assertEquals(listOf<Pair<Int?, Int?>>(null to null), picks)
    }

    @Test fun week_noAddButtonsInTheDayDetail() {
        entries += e("q", "quiche", day = 2, meal = 2)
        show(); openDay(2)
        for (m in 1..3) rule.onNodeWithTag("week_add_2_$m").assertDoesNotExist()
    }

    @Test fun card_tap_opensMoveDialog_withCurrentPlace_andNoSheet() {
        entries += e("q", "quiche", day = 3, meal = 3, servings = 6)
        show(); openDay(3)
        rule.onNodeWithTag("week_entry_q").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_when").assertExists()
        rule.onNodeWithTag("place_subtitle").assertTextEquals("Quiche lorraine")
        rule.onNodeWithText("Déplacer la recette").assertExists()
        rule.onNodeWithTag("place_day_3").assertIsSelected()
        rule.onNodeWithTag("place_meal_3").assertIsSelected()
        rule.onNodeWithTag("entry_sheet").assertDoesNotExist()
    }

    @Test fun move_toAnotherCell_partsUnchanged() {
        entries += e("q", "quiche", day = 3, meal = 3, servings = 6)
        show(); openDay(3)
        rule.onNodeWithTag("week_entry_q").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_4").performClick()
        rule.onNodeWithTag("place_meal_2").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("q", 4, 2)), placed)
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        rule.onNodeWithTag("week_entry_q").assertDoesNotExist()
        openDay(4)
        assertUnderMeal("q", 2)
        assertEquals(6, entries.single().servings)
    }

    @Test fun place_unplacedEntry_placedIntoTheGrid() {
        entries += e("s", "salade", day = null, servings = null)
        show()
        rule.onNodeWithTag("week_place_s").performScrollTo().performClick()
        rule.waitForIdle()
        // « Placer » ouvre le dialogue commun, avec le titre de la recette
        rule.onNodeWithTag("place_when").assertExists()
        rule.onNodeWithTag("place_subtitle").assertTextEquals("Salade verte")
        rule.onNodeWithTag("entry_sheet").assertDoesNotExist()
        rule.onNodeWithTag("place_day_2").performClick()
        rule.onNodeWithTag("place_meal_1").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("s", 2, 1)), placed)
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        openDay(2)
        assertUnderMeal("s", 1)
        rule.onNodeWithTag("week_unplaced").assertDoesNotExist()
    }

    @Test fun place_cancelAndCross_placeNothing() {
        entries += e("s", "salade", day = null, servings = null)
        show()
        rule.onNodeWithTag("week_place_s").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_cancel").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        rule.onNodeWithTag("week_place_s").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_close").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        assertEquals(emptyList<Triple<String, Int?, Int?>>(), placed)
        assertEquals(null, entries.single().day)
    }

    @Test fun place_noDay_keepsTheEntryUnplaced_noMealWithoutDay() {
        entries += e("s", "salade", day = null, servings = null)
        show()
        rule.onNodeWithTag("week_place_s").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_0").performClick()
        rule.onNodeWithTag("place_meal_2").performClick()
        rule.onNodeWithTag("place_meal_0").assertIsSelected()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("s", null, null)), placed)
    }

    @Test fun move_noDay_clearsMeal_andSendsToUnplaced() {
        entries += e("q", "quiche", day = 5, meal = 2)
        show(); openDay(5)
        rule.onNodeWithTag("week_entry_q").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_0").performClick()
        rule.onNodeWithTag("place_meal_0").assertIsSelected()
        // un repas sans jour n'est pas permis : le choix est sans effet
        rule.onNodeWithTag("place_meal_3").performClick()
        rule.onNodeWithTag("place_meal_0").assertIsSelected()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("q", null, null)), placed)
        rule.onNodeWithTag("week_unplaced").assertExists()
        assertEquals(null to null, entries.single().let { it.day to it.meal })
    }

    @Test fun place_dayWithoutMeal_isAllowed() {
        entries += e("q", "quiche", day = null)
        show()
        rule.onNodeWithTag("week_place_q").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_6").performClick()
        rule.onNodeWithTag("place_meal_0").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("q", 6, null)), placed)
        openDay(6)
        rule.onNodeWithTag("week_nomeal_6").assertExists()
    }

    @Test fun move_cancelWithoutApplying_changesNothing() {
        entries += e("q", "quiche", day = 3, meal = 3)
        show(); openDay(3)
        rule.onNodeWithTag("week_entry_q").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_5").performClick()
        rule.onNodeWithTag("place_cancel").performClick()
        rule.waitForIdle()
        assertEquals(emptyList<Triple<String, Int?, Int?>>(), placed)
        assertEquals(3 to 3, entries.single().let { it.day to it.meal })
    }

    @Test fun card_openIcon_callsOnOpenRecipe_withoutDialog() {
        entries += e("q", "quiche", day = 3, meal = 3)
        show(); openDay(3)
        rule.onNodeWithTag("week_open_q").performClick()
        rule.waitForIdle()
        assertEquals(listOf("quiche"), opened)
        rule.onNodeWithTag("place_when").assertDoesNotExist()
    }

    @Test fun card_deletedRecipe_noDialog_noOpen_onlyRemove() {
        entries += e("ghost", "inconnue", day = 5, meal = 2)
        show(); openDay(5)
        rule.onNodeWithTag("week_entry_ghost").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        rule.onNodeWithTag("week_open_ghost").assertDoesNotExist()
        rule.onNodeWithTag("week_remove_ghost").performClick()
        rule.waitForIdle()
        assertEquals(0, entries.size)
    }

    @Test fun dialog_closesWhenItsEntryDisappears() {
        entries += e("q", "quiche", day = 3, meal = 3)
        show(); openDay(3)
        rule.onNodeWithTag("week_entry_q").performClick()
        rule.waitForIdle()
        rule.runOnIdle { entries.clear() }
        rule.waitForIdle()
        rule.onNodeWithTag("place_when").assertDoesNotExist()
    }

    @Test fun recipeNeverSaved_andShoppingNeverTouched_byPlacing() {
        sampleMenu(); show(); openDay(1)
        rule.onNodeWithTag("week_entry_quiche").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("place_day_7").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("view_list").performClick()
        rule.onNodeWithTag("view_week").performClick()
        rule.waitForIdle()
        assertEquals(0, shoppingCalls)
    }

    @Test fun addInACell_takesThreeGestures() {
        // SC-002 : bouton +, choix du jour et du repas, recette dans la page Recherche. Ici : « + » puis « Choisir la recette »
        // (le jour ouvert et le repas de l'heure sont déjà proposés), la page Recherche est testée à part.
        show(); openDay(4)
        var gestures = 0
        rule.onNodeWithTag("add_recipe").performClick(); gestures++
        rule.onNodeWithTag("add_confirm").performClick(); gestures++
        rule.waitForIdle()
        assertEquals(1, picks.size)
        assertEquals(4, picks.single().first)
        assertTrue("trop de gestes avant la recherche : $gestures", gestures <= 2)
    }

    // ── US2 sc. 7 : vue Liste ──────────────────────────────────────────────

    @Test fun list_dayIcon_opensOneStepDialog_dayAndMealTogether() {
        entries += e("q", "quiche", day = 1, meal = 2)
        view.value = MenuViewMode.LIST
        show()
        rule.onNodeWithTag("day_q").performClick()
        // le dialogue propose le jour et le repas actuels, et on règle les deux avant de valider
        rule.onNodeWithTag("place_day_1").assertIsSelected()
        rule.onNodeWithTag("place_meal_2").assertIsSelected()
        rule.onNodeWithTag("place_day_4").performClick()
        rule.onNodeWithTag("place_meal_3").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(listOf(Triple("q", 4, 3)), placed)
        assertEquals(4 to 3, entries.single().let { it.day to it.meal })
        rule.onNodeWithTag("place_when").assertDoesNotExist()
        // sans repas
        rule.onNodeWithTag("day_q").performClick()
        rule.onNodeWithTag("place_meal_0").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(4 to null, entries.single().let { it.day to it.meal })
        // sans jour : le repas disparaît aussi
        rule.onNodeWithTag("day_q").performClick()
        rule.onNodeWithTag("place_day_0").performClick()
        rule.onNodeWithTag("place_confirm").performClick()
        rule.waitForIdle()
        assertEquals(null to null, entries.single().let { it.day to it.meal })
    }

    @Test fun list_dialog_mealInactiveWithoutDay_cancelChangesNothing() {
        entries += e("q", "quiche", day = null)
        view.value = MenuViewMode.LIST
        show()
        rule.onNodeWithTag("day_q").performClick()
        // le jour ouvert est proposé d'office ; on le retire : le repas devient inactif
        rule.onNodeWithTag("place_day_0").performClick()
        rule.onNodeWithTag("place_meal_2").assertIsNotEnabled()
        rule.onNodeWithTag("place_cancel").performClick()
        rule.waitForIdle()
        assertEquals(emptyList<Triple<String, Int?, Int?>>(), placed)
        assertEquals(null, entries.single().day)
    }

    // ── US4 : retirer les jours ────────────────────────────────────────────

    @Test fun clearDays_hiddenWithoutDay_visibleWithOne() {
        entries += e("s", "salade", day = null)
        show()
        rule.onNodeWithTag("clear_days").assertDoesNotExist()
        rule.runOnIdle { entries[0] = entries[0].copy(day = 2) }
        rule.waitForIdle()
        rule.onNodeWithTag("clear_days").assertExists()
    }

    @Test fun clearDays_confirm_putsEverythingBackInUnplaced_removesNothing() {
        sampleMenu(); show()
        rule.onNodeWithTag("clear_days").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Retirer les jours ?").assertExists()
        rule.onNodeWithText("Les recettes restent au menu, sans jour ni repas. La liste de courses ne change pas.").assertExists()
        rule.onNodeWithTag("clear_days_confirm").performClick()
        rule.waitForIdle()
        assertEquals(1, clearedDays)
        assertEquals(4, entries.size)
        assertTrue(entries.all { it.day == null && it.meal == null })
        rule.onNodeWithTag("week_unplaced").assertExists()
        listOf("quiche", "soupe", "crepes", "salade").forEach { rule.onNodeWithTag("week_entry_$it").assertExists() }
        rule.onNodeWithTag("week_check_1", useUnmergedTree = true).assertTextEquals(" ")
        rule.onNodeWithTag("clear_days").assertDoesNotExist()
        assertEquals(0, shoppingCalls)
    }

    @Test fun clearDays_cancel_changesNothing() {
        sampleMenu(); show()
        rule.onNodeWithTag("clear_days").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Annuler").performClick()
        rule.waitForIdle()
        assertEquals(0, clearedDays)
        assertEquals(1, entries.first { it.id == "quiche" }.day)
    }
}
