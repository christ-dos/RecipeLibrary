package com.example.recipelibrary.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.recipelibrary.R
import com.example.recipelibrary.data.menu.MenuLogic

// Palette « féerique » du dialogue (design/Recipy-refonte-Claude/CLAUDE.md)
private val FairyTitle = Color(0xFF4A16C6)
private val FairyBorder = Color(0xFFC9B3F5)
private val IdleBrush = Brush.verticalGradient(listOf(Color(0xFFF3ECFF), Color(0xFFEFE5FF)))
private val IdleBorder = Color(0xFFC9B3F5)
private val OnBrush = Brush.verticalGradient(listOf(Color(0xFF9D6EFF), Color(0xFF7A2CF6)))
private val OnBorder = Color(0xFF9D6EFF)
private val CtaBrush = Brush.verticalGradient(listOf(Color(0xFFF472B6), Color(0xFFEC4899), Color(0xFFDB2777)))

/**
 * Fenêtre du bouton « + » en vue Semaine : pour quel jour et quel repas choisir la recette.
 * Habillage « féerique » (refonte du 2026-12) ; la logique est inchangée : jour ouvert et repas de l'heure
 * proposés d'office, pas de repas sans jour, « Choisir la recette » appelle [onChoose], la croix et « Annuler » [onDismiss].
 */
@Composable
internal fun AddWhenDialog(initialDay: Int, onDismiss: () -> Unit, onChoose: (day: Int?, meal: Int?) -> Unit) =
    FairyWhenDialog(
        title = "Ajouter une recette", subtitle = null, confirmLabel = "Choisir la recette", showArrow = true, tagPrefix = "add",
        initialDay = initialDay, initialMeal = defaultMeal(), onDismiss = onDismiss, onConfirm = onChoose
    )

/** « Placer » (vue Semaine) : le même dialogue pour donner un jour et un repas à une recette du menu. */
@Composable
internal fun PlaceDialog(
    recipeTitle: String, moving: Boolean, initialDay: Int, initialMeal: Int?, onDismiss: () -> Unit, onPlace: (day: Int?, meal: Int?) -> Unit
) =
    FairyWhenDialog(
        title = if (moving) "Déplacer la recette" else "Placer la recette", subtitle = recipeTitle,
        confirmLabel = if (moving) "Valider" else "Placer", showArrow = false, tagPrefix = "place",
        initialDay = initialDay, initialMeal = initialMeal, onDismiss = onDismiss, onConfirm = onPlace
    )

/**
 * Dialogue féerique commun : jour et repas. Étiquettes de test : `<tagPrefix>_when`, `<tagPrefix>_day_<1..7|0>`,
 * `<tagPrefix>_meal_<1..3|0>`, `<tagPrefix>_confirm`, `<tagPrefix>_cancel`, `<tagPrefix>_close`.
 */
