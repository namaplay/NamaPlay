package com.namaplay.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.namaplay.app.utils.dismissWindowWhenAppLocked


/** Round 92, item 2 — soft uniform press highlight replacing the
 *  Material ripple app-wide (provided as LocalIndication in Theme).
 *  Jason's screenshot: the ripple drew as a grey SQUARE behind the
 *  rounded poster card (combinedClickable sits on the card modifier,
 *  outside the Card surface clip). This indication instead brightens
 *  the whole surface evenly, adds a subtle inner border and scales
 *  the content down a hair, easing in/out; callers clip to their
 *  shape so the highlight always matches the corners. Focus/hover
 *  get a fainter wash (TV focus borders remain the main signal). */
class SoftPressIndication(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        SoftPressNode(interactionSource, color)
    override fun equals(other: Any?) =
        other is SoftPressIndication && other.color == color
    override fun hashCode() = color.hashCode()

    private class SoftPressNode(
        private val interactionSource: InteractionSource,
        private val color: Color
    ) : Modifier.Node(), DrawModifierNode {
        private val press = Animatable(0f)
        private var job: Job? = null
        private var pressed = false
        private var focused = false
        private var hovered = false

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> pressed = true
                        is PressInteraction.Release,
                        is PressInteraction.Cancel -> pressed = false
                        is FocusInteraction.Focus -> focused = true
                        is FocusInteraction.Unfocus -> focused = false
                        is HoverInteraction.Enter -> hovered = true
                        is HoverInteraction.Exit -> hovered = false
                    }
                    val target = when {
                        pressed -> 1f
                        focused || hovered -> 0.45f
                        else -> 0f
                    }
                    job?.cancel()
                    job = coroutineScope.launch {
                        press.animateTo(target,
                            tween(if (pressed) 90 else 180)) { invalidateDraw() }
                    }
                }
            }
        }

        override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
            val p = press.value
            if (p > 0f) {
                val s = 1f - 0.015f * p
                val content = this
                scale(s, s, center) { with(content) { drawContent() } }
                drawRect(color.copy(alpha = 0.10f * p))
                drawRect(color.copy(alpha = 0.20f * p),
                    style = Stroke(width = 1.dp.toPx()))
            } else drawContent()
        }
    }
}

/** One styling layer shared by cards, menus, dialogs and navigation chrome.
 *
 * Frosted glass, honestly labelled. There is NO true per-card backdrop blur
 * here: Compose Modifier.blur() blurs the element itself, not what is
 * behind it, and the platform offers no backdrop-filter. What a glass
 * surface gets is the frosted *effect*: a translucent fill (Theme.kt —
 * 35–45% alpha, so the StyleBackdrop gradient/glow shows through) plus a
 * plain faint uniform border. That is all.
 *
 * Round 11 — the highlight layers are REMOVED, not softened (Jason:
 * softening made no visible difference). Deleted from glass styles:
 * the vertical-gradient border (Neon primary 0.95/secondary 0.55/primary
 * 0.40; Glass white 0.70 light / 0.45 dark fading to 0.08), the top
 * sheen (white 0.30 light / 0.12 dark fading to transparent), and the
 * coloured shadow (Neon 7dp, ambient primary 0.32, spot secondary 0.30;
 * Glass 3dp at the same alphas). What remains in glass styles is a
 * single 1dp uniform border at onSurface alpha 0.12 — no gradient, no
 * sheen, no shadow, no highlight layer of any kind. The translucent
 * fill and the backdrop glow (StyleBackdrop) stay. DEFAULT is
 * untouched: glassBorder() returns the modifier as-is there. Do not
 * describe a card as blurred.
 *
 * Round 60, item 1 — round 59 briefly reintroduced a Neon-only
 * exception (layered inner rim strokes + a primary→secondary gradient
 * edge in glassBorder, a coloured external shadow in neonGlow, the
 * same gradient rim on menus). Jason rejected it: bright highlight
 * outlines on every card/button/chip again. That exception is REMOVED
 * in full. Neon now uses the exact same plain faint 1dp matte border
 * as Glass, neonGlow is a no-op, and menus/dialogs/pills get no
 * coloured edge or halo. Neon character is soft ambience only: the
 * StyleBackdrop tint/pools, a very faint diagonal card tint, faint
 * selected-state washes and the faint Haze frost tint — none of which
 * draws a defined bright edge. Do not re-add rim/highlight layers. */
val LocalVisualStyle = compositionLocalOf { VisualStyle.NEON_GLASS }

