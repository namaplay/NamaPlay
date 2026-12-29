package com.namaplay.app.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.TextUnitType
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
 * Item 6: titles show up to [maxLines] lines, then ellipsis.
 * Row-aligned callers (poster grid/Home/Similar/Bookmarks/
 * search, Continue Watching, Live TV channel cards) pass
 * [CARD_TITLE_LINES] — two lines again (Jason, round 130
 * follow-up): year/country moved to a small line ABOVE the
 * poster (his Similar Titles screenshot), so below the poster
 * only the title remains and it gets its full two-line slot.
 * Full-width list rows keep two lines (not row-aligned).
 * Row callers wrap this in [CardTitleReserve], which keeps a
 * fixed compact two-line slot
 * (whatever follows stays pinned at the same Y in the row)
 * while the text itself measures unbounded, so the slot can never
 * squeeze the title back to one line.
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
 * Round 129/130 — compact uniform card slots (row-aligned
 * surfaces).
 *
 * Round 128 removed the reserved second title line, so a two-line
 * title made its card taller and pushed the year/country (or the
 * resume pill / category chip) below its neighbours' — Jason's
 * grid/Home/Live TV screenshots. Every row-aligned card now
 * reserves the same compact slot: exactly [CARD_TITLE_LINES]
 * lines at the card's compact line height (at most 1.28 x
 * fontSize since round 130, see compactCardLineHeightSp in
 * CompactPosterCard.kt), no extra padding and no glyph
 * allowance. That is what keeps this from recreating round 125,
 * which stretched every line to 1.9 x fontSize (53.2sp title
 * reserve at fontScale 1.0): the title slot is 2 x 17.92 =
 * 35.84dp for the 14sp grid title, and
 * the bundled fonts' glyph
 * overflow past the measured line box (natural line up to
 * ~1.61 x fontSize) is absorbed by the gaps around the slot.
 * Same formula fa and en and at every font-size slider step,
 * because the slot derives from the style's sp line height
 * through LocalDensity.
 */

/** Lines in the uniform title/name slot on row-aligned cards. */
internal const val CARD_TITLE_LINES = 1

/** Fallback line factor when a style carries no lineHeight. */
internal const val CARD_SLOT_LINE_FACTOR = 1.28f

/**
 * Fixed slot height for [lines] lines at [lineHeight] (same unit
 * in and out), plus [interLineGap] between stacked lines (the
 * poster meta slot's 2dp year->country gap). Pure.
 */
internal fun cardTextSlotHeight(
    lineHeight: Float,
    lines: Int,
    interLineGap: Float = 0f
): Float = lineHeight * lines + interLineGap * (lines - 1).coerceAtLeast(0)

/** [cardTextSlotHeight] for a style, in dp at the current font scale. */
@Composable
fun cardTextSlotHeight(
    style: TextStyle,
    lines: Int,
    interLineGap: Dp = 0.dp
): Dp {
    val density = LocalDensity.current
    val lineHeightDp = with(density) {
        when {
            style.lineHeight.type == TextUnitType.Sp -> style.lineHeight.toDp()
            style.fontSize.type == TextUnitType.Sp ->
                (style.fontSize.value * CARD_SLOT_LINE_FACTOR).sp.toDp()
            else -> 0.dp
        }
    }
    return lineHeightDp * lines + interLineGap * (lines - 1).coerceAtLeast(0)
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
        // The caller's compact lineHeight is kept as-is:
        // standard baseline spacing. Glyph overflow past the
        // measured box is absorbed by the gaps around the
        // slot (see cardTextSlotHeight), never by stretching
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
 * Round 129/130 — a minimum-height text slot on a row-aligned
 * card: the box reports at least [slotHeight]
 * ([cardTextSlotHeight]: compact line height x lines, no extra
 * padding) so every card in a row keeps the same info-area
 * height and whatever follows (meta, resume pill, category
 * chip) stays pinned at the same Y, while the content inside
 * measures with an unbounded height — an exact-height
 * constraint on the Text itself is what squeezed long titles
 * back to one ellipsised line (round 78). Round 130: minimum,
 * not exact, so content that legitimately needs more room
 * (the meta's wrapped country line) grows its own card instead
 * of painting over the next row, and no card reserves that
 * second line unused. Content is top-aligned, so a one-line
 * title sits at the top and only the unused second line is
 * empty, exactly as a standard card. [contentAlignment]
 * centres the Live TV category pill horizontally in its slot.
 */
@Composable
fun CardTextSlot(
    slotHeight: Dp,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable (Modifier) -> Unit
) {
    Box(
        modifier.fillMaxWidth().heightIn(min = slotHeight),
        contentAlignment = contentAlignment
    ) {
        // Unbounded height only: width stays the content's own
        // (titles fill it themselves; the category pill wraps).
        content(
            Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true)
        )
    }
}

/** The uniform two-line title slot: [CardTextSlot] for titles. */
@Composable
fun CardTitleReserve(
    reserveHeight: Dp,
    modifier: Modifier = Modifier,
    title: @Composable (Modifier) -> Unit
) {
    CardTextSlot(slotHeight = reserveHeight, modifier = modifier, content = title)
}
