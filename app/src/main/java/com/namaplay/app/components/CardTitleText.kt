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
import androidx.compose.ui.unit.dp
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
 * Compact card geometry (grid and list alike).
 *
 * The typography lineHeight is the baseline-to-baseline distance
 * and stays exactly as designed (20sp on a 14sp bodyMedium) — it
 * is what makes the card read as a standard compact card. What
 * round 125 got wrong was inflating that distance itself to
 * 1.9 x fontSize on every line: the two title lines drifted far
 * apart, a one-line title left a huge empty second line, and the
 * year row grew too, so the whole info area ballooned.
 *
 * The actual large-font fault was narrower: the bundled fonts'
 * natural glyph line (ascent + descent) is taller than the
 * typography lineHeight — up to 1.611 x fontSize for Gandom,
 * 1.562 x for Vazirmatn/Sahel/Samim, 1.5 x for Poppins, less for
 * the other English families — so at large/extra-large font
 * sizes the first line's ascenders and the last line's
 * descenders drew past the measured two-line box and into the
 * row below. That overflow exists once per title, not once per
 * line: a two-line title needs first-line ascent + one
 * baseline distance + last-line descent, i.e.
 * lineHeight + max(lineHeight, 1.62 x fontSize). The 1.62 factor
 * is the tallest bundled family's natural line rounded up, the
 * same in fa and en, so every card keeps one uniform height at
 * any font scale and no glyph reaches the row below.
 */
internal const val CARD_GLYPH_LINE_FACTOR = 1.62f

/** Two-line title reserve height, in the same unit as the inputs. */
internal fun cardTitleReserveHeight(fontSize: Float, lineHeight: Float): Float =
    lineHeight + maxOf(lineHeight, fontSize * CARD_GLYPH_LINE_FACTOR)

/** One meta line (year/country) height: its natural glyph line. */
internal fun cardMetaLineHeight(fontSize: Float, lineHeight: Float): Float =
    maxOf(lineHeight, fontSize * CARD_GLYPH_LINE_FACTOR)

@Composable
fun cardTitleReserveHeight(style: TextStyle): Dp {
    val density = LocalDensity.current
    return with(density) {
        cardTitleReserveHeight(
            fontSize = style.fontSize.toDp().value,
            lineHeight = style.lineHeight.toDp().value
        ).dp
    }
}

@Composable
fun cardMetaLineHeight(style: TextStyle): Dp {
    val density = LocalDensity.current
    return with(density) {
        cardMetaLineHeight(
            fontSize = style.fontSize.toDp().value,
            lineHeight = style.lineHeight.toDp().value
        ).dp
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
        // The typography lineHeight is kept as-is: compact,
        // standard baseline spacing. Glyph overflow past the
        // measured box is absorbed once by the reserve height
        // (see cardTitleReserveHeight), never by stretching
        // every line.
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
 * item 6): the box reports the compact two-line reserve height
 * ([cardTitleReserveHeight]: two typography lines plus the
 * one-time glyph-overflow allowance) so every card in a row keeps
 * the same info-area height and the year/country line stays
 * pinned, while the title inside measures with an unbounded
 * height — an exact-height constraint on the Text itself is what
 * squeezed long titles back to one ellipsised line. The title is
 * top-aligned, so a one-line title sits at the top and only the
 * unused second line is empty, exactly as a standard card.
 */
@Composable
fun CardTitleReserve(
    reserveHeight: Dp,
    modifier: Modifier = Modifier,
    title: @Composable (Modifier) -> Unit
) {
    Box(modifier.fillMaxWidth().height(reserveHeight)) {
        title(
            Modifier.fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
        )
    }
}