/** Dialogs sit over scrim-dimmed content, so they keep a higher
 * fill than cards (0.78 floor) — still translucent and glassy, but text
 * never sits on a busy poster. DEFAULT returns the scheme surface as-is.
 * (Round 67: menus do NOT sit over a scrim — a DropdownMenu popup has
 * none — so they no longer use this floor; see GlassMenuAlphaFloor.)
 * Round 27 audit: 0.78 already exceeds the 0.60 chrome floor, so dialogs
 * and menus (GlassAlertDialog, GlassDropdownMenu) are left as-is — they
 * already read at least as glassy as the bottom pill. Round 41 leaves
 * this floor untouched: dialogs/menus sit over scrim-dimmed content and
 * the 0.78 fill is what keeps their text off a busy poster.
 *
 * Round 48, items 2+4 — the floor drops 0.78 -> 0.68: Jason asked for
 * more glass everywhere AND for the series episode sheets to be glass
 * like the movie ones (the round-39 opaque series sheet is reversed in
 * MediaLinksSheet.kt). Dialogs/menus/sheets sit over a scrim, so the
 * worst case is a scrim-dimmed white poster: white dialog text is
 * still ~7.0:1 in dark Glass at 0.68 (was ~8.5:1 at 0.78), variant
 * text ~5.6:1; light Glass dark text ~9.8:1 over a scrimmed black
 * poster. 32% of the dimmed content now shows through instead of 22%.
 * DEFAULT still returns the opaque scheme surface.
 *
 * Round 79, item 5 — the floor rises 0.68 -> 0.90. Jason's font
 * sheet screenshot is the counterexample to the round-48 math:
 * contrast ratios were fine, but a sheet over TEXT (Settings
 * behind it, not a poster) showed the background words legibly
 * through the fill — (1-0.68) x (1-0.32 scrim) = ~22% of the
 * white background text survived, overlapping the sheet's own
 * rows. The font sheet already used this same floor as every
 * other sheet/dialog, so the floor itself is what was too low;
 * raising it here fixes the whole class (all ModalBottomSheets
 * and GlassAlertDialogs share glassDialogColor) in one place.
 * At 0.90 at most ~7% of scrim-dimmed background content shows
 * through — the same "at most ~6%" bar the no-scrim menu floor
 * (0.94, round 67) already meets — so background text is a faint
 * ghost at most, never readable words behind sheet rows. The
 * fill stays translucent (backdrop hue still tints it) and
 * DEFAULT is untouched. */
val GlassDialogAlphaFloor: Float = 0.90f

@Composable
fun glassDialogColor(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (LocalVisualStyle.current == VisualStyle.DEFAULT) surface
    else surface.copy(alpha = maxOf(surface.alpha, GlassDialogAlphaFloor))
}

@Composable
fun Modifier.glassBorder(shape: Shape = SmallCardShape): Modifier {
    if (LocalVisualStyle.current == VisualStyle.DEFAULT) return this
    // Round 11 — highlight layers removed outright in glass styles (see
    // file header): no gradient border, no top sheen, no coloured shadow.
    // Round 60, item 1 — Neon joins Glass here exactly: round 59's
    // Neon-only layered inner rim strokes (24dp/12dp primary→secondary
    // strokes clipped inside the shape) and its 1dp gradient edge
    // (primary 0.55 / secondary 0.38 / primary 0.30) are deleted, so no
    // card, button, chip, dialog or pill carries a bright coloured
    // outline in Neon either. Only the plain faint uniform 1dp border
    // remains, so the surface edge is legible without any highlight.
    return this.border(
        BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)), shape)
}

