package com.namaplay.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.glassChrome

/**
 * Modernised details header pieces, shared by the movie and
 * series details screens so the two can never drift: the meta
 * facts (round 95 — NO box or container at all, neither glass
 * nor solid: flag + country + year + seasons/duration +
 * rating as text and icons directly over the backdrop
 * gradient, in tidy aligned rows), glass icon
 * discs (back / favourite / follow bell) and the poster frame
 * (radius + shadow + faint border). Layout order and every
 * function below the header are untouched; these only restyle
 * what was already there.
 */

/** Poster corner radius in the details header (was 16dp). */
val DetailsPosterShape = RoundedCornerShape(18.dp)

/**
 * Poster frame: soft shadow so the poster lifts off the
 * backdrop, the shared 18dp radius, and the plain faint glass
 * border. Apply before clip/background/clickable.
 */
@Composable
fun Modifier.detailsPosterFrame(): Modifier = this
    .shadow(elevation = 14.dp, shape = DetailsPosterShape, clip = false)
    .clip(DetailsPosterShape)
    .glassChrome(DetailsPosterShape)

/**
 * Glass disc behind a header icon button (back / heart / bell):
 * the chrome pill fill + plain faint border, so bare white
 * icons over a bright backdrop become readable glass buttons.
 * Apply after the caller's padding, before the focus border.
 */
@Composable
fun Modifier.detailsGlassDisc(): Modifier = this
    .background(chromePillColor(), CircleShape)
    .glassChrome(CircleShape)

/**
 * The facts the meta panel can hold, in their fixed display
 * order: country (with its flag), year, seasons/episodes for
 * a series or duration for a movie, then the IMDb rating.
 */
enum class DetailsMetaKind { Country, Year, SeasonsOrDuration, Rating }

/** One fact in the meta rows: optional icon + one text. */
data class DetailsMetaSegmentData(
    val kind: DetailsMetaKind,
    val text: String,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val emphasized: Boolean = false
)

/**
 * The segments the rows actually draw — blank facts dropped,
 * at most one segment per kind (the first wins), in the fixed
 * [DetailsMetaKind] order whatever order the caller built them
 * in, so movie and series can never drift apart.
 */
internal fun detailsMetaSegments(
    segments: List<DetailsMetaSegmentData>
): List<DetailsMetaSegmentData> =
    segments.filter { it.text.isNotBlank() }
        .distinctBy { it.kind }
        .sortedBy { it.kind.ordinal }

/**
 * Round 99: one fact per line, stacked vertically in the
 * fixed kind order. Missing facts close up; a flag with no
 * country segment still gets its own country line.
 */
internal fun detailsMetaRows(
    segments: List<DetailsMetaSegmentData>,
    hasFlag: Boolean
): List<List<DetailsMetaKind>> {
    val present = segments.map { it.kind }.toSet()
    return DetailsMetaKind.values()
        .filter { kind ->
            kind in present ||
                (kind == DetailsMetaKind.Country && hasFlag)
        }
        .map { listOf(it) }
}

/**
 * Round 95: with no container behind the facts, the rating
 * star sits straight on the backdrop gradient — the caller's
 * pure yellow reads well on the dark scrim but washes out on
 * the light one, so on a light background it deepens to amber.
 * Every other tint (the accent icons, already contrast-checked
 * by the theme) passes through unchanged.
 */
internal fun detailsMetaIconTint(
    iconTint: Color?,
    background: Color,
    fallback: Color
): Color = when {
    iconTint == null -> fallback
    iconTint == Color.Yellow && background.luminance() > 0.5f ->
        Color(0xFFF9A825)
    else -> iconTint
}

/**
 * How one fact's text is drawn: in the narrow phone title
 * column a compound fact's « · » becomes a line break, so the
 * two halves sit as two neat start-aligned lines inside their
 * cell — no dangling dot at a wrapped line's end, and the cell
 * beside it stays vertically centred. Plain facts (country,
 * year, duration) contain no « · » and pass through unchanged.
 */
internal fun detailsMetaDisplayText(
    text: String,
    stacked: Boolean,
    kind: DetailsMetaKind? = null
): String = text // Round 98: every fact stays on one line.

/** Round 98: no meta fact ever wraps/stacks (rating included). */
internal fun detailsMetaMaxLines(kind: DetailsMetaKind): Int = 1

/**
 * The meta facts under the details title (round 99): a tidy
 * vertical list, one fact per line — country, year,
 * seasons/episodes (series) or duration (movie), then rating.
 * Text and icons sit directly over the backdrop gradient with
 * NO box or container. Every line shares the same fixed-width
 * leading slot, so flags/icons align down the list in fa and
 * en (mirrored by layout direction), and each fact stays on
 * one line.
 */
@Composable
fun DetailsMetaBar(
    segments: List<DetailsMetaSegmentData>,
    modifier: Modifier = Modifier,
    flagContent: @Composable (() -> Unit)? = null
) {
    val visible = detailsMetaSegments(segments)
    if (visible.isEmpty() && flagContent == null) return
    val byKind = visible.associateBy { it.kind }
    val rows = detailsMetaRows(visible, flagContent != null)
    Column(
        modifier = modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { row ->
            val kind = row.single()
            DetailsMetaCell(
                segment = byKind[kind],
                flagContent = if (kind == DetailsMetaKind.Country) {
                    flagContent
                } else null,
                modifier = Modifier.heightIn(min = 22.dp)
            )
        }
    }
}

/** Fixed leading slot so every flag/icon aligns vertically. */
internal val DetailsMetaIconSlotWidth: Dp = 22.dp

/** One line of the meta list: aligned flag/icon, then text. */
@Composable
private fun DetailsMetaCell(
    segment: DetailsMetaSegmentData?,
    flagContent: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.widthIn(min = DetailsMetaIconSlotWidth),
            contentAlignment = Alignment.Center
        ) {
            when {
                flagContent != null -> flagContent()
                segment?.icon != null -> Icon(
                    imageVector = segment.icon,
                    contentDescription = null,
                    tint = detailsMetaIconTint(
                        segment.iconTint, scheme.background, scheme.primary
                    ),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (segment != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = detailsMetaDisplayText(segment.text, false, segment.kind),
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 0.sp,
                    lineHeight = 16.sp
                ),
                fontWeight = if (segment.emphasized) FontWeight.Bold
                    else FontWeight.SemiBold,
                color = if (segment.emphasized) scheme.onSurface
                    else scheme.onSurface.copy(alpha = 0.92f),
                maxLines = detailsMetaMaxLines(segment.kind),
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
