package com.namaplay.app.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.ui.theme.LocalThemeModeControl
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.pressScale
import com.namaplay.app.ui.theme.rememberReducedMotion
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.ThemeManager
import com.namaplay.app.ui.theme.ThemeMode
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.next
import com.namaplay.app.utils.DeviceUtils
import com.namaplay.app.utils.LanguageUtils

/** Round 43 (E) — the flat tonal disc behind the header icon buttons in glass
 * styles: onSurface at 0.08 alpha, so the language + theme controls read as
 * frosted glass discs on the pill instead of bare glyphs floating on it. Flat
 * and uniform — not a highlight (no gradient, no sheen, no shadow, round 11).
 * DEFAULT is untouched (transparent, as before). Both buttons are header-only
 * in usage (MainSectionHeader + the Search headers), so the disc is header chrome.
 *
 * Round 44 — the disc MUST be drawn by the slot Box (see [headerIconDiscBox]),
 * never as a background on the IconButton's own modifier chain: IconButton
 * always lays out a 48dp box (Material3 minimumInteractiveComponentSize +
 * 48dp state layer), so the old `.size(40.dp)` on the IconButton only shrank
 * the *slot* the Row saw while the disc still drew at 48dp — two 40dp-apart
 * slots drawing 48dp discs overlapped by 8dp (screenshot 2026-12-11).
 *
 * Round 67, item 5 — Jason: the header buttons flash dim/bright on
 * bottom-bar section switches. The glyphs, title and logo are
 * opaque and cannot change under the switch; the disc was the one
 * translucent element unique to these buttons. Every section
 * composes its own header pill, and for the frame(s) of the section
 * cut the outgoing and incoming pills overlap at the identical
 * position, so the 0.08-alpha disc (over the 0.55-alpha pill)
 * double-composited and visibly brightened, then settled back —
 * the dim/bright flash, most visible on the small defined discs.
 * When the caller knows the opaque colour behind the disc (the
 * header pill composited over the page background), the disc is
 * therefore drawn as that exact steady-state composite, fully
 * opaque: same shade as before at rest, but overlap, backdrop
 * variation and double-draw can no longer change it. Callers
 * without a known backing (the Search headers, where the disc sits
 * directly on the backdrop and the sequenced fade-through never
 * overlaps two headers) keep the plain translucent disc. */
internal fun headerDiscColor(onSurface: Color, backing: Color): Color =
    onSurface.copy(alpha = 0.08f).compositeOver(backing.copy(alpha = 1f))

/** Round 77, item 3 — Jason: in the glass modes the left side of
 * the header (edge to language button) slightly dims/brightens
 * during the reorder long-press drag. One cause was the dragged
 * element's opaque backing (MainSectionHeader): it was the raw
 * scheme surface at alpha 1, while the resting glass pill is that
 * surface at the 0.55 chrome floor over the backdrop — so at
 * pickup a patch of a different shade (darker in dark glass,
 * brighter in light glass) appeared behind the element and
 * vanished on release, travelling with it across the pill. In
 * DEFAULT the pill is the opaque surface, so the patch was
 * invisible there — glass-only, as reported.
 *
 * The backing is therefore the pill's exact resting shade — pill
 * composited over the page background, fully opaque (the same
 * [discBacking][headerDiscColor] the discs already use, round
 * 67): still opaque, so a neighbour never shows through the
 * dragged element, but with no shade step at pickup or release
 * and no change under double-draw. DEFAULT is identical to the
 * old backing (opaque surface over anything is the surface). */
internal fun headerPillBackingColor(pill: Color, background: Color): Color =
    pill.compositeOver(background.copy(alpha = 1f))