/**
 * Round 60, item 1 — formerly (round 59) an external coloured shadow
 * (primary ambient 0.45 / secondary spot 0.40 at 18–20dp) around
 * floating Neon surfaces (bottom-nav pill, header pill, dialogs).
 * Jason rejected the resulting bright halo/outline, so this is now a
 * deliberate NO-OP in every style. The function and its call sites are
 * kept so the fix stays central in the theme layer (callers in
 * BottomNavigation.kt / MainSectionHeader.kt need no edit and cannot
 * reintroduce a halo); floating Neon surfaces get their edge from
 * glassBorder's plain faint matte border like Glass. Do not restore a
 * coloured shadow here.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun Modifier.neonGlow(shape: Shape, elevation: Dp = 18.dp): Modifier = this

/** Round 62 — the glass fill for the small control cluster: filter
 * chips/pills, tab chips, the Live TV search field and the library tab
 * buttons. Jason: in the glass modes these sections did not look glass
 * («این بخش ها در بخش تلویزیون در حالت های شیشه ای، شیشه ای نیستند»).
 * Round 61 had fixed their faintness by flooring the Live TV cluster
 * at 0.68 (the dialog floor) and LibraryTabButton with it, while the
 * tab/genre chips sat on the 0.55 chrome floor — next to the 0.36
 * channel cards the whole cluster read as opaque dark slabs with no
 * backdrop showing through.
 *
 * These controls sit over the controlled StyleBackdrop (never over
 * scrolling posters — that is what the 0.55 chrome-pill floor protects
 * the floating header/bottom pills from), so like cards they can go
 * well below 0.55: the floor is 0.45, between the card floor (0.36)
 * and the chrome floor (0.55), so 55% of the backdrop shows through
 * (was 32% at 0.68) and the cluster reads as the same frosted set as
 * the cards, still a step more defined than a card. The round-61
 * faintness does not return because what actually caused it stays
 * fixed: full onSurface labels (not variant), a defined matte border
 * (glassControlChipBorder — onSurface 0.45 unselected, primary 0.65
 * selected, 1dp, no highlight/rim), and selection shown by primary
 * label/icon/border with selected fill = unselected fill (round 11;
 * the Neon 0.08 selected wash is dropped — it replaced the fill with
 * near-transparency, the exact faint class round 61 removed on Live
 * TV). Hand-computed worst case (brightest backdrop spot = gradient
 * peak + full glow pool of the same accent, 12 accent picks, stock
 * schemes): unselected onSurface label ≥6.27:1 in all four glass
 * combos at 0.45 (≥8.48:1 at 0.68), variant icon ≥4.32:1; the
 * selected primary label is the honest limit, ≥3.16:1 worst-case
 * (≥3.97:1 at 0.68 — no fill alpha lifts a mid-luminance accent to
 * 4.5:1 over its own glow pool; typical yellow accent 5.29–7.91:1
 * dark, 3.52–3.67:1 light over the pool). DEFAULT returns the opaque
 * scheme surface; callers that must keep a different DEFAULT colour
 * branch on the style themselves, as before. */
val GlassControlAlphaFloor: Float = 0.45f

@Composable
fun glassControlColor(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (LocalVisualStyle.current == VisualStyle.DEFAULT) surface
    else surface.copy(alpha = maxOf(surface.alpha, GlassControlAlphaFloor))
}

/** Chip colours for the control cluster (see GlassControlAlphaFloor):
 * one translucent frosted fill in both states, full onSurface label,
 * variant icon, primary label/icon when selected. DEFAULT returns the
 * Material default exactly. */
/**
 * Selected glass control fill: near-solid accent, so the
 * selected chip/tab is unmistakable against its translucent
 * unselected neighbours in light and dark glass alike
 * (Jason: selected فیلم‌ها/سریال‌ها/تلویزیون was unclear when
 * selection was only a primary label/border on the same
 * fill). The label/icon flip to onPrimary with it.
 */
@Composable
fun glassSelectedControlColor(): Color =
    MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)

@Composable
fun glassControlChipColors(): SelectableChipColors =
    if (LocalVisualStyle.current == VisualStyle.DEFAULT) FilterChipDefaults.filterChipColors()
    else FilterChipDefaults.filterChipColors(
        containerColor = glassControlColor(),
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = glassSelectedControlColor(),
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
    )

/** The defined matte edge for cluster chips (round 61, kept in round
 * 62 with the unselected alpha raised 0.35 -> 0.45 to compensate the
 * lower fill): 1dp onSurface at 0.45 unselected (1.74–1.92:1 against
 * the worst glow-pool spot, 2.77–4.50:1 against the plain backdrop —
 * vs outlineVariant's 1.46–2.12:1), 1dp primary at 0.65 selected.
 * Neutral/accent flat stroke only — no gradient, sheen or rim glow.
 * DEFAULT returns the Material default border exactly. */
@Composable
fun glassControlChipBorder(selected: Boolean): BorderStroke? =
    if (LocalVisualStyle.current == VisualStyle.DEFAULT)
        FilterChipDefaults.filterChipBorder(enabled = true, selected = selected)
    else if (selected) BorderStroke(1.5.dp,
        MaterialTheme.colorScheme.primary)
    else BorderStroke(1.dp,
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))