@Composable
private fun FairyWhenDialog(
    title: String, subtitle: String?, confirmLabel: String, showArrow: Boolean, tagPrefix: String,
    initialDay: Int, initialMeal: Int?, onDismiss: () -> Unit, onConfirm: (day: Int?, meal: Int?) -> Unit
) {
    var day by remember { mutableStateOf<Int?>(initialDay) }
    var meal by remember { mutableStateOf<Int?>(initialMeal) }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth(0.92f).widthIn(max = 440.dp).heightIn(max = maxHeight).testTag("${tagPrefix}_when")) {
            // Fond blanc comme le reste de l'app ; le bord monte en arche autour de la toque
            val density = androidx.compose.ui.platform.LocalDensity.current
            val shape = remember(density) { ArchShape(with(density) { 28.dp.toPx() }, with(density) { ARCH_HEIGHT.toPx() }, with(density) { 62.dp.toPx() }) }
            Box(
                Modifier.fillMaxWidth()
                    .shadow(10.dp, shape, ambientColor = Color(0xFF4A16C6), spotColor = Color(0xFF4A16C6))
                    .clip(shape).background(Color.White)
                    .border(2.dp, FairyBorder, shape)
            ) {
                // Décorations : derrière les contrôles, muettes pour l'accessibilité, sans toucher aux clics
                Decoration(R.drawable.ic_feuillage_angle, Modifier.align(Alignment.TopStart).padding(top = ARCH_HEIGHT).size(80.dp))
                Decoration(R.drawable.ic_feuillage_angle_oppose, Modifier.align(Alignment.BottomEnd).size(80.dp))

                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = ARCH_HEIGHT + 42.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp, maxLines = 2,
                        color = FairyTitle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                    // Séparateur sous le titre : feuilles aux deux extrémités, losange au centre, trait tendu entre les trois (PNG non déformés)
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp).clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.ic_separateur_gauche), null, Modifier.height(26.dp), contentScale = ContentScale.Fit)
                        SeparatorLine(Modifier.weight(1f))
                        Image(painterResource(R.drawable.ic_separateur_centre), null, Modifier.height(26.dp), contentScale = ContentScale.Fit)
                        SeparatorLine(Modifier.weight(1f))
                        Image(painterResource(R.drawable.ic_separateur_droite), null, Modifier.height(26.dp), contentScale = ContentScale.Fit)
                    }
                    if (subtitle != null) {
                        Text(
                            subtitle, color = Color(0xFF1F1A2E), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp).testTag("${tagPrefix}_subtitle")
                        )
                    }
                    Column(Modifier.fillMaxWidth()) {
                        SectionTitle("Jour")
                        val days: List<Pair<Int, String>> = (1..7).map { it to MenuLogic.dayName(it).take(3) }
                        listOf(days.take(4), days.drop(4)).forEachIndexed { row, items ->
                            Row(Modifier.fillMaxWidth().padding(top = if (row == 0) 8.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items.forEach { (d, label) ->
                                    FairyChoice(
                                        selected = day == d, enabled = true, tag = "${tagPrefix}_day_$d", minHeight = 48.dp,
                                        description = MenuLogic.dayName(d), modifier = Modifier.weight(1f),
                                        onClick = { day = d }
                                    ) { on -> Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else FairyTitle, maxLines = 1) }
                                }
                                if (row == 1) {
                                    FairyChoice(
                                        selected = day == null, enabled = true, tag = "${tagPrefix}_day_0", minHeight = 48.dp,
                                        description = "Aucun jour défini", modifier = Modifier.weight(1f),
                                        onClick = { day = null; meal = null }
                                    ) { Image(painterResource(R.drawable.ic_a_planifier), null, Modifier.size(40.dp), contentScale = ContentScale.Fit) }
                                }
                            }
                        }

                        // Séparateur intermédiaire (CSS de la référence : filet dégradé)
                        Box(
                            Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp)
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFC9B3F5), Color.Transparent)))
                        )

                        SectionTitle("Repas")
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple(1, R.drawable.ic_repas_petit_dejeuner, "Petit-déjeuner"),
                                Triple(2, R.drawable.ic_repas_dejeuner, "Déjeuner"),
                                Triple(3, R.drawable.ic_repas_diner, "Dîner"),
                                Triple(0, R.drawable.ic_a_planifier, "Aucun repas défini")
                            ).forEach { (m, icon, desc) ->
                                FairyChoice(
                                    selected = (meal ?: 0) == m, enabled = day != null, tag = "${tagPrefix}_meal_$m", minHeight = 64.dp,
                                    description = desc, modifier = Modifier.weight(1f),
                                    onClick = { meal = m.takeIf { it > 0 } }
                                ) { Image(painterResource(icon), null, Modifier.size(52.dp), contentScale = ContentScale.Fit) }
                            }
                        }
                    }

                    // Bouton principal
                    Box(
                        Modifier.padding(top = 18.dp, start = 8.dp, end = 8.dp).fillMaxWidth().heightIn(min = 52.dp)
                            .shadow(4.dp, RoundedCornerShape(28.dp), ambientColor = Color(0xFFEC4899), spotColor = Color(0xFFEC4899))
                            .clip(RoundedCornerShape(28.dp)).background(CtaBrush).border(1.5.dp, Color(0xFFF9A8D4), RoundedCornerShape(28.dp))
                            .clickable(role = Role.Button) { onConfirm(day, meal) }.testTag("${tagPrefix}_confirm"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(confirmLabel, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            if (showArrow) {
                                Spacer(Modifier.width(10.dp))
                                Text("›", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics {})
                            }
                        }
                    }
                    // Bouton secondaire
                    Box(
                        Modifier.padding(top = 12.dp).fillMaxWidth(0.6f).heightIn(min = 48.dp).clip(RoundedCornerShape(28.dp))
                            .border(BorderStroke(1.5.dp, Color(0xFF4A16C6)), RoundedCornerShape(28.dp))
                            .clickable(role = Role.Button, onClick = onDismiss).testTag("${tagPrefix}_cancel"),
                        contentAlignment = Alignment.Center
                    ) { Text("Annuler", color = FairyTitle, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
                }

                // Croix de fermeture (même effet qu'« Annuler » ou Retour)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = ARCH_HEIGHT + 4.dp, end = 6.dp).size(48.dp)
                        .clickable(role = Role.Button, onClick = onDismiss).testTag("${tagPrefix}_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(OnBrush).border(1.5.dp, OnBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Close, contentDescription = "Fermer", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
            // Médaillon et étincelles : au sommet, à cheval sur le bord du dialogue
            Decoration(R.drawable.ic_etincelles, Modifier.align(Alignment.TopCenter).offset(x = 70.dp, y = (-2).dp).size(100.dp, 40.dp))
            Decoration(R.drawable.ic_toque_medaillon, Modifier.align(Alignment.TopCenter).size(85.dp, 70.dp))
        }
    }
}

