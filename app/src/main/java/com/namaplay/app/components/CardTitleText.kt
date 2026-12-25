package com.namaplay.app.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

/**
 * Round 78, items 2 + 6 — one title text for every poster card / list
 * row / Continue Watching / favourites surface.
 *
 * Item 2 (Jason's screenshot, English UI + Persian titles): a long
 * Persian title on a grid card rendered on ONE ellipsised line with
 * the START of the title eaten («میکی موس تنها…» showed as
 * «یکی موس ت…», «احساس خانه را…» as «حس خانه را…») even though the
 * card reserves a two-line title box. The title Text inherited the
 * UI's layout direction (LTR in English UI) while its paragraph is
 * RTL, and it was measured inside an exact-height modifier: the
 * RTL paragraph in an LTR layout ellipsises against the wrong edge
 * (start clipped at the card's right edge, ellipsis on the left),
 * and the exact height constraint (two line-heights, no room for
 * font padding) left only one line measurable, so it never wrapped
 * to the reserved second line.
 *
 * The fix is per title script, not per UI language: the title's own
 * first strong character decides its direction, and the Text is
 * composed inside that layout direction with an explicit paragraph
 * direction and start alignment — a Persian title in English UI
 * lays out exactly as it does in Persian UI (start at the right,
 * wraps, ellipsis at the end/left), and an English title in
 * Persian UI mirrors the same way. Letter spacing is dropped for
 * RTL titles (the typography's 0.25sp must never be applied to a
 * cursive script) and font padding is off so the reserved
 * two-line height is the real text height.
 *
 * Item 6: titles show up to two lines, then ellipsis. Callers with
 * a uniform info area wrap this in [CardTitleReserve], which keeps
 * the fixed two-line reserve (year/country stay pinned) while the
 * text itself measures unbounded, so the reserve can never squeeze
 * the title back to one line.
 */

/**
 * Direction of the title's own script, from its first strong
 * directional character (digits, punctuation, quotes, ZWNJ and
 * spaces are weak/neutral and skipped, so «۲» or "(2024) …" never
 * decide). Null when the title has no strong character at all —
 * the ambient UI direction then applies, as before.
 */
fun titleScriptDirection(text: String): LayoutDirection? {
    for (char in text) {
        when (Character.getDirectionality(char)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return LayoutDirection.Rtl
            Character.DIRECTIONALITY_LEFT_TO_RIGHT,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return LayoutDirection.Ltr
            else -> Unit // weak/neutral: keep looking for the first strong char
        }
    }
    return null
}

/**
 * Display-only cleanup so a title can always wrap at its word
 * boundaries: non-breaking spaces (provider descriptions carry
 * them) become regular spaces — an NBSP-joined title is one
 * unbreakable word and can only ellipsise on a single line — runs
 * of spaces collapse and the edges trim (a trailing space run
 * shifts an RTL line's glyphs off its start edge). ZWNJ half-spaces
 * are meaningful Persian orthography and are kept. The stored
 * title is untouched; this only shapes what the card draws.
 */
fun normalizeCardTitle(text: String): String = text
    .replace('\u00A0', ' ') // no-break space
    .replace('\u202F', ' ') // narrow no-break space
    .replace('\u2007', ' ') // figure space (non-breaking)
    .replace("\uFEFF", "")
    .replace(Regex("[ \\t]+"), " ")
    .trim()


/**
 * Round 125: the line height a card title really needs. The
 * typography lineHeight (20sp on a 14sp bodyMedium) is tighter
 * than Vazirmatn's glyphs: at large app/system font sizes the
 * unbounded title text drew past its two-line reserve and over
 * the year/country row below it (Jason's circled screenshot).
 * Reserve and render at max(lineHeight, 1.9 x fontSize) so
 * the reserve always contains the glyphs, fa and en, at any
 * font scale; the info area grows instead of overlapping.
 */
@Composable
fun cardTitleLineHeight(style: TextStyle): Dp {
    val density = LocalDensity.current
    return with(density) {
        maxOf(
            style.lineHeight.toDp(),
            style.fontSize.toDp() * 1.9f
        )
    }
}

/**
 * A card/list title: up to [maxLines] lines (two by default, round
 * 78 item 6), then ellipsis, laid out in the title script's own
 * direction (item 2). Fills the available width so start alignment
 * is against the card edge, exactly as the plain Text it replaces.
 */
@Composable
fun CardTitleText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = 2
) {
    val display = normalizeCardTitle(text)
    val direction = titleScriptDirection(display)
    val titleStyle = style.copy(
        // Round 125: render at the reserved line height (see
        // cardTitleLineHeight) so tall glyphs stay inside it.
        lineHeight = if (style.lineHeight.value >= style.fontSize.value * 1.9f) style.lineHeight else style.fontSize * 1.9f,
        textAlign = TextAlign.Start,
        textDirection = when (direction) {
            LayoutDirection.Rtl -> TextDirection.Rtl
            LayoutDirection.Ltr -> TextDirection.Ltr
            null -> style.textDirection
        },
        // Cursive scripts must not be letter-spaced.
        letterSpacing = if (direction == LayoutDirection.Rtl) 0.sp else style.letterSpacing,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val content: @Composable () -> Unit = {
        Text(
            display,
            style = titleStyle,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.fillMaxWidth()
        )
    }
    if (direction != null) {
        // The layout direction is what resolves TextAlign.Start and
        // the ellipsis edge; giving the title its script's direction
        // makes an opposite-script title behave exactly as it does
        // in a matching UI instead of clipping its start.
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            content()
        }
    } else {
        content()
    }
}

/**
 * The uniform two-line title reserve (round 11 geometry, round 78
 * item 6): the box reports exactly two title lines so every card
 * in a row keeps the same info-area height and the year/country
 * line stays pinned, while the title inside measures with an
 * unbounded height — an exact-height constraint on the Text itself
 * is what squeezed long titles back to one ellipsised line.
 * [lineHeight] is the title style's line height in dp (already
 * font-scale aware at the call site).
 */
@Composable
fun CardTitleReserve(
    lineHeight: Dp,
    modifier: Modifier = Modifier,
    title: @Composable (Modifier) -> Unit
) {
    Box(modifier.fillMaxWidth().height(lineHeight * 2)) {
        title(
            Modifier.fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
        )
    }
}