/** Selected FilterChip colours with NO highlight fill in glass styles.
 * Round 11: the selected chip is transparent (selection is shown by the
 * primary label/icon and a faint primary border at 0.25, not by a fill).
 * DEFAULT keeps the Material default exactly.
 *
 * Round 27: both states carried the same floored glass fill as the
 * bottom pill (chromePillColor(), 0.55 floor since round 48) instead
 * of transparent — a neutral glass fill, not a highlight: selection
 * still shown only by the primary label/icon and border, exactly as
 * round 11 requires.
 *
 * Round 62: this now delegates to the control-cluster colours above
 * (0.45 floor, onSurface label, selected fill = unselected fill in
 * Neon too — the round-59/60 primary 0.08 selected wash is removed).
 * The Discover tab chips (فیلم‌ها/سریال‌ها/تلویزیون) reach their fill
 * only through here, and Jason's round-62 screenshot shows them in
 * the same opaque-slab class as the Live TV pills; the other callers
 * (genre filter chips, GenreResults tabs) are the same backdrop-
 * sitting chip class and move with it for one consistent glass set.
 * The chrome-pill floor itself is untouched — header pill, bottom
 * pill, TV sidebar and settings pills stay at 0.55. DEFAULT still
 * returns the Material default exactly. */
@Composable
fun glassFilterChipColors(): SelectableChipColors = glassControlChipColors()

@Composable
fun Modifier.glassChrome(shape: Shape = RoundedCornerShape(0.dp)): Modifier =
    if (LocalVisualStyle.current == VisualStyle.DEFAULT) this
    else this.glassBorder(shape)

@Composable
fun chromeContainerColor(): Color =
    // Round 27: the same 0.60 floor as the floating pills (0.65 before
    // round 41). The only remaining caller is the TV sidebar (SidebarNavigation.kt); the
    // bottom pill and header pill already moved to chromePillColor() in
    // round 24, so the sidebar was the one chrome surface still on the
    // bare 0.35/0.40 fill. DEFAULT still returns the opaque surface.
    chromePillColor()

/** Round 24 — the shared alpha floor for the two floating chrome pills
 * (bottom navigation, BottomNavigation.kt, and header, MainSectionHeader.kt).
 * A single constant for both, so the set always matches.
 *
 * Round 23 deleted the round-22 0.85 floor and used the bare glass surface
 * (35% dark / 40% light) as the pill fill. Jason tested v2.24.0 (screenshots
 * 55772 / 55774, dark Glass, teal accent): over bright posters the pills
 * wash out and the labels are barely visible. Hand-computed, the dark Glass
 * fill at 0.35 over a pale-sky poster strip (#DCE8F5) composites to #9DA8B9,
 * on which the inactive label (#E0E5F2) is 1.91:1 and the active teal label
 * (#5CC3B5, readableAccent) is 1.14:1; over pure white 1.59:1 / 1.05:1. The
 * pill edge itself is ~1.9:1 against white, so the pill does not even read
 * as a surface — the labels float directly on the poster.
 *
 * The floor is 0.65 in glass styles only, applied as
 * maxOf(surface.alpha, 0.65) — the same idiom as glassDialogColor's 0.78
 * floor. The bare alphas (0.349 dark, 0.40 light) are below it in all four
 * glass combos (dark/light x Glass/Neon), so it applies everywhere there;
 * DEFAULT returns the opaque surface untouched. At 0.65 the dark Glass fill
 * over a pale-sky strip composites to #667285 (inactive 3.86:1, active
 * 2.30:1) and over pure white to #737A89 (inactive 3.42:1, active 2.04:1);
 * the pill edge is 4.31:1 against white, so the pill reads as a slab again.
 * 0.60 was the round-23 anticipation, but it leaves the inactive label at
 * 2.98:1 over pure white — just under the 3:1 bar — while 0.65 is the lowest
 * floor that clears 3:1 in the worst case. 0.70 would gain little (active
 * still 2.35:1 over white; no moderate floor can lift a mid-luminance
 * accent to 4.5:1 over a bright poster — even the rejected 0.85 floor only
 * reached 3.78:1) and costs glassiness. 35% of the backdrop still shows
 * through at 0.65 — more than twice the 15% the rejected 0.85 floor left —
 * so the glow and poster hues still show through, the fill stays
 * translucent, and the edge stays glassChrome's plain faint 1dp border
 * with no highlight and no shadow.
 *
 * Round 41 — the floor drops to 0.60 after all, because Jason tested
 * v2.40.0 (screenshots 56519 / 56521, Home in both glass modes) and the
 * chrome still reads almost solid: at 0.65 only 35% of the backdrop
 * shows through, and over the near-flat olive StyleBackdrop there is
 * almost no variation for that 35% to reveal. 0.60 is the value round 24
 * rejected only for the single worst case — pure-white poster in dark
 * Glass, inactive 2.98:1, a rounding-level miss of the 3:1 bar — while
 * every other case clears it: dark Glass inactive 3.40:1 over a
 * pale-sky strip, dark Neon 3.97:1 / 3.47:1 (pale sky / white), light
 * Glass 6.60:1 over a dark strip. The pill edge and the plain faint 1dp
 * border still define the pill, and 40% of the backdrop now shows
 * through instead of 35%. The active accent label's honest limit stands
 * (2.66:1 over white at 0.60 in dark Glass, was 2.04:1 at 0.65 —
 * actually better, because the composite is darker; still below 3:1).
 * Cards go lower still (GlassCardAlphaFloor, 0.45 below) because they
 * sit over the controlled backdrop, not over scrolling posters — the
 * pill floor stays the higher of the two for exactly that reason.
 *
 * Round 48, item 4 — the floor drops 0.60 -> 0.55 (Jason: more glass
 * everywhere). 45% of what is behind now shows through the header pill,
 * filter chips and TV sidebar. Honest cost, same worst case as round
 * 41: dark Glass inactive label over a pure-white poster drops
 * 2.98:1 -> ~2.60:1 (the bottom pill itself has real Haze blur on
 * capable devices — HazeGlass.kt, blur radius raised to 28dp this
 * round, which averages that white poster down; the header pill and
 * chips sit over the controlled backdrop, where contrast stays high:
 * light Glass text ~5.6:1 even over a near-black strip). The plain
 * faint border rises 0.12 -> 0.15 alpha so the pill edge still reads
 * as a slab at the lower fill — still matte, no highlight. */
