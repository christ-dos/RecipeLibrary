package com.example.recipelibrary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.recipelibrary.R
import androidx.compose.material.IconButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import com.example.recipelibrary.data.Recipe
import com.example.recipelibrary.data.menu.MenuEntry
import com.example.recipelibrary.data.menu.MenuLogic

/**
 * Vue « Semaine » du menu (spec 004) : une bande Lun → Dim (✓ sur les jours qui ont une recette) et, dessous,
 * le détail du jour touché : petit-déjeuner, midi et soir, avec leurs recettes en cartes. Un seul jour est ouvert
 * à la fois (aujourd'hui au départ). Les recettes sans repas sont dans « Sans repas » du jour, celles sans jour
 * dans « À placer » : aucune n'est cachée. Les clics sont des lambdas, branchées par [MenuScreen].
 */
@Composable
internal fun WeekView(
    entries: List<MenuEntry>,
    recipesById: Map<String, Recipe>,
    selected: Int,
    onSelectDay: (Int) -> Unit,
    onEntryClick: (entryId: String) -> Unit,
    onOpen: (entryId: String) -> Unit,
    onRemove: (entryId: String) -> Unit,
    onPlace: (entryId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val plan = remember(entries) { MenuLogic.groupByWeek(entries) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 96.dp)) {
        if (entries.isEmpty()) {
            Text(
                "Touche un jour pour voir son menu, puis le bouton + pour ajouter une recette", color = Grey,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp).testTag("week_empty")
            )
        }
        // Bande des jours
        Row(Modifier.fillMaxWidth().testTag("week_strip"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..7).forEach { d ->
                val filled = plan.cells.keys.any { it.first == d } || plan.noMeal.containsKey(d)
                val on = d == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) Violet else VioletLight)
                        .clickable { onSelectDay(d) }.padding(vertical = 8.dp)
                        .semantics { this.selected = on }.testTag("week_day_$d"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(SHORT_DAYS[d - 1].removeSuffix("."), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (on) Color.White else Violet)
                    Text(
                        if (filled) "✓" else " ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else Violet,
                        modifier = Modifier.testTag("week_check_$d")
                    )
                }
            }
        }
        // Détail du jour choisi
        val day = selected
        Column(Modifier.fillMaxWidth().padding(top = 14.dp).testTag("week_day_detail")) {
            Text(MenuLogic.dayName(day), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
            listOf(1 to "Petit-déjeuner", 2 to "Midi", 3 to "Soir").forEach { (m, name) ->
                val list = plan.cells[day to m].orEmpty()
                Text(name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Violet, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp).testTag("week_meal_$m"))
                list.forEach { e -> EntryRowCard(e, recipesById[e.recipeId], onEntryClick, onRemove, onOpen) }
                if (list.isEmpty()) Text("Rien de prévu", color = Grey, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
            }
            plan.noMeal[day]?.let { list ->
                Column(Modifier.fillMaxWidth().testTag("week_nomeal_$day")) {
                    Text("Sans repas", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Grey, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                    list.forEach { e -> EntryRowCard(e, recipesById[e.recipeId], onEntryClick, onRemove, onOpen) }
                }
            }
        }
        if (plan.unplaced.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 22.dp).testTag("week_unplaced")) {
                Text(
                    "À placer (${plan.unplaced.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Violet,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Lavender).padding(horizontal = 14.dp, vertical = 10.dp)
                )
                plan.unplaced.forEach { e ->
                    EntryRowCard(e, recipesById[e.recipeId], onEntryClick, onRemove, onOpen, placeButton = true, onPlace = onPlace)
                }
            }
        }
    }
}

/** Jour d'aujourd'hui, 1 = lundi … 7 = dimanche (Calendar : compatible API 24). */
internal fun todayIndex(): Int = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1

/** Carte d'une recette du menu : photo si elle en a une, titre en entier, parts, poubelle ; toucher = feuille de l'entrée. */
@Composable
private fun EntryRowCard(
    entry: MenuEntry, recipe: Recipe?, onEntryClick: (String) -> Unit, onRemove: (String) -> Unit, onOpen: (String) -> Unit, placeButton: Boolean = false, onPlace: (String) -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!recipe?.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = recipe?.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.ic_recipe_placeholder),
                error = painterResource(R.drawable.ic_recipe_placeholder),
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).clickable { onEntryClick(entry.id) }
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                recipe?.title ?: "Recette supprimée", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clickable { onEntryClick(entry.id) }.testTag("week_entry_${entry.id}")
            )
            val servings = entry.servings
            if (recipe != null) {
                Text(
                    if (servings != null) (if (servings > 1) "$servings parts" else "1 part") else "× ${entry.times} recette",
                    fontSize = 12.sp, color = Grey
                )
            }
        }
        if (placeButton) {
            OutlinedButton(
                onClick = { onPlace(entry.id) }, shape = RoundedCornerShape(50), border = BorderStroke(1.5.dp, VioletBorder),
                contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.testTag("week_place_${entry.id}")
            ) { Text("Placer", color = Violet, fontWeight = FontWeight.SemiBold) }
        }
        if (recipe != null) {
            IconButton(onClick = { onOpen(entry.id) }, modifier = Modifier.testTag("week_open_${entry.id}")) {
                Icon(painterResource(R.drawable.ic_fleche_droite), contentDescription = "Ouvrir la recette", tint = Color.Unspecified, modifier = Modifier.size(24.dp))
            }
        }
        IconButton(onClick = { onRemove(entry.id) }, modifier = Modifier.testTag("week_remove_${entry.id}")) {
            Icon(painterResource(R.drawable.ic_corbeille), contentDescription = "Retirer du menu", tint = Color.Unspecified, modifier = Modifier.size(24.dp))
        }
    }
}

// Mêmes couleurs que MenuScreen.kt (privées à chaque fichier)
private val Violet = Color(0xFF4A16C6)
private val VioletLight = Color(0xFFF3ECFF)
private val Grey = Color(0xFF625B70)
private val Lavender = Color(0xFFEFE5FF)
private val VioletBorder = Color(0xFFC9B3F5)
private val Ink = Color(0xFF1F1A2E)

private val SHORT_DAYS = listOf("Lun.", "Mar.", "Mer.", "Jeu.", "Ven.", "Sam.", "Dim.")

/** Repas proposé d'office selon l'heure : petit-déjeuner avant 10 h, midi avant 16 h, sinon soir. */
internal fun defaultMeal(hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): Int =
    when { hour < 10 -> 1; hour < 16 -> 2; else -> 3 }