/**
 * Round 80, item 6 — Jason: flash fixed in round 79, but the
 * glass header pill is now too dark/matte against the bluish
 * background (screenshot: dark slate pill on a lighter blue
 * backdrop). Cause: round 79 composited the 0.55 pill over the
 * FLAT page background, but the pill never actually sat over
 * that colour — pre-round-79 it sat over the StyleBackdrop,
 * whose gradient band behind the header is the background
 * lerped 0.30 toward the primary (Theme.kt) plus the glow
 * pool. Compositing over flat background threw that lightening
 * away, so the opaque pill landed a full shade darker than
 * the translucent one it replaced (dark Glass, default accent:
 * #1D2538 instead of ~#3E4963 over gradient+glow) and darker
 * than the bottom pill, which still blurs/tints over the real
 * backdrop.
 *
 * The pill body (and the discs/drag backing, which share this
 * one shade) therefore composites over the backdrop's gradient
 * band colour — background lerped [HeaderBackdropTint] toward
 * the primary, the same 0.30 the Glass gradient uses (Neon's
 * band peaks at 0.36; 0.30 keeps one static shade for both).
 * Still fully opaque, so the round-79 invariant is untouched:
 * double-draw, section overlap and the Neon glow pulse (the
 * part deliberately NOT baked in — it is the animated part)
 * cannot change the shade. Dark Glass default accent lands at
 * #313B53: clearly lighter/bluer, still a step darker than the
 * backdrop band (#3E475F) so the pill reads as matte glass on
 * it, title contrast 5.7:1. Light glass moves the same way the
 * real backdrop does — toward the accent tint instead of
 * near-white (#D8E1F0 vs round-79 #EFF5FD, title 5.1:1).
 * A custom background colour/image and a picked surface colour
 * flow through [background]/[pill] exactly as they flow
 * through the real backdrop; DEFAULT returns the opaque pill
 * exactly, unchanged.
 */
internal const val HeaderBackdropTint: Float = 0.30f

internal fun headerGlassPillColor(
    pill: Color,
    background: Color,
    primary: Color,
    style: VisualStyle
): Color = if (style == VisualStyle.DEFAULT) pill else
    pill.compositeOver(
        lerp(background, primary, HeaderBackdropTint).copy(alpha = 1f))

/** Round 68, item 1 — Jason: «در حالت های شیشه ای آیکون های تغییر
 * زبان و تم کمی پر رنگ شده اند، اصلاح بشه» (in the glass modes the
 * language/theme icons have become a bit too saturated/bold). The
 * glyph tint itself never changed — full-strength primary since the
 * buttons were introduced — but the round-67 opaque disc changed
 * what it sits on: the disc is now the pill composited over the
 * flat page background, so the backdrop glow/gradient no longer
 * lightens it (dark glass) and the defined solid circle makes the
 * full-strength accent glyph pop harder than the surrounding matte
 * glass chrome. In glass styles the glyph is therefore toned to
 * [GlassHeaderGlyphAlpha] of primary over its disc — a step toward
 * the disc colour, still clearly the accent, in line with the
 * muted help glyph (onSurfaceVariant) beside it. DEFAULT keeps
 * full primary exactly as before.
 *
 * No-flash (round 67) is preserved: when the caller knows the disc
 * backing, the toned glyph is composited over the opaque disc
 * colour and drawn fully opaque, so the section-cut overlap of two
 * header pills cannot double-composite (brighten/saturate) it —
 * the same invariant [headerDiscColor] gives the disc. Callers
 * without a known backing (the Search headers, disc directly on
 * the backdrop, sequenced fade-through, never two headers
 * overlapping) get the plain alpha tint over whatever is behind,
 * the same split glassIconDisc already makes. */
internal const val GlassHeaderGlyphAlpha: Float = 0.80f

internal fun headerGlyphColor(
    primary: Color,
    onSurface: Color,
    style: VisualStyle,
    discBacking: Color?
): Color = when {
    style == VisualStyle.DEFAULT -> primary
    discBacking != null -> primary.copy(alpha = GlassHeaderGlyphAlpha)
        .compositeOver(headerDiscColor(onSurface, discBacking))
    else -> primary.copy(alpha = GlassHeaderGlyphAlpha)
}

/** [headerGlyphColor] from the current scheme/style, for header
 * action glyphs that sit on the glass disc (language/theme) or
 * directly on the header pill (TvRefreshButton, no disc/backing). */
@Composable
internal fun headerGlyphTint(discBacking: Color? = null): Color =
    headerGlyphColor(
        primary = MaterialTheme.colorScheme.primary,
        onSurface = MaterialTheme.colorScheme.onSurface,
        style = LocalVisualStyle.current,
        discBacking = discBacking
    )