val ChromePillAlphaFloor: Float = 0.55f

@Composable
fun chromePillColor(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (LocalVisualStyle.current == VisualStyle.DEFAULT) surface
    else surface.copy(alpha = maxOf(surface.alpha, ChromePillAlphaFloor))
}

/** Round 41 — the glass fill for cards, rows, panels and sheets, split
 * off from the chrome-pill floor. Cards sit over the StyleBackdrop (a
 * controlled gradient/glow, Theme.kt), never over scrolling posters, so
 * they can go much lower than the floating pills without washing out
 * their labels: at 0.45 the dark Glass fill over the brightest new
 * backdrop spot (gradient lerp 0.24 + Glass glow 0.22 over a yellow
 * accent, composite #716435) is #504E3E, on which white text is 8.40:1
 * and the yellow accent text 5.95:1; over plain background #1A2335,
 * white text is 15.72:1. Dark Neon is the same or better (9.01:1 /
 * 6.39:1 over its brightest spot); light Glass is 13.81:1 over a darker
 * olive pool. 55% of the backdrop now shows through a card (was 35% at
 * the 0.65 floor) — the backdrop's navy-to-olive variation finally reads
 * through the fill, which is what makes a card look like glass instead
 * of a solid slab. DEFAULT returns the opaque surface untouched, exactly
 * as chromePillColor does. Dialogs/menus keep their own 0.78 floor
 * (glassDialogColor) and are NOT moved here: they sit over
 * scrim-dimmed content, not the backdrop.
 *
 * Round 48, item 4 — the floor drops 0.45 -> 0.36, with the backdrop
 * variation raised to match (Theme.kt StyleBackdrop). 64% of the
 * backdrop now shows through a card. Worst case hand-computed against
 * the new brightest backdrop spot (yellow accent): white text ~6.9:1
 * and variant text ~5.4:1 in dark Glass; dark text ~8.9:1 and variant
 * ~4.8:1 in light Glass over its darkest pool — body text stays well
 * clear of 4.5:1 everywhere. Dialogs/menus/sheets keep their own
 * higher floor (0.68 since this round). */
val GlassCardAlphaFloor: Float = 0.36f

@Composable
fun glassCardColor(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (LocalVisualStyle.current == VisualStyle.DEFAULT) surface
    else surface.copy(alpha = maxOf(surface.alpha, GlassCardAlphaFloor))
}

