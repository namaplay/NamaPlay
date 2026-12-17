package com.namaplay.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Round 47, item 3 — one corner-radius scale for the whole app.
 *
 * Before this, NamaPlayTheme passed no [Shapes] at all, so every Material
 * component that takes its shape from the theme used the Material defaults
 * (extraSmall 4dp, small 8dp, medium 12dp, large 16dp, extraLarge 28dp)
 * while hand-built surfaces used their own radii (poster cards 16/20dp,
 * dialogs 20dp, pills 50%). The visible result (Jason's screenshot): the
 * long-press menu surface was the 4dp default while its glass border was
 * drawn at 12dp, so the border arc cut across the menu's own corners — a
 * notched double corner on all four sides — and bottom sheets (28dp top)
 * disagreed with dialogs (20dp), chips (8dp) with every pill around them.
 *
 * The scale, by surface size:
 *  - [SmallCardCornerRadius] 12dp: compact cards/rows (GlassCard default,
 *    detail/settings cards that already used 12dp explicitly).
 *  - [LargeCardCornerRadius] 16dp: poster cards, list rows, the Home
 *    search field, popup menus — the large tappable surfaces.
 *  - [DialogCornerRadius] 20dp: dialogs and bottom sheets.
 *  - [PillShape]: fully rounded chrome (header pill, bottom-nav pill,
 *    tab buttons, text-button focus rings).
 *
 * Nested surfaces follow the concentric rule: an inner surface inset by
 * [inset] from its container takes radius `outer - inset`, so the frame
 * between the two arcs has the same thickness at the corners as on the
 * straight edges. [concentricInnerRadius] is that rule; poster cards use
 * it (16dp card, 6dp inset, 10dp poster) instead of hand-picked pairs
 * that drifted apart (grid was 16/12, Home 20/14).
 */
val SmallCardCornerRadius: Dp = 12.dp
val LargeCardCornerRadius: Dp = 16.dp
val DialogCornerRadius: Dp = 20.dp

/** Popup menus match the large cards they open from, not the 4dp default. */
val MenuCornerRadius: Dp = LargeCardCornerRadius

val SmallCardShape = RoundedCornerShape(SmallCardCornerRadius)
val LargeCardShape = RoundedCornerShape(LargeCardCornerRadius)
val DialogShape = RoundedCornerShape(DialogCornerRadius)
val MenuShape = RoundedCornerShape(MenuCornerRadius)

/** Fully rounded: 50% of the smaller side, so both ends are semicircles. */
val PillShape = RoundedCornerShape(50)

/** Concentric inner radius for a surface inset by [inset] inside [outer]. */
fun concentricInnerRadius(outer: Dp, inset: Dp): Dp =
    (outer - inset).coerceAtLeast(0.dp)

/**
 * Theme shapes for the Material components that read them: dropdown menus
 * and text fields (extraSmall), chips (small), cards (medium), dialogs
 * and bottom sheets (extraLarge). medium/large keep the values the app
 * already rendered with (12/16dp); extraSmall, small and extraLarge move
 * onto the scale above (were 4/8/28dp).
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(SmallCardCornerRadius),
    small = RoundedCornerShape(SmallCardCornerRadius),
    medium = RoundedCornerShape(SmallCardCornerRadius),
    large = RoundedCornerShape(LargeCardCornerRadius),
    extraLarge = RoundedCornerShape(DialogCornerRadius)
)