@Composable
private fun glassIconDisc(discBacking: Color?, discColor: Color? = null): Modifier =
    // Round 83, item 1: an explicit disc colour (the Settings
    // header variant) wins over the glass-disc logic below; null
    // keeps every existing header disc exactly as before.
    if (discColor != null) Modifier.background(discColor, CircleShape)
    else if (LocalVisualStyle.current == VisualStyle.DEFAULT) Modifier
    else Modifier.background(
        if (discBacking != null)
            headerDiscColor(MaterialTheme.colorScheme.onSurface, discBacking)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        CircleShape)

/** Round 44 — header icon-button geometry, shared with the round-44 layout
 * test ([HeaderButtonsRound44Test]). The phone slot/disc is 40dp and the TV
 * one 48dp; [headerIconButtonSpacing] is the gap between the language and
 * theme pair in the header rows, so the two discs — exactly their slot
 * size since round 44 — can never touch, at any width or font scale. */
val headerIconButtonSizePhone = 40.dp
val headerIconButtonSizeTv = 48.dp
val headerIconButtonSpacing = 8.dp

/** Round 44 — the slot Box that owns a header icon button's size, its glass
 * disc and its focus ring, all at the same size. The button inside keeps
 * its 48dp box (minimum touch target, icon centred; round 77:
 * [HeaderGlyphButton] instead of a Material IconButton), so
 * on phones it overflows this Box by 4dp per side — invisibly (transparent
 * box, 24dp icon) — while the *visible* disc is exactly the slot size and
 * two adjacent buttons can no longer draw into each other. The caller's
 * modifier (tvFocusItem) stays on the focusable button, not the Box. */