/** The one glass fill every card, row and panel uses in glass styles.
 *
 * Round 9 — root cause of the "solid navy" cards: call sites that used
 * scheme.surfaceVariant as a container fill (40% dark / 45% light) put a
 * second, more opaque navy over the card fill or over the backdrop, and
 * next to 35% cards they read as solid navy slabs (screenshots 54730 /
 * 54732). In glass styles those fills now use the same surface fill as
 * GlassCard itself; in DEFAULT the legacy colour is returned untouched, so
 * DEFAULT renders byte-for-byte as before.
 *
 * Round 27 — unify glassiness with the bottom pill: in glass styles the
 * fill is now chromePillColor(), i.e. the scheme surface floored at
 * ChromePillAlphaFloor (0.65, round 24) instead of the bare 0.35/0.40
 * surface. Every glassFill() call site — GlassCard containers, settings
 * rows, picker rows, search field, link/episode cards, player panels,
 * SEE ALL pill, banner shimmer — catches up to the bottom menu in one
 * place, with no highlight added (still the plain faint 1dp border from
 * glassBorder, no gradient border / sheen / coloured shadow, round 11).
 * Text contrast only improves (same direction as the round-24 pill
 * reasoning: a 0.65 composite over a bright poster is darker in dark
 * mode / lighter in light mode than the bare fill). The bare surface
 * alphas in Theme.kt are unchanged — the floor lives here, at the
 * surface layer, so DEFAULT still returns the legacy colour untouched.
 * Deliberate state tints that bypass glassFill (e.g. a selected
 * primaryContainer, transparent in glass since round 11) are NOT
 * floored: they are selection state, not glass fill.
 *
 * Round 41 — glassFill() now returns glassCardColor(), the separate
 * 0.45 card floor (see GlassCardAlphaFloor above), not chromePillColor()
 * any more. The 0.65 floor unified cards with the pill in round 27, but
 * Jason's v2.40.0 Home screenshots (56519 / 56521) show the result
 * reads almost solid: cards sit over the backdrop, not over posters,
 * so the pill's legibility floor was over-protecting them. Every
 * glassFill() call site moves to 0.45 in one place; the pills, chips
 * and TV sidebar stay on chromePillColor() (0.60 since round 41). */
@Composable
fun glassFill(legacy: Color): Color =
    if (LocalVisualStyle.current == VisualStyle.DEFAULT) legacy
    else glassCardColor()

/** Round 43 (E) — the scrim behind the detail-screen header (SingleMovieScreen /
 * SingleSeriesScreen, 300dp cover + poster + title). In glass styles the scheme surface
 * is translucent (0.35 dark / 0.40 light), so the old 2-stop surface gradient
 * (surface 0.5 -> surface) left the title sitting on a busy cover photo. The scrim now
 * fades to the OPAQUE page background instead: the cover stays visible up top, the title
 * block sits on a near-solid band at the bottom (white title ~15:1 over it in dark glass).
 * A scrim, not a highlight: flat fades, no sheen, no border, no shadow. DEFAULT returns
 * the old gradient exactly, byte-for-byte. */
@Composable
fun detailCoverScrim(): Brush {
    // Round 93: cleaner multi-stop gradient — a soft top scrim
    // so the glass icon discs read over bright backdrops, a
    // clear middle so the artwork shows, and a smooth fade to
    // the opaque page background under the title/meta chips
    // (no hard band where the header meets the page).
    val scheme = MaterialTheme.colorScheme
    val base = scheme.background
    return if (LocalVisualStyle.current == VisualStyle.DEFAULT) {
        Brush.verticalGradient(
            0f to base.copy(alpha = 0.38f),
            0.28f to base.copy(alpha = 0.08f),
            0.62f to base.copy(alpha = 0.55f),
            1f to base
        )
    } else {
        Brush.verticalGradient(
            0f to base.copy(alpha = 0.42f),
            0.28f to base.copy(alpha = 0.05f),
            0.62f to base.copy(alpha = 0.62f),
            0.86f to base.copy(alpha = 0.94f),
            1f to base
        )
    }
}

