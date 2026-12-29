package com.namaplay.app.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Scale
import com.namaplay.app.ui.theme.NamaMotion
import com.namaplay.app.ui.theme.chromePillColor
import com.namaplay.app.ui.theme.detailCoverScrim
import com.namaplay.app.ui.theme.glassChrome
import com.namaplay.app.utils.DeviceUtils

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

/**
 * One fact in the meta rows: optional icon + one text.
 * Round 132: the rating fact is the catalogue IMDb rating
 * only («9.1/10») — voter counts and the Rotten Tomatoes
 * percentage are gone (Jason's order) — drawn with the small
 * yellow IMDb badge beside the number, never as name text.
 * [isRating] marks that row so it draws no leading icon slot.
 */
data class DetailsMetaSegmentData(
    val kind: DetailsMetaKind,
    val text: String,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val emphasized: Boolean = false,
    val isRating: Boolean = false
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
 * Round 95: with no container behind the facts, a meta icon
 * sits straight on the backdrop gradient — a caller's pure
 * yellow reads well on the dark scrim but washes out on the
 * light one, so on a light background it deepens to amber.
 * Every other tint (the accent icons, already contrast-checked
 * by the theme) passes through unchanged. (Round 130 removed
 * the rating row's star; this still guards any yellow icon.)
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
        // Round 130 alignment: the rating row draws NO empty
        // leading slot — the IMDb badge starts at the same
        // leading edge as the flag/icons of the rows above,
        // instead of being indented into the text column.
        // No star either: the badge itself marks the rating.
        if (segment?.isRating != true) {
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
                            segment.iconTint, scheme.background,
                            scheme.primary
                        ),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (segment != null) {
            if (!segment.isRating) {
                Spacer(Modifier.width(8.dp))
            }
            val textStyle = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 0.sp,
                lineHeight = 16.sp
            )
            val textWeight = if (segment.emphasized) FontWeight.Bold
                else FontWeight.SemiBold
            val textColor = if (segment.emphasized) scheme.onSurface
                else scheme.onSurface.copy(alpha = 0.92f)
            if (segment.isRating) {
                // Round 132: small IMDb badge + catalogue
                // rating only, one line, mirrored in fa.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ImdbBadge()
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = segment.text,
                        style = textStyle,
                        fontWeight = textWeight,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = detailsMetaDisplayText(
                        segment.text, false, segment.kind),
                    style = textStyle,
                    fontWeight = textWeight,
                    color = textColor,
                    maxLines = detailsMetaMaxLines(segment.kind),
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * The IMDb badge, drawn locally (no external asset): the
 * familiar yellow rounded rectangle with black «IMDb» —
 * readable at header size in fa and en alike (the badge
 * itself never localises, like the real logo). Round 132:
 * smaller (9sp, tighter padding) at Jason's order.
 */
@Composable
fun ImdbBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color(0xFFF5C518), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .clearAndSetSemantics { contentDescription = "IMDb" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "IMDb",
            color = Color.Black,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Backdrop artwork strength: faded enough that the title/meta
 * over the [detailCoverScrim] gradient stay readable, while
 * the poster/cover still reads as the header artwork. (Was
 * 0.85 — too strong at the old full-width height.)
 */
internal const val DetailsBackdropAlpha = 0.85f

/**
 * Portrait-phone header height as a multiple of the screen
 * width. Was 1.5 (the poster's own 2:3 ratio at full width —
 * a ~540dp header on a 360dp phone, far too big). Round 136:
 * at 1.05 the poster is drawn [ContentScale.Crop] anchored
 * to the top, filling the full width with no black side
 * bands (Fit pillarboxed it — Jason's screenshot); the only
 * crop is the bottom strip behind the scrim/title/foreground
 * poster, and heads at the top stay whole.
 */
internal const val DetailsBackdropPosterHeightRatio = 1.05f

/** Wide (tablet/TV/landscape) header height, unchanged from before. */
internal val DetailsBackdropWideHeight: Dp = 300.dp

/** Smallest-width threshold at/above which a device is a tablet. */
internal const val DetailsBackdropTabletMinSmallestWidthDp = 600

/**
 * Which artwork the details backdrop draws and how tall the
 * header box is. [usesCover] is true only on wide screens
 * (tablet/TV/landscape) when a horizontal cover exists.
 */
data class DetailsBackdropSpec(
    val imageUrl: String,
    val height: Dp,
    val usesCover: Boolean
)

/**
 * Backdrop choice, shared by movie and series so the two can
 * never drift:
 * - portrait phone: the POSTER, header height = width x 1.05,
 *   drawn full-width [ContentScale.Crop] anchored top (round
 *   136 — Fit left black side bands). Cover only if no poster.
 * - tablet/TV (and landscape): the horizontal COVER when
 *   available, at the existing wide header height; poster
 *   only when there is no cover, Crop centred so no bands
 *   appear at any aspect ratio.
 */
internal fun detailsBackdropSpec(
    posterUrl: String,
    coverUrl: String,
    screenWidthDp: Int,
    screenHeightDp: Int,
    smallestScreenWidthDp: Int,
    isTv: Boolean
): DetailsBackdropSpec {
    val smallestWidth = smallestScreenWidthDp.takeIf { it > 0 }
        ?: minOf(screenWidthDp, screenHeightDp)
    val portraitPhone = !isTv &&
        smallestWidth < DetailsBackdropTabletMinSmallestWidthDp &&
        screenHeightDp > screenWidthDp
    return if (portraitPhone) {
        DetailsBackdropSpec(
            imageUrl = posterUrl.ifBlank { coverUrl },
            height = (screenWidthDp *
                DetailsBackdropPosterHeightRatio).dp,
            usesCover = false
        )
    } else {
        DetailsBackdropSpec(
            imageUrl = coverUrl.ifBlank { posterUrl },
            height = DetailsBackdropWideHeight,
            usesCover = coverUrl.isNotBlank()
        )
    }
}

/** [detailsBackdropSpec] for the current device/configuration. */
@Composable
fun currentDetailsBackdropSpec(
    posterUrl: String,
    coverUrl: String
): DetailsBackdropSpec {
    val config = LocalConfiguration.current
    return detailsBackdropSpec(
        posterUrl = posterUrl,
        coverUrl = coverUrl,
        screenWidthDp = config.screenWidthDp,
        screenHeightDp = config.screenHeightDp,
        smallestScreenWidthDp = config.smallestScreenWidthDp,
        isTv = DeviceUtils.isTv(LocalContext.current)
    )
}

/**
 * The details backdrop, shared by movie and series: the
 * artwork chosen by [detailsBackdropSpec], filling the whole
 * header box — [ContentScale.Crop] at draw time and
 * [Scale.FILL] at decode time, at [DetailsBackdropAlpha],
 * with the [detailCoverScrim] gradient (down to the page
 * background) over it for title/meta legibility. Portrait
 * phone anchors to the top so heads stay whole and only the
 * scrim-covered bottom crops; wide screens centre the cover.
 * No black bands at any aspect ratio (round 136).
 * Callers size the header box to [DetailsBackdropSpec.height].
 */
@Composable
fun DetailsBackdrop(
    spec: DetailsBackdropSpec,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    // Opaque ambient fill (glass surfaces are translucent, so
    // composite over the page background): a soft vertical
    // wash from surfaceVariant down to the page background,
    // which the scrim then fades into seamlessly.
    val ambient = Brush.verticalGradient(
        listOf(
            scheme.surfaceVariant.compositeOver(scheme.background),
            scheme.background
        )
    )
    Box(modifier = modifier.background(ambient)) {
        val density = LocalDensity.current
        val widthPx = with(density) {
            LocalConfiguration.current.screenWidthDp.dp.roundToPx()
        }
        val heightPx = with(density) { spec.height.roundToPx() }
        Image(
            painter = rememberAsyncImagePainter(
                ImageRequest.Builder(LocalContext.current)
                    .data(spec.imageUrl)
                    .size(widthPx, heightPx)
                    .scale(Scale.FILL) // decode to fill, no bands
                    .crossfade(NamaMotion.Fast)
                    .build()
            ),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(DetailsBackdropAlpha),
            alignment = if (spec.usesCover) Alignment.Center
                else Alignment.TopCenter,
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(detailCoverScrim())
        )
    }
}