@Composable
private fun headerIconDiscBox(
    isFocused: Boolean,
    discBacking: Color? = null,
    // Round 83, item 1: explicit disc size/colour for the
    // Settings header variant; null = the header geometry above.
    discSize: Dp? = null,
    discColor: Color? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(discSize ?: if (DeviceUtils.isTv(LocalContext.current))
                headerIconButtonSizeTv else headerIconButtonSizePhone)
            .then(glassIconDisc(discBacking, discColor))
            .settingsFocusBorder(isFocused, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Round 77, item 3 — the language/theme tap target without a
 * Material state layer. These were Material3 IconButtons, whose
 * pressed state-layer/ripple (indication cannot be disabled on
 * IconButton) paints a translucent wash over the disc and the
 * pill around it — the 48dp button box overflows the 40dp disc —
 * for as long as the finger is down. During a reorder long-press
 * drag that wash is on for the hold, then fades out when the drag
 * detector consumes the first move and cancels the press: the
 * language/theme cluster (physical left in Persian) visibly
 * dimmed/brightened mid-drag in the glass modes, where the wash
 * sits over the translucent pill and the defined opaque disc.
 *
 * A plain 48dp Box + clickable with indication = null removes
 * the wash entirely, so opacity is identical at rest, pressed,
 * dragging and released. Everything else is preserved exactly:
 * same 48dp touch target overflowing the disc slot as the
 * IconButton did (round 44), same interactionSource (focus ring
 * on the disc box, pressScale feedback — the designed feedback
 * since round 60, and what the logo button already relies on
 * with its own indication = null), same onClick, button role for
 * accessibility, glyph centred.
 */
@Composable
private fun HeaderGlyphButton(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Round 60, item 5 — in-place language switching. Provided by
 * MainApp (MainActivity.kt) from its language state, exactly like
 * [LocalThemeModeControl] for the theme mode: toggling updates the
 * activity resources + [androidx.compose.ui.platform.LocalConfiguration]
 * + layout direction and recomposes, instead of recreating the
 * whole activity. The old recreate tore down the entire composition
 * (every list, image and scroll position rebuilt behind a blank
 * window frame), which is the flash/hitch Jason reported on this
 * button. Absent outside MainApp (previews): the button falls back
 * to toggle + recreate, as before.
 */
class LanguageControl(
    val language: String,
    val toggle: () -> Unit
)

val LocalLanguageControl = compositionLocalOf<LanguageControl?> { null }

/**
 * Language switcher shown next to the theme button at the top of the
 * main screens. Tapping it toggles EN <-> FA in place through
 * [LocalLanguageControl] (round 60; before that it recreated the
 * activity — the Settings screen's button joined this path in
 * round 84, item 2, after its recreate made the bottom bar jump).
 * (Round 5; round 14: the icon is Translate — the globe/Language
 * glyph read as "web/region" and did not say "change language".)
 */
// The Translate glyph is identical in both languages by design;
// AnimatedContent only provides the morph motion.
@android.annotation.SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
fun LanguageIconButton(
    modifier: Modifier = Modifier,
    // Round 67, item 5: opaque colour behind the glass disc (the
    // header pill over the page background), so the disc can be
    // drawn as a stable opaque composite — see glassIconDisc.
    discBacking: Color? = null
) {
    val context = LocalContext.current
    val control = LocalLanguageControl.current
    // Fallback (preview) language, only read with no live control.
    var fallbackLanguage by remember {
        mutableStateOf(LanguageUtils.getSavedLanguage(context))
    }
    val language = control?.language ?: fallbackLanguage
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    headerIconDiscBox(isFocused = isFocused, discBacking = discBacking) {
        HeaderGlyphButton(
            onClick = {
                if (control != null) {
                    control.toggle()
                } else {
                    fallbackLanguage = LanguageUtils.toggleLanguage(context)
                    (context as? android.app.Activity)?.recreate()
                }
            },
            interactionSource = interactionSource,
            // Round 60, item 5: shared press feedback, like the
            // poster cards (the ripple alone was easy to miss on the
            // glass disc, so the tap read as unresponsive until the
            // whole UI flipped).
            modifier = modifier.pressScale(interactionSource, pressedScale = 0.92f)
        ) {
            // Round 61, item 2: the glyph itself morphs on a language
            // switch (fade + scale + small vertical slide, Standard
            // in / Fast out, mirroring the theme button) instead of
            // sitting static while the whole layout mirrored around
            // it — that stillness is what read as "dry". The icon is
            // the same Translate glyph in both languages; the motion
            // is the feedback. (Round 64: MainActivity's
            // AppearanceChangeFade wash is deleted — it flashed
            // the whole screen blue on theme change; language and
            // theme now both flip instantly with only this glyph
            // morph as feedback.) Reduced motion: plain swap.
            // Round 68, item 1: toned glyph tint in glass styles
            // (see headerGlyphColor); DEFAULT is full primary.
            val glyphTint = headerGlyphTint(discBacking)
            val glyph: @Composable () -> Unit = {
                Icon(
                    imageVector = Icons.Default.Translate,
                    contentDescription = stringResource(R.string.change_language),
                    tint = glyphTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (rememberReducedMotion()) {
                glyph()
            } else {
                AnimatedContent(
                    targetState = language,
                    transitionSpec = {
                        // Round 62: slide+fade only (the scale
                        // leg of the old triple read as mush).
                        // Round 63: slide on headerSpring
                        // (ζ 0.85 / k 900), fade critically damped.
                        (fadeIn(NamaMotion.enter(duration = NamaMotion.Standard)) +
                            slideInVertically(
                                NamaMotion.headerSpring()
                            ) { it / 3 }) togetherWith
                            (fadeOut(NamaMotion.exit(duration = NamaMotion.Fast)) +
                                slideOutVertically(
                                    NamaMotion.headerSpring()
                                ) { -it / 3 })
                    },
                    label = "language-icon"
                ) { _ -> glyph() }
            }
        }
    }
}

/**
 * Round 57, item 9 — theme button replacing the header settings gear
 * (Settings already lives in the bottom bar on phone and in the TV
 * sidebar, so no settings path is lost). Each tap cycles the theme
 * mode light → dark → system → light…; the icon shows the CURRENT
 * mode (sun / moon / half-filled system disc).
 *
 * The change goes through [LocalThemeModeControl], provided by
 * MainApp from the same themeSettings state ThemeSettingsScreen
 * updates via onThemeSettingsChanged and persists via ThemeManager —
 * so it applies immediately app-wide by recomposition (no recreate,
 * no lost scroll/focus), survives restart, and the Theme settings
 * page (which loads from ThemeManager on entry) shows the same mode.
 * Outside MainApp (previews) the control is absent: fall back to
 * saving through ThemeManager + activity recreate, exactly the
 * LanguageIconButton mechanism above.
 *
 * Same glass disc, size and focus ring as the gear it replaces.
 *
 * Round 83, item 1 — the same button also sits beside the language
 * button in the Settings header (only there; the Home / Explore /
 * Favourites header buttons are unchanged, and there is still no
 * heart button in any header). The Settings header is not the
 * main-section pill: its language button is a 48dp
 * [chromePillColor] disc with an onSurfaceVariant glyph (primary
 * on focus), so [settingsDisc] matches that neighbour exactly —
 * same cycle logic, icons, morph and focus ring, only the disc
 * size/colour and glyph tint follow the Settings header. The
 * default (false) is the existing header disc everywhere else.
 */
@Composable
fun ThemeModeIconButton(
    modifier: Modifier = Modifier,
    // Round 67, item 5: see LanguageIconButton's discBacking.
    discBacking: Color? = null,
    // Round 83, item 1: Settings-header disc variant (see above).
    settingsDisc: Boolean = false
) {
    val context = LocalContext.current
    val control = LocalThemeModeControl.current
    // Only read when there is no live control (preview fallback);
    // with a control, its mode is the single source of truth.
    var fallbackMode by remember {
        mutableStateOf(ThemeManager(context).loadThemeSettings().themeMode)
    }
    val mode = control?.mode ?: fallbackMode
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    // Round 83, item 1: read unconditionally (composition locals);
    // only applied when settingsDisc is set.
    val settingsDiscColor = chromePillColor()

    headerIconDiscBox(
        isFocused = isFocused,
        discBacking = discBacking,
        discSize = if (settingsDisc) 48.dp else null,
        discColor = if (settingsDisc) settingsDiscColor else null
    ) {
        HeaderGlyphButton(
            onClick = {
                if (control != null) {
                    control.cycle()
                } else {
                    val themeManager = ThemeManager(context)
                    val nextMode = fallbackMode.next()
                    themeManager.saveThemeSettings(
                        themeManager.loadThemeSettings().copy(themeMode = nextMode))
                    fallbackMode = nextMode
                    (context as? android.app.Activity)?.recreate()
                }
            },
            interactionSource = interactionSource,
            modifier = modifier.pressScale(interactionSource, pressedScale = 0.92f)
        ) {
            // Round 60, item 5: the mode glyph morphs instead of
            // hard-swapping. Round 61, item 2: it was Fast (140ms)
            // both ways at scale 0.7 — over before it registered,
            // and hidden under MainActivity's then-opaque fade
            // overlay. Now the new glyph rises in (fade + scale
            // 0.5 → 1 + slide up) on Standard while the old one
            // sets on Fast, and the overlay peaks below opaque, so
            // the morph is actually visible. Reduced motion: swap.
            // Round 68, item 1: toned glyph tint in glass styles
            // (see headerGlyphColor); DEFAULT is full primary.
            // Round 83, item 1: in the Settings header the glyph
            // follows its language neighbour instead
            // (onSurfaceVariant, primary on focus).
            val headerTint = headerGlyphTint(discBacking)
            val glyphTint = if (settingsDisc) {
                if (isFocused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            } else headerTint
            val icon: @Composable (ThemeMode) -> Unit = { m ->
                Icon(
                    imageVector = when (m) {
                        ThemeMode.LIGHT -> Icons.Default.LightMode
                        ThemeMode.DARK -> Icons.Default.DarkMode
                        ThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
                    },
                    // «حالت تم: تیره» / "Theme Mode: Dark" — existing
                    // theme strings only, no new keys.
                    contentDescription = stringResource(R.string.theme_mode) + ": " +
                        stringResource(when (m) {
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                            ThemeMode.SYSTEM -> R.string.theme_system
                        }),
                    tint = glyphTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (rememberReducedMotion()) {
                icon(mode)
            } else {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        // Round 62: slide+fade only, no scale.
                        // Round 63: slide on headerSpring
                        // (ζ 0.85 / k 900), fade critically damped.
                        (fadeIn(NamaMotion.enter(duration = NamaMotion.Standard)) +
                            slideInVertically(
                                NamaMotion.headerSpring()
                            ) { it / 2 }) togetherWith
                            (fadeOut(NamaMotion.exit(duration = NamaMotion.Fast)) +
                                slideOutVertically(
                                    NamaMotion.headerSpring()
                                ) { -it / 2 })
                    },
                    label = "theme-mode-icon"
                ) { m -> icon(m) }
            }
        }
    }
}
