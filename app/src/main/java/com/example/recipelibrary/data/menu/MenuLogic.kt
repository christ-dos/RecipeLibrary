package com.example.recipelibrary.data.menu

import com.example.recipelibrary.data.Recipe

/** Groupe d'affichage du menu : un jour (1 = lundi … 7 = dimanche) ou « Sans jour » (null). */
data class MenuDayGroup(val day: Int?, val entries: List<MenuEntry>)

/**
 * Menu rangé pour la vue Semaine (spec 004). Toute entrée est dans exactement une des trois parties.
 * @property cells (jour 1..7, repas 1..3) -> entrées ; seules les cases occupées sont présentes.
 * @property noMeal jour -> entrées de ce jour sans repas.
 * @property unplaced entrées sans jour (« À placer »).
 */
data class WeekPlan(
    val cells: Map<Pair<Int, Int>, List<MenuEntry>>,
    val noMeal: Map<Int, List<MenuEntry>>,
    val unplaced: List<MenuEntry>
)

/** Règles pures du menu (spec 002, T010). */
object MenuLogic {

    /** Une coche « déjà à la maison ou dans le panier » s'efface au bout de 3 jours (décision du 2026-11-22). */
    const val CHECK_TTL_MS = 3L * 24 * 60 * 60 * 1000

    /** Les coches posées avant cette date sont expirées. */
    fun checkCutoff(now: Long): Long = now - CHECK_TTL_MS

    val DAY_NAMES = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")

    fun dayName(day: Int?): String = day?.let { DAY_NAMES.getOrNull(it - 1) } ?: "Sans jour"

    /** Repas de la vue Semaine (spec 004) : 1 = petit-déjeuner, 2 = midi, 3 = soir. */
    val MEAL_NAMES = listOf("Petit-déjeuner", "Midi", "Soir")

    /**
     * Bandeau de la page Recherche en mode « choix » (spec 004, US5) : « Choisis une recette pour le menu »,
     * ou pour la case visée (« … pour Mercredi · Soir », « … pour Mercredi »). Jour ou repas invalide : ignoré.
     */
    fun pickBannerLabel(day: Int?, meal: Int?): String {
        val d = day?.let { DAY_NAMES.getOrNull(it - 1) } ?: return "Choisis une recette pour le menu"
        val m = meal?.let { MEAL_NAMES.getOrNull(it - 1) }
        return "Choisis une recette pour " + (if (m != null) "$d · $m" else d)
    }

    fun mealName(meal: Int?): String? = meal?.let { MEAL_NAMES.getOrNull(it - 1) }

    /** « Lundi · Midi », « Lundi » (sans repas) ou « Sans jour » ; un repas sans jour est ignoré. */
    fun dayMealLabel(day: Int?, meal: Int?): String {
        val d = day?.let { DAY_NAMES.getOrNull(it - 1) } ?: return "Sans jour"
        val m = mealName(meal)
        return if (m != null) "$d · $m" else d
    }

    /**
     * Jour et repas à écrire : jour hors 1..7 -> sans jour ; repas hors 1..3 -> sans repas ;
     * sans jour, jamais de repas (FR-002).
     */
    fun normalizePlacement(day: Int?, meal: Int?): Pair<Int?, Int?> {
        val d = day?.takeIf { it in 1..7 } ?: return null to null
        return d to meal?.takeIf { it in 1..3 }
    }

    fun isValidServings(n: Int?): Boolean = n != null && n in Recipe.MIN_SERVINGS..Recipe.MAX_SERVINGS
    fun isValidTimes(n: Int): Boolean = n in MenuEntry.MIN_TIMES..MenuEntry.MAX_TIMES

    /**
     * Parts proposées à l'ajout : parts indiquées de la recette, sinon [estimated]
     * (estimation du calcul des calories), sinon null (l'entrée est alors réglée par `times`).
     */
    fun defaultServings(recipe: Recipe, estimated: Int?): Int? =
        recipe.servings?.takeIf { isValidServings(it) } ?: estimated?.takeIf { isValidServings(it) }

    /**
     * Facteur appliqué aux quantités de la recette : parts prévues ÷ parts de la recette
     * quand les deux sont connus, sinon le nombre de fois.
     */
    fun factor(entry: MenuEntry, recipeServings: Int?): Double {
        val s = entry.servings
        return if (s != null && recipeServings != null && recipeServings > 0) s.toDouble() / recipeServings
        else entry.times.coerceIn(MenuEntry.MIN_TIMES, MenuEntry.MAX_TIMES).toDouble()
    }

    /** Groupes lundi → dimanche puis « Sans jour » ; groupes vides omis ; ordre par position. */
    fun groupByDay(entries: List<MenuEntry>): List<MenuDayGroup> {
        val sorted = entries.sortedWith(compareBy({ it.position }, { it.createdAt }))
        // Dans un jour : petit-déjeuner, midi, soir, sans repas ; le tri est stable (position, création)
        fun mealRank(m: Int?) = m?.takeIf { it in 1..3 } ?: 4
        val days = (1..7).mapNotNull { d ->
            sorted.filter { it.day == d }.sortedBy { mealRank(it.meal) }.takeIf { it.isNotEmpty() }?.let { MenuDayGroup(d, it) }
        }
        val none = sorted.filter { it.day == null || it.day !in 1..7 }
        return if (none.isEmpty()) days else days + MenuDayGroup(null, none)
    }

    /** Range le menu pour la grille Semaine : aucune entrée perdue ni dupliquée, quelles que soient les données. */
    fun groupByWeek(entries: List<MenuEntry>): WeekPlan {
        val sorted = entries.sortedWith(compareBy({ it.position }, { it.createdAt }))
        val cells = LinkedHashMap<Pair<Int, Int>, MutableList<MenuEntry>>()
        val noMeal = LinkedHashMap<Int, MutableList<MenuEntry>>()
        val unplaced = ArrayList<MenuEntry>()
        for (e in sorted) {
            val d = e.day
            val m = e.meal
            when {
                d == null || d !in 1..7 -> unplaced += e            // y compris l'état impossible « repas sans jour »
                m != null && m in 1..3 -> cells.getOrPut(d to m) { ArrayList() } += e
                else -> noMeal.getOrPut(d) { ArrayList() } += e     // sans repas, ou repas invalide
            }
        }
        return WeekPlan(cells, noMeal, unplaced)
    }
}