/** Drop-in replacement for Material Card; explicit focus/click behavior is preserved. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = SmallCardShape,
    colors: CardColors? = null,
    elevation: CardElevation = CardDefaults.cardElevation(),
    onClick: (() -> Unit)? = null,
    // Round 77, item 1: control pills that carry their own defined
    // matte border (glassControlChipBorder) must not stack this
    // card's faint glassBorder on the same bounds — two 1dp strokes
    // read as a thick double rim (Live TV browse pills). Those
    // callers pass false; every other card keeps the faint border.
    showGlassBorder: Boolean = true,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalVisualStyle.current
    val scheme = MaterialTheme.colorScheme
    // Round 10 — one uniform glass fill per card. Callers that passed an
    // explicit containerColor (Settings rows: surface, or surfaceVariant
    // when focused; channel cards; picker rows) stacked a second, more
    // opaque fill over the glass fill, which reads on device as a
    // solid darker rectangle *inside* the translucent glass border — the
    // "inner panel" Jason circled in screenshots 54763/54766, which
    // rounds 8/9 did not fix because those call sites never used
    // glassFill(). In glass styles a surface/surfaceVariant container is
    // therefore normalised to the single glass surface fill. Any OTHER
    // caller colour is a deliberate translucent state tint (selected
    // primaryContainer, primary at low alpha, errorContainer) and is kept
    // exactly, with its content colour. DEFAULT passes the caller's
    // colours through untouched, byte-for-byte as before.
    // Round 27: the single glass fill is now the floored one
    // (glassCardColor(), 0.45 floor since round 41 — chromePillColor()
    // at 0.65 before it; see glassFill). Callers that pass
    // glassFill() already arrive floored, so the pass-through below yields
    // the same fill; callers that pass the raw surface/surfaceVariant are
    // normalised to it here. Deliberate translucent state tints (selected
    // primaryContainer, primary at low alpha, errorContainer) are still
    // kept exactly, per round 10/11. DEFAULT passes the caller's colours
    // through untouched, byte-for-byte as before.
    val flooredSurface = glassCardColor()
    val actualColors = when {
        style == VisualStyle.DEFAULT -> colors ?: CardDefaults.cardColors()
        colors == null -> CardDefaults.cardColors(containerColor = flooredSurface)
        else -> {
            // Note: CardColors.containerColor(enabled)/contentColor(enabled)
            // are internal in Material3 1.3.0, so the base colour properties
            // are used here instead — sufficient for the normalisation
            // check, since callers pass surface/surfaceVariant as the base
            // container colour.
            val requested = colors.containerColor
            if (requested == scheme.surface || requested == scheme.surfaceVariant)
                CardDefaults.cardColors(containerColor = flooredSurface,
                    contentColor = colors.contentColor)
            else colors
        }
    }
    // Round 9: in glass styles a caller's Material elevation adds a flat
    // surfaceTint (accent) wash over the translucent fill — the "strong
    // colour" on every elevated card (Settings rows 4dp, Favorites
    // Playlists card 4dp, Live TV channel cards 2/8dp) — plus a second
    // shadow under the glass edge. Glass gets its edge from glassBorder's
    // plain faint border (round 11: no shadow at all); elevation is
    // forced to 0 in glass styles. DEFAULT passes the caller's elevation
    // through untouched.
    val actualElevation = if (LocalVisualStyle.current == VisualStyle.DEFAULT) elevation
        else CardDefaults.cardElevation(defaultElevation = 0.dp)
    // Round 59, item 6, softened round 60 item 1: Neon cards keep only
    // a very faint diagonal primary→secondary tint behind the
    // translucent container (0.06→0.04 halved to 0.03→0.02), so the
    // card body carries a whisper of the theme colours as soft
    // ambience with no defined edge — the rim strokes/gradient edge
    // that outlined the card are gone (see glassBorder). It sits
    // BEHIND the container colour (modifier background draws first),
    // so text contrast is effectively unchanged. Glass/DEFAULT add
    // nothing.
    val neonTint = if (style == VisualStyle.NEON_GLASS) {
        val brush = remember(scheme.primary, scheme.secondary) {
            Brush.linearGradient(listOf(
                scheme.primary.copy(alpha = 0.03f),
                scheme.secondary.copy(alpha = 0.02f)
            ))
        }
        Modifier.background(brush, shape)
    } else Modifier
    val styledModifier = if (showGlassBorder)
        modifier.then(neonTint).glassBorder(shape)
    else modifier.then(neonTint)
    if (onClick == null) {
        Card(modifier = styledModifier, shape = shape, colors = actualColors,
            elevation = actualElevation, content = content)
    } else {
        Card(onClick = onClick, modifier = styledModifier, enabled = enabled,
            interactionSource = interactionSource, shape = shape, colors = actualColors,
            elevation = actualElevation, content = content)
    }
}

/** Round 67, item 4 — menus are NOT dialogs: a [DropdownMenu] popup has
 * no scrim, so the dialog alpha floor (0.68, justified above by
 * scrim-dimmed content) left menu text sitting directly on whatever
 * busy content was behind it. Jason's Breaking Bad screenshot: the
 * 15+ entry season/track menu was a near-full-screen translucent
 * sheet with the episode list showing through the labels. Menus
 * therefore get their own much higher floor — still a translucent
 * frosted surface in glass styles (6% of the backdrop tint shows),
 * but the content behind can no longer compete with the labels.
 * DEFAULT stays the opaque Material container colour. Dialogs and
 * sheets keep [GlassDialogAlphaFloor] (they really do sit on a scrim). */
val GlassMenuAlphaFloor: Float = 0.94f

/** Round 67, item 4 — the height cap for every dropdown menu, as a
 * fraction of the screen height. Material3's DropdownMenu has no
 * max height of its own: its content Column scrolls internally, but
 * the popup grows to the full window height first, so a long list
 * (seasons/tracks, genres, filter options, favourite groups) became
 * a near-full-screen sheet. Capping at 60% of the screen keeps the
 * anchor and the content behind in view and lets the menu's own
 * internal scroll do the rest; short menus are unaffected (this is
 * a max, not a fixed height). The dp bounds keep the cap sane on
 * short landscape screens (never below 216dp, ~4 rows) and on tall
 * tablets/TVs (never above 520dp). */