/** Hauteur de l'arche qui surmonte le bord du dialogue, autour de la toque. */
private val ARCH_HEIGHT = 34.dp

/** Rectangle arrondi dont le bord haut monte en arche au centre (la toque s'y loge). */
private class ArchShape(private val corner: Float, private val arch: Float, private val halfBase: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height; val cx = w / 2; val r = corner; val top = arch
        val path = Path().apply {
            moveTo(0f, top + r)
            arcTo(Rect(0f, top, 2 * r, top + 2 * r), 180f, 90f, false)
            lineTo(cx - halfBase, top)
            cubicTo(cx - halfBase * 0.45f, top, cx - halfBase * 0.55f, 0f, cx, 0f)
            cubicTo(cx + halfBase * 0.55f, 0f, cx + halfBase * 0.45f, top, cx + halfBase, top)
            lineTo(w - r, top)
            arcTo(Rect(w - 2 * r, top, w, top + 2 * r), 270f, 90f, false)
            lineTo(w, h - r)
            arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
            lineTo(r, h)
            arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Trait violet à liseré doré qui relie les morceaux du séparateur (même teinte que le PNG). */
@Composable
private fun SeparatorLine(modifier: Modifier) {
    Box(
        modifier.height(4.dp).clip(RoundedCornerShape(2.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE29A4B), Color(0xFF9B3FB8), Color(0xFF7A2A9A))))
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = FairyTitle)
}

/** Image décorative : ni annoncée, ni cliquable, jamais déformée. */
@Composable
private fun Decoration(res: Int, modifier: Modifier, scale: ContentScale = ContentScale.Fit) {
    Image(painterResource(res), contentDescription = null, modifier = modifier.clearAndSetSemantics {}, contentScale = scale)
}

/** Choix unique (rôle radio) : fond dégradé, contour, coche et halo quand il est sélectionné. */
@Composable
private fun FairyChoice(
    selected: Boolean, enabled: Boolean, tag: String, minHeight: androidx.compose.ui.unit.Dp, description: String,
    modifier: Modifier, onClick: () -> Unit, content: @Composable (selected: Boolean) -> Unit
) {
    Box(modifier.alpha(if (enabled) 1f else 0.45f)) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = minHeight)
                .then(if (selected) Modifier.shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = Color(0xFF9D6EFF), spotColor = Color(0xFF9D6EFF)) else Modifier)
                .clip(RoundedCornerShape(14.dp)).background(if (selected) OnBrush else IdleBrush)
                .border(1.5.dp, if (selected) OnBorder else IdleBorder, RoundedCornerShape(14.dp))
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description }.testTag(tag)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) { content(selected) }
        if (selected) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-5).dp).size(20.dp).clip(CircleShape)
                    .background(Color(0xFF4A16C6)).border(2.dp, Color.White, CircleShape).clearAndSetSemantics {},
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp)) }
        }
    }
}