internal fun dropdownMenuMaxHeightDp(screenHeightDp: Int): Int =
    (screenHeightDp * 3 / 5).coerceIn(216, 520)

@Composable
fun GlassDropdownMenu(
    expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    // Round 112: no window above the app lock (see
    // dismissWindowWhenAppLocked).
    if (dismissWindowWhenAppLocked { if (expanded) onDismissRequest() }) return
    // Round 47, item 3 — the menu surface itself now takes MenuShape.
    // Before, no shape was passed, so the surface used the Material
    // default (extraSmall, 4dp) while the glass border was drawn at
    // 12dp: the border arc cut across the surface's own corners, the
    // notched double corner in Jason's screenshot. The border also moves
    // from a modifier (drawn UNDER the translucent fill, so the fill
    // washed over it) to DropdownMenu's own border slot, which draws on
    // the surface edge; shadow/tonal elevation go to 0 in glass styles,
    // the same rule GlassCard/GlassAlertDialog already follow, so no
    // shadow step outlines the translucent corners. DEFAULT keeps the
    // Material container colour and elevations, only the corner radius
    // joins the app scale (16dp, like the cards the menu opens from).
    val glass = LocalVisualStyle.current != VisualStyle.DEFAULT
    val scheme = MaterialTheme.colorScheme
    // Round 60, item 1: Neon menus use the same plain faint matte
    // border and zero shadow as Glass. Round 59's primary→secondary
    // gradient rim (0.55/0.38/0.30) and 12dp coloured-lift shadow are
    // removed — no bright outline around the menu in Neon either.
    // Round 67, item 4: bounded height + menu alpha floor (see
    // GlassMenuAlphaFloor / dropdownMenuMaxHeightDp above). The cap
    // is chained before the caller's modifier so a caller heightIn
    // can only tighten it further (constraints intersect).
    val maxMenuHeight = dropdownMenuMaxHeightDp(
        LocalConfiguration.current.screenHeightDp).dp
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest,
        modifier = Modifier.heightIn(max = maxMenuHeight).then(modifier),
        shape = MenuShape,
        containerColor = if (glass)
            scheme.surface.copy(alpha = maxOf(scheme.surface.alpha, GlassMenuAlphaFloor))
            else MenuDefaults.containerColor,
        tonalElevation = 0.dp, // Material menu default (ElevationTokens Level0)
        shadowElevation = if (glass) 0.dp else 3.dp, // Material menu default (Level2)
        border = if (glass)
            BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.15f))
        else null,
        // Round 110: the menu popup is its own window and
        // re-provides unscaled LocalDensity; re-apply the app
        // font-size scale inside it (ScaledWindowSurfaces).
        content = { WithAppFontSize { content() } })
}

@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = DialogShape,
    containerColor: Color = glassDialogColor(),
    tonalElevation: Dp = 6.dp,
    properties: DialogProperties = DialogProperties()
) {
    // Round 112: no window above the app lock. This also covers
    // PlayerAlertDialog, which delegates here.
    if (dismissWindowWhenAppLocked(onDismissRequest)) return
    // Round 10: a tonal elevation blends the surfaceTint (accent) wash
    // over the translucent dialog fill — the same flat-colour wash round 9
    // removed from GlassCard by forcing elevation 0 in glass styles.
    // DEFAULT keeps the caller's tonal elevation exactly.
    val actualTonal = if (LocalVisualStyle.current == VisualStyle.DEFAULT)
        tonalElevation else 0.dp
    // Round 59, item 5: every shared dialog arrives with the same
    // entrance (dialogAppear — spring rise+fade, Motion.kt).
    // Round 60, item 1: neonGlow is now a no-op and glassBorder is the
    // plain matte border in Neon too, so dialogs carry no coloured
    // halo or gradient outline. dialogAppear is outermost so its
    // layer wraps border + surface as one.
    // Round 110: dialog windows re-provide unscaled
    // LocalDensity, so every slot re-applies the app
    // font-size scale (ScaledWindowSurfaces).
    AlertDialog(onDismissRequest = onDismissRequest,
        confirmButton = { WithAppFontSize(confirmButton) },
        modifier = modifier.dialogAppear().neonGlow(shape, elevation = 20.dp)
            .glassBorder(shape),
        dismissButton = dismissButton?.let { slot ->
            { WithAppFontSize(slot) }
        },
        icon = icon?.let { slot -> { WithAppFontSize(slot) } },
        title = title?.let { slot -> { WithAppFontSize(slot) } },
        text = text?.let { slot -> { WithAppFontSize(slot) } },
        shape = shape,
        containerColor = containerColor, tonalElevation = actualTonal,
        properties = properties)
}
