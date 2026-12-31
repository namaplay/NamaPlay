package com.namaplay.app.components

import com.namaplay.app.utils.cachedRegex

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.Context
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import com.namaplay.app.R
import com.namaplay.app.data.model.PopularActors
import com.namaplay.app.data.model.StreamingPlatforms
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.data.repository.dedupeRepeatedFaTitle
import com.namaplay.app.data.repository.isNameLabelPhrase
import com.namaplay.app.data.repository.isNearDuplicateFaTitle
import com.namaplay.app.data.repository.isPersianTitleFragment
import com.namaplay.app.data.repository.splitNameSentenceTail
import com.namaplay.app.data.repository.stripLeadingNameLabelPhrase
import com.namaplay.app.data.repository.truncateNameAtOtherScript
import com.namaplay.app.data.repository.QualitySize
import com.namaplay.app.data.repository.QualitySizePair
import com.namaplay.app.data.repository.embeddedQualitySizePairs
import com.namaplay.app.data.repository.extractQualityTokensWithProse
import com.namaplay.app.data.repository.qualityNumberOf
import com.namaplay.app.data.repository.normalizeQualityToken
import com.namaplay.app.data.repository.parseDescriptionQualitySizePairs
import com.namaplay.app.data.repository.parseDescriptionQualitySizesCached
import com.namaplay.app.data.repository.qualityVariantRank
import com.namaplay.app.navigation.CreditKind
import com.namaplay.app.navigation.tvFocusItem
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.namaplay.app.ui.theme.LocalVisualStyle
import com.namaplay.app.ui.theme.SmallCardShape
import com.namaplay.app.ui.theme.VisualStyle
import com.namaplay.app.ui.theme.glassCardColor
import com.namaplay.app.utils.CacheUtils
import com.namaplay.app.utils.formatMovieLinkSizeText
import com.namaplay.app.utils.LanguageUtils
import com.namaplay.app.data.model.formatDurationMinutes
import com.namaplay.app.data.model.isTrailerQuality
import com.namaplay.app.utils.formatDurationText
import com.namaplay.app.utils.formatRatingOutOf10
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.utils.localizeDigitsPreservingCodeTokens
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowDown

/**
 * Round 51 (item 7) — the ONE Show more / Show less button, shared by
 * the description-section toggle, the plot/about card toggles (via
 * [ExpandableText]) and the unparsed-description fallback. Jason's
 * screenshot (movie details, dark Glass) showed the section button
 * lighter than the plot-card button although both nominally used the
 * same fill, `glassFill(surfaceVariant @ 0.7)` — in glass styles
 * glassFill() ignores the legacy colour and returns glassCardColor()
 * (surface floored at 0.36 alpha), so the section button was ONE
 * translucent layer over the page backdrop while the plot button was
 * that same layer stacked on the plot card's identical glassCardColor()
 * fill: effective alpha 0.36 vs 1 − (1 − 0.36)² ≈ 0.59, hence the
 * darker, more saturated lower button (glass-on-glass stacking). The
 * two copies had also drifted apart in text style (labelLarge/SemiBold
 * vs bodyMedium/Bold), padding (12dp vs 8dp vertical) and TV focus
 * (the section toggle had no tvFocusBorder at all).
 *
 * The fix is one component whose fill composites to the SAME result in
 * both placements, instead of one raw colour used in both:
 * - Glass styles: the target look is the section button's — exactly
 *   one glassCardColor() layer over the local backdrop, i.e. the same
 *   composite as every field card. On the backdrop the button draws
 *   that layer itself. On a card ([onCard] — the plot/about cards,
 *   whose GlassCard fill IS glassCardColor()) the card underneath
 *   already provides that one layer, so the button fill is
 *   transparent: the alpha that would bring the stack back to the
 *   target is (a − a) / (1 − a) = 0 for card alpha a. Both buttons
 *   therefore show one glass layer over whatever backdrop is behind
 *   them, stay translucent like the cards around them, and differ
 *   only by the backdrop gradient's own variation with position —
 *   exactly like two field cards do. (If the plot/about cards ever
 *   stop using the default GlassCard fill, this coupling must be
 *   revisited.)
 * - DEFAULT: there is no glass layer to compensate with (the plot
 *   card is an opaque Material surface, the backdrop is the scheme
 *   background, and no single translucent alpha over those two
 *   different colours composites to one result), so both placements
 *   draw the same OPAQUE fill: the old section-button colour,
 *   surfaceVariant @ 0.7, pre-composited over the scheme background.
 *   On the backdrop that is pixel-identical to the old button; on the
 *   plot card it now matches it instead of darkening over the card.
 *
 * Shape (SmallCardShape), glass border (GlassCard), label
 * (labelLarge/SemiBold, primary), padding (12dp) and the TV focus
 * border are likewise defined once here, so the control cannot drift
 * apart again. No elevation is set: GlassCard forces 0 in glass
 * styles (round 36 — the shadow halo behind the translucent fill),
 * and DEFAULT keeps the Material card elevation both copies had.
 */
@Composable
private fun ShowMoreLessButton(
    expanded: Boolean,
    onClick: () -> Unit,
    focusKey: String,
    /** True when the button sits on a GlassCard (plot/about card). */
    onCard: Boolean,
    modifier: Modifier = Modifier,
    moreLabelRes: Int = R.string.description_show_more,
    lessLabelRes: Int = R.string.description_show_less
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = when {
        LocalVisualStyle.current == VisualStyle.DEFAULT ->
            scheme.surfaceVariant.copy(alpha = 0.7f).compositeOver(scheme.background)
        onCard -> Color.Transparent
        else -> glassCardColor()
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusItem(focusKey)
            .tvFocusBorder(SmallCardShape)
            .clickable { onClick() }
            .clip(SmallCardShape)
            .zIndex(1f),
        shape = SmallCardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        // Clear text stays (an icon alone would not say whether
        // it opens the summary or the descriptions); a small
        // chevron beside it shows the direction. Slightly
        // shorter than the old 10dp-vertical button.
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(
                    if (expanded) lessLabelRes else moreLabelRes
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.primary
            )
            Spacer(Modifier.width(4.dp))
            val chevronRotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(
                    durationMillis = EXPAND_ANIMATION_MS,
                    easing = FastOutSlowInEasing
                ),
                label = "showMoreChevron"
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
                    .rotate(chevronRotation)
            )
        }
    }
}

/**
 * Duration of the expand/collapse height animations. The
 * summary text animates its height with animateContentSize
 * (a fixed tween, not a spring): the animated size is
 * reported to the parent every frame, so the toggle and
 * the sections below glide with it instead of jumping in
 * one layout pass, which read as stiff. The description's
 * extra rows + quality animate through AnimatedVisibility
 * (expandVertically/shrinkVertically) at the same duration.
 * On collapse, both toggles bring themselves back into
 * view (see [ExpandableText] and the section toggle), so
 * the reader is never left stranded past the collapsed
 * block.
 */
private const val EXPAND_ANIMATION_MS = 320

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpandableText(
    text: String,
    modifier: Modifier = Modifier,
    collapsedMaxLines: Int = 3,
    /** False renders the text + Show more/less only (the caller owns copying). */
    showCopyButton: Boolean = true,
    /**
     * Round 21 (L): false renders the FULL text with no toggle at
     * all. (Round 20 used it to suppress the plot/about toggles
     * while the description section was expanded, so the section
     * had a single Show Less — but that coupled the two states:
     * expanding the section force-expanded the plot. The section
     * toggle now touches only the field list; the cards always keep
     * their own toggle.)
     */
    showToggle: Boolean = true,
    /**
     * Round 51 (item 7): true when this text sits inside a GlassCard
     * (the plot/about cards), so [ShowMoreLessButton] can compensate
     * for the card's glass layer underneath it and composite to the
     * same colour as a button on the page backdrop. The
     * unparsed-description fallback sits on the backdrop: false.
     */
    toggleOnCard: Boolean = false,
    /**
     * Round 58 (item 7): the item title as shown in the header,
     * prepended to the copied text. The copy button copies the
     * displayed text cleaned (see [cleanUnparsedDescriptionCopyText]),
     * never the raw provider block.
     */
    copyTitle: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    var showReadMore by remember { mutableStateOf(false) }
    // Collapse brings the toggle back into view: collapsing a
    // long summary from its bottom would otherwise leave the
    // viewport stranded on whatever followed it.
    val toggleBringIntoView = remember { BringIntoViewRequester() }
    val toggleScope = rememberCoroutineScope()
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    // Round 53 (item 5): localising digits rescans the whole text
    // with regexes; remember it so the toggle recomposition (and
    // every other recomposition of this card) does not redo that
    // work on the tap frame.
    val displayText = remember(text, language) {
        text.localizeDigitsPreservingCodeTokens(language)
    }
    val copyDescriptionLabel = stringResource(R.string.copy_description)

    // Smooth height animation (see EXPAND_ANIMATION_MS): the
    // column's animated size is reported every frame, so the
    // toggle and every sibling below glide with the text.
    Column(
        modifier = modifier.animateContentSize(
            animationSpec = tween(
                durationMillis = EXPAND_ANIMATION_MS,
                easing = FastOutSlowInEasing
            )
        )
    ) {
        // The copy button is pinned to the TOP of this Row, not centred:
        // the Row's height is the description text's height, which grows
        // from 2 lines to the full text when expanded. With
        // CenterVertically the button drifted down to the middle of the
        // expanded text (landing opposite the director line); with Top it
        // stays in the same fixed corner in both states.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                // Display only: every digit inside the provider
                // description (ratings, years, sizes, ...) renders in
                // Persian digits in FA locale — including digits inside
                // technical tokens ("mp4" -> "mp۴", "x265" -> "x۲۶۵")
                // (round 25 rule, superseding round 21). Only URLs,
                // filenames, hex codes and IDs stay Latin. The copy
                // button below copies this displayed text cleaned,
                // with the same digit localisation (round 58).
                text = displayText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = if (!showToggle || expanded) Int.MAX_VALUE else collapsedMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { textLayoutResult ->
                    // Only the COLLAPSED layout may set this:
                    // expanded, maxLines is unbounded so
                    // hasVisualOverflow is always false and
                    // would clear the flag (the toggle then
                    // depended on `|| expanded` and could
                    // vanish/reappear across the collapse
                    // frame). Collapsed-only keeps the flag
                    // stable through expand and collapse.
                    if (!expanded) {
                        showReadMore =
                            textLayoutResult.hasVisualOverflow
                    }
                }
            )
        
            // Copy icon
            if (showCopyButton) {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText(
                            context.getString(R.string.description_clipboard_label),
                            cleanUnparsedDescriptionCopyText(copyTitle, text, language))
                        clipboard.setPrimaryClip(clip)

                        // Show a toast to indicate success
                        android.widget.Toast.makeText(context, R.string.description_copied,
                            android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.tvFocusItem("description-copy")
                        .padding(start = 8.dp).tvFocusBorder(CircleShape)
                        // The button itself carries the label
                        // (the icon is decorative), so TalkBack
                        // announces one «کپی توضیحات» button,
                        // not an unlabelled button + image.
                        .semantics {
                            contentDescription =
                                copyDescriptionLabel
                        }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (showToggle && showReadMore) {
            // The shared Show more/less button (round 51, item 7) —
            // same component as the section toggle, so the two can
            // never render at different darkness again.
            ShowMoreLessButton(
                expanded = expanded,
                onClick = {
                    val collapsing = expanded
                    expanded = !expanded
                    if (collapsing) {
                        // After the collapsed layout lands (two
                        // frames), scroll the toggle back into
                        // view if the collapse left it above
                        // the viewport; a no-op when visible.
                        toggleScope.launch {
                            withFrameNanos { }
                            withFrameNanos { }
                            if (!expanded) try {
                                toggleBringIntoView.bringIntoView()
                            } catch (_: IllegalStateException) {
                                // Detached mid-scroll (item left).
                            }
                        }
                    }
                },
                focusKey = "description-toggle",
                onCard = toggleOnCard,
                modifier = Modifier.padding(top = 8.dp)
                    .bringIntoViewRequester(toggleBringIntoView)
            )
        }
    }
}
/**
 * Round 14 — description section redesign (movie + series details).
 *
 * The provider description is one Persian free-text block of labelled
 * lines ("نام پارسی: …", "کشور: …", "ستارگان: …") followed by the plot
 * ("خلاصه: …" / "داستان: …"). It used to render as plain text lines.
 * [DescriptionDetailsSection] parses that block (see
 * [parseDescriptionSections]) and renders it as tidy cards instead.
 *
 * Round 15 — parser + layout fix. Round 14's parser only looked for the
 * FIRST label on each line and only knew single-word labels, so it merged
 * the next field into the previous one whenever a label was multi-word
 * ("نام اصلی", "امتیاز فیلم", "تاریخ انتشار", "خلاصه سریال" — the
 * single word before the space was never followed by a colon, so the
 * whole line fell through to "continuation of the previous field") or
 * unknown ("بازیگران", "صداپیشگان", "سایر عناوین") or shared a line
 * with another label, or had no colon at all ("کیفیت 480-----720").
 * Measured on 300 live descriptions (150 movies + 150 series):
 * 299/300 items had at least one merged field (1,766 instances; 169 of
 * them the deliberate round-14 حجم→کیفیت merge, the rest genuine
 * mis-splits), and the plot was swallowed in 150/299 items that have one.
 * The new parser below splits every label on a line (longest-first
 * multi-word labels + colon-less "کیفیت <digits>" lists) and recovers
 * 0/300 merged, plot 299/299. Layout (round 15): short fields share an
 * equal-height 2-column grid; long values (cast, quality+sizes)
 * get full-width cards of their own; qualities render as one pill per
 * quality with its size merged into the pill ("1080 · 2 GB", round 16)
 * instead of the raw "108-----720-----480" run that wrapped mid-number.
 *
 * - The ژانر field is NOT rendered here (round 16): a Genres section
 *   already sits above this one, so it was redundant.
 * - The bare "زیرنویس چسبیده پارسی" / dub line at the end of a
 *   description is its own "زیرنویس و دوبله" field (round 16), not the
 *   last line of the plot, and sits in the grid right after the age
 *   rating — so the cell opposite the age rating is never empty.
 * - Round 17: two more trailing lines are lifted out of the plot —
 *   a top-250 ranking badge ("جزء 250 فیلم برتر با رتبه 81") becomes
 *   its own "رتبه" field ("81 از 250 فیلم برتر", next to the rating),
 *   and a "search this word for the other parts" hint ("برای تماشای
 *   قسمت دیگر انیمیشن این کلمه را سرچ کنید …") is dropped entirely
 *   (purely navigational). Live census 2026-12-07, 299 plots: 1
 *   ranking line, 6 search hints in 4 shapes, all trailing, never
 *   mid-plot; no "ادامه دارد" / "قسمت بعد" style lines anywhere.
 * - Round 17: quality sizes are token-keyed pairs, so duplicate
 *   qualities (plain + x265) each keep their own size in the pill
 *   and the حجم card disappears whenever the sizes merge.
 * - The whole section collapses/expands (Show more / Show less, round
 *   16) like the old description text did: collapsed it shows the
 *   first few fields + the plot.
 * - The plot gets its own card with the same Show more / Show less
 *   expansion [ExpandableText] always had (collapsed to 2 lines).
 * - The copy button stays pinned at the top of the section and
 *   copies the FULL description as clean ordered text exactly as
 *   displayed (round 58, item 7 — see [buildDescriptionCopyText]),
 *   not just the plot and no longer the raw provider block.
 * - Nothing is dropped, with one deliberate exception (round 17):
 *   a line that matches no label is appended to the previous field
 *   (or kept as a value-only card), and if the block parses into
 *   nothing at all the section falls back to the old plain
 *   [ExpandableText] rendering of the whole text — except the
 *   "search this word for the other parts" hint, which is
 *   navigational noise and is dropped, and the ranking badge, which
 *   becomes its own "رتبه" field. The copy button still copies the
 *   FULL displayed description either way (round 58).
 * - Digits inside values still render in Persian digits in FA locale
 *   (values are localised at display time, and the copied text
 *   carries the same localisation — round 58).
 */

// Provider label words, sorted longest-first at runtime so "نام پارسی
// سریال" wins over "نام پارسی" and "نام اصلی سریال" over "نام اصلی"
// in the alternation below. Census of the live label set (300
// descriptions, 2026-12-07): ژانر/رده سنی/زبان/حجم 299, فرمت 286,
// تاریخ انتشار 261, ستارگان 200, کارگردان 187, نام پارسی 176,
// محصول کشور 174, کیفیت 169, نام اصلی 150, امتیاز سریال 150,
// خلاصه سریال 150, خلاصه داستان 149, امتیاز فیلم 136,
// نام اصلی سریال 136, نام پارسی سریال 136, محصول 127,
// تعداد قسمت ها 113, پخش از شبکه 108, وضعیت سریال 108, بازیگران 81,
// سایر عناوین 65, وضعیت مینی سریال 42, سال تولید 38, امتیاز 13,
// شبکه پخش 12, روز های پخش 7, کارگردانان 6, روز پخش 5, صداپیشگان 1.
private data class DescriptionLabelDef(val matchWords: List<String>, val canonical: String)

private fun canonicalDescriptionLabel(raw: String): String = when (raw) {
    "زمان" -> "مدت زمان"
    "سال ساخت", "انتشار" -> "سال انتشار"
    "کشور سازنده", "محصول" -> "محصول کشور"
    "امتیاز در IMDB", "امتیاز انیمیشن", "امتیاز IMDB", "امتیاز IMDb", "امتیاز imdb", "امتیاز IMDB از ۱۰", "امتیاز IMDB از 10" -> "امتیاز"
    "تعداد قسمت", "تعداد قمست ها" -> "تعداد قسمت ها"
    "موسیقی متن اورجینال" -> "موسیقی متن"
    "زمان فیلم", "مدت فیلم", "مدت فیل" -> "مدت زمان"
    "ژانر فیلم", "ژانر (موضوع)" -> "ژانر"
    "تاریخ اکران" -> "تاریخ انتشار"
    "زبان فیلم", "زبان کارتون" -> "زبان"
    "نام فارسی فیلم" -> "نام پارسی"
    "نام دیگر انیمیشن", "نام دیگر مسابقه", "نام کارتون", "نام عربی",
    "نام مستند", "نام فلم", "نلم فیلم" -> "نام"
    "نام پارسی انیمیشن", "نام پارسی کارتون" -> "نام پارسی"
    "نام پپارسی", "نام پاسی", "نام پاسی فیلم" -> "نام پارسی"
    "نام جینی" -> "نام"
    "نام لاتین" -> "نام اصلی"
    "نام اصلي" -> "نام اصلی"
    "عنوان انگلیسی" -> "نام اصلی"
    "عنوان فارسی", "عنوان پارسی" -> "نام پارسی"
    "عنوان کره ای", "عنوان بومی" -> "نام"
    "عنوان سریال" -> "نام سریال"
    "سایر عناوین فیلم", "سایر عناوین سریال", "سایرعناوین",
    "سایر عماوین فیلم", "عناوین", "عنوان های دیگر سریال",
    "دیگر نام سریال" -> "سایر عناوین"
    "حجم فیلم", "حجم فایل", "حجم ویدئو", "حجم کارتون", "حجم هر پارت" -> "حجم"
    "فرمت ویدئو", "فرمت فیلم", "فرمت ویدئویی", "فرمت تصویر",
    "فرمت فایل", "فرمت انیمیشن" -> "فرمت"
    "کشورها" -> "کشور"
    "محصولی از کشور", "محصول مشترک", "محصول مشترک کشور" -> "محصول کشور"
    "محصولی از کمپانی", "محصول کمپانی", "شرکت تولید کننده" -> "شرکت تولید"
    "محصول سرویس", "محصول کانال" -> "شبکه"
    "کیفیت فیلم", "کیفیتت", "کفیت", "کیفیت تصویر" -> "کیفیت"
    "رزولوشن تصویر" -> "کیفیت"
    "زمان هر قسمت", "میانگین مدت زمان هر قسمت", "متوسط زمان هر قسمت",
    "مدت زمان پخش", "مدت زمان نمایش", "مدت زمان نمایش فیلم",
    "مدت پخش", "زمان پخش", "زمان انیمیشن", "مدت انیمیشن",
    "زمان سریال", "مدت هر قسمت" -> "مدت زمان"
    "امتیاز مستند", "امتیاز مسابقه", "امتیاز فیم", "امتیاز فیلمم",
    "امتیار", "امتنیاز", "امتیاز برنامه" -> "امتیاز"
    "قسمت ها", "تعداد قسمت های سریال", "تعداد قسمت های دوبله فارسی",
    "تعداد قسمت های ترکی", "تعداد قسمت دوبله",
    "تعداد قسمت های دوبله پارسی", "تعداد پارت" -> "تعداد قسمت ها"
    "وضعیت مستند" -> "وضعیت"
    "روزهای پخش" -> "روز پخش"
    "ژانر موضوع", "ژانر انیمیشن", "ژانر ( موضوع )" -> "ژانر"
    "سازنده", "سازندگان فیلم" -> "سازندگان سریال"
    "تاریخ تولید", "تاریخ دقیق اکران", "تاریخ پخش", "اولین اکران",
    "اولین پخش" -> "تاریخ انتشار"
    "سال اکران", "سال های انتشار" -> "سال انتشار"
    "محصول سال" -> "سال تولید"
    "ستاره ها", "نام ستارگان", "Stars" -> "ستارگان"
    "بازیگران به فارسی", "بازیگران به پارسی", "بازیگران مهمان",
    "بازیگران انیمیشن", "لیست بازیگران", "اسامی بازیگران به فارسی" -> "بازیگران"
    "کانال پخش کننده", "از شبکه", "پخش از شبکه ی", "تهیه و پخش از" -> "شبکه"
    "شبکه پخش دوبله" -> "شبکه"
    "به کارگردانی", "اثری از کارگردان" -> "کارگردان"
    "اثری از سازندگان" -> "سازندگان سریال"
    "فروش جهانی", "فروش در گیشه", "باکس آفیس" -> "فروش گیشه"
    "داستان فیلم" -> "داستان"
    "خلاصه مستند", "خلاصه مسابقه", "خلاصه فیلن", "خلاصصه فیلم",
    "خلاصه داستان انیمیشن" -> "خلاصه"
    "درباره مسابقات", "درباره کارتون" -> "درباره"
    "اطلاعات بیشتر", "اطلاعات بیشتر سریال", "اطلاعات سریال",
    "اطلاعات فیلم" -> "توضیحات"
    "تولید" -> "شرکت تولید"
    "نقش اصلی" -> "نقش های اصلی"
    "نقش مکمل", "نقش کوتاه", "نقش های کوتاه" -> "سایر بازیگران"
    "تدوینگر" -> "تدوین"
    "ترجمه" -> "مترجم"
    "صداگذاری", "صداپرداز", "دستیار دوبلاژ", "گویندگان دوبله دوم" -> "عوامل دوبلاژ"
    "عوامل دوبله" -> "عوامل دوبلاژ"
    "موسیقی و آهنگسازی" -> "موسیقی"
    "سازندگان" -> "سازندگان سریال"
    "تهیه کنندگان" -> "تهیه کننده"
    "گویندگان" -> "عوامل دوبلاژ"
    "انیمیشن" -> "نام"
    "فیلک" -> "فیلم"
    "پخش" -> "مدت زمان"
    "مدت زمان هر قسمت", "مدت زمان تقریبی هر قسمت" -> "مدت زمان"
    "مدت زمان فیلم", "مدت زمان سریال" -> "مدت زمان"
    "افتخارات", "اسامی برندگان" -> "جوایز"
    "نام انگلیسی" -> "نام اصلی"
    "نام های انگلیسی" -> "نام اصلی"
    // Round 96: "عنوان اصلی برنامه" & friends are labels too —
    // as a label they split like any other name label, and as a
    // VALUE they are rejected (see isNameLabelPhrase).
    "عنوان اصلی برنامه", "عنوان اصلی", "نام اصلی برنامه" -> "نام اصلی"
    "عنوان پارسی برنامه", "عنوان فارسی برنامه" -> "نام پارسی"
    "عنوان برنامه" -> "نام"
    "نام های فارسی", "نام پارسی برنامه" -> "نام پارسی"
    "نام انگلیسی سریال" -> "نام اصلی"
    "نام مجموعه", "نام چینی", "نام تایلندی", "نام ژاپنی", "نام اسپانیایی",
    "نام دیگر برنامه" -> "نام"
    "نام ترکی سریال" -> "نام"
    "دوبله شده در", "دوبله توسط", "دوبله شده توسز" -> "دوبله شده توسط"
    "دوبله اول توسط", "دوبله دوم توسط" -> "دوبله شده توسط"
    "ژانر سریال" -> "ژانر"
    "زبان سریال", "شامل زبان" -> "زبان"
    "کیفیت ویدئو", "کیفیت ویدیو" -> "کیفیت"
    "سال شروع پخش", "شروع پخش" -> "تاریخ انتشار"
    "کانال" -> "شبکه"
    "داستان سریال" -> "داستان"
    "امتیاز مجموعه" -> "امتیاز"
    "شبکه های پخش کننده" -> "شبکه"
    "زیرنویس پارسی" -> "زیرنویس"
    "شرکت سازنده" -> "شرکت تولید"
    "خلاصه برنامه" -> "خلاصه"
    "درباره برنامه" -> "درباره"
    "جوایز کسب‌شده" -> "جوایز"
    "روز پحش" -> "روز پخش"
    "نوع فیلم" -> "نوع"
    "حجم آن" -> "حجم"
    "نام ترکی" -> "نام"
    "نام پارسی انیمه" -> "نام پارسی"
    "نام دیگر", "نام دیگر مستند" -> "نام"
    "ژانرها", "ژانرهای" -> "ژانر"
    "دیگر عناوین" -> "سایر عناوین"
    "امتیاز انیمه" -> "امتیاز"
    "بازیگران اصلی" -> "بازیگران"
    "نقش های مکمل", "نقش‌های مکمل" -> "سایر بازیگران"
    "توضیحات بیشتر" -> "توضیحات"
    "سایر عنایون" -> "سایر عناوین"
    "زیرنویس فارسی" -> "زیرنویس"
    "نام مینی سریال" -> "نام"
    "نام پارسی مینی سریال" -> "نام پارسی"
    "نام اصلی مینی سریال" -> "نام اصلی"
    "محصول شبکه" -> "شبکه"
    // Slice B census: English credit labels (the Game of
    // Thrones shape — Creator/Cast/Director lines beside the
    // Persian fields) canonicalise onto the same Persian
    // fields, so an English and a Persian credit line for the
    // same people merge/dedupe instead of gluing onto the
    // previous card or the plot. Matching is case-insensitive
    // (see DESCRIPTION_LABEL_REGEX); these keys are the
    // Title-Case def spellings.
    "Cast", "Starring", "Actor", "Actors", "Actress", "Actresses",
    "Main Cast", "Lead Cast", "Cast Members", "Guest Star",
    "Guest Stars" -> "بازیگران"
    "Supporting Cast" -> "سایر بازیگران"
    "Voice Cast", "Voice Actor", "Voice Actors", "Voice Actress",
    "Voice Actresses", "Voices" -> "صداپیشگان"
    "Director", "Directors", "Directed by" -> "کارگردان"
    "Creator", "Creators", "Created by", "Showrunner",
    "Showrunners", "Developed by" -> "سازندگان سریال"
    "Writer", "Writers", "Screenwriter", "Screenwriters",
    "Screenplay", "Screenplay by", "Story by",
    "Written by" -> "نویسنده"
    "Producer", "Producers", "Produced by", "Executive Producer",
    "Executive Producers", "Co-Producer",
    "Co-Producers" -> "تهیه کننده"
    "Composer", "Composers", "Music", "Music by",
    "Original Music", "Music Composer" -> "موسیقی"
    "Editor", "Editors", "Edited by", "Film Editor",
    "Film Editors" -> "تدوین"
    "Translator", "Translators" -> "مترجم"
    "Dubbing Director", "Dubbing Directors" -> "مدیر دوبلاژ"
    "Narrator", "Narrators" -> "راوی"
    "Cast & Crew", "Cast and Crew" -> "عوامل"
    "Writer & Director", "Director & Writer",
    "Writer and Director", "Director and Writer",
    "Written and Directed by",
    "Directed and Written by" -> "نویسنده و کارگردان"
    "Producer & Director", "Director & Producer",
    "Producer and Director",
    "Director and Producer" -> "تهیه کننده و کارگردان"
    "Writer & Producer", "Producer & Writer",
    "Writer and Producer",
    "Producer and Writer" -> "نویسنده و تهیه کننده"
    "Creator & Writer", "Writer & Creator",
    "Creator and Writer",
    "Writer and Creator" -> "سازندگان و نویسنده"
    // Persian credit variants the census was missing:
    // singulars, هنرپیشه/با بازی shapes, role-noun forms
    // (کارگردانی/نویسندگی), per-kind suffixes, mixed labels
    // and Arabic-script spellings (ي/ك).
    "بازیگر", "بازیگر اصلی", "هنرپیشه", "هنرپیشگان", "با بازی",
    "با هنرنمایی", "هنرنمایی", "نقش آفرینان", "بازیگران سریال",
    "بازیگران نقش اصلی", "بازيگران" -> "بازیگران"
    "ستاره", "ستارگان فیلم", "ستارگان سریال" -> "ستارگان"
    "صداپیشه", "دوبلور", "دوبلورها", "صداپيشگان" -> "صداپیشگان"
    "گوینده" -> "عوامل دوبلاژ"
    "کارگردانی", "کارگردان فیلم", "کارگردان سریال",
    "كارگردان" -> "کارگردان"
    "خالق", "خالقان", "خالق سریال", "سازنده سریال",
    "سازندگان سريال" -> "سازندگان سریال"
    "نویسندگی", "نویسنده فیلم", "نویسنده سریال",
    "نويسنده" -> "نویسنده"
    "تهیه کنندگی", "تهیه کننده فیلم", "تهیه کننده سریال",
    "تهيه كننده" -> "تهیه کننده"
    "آهنگساز", "آهنگسازان" -> "موسیقی"
    "تدوینگران" -> "تدوین"
    "مترجمان" -> "مترجم"
    "مدیران دوبلاژ" -> "مدیر دوبلاژ"
    "عوامل فیلم", "عوامل سریال", "عوامل اصلی" -> "عوامل"
    "کارگردان و نویسنده" -> "نویسنده و کارگردان"
    "کارگردان و تهیه کننده" -> "تهیه کننده و کارگردان"
    "تهیه کننده و نویسنده" -> "نویسنده و تهیه کننده"
    "نویسنده و سازندگان" -> "سازندگان و نویسنده"
    else -> raw
}

private val DESCRIPTION_LABEL_DEFS: List<DescriptionLabelDef> = listOf(
    // names
    "نام پارسی سریال", "نام فارسی سریال", "نام پارسی", "نام فارسی",
    "نام اصلی سریال", "نام اصلی فیلم", "نام پارسی فیلم", "نام فارسی فیلم",
    "نام اصلی", "نام فیلم", "نام سریال", "نام انیمیشن", "نام انیمه",
    "نام دیگر فیلم", "نام دیگر سریال", "نام دیگر انیمه", "نام اثر", "نام",
    "نام مینی سریال", "نام پارسی مینی سریال", "نام اصلی مینی سریال",
    "نام انگلیسی", "نام ترکی", "نام پارسی انیمه", "نام دیگر", "نام دیگر مستند",
    "نام انگلیسی سریال", "نام مجموعه", "نام چینی", "نام تایلندی",
    "نام ژاپنی", "نام اسپانیایی", "نام دیگر برنامه",
    "نام دیگر انیمیشن", "نام دیگر مسابقه", "نام کارتون", "نام عربی",
    "نام مستند", "نام فلم", "نلم فیلم", "نام پارسی انیمیشن",
    "نام پارسی کارتون", "نام پپارسی", "نام پاسی", "نام پاسی فیلم",
    "نام جینی", "نام لاتین", "نام اصلي", "نام ترکی سریال",
    "نام های انگلیسی", "نام های فارسی", "نام پارسی برنامه",
    "عنوان انگلیسی", "عنوان فارسی", "عنوان پارسی", "عنوان کره ای",
    "عنوان بومی", "عنوان سریال",
    "عنوان اصلی برنامه", "عنوان اصلی", "نام اصلی برنامه",
    "عنوان پارسی برنامه", "عنوان فارسی برنامه", "عنوان برنامه",
    // ratings
    "امتیاز فیلم", "امتیاز سریال", "امتیاز انیمیشن", "امتیاز در IMDB",
    "امتیاز IMDB از ۱۰", "امتیاز IMDB از 10", "امتیاز IMDB", "امتیاز IMDb", "امتیاز imdb", "امتیاز منتقدین", "امتیاز انیمه", "امتیاز",
    "امتیاز مستند", "امتیاز مسابقه", "امتیاز فیم", "امتیاز فیلمم",
    "امتیار", "امتنیاز", "امتیاز برنامه", "رتبه",
    // year / dates
    "تاریخ های انتشار", "تاریخ انتشار", "تاریخ اکران", "سال انتشار", "سال تولید",
    "سال ساخت", "انتشار", "تاریخ", "سال",
    "سال های پخش", "سالهای پخش", "سال شروع پخش", "شروع پخش",
    "تاریخ تولید", "تاریخ دقیق اکران", "تاریخ پخش", "اولین اکران",
    "اولین پخش", "سال اکران", "سال های انتشار", "محصول سال",
    // country / language / age
    "محصول کشور", "کشور سازنده", "محصول", "کشور", "زبان", "رده سنی", "رده",
    "مخاطب", "کشورها", "محصولی از کشور", "محصول مشترک", "محصول مشترک کشور",
    "محصول سرویس", "محصول کانال", "زبان فیلم", "زبان کارتون",
    // genre / topic
    "ژانر", "ژانر فیلم", "ژانر (موضوع)", "ژانر سریال", "ژانرها", "ژانرهای",
    "موضوع", "سایر عناوین", "دیگر عناوین",
    "ژانر موضوع", "ژانر انیمیشن", "ژانر ( موضوع )",
    "سایر عناوین فیلم", "سایر عناوین سریال", "سایرعناوین",
    "سایر عماوین فیلم", "عناوین", "عنوان های دیگر سریال", "دیگر نام سریال",
    // network / episodes / status
    "پخش از شبکه", "شبکه پخش کننده", "شبکه پخش دوبله", "شبکه پخش", "محصول شبکه", "شبکه",
    "شبکه های پخش کننده", "کانال",
    "تعداد قسمت ها", "تعداد قسمت", "تعداد قمست ها", "تعداد فصل ها", "تعداد فصل", "تعداد",
    "روز های پخش", "روز پخش", "روز پحش", "روز مسابقه",
    "وضعیت مینی سریال", "وضعیت سریال", "وضعیت انیمیشن", "وضعیت پخش", "وضعیت",
    "کانال پخش کننده", "از شبکه", "پخش از شبکه ی", "تهیه و پخش از",
    "قسمت ها", "تعداد قسمت های سریال", "تعداد قسمت های دوبله فارسی",
    "تعداد قسمت های ترکی", "تعداد قسمت دوبله",
    "تعداد قسمت های دوبله پارسی", "تعداد پارت", "وضعیت مستند", "روزهای پخش",
    // credits
    "کارگردانان", "کارگردان", "ستارگان", "Stars", "بازیگران فیلم", "بازیگران اصلی", "بازیگران", "نقش های مکمل", "نقش‌های مکمل",
    "صداپیشگان", "نویسندگان", "نویسنده", "تهیه کننده", "تهیه کنندگان",
    "موسیقی متن اورجینال", "موسیقی متن", "موسیقی", "تدوین صدا", "تدوین",
    "توزیع کننده", "عوامل دوبلاژ", "گویندگان", "مترجم",
    "مدیر دوبلاژ", "سازندگان سریال", "سازندگان", "هنرمندان", "نقش های اصلی", "سایر بازیگران",
    "هانگول", "استودیو سازنده", "شرکت تولید", "خالق اثر اصلی", "شرکت سازنده",
    "شامل زبان", "زبان سریال",
    "سازنده", "سازندگان فیلم", "ستاره ها", "نام ستارگان",
    "بازیگران به فارسی", "بازیگران به پارسی", "بازیگران مهمان",
    "بازیگران انیمیشن", "لیست بازیگران", "اسامی بازیگران به فارسی",
    "به کارگردانی", "اثری از کارگردان", "اثری از سازندگان",
    "نقش اصلی", "نقش مکمل", "نقش کوتاه", "نقش های کوتاه",
    "راوی", "تدوینگر", "ترجمه", "صداگذاری", "صداپرداز", "دستیار دوبلاژ",
    "گویندگان دوبله دوم", "موسیقی و آهنگسازی", "عوامل دوبله",
    "فیلمبرداری و تصویر برداری", "نویسنده، تهیه کننده و کارگردانی",
    "مشاور هنری", "دوبله شده توسط", "دوبله شده در", "دوبله توسط",
    "دوبله شده توسز", "دوبله اول توسط", "دوبله دوم توسط",
    "عوامل ساخت و تولید",
    "شرکت ناشر فیلم", "تولید", "بودجه ساخت", "بودجه برای ساخت",
    "محصول کمپانی", "محصولی از کمپانی", "شرکت تولید کننده",
    // Slice B census: English credit labels + the Persian
    // variants above (canonicalDescriptionLabel folds both
    // onto the existing Persian credit fields). Longest-first
    // ordering is applied at runtime, so "Executive Producer"
    // wins over "Producer" and "Voice Cast" over "Cast".
    "Cast", "Starring", "Actor", "Actors", "Actress", "Actresses",
    "Main Cast", "Lead Cast", "Supporting Cast", "Cast Members",
    "Guest Star", "Guest Stars",
    "Voice Cast", "Voice Actor", "Voice Actors", "Voice Actress",
    "Voice Actresses", "Voices",
    "Director", "Directors", "Directed by",
    "Creator", "Creators", "Created by", "Showrunner",
    "Showrunners", "Developed by",
    "Writer", "Writers", "Screenwriter", "Screenwriters",
    "Screenplay", "Screenplay by", "Story by", "Written by",
    "Producer", "Producers", "Produced by", "Executive Producer",
    "Executive Producers", "Co-Producer", "Co-Producers",
    "Composer", "Composers", "Music", "Music by",
    "Original Music", "Music Composer",
    "Editor", "Editors", "Edited by", "Film Editor",
    "Film Editors",
    "Translator", "Translators",
    "Dubbing Director", "Dubbing Directors",
    "Narrator", "Narrators",
    "Cast & Crew", "Cast and Crew",
    "Writer & Director", "Director & Writer",
    "Writer and Director", "Director and Writer",
    "Written and Directed by", "Directed and Written by",
    "Producer & Director", "Director & Producer",
    "Producer and Director", "Director and Producer",
    "Writer & Producer", "Producer & Writer",
    "Writer and Producer", "Producer and Writer",
    "Creator & Writer", "Writer & Creator",
    "Creator and Writer", "Writer and Creator",
    "بازیگر", "بازیگر اصلی", "هنرپیشه", "هنرپیشگان", "با بازی",
    "با هنرنمایی", "هنرنمایی", "نقش آفرینان", "بازیگران سریال",
    "بازیگران نقش اصلی", "بازيگران",
    "ستاره", "ستارگان فیلم", "ستارگان سریال",
    "صداپیشه", "دوبلور", "دوبلورها", "صداپيشگان", "گوینده",
    "کارگردانی", "کارگردان فیلم", "کارگردان سریال", "كارگردان",
    "خالق", "خالقان", "خالق سریال", "سازنده سریال",
    "سازندگان سريال",
    "نویسندگی", "نویسنده فیلم", "نویسنده سریال", "نويسنده",
    "تهیه کنندگی", "تهیه کننده فیلم", "تهیه کننده سریال",
    "تهيه كننده",
    "آهنگساز", "آهنگسازان", "تدوینگران", "مترجمان",
    "مدیران دوبلاژ",
    "عوامل فیلم", "عوامل سریال", "عوامل اصلی",
    // Mixed Persian credit labels: every role named is kept
    // (personRolesForLabel), the canonical label is the
    // label itself.
    "نویسنده و کارگردان", "کارگردان و نویسنده",
    "تهیه کننده و کارگردان", "کارگردان و تهیه کننده",
    "نویسنده و تهیه کننده", "تهیه کننده و نویسنده",
    "سازندگان و نویسنده", "نویسنده و سازندگان",
    // duration / quality / format
    "مدت زمان", "مدت زمان هر قسمت", "مدت زمان تقریبی هر قسمت",
    "مدت زمان فیلم", "مدت زمان سریال", "مدت فیلم", "مدت فیل",
    "زمان فیلم", "مدت", "زمان", "پخش", "کیفیت", "کیفیت ویدئو", "کیفیت ویدیو",
    "حجم", "حجم آن", "فرمت",
    "کیفیت فیلم", "کیفیتت", "کفیت", "کیفیت تصویر", "رزولوشن تصویر",
    "فرمت ویدئو", "فرمت فیلم", "فرمت ویدئویی", "فرمت تصویر",
    "فرمت فایل", "فرمت انیمیشن",
    "حجم فیلم", "حجم فایل", "حجم ویدئو", "حجم کارتون", "حجم هر پارت", "حجم هر قسمت",
    "حجم هر قسمت دوبله",
    "زمان هر قسمت", "میانگین مدت زمان هر قسمت", "متوسط زمان هر قسمت",
    "مدت زمان پخش", "مدت زمان نمایش", "مدت زمان نمایش فیلم",
    "مدت پخش", "زمان پخش", "زمان انیمیشن", "مدت انیمیشن",
    "زمان سریال", "مدت هر قسمت",
    // dub / sub
    "دوبله", "زیرنویس", "زیرنویس فارسی", "زیرنویس پارسی", "صوت دوبله",
    // misc
    "نوع", "نوع فیلم", "سایر", "سایر اطلاعات سریال", "سایر عنایون",
    "منبع", "فروش جهانی", "فروش در گیشه", "باکس آفیس", "قوانین مسابقه",
    // plot
    "خلاصه داستان فیلم", "خلاصه داستان سریال", "خلاصه داستان",
    "خلاصه سریال", "خلاصه فیلم", "خلاصه انیمه", "خلاصه انیمیشن",
    "خلاصه", "خلاصه برنامه", "داستان", "داستان سریال", "توضیحات", "توضیحات بیشتر",
    "داستان فیلم", "خلاصه مستند", "خلاصه مسابقه", "خلاصه فیلن",
    "خلاصصه فیلم", "خلاصه داستان انیمیشن",
    "اطلاعات بیشتر", "اطلاعات بیشتر سریال", "اطلاعات سریال", "اطلاعات فیلم",
    // about (a second prose block, Wikipedia-style)
    "درباره فیلم", "درباره انیمه", "درباره انیمیشن", "درباره سریال",
    "درباره مستند", "درباره", "درباره برنامه",
    "درباره مسابقات", "درباره کارتون",
    // awards / money / film block
    "جوایز", "جوایز کسب‌شده", "افتخارات", "اسامی برندگان", "فیلک", "انیمیشن",
    "فروش کلی", "هزینه فیلم", "فروش گیشه", "فیلم", "امتیاز مجموعه"
).map { raw ->
    DescriptionLabelDef(raw.split(cachedRegex("""[\s‌]+""")), canonicalDescriptionLabel(raw))
}.distinctBy { it.matchWords }

/** Words inside a multi-word label may be joined by a space, a
 * zero-width non-joiner, a hamza-above (هزینهٔ فیلم) or nothing at
 * all ("تاریخ‌های انتشار" vs "تاریخ های انتشار", "تهیه‌کننده" vs
 * "تهیه کننده", "روزهای پخش" vs "روز های پخش"). */
private const val LABEL_WORD_JOIN = """[\s‌ٔ]*"""

private fun labelPattern(words: List<String>): String {
    val joined = words.joinToString(LABEL_WORD_JOIN) { Regex.escape(it) }
    // Slice B: a Latin label may not start mid-word inside a
    // Latin word — "Broadcast:" must not split at "cast:",
    // "Superstars:" not at "stars:". A hyphen/space/quote
    // before it ("Co-Director:", "… (characters) Stars:…")
    // still matches. Persian labels keep the Persian-letter
    // lookbehind on DESCRIPTION_LABEL_REGEX (a Persian label
    // glued to a Latin title still splits).
    val first = words.firstOrNull()?.firstOrNull()
    return if (first != null && (first in 'A'..'Z' || first in 'a'..'z')) {
        "(?<![A-Za-z0-9])$joined"
    } else {
        joined
    }
}

/** Labels in the order they may appear at a line start, longest
 * first so "نام اصلی" wins over "نام" and "سال ساخت" over "سال". */
private val DESCRIPTION_LABEL_DEFS_BY_LENGTH =
    DESCRIPTION_LABEL_DEFS.sortedByDescending { it.matchWords.sumOf { w -> w.length } }

/** [DESCRIPTION_LABEL_DEFS_BY_LENGTH] paired with each label's
 * squashed form (separators removed) for the trailing-label
 * pre-filter in `trailingLabelOf`. */
private val DESCRIPTION_LABEL_DEFS_SQUASHED: List<Pair<DescriptionLabelDef, String>> =
    DESCRIPTION_LABEL_DEFS_BY_LENGTH.map { def ->
        def to def.matchWords.joinToString("")
            .replace(Regex("""[\s‌ٔ]"""), "").lowercase()
    }

/** "label:" or "label :" — the colon is a fullwidth/Unicode colon
 * or a plain one, and there may be no space after it
 * ("امتیاز فیلم:7.9/10"). Round 20: "»" is also a label separator
 * in this data ("سال انتشار »2020", "زبان »انگلیسی", Ratched) — the
 * label regex accepts it exactly like a colon, and values are
 * stripped of a leading "»"/"«" in [mergeDescriptionField].
 * Round 40: "«" is NOT a separator. It was added in round 20 as
 * the bidi mirror of "»", but that mirroring is a display
 * phenomenon — in the raw text "«" is the Persian opening quote,
 * and a census of the 3,600-item live sample found 91 occurrences
 * of a label word followed by "«" (86 mid-line, 5 line-start) and
 * every one is a quoted title inside prose ("به نام «امگا»",
 * "فیلم «بارسلو»", "داستان «ایزابل» را دنبال می‌کند…"), never a
 * separator. Keeping it split every such plot sentence at the
 * quote and ate the words before it (Barselo lost its whole plot
 * this way). "»" stays, guarded in [splitDescriptionLine] so a
 * closing quote ("…نقطه کشور»") cannot split either.
 * Round 42 (batch 2): a label word may not start mid-word inside
 * a Persian word — "زمان:" inside "آخرالزمان" split the title
 * (نام = "…، آخرال", مدت زمان = "جنگ جهانی دوم") and "نام" inside
 * "برنامه" did the same. The lookbehind requires the char before
 * a label to not be a Persian letter, so space/quote/ZWNJ-preceded
 * labels and line-start labels still match. */
private val DESCRIPTION_LABEL_REGEX =
    cachedRegex(
        """(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])""" +
            "(" + DESCRIPTION_LABEL_DEFS_BY_LENGTH.joinToString("|") {
                labelPattern(it.matchWords)
            } + ")" + """[\s‌]*/?[\s‌]*[:：﹕∶»]""",
        // Slice B: English credit labels arrive in any case
        // ("cast:", "CAST:", "Directed By:"); Persian has no
        // case, so this only widens the Latin labels.
        RegexOption.IGNORE_CASE
    )

private val CANONICAL_LABEL_BY_NORMALIZED: Map<String, String> =
    DESCRIPTION_LABEL_DEFS.associate { def ->
        // Lowercased keys: a case-insensitive Latin match
        // ("cast") must find its Title-Case def ("Cast").
        def.matchWords.joinToString(" ").lowercase() to def.canonical
    }

private fun canonicalLabelForMatch(matched: String): String {
    val normalized = stripTatweel(matched).replace('‌', ' ').replace('ٔ', ' ')
        .split(cachedRegex("\\s+")).filter { it.isNotEmpty() }
        .joinToString(" ").lowercase()
    CANONICAL_LABEL_BY_NORMALIZED[normalized]?.let { return it }
    // The label pattern allows words to join with no separator at
    // all ("روزهای پخش", "سالهای پخش"), so the matched text may be
    // "روزهای پخش" while the def is "روز های پخش" — compare with
    // all separators removed, or the same label lands in two
    // different cards and the status dedupe never sees the pair.
    val squashed = stripTatweel(matched).replace(cachedRegex("""[\s‌ٔ]"""), "")
        .lowercase()
    // Round 65 (item 4): precomputed map instead of a linear scan
    // over ~350 defs (each re-joining its words) per label match.
    // Built first-wins in def order, exactly like the old
    // firstOrNull scan.
    CANONICAL_LABEL_BY_SQUASHED[squashed]?.let { return it }
    return matched.trim()
}

private val CANONICAL_LABEL_BY_SQUASHED: Map<String, String> = buildMap {
    for (def in DESCRIPTION_LABEL_DEFS) {
        val key = def.matchWords.joinToString("").lowercase()
        if (!containsKey(key)) put(key, def.canonical)
    }
}

/** Labels that also split WITHOUT a colon, but only when the value
 * follows a tab (the Princess Mononoke Wikipedia infobox:
 * "کارگردان\tهایائو میازاکی"). Space-separated colon-less splitting
 * is unsafe — a plot sentence can start with one of these words. */
private val COLONLESS_LABEL_DEFS: List<DescriptionLabelDef> = listOf(
    "کارگردان", "تهیه کننده", "نویسنده", "بازیگران", "صداپیشگان",
    "موسیقی", "تدوین", "توزیع کننده", "هزینه فیلم", "فروش گیشه", "شرکت تولید",
    // Slice B: the same tab-infobox shape in English and in
    // the Persian variants ("Director\tThomas Vinterberg",
    // "خالق\tDavid Benioff").
    "Cast", "Starring", "Stars", "Director", "Directors",
    "Creator", "Creators", "Writer", "Writers", "Screenwriter",
    "Producer", "Producers", "Executive Producer", "Composer",
    "Music", "Editor", "Translator", "Voice Cast",
    "بازیگر", "هنرپیشگان", "ستارگان", "صداپیشه", "خالق",
    "سازندگان سریال", "آهنگساز", "مدیر دوبلاژ", "مترجم"
).map { raw ->
    DescriptionLabelDef(raw.split(cachedRegex("""[\s‌]+""")), canonicalDescriptionLabel(raw))
}.sortedByDescending { it.matchWords.sumOf { w -> w.length } }
private val COLONLESS_LABEL_REGEX =
    cachedRegex(
        "^(" + COLONLESS_LABEL_DEFS.joinToString("|") { labelPattern(it.matchWords) } +
            ")" + """\t+\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )

/**
 * Slice B: space-separated colon-less CREDIT labels
 * ("Director Thomas Vinterberg", "Cast Emilia Clarke, Kit
 * Harington", "خالق David Benioff, D. B. Weiss"). The generic
 * colon-less list below is Persian-only and capped at 50
 * chars, so these lines glued onto the previous card. The
 * split is guarded in [splitDescriptionLine]: the value must
 * split cleanly into person names ([splitCreditNames]), so
 * an English plot sentence starting "Cast away on…" or a
 * Persian prose line starting «بازیگر فیلم در…» never splits.
 */
private val COLONLESS_CREDIT_LABELS = listOf(
    "Executive Producers", "Executive Producer", "Supporting Cast",
    "Voice Actors", "Voice Actor", "Voice Cast", "Main Cast",
    "Lead Cast", "Cast Members", "Guest Stars", "Guest Star",
    "Screenwriters", "Screenwriter", "Directors", "Director",
    "Creators", "Creator", "Showrunners", "Showrunner",
    "Producers", "Producer", "Composers", "Composer",
    "Writers", "Writer", "Editors", "Editor", "Translators",
    "Translator", "Actresses", "Actress", "Actors", "Actor",
    "Starring", "Stars", "Cast", "Music",
    "نویسنده و کارگردان", "تهیه کننده و کارگردان",
    "نویسنده و تهیه کننده", "سازندگان و نویسنده",
    "بازیگران نقش اصلی", "سازندگان سریال", "مدیر دوبلاژ",
    "هنرپیشگان", "بازیگران", "صداپیشگان", "ستارگان",
    "کارگردان", "نویسنده", "تهیه کننده", "آهنگساز",
    "بازیگر", "صداپیشه", "خالق", "مترجم", "تدوین"
).sortedByDescending { it.length }
private val COLONLESS_CREDIT_REGEX = cachedRegex(
    "^(" + COLONLESS_CREDIT_LABELS.joinToString("|") {
        labelPattern(it.split(cachedRegex("""[\s‌]+""")))
    } + """)(?:\s*»\s*|\s+)(.{1,160})$""",
    RegexOption.IGNORE_CASE
)

/** Labels whose values are numeric ("سال انتشار1991", "مدت
 * زمان130 دقیقه" — the provider sometimes glues the value to the
 * label with no space or colon). Only these labels split on a
 * digit boundary: a title label glued to a year ("نام فیلم2016")
 * is a title, not a field, so the digit split must never apply to
 * it. Round 42 (batch 2b). */
private val NUMERIC_COLONLESS_DEFS = DESCRIPTION_LABEL_DEFS_BY_LENGTH.filter {
    it.canonical in setOf("سال انتشار", "سال تولید", "مدت زمان", "تعداد قسمت ها", "رتبه", "رده سنی")
}
private val NUMERIC_COLONLESS_REGEX = cachedRegex(
    "^(" + NUMERIC_COLONLESS_DEFS.joinToString("|") { labelPattern(it.matchWords) } +
        """)(?:\s*»\s*|\s+|(?=[0-9۰-۹٠-٩]))(.{1,50})$"""
)

/** A line that ENDS in a label, with its value in front of it
 * ("8.4/10 امتیاز فیلم:", "Your Name : نام اصلی", "Stalker نام
 * اصلی") — the provider regularly writes the value before the label.
 * Returns (canonical label, value) or null. Only short lines, and
 * the value must not itself contain a label (else the normal scan
 * owns the line). */
private fun trailingLabelOf(line: String): Pair<String, String>? {
    if (line.length > 90) return null
    // Round 65 (item 4): cheap necessary-condition guard. The regex
    // below requires the label words (joined by [\s‌ٔ]*) at the very
    // end of the line, so with separators and trailing colons
    // removed the line must END with the label's squashed form.
    // Without this, every short line paid up to ~350 regex finds
    // (~50 ms/parse on the details first frame). The guard only
    // skips defs whose regex cannot match; semantics unchanged.
    val squashedLine = line.trimEnd(' ', '\t', ':', '：', '﹕', '∶')
        .replace(cachedRegex("""[\s‌ٔ]"""), "").lowercase()
    for ((def, squashedLabel) in DESCRIPTION_LABEL_DEFS_SQUASHED) {
        if (!squashedLine.endsWith(squashedLabel)) continue
        // Round 42 (batch 2): same mid-word guard as
        // DESCRIPTION_LABEL_REGEX — a label word glued to a
        // Persian word ("آخرالزمان") is not a trailing label.
        val match = cachedRegex(
            """^(.*?)\s*[:：﹕∶]?\s*(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])(?:${labelPattern(def.matchWords)})\s*[:：﹕∶]?\s*$""",
            RegexOption.IGNORE_CASE
        ).find(line) ?: continue
        val before = match.groupValues[1].trim().trimEnd(':', '：', '﹕', '∶').trim()
        // The line IS the label ("خلاصه داستان فیلم : ", Siccin 9):
        // the longest label wins and its value follows on the next
        // line. Without this the shorter nested label ("فیلم") wins
        // and the plot is swallowed into a فیلم field.
        if (before.isEmpty()) return def.canonical to ""
        // Slice B: a bare title line ending in an English
        // credit word ("The Hunt Cast", "Game of Thrones
        // Director") is a title, not a reversed credit field.
        // A reversed English credit carries its label colon
        // ("… Cast:") or a name list before the label
        // ("Emilia Clarke, Kit Harington Cast").
        val latinLabel = def.matchWords.firstOrNull()
            ?.firstOrNull()?.let { it in 'A'..'Z' || it in 'a'..'z' }
            ?: false
        if (latinLabel &&
            line.trimEnd().lastOrNull() !in listOf(':', '：', '﹕', '∶') &&
            ',' !in before && '،' !in before
        ) continue
        if (before.length > 60) continue
        if (DESCRIPTION_LABEL_REGEX.containsMatchIn(before)) continue
        // Round 40: a normal "label: value" line whose VALUE happens
        // to be a label word ("ژانر : انیمیشن", Inazuma Eleven Go —
        // the genre IS animation; "پخش از شبکه: شبکه", Cupertino —
        // the network name is the word "شبکه" itself) is not a
        // trailing label: the text before the trailing match is
        // itself a label, so the line's own label owns it. Without
        // this the value's label word ("انیمیشن" -> نام, "شبکه")
        // swallows the line — the ژانر card vanishes, replaced by
        // a bogus [نام] = "ژانر", and [شبکه] = "پخش از شبکه".
        if (normalizedLabelText(before).lowercase() in CANONICAL_LABEL_BY_NORMALIZED) continue
        // A sentence fragment ending with a label word ("جایزه اسکار
        // بهترین قطعه موسیقی در فیلم", Coco) is prose, not a
        // trailing label: a real title/rating prefix is short and
        // carries no awards/ranking words.
        if (isProsePrefix(before)) continue
        return def.canonical to before
    }
    return null
}

/** A prefix before a trailing label that is prose, not a title:
 * more than 3 Persian words, or an awards/ranking word. */
private fun isProsePrefix(before: String): Boolean {
    if (AWARDS_WORD_REGEX.containsMatchIn(before)) return true
    val persianWords = before.split(cachedRegex("""\s+"""))
        .count { it.any { ch -> ch in '؀'..'ۿ' || ch in 'ݐ'..'ݿ' } }
    return persianWords > 3
}

private val AWARDS_WORD_REGEX = cachedRegex("""(جایزه|برنده|نامزد|برتر|رتبه)""")

/**
 * A کیفیت list with no colon ("کیفیت 480-----720------1080", series
 * style). The negative lookahead keeps a series size line
 * ("کیفیت 480 (286 مگابایت )") inside the حجم block it belongs to:
 * it is a continuation of حجم, not a new کیفیت field.
 */
private val BARE_QUALITY_REGEX =
    cachedRegex("""کیفیت\s+(?=\d)(?!\d+(?:\s*x\s*\d+)?(?:\s+[^\s()]+){0,4}?\s*\()""")
/** Lines made only of separator runs ("~~~~~~~~", "****…****")
 * carry no content. */
private val SEPARATOR_LINE_REGEX = cachedRegex("""^[\s~\-_=—–\u2010*ـ]+$""")
/** Label of the subtitle/dub availability card (round 16). */
private const val SUBTITLE_DUB_LABEL = "زیرنویس و دوبله"
/**
 * A bare subtitle/dub statement line ("زیرنویس چسبیده پارسی",
 * "دوبله فارسی"): the provider's descriptions end with exactly this
 * line in 174/180 live items (2026-12-07 census, pages 0-2) — it has
 * no colon, so the label regex never matches it and rounds 14/15
 * rendered it as the last line of the plot. It is a field, not plot
 * text: whether the item has a Persian hardsub, a Persian dub, or
 * both. Lines are short by construction (<= 40 chars after the
 * leading word) so a long plot sentence starting with the same word
 * never matches.
 */
private val BARE_SUBTITLE_REGEX =
    // Round 42 (batch 2): a dubbing-credit line ("دوبله شده توسط
    // گروه دوبلاژ آلفا مدیا", "دوبله شده در امور دوبلاژ سیما",
    // "دوبله توسط استودیوهای داخلی", "دوبله دوم توسط شبکه Onyx"
    // — 21 lines) is a credit, not a subtitle statement: the old
    // regex swallowed it and kept only the kind word "دوبله",
    // losing the studio names. A line starting "دوبله شده" /
    // "دوبله توسط" / "دوبله اول|دوم توسط" is never a bare
    // subtitle statement in this data (every such line names a
    // studio).
    cachedRegex("""^(زیرنویس|دوبله)(?!\s+(شده|توسط|اول|دوم|سوم|چهارم)\b)[^:：﹕∶]{0,40}$""")
/** Label of the top-250 ranking card (round 17). */
private const val RANKING_LABEL = "رتبه"
/** Label of the awards card (round 18). */
private const val AWARDS_LABEL = "جوایز"
/** Label of the note card (round 18): search hints and نکته lines. */
private const val NOTE_LABEL = "یادداشت"
/** A ranking clause, in every provider spelling: "جزء 250 فیلم برتر
 * با رتبه 72", "جزو 250 فیلم برتر با رتبه 79", "جزوء 250 فیلم برتر
 * با رتبه 245", "در بین 250 فیلم برتر تاریخ سینما، جهان" (no rank),
 * "جزء 250 فیلم برتر IMDB با رتبه 32" (IMDB between برتر and با
 * رتبه). Group 1 = total, group 2 = kind word (فیلم/سریال/انیمیشن),
 * group 3 = middle phrase ("تاریخ سینما", "جهان", "IMDB" — the scope
 * the provider states after برتر), group 4 = rank number (may be
 * empty). Round 42: the middle phrase is part of the value — the
 * old non-capturing group dropped it, so "تاریخ سینما" tokens in
 * "این فیلم جزو 250 فیلم برتر تاریخ سینما می باشد" were unaccounted. */
private val RANKING_CLAUSE_REGEX = cachedRegex(
    """(?:جزء|جزو|جزوء|جز|در بین)\s+([0-9۰-۹٠-٩]+)\s+(فیلم|سریال|انیمیشن)?\s*برتر(?:\s+((?:تاریخ سینمای جهان|تاریخ سینما، جهان|تاریخ سینما|جهان|دنیا|IMDB)))?(?:\s+با رتبه\s+([0-9۰-۹٠-٩]+))?"""
)
/** Bare rank with no جزء-prefix ("رتبه 131 از 250 سریال برتر از
 * نگاه IMDB", Monster): group 1 = rank, 2 = total, 3 = kind. */
private val RANKING_BARE_REGEX = cachedRegex(
    """رتبه\s+([0-9۰-۹٠-٩]+)\s+از\s+([0-9۰-۹٠-٩]+)\s+(فیلم|سریال|انیمیشن)?\s*برتر"""
)
/** Persian ordinal words for a rank written as a word ("رتبه ی اول
 * در بین 250 فیلم برتر", Shawshank). */
private val RANK_WORDS = mapOf(
    "اول" to 1, "دوم" to 2, "سوم" to 3, "چهارم" to 4, "پنجم" to 5,
    "ششم" to 6, "هفتم" to 7, "هشتم" to 8, "نهم" to 9, "دهم" to 10,
    "یازدهم" to 11, "دوازدهم" to 12, "سیزدهم" to 13, "چهاردهم" to 14,
    "پانزدهم" to 15, "شانزدهم" to 16, "هفدهم" to 17, "هجدهم" to 18,
    "نوزدهم" to 19, "بیستم" to 20
)
private val RANK_WORD_REGEX = cachedRegex(
    """رتبه\s+(?:ی\s+)?(اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم|یازدهم|دوازدهم|سیزدهم|چهاردهم|پانزدهم|شانزدهم|هفدهم|هجدهم|نوزدهم|بیستم)\b"""
)
/** Round 21 (I) — rank as a CARDINAL word ("جزو 250 فیلم برتر با
 * رتبه پانزده", Spider-Verse; "در رده پانزده"): ordinals only
 * covered "پانزدهم". A cardinal word (or a "X و Y" compound) maps
 * to the same number; the رتبه card renders rank-first
 * ("رتبه 15 از 250 فیلم برتر") exactly like a digit rank. */
private val RANK_CARDINAL_REGEX = cachedRegex(
    """رتبه\s+(?:ی\s+)?(([\u0600-\u06FF]+)(?:\s+و\s+[\u0600-\u06FF]+){0,2})"""
)
private val RANK_PROSE_WORD_REGEX = cachedRegex(
    """در رده\s+(([\u0600-\u06FF]+)(?:\s+و\s+[\u0600-\u06FF]+){0,2})"""
)

/** A Persian cardinal number word ("پانزده" -> 15, "بیست و یک" ->
 * 21, "صد و پنجاه" -> 150); null when the words are not a number.
 * Compounds must add up to a plausible rank (21..299), so "یک و
 * دو" never parses as 3. */
private fun parsePersianCardinalWord(text: String): Int? {
    val trimmed = text.trim()
    AWARD_COUNT_WORDS[trimmed]?.let { return it }
    if (trimmed == "دویست") return 200
    val parts = trimmed.split(cachedRegex("""\s+و\s+"""))
    if (parts.size in 2..3) {
        var total = 0
        for (part in parts) {
            val v = AWARD_COUNT_WORDS[part.trim()]
                ?: if (part.trim() == "دویست") 200 else return null
            total += v
        }
        if (total in 21..299) return total
    }
    return null
}
/** Persian number words for an awards quantifier ("بیست و شش بار",
 * "سه بار", "نه بار"). */
private val AWARD_COUNT_WORDS = mapOf(
    "یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
    "شش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
    "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14,
    "پانزده" to 15, "شانزده" to 16, "هفده" to 17, "هجده" to 18,
    "نوزده" to 19, "بیست" to 20, "سی" to 30, "چهل" to 40,
    "پنجاه" to 50, "شصت" to 60, "هفتاد" to 70, "هشتاد" to 80,
    "نود" to 90, "صد" to 100
)
/** Round 42: the number words that may form an awards count,
 * longest first so the alternation never matches a prefix of a
 * longer word ("یک" inside "یازده"). */
private val AWARD_NUMBER_WORD_PATTERN =
    (AWARD_COUNT_WORDS.keys + "دویست").sortedByDescending { it.length }.joinToString("|")
/** Round 42: one awards count — digits, or a Persian number word,
 * or a "X و Y" compound of number words ("بیست و شش بار",
 * "چهل و سه بار"). Shared by the leading-quantifier regex and
 * the mixed nomination+wins rewrite below. */
private val AWARD_NUMBER_PATTERN =
    """(?:[0-9۰-۹٠-٩]+|(?:$AWARD_NUMBER_WORD_PATTERN)(?:\s+و\s+(?:$AWARD_NUMBER_WORD_PATTERN)){0,2})"""
/** Round 42: a leading quantifier before "بار" — a NUMBER only
 * (digits, a Persian number word, a "X و Y" compound, or the vague
 * counts "چند"/"چندین"). The old pattern allowed ANY Persian word
 * (up to 4), so "دریافت اسکار ،" counted as a quantifier and the
 * real one ("یک بار", In the Shadow of the Cypress) was orphaned
 * in the plot — and prose words before "N بار" ("او در جشنواره 3
 * بار برنده جایزه") were swallowed into the clause. "چند"/"چندین"
 * never precede an awards keyword in the samples (only in plot
 * prose, 2026-12-10 census), but they are unambiguous quantifiers
 * if the provider ever writes them. */
private val AWARD_QUANTIFIER_REGEX = cachedRegex(
    """((?:[0-9۰-۹٠-٩]+|(?:چندین|چند)|(?:$AWARD_NUMBER_WORD_PATTERN)(?:\s+و\s+(?:$AWARD_NUMBER_WORD_PATTERN)){0,2})\s+بار)\s*$"""
)
/** Round 42: a nomination-plus-wins line whose award name is Latin
 * ("نامزد دریافت 5 BAFTA Film Award 31 بار برنده جایزه",
 * Nosferatu) renders garbled — bidi joins the wins number to the
 * Latin name, so the reader sees 31 attached to BAFTA and "بار
 * برنده" dangling. Rewrite it with the name attached to the
 * nomination count and the wins count in RTL context: "نامزد
 * دریافت 5 جایزه BAFTA Film Award و 31 بار برنده جایزه". Only when
 * the middle names a Latin award (a pure-Persian middle reads
 * correctly already) and the name is not just "جایزه". Applied in
 * mergeDescriptionField, the funnel every جوایز value passes
 * through. */
private val MIXED_AWARDS_REGEX = cachedRegex(
    """^((?:نامزد|کاندیدای|کاندید)(?:\s+دریافت)?)\s+($AWARD_NUMBER_PATTERN)\s+(.+?)\s+($AWARD_NUMBER_PATTERN)\s+بار\s+برنده\s+جایزه\s*$"""
)

/** Round 67, item 2 — Jason (screenshot): the رتبه card read
 * «سریال برتر دنیا ۲۵۰»; it must read «۲۵۰ سریال برتر دنیا», number
 * first. Two shapes reach the card:
 *  - the extracted no-rank clause, already number-first logically
 *    ("250 سریال برتر دنیا") but rendered number-LAST by the card's
 *    forced LTR paragraph (fixed at the display site below);
 *  - a provider-labelled line whose value itself carries the number
 *    last ("رتبه: سریال برتر دنیا 250", "فیلم برتر دنیا ۲۵۰",
 *    "برتر جهان 100", "انیمیشن برتر تاریخ سینما 50", optionally with
 *    a جزء/جزو/در بین prefix) — reordered here, in the merge funnel
 *    every رتبه value passes through, so the stored value is
 *    number-first for display AND copy alike. Rank-bearing values
 *    ("رتبه 85 از 250 فیلم برتر IMDB") never match: they do not end
 *    in a bare number after برتر/دنیا/جهان/… . */
private val RANKING_TRAILING_NUMBER_REGEX = cachedRegex(
    """^(?:جزء|جزو|جزوء|جز|در بین)?\s*(فیلم|سریال|انیمیشن)?\s*برتر(?:\s+(تاریخ سینمای جهان|تاریخ سینما، جهان|تاریخ سینما|جهان|دنیا|IMDB))?\s+([0-9۰-۹٠-٩]+)$"""
)

private fun normalizeRankingValue(value: String): String {
    val trimmed = value.trim()
    // «رتبه» is itself a label def (round 67), so a bare rank line
    // («رتبه 131 از 250 سریال برتر») now splits label/value and the
    // value arrives without its «رتبه» head — restore the canonical
    // rank-bearing shape the card has always shown.
    if (cachedRegex("""^[0-9۰-۹٠-٩]+\s+از\s+[0-9۰-۹٠-٩]+\s+.*برتر""").containsMatchIn(trimmed)) {
        return "رتبه $trimmed"
    }
    val match = RANKING_TRAILING_NUMBER_REGEX.find(trimmed) ?: return value
    val kind = match.groupValues[1].takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    val scope = match.groupValues[2].takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    return "${asciiDigits(match.groupValues[3])}$kind برتر$scope"
}

private fun normalizeAwardsValue(value: String): String {
    val match = MIXED_AWARDS_REGEX.find(value.trim()) ?: return value
    val lead = match.groupValues[1]
    val nom = match.groupValues[2]
    var name = match.groupValues[3].trim()
    val wins = match.groupValues[4]
    if (!name.any { it in 'A'..'Z' || it in 'a'..'z' }) return value
    if (name.startsWith("جایزه")) name = name.removePrefix("جایزه").trim()
    if (name.isBlank()) return value
    return "$lead $nom جایزه $name و $wins بار برنده جایزه"
}
private val RANKING_LINE_REGEX =
    cachedRegex("""^(?:جزء|جزو|جزوء|جز|در بین)\b.*$""")
/** Round 20: a bare nomination can name the award in quotes with no
 * "جایزه" word at all ("نامزد 2 "گلدن گلوب"", Narcos; "نامزد 1
 * "گلدن گلوب"", Ozark) — the old regex required جایزه, so the line
 * was appended to the previous field (رتبه / مدت زمان). A quoted
 * known award name counts too. */
private val KNOWN_AWARD_NAMES =
    cachedRegex("""(گلدن گلوب|گلدن‌گلوب|اسکار|امی|بفتا|سزار|گويا|گویا)""")
private val AWARDS_LINE_REGEX = cachedRegex("""^(برنده|نامزد|کاندیدای|کاندید)\b.*(جایزه|“|"|«)""")
/** A bare nomination line (no جایزه word, quoted award name):
 * "نامزد 2 "گلدن گلوب"". */
private fun isBareNomination(text: String): Boolean {
    val trimmed = text.trim()
    if (!cachedRegex("""^(برنده|نامزد|کاندیدای|کاندید)\b""").containsMatchIn(trimmed)) return false
    if ("جایزه" in trimmed) return true
    return KNOWN_AWARD_NAMES.containsMatchIn(trimmed) &&
        cachedRegex("""["“«]""").containsMatchIn(trimmed)
}
/**
 * A "search this word for the other parts" hint ("برای تماشای قسمت
 * دیگر انیمیشن این کلمه را سرچ کنید Supernatural Academy"): the
 * provider appends it to the end of the plot in a few descriptions
 * (live census 2026-12-07, 299 plots: 6 items, 4 shapes, all
 * starting "برای تماشای" and containing "سرچ کنید"). Round 17
 * dropped it; round 18 restores it as its own note card — Jason's
 * rule is show, don't delete. The جستجو کنید spelling is covered
 * too (0 occurrences in the census, but the same hint in the other
 * spelling).
 */
private val SEARCH_HINT_REGEX =
    cachedRegex("""^برای\s+(?:تماشای\s+)?.*(سرچ|جستجو)\s*کنید\b.*$""")
/** The same hint appended to the end of a plot sentence on one line. */
private val SEARCH_HINT_CLAUSE_REGEX =
    cachedRegex("""\s*برای\s+(?:تماشای\s+)?.*(سرچ|جستجو)\s*کنید\b.*$""")
/** The search term of a hint ("… سرچ کنید The Haunting"): two hints
 * for the same term are one hint, kept once in یادداشت (Haunting of
 * Hill House has the hint twice, once with and once without تماشای).
 * Round 41: the term may follow a colon ("… سرچ کنید: Batman") —
 * the colon is not part of the term. */
private fun searchHintTerm(text: String): String? {
    val match = cachedRegex("""(سرچ|جستجو)\s*کنید\s*:?\s*(.*)$""").find(text.trim()) ?: return null
    return match.groupValues[2].trim().trim('"', '”', '“', '«', '»', ' ').trim()
        .takeIf { it.isNotEmpty() }
}

/** Round 41: a search hint reads "… سرچ کنید Batman" — the colon
 * after "سرچ کنید"/"جستجو کنید" is missing (The Batman: the raw
 * text has five spaces there, so the term hangs far from the verb
 * with a big gap). Insert it, with a single standard space before
 * the term, on every hint stored as a یادداشت — both the
 * standalone-line shape and the appended-clause shape reach here
 * through addHintNote, and both spellings are covered. A hint with
 * no term keeps no dangling colon; one that already has a colon is
 * left as-is (the rebuild is identical). */
private fun withSearchHintColon(text: String): String {
    val match = cachedRegex("""(سرچ|جستجو)\s*کنید\s*:?\s*(\S.*)$""").find(text.trim()) ?: return text
    val term = match.groupValues[2].trim()
    if (term.isEmpty()) return text
    return text.substring(0, match.range.first) +
        "${match.groupValues[1]} کنید: $term"
}
/** Round 40: provider playback chrome — a notice about how the
 * qualities play ("هر دو کیفیت دوبله پارسی با لود پخش می شوند",
 * Raya, first AND last line; "این فیلم با لود پخش می شود", Yanni
 * Live The Concert), not a title and not plot. The "با لود پخش
 * می…" playback phrase is the marker; the line also carries a
 * کیفیت/دوبله/زیرنویس word in the Raya shape. Such a line must
 * never become a نام card (the old fallback did exactly that for
 * Raya) and must never glue onto the previous field either — it
 * is kept once, as a یادداشت (mergeDescriptionField dedupes the
 * identical repeat). A format-only prose line ("… دارای فرمت …
 * با 30 ثانیه لود پخش می شوند") is NOT chrome: "با 30 ثانیه
 * لود" does not match "با لود", and the format branch runs first
 * anyway. */
private fun isPlaybackChrome(text: String): Boolean =
    cachedRegex("""با\s+لود\s+پخش\s+می""").containsMatchIn(text) ||
        // Round 42: a player-named playback line ("فیلم با vlc ,
        // km player ,.... پخش می شود") is the same chrome — it
        // names the players the film plays with, not a title, and
        // the old code glued it onto the نام card.
        cachedRegex("""(?i)(vlc|km player|mx player|mpc|potplayer).{0,40}پخش\s+می""")
            .containsMatchIn(text) ||
        // Round 57 (census): the imperative transliterated-player
        // shape ("برای اینکه این فیلم نمایش یابد حتما با وی ال سی
        // تماشا کنید", "برای تماشای انیمه با وی ال سی پخش کنید")
        // is the same chrome — it names the player to watch with,
        // not a title. It matched neither pattern above (no لود,
        // no Latin player name, no پخش می), so it fell through to
        // the bare-line fallback and merged into the نام پارسی
        // card as a sentence (Midnight Patrol / Beau Hunks /
        // Chainsaw Man / Prince of Tennis in the round-42 sample).
        // A quality number in the line keeps it out of this rule:
        // "کیفیت 720x265 با وی ال سی نمایش می یابد" is a کیفیت
        // line whose token belongs in the کیفیت card, not a note.
        (cachedRegex("""(وی\s*ال\s*سی|(?i:vlc|km player|mx player|mpc|potplayer)).{0,30}(تماشا|پخش)\s+کنید""")
            .containsMatchIn(text) &&
            !cachedRegex("""\d{3,4}""").containsMatchIn(text))

/** Round 40: a کیفیت/دوبله/زیرنویس word inside an unlabelled
 * line means the line is about playback/subtitles, never a title
 * — the نام fallback must not take it. */
private fun hasQualityDubSubMarkers(text: String): Boolean =
    "کیفیت" in text || "دوبله" in text || "زیرنویس" in text

/** A نکته line ("*** نکته *** نکته *** نکته *** نکته: <text>") —
 * the repeated نکته is decorative; what follows it is a real note. */
private val NOTE_LINE_REGEX =
    cachedRegex("""^[\*\s]*نکته(?:[\s\*]*نکته)*[\s\*:]*""")
/** "نسخه دوبله پارسی «…»" — the dub version marker; the quoted
 * title after it is the same title the نام card already has. */
private val DUB_VERSION_REGEX =
    cachedRegex("""نسخه\s+دوبله\s+(پارسی|فارسی|انگلیسی|ترکی)""")
/** "با دو دوبله جذاب و متفاوت" — a dub-count phrase inside a film
 * block or a free line. */
private val DUB_COUNT_REGEX =
    cachedRegex("""با\s+(دو|سه|چهار|پنج|یک)\s+دوبله\b""")
/** Words that end the adjective tail after "با N دوبله": label /
 * awards / ranking words and prepositions. */
private val DUB_TAIL_STOP_WORDS = setOf(
    "برنده", "نامزد", "جزء", "جزو", "جزوء", "جز", "رتبه", "جایزه",
    "فیلم", "کارگردان", "ستارگان", "بازیگران", "صداپیشگان", "نویسنده",
    "تهیه", "موسیقی", "تدوین", "زبان", "ژانر", "موضوع", "کشور",
    "محصول", "سال", "تاریخ", "انتشار", "امتیاز", "خلاصه", "داستان",
    "درباره", "نسخه", "زیرنویس", "دوبله", "کیفیت", "حجم", "فرمت",
    "مدت", "زمان", "رده", "سنی", "نام", "عوامل", "مترجم", "مدیر",
    "شبکه", "استودیو", "شرکت", "توزیع", "هزینه", "فروش", "وضعیت",
    "قسمت", "تعداد", "در", "از", "به", "با", "که", "را", "این", "آن",
    "تا", "برای", "روی", "زیر", "پس", "پیش"
)
private val PLOT_LABELS = setOf(
    "خلاصه داستان فیلم", "خلاصه داستان سریال", "خلاصه داستان",
    "خلاصه سریال", "خلاصه فیلم", "خلاصه انیمه", "خلاصه انیمیشن",
    "خلاصه", "داستان", "توضیحات"
)
private val ABOUT_LABELS = setOf(
    "درباره فیلم", "درباره انیمه", "درباره انیمیشن", "درباره سریال",
    "درباره مستند", "درباره"
)
private const val QUALITY_LABEL = "کیفیت"
private const val DURATION_LABEL = "مدت زمان"
private const val RATING_LABEL = "امتیاز"
private const val LANGUAGE_LABEL = "زبان"
private const val FILM_LABEL = "فیلم"

/** Round 40: tatweel (U+0640, kashida elongation) is decorative
 * stretching inside a word, never meaning — "زبـان" is "زبان",
 * "موسـی" is "موسی". Strip it wherever text is matched or shown,
 * so a tatweel inside a label ("زبـان: انگلیسی", Dont Look Up)
 * cannot hide the label, and tatweel inside prose/values displays
 * as the plain word. It can never merge two distinct labels: no
 * label pair differs only by a tatweel. */
private fun stripTatweel(text: String): String = text.replace("\u0640", "")

/** Decorative separator runs ("____", "****", "~~~~", tatweel runs)
 * inside a value: strip them, then collapse the whitespace they
 * leave behind. Round 47: a run must contain 4+ separator
 * CHARACTERS — spaces alone never count. The old pattern counted
 * spaces, so a cast list separated by a spaced dash ("Kaylee
 * Hottle   - Dan Stevens   - Brian Tyree Henry", Godzilla x Kong)
 * had every "   - " eaten as a decorative run and the names ran
 * together with no separator at all (Jason's screenshot class).
 * A single spaced dash is a list separator, not decoration. */
private fun stripSeparatorRuns(text: String): String =
    text.replace(cachedRegex("""(?:[~\-_=—–*ـ]\s*){4,}"""), " ")
        .replace(cachedRegex("\\s+"), " ").trim()

/** Round 40: Roman numerals 1–9, for the leading-digit rule in the
 * نام post-process (a single leading digit is stripped only when
 * the remainder contains its Roman numeral — "4 rocky iv 1985"). */
private val ROMAN_NUMERALS = mapOf(
    1 to "i", 2 to "ii", 3 to "iii", 4 to "iv", 5 to "v",
    6 to "vi", 7 to "vii", 8 to "viii", 9 to "ix"
)

/** A plot/about heading without a colon inside a field value
 * ("فیلم: Siccin 9 خلاصه داستان فریاد…"): the heading words plus
 * 40+ chars of prose after them. */
private val PLOT_START_IN_VALUE_REGEX =
    cachedRegex("""\b(خلاصه داستان فیلم|خلاصه داستان سریال|خلاصه داستان|خلاصه سریال|خلاصه فیلم|خلاصه انیمه|خلاصه انیمیشن|خلاصه)\s+(.{40,})""")
private val ABOUT_START_IN_VALUE_REGEX =
    cachedRegex("""\b(درباره فیلم|درباره انیمه|درباره انیمیشن|درباره سریال|درباره مستند|درباره)\s+(.{40,})""")
/** Round 40: longest head (chars) a plot/about heading inside a
 * field value may follow — a heading follows a short title, not
 * long prose (see splitPlotOrAbout). */
private const val HEADING_HEAD_MAX_CHARS = 60
/** A bare awards entry on its own line ("جایزه اسکار بهترین قطعه
 * موسیقی در فیلم", Coco): no برنده/نامزد, no second جایزه — but as
 * a short standalone line after the plot it is an awards entry, not
 * a plot sentence. */
private val BARE_AWARDS_LINE_REGEX =
    cachedRegex("""^جایزه\s+(اسکار|گلدن‌گلوب|گلدن گلوب|بهترین|بفتا|کن|ونیز|برلین|آنی)\b""")

/** A status sentence (not an airing day): the whole value states a
 * series status — "به پایان رسیده است", "تمدید شده", "در حال پخش",
 * "کنسل شده", "ادامه دارد", "پخش شده", "پایان یافته". */
private val STATUS_SENTENCE_REGEX =
    cachedRegex("""(به پایان رسیده|به اتمام رسیده|تمدید شده|در ?حال پخش|کنسل شده|ادامه دارد|پخش شده|پایان یافته|به پایان رسید|پایان فصل)""")

/** Round 42 (P4): a size tail after a colon inside a کیفیت value —
 * "<quality> <kind>: <size>[--<size>] [unit]" ("720 دوبله: 535
 * مگابایت--1.6 گیگابایت", "720 زیرنویس: 1.3--1.6 گیگابایت").
 * The sizes belong to the حجم matcher, not to the pills or a note. */
private val QUALITY_SIZE_TAIL_REGEX = cachedRegex(
    """\b\d{3,4}(?:\s+[^\s:]+){0,3}\s*:\s*[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:[-–—]{2,}\s*[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*)?(?:مگابایت|گیگابایت|MB|GB)"""
)
/** Round 43: a bare size (single, a dash range, or a mixed-unit
 * range) inside a کیفیت value — "کیفیت 480 زیرنویس 587------740
 * مگابایت", "حجم:کیفیت 480 دوبله 187---200 مگابایت" (the splitter
 * puts the size under کیفیت). The unit word is the discriminator:
 * a quality number (480) or a year never carries one. A plain space
 * also separates a range's endpoints — stripSeparatorRuns (run at
 * the top of the branch) collapses a 4+ dash run into a space, so
 * "587------740" reaches here as "587 740" (the guard in the
 * extraction below keeps a space pair of known qualities from
 * matching as a range). */
private val BARE_SIZE_IN_QUALITY_REGEX = cachedRegex(
    """[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:(?:[-–—]{2,}\s*|\s+)[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*)?(?:مگابایت|گیگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB)(?:\s*[-–—]{2,}\s*[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:مگابایت|گیگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB))?""",
    RegexOption.IGNORE_CASE
)
/** Round 42 (P4): a حجم value that is only a quality/kind marker
 * ("کیفیت 720 دوبله", "720 زیرنویس") — no size of its own. */
private val VOLUME_MARKER_ONLY_REGEX = cachedRegex(
    """^(?:کیفیت\s*)?[0-9۰-۹٠-٩]{3,4}(?:\s+\S+){0,3}$"""
)

/** Round 42 (P16): a value that is only a file size (single, a
 * dash/"تا" range, or a mixed-unit range — "535 مگابایت--1.6
 * گیگابایت" carries its unit after each number): only numbers,
 * units, dashes, "تا" and spaces, with at least one unit. */
private val SIZE_ONLY_VALUE_REGEX = cachedRegex(
    """^(?=.*(?:مگابایت|گیگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB))(?:[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?|تا|\+|[-–—]{2,}|مگابایت|گیگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB|\s)+$""",
    RegexOption.IGNORE_CASE
)

/** Round 42 (P5): a bare cast role line — "Name as Role" ("Lee
 * Joon-gi as Kim Hee-woo"), up to five name words before "as". */
private val ROLE_LINE_REGEX = cachedRegex(
    """^[\p{IsLatin}][\p{IsLatin}'’.‐-]*(\s+[\p{IsLatin}][\p{IsLatin}'’.‐-]*)*\s+[aA][sS]\s+\S.*$"""
)
/** Round 42 (batch 2): a cast line with a minor-role marker —
 * "Kim Ji-seok در نقش drunken man (نقش کوتاه)", "Jung So-min
 * (نقش کوتاه)" — is a minor cast entry (سایر بازیگران), not a
 * continuation of the previous field (30 such lines glued onto
 * حجم in the census). */
private val MINOR_ROLE_LINE_REGEX = cachedRegex(
    """\(\s*نقش\s+(?:کوتاه|مکمل)\s*\)"""
)
/** Round 42 (batch 2): a bare "Name در نقش Role" line is a cast
 * entry (بازیگران), like the Latin "Name as Role" line. Round 47:
 * the provider also writes it glued ("Kim Woo bin درنقش Chi-ho",
 * Twenty) — those lines glued onto the previous card with a plain
 * space, so a whole cast list ran together entry after entry. */
private val PERSIAN_ROLE_LINE_REGEX = cachedRegex(
    """\s+(?:در ?نقش|ایفای نقش)\s+\S"""
)
/** Round 42 (P5): a mid-word lowercase→uppercase join — two or
 * more lowercase letters directly before a capital ("SegelRussell"),
 * the tell of names glued without spaces. */
private val CONCATENATED_NAMES_REGEX = cachedRegex("""[\p{Ll}]{2,}\p{Lu}""")
/** Cast labels a concatenated-name line may continue. */
private val CAST_LABELS = setOf(
    "بازیگران", "ستارگان", "عوامل دوبلاژ", "سازندگان سریال",
    "سایر بازیگران", "نقش های اصلی", "صداپیشگان", "گویندگان",
    "هنرمندان", "نویسندگان", "نویسنده", "کارگردان", "تهیه کننده"
)

/** A bare "لینک IMDb" fragment (no URL ever follows it in this
 * data) carries nothing — the one sanctioned deletion in this
 * round; it is reported in the round notes. */
private val IMDB_LINK_FRAGMENT_REGEX =
    cachedRegex("""(?i)\bلینک\s+IMDb?\b\s*""")

private fun isSeparatorOnly(text: String): Boolean =
    text.isNotBlank() && SEPARATOR_LINE_REGEX.matches(text)

/** Provider link-navigation chrome ("لینک اول از سمت راست: کیفیت",
 * "لینک دوم: کیفیت 720 دوبله"): navigation, not content — it
 * carries no title information, so it is dropped (round 19
 * decision, §7-20), never shown in the plot or as a note.
 * Round 43: the ordinals ran only to پنجم, but a collection item
 * (Charlie Chaplin) lists sixteen links — "لینک ششم:" onwards fell
 * through into the plot. All twenty ordinals are covered now (the
 * provider's "پانردهم" spelling for پانزدهم included). */
private val LINK_META_REGEX =
    cachedRegex("""^(لینک|ام\s*کی\s*وی)\s+(اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم|یازدهم|دوازدهم|سیزدهم|چهاردهم|پانزدهم|پانردهم|شانزدهم|هفدهم|هجدهم|نوزدهم|بیستم)(\s+از\s+سمت\s+راست)?\s*[:：﹕∶]?\s*(کیفیت.*)?$""")

/** A link-label fragment on its own line ("720x264 زیرنویس" — the
 * continuation of an "ام کی وی دوم: کیفیت" chrome line, Good/Bad/
 * Ugly): a bare resolution + dub/sub kind, never prose. Dropped
 * wherever it appears, like the chrome line it follows. */
private val LINK_FRAGMENT_REGEX =
    cachedRegex("""^\d{3,4}\s*x\s*\d{3,4}\s+(دوبله|زیرنویس|چسبیده)\b.*$""")

/** A bare status line on its own ("به اتمام رسیده", Narcos): it
 * belongs to وضعیت سریال, never to the جوایز card it happens to
 * follow. Whole-line only, so a plot sentence that merely contains
 * the phrase never matches. */
private val STATUS_BARE_REGEX =
    cachedRegex("""^(به اتمام رسیده|به پایان رسیده است|به پایان رسیده|در حال پخش|درحال پخش|پایان یافته|پایان فصل .{1,20}|کنسل شده|ادامه دارد|پخش شده|به اتمام رسید)\s*[.!؟]?\s*$""")

/** "در رده ۱۹۷ بایستد" (Endeavour): a rank clause written as prose
 * inside وضعیت سریال, with no 250 total — the rank number is still
 * a رتبه value. */
private val RANK_PROSE_REGEX =
    cachedRegex("""در رده\s+([0-9۰-۹٠-٩]+)""")

/** Round 40: "در رده سوم این گروه" (FIFA World Cup 1998) is a
 * sports-table position, not a film rank — the sentence means
 * "finishing third in this group", and cutting "در رده سوم" out of
 * it leaves the plot sentence broken ("قرار گرفتن این گروه
 * نتوانست…") plus a bogus "رتبه 3" card. A prose rank is only a
 * rank when the words right after it are NOT a group/table
 * context. Census: the only "در رده <rank>" in the 3,600-item
 * sample is this one, so the veto costs nothing; a genuine rank
 * ("در رده ۱۹۷ بایستد", Endeavour) has no such words after it. */
private val TABLE_POSITION_WORDS = setOf("گروه", "جدول", "لیگ", "مرحله", "گل", "امتیاز", "رای", "برد", "باخت")
private fun isTablePosition(text: String, from: Int): Boolean {
    val after = text.substring(from, minOf(text.length, from + 40))
    return after.split(cachedRegex("""[\s،,.؛:!؟()«»""]+"""))
        .any { it in TABLE_POSITION_WORDS }
}

/** "بازیگران اصلی فصل پنجم: …" (Prison Break): a cast label with a
 * season number in it — the label set cannot list every season, so
 * it is recognised by pattern, not by word list. */
private val CAST_SEASON_REGEX =
    cachedRegex("""^(بازیگران اصلی فصل\s+(?:[0-9۰-۹٠-٩]+|اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم))\s*[:：﹕∶»«]\s*(.*)$""")

/** A فصل marker inside a کیفیت value or as a whole حجم value
 * ("فصل دوم کیفیت:480 …", One Punch Man; "حجم: فصل اول"): a
 * section marker for the list that follows, not a note and not a
 * size. Stripped from کیفیت values; a حجم value that is only a
 * فصل marker produces no حجم card. */
private val FASIL_MARKER_REGEX =
    cachedRegex("""فصل\s+(?:[0-9۰-۹٠-٩]+|اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم)\b""")

/** A format tag in the کیفیت slot ("کیفیت: dvdrip", Secret Army):
 * a format, not a note. */
private val RELEASE_FORMAT_TAG_REGEX =
    cachedRegex("""^(dvdrip|bluray|brrip|web-?dl|webrip|hdrip|hdcam|fullhd|4k|uhd)$""", RegexOption.IGNORE_CASE)

/** Round 42 (batch 2): a tokens-empty کیفیت value that is only
 * release-tag words ("بلوری BluRay", "کیفیت: بلوری") is a format
 * statement, not a note — the words ARE the format, and the فرمت
 * card is their home. Unlike [RELEASE_FORMAT_TAG_REGEX] this
 * accepts several tag words, and the Persian "بلوری" (Blu-ray). */
private val RELEASE_TAG_WORDS_ONLY_REGEX =
    cachedRegex("""^(?:بلوری|dvdrip|bluray|brrip|web-?dl|webdl|webrip|web-hdtv|hdrip|hdcam|fullhd|fulldh|4k|uhd)(?:\s+(?:بلوری|dvdrip|bluray|brrip|web-?dl|webdl|webrip|web-hdtv|hdrip|hdcam|fullhd|fulldh|4k|uhd))*$""", RegexOption.IGNORE_CASE)

/** A bare single-word Latin line in the field area ("hbomax", Game
 * of Thrones): a network/source tag, not a field value. */
private val BARE_LATIN_TOKEN_REGEX = cachedRegex("""^[a-z]{2,15}$""")

/** A bare genre word on its own line ("سیتکام" / the provider
 * spelling "سینتکام", BoJack / Community / The Office): a ژانر
 * value, not part of the شبکه card it follows. */
private val BARE_GENRE_WORDS = setOf("سیتکام", "سینتکام")

/** Transliterated studio/brand names the provider writes as bare
 * lines ("دی سی" = DC, on a DC film): a production company, not a
 * country and not a network — the شرکت تولید card is their home.
 * The value is stored as written (the provider's own spelling). */
private val TRANSLITERATED_BRANDS = mapOf("دی سی" to "دی سی")

/** Language words that may follow زیرنویس/دوبله in a subtitle part
 * ("زیرنویس انگلیسی", "دوبله ترکی"): anything else after the kind
 * word is a title fragment ("دوبله فارسی مستند زندگی", Life) and
 * is dropped from the subtitle card. */
private val KNOWN_SUBTITLE_LANGUAGES = setOf(
    "پارسی", "فارسی", "انگلیسی", "ترکی", "چینی", "ژاپنی", "کره‌ای",
    "کره ای", "عربی", "فرانسوی", "آلمانی", "اسپانیایی", "ایتالیایی",
    "روسی", "هندی", "تایلندی", "پرتغالی", "هلندی", "سوئدی",
    // Round 42 (batch 2): the provider also writes language names
    // in Latin ("Vietnamese دوبله فارسی", Rambo — the Latin name
    // was dropped as a title fragment because it was not a known
    // language). Only these observed names pass the guard.
    "English", "Mandarin", "German", "Kannada", "Spanish", "Russian",
    "Vietnamese", "French", "Italian", "Telugu", "Tamil", "Cantonese",
    "Chinese"
)

/** A per-episode size line inside the حجم block ("قسمت 13 فصل 4
 * (551 مگابایت)"): a size for one episode, not a per-quality size;
 * the episode's own link list carries it, so it is dropped here
 * rather than polluting a field card. */
private val EPISODE_SIZE_LINE_REGEX =
    cachedRegex("""^قسمت\s+[0-9۰-۹٠-٩]+(\s+فصل\s+[0-9۰-۹٠-٩]+)?\s*\([^)]*\)\s*$""")

/** Balance dangling parentheses: a lone "(" at the start or a lone
 * ")" at the end (from a label split across parens) is dropped;
 * matched pairs are kept. */
private fun balanceParens(text: String): String {
    var out = text.trim()
    var guard = 0
    while (guard++ < 4) {
        val opens = out.count { it == '(' }
        val closes = out.count { it == ')' }
        if (opens == closes) break
        if (out.startsWith("(") && opens > closes) { out = out.removePrefix("(").trim(); continue }
        if (out.endsWith(")") && closes > opens) { out = out.removeSuffix(")").trim(); continue }
        if (opens > closes && out.contains("(")) {
            val idx = out.lastIndexOf('(')
            // Round 42 (batch 2c): an unmatched paren between two
            // letters is a provider typo for a space ("کالدر)غول",
            // movie 10961) — deleting it glues the words
            // ("کالدرغول"); replace it with a space instead.
            out = (out.substring(0, idx) + " " + out.substring(idx + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
            continue
        }
        if (closes > opens && out.contains(")")) {
            val idx = out.indexOf(')')
            // Round 42 (batch 2c): same as above — "کالدر)غول"
            // must become "کالدر غول", not "کالدرغول".
            out = (out.substring(0, idx) + " " + out.substring(idx + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
            continue
        }
        break
    }
    return out
}

/** Release tags leaked into a name value ("Grave of the Fireflies
 * BluRay", "The Hunt BluRay"): stripped, they are not part of the
 * title. */
private val RELEASE_TAG_REGEX =
    cachedRegex("""\b(BluRay|BRrip|BRRip|WEB-?DL|WEBRip|HDRip|HDCAM|FULLHD|Full HD|4K|UHD)\b""", RegexOption.IGNORE_CASE)
private fun stripReleaseTags(text: String): String =
    RELEASE_TAG_REGEX.replace(text, " ").replace(cachedRegex("\\s+"), " ").trim()

/** Transliterated / Latin container words inside prose ("این فیلم
 * دارای فرمت ام پی فور هستند", "فرمت ام پی فور است") -> "mp4" /
 * "mkv", or null. */
private fun formatFromProse(text: String): String? {
    val t = text.replace("‌", " ")
    return when {
        "ام پی فور" in t || cachedRegex("""\bmp4\b""", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "mp4"
        "ام کی وی" in t || cachedRegex("""\bmkv\b""", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "mkv"
        cachedRegex("""\bavi\b""", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "avi"
        else -> null
    }
}

/** A format-only prose sentence ("فیلم دارای فرمت ام پی فور
 * هستند و با 30 ثانیه لود پخش می شوند"): fully represented by the
 * فرمت card once the container is extracted, so it is not also
 * kept as a note. */
private val FORMAT_ONLY_PROSE_REGEX =
    cachedRegex("""^(کیفیت[^.]*?)?(این\s+)?(فیلم|هر دو کیفیت)[^.]*دارای فرمت\s+(ام پی فور|ام کی وی|mp4|mkv)[^.]*$""")

/** Normalise a فرمت value: mixed digits ("mp۴" -> "mp4"), quality
 * numbers leaked in ("mkv 720" -> "mkv"), duplicates. Round 41 (The
 * Sea Beast): the provider writes "فرمت:‌ mkv" with a ZWNJ right
 * after the colon — a ZWNJ is not a separator and not whitespace,
 * so the split below kept it as its own part and the ", " join
 * produced "‌, mkv", an invisible char plus a comma in front of
 * mkv that displays as a trailing "mkv ,". A container list carries
 * no zero-width meaning, so strip zero-width chars before splitting
 * (see also stripStrayZeroWidth, the general form). */
private fun normalizeFormatValue(raw: String): String {
    // Round 21 (H): split on "؛" (U+061B) and ";" and whitespace
    // runs too — "mkv ؛mkv" was one part under the old [،,] split,
    // so the dedupe below could never see the two "mkv"s.
    val parts = raw.replace(cachedRegex("[\\u200B\\u200C\\u200D\\uFEFF]"), "")
        .split(cachedRegex("""[،,؛;\s/]+""")).map { it.trim() }.filter { it.isNotEmpty() }
    val out = linkedSetOf<String>()
    for (part in parts) {
        val ascii = asciiDigits(part).lowercase()
        val cleaned = ascii.replace(cachedRegex("""\b\d{3,4}p?\b"""), " ").replace(cachedRegex("\\s+"), " ").trim()
        if (cleaned.isNotEmpty()) out += cleaned
    }
    return out.joinToString(", ")
}

/** Round 41: stray zero-width characters. The provider writes
 * "label:‌ value" with a ZWNJ right after the colon (The Sea
 * Beast's "فرمت:‌ mkv", WWE Money in the Bank's every line), so
 * values start with a lone ZWNJ, and prose carries lone ZWNJ/ZWSP
 * between spaces ("… داره. ‌ شو …", "… می‌پردازند. ​"). A
 * zero-width char BETWEEN two letters is meaningful ("می‌کند",
 * "درباره‌ی") and stays; one next to whitespace, a separator or a
 * string edge is stray and goes, so it can never become a phantom
 * list part ("‌, mkv") or a lone comma on display. No whitespace
 * is collapsed here — plot paragraph breaks are newlines. Internal
 * (not private) so the round-40 regression test can normalise its
 * expected prose tails the same way. */
internal fun stripStrayZeroWidth(text: String): String {
    val zw = "[\\u200B\\u200C\\u200D\\uFEFF]"
    return text
        .replace(cachedRegex("""(?<=[\s،,؛;|/])$zw+|$zw+(?=[\s،,؛;|/])"""), "")
        .replace(cachedRegex("""^$zw+|$zw+$"""), "")
}

/** Importance order of the cards; unknown labels sort last, in source order. */
private fun descriptionFieldOrder(label: String): Int = when {
    label.startsWith("نام") || label == FILM_LABEL -> 0
    label.startsWith("امتیاز") || label == RANKING_LABEL || label == AWARDS_LABEL -> 1
    label.startsWith("سال") || label.startsWith("تاریخ") -> 2
    label.startsWith("کشور") || label.startsWith("محصول") -> 3
    // Round 39: the network card sits with the origin info, next to
    // the country card it was split out of — it used to sort last
    // (11) with the misc fields.
    label == "شبکه" -> 3
    label.startsWith("زبان") -> 4
    label.startsWith("رده") -> 5
    label.startsWith("ژانر") || label.startsWith("موضوع") -> 6
    label == SUBTITLE_DUB_LABEL -> 6
    label.startsWith("کیفیت") || label.startsWith("حجم") -> 7
    label.startsWith("فرمت") || label.startsWith("مدت") -> 8
    label.startsWith("تعداد") || label.startsWith("مخاطب") ||
        label.startsWith("امتیاز منتقدین") -> 2
    label.startsWith("کارگردان") -> 9
    label.startsWith("ستارگان") || label.startsWith("بازیگران") ||
        label.startsWith("صداپیشگان") || label.startsWith("نویسنده") ||
        label.startsWith("تهیه") || label.startsWith("موسیقی") ||
        label.startsWith("تدوین") || label.startsWith("عوامل") ||
        label.startsWith("مترجم") || label.startsWith("مدیر") ||
        label.startsWith("سازندگان") || label.startsWith("هنرمندان") ||
        label.startsWith("نقش") || label.startsWith("سایر بازیگران") ||
        label.startsWith("هانگول") || label.startsWith("استودیو") ||
        label.startsWith("شرکت") || label.startsWith("توزیع") -> 10
    label == NOTE_LABEL -> 12
    else -> 11
}

internal data class DescriptionField(val label: String, val value: String) {
    val order: Int get() = descriptionFieldOrder(label)
    val isGenre: Boolean get() = label.startsWith("ژانر")
    val isQuality: Boolean get() = label.startsWith("کیفیت")
    val isVolume: Boolean get() = label.startsWith("حجم")
    /**
     * Full-width card (own row) instead of the compact 2-column grid:
     * values that are lists (cast, genres, quality+sizes), and any
     * value too long to sit in a half-width card without towering over
     * its neighbour.
     */
    val isFullWidth: Boolean get() = label.startsWith("ژانر") ||
        label.startsWith("موضوع") || label.startsWith("کیفیت") ||
        label.startsWith("حجم") || label.startsWith("بازیگران") ||
        label.startsWith("ستارگان") || label.startsWith("صداپیشگان") ||
        label.startsWith("عوامل") || label == AWARDS_LABEL ||
        label == NOTE_LABEL ||
        label.startsWith("سایر") || value.length > 60
}

/**
 * Cast/crew credit chips (Jason's screenshot: بازیگران / نویسنده as
 * a label over a horizontally scrollable row of name pills, the
 * next pill peeking in from the edge). A credit field whose value
 * splits cleanly into person names renders one tappable chip per
 * name instead of the comma-joined text card; round 130,
 * tapping a card opens the dedicated person-results screen
 * (same filtered-grid screen type as a genre tap), not Explore.
 * Anything that does not split
 * cleanly — prose, companies, dubbing triples — keeps the exact
 * old text card, so no information is ever lost or garbled.
 *
 * The parser already normalises the core people labels
 * ([PEOPLE_LABELS]) to «، »-joined names; this splitter additionally
 * covers label variants the parser leaves raw (بازیگران اصلی,
 * تهیه کنندگان, تدوینگر …) and re-guards every part, because a
 * chip row built from a prose value would be worse than the text.
 */

/** One credit chip: [display] as written (name, plus its role for
 * صداپیشگان "Name — Role" parts), [searchName] the person alone —
 * what the person-results name filter is applied with. Names
 * stay in their original script, never transliterated. */
internal data class CreditChip(val display: String, val searchName: String)

/** Label spelling variants collapse for matching only: ZWNJ and
 * Arabic-script letters («تهیه‌کننده», «نقش‌های اصلی», «صدا‌پیشگان»)
 * must classify like their spaced forms. The displayed label is
 * never touched. */
internal fun normalizedCreditLabel(label: String): String =
    label.replace('‌', ' ').replace('ي', 'ی').replace('ك', 'ک')
        .replace(cachedRegex("""\s+"""), " ").trim().trimEnd(':', '：').trim()

/**
 * Which credit role [label] names, or null when the field is not a
 * person-name list. Companies and studios (استودیو / شرکت / توزیع,
 * Studio / Company / Network), the ambiguous عوامل دوبلاژ
 * actor/role/dubber triples and هنرمندان are deliberately
 * excluded — their values are not a clean list of people. The
 * classification itself is [personRolesForLabel] (round 130: one
 * fa/en classification for the card's role label and the tap's
 * filter kind, mixed labels included): a single actor/voice role
 * is ACTOR, a single director/creator role is DIRECTOR, anything
 * else (crew roles, mixed labels whose names are not all one
 * kind) is CREW.
 */
internal fun creditKindForLabel(label: String): CreditKind? {
    val normalized = normalizedCreditLabel(label)
    val compact = normalized.replace(" ", "")
    val lower = normalized.lowercase()
    fun startsWithAny(vararg prefixes: String): Boolean =
        prefixes.any {
            normalized.startsWith(it) ||
                compact.startsWith(it.replace(" ", "")) ||
                lower.startsWith(it)
        }
    if (startsWithAny(
            "عوامل", "استودیو", "شرکت", "توزیع", "هنرمندان",
            "studio", "company", "network", "distributor"
        )
    ) return null
    val roles = personRolesForLabel(label)
    return when {
        roles.isEmpty() -> null
        roles.all {
            it == PersonRole.ACTOR || it == PersonRole.VOICE_ACTOR
        } -> CreditKind.ACTOR
        roles.all {
            it == PersonRole.DIRECTOR || it == PersonRole.CREATOR
        } -> CreditKind.DIRECTOR
        else -> CreditKind.CREW
    }
}

/** Company/studio words: a تهیه کننده value naming one is a
 * company list, not people («Walt Disney Pictures», «Sky Films /
 * Emre Oskay») — the whole field falls back to text rather than
 * chipping the company or dropping it. */
private val CREDIT_COMPANY_TOKENS = setOf(
    "pictures", "picture", "studio", "studios", "films", "film",
    "entertainment", "productions", "production", "company",
    "network", "television", "media", "records", "group",
    "استودیو", "شرکت", "شبکه", "موسسه", "مؤسسه", "گروه"
)

/** Persian prose markers: a part carrying one is a sentence
 * fragment, not a name («دوبله شده توسط …», «در این فیلم …»).
 * «در نقش» is stripped before this check — there it joins a name
 * to its role and is kept on the chip. */
private val CREDIT_PROSE_TOKENS = setOf(
    "است", "بود", "هستند", "شود", "شده", "دارد", "دارند", "توسط",
    "درباره", "داستان", "روایت", "ماجرای", "زندگی", "فیلم",
    "سریال", "انیمیشن", "قسمت", "فصل", "دوبله", "زیرنویس", "پخش",
    "منتشر", "ساخته", "کارگردانی", "بازی", "ایفای", "نقش", "حضور",
    "همراه", "نیز", "همچنین", "اما", "ولی", "که", "را", "برای",
    "این", "آن", "یک"
)

private val CREDIT_LATIN_PROSE_TOKENS = setOf(
    "of", "as", "plays", "played", "starring",
    "directed", "written", "produced", "with", "from", "story",
    "film", "series", "season", "episode", "voice", "dubbed"
)

/**
 * True when [part] reads as one person (optionally "Name — Role" /
 * «Name در نقش Role»), false for prose, companies and run-together
 * lists. The token cap is what keeps an unsegmented cast
 * («Helena Bonham Carter Matthew Goode Paul Kaye», 7 tokens) a
 * text card instead of one giant chip.
 */
private fun isCreditNamePart(part: String): Boolean {
    val trimmed = part.trim()
    // Round 132 census: a parenthetical alternate-script name
    // («محمد رضا گلزار (Mohammad Reza Golzar)») and its
    // parenthesis-free twin («محمد رضا گلزار Mohammad Reza
    // Golzar») are ONE person written twice — the plain
    // length/token caps rejected both, losing the chip, the
    // cast card and the photo. The mixed form only counts as
    // one person when the scripts form a single run each with
    // the same token count; alternating scripts are a
    // run-together list and stay a text card.
    val hasParenthetical = '(' in trimmed && trimmed.endsWith(")")
    val scriptTokens = trimmed.split(cachedRegex("""\s+"""))
        .filter { it.isNotEmpty() }
    val persianTokens = scriptTokens.filter { token ->
        token.any { it in '\u0600'..'\u06FF' }
    }
    val latinScriptTokens = scriptTokens.filter { token ->
        token.any { it in 'A'..'Z' || it in 'a'..'z' }
    }
    val scriptRuns = scriptTokens.mapNotNull { token ->
        when {
            token.any { it in '\u0600'..'\u06FF' } -> 1
            token.any { it in 'A'..'Z' || it in 'a'..'z' } -> 2
            else -> null
        }
    }
    val mixedAlternateScript = persianTokens.isNotEmpty() &&
        latinScriptTokens.isNotEmpty() &&
        persianTokens.size == latinScriptTokens.size &&
        scriptRuns.zipWithNext().count { (a, b) -> a != b } <= 1
    val lengthCap = if (hasParenthetical || mixedAlternateScript) {
        84
    } else {
        56
    }
    if (trimmed.length !in 2..lengthCap) return false
    if (trimmed.any { it in ":：!?؟\n" }) return false
    // A spaced sentence dot («… . …» the parser could not split);
    // an initial's dot («Michael C. Hall») has no space before it.
    if (cachedRegex("""\s\.\s""").containsMatchIn(trimmed)) return false
    if (trimmed == "…" || trimmed == "...") return false
    val withoutRoleJoiner = trimmed
        .replace("در نقش", " ").replace("—", " ").replace("–", " ")
    val tokens = withoutRoleJoiner.split(cachedRegex("""\s+"""))
        .filter { it.isNotEmpty() }
    val hasRole = "در نقش" in trimmed || " — " in trimmed || " – " in trimmed
    val tokenCap = if (hasRole || hasParenthetical ||
        mixedAlternateScript
    ) {
        9
    } else {
        5
    }
    if (tokens.isEmpty() || tokens.size > tokenCap) return false
    // Round 132 census: digits are prose (a year, a count)
    // EXCEPT a stage name that starts with them («50 Cent»,
    // «2Pac», «Blink-182») — one such token, first, short.
    val digitTokens = tokens.filter { token ->
        token.any { it.isDigit() }
    }
    if (digitTokens.isNotEmpty()) {
        val stageShape = cachedRegex(
            """\d{1,3}[A-Za-zÀ-ÿ]*|[A-Za-zÀ-ÿ]+-?\d{1,3}"""
        )
        val first = tokens.first().trim('(', ')', '"', '«', '»')
        // A short pure-digit first token is a stage name only
        // with a name after it («50 Cent», «3 Doors Down»); a
        // lone or 3–4 digit number is a year/count, not a person.
        val digitStageName = first.all { it.isDigit() } &&
            first.length <= 2 && tokens.size >= 2
        if (digitTokens.size != 1 || tokens.size > 3 ||
            (first.all { it.isDigit() } && !digitStageName) ||
            !stageShape.matches(first)
        ) return false
    }
    val bareTokens = tokens.map {
        it.trim('.', '،', ',', '(', ')', '"', '«', '»').lowercase()
    }
    if (bareTokens.any { it in CREDIT_COMPANY_TOKENS }) return false
    // Round 132 census: an "and others" tail («etc.»,
    // «دیگران») is not a person — left in, it chipped as one
    // and got a cast card/photo lookup; rejecting the part
    // keeps the whole field as text, nothing dropped.
    if (bareTokens.any {
            it in setOf(
                "etc", "others", "دیگران", "سایرین", "بقیه"
            )
        }
    ) return false
    if (bareTokens.any { it in CREDIT_PROSE_TOKENS }) return false
    if (bareTokens.any { it in CREDIT_LATIN_PROSE_TOKENS }) return false
    // Persian verb shapes («می‌شود», «نمی‌کند») are prose, never a name.
    if (tokens.any { it.startsWith("می‌") || it.startsWith("نمی‌") }) return false
    // An all-lowercase Latin run of 3+ tokens is a sentence
    // fragment; names are capitalised (a 2-token lowercase stage
    // name still chips).
    val latinTokens = tokens.filter { token ->
        token.any { it in 'A'..'Z' || it in 'a'..'z' }
    }
    if (latinTokens.size >= 3 &&
        latinTokens.all { token -> token.none { it.isUpperCase() } }
    ) return false
    return true
}

/** The person alone, for the results filter: the role side of a
 * "Name — Role" / «Name در نقش Role» / "Name (Role)" part is
 * display-only, and a mixed «تام کروز Tom Cruise» part searches by
 * its Latin run (the description's cast lines are Latin, so that
 * is the spelling that matches the filmography). Round 130: the
 * Latin run is also recovered from a parenthetical —
 * «تام کروز (Tom Cruise)» used to search (and photo-match) by the
 * Persian side alone — and the result is [cleanPersonName]d. */
private fun creditSearchName(display: String): String {
    val parenthetical = if (display.trimEnd().endsWith(")") &&
        " (" in display
    ) {
        display.substringAfterLast(" (").removeSuffix(")").trim()
    } else {
        ""
    }
    val base = display
        .substringBefore(" — ").substringBefore(" – ")
        .substringBefore(" در نقش").substringBefore(" (")
        .trim().trimEnd(',', '،', ';', '؛')
    fun latinRun(text: String): String {
        val tokens = text.split(cachedRegex("\\s+"))
            .filter { it.isNotEmpty() }
        val latinTokens = tokens.filter { token ->
            token.any { it in 'A'..'Z' || it in 'a'..'z' }
        }
        val hasPersian = text.any { it in '\u0600'..'\u06FF' }
        return if (hasPersian && latinTokens.size >= 2) {
            latinTokens.joinToString(" ")
        } else {
            text
        }
    }
    val fromBase = latinRun(base)
    val baseHasLatin = fromBase.any {
        it in 'A'..'Z' || it in 'a'..'z'
    }
    val parentheticalLatin = latinRun(parenthetical)
    val chosen = if (!baseHasLatin &&
        parentheticalLatin.any { it in 'A'..'Z' || it in 'a'..'z' } &&
        parentheticalLatin.split(' ').size >= 2
    ) {
        parentheticalLatin
    } else {
        fromBase
    }
    return cleanPersonName(chosen)
}

/**
 * Split a credit field's [value] into chips, or null when the
 * field must keep its text card: not a credit label, or any part
 * fails [isCreditNamePart] (one bad part poisons the whole field —
 * chipping the rest would drop or garble it). Separators are the
 * safe list ones (comma, ،, ؛, ;, /, |, +, newline, bullet);
 * «و» / "&" / "and" / "ve" split only when every side is itself
 * a clean name part, mirroring the parser's conjunction rule.
 * A single clean name still chips (the نویسنده «Clyde Phillips»
 * pill in Jason's screenshot); a single long/prose value does
 * not. Round 132 census: newline/bullet lists, numbered or
 * bulleted entries («1- Ann Actor», «- Bob Actor») and an
 * unspaced "&" used to poison the whole field; a trailing
 * «etc.»/«…» still does (dropping it would lose information),
 * and a dash still joins name to role, never two people.
 */
internal fun splitCreditNames(label: String, value: String): List<CreditChip>? {
    if (creditKindForLabel(label) == null) return null
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return null
    val conjunction = cachedRegex(
        """\s*&\s*|\s+(?:و|(?i:and)|ve)\s+"""
    )
    // One entry's list furniture is not part of the name:
    // leading numbering/bullet («1- », «۲. », «- », «• ») and a
    // surrounding quote pair (««Tom Cruise»»).
    fun cleanPart(raw: String): String {
        var part = raw.trim().trim('‌').trim()
        repeat(2) {
            part = part.replace(
                cachedRegex(
                    """^(?:\(?[0-9۰-۹]{1,3}\s*[-.)]\s+|[-—–•·*]\s*)"""
                ),
                ""
            ).trim()
        }
        val quotePairs = listOf('«' to '»', '"' to '"', '“' to '”')
        for ((open, close) in quotePairs) {
            if (part.length > 2 && part.first() == open &&
                part.last() == close
            ) {
                part = part.substring(1, part.length - 1).trim()
            }
        }
        return part
    }
    val parts = mutableListOf<String>()
    for (rawPart in trimmed.split(
        cachedRegex("""[،,؛;/|+\n•]|\s·\s""")
    )) {
        val part = cleanPart(rawPart)
        if (part.isEmpty()) continue
        if (conjunction.containsMatchIn(part)) {
            val sides = part.split(conjunction).map { cleanPart(it) }
                .filter { it.isNotEmpty() }
            if (sides.size >= 2 && sides.all { isCreditNamePart(it) }) {
                parts += sides
                continue
            }
            // An unsplittable conjunction is prose or a company
            // pair, not a name list.
            return null
        }
        parts += part
    }
    if (parts.isEmpty() || parts.any { !isCreditNamePart(it) }) return null
    // Round 130 census: dedupe on the normalised person, not the
    // exact part text — "Tom Cruise، tom cruise، Tom  Cruise" is
    // one person, and "Name — Role" repeated with a second role
    // keeps the first credit (mergeCastCrew dedupes across
    // fields the same way).
    return parts.map { part ->
        val display = part.replace(cachedRegex("""\s+"""), " ")
        CreditChip(display = display, searchName = creditSearchName(display))
    }.distinctBy {
        com.namaplay.app.data.repository.normalizePersonName(it.searchName)
    }
}

internal data class ParsedDescription(
    val fields: List<DescriptionField>,
    val plot: String,
    /** A second prose block (Wikipedia-style intro, "درباره …:"
     * blocks): shown as its own card after the plot, never inside a
     * field value. Empty for most items. */
    val about: String = ""
)

/** One labelled (or unlabelled continuation) piece of a description line. */
private data class DescriptionSegment(val label: String?, val text: String)

/** Labels whose values are lists of people/things: repeated
 * occurrences union their parts (split on "،" / "," / "|" / "+")
 * instead of appending the whole value again. */
private val LIST_LABELS = setOf(
    "ستارگان", "بازیگران", "بازیگران فیلم", "صداپیشگان",
    "کارگردان", "کارگردانان", "نویسنده", "نویسندگان",
    "تهیه کننده", "موسیقی", "تدوین", "عوامل دوبلاژ", "مترجم",
    "مدیر دوبلاژ", "سازندگان سریال", "نقش های اصلی", "سایر بازیگران",
    "هانگول", "استودیو سازنده", "شرکت تولید", "توزیع کننده",
    "کشور", "محصول کشور", "محصول", "زبان", "ژانر", "موضوع", "سایر عناوین",
    // Slice B mixed credit labels + Cast & Crew: repeated
    // occurrences union their people like any credit list.
    "نویسنده و کارگردان", "تهیه کننده و کارگردان",
    "نویسنده و تهیه کننده", "سازندگان و نویسنده", "عوامل", "راوی"
)

/** Round 47 (Jason's screenshot): people-list values whose names
 * run together with no separator at all — "Peter Krause Michael
 * C. Hall Frances Conroy Lauren Ambrose" (Six Feet Under) in the
 * بازیگران card. The provider writes cast/crew lists in several
 * separator-less shapes, all normalised to "، "-joined parts here:
 *  - spaced dash with irregular spacing ("Hottle   - Dan Stevens",
 *    "-Aaron Aziz", "Glancy –Tristan Guttridge") — see
 *    stripSeparatorRuns for why the dash used to vanish;
 *  - «و» / Turkish "ve" / "&" between names ("Burcu Biricik و
 *    Feyyaz Şerifoğlu و …", Camdaki Kiz);
 *  - a spaced dot ("James Cromwell . Katherine LaVictoire");
 *  - a spaced slash ("Sky Films / Emre Oskay", تهیه کننده);
 *  - numbered entries ("1-مارگو رابی 2-جرنی اسمالت …");
 *  - names glued without spaces ("Brie LarsonSamuel L.
 *    JacksonBen MendelsohnJude Law", captain marvel) — the
 *    lowercase→uppercase join is a certain name boundary;
 *  - plain space-separated Latin names (the screenshot) —
 *    segmented by [segmentLatinNames].
 * Every rule is guarded so a part that does not look like a name
 * list (prose, role entries "Name در نقش Role", companies in
 * تهیه کننده for the space rule) is left exactly as written. */
private val PEOPLE_LABELS = setOf(
    "ستارگان", "بازیگران", "بازیگران فیلم", "صداپیشگان",
    "کارگردان", "کارگردانان", "نویسنده", "نویسندگان",
    "تهیه کننده", "موسیقی", "تدوین", "عوامل دوبلاژ", "مترجم",
    "مدیر دوبلاژ", "سازندگان سریال", "نقش های اصلی", "سایر بازیگران",
    // Slice B mixed credit labels: their values are people
    // lists and normalise/segment like the single-role ones.
    "نویسنده و کارگردان", "تهیه کننده و کارگردان",
    "نویسنده و تهیه کننده", "سازندگان و نویسنده"
)

/** Labels whose space-separated Latin values are segmented into
 * names. تهیه کننده is excluded: its values are often companies
 * ("Walt Disney Pictures" is one producer, not two people). */
private val SPACE_SEGMENT_LABELS = PEOPLE_LABELS - "تهیه کننده"

/** Separator between list parts. People lists also separate with
 * an en/em dash at any spacing and a hyphen with a space on at
 * least one side ("Hoon- Shin", "Akane -Yoshiyuki"); a hyphen
 * inside a name ("Jean-Claude", "Joon-gi") never splits.
 * صداپیشگان keeps its em dash: there it joins name to role
 * ("Peyton Elizabeth Lee — Prue McKeel"). */
private fun listSeparatorcachedRegex(label: String): Regex = when {
    label == "صداپیشگان" -> cachedRegex("""[،,|+]""")
    // The digit lookbehind keeps a numbered entry's marker
    // ("1- بنی چان 2- جکی چان") from splitting at its own hyphen;
    // splitPeoplePart strips the numbers instead.
    label in PEOPLE_LABELS ->
        cachedRegex("""[،,|+]|(?<![0-9۰-۹])\s*[–—]\s*|(?<![0-9۰-۹])\s+-\s*|(?<![0-9۰-۹])\s*-\s+""")
    else -> cachedRegex("""[،,|+]|\s+[–—-]\s+""")
}

private val NAME_PARTICLES = setOf(
    "de", "del", "della", "di", "da", "do", "dos", "das", "van",
    "von", "der", "den", "ten", "ter", "le", "la", "bin", "ibn",
    "al", "el", "st", "st.", "san", "santa"
)
private val NAME_PARTICLES_CAP = setOf(
    "De", "Del", "Della", "Di", "Da", "Do", "Dos", "Das", "Van",
    "Von", "Der", "Den", "Ten", "Ter", "Le", "La", "Bin", "Ibn",
    "Al", "El", "St", "St.", "San", "Santa"
)
private val NAME_SUFFIXES = setOf("jr", "jr.", "sr", "sr.", "ii", "iii", "iv", "v")

/** Korean family names: a space-separated Korean cast list is
 * surname-first 3-token names ("Jang Young Chul Jung Kyung
 * Soon"), or 2-token with a hyphenated given name ("Kim
 * Woo-bin"). Only a list where EVERY name starts with one of
 * these is segmented that way. */
private val KOREAN_SURNAMES = setOf(
    "Kim", "Lee", "Park", "Choi", "Jung", "Kang", "Cho", "Yoon",
    "Jang", "Lim", "Han", "Oh", "Seo", "Kwon", "Hwang", "Ahn",
    "Song", "Hong", "Yang", "Bae", "Moon", "Baek", "Heo", "Nam",
    "Sim", "Ha", "Kwak", "Sung", "Cha", "Ju", "Woo", "Koo", "Na",
    "Jeon", "Min", "Yu", "Jin", "Ji", "Eom", "Chae", "Won",
    "Cheon", "Bang", "Gong", "Yoo", "Ryu", "Shin", "Mun", "Byun",
    "Choo", "Uhm", "Sul", "Zo", "Go", "Do", "Noh", "Suh", "Huh",
    "Yeon", "Seok", "Tak", "Yeo", "Roh", "Ro", "Rim", "Paik",
    "Sohn", "Son", "Shim", "Seong", "Seung", "Yeom", "Yi", "Yuk",
    "Kyung", "Ki", "Ko", "Ku", "Ma", "Ra", "Sa", "Seol"
)

private val INITIAL_TOKEN_REGEX = cachedRegex("""[A-ZÀ-ÖØ-Þ]\.""")
private val INITIALS_TOKEN_REGEX = cachedRegex("""(?:[A-ZÀ-ÖØ-Þ]\.){2,}""")

private fun isInitialToken(token: String): Boolean =
    INITIAL_TOKEN_REGEX.matches(token) ||
        INITIALS_TOKEN_REGEX.matches(token)

/** Verified popular-actor names (round 45) as segmentation
 * anchors: a known 3-token name ("Shah Rukh Khan") pins its
 * boundaries where the plain 2-token rule cannot. */
private val POPULAR_ACTOR_NAMES: Set<String> by lazy {
    PopularActors.all.map { it.first }.toSet()
}

/** A capitalised Latin name token ("Krause", "Şerifoğlu",
 * "Trevena-Brown", "O'Connell", "Jr."). Persian / Cyrillic / CJK
 * tokens, digits and punctuation are not name tokens here, so a
 * prose or role part never segments. */
private fun isCapitalisedNameToken(token: String): Boolean {
    if (isInitialToken(token)) return true
    if (token.isEmpty() || !token[0].isUpperCase()) return false
    return token.all { ch ->
        ch in 'A'..'Z' || ch in 'a'..'z' ||
            ch in 'À'..'Ö' || ch in 'Ø'..'ö' || ch in 'ø'..'ÿ' ||
            ch in 'Ā'..'ſ' || ch in 'Ạ'..'ỹ' ||
            ch == '\'' || ch == '’' || ch == '-' || ch == '.'
    }
}

private fun isNameToken(token: String): Boolean =
    isCapitalisedNameToken(token) || token.lowercase() in NAME_PARTICLES

private fun isParticleToken(token: String): Boolean =
    token.lowercase() in NAME_PARTICLES || token in NAME_PARTICLES_CAP

/** Strict Korean segmentation: every name surname-first, 3 tokens
 * (or 2 with the next name's surname right after). Null when the
 * shape does not hold for the whole list. */
private fun segmentKoreanNames(tokens: List<String>): List<String>? {
    val names = mutableListOf<String>()
    var i = 0
    while (i < tokens.size) {
        if (tokens[i] !in KOREAN_SURNAMES) return null
        when {
            i + 3 <= tokens.size && '-' !in tokens[i + 1] &&
                (i + 3 == tokens.size || tokens[i + 3] in KOREAN_SURNAMES) -> {
                names += tokens.subList(i, i + 3).joinToString(" ")
                i += 3
            }
            i + 2 <= tokens.size &&
                (i + 2 == tokens.size || tokens[i + 2] in KOREAN_SURNAMES) -> {
                names += tokens.subList(i, i + 2).joinToString(" ")
                i += 2
            }
            i + 3 <= tokens.size -> {
                names += tokens.subList(i, i + 3).joinToString(" ")
                i += 3
            }
            else -> return null
        }
    }
    return names.takeIf { it.size >= 2 }
}

/**
 * Segment a space-separated Latin name list into names, or null
 * when no reliable segmentation exists (the part then displays
 * as written — a wrong comma invents a wrong name).
 *
 * A name is 2 tokens, extended to 3 (4 with a suffix) only by an
 * initial / particle / suffix inside it ("Michael C. Hall",
 * "Robert De Niro", "Freddie Prinze Jr."), a verified
 * [PopularActors] name, or a strict Korean surname-first list.
 * A plain 3-token name with none of those tells ("Helena Bonham
 * Carter Matthew Goode Paul Kaye", 7 tokens) makes the whole
 * list unsegmentable and it is left alone.
 *
 * Validated on the round-42/43 census corpus: comma lists with
 * the commas stripped (6,245 people fields) segment back to the
 * exact original boundaries in 95.5% of the 84.9% that segment
 * at all; the rest stay run together rather than guess.
 */
private fun segmentLatinNames(rawTokens: List<String>): List<String>? {
    // A stray single lowercase letter between names ("Andy
    // Richter m Haley Fitzgerald") is separator noise, never a
    // name token.
    val tokens = rawTokens.filterNot {
        it.length == 1 && it[0] in 'a'..'z'
    }
    if (tokens.size < 4) return null
    if (!tokens.all { isNameToken(it) }) return null
    // An all-caps run is award/title chrome ("ALL WE IMAGINE AS
    // LIGHT EMILIA PÉREZ"), not a cast list.
    val allCaps = tokens.count { token ->
        token.length >= 2 && !isInitialToken(token) &&
            token.filter { it.isLetter() }.all { it.isUpperCase() }
    }
    if (allCaps >= 2) return null
    segmentKoreanNames(tokens)?.let { return it }
    val popular = POPULAR_ACTOR_NAMES
    val n = tokens.size
    val inf = Int.MAX_VALUE / 2
    val cost = IntArray(n + 1) { inf }
    val anchored = IntArray(n + 1)
    val prev = IntArray(n + 1) { -1 }
    cost[0] = 0
    fun relax(from: Int, to: Int, chunkCost: Int, isAnchored: Boolean) {
        val newCost = cost[from] + chunkCost
        val newAnchored = anchored[from] + if (isAnchored) 1 else 0
        if (newCost < cost[to] ||
            (newCost == cost[to] && newAnchored > anchored[to])
        ) {
            cost[to] = newCost
            anchored[to] = newAnchored
            prev[to] = from
        }
    }
    for (i in 0 until n) {
        if (cost[i] == inf) continue
        if (tokens[i].lowercase() in NAME_SUFFIXES) continue
        for (len in 2..4) {
            if (i + len <= n &&
                tokens.subList(i, i + len).joinToString(" ") in popular
            ) relax(i, i + len, 0, true)
        }
        for (len in 3..4) {
            if (i + len > n) continue
            val chunk = tokens.subList(i, i + len)
            val hasInitial = chunk.any { isInitialToken(it) }
            val hasParticle = chunk.any { isParticleToken(it) }
            val hasSuffix = chunk.last().lowercase() in NAME_SUFFIXES
            if (len == 4 && !((hasInitial || hasParticle) && hasSuffix)) continue
            if ((hasInitial || hasParticle || hasSuffix) &&
                !isInitialToken(chunk.last()) &&
                !isParticleToken(chunk.last()) &&
                !isParticleToken(chunk.first()) &&
                chunk.dropLast(1).none { it.lowercase() in NAME_SUFFIXES }
            ) relax(i, i + len, 9, true)
        }
        if (i + 2 <= n && !isInitialToken(tokens[i + 1]) &&
            !isParticleToken(tokens[i + 1]) && !isParticleToken(tokens[i])
        ) relax(i, i + 2, 10, false)
    }
    if (cost[n] == inf || prev[n] < 0) return null
    val names = mutableListOf<String>()
    var j = n
    while (j > 0) {
        val i = prev[j]
        names += tokens.subList(i, j).joinToString(" ")
        j = i
    }
    names.reverse()
    return names.takeIf { it.size >= 2 }
}

/** Glued-name boundaries inside one part: positions where a new
 * name starts mid-token ("LarsonSamuel", "Jr.Maya"). A token
 * with two joins ("VanDerBeek") or a name prefix ("McDonald",
 * "DeWitt", "MacArthur") is one name, never split. */
private fun gluedNameSegments(part: String): List<String>? {
    val prefixes = setOf(
        "Mc", "Mac", "De", "La", "Le", "Di", "Du", "St", "Van",
        "Von", "Al", "El", "Bin", "Ibn"
    )
    val boundaries = mutableListOf<Int>()
    // Per-token scan: count lower→Upper joins in each token.
    var index = 0
    for (token in part.split(' ')) {
        val joins = mutableListOf<Int>()
        for (k in 1 until token.length) {
            val before = token[k - 1]
            val at = token[k]
            val lowerToUpper = before.isLowerCase() && at.isUpperCase() &&
                isCapitalisedNameToken(token)
            // "Jr.Maya" is a boundary; "A.R." is initials, and
            // "C.Hall" is one name — only a suffix dot splits.
            val dotToUpper = before == '.' && at.isUpperCase() &&
                token.substring(0, k - 1) in setOf("Jr", "Sr")
            if (lowerToUpper || dotToUpper) joins += k
        }
        if (joins.size == 1) {
            val k = joins[0]
            val prefix = token.substring(0, k).trimEnd('.')
            if (prefix !in prefixes) boundaries += index + k
        }
        index += token.length + 1
    }
    if (boundaries.isEmpty()) return null
    val segments = mutableListOf<String>()
    var from = 0
    for (boundary in boundaries) {
        segments += part.substring(from, boundary).trim()
        from = boundary
    }
    segments += part.substring(from).trim()
    return segments.filter { it.isNotEmpty() }.takeIf { it.size >= 2 }
}

private fun isPersianNamePart(part: String): Boolean {
    val tokens = part.split(cachedRegex("""\s+""")).filter { it.isNotEmpty() }
    return tokens.isNotEmpty() && tokens.all { token ->
        token.all { ch -> ch in '\u0600'..'\u06FF' || ch == '\u200C' }
    }
}

private fun isShortNamePart(part: String, maxTokens: Int): Boolean {
    val tokens = part.split(cachedRegex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.isEmpty() || tokens.size > maxTokens) return false
    if ("در نقش" in part || "درنقش" in part || "ایفای نقش" in part) {
        return false
    }
    return tokens.all { isNameToken(it) } || isPersianNamePart(part)
}

/**
 * Split one people-list part at the separator-less boundaries
 * the provider uses (see [PEOPLE_LABELS]). Returns the part
 * unchanged when no guarded rule applies.
 */
private fun splitPeoplePart(part: String, label: String): List<String> {
    val trimmed = part.trim()
    if (trimmed.isEmpty()) return emptyList()
    // Numbered entries: "1-مارگو رابی 2-جرنی اسمالت …" — the
    // numbers are list chrome, the names are the content.
    if (cachedRegex("""^[0-9۰-۹]{1,2}\s*[-–.)]""").containsMatchIn(trimmed)) {
        val marker = cachedRegex("""(?<=\s|^)[0-9۰-۹]{1,2}\s*[-–.)]\s*""")
        val entries = trimmed.split(cachedRegex("""\s+(?=[0-9۰-۹]{1,2}\s*[-–.)])"""))
            .map { marker.replaceFirst(it.trim(), "").trim() }
            .filter { it.isNotEmpty() }
        if (entries.size >= 2) {
            return entries.flatMap { splitPeoplePart(it, label) }
        }
    }
    // «و» / "ve" / "&" between short name parts. A trailing
    // "و …" ("Cansel Elçin و … و Emre Bey و …") drops the
    // ellipsis; prose with a «و» inside fails the short-name
    // guard and stays whole.
    val conjunction = cachedRegex("""\s+و\s+|\s+ve\s+|\s+&\s+""")
    if (conjunction.containsMatchIn(trimmed)) {
        val parts = trimmed.split(conjunction).map { it.trim() }
            .filter { it.isNotEmpty() && it != "…" && it != "..." }
        if (parts.isNotEmpty() && parts.all { isShortNamePart(it, 4) }) {
            return parts.flatMap { splitPeoplePart(it, label) }
        }
    }
    // Spaced dot: "James Cromwell . Katherine LaVictoire",
    // "Hilal Saral .Barış Yöş". The space before the dot is the
    // tell — an initial ("Michael C. Hall") never has one.
    if (cachedRegex("""\s+\.""").containsMatchIn(trimmed)) {
        val parts = trimmed.split(cachedRegex("""\s+\.\s*""")).map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size >= 2 && parts.all { isShortNamePart(it, 5) }) {
            return parts.flatMap { splitPeoplePart(it, label) }
        }
    }
    // Spaced slash, except عوامل دوبلاژ where "actor / role /
    // dubber" triples run together and a comma between every
    // third is no clearer than the slash.
    if (label != "عوامل دوبلاژ" && " / " in trimmed) {
        val parts = trimmed.split(cachedRegex("""\s+/\s+""")).map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size >= 2 && parts.all { isShortNamePart(it, 4) }) {
            return parts.flatMap { splitPeoplePart(it, label) }
        }
    }
    if (label !in SPACE_SEGMENT_LABELS) return listOf(trimmed)
    // Glued names: each segment between certain boundaries is
    // one name, or a space-separated run segmented on its own.
    // A single-token segment ("SungWon Cho", "JeroPoint") is a
    // glued single name, not two people — the boundary becomes
    // a space, not a comma.
    gluedNameSegments(trimmed)?.let { segments ->
        if (segments.any { segment ->
                segment.split(cachedRegex("""\s+""")).size == 1 &&
                    segment !in POPULAR_ACTOR_NAMES
            }
        ) {
            val rejoined = segments.joinToString(" ")
            val tokens = rejoined.split(cachedRegex("""\s+"""))
                .filter { it.isNotEmpty() }
            if (tokens.size >= 4) {
                segmentLatinNames(tokens)?.let { return it }
            }
            return listOf(rejoined)
        }
        return segments.flatMap { segment ->
            val tokens = segment.split(cachedRegex("""\s+"""))
                .filter { it.isNotEmpty() }
            if (tokens.size >= 4) {
                segmentLatinNames(tokens) ?: listOf(segment)
            } else {
                listOf(segment)
            }
        }
    }
    val tokens = trimmed.split(cachedRegex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.size >= 4) {
        segmentLatinNames(tokens)?.let { return it }
    }
    return listOf(trimmed)
}

/** Normalise the parts of a people-list value (see
 * [PEOPLE_LABELS]); other list labels pass through unchanged. */
private fun normalizePeopleParts(
    parts: List<String>,
    label: String
): List<String> =
    if (label in PEOPLE_LABELS) {
        parts.flatMap { splitPeoplePart(it, label) }
    } else {
        parts
    }

/** Round 39: streaming platforms / broadcast networks the provider
 * writes into the country line instead of a شبکه line
 * ("محصول کشور: ژاپن، NETFLIX" on Baki, "محصول نتفلیکس NETFLIX"
 * on Scissor Seven, "محصول : Hulu", "محصول : +Apple TV"). A
 * platform is a network, not a country. Keys are normalised
 * (lowercase, ZWNJ-insensitive, leading "+" stripped) and matched
 * longest-first, so "HBO Max" wins over "HBO" + "Max" and
 * "نتفلیکس NETFLIX" collapses to one Netflix. Values are the display
 * names the شبکه field already uses elsewhere (census of the cached
 * live data: Netflix 165, Tencent Video 152, iQiyi 98, tvN 45,
 * Prime Video 27 as شبکه values). No country name collides with any
 * key below. */
private val NETWORK_NAMES: Map<String, String> = mapOf(
    "netflix" to "Netflix",
    "نتفلیکس" to "Netflix",
    "hbo" to "HBO",
    "hbo max" to "HBO Max",
    "max" to "Max",
    "disney+" to "Disney+",
    "disney plus" to "Disney+",
    "disney" to "Disney+",
    "دیزنی" to "Disney+",
    "دیزنی پلاس" to "Disney+",
    "disney+ hotstar" to "Disney+ Hotstar",
    "hotstar" to "Disney+ Hotstar",
    "amazon prime video" to "Prime Video",
    "amazon prime" to "Prime Video",
    "prime video" to "Prime Video",
    "amazon" to "Prime Video",
    "آمازون" to "Prime Video",
    "آمازون پرایم" to "Prime Video",
    "apple tv+" to "Apple TV+",
    "apple tv" to "Apple TV+",
    "اپل تی وی" to "Apple TV+",
    "hulu" to "Hulu",
    "هولو" to "Hulu",
    "paramount+" to "Paramount+",
    "paramount" to "Paramount+",
    "پارامونت" to "Paramount+",
    "peacock" to "Peacock",
    "پیکاک" to "Peacock",
    "crunchyroll" to "Crunchyroll",
    "کرانچی رول" to "Crunchyroll",
    "tencent video" to "Tencent Video",
    "tencent" to "Tencent Video",
    "تنسنت" to "Tencent Video",
    "iqiyi" to "iQiyi",
    "آیکی یی" to "iQiyi",
    "youku" to "Youku",
    "یوکو" to "Youku",
    "bilibili" to "Bilibili",
    "بیلی بیلی" to "Bilibili",
    "sohu video" to "Sohu Video",
    "sohu" to "Sohu Video",
    "tvn" to "tvN",
    "mbc" to "MBC",
    "sbs" to "SBS",
    "kbs" to "KBS",
    "jtbc" to "JTBC",
    "mnet" to "Mnet",
    "ocn" to "OCN",
    "wavve" to "Wavve",
    "tving" to "TVING",
    "coupang play" to "Coupang Play",
    "viki" to "Viki",
    "rakuten viki" to "Viki",
    "ویکی" to "Viki",
    "viu" to "Viu",
    "bbc" to "BBC",
    "itv" to "ITV",
    "channel 4" to "Channel 4",
    "showtime" to "Showtime",
    "شوتایم" to "Showtime",
    "starz" to "Starz",
    "استارز" to "Starz",
    "amc" to "AMC",
    "fx" to "FX",
    "the cw" to "The CW",
    "cw" to "The CW",
    "nbc" to "NBC",
    "cbs" to "CBS",
    "abc" to "ABC",
    "fox" to "FOX",
    "tnt" to "TNT",
    "tbs" to "TBS",
    "warner" to "Warner Bros.",
    "warner bros" to "Warner Bros.",
    "food network" to "Food Network",
    "discovery+" to "Discovery+",
    "discovery" to "Discovery+",
    "nickelodeon" to "Nickelodeon",
    "nick" to "Nickelodeon",
    "youtube" to "YouTube",
    "یوتیوب" to "YouTube",
    "mx player" to "MX Player"
)

private fun normalizeNetworkToken(token: String): String =
    token.trim().trimStart('+')
        .replace('\u200C', ' ').replace('\u200D', ' ')
        .trim().split(cachedRegex("\\s+")).joinToString(" ")
        .lowercase()

/** Split a country value into (genuine countries, platforms).
 * Comma / pipe / plus / " و " separate list items; inside one item
 * the words are scanned longest-first so multi-word brands
 * ("HBO Max", "Amazon Prime Video") and mixed-script repeats
 * ("نتفلیکس NETFLIX") are recognised, and unmatched words rejoin
 * into the country remainder in order. */
/** Words that are a service marker, not a country, inside a
 * country value ("محصول : سرویس نتفلیکس", "سرویس استریم نتفلیکس"):
 * the platform itself moves to شبکه; the word "service" alone is
 * not a country and must not become one. */
private val COUNTRY_SERVICE_WORDS = setOf("سرویس", "استریم", "استریمینگ", "شبکه")
private fun splitCountryNetworks(value: String): Pair<List<String>, List<String>> {
    val countries = linkedSetOf<String>()
    val networks = linkedSetOf<String>()
    val items = value.split(cachedRegex("""[،,|+]|\s+و\s+"""))
        .map { it.trim() }.filter { it.isNotEmpty() }
    for (item in items) {
        val words = item.trimStart('+').split(cachedRegex("\\s+"))
            .filter { it.isNotEmpty() }
        var i = 0
        val remainder = mutableListOf<String>()
        while (i < words.size) {
            var matched: String? = null
            var matchedLen = 0
            for (len in minOf(3, words.size - i) downTo 1) {
                val key = normalizeNetworkToken(words.subList(i, i + len).joinToString(" "))
                val display = NETWORK_NAMES[key]
                if (display != null) {
                    matched = display
                    matchedLen = len
                    break
                }
            }
            if (matched != null) {
                networks += matched!!
                i += matchedLen
            } else if (words[i] in COUNTRY_SERVICE_WORDS) {
                // A service marker word: dropped, it carries no
                // country information of its own.
                i++
            } else {
                remainder += words[i]
                i++
            }
        }
        if (remainder.isNotEmpty()) countries += remainder.joinToString(" ")
    }
    return countries.toList() to networks.toList()
}

/** Add a network to the شبکه field, unioning with "، " and never
 * duplicating. Kept separate from [mergeDescriptionField]'s
 * LIST_LABELS path on purpose: that path splits on "+" and would
 * mangle "Disney+" / "Paramount+" / "Apple TV+". */
private fun upsertNetworkField(fields: MutableList<DescriptionField>, network: String) {
    val idx = fields.indexOfFirst { it.label == "شبکه" }
    if (idx < 0) {
        fields += DescriptionField("شبکه", network)
        return
    }
    val parts = fields[idx].value.split(cachedRegex("""[،,؛]"""))
        .map { it.trim() }.filter { it.isNotEmpty() }
    if (network !in parts) {
        fields[idx] = fields[idx].copy(value = (parts + network).joinToString("، "))
    }
}

/** Merge a field into the list: the same label never produces two
 * cards. List labels union their parts; کیفیت/حجم keep every
 * occurrence joined by their separator; ranking/awards/duration/
 * rating join distinct values with "؛ " and, when the value came
 * from a later film of a concatenated multi-film description, a
 * "(film)" attribution; names join with "، ". Identical values are
 * never added twice. */
/** Substring containment that does not count a value as "already
 * present" when it is only part of a larger token: "50 مگابایت"
 * inside "150 مگابایت" is a different size, not a duplicate
 * (serie 33890, round 40 — the حجم merge dropped the 480 size),
 * and a bare "720" inside "720x265" is a different quality tier,
 * not a duplicate (serie 17480 — the کیفیت merge dropped the
 * 720 tier). A match counts only when it is bounded by
 * non-alphanumeric characters on both sides. Prose values are
 * unaffected: a letter-final needle bounded by spaces still
 * counts ("Saw" inside "Saw II" is still a duplicate). */
private fun containsAsWholeValue(haystack: String, needle: String): Boolean {
    var from = 0
    while (true) {
        val idx = haystack.indexOf(needle, from)
        if (idx < 0) return false
        val beforeOk = idx == 0 ||
            !(haystack[idx - 1].isLetterOrDigit() || haystack[idx - 1] in "./٫")
        val end = idx + needle.length
        val afterOk = end >= haystack.length ||
            !(needle.last().isLetterOrDigit() && haystack[end].isLetterOrDigit())
        if (beforeOk && afterOk) return true
        from = idx + 1
    }
}

private fun mergeDescriptionField(
    fields: MutableList<DescriptionField>,
    label: String,
    value: String,
    film: String? = null
) {
    // Trailing list commas ("…, Bobby Deol ,") and dangling
    // parens ("(45 دقیقه", "… )") are provider noise, not content.
    // Round 20: a leading/trailing "»"/"«" (the provider's other
    // label separator — "رده سنی:» 17", "سال انتشار »2020" — bidi-
    // mirrors to "«" on display), a stray colon after a comma
    // ("Steven Kane,: Hank Steinberg"), and a trailing space-period
    // ("جایزه .", The Office) are the same class of noise.
    // Round 57 (census): strip stray zero-width chars here, at the
    // one merge entry point, not only in the post-process loop —
    // a value merged into a card AFTER that card's post-process
    // turn (or created by a merge inside the loop) kept its
    // leading ZWNJ ("نام پارسی:‌ گشت نیمه شب، …"), because the
    // loop's snapshot lookup then missed the merged card. In-word
    // ZWNJ ("می‌کند") is preserved by stripStrayZeroWidth.
    var cleanValue = stripStrayZeroWidth(
        balanceParens(value.trim().trimEnd(',', '،').trim())
    )
        .trim('»', '«', ' ').trim()
        .replace(cachedRegex("""\s*,:\s*"""), ", ")
        .replace(cachedRegex("""\s+\.\s*$"""), "")
        .trim()
    // Round 42 (P13): doubled separators inside a value (",,,,,,",
    // "، ،") are provider noise, not content — collapse any run of
    // list separators to one.
    cleanValue = cleanValue.replace(cachedRegex("""[،,](?:\s*[،,])+"""), "، ").trim()
    cleanValue = cleanValue.replace(cachedRegex("""؛(?:\s*؛)+"""), "؛ ").trim()
    if (label == AWARDS_LABEL || label == RANKING_LABEL) {
        cleanValue = cleanValue.trimEnd('.', '。', '،', ',', '؛', ' ').trim()
    }
    // Round 42: a mixed nomination+wins line with a Latin award
    // name renders garbled (Nosferatu) — rewrite it into the
    // canonical shape before it is stored (see
    // normalizeAwardsValue).
    if (label == AWARDS_LABEL) {
        cleanValue = normalizeAwardsValue(cleanValue)
    }
    // Round 67, item 2: a رتبه value with the total last
    // ("سریال برتر دنیا 250") is stored number-first
    // ("250 سریال برتر دنیا") — see normalizeRankingValue.
    if (label == RANKING_LABEL) {
        cleanValue = normalizeRankingValue(cleanValue)
    }
    // Round 42 (sibling, The Sting): a جوایز value must not start
    // or end with a bare conjunction "و" — a joiner whose other
    // half is missing is never content. Belt-and-braces with the
    // remainder strip in the segment loop: a labelled line
    // ("جوایز: … و") reaches here directly, never as a remainder.
    if (label == AWARDS_LABEL) {
        cleanValue = cleanValue
            .replace(cachedRegex("""^و\s+"""), "")
            .replace(cachedRegex("""\s+و$"""), "")
            .trim()
    }
    // Round 39: platform/network tokens inside a country value move
    // to their own شبکه field (see NETWORK_NAMES); a value that is
    // only platforms leaves no country card at all.
    if (label == "محصول کشور" || label == "کشور") {
        // Round 42: a studio name ("Amazon Studios") is a production
        // company, not a country ("Studios") and not a network (the
        // "Amazon" in it is not Prime Video) — route the whole Latin
        // phrase to شرکت تولید before the country/network split
        // sees it. Only a phrase ending in "Studios" matches, so a
        // real "Amazon Prime Video" network value is untouched.
        val studioMatch = cachedRegex("""((?:[A-Za-z]+\s+)+Studios)\b""").find(cleanValue)
        if (studioMatch != null) {
            mergeDescriptionField(fields, "شرکت تولید", studioMatch.groupValues[1].trim())
            cleanValue = (cleanValue.substring(0, studioMatch.range.first) + " " +
                cleanValue.substring(studioMatch.range.last + 1))
                .replace(cachedRegex("\\s+"), " ").trim('،', ',', ' ').trim()
            if (cleanValue.isEmpty()) return
        }
        val (countries, networks) = splitCountryNetworks(cleanValue)
        if (networks.isNotEmpty()) {
            for (network in networks) upsertNetworkField(fields, network)
            cleanValue = countries.joinToString("، ")
            if (cleanValue.isEmpty()) return
        }
    }
    // One value twice across two cards ("روز پخش" = "وضعیت سریال" =
    // "پایان فصل دوم", Arcane/Severance): a day is never a status
    // sentence — keep the first card, drop the repeat. Round 40:
    // the provider writes the SAME status sentence under both
    // labels ("روز پخش: به پایان رسیده است" + "وضعیت سریال: به
    // پایان رسیده است", 215 series in the 3,600-item sample), and
    // keeping the first card puts the status in the airing-day
    // card and leaves the series with no وضعیت card at all. When
    // the وضعیت line arrives after the روز پخش line, move the
    // value to the وضعیت card instead of dropping it; every other
    // duplicate still keeps the first card.
    if (cleanValue.isNotEmpty()) {
        val statusLabels = setOf(
            "روز پخش", "روز های پخش", "وضعیت", "وضعیت سریال",
            "وضعیت مینی سریال", "وضعیت انیمیشن", "وضعیت پخش"
        )
        if (label in statusLabels) {
            val dupIdx = fields.indexOfFirst {
                it.label in statusLabels && it.value == cleanValue
            }
            if (dupIdx >= 0) {
                if (label.startsWith("وضعیت") &&
                    fields[dupIdx].label.startsWith("روز")
                ) {
                    fields.removeAt(dupIdx)
                } else {
                    return
                }
            }
        }
    }
    // Within-value duplicates ("انگلیسی + انگلیسی", "Charlie
    // Chaplin" twice in one ستارگان line): dedupe the parts of a
    // list value at insertion time, not only across occurrences.
    if (label in LIST_LABELS) {
        val separator = listSeparatorcachedRegex(label)
        val parts = normalizePeopleParts(
            cleanValue.split(separator).map { it.trim() }
                .filter { it.isNotEmpty() },
            label
        )
            .map { part ->
                // A trailing token that is just the initials of the
                // words before it ("Nippon TV NTV") is the same name
                // twice.
                val words = part.split(cachedRegex("\\s+")).filter { it.isNotEmpty() }
                if (words.size >= 3) {
                    val last = words.last()
                    val initials = words.dropLast(1)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
                    if (last.length in 2..4 && last.all { it.isUpperCase() || it.isDigit() } &&
                        last.uppercase() == initials
                    ) words.dropLast(1).joinToString(" ") else part
                } else part
            }
            .distinct()
        cleanValue = parts.joinToString("، ")
    }
    if (cleanValue.isEmpty()) return
    // Round 69: a provider-duplicated name value («نام فیلم: اديسه
    // ادیسه», The Odyssey) collapses to one copy at insertion —
    // variant-spelling repetitions only, real repeated-word titles
    // («آهسته آهسته», «دوران دوران») are untouched (see
    // dedupeRepeatedFaTitle's census).
    if (label.startsWith("نام")) {
        cleanValue = dedupeRepeatedFaTitle(cleanValue)
    }
    val existing = fields.indexOfFirst { it.label == label }
    if (existing < 0) {
        fields += DescriptionField(label, cleanValue)
        return
    }
    // Round 57 (census): the existing value may have bypassed this
    // merge (a direct fields += path) and still carry a stray
    // leading ZWNJ — clean it before joining (see cleanValue).
    var old = stripStrayZeroWidth(fields[existing].value).trim()
    if (label.startsWith("نام")) {
        old = dedupeRepeatedFaTitle(old)
    }
    if (cleanValue == old) return
    val withFilm = if (film != null && film !in cleanValue) "$cleanValue ($film)" else cleanValue
    val merged = when {
        // Round 42 (P8): formats union ("mp4" from a کیفیت prose
        // line, then the real "mp4 , mkv" line — Makmum). The
        // substring dedupe in the else branch below kept the first
        // value whenever the new one contained it, so "mkv" was
        // dropped; normalizeFormatValue dedupes the union instead.
        label.startsWith("فرمت") -> normalizeFormatValue("$old, $cleanValue")
        label in LIST_LABELS -> {
            // Cast lists also separate names with " – " ("Kim Dong Jun
            // – Lee Young Eun"), except صداپیشگان, where " — " joins a
            // name to its role ("Peyton Elizabeth Lee — Prue McKeel")
            // and must survive (see listSeparatorRegex).
            val separator = listSeparatorcachedRegex(label)
            val parts = normalizePeopleParts(
                (old.split(separator) + cleanValue.split(separator))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() },
                label
            ).distinct()
            parts.joinToString("، ")
        }
        // Round 43: token-subset dedupe — a کیفیت line whose tokens
        // are all already listed ("720" after "480 720") adds
        // nothing, and a line that lists MORE ("480 720" after
        // "480") replaces the shorter one. The old whole-value
        // check merged "480" + "480 720" into "480 ----- 480 720"
        // and "720-480" + "720" into "720-480 720".
        label.startsWith("کیفیت") -> {
            val oldTokens = extractQualityTokensWithProse(old).first.distinct().toSet()
            val newTokens = extractQualityTokensWithProse(cleanValue).first.distinct().toSet()
            when {
                newTokens.isEmpty() ->
                    if (containsAsWholeValue(old, cleanValue)) old else "$old ----- $cleanValue"
                newTokens.all { it in oldTokens } -> old
                oldTokens.all { it in newTokens } -> cleanValue
                // Round 43: incomparable token sets are genuinely
                // different tiers — join, never dedupe by substring.
                // A bare "720" inside "720 x265" is a different tier
                // (serie 17480), not a duplicate: containsAsWholeValue
                // counts it as present because it is space-bounded,
                // and the old else arm dropped the 720 tier. The
                // token-subset checks above already cover every true
                // duplicate, so the else arm needs no containment
                // check at all.
                else -> "$old ----- $cleanValue"
            }
        }
        label.startsWith("حجم") -> if (containsAsWholeValue(old, cleanValue)) old else "$old + $cleanValue"
        // Round 69: a bare/alternative name line that only repeats
        // the stored name in a near spelling (bare «اودیسه» after
        // «نام فیلم: اديسه ادیسه») is the same name, not an
        // alternative title — keep the stored value instead of
        // joining a third copy. Distinct alternatives still join.
        label.startsWith("نام") ->
            if (cleanValue in old || isNearDuplicateFaTitle(old, cleanValue)) old
            else "$old، $cleanValue"
        // Round 42 (batch 2): a date value that contains the other
        // ("تاریخ انتشار: 2020" then "تاریخ پخش: Dec 10, 2020") —
        // the longer one is the more specific date, not a
        // contradiction. The general branch below keeps the OLD
        // value on containment, which dropped "Dec 10".
        label.startsWith("سال") || label.startsWith("تاریخ") ->
            if (old in withFilm) withFilm else if (withFilm in old) old else "$old؛ $withFilm"
        else -> if (containsAsWholeValue(old, withFilm) || containsAsWholeValue(withFilm, old)) old else "$old؛ $withFilm"
    }
    fields[existing] = fields[existing].copy(value = merged)
}

/**
 * Split one line at every label it contains. "زبان: چینی بازیگران: …"
 * becomes [زبان: "چینی", بازیگران: "…"]; text before the first label is
 * a continuation piece (the original title when it is the first content).
 * Also handles the value-before-label shape ("8.4/10 امتیاز فیلم:",
 * "Your Name : نام اصلی"), TAB-separated colon-less labels, and a
 * quantifier prefix ("دو کیفیت 480 و 720 …" — the "دو" is the start
 * of a note line, not a value).
 */
private fun splitDescriptionLine(rawLine: String): List<DescriptionSegment> {
    // Round 40: strip tatweel up front (see stripTatweel) so a
    // tatweel inside a label ("زبـان:") matches its def, and
    // tatweel inside a value/prose displays as the plain word.
    // Every segment below is derived from this stripped line.
    // Round 42 (batch 2b): the provider bullets metadata lines
    // with "✔ " ("✔ دوبله شده توسط …", "✔ فیلم : …") and sometimes
    // prefixes a line with "." (".دوبله فارسی …") — both are noise
    // that hides the label from the colonless/BARE_SUBTITLE scan,
    // so the whole line glues onto the previous card (and a bare
    // "✔" glues onto the card before a "✔ فیلم:" line). Strip them
    // up front; a "." is only stripped before a letter, so a
    // decimal (".5") is untouched.
    val line = stripTatweel(rawLine)
        .replace(cachedRegex("""^[\u2714\u2713]+\s*"""), "")
        .replace(cachedRegex("""^\.(?=[\p{L}])"""), "")
    // A bare subtitle/dub statement ("زیرنویس چسبیده پارسی") is its
    // own field, not part of the plot (round 16).
    if (BARE_SUBTITLE_REGEX.matches(line)) {
        return listOf(DescriptionSegment(SUBTITLE_DUB_LABEL, line))
    }
    // Round 20: "بازیگران اصلی فصل پنجم: …" (Prison Break) — a cast
    // label with a season number; the label set cannot list every
    // season, so it is recognised by pattern and routed to بازیگران.
    CAST_SEASON_REGEX.find(line.trim())?.let { m ->
        return listOf(DescriptionSegment("بازیگران", m.groupValues[2].trim()))
    }
    // Round 20: "حجم آن 2.48 گیگابایت است" (Road Runner) — a size
    // stated mid-line as prose ("its size is …"): split it out as
    // a حجم segment so the size is not swallowed into the previous
    // field and the sentence before it keeps its own value.
    cachedRegex("""\bحجم\s+آن\b""").find(line)?.let { m ->
        val before = line.substring(0, m.range.first).trim()
        val after = line.substring(m.range.last + 1).trim()
            .trimStart(':', '：', '﹕', '∶', ' ').trim()
        val segments = mutableListOf<DescriptionSegment>()
        if (before.isNotEmpty()) segments += splitDescriptionLine(before)
        if (after.isNotEmpty()) segments += DescriptionSegment("حجم", after)
        return segments
    }
    // Round 21 (G): link-navigation chrome in the "ام کی وی"
    // spelling ("ام کی وی اول از سمت راست: کیفیت 720 دوبله",
    // Good/Bad/Ugly) is dropped exactly like the "لینک اول …"
    // spelling (round 19) — it is navigation, not content. The
    // real کیفیت line exists separately (Goodfellas: "کیفیت:
    // 480---720---1080"; Good/Bad/Ugly: "کیفیت: 720"), so dropping
    // these lines loses no quality information; the container
    // format still comes from the فرمت line or the source-URL
    // fallback. (The old mkvMatch branch used to turn these lines
    // into a فرمت + کیفیت segment, which is how the chrome reached
    // the plot and the کیفیت card.)
    if (LINK_META_REGEX.matches(line.trim())) {
        // Round 42 (batch 2): the censorship note on a link line
        // ("کیفیت 720 دوبله بدون سانسور", "کیفیت سانسور شده
        // 720") is real content about the track — keep it as a
        // note. The rest of the line is navigation chrome, dropped
        // as before.
        val censor = cachedRegex("""بدون سانسور|سانسور شده""").find(line.trim())
        if (censor != null) return listOf(DescriptionSegment(NOTE_LABEL, censor.value))
        return emptyList()
    }
    // A whole parenthetical that is a single "label: value"
    // ("سریال ”دوستان” (مدت زمان: 22 دقیقه)", Friends / Better
    // Call Saul): the parens must not be split across the plot and
    // the field — the prefix stays a null segment, the label parses
    // as its field, parens dropped.
    // Round 20: the prefix is dropped UNCONDITIONALLY when it is a
    // kind word + quoted fragment ("سریال “حول اسبی انسان نما”",
    // BoJack; "سریال “نارکوس”", Narcos; "سریال " آن شب "",
    // The Night Of): the old code kept it as a null segment and a
    // later titleRepeat check dropped it only when the quoted text
    // matched an existing نام field — a plot fragment is never a
    // title, so it landed in ستارگان / مدت زمان instead.
    val parenLabel = cachedRegex("""\(\s*([\p{L} ]+?)\s*[:：﹕∶]\s*([^)]*)\)""").find(line)
    if (parenLabel != null) {
        val labelText = parenLabel.groupValues[1].trim()
        val def = DESCRIPTION_LABEL_DEFS_BY_LENGTH.firstOrNull { def ->
            def.matchWords.joinToString(" ").lowercase() ==
                normalizedLabelText(labelText).lowercase()
        }
        if (def != null) {
            val segments = mutableListOf<DescriptionSegment>()
            val prefix = line.substring(0, parenLabel.range.first).trim()
            val isKindQuotedPrefix = cachedRegex(
                """^(سریال|فیلم|انیمیشن)\s+["“«].*["”»]\s*$"""
            ).matches(prefix)
            if (prefix.isNotEmpty() && !isKindQuotedPrefix) {
                segments += DescriptionSegment(null, prefix)
            }
            segments += DescriptionSegment(def.canonical, parenLabel.groupValues[2].trim())
            val suffix = line.substring(parenLabel.range.last + 1).trim()
            if (suffix.isNotEmpty()) segments += DescriptionSegment(null, suffix)
            return segments
        }
        // Round 42: a parenthetical language marker ("رویال رامبل
        // (به انگلیسی: Royal Rumble)") names the title in that
        // language — the English title is the original title, any
        // other language's title is a name. The prefix before the
        // paren is the Persian title (kept as a null segment, as
        // above).
        val langTitle = cachedRegex("""^به\s+(\S+)$""").find(labelText)
        if (langTitle != null && parenLabel.groupValues[2].trim().isNotEmpty()) {
            val segments = mutableListOf<DescriptionSegment>()
            val prefix = line.substring(0, parenLabel.range.first).trim()
            if (prefix.isNotEmpty()) segments += DescriptionSegment(null, prefix)
            val titleLabel =
                if (langTitle.groupValues[1] == "انگلیسی") "نام اصلی" else "نام"
            segments += DescriptionSegment(titleLabel, parenLabel.groupValues[2].trim())
            val suffix = line.substring(parenLabel.range.last + 1).trim()
            if (suffix.isNotEmpty()) segments += DescriptionSegment(null, suffix)
            return segments
        }
    }
    // A colon-less line-start label with a short value ("محصول
    // آمریکا", Rope): the provider sometimes omits the colon. Only
    // when the line has no colon at all and the value is short, so
    // a plot sentence starting with one of these words never
    // matches. Round 40: the credit labels were missing here — a
    // bare "بازیگران Clarence Avant, Hank Aaron, …" line (The Black
    // Godfather, 2 items in the sample) glued into the previous
    // field instead of becoming its own card.
    // Round 42 (batch 2): "»" is a label separator here too
    // ("زبان »دوبله پارسی + انگلیسی") — the separator group
    // accepts it, or the "»" stays in the value and breaks the
    // subtitle extraction ("»دوبله" is not the kind word "دوبله").
    // The "»" alternative comes first, so a plain space never
    // wins and leaves the "»" behind; a glued word ("زبانانگلیسی")
    // still matches neither (a space or a "»" is required).
    if (':' !in line && '：' !in line) {
        // Round 42 (batch 2b): a bare network line ("پخش از
        // NETFLIX", "پخش از سرویس آمازون پرایم") names the network
        // — it is a شبکه line, not a duration (the "پخش" label
        // alone is a duration, but "پخش از <network>" is not). The
        // colon form ("پخش از شبکه: X") is already a label; only
        // the bare form needs this. A "سرویس " prefix is stripped
        // ("پخش از سرویس آمازون پرایم" -> "آمازون پرایم"). A year
        // remainder ("پخش از 2020") is a date, not a network, and
        // falls through to the old behaviour.
        val networkLine = cachedRegex("""^پخش\s+از\s+(?:سرویس\s+)?(.+)$""").find(line.trim())
        val networkValue = networkLine?.groupValues?.get(1)?.trim().orEmpty()
        if (networkValue.isNotEmpty() && networkValue.first().isLetter()) {
            return listOf(DescriptionSegment("شبکه", networkValue))
        }
        // Slice B: colon-less credit label ("Director Thomas
        // Vinterberg") — only when the value is a clean person
        // list, so prose starting with a credit word stays
        // prose (see COLONLESS_CREDIT_REGEX).
        COLONLESS_CREDIT_REGEX.find(line.trim())?.let { m ->
            val canonical = canonicalLabelForMatch(m.groupValues[1])
            val value = m.groupValues[2].trim()
            if (splitCreditNames(canonical, value) != null) {
                return listOf(DescriptionSegment(canonical, value))
            }
        }
        val colonless = cachedRegex(
            """^(نویسنده، تهیه کننده و کارگردانی|تعداد قسمت های دوبله فارسی|تعداد قسمت های دوبله پارسی|فیلمبرداری و تصویر برداری|میانگین مدت زمان هر قسمت|اسامی بازیگران به فارسی|تعداد قسمت های سریال|خلاصه داستان انیمیشن|عنوان های دیگر سریال|نام پارسی مینی سریال|تعداد قسمت های ترکی|مدت زمان نمایش فیلم|اطلاعات بیشتر سریال|نام اصلی مینی سریال|گویندگان دوبله دوم|شبکه های پخش کننده|شبکه پخش دوبله|شبکه پخش کننده|شبکه پخش|عوامل ساخت و تولید|متوسط زمان هر قسمت|بازیگران به فارسی|بازیگران به پارسی|موسیقی و آهنگسازی|نام پارسی انیمیشن|نام انگلیسی سریال|سایر عناوین سریال|تاریخ دقیق اکران|بازیگران انیمیشن|تعداد قسمت دوبله|عنوان اصلی برنامه|عنوان پارسی برنامه|عنوان فارسی برنامه|نام اصلی برنامه|عنوان اصلی|عنوان برنامه|نام پارسی برنامه|نام پارسی کارتون|نام دیگر انیمیشن|شرکت تولید کننده|محصولی از کمپانی|محصول مشترک کشور|سایر عناوین فیلم|سایر عماوین فیلم|اثری از کارگردان|اثری از سازندگان|کانال پخش کننده|نام دیگر مسابقه|نام دیگر برنامه|بودجه برای ساخت|نام پارسی سریال|نام فارسی سریال|مدت زمان سریال|سال های انتشار|بازیگران مهمان|سازندگان سریال|استودیو سازنده|نام فارسی فیلم|شرکت ناشر فیلم|محصولی از کشور|درباره مسابقات|دیگر نام سریال|دوبله شده توسط|دوبله شده در|دوبله شده توسز|دوبله اول توسط|دوبله دوم توسط|دوبله توسط|دوبله|مدت زمان نمایش|نام مینی سریال|نام اصلی سریال|مدت زمان فیلم|امتیاز مسابقه|بازیگران فیلم|بازیگران اصلی|سازندگان فیلم|نقش های کوتاه|سایر بازیگران|خالق اثر اصلی|تعداد قسمت ها|نام پاسی فیلم|رزولوشن تصویر|امتیاز مجموعه|زیرنویس پارسی|زیرنویس|درباره برنامه|درباره کارتون|جوایز کسب‌شده|نام اسپانیایی|نام ترکی سریال|عنوان انگلیسی|لیست بازیگران|قوانین مسابقه|دستیار دوبلاژ|پخش از شبکه ی|پخش از شبکه|تهیه و پخش از|اطلاعات بیشتر|اطلاعات سریال|نام اصلی فیلم|فرمت ویدئویی|فرمت انیمیشن|زمان هر قسمت|مدت زمان پخش|زمان انیمیشن|تاریخ انتشار|امتیاز مستند|امتیاز فیلم|امتیاز سریال|امتیاز انیمه|امتیاز IMDb|امتیاز imdb|امتیاز IMDB|عوامل دوبلاژ|عوامل دوبله|نقش های اصلی|سال شروع پخش|داستان سریال|ژانر انیمیشن|محصول کمپانی|خلاصه برنامه|خلاصه مسابقه|عنوان کره ای|به کارگردانی|فروش در گیشه|اطلاعات فیلم|زبان کارتون|مدت هر قسمت|مدت انیمیشن|تاریخ تولید|اولین اکران|وضعیت سریال|وضعیت مستند|نام ستارگان|توزیع کننده|مدیر دوبلاژ|داستان فیلم|کیفیت ویدئو|کیفیت ویدیو|کیفیت تصویر|شرکت سازنده|محصول مشترک|محصول سرویس|محصول کانال|خلاصه مستند|خلاصصه فیلم|نام تایلندی|عنوان فارسی|عنوان پارسی|عنوان سریال|حجم هر قسمت دوبله|حجم هر قسمت|حجم هر پارت|نام انیمیشن|محصول سال|محصول کشور|فرمت ویدئو|فرمت تصویر|زمان سریال|سال انتشار|امتیاز فیم|تهیه کننده|تعداد پارت|روزهای پخش|محصول شبکه|ژانر سریال|ژانر موضوع|زبان سریال|نام مجموعه|نام کارتون|نام پپارسی|کیفیت فیلم|کیفیت|خلاصه فیلن|سایرعناوین|عنوان بومی|فروش جهانی|بودجه ساخت|مشاور هنری|حجم کارتون|زبان فیلم|فرمت فیلم|فرمت فایل|سال تولید|سال اکران|تاریخ پخش|اولین پخش|صداپیشگان|نویسندگان|نقش کوتاه|شامل زبان|نام مستند|نام لاتین|نام ژاپنی|باکس آفیس|حجم ویدئو|نام های انگلیسی|نام های فارسی|نام پارسی|نام فارسی|نام سریال|نام انیمه|مدت زمان|مدت فیلم|زمان پخش|کارگردان|ستاره ها|بازیگران|گویندگان|هنرمندان|نقش اصلی|نقش مکمل|شروع پخش|نام عربی|نام جینی|نام پاسی|نام اصلي|نوع فیلم|نام چینی|صداگذاری|صداپرداز|حجم فیلم|حجم فایل|نلم فیلم|نام اصلی|نام فیلم|نام دیگر|مدت پخش|امتنیاز|رده سنی|ستارگان|نویسنده|تدوینگر|قسمت ها|روز پخش|نام فلم|روز پحش|از شبکه|نام اثر|امتیار|امتیاز|سازنده|هانگول|موسیقی|ژانرها|کیفیتت|عناوین|محصول|وضعیت|تدوین|مترجم|ترجمه|کانال|تولید|کشور|زبان|ژانر|فرمت|شبکه|کفیت|راوی|منبع|حجم)(?:\s*»\s*|\s+)(.{1,50})$"""
        ).find(line.trim())
        if (colonless != null) {
            return listOf(
                DescriptionSegment(
                    canonicalDescriptionLabel(colonless.groupValues[1]),
                    colonless.groupValues[2].trim()
                )
            )
        }
        // Round 42 (batch 2b): a numeric label glued to its value
        // ("سال انتشار1991", "مدت زمان130 دقیقه") — the digit
        // boundary is the separator. Only the numeric labels above
        // split this way.
        NUMERIC_COLONLESS_REGEX.find(line.trim())?.let { m ->
            return listOf(
                DescriptionSegment(
                    canonicalDescriptionLabel(m.groupValues[1]),
                    m.groupValues[2].trim()
                )
            )
        }
    }
    // An awards-category heading ("بهترین موسیقی متن:", "بهترین
    // فیلم خارجی زبان:", Golden Globes / Oscars listings) is not a
    // metadata label: the label inside it (موسیقی متن, زبان) would
    // swallow the whole category list into the wrong card. It is a
    // null segment; the parser routes it to the جوایز field.
    if (line.startsWith("بهترین") && ':' in line) {
        return listOf(DescriptionSegment(null, line))
    }
    COLONLESS_LABEL_REGEX.find(line)?.let { m ->
        return listOf(
            DescriptionSegment(canonicalLabelForMatch(m.groupValues[1]), m.groupValues[2].trim())
        )
    }
    trailingLabelOf(line)?.let { (label, value) ->
        return listOf(DescriptionSegment(label, value))
    }
    val matches = mutableListOf<Triple<Int, Int, String>>()
    // Round 40: a "»" separator only counts at a segment boundary.
    // A "»" right after a prose word is the closing Persian quote
    // ("…بهترین نقطه کشور»، زندگی‌شان…", Lost & Found in Cleveland;
    // 2 such lines in the 3,600-item sample, 0 legit "»" labels
    // preceded by Persian prose), not a label — splitting there
    // ate the word before the quote and cut the sentence. A "»"
    // label is kept when the text since the line start (or the
    // previous kept label) has no Persian-script letters ("سال
    // انتشار »2020", "زبان »انگلیسی" — the round-20 shapes), or
    // when it follows a field label whose value is short (a second
    // label after a Persian title value: "نام پارسی: X زبان
    // »انگلیسی"). After a plot/about label the gap is prose, never
    // a value, so a "»" there is always a quote.
    var prevMatchEnd = 0
    var prevMatchLabel: String? = null
    DESCRIPTION_LABEL_REGEX.findAll(line).forEach { m ->
        val canonical = canonicalLabelForMatch(m.groupValues[1])
        // Round 40: a label match immediately after a نام label's
        // separator ("نام پارسی سریال : روز مسابقه: از درون باشگاه
        // بارسلونا", Matchday — the Persian title IS "روز مسابقه:
        // از درون باشگاه بارسلونا") is part of the نام value, not a
        // new field: titles legitimately contain "word:" patterns,
        // and the نام segment would otherwise be skipped as empty
        // while its head is lost and the tail lands under the wrong
        // label. Only the immediately-following match (blank gap)
        // merges — a real second label has a value between the two
        // ("نام اصلی: X امتیاز فیلم: 8.0" still splits).
        if (prevMatchLabel != null && prevMatchLabel.startsWith("نام") &&
            line.substring(prevMatchEnd, m.range.first).isBlank()
        ) return@forEach
        if (m.value.last() == '»') {
            val gap = line.substring(prevMatchEnd, m.range.first)
            val gapHasPersian = gap.any {
                it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' ||
                    it in '\uFE70'..'\uFEFF'
            }
            val prevIsProseLabel = prevMatchLabel != null &&
                (prevMatchLabel in PLOT_LABELS || prevMatchLabel in ABOUT_LABELS)
            val gapIsShortFieldValue = prevMatchLabel != null && !prevIsProseLabel &&
                gap.trim().length <= 60
            if (gapHasPersian && !gapIsShortFieldValue) return@forEach
        }
        // Round 45: a label match deep inside prose is not a field
        // boundary. The درباره essay is ONE long line with internal
        // headings ("…شیمی میان بازیگران: حضور…؛ نکات مهم و کلیدی
        // فیلم: پیام اجتماعی: …؛ تغییر نام: جالب است بدانید نام
        // فیلم ابتدا…", How to Make a Killing) — splitting at every
        // label shredded it into a 2,635-char بازیگران card, a فیلم
        // card of prose and a نام card of trivia, and the same shape
        // glued Wikipedia about-essays onto بازیگران in 91 corpus
        // items. Census (13,014 items): structured multi-label lines
        // are short (lines with >=3 labels max 93 chars) and a
        // plot/about label is never followed by a credit label on
        // the same line, while prose gaps carry sentence
        // terminators. So a match whose gap since the previous
        // label (or the line start) is long prose — over 90 chars
        // with a sentence terminator or sentence markers — is
        // skipped, and every later match in the line is skipped
        // with it (its gap only grows). The line stays one segment
        // and routes to درباره/خلاصه as prose. A long cast list
        // (commas, no terminators, no sentence markers) still
        // splits at the next label.
        // Round 45: a label inside parentheses is an annotation in
        // prose ("جومونگ (به کره‌ای: 주몽)(با نام اصلی: کتابچه سه
        // امپراطوری) سریال تلویزیونی تاریخی است که…", Jumong) — the
        // نام اصلی segment swallowed the rest of the sentence as a
        // 613-char name card and truncated the plot at "با". A
        // whole-parenthetical label line is handled earlier; a
        // label with an unclosed "(" before it on the line is not
        // a field boundary.
        val beforeMatch = line.substring(0, m.range.first)
        if (beforeMatch.lastIndexOf('(') > beforeMatch.lastIndexOf(')')) {
            return@forEach
        }
        val proseGap = line.substring(prevMatchEnd, m.range.first)
        if (proseGap.length > 90 &&
            (cachedRegex("""[؛.!؟?。]\s""").containsMatchIn(proseGap) ||
                looksLikeSentence(proseGap))
        ) return@forEach
        matches += Triple(m.range.first, m.range.last + 1, canonical)
        prevMatchEnd = m.range.last + 1
        prevMatchLabel = canonical
    }
    BARE_QUALITY_REGEX.findAll(line).forEach { m ->
        // Round 45: same prose guard as the label matches above — a
        // "کیفیت 720" mention deep inside an essay line is prose,
        // not a quality field boundary.
        val before = line.substring(0, m.range.first)
        val inProse = before.length > 90 &&
            (cachedRegex("""[؛.!؟?。]\s""").containsMatchIn(before) ||
                looksLikeSentence(before))
        if (!inProse &&
            matches.none { (start, end, _) -> m.range.first in start until end }
        ) {
            matches += Triple(m.range.first, m.range.last + 1, QUALITY_LABEL)
        }
    }
    matches.sortBy { it.first }
    // A label match at the very end of a line whose prefix is prose
    // ("جایزه اسکار بهترین قطعه موسیقی در فیلم", Coco) is not a
    // label at all: trailingLabelOf already rejected it, and the
    // findAll path must not resurrect it as an empty فیلم segment
    // that would swallow the next line. A structured prefix (it
    // contains a label, e.g. "نام: X امتیاز فیلم:") is kept.
    val last = matches.lastOrNull()
    if (last != null) {
        val lineTail = line.substring(last.second).trim().trim(':', '：', '﹕', '∶', ' ').trim()
        val prevEnd = matches.dropLast(1).lastOrNull()?.second ?: 0
        val prefixBefore = line.substring(prevEnd, last.first).trim()
            .trimEnd(':', '：', '﹕', '∶').trim()
        if (lineTail.isEmpty() && prefixBefore.isNotEmpty() &&
            !DESCRIPTION_LABEL_REGEX.containsMatchIn(prefixBefore) &&
            isProsePrefix(prefixBefore)
        ) {
            matches.removeAt(matches.size - 1)
        }
    }
    if (matches.isEmpty()) return listOf(DescriptionSegment(null, line))
    val segments = mutableListOf<DescriptionSegment>()
    if (matches[0].first > 0) {
        var prefix = line.substring(0, matches[0].first).trim()
        // "دو کیفیت 480 و 720 …": a quantifier word in front of a
        // label is the start of the note line, not a value — drop it
        // (the count is implicit in the کیفیت pills).
        prefix = prefix.replace(cachedRegex("""^(دو|سه|چهار|یک|1|2|3|4)\s*$"""), "").trim()
        // Round 42 (P12): a bare year (with an optional "سال") in
        // front of a label ("سال2017 زبان کارتون: انگلیسی", Lego
        // Batman) is the year value, not part of the next field —
        // it used to glue onto the previous card ("سال2017 زبان
        // کارتون: انگلیسی" inside [سال انتشار]).
        val yearPrefix = cachedRegex("""^(?:سال\s*)?((?:19|20)\d{2})$""").find(prefix)
        if (yearPrefix != null) {
            segments += DescriptionSegment("سال انتشار", yearPrefix.groupValues[1])
        } else {
            // Round 43: a quality prefix ("480-- کیفیت »", or a
            // bare "480--" in front of a کیفیت label whose own
            // value is empty) is a کیفیت value, not a null prefix
            // to glue onto the previous card — the old code glued
            // it onto امتیاز, where the rating truncation deleted
            // it (Dolls 2019 lost its 480 this way), or onto نام
            // (where "480--" survived in the title).
            val qualityPrefix =
                cachedRegex("""^((?:[0-9۰-۹٠-٩]{3,4}p?[-\s]*){1,3})\s*کیفیت\s*[»:]?\s*$""")
                    .find(prefix)
                    ?: if (matches[0].third == QUALITY_LABEL) {
                        cachedRegex("""^((?:[0-9۰-۹٠-٩]{3,4}p?[-\s]*){1,3})$""").find(prefix)
                    } else null
            if (qualityPrefix != null) {
                segments += DescriptionSegment(
                    QUALITY_LABEL, qualityPrefix.groupValues[1].trim()
                )
            } else if (prefix.isNotEmpty()) {
                segments += DescriptionSegment(null, prefix)
            }
        }
    }
    matches.forEachIndexed { index, (start, end, label) ->
        val segmentEnd = if (index + 1 < matches.size) matches[index + 1].first else line.length
        segments += DescriptionSegment(label, line.substring(end, segmentEnd).trim())
    }
    return segments.filter { it.label != null || it.text.isNotEmpty() }
}

/**
 * Round 65 (item 4) — memoised description parse. The parse used
 * to run from scratch inside the details screen's first
 * composition on every open (tap a card, Back, tap it again:
 * full re-parse each time, on the main thread, inside the enter
 * transition). Results are pure functions of the description
 * text, so cache them by text (bounded, access-ordered) and let
 * the card-tap path prewarm the entry off the main thread
 * ([prewarmDescriptionParse], called from
 * StorageUtils.saveMovieToFile / saveSeriesToFile — the funnel
 * every card tap goes through before navigating). The cached
 * value is exactly what [parseDescriptionSections] returns;
 * rendering is unchanged.
 */
/**
 * Round 96 — normalised key for duplicate-name detection: digit
 * script, Arabic/Persian letter forms, ZWNJ, case and punctuation
 * are not content, and neither is a bare year token — "Berserk
 * 1997" and "Berserk ۲۰۱۶" (نام اصلی vs نام دیگر) are the same
 * name differing only in year digits. A value that is only a year
 * keys to "" and never dedupes.
 */
private fun normalizedNameKey(value: String): String =
    asciiDigits(value).lowercase()
        .replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        .replace('\u0629', '\u0647')
        .replace(cachedRegex("""[^\p{L}\p{N}]+"""), " ")
        .split(' ')
        .filter { it.isNotEmpty() && !cachedRegex("""(?:19|20)\d{2}""").matches(it) }
        .joinToString(" ")

/** Name-label families that must show as ONE card (round 96). */
private val PERSIAN_NAME_LABELS = listOf(
    "نام پارسی سریال", "نام پارسی", "نام فارسی", "نام پارسی فیلم"
)
private val ORIGINAL_NAME_LABELS = listOf(
    "نام اصلی سریال", "نام اصلی", "نام اصلی فیلم"
)

/**
 * Round 129 — candidate titles for the exact IMDb match (see
 * Imdb.kt): the description's «نام اصلی» original title first
 * (its «، »-joined alternatives split back apart), the
 * catalogue title last. The Persian title is never a
 * candidate. Call off the main thread (description parse).
 */
internal fun imdbTitleCandidates(
    description: String,
    catalogueTitle: String
): List<String> {
    val originals = parseDescriptionSectionsCached(description).fields
        .filter { it.label in ORIGINAL_NAME_LABELS }
        .flatMap { field ->
            // Split only on the Persian comma the collapse
            // joins alternatives with — a Latin comma can be
            // part of the title itself («The Good, the Bad…»).
            field.value.split('،')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    return (originals + catalogueTitle.trim())
        .filter { it.isNotEmpty() }
        .distinct()
}

/**
 * Round 96 — duplicate name fields collapse to one card. The
 * provider regularly writes both نام پارسی and نام پارسی سریال
 * (same value, or two spellings/alternatives), and likewise the
 * نام اصلی family: one card survives, under the most specific
 * label present, holding each distinct value once (normalised
 * duplicates — including year-only differences — keep the first;
 * a value that only repeats another with a short subtitle keeps
 * the longer, a polluted long form keeps the clean short one;
 * genuinely different alternatives join with "، " so nothing is
 * lost). A generic نام card (نام دیگر and friends) that repeats
 * a family card's value — again ignoring year digits — drops.
 */
private fun collapseDuplicateNameFields(fields: MutableList<DescriptionField>) {
    for (family in listOf(PERSIAN_NAME_LABELS, ORIGINAL_NAME_LABELS)) {
        val members = fields.filter { it.label in family }
        if (members.size < 2) continue
        val label = members.first().label // keep provider's first label
        val distinct = mutableListOf<String>()
        for (member in members) {
            for (part in member.value.split(cachedRegex("""[،,]"""))
                .map { it.trim() }.filter { it.isNotEmpty() }) {
                val key = normalizedNameKey(part)
                val dupIdx = distinct.indexOfFirst { existing ->
                    val existingKey = normalizedNameKey(existing)
                    key.isNotEmpty() && existingKey.isNotEmpty() &&
                        (key == existingKey ||
                            key.startsWith("$existingKey ") ||
                            existingKey.startsWith("$key "))
                }
                if (dupIdx < 0) {
                    distinct += part
                } else {
                    // Same name, one form carrying more: keep the
                    // longer unless it is far longer (pollution
                    // that survived cleaning), then the clean one.
                    val existing = distinct[dupIdx]
                    val (shorter, longer) =
                        if (existing.length <= part.length) existing to part
                        else part to existing
                    distinct[dupIdx] =
                        if (longer.length > shorter.length * 2 + 10) shorter else longer
                }
            }
        }
        val firstIdx = fields.indexOfFirst { it.label in family }
        fields.removeAll { it.label in family }
        fields.add(
            firstIdx.coerceAtMost(fields.size),
            DescriptionField(label, distinct.joinToString("، "))
        )
    }
    // Cross-label repeats: keep the family card over a generic
    // نام card, otherwise the first card; drop the repeat.
    fun rank(label: String): Int = when {
        label in PERSIAN_NAME_LABELS || label in ORIGINAL_NAME_LABELS -> 2
        label.startsWith("نام") -> 1
        else -> 0
    }
    val seen = mutableMapOf<String, Int>()
    val dropIdx = mutableListOf<Int>()
    fields.forEachIndexed { i, field ->
        if (rank(field.label) == 0) return@forEachIndexed
        val keys = (listOf(field.value) +
            field.value.split(cachedRegex("""[،,]""")))
            .map { normalizedNameKey(it) }.filter { it.isNotEmpty() }.toSet()
        // Only a whole-value repeat drops the card; a part key is
        // a target for a later generic card that repeats just that
        // alternative, never a reason to drop this card's rest.
        val clash = seen[normalizedNameKey(field.value)]
        if (clash == null) {
            keys.forEach { seen[it] = i }
        } else if (rank(field.label) > rank(fields[clash].label)) {
            dropIdx += clash
            keys.forEach { seen[it] = i }
        } else {
            dropIdx += i
        }
    }
    dropIdx.distinct().sortedDescending().forEach { fields.removeAt(it) }
}

private val parsedDescriptionCache =
    object : LinkedHashMap<String, ParsedDescription>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ParsedDescription>?
        ): Boolean = size > 24
    }

internal fun parseDescriptionSectionsCached(description: String): ParsedDescription {
    synchronized(parsedDescriptionCache) {
        parsedDescriptionCache[description]?.let { return it }
    }
    val parsed = parseDescriptionSections(description)
    synchronized(parsedDescriptionCache) {
        parsedDescriptionCache[description] = parsed
    }
    return parsed
}

private val descriptionPrewarmExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "namaplay-description-parse").apply { isDaemon = true }
    }

/** Parse [description] into the cache off the main thread, so the
 * details screen's first frame finds it ready. No-op when cached. */
internal fun prewarmDescriptionParse(description: String) {
    if (description.isBlank()) return
    synchronized(parsedDescriptionCache) {
        if (parsedDescriptionCache.containsKey(description)) return
    }
    descriptionPrewarmExecutor.execute {
        parseDescriptionSectionsCached(description)
        parseDescriptionQualitySizesCached(description)
    }
}

/** Split a provider description into labelled fields + plot text.
 *
 * Round 18: every block of text the provider wrote must land in its
 * own card — nothing is silently swallowed into the wrong card or
 * into the plot, and nothing is deleted (the one exception is a bare
 * "لینک IMDb" fragment, which carries no URL and no information).
 * Unlabelled segments are classified, not blindly appended:
 * ranking badges and awards become رتبه/جوایز fields, search hints
 * and نکته lines become یادداشت fields, "نسخه دوبله پارسی …" becomes
 * a subtitle part and the name list that follows it becomes
 * عوامل دوبلاژ, a bare Latin title line sets the film context for a
 * concatenated multi-film description, and long prose after the
 * plot has ended becomes درباره text. */
internal fun parseDescriptionSections(description: String): ParsedDescription {
    // Raw provider mojibake (Inception): "????" prefixes on award
    // lines and "medal-512" before افتخارات: are failed-emoji /
    // encoding noise — strip them before parsing so the awards
    // start-check sees "برنده…" and the label sees "افتخارات:".
    // Round 20: normalise Arabic-Indic digits (U+0660–U+0669) to
    // Persian digits (U+06F0–U+06F9) at parse entry (Gran Torino's
    // screenshot showed "٢٠٠٨" for a سال تولید the live raw now
    // spells "۲۰۰۸" — either the provider text changed since the
    // screenshot or an app path emitted Arabic-Indic; normalising
    // here covers both, and display still localises per locale).
    // Round 40: strip tatweel (U+0640) at parse entry too — a
    // tatweel inside a label hides it from the label regex, and
    // tatweel inside plot prose (11/3,600 fresh-sample items)
    // displays as the plain word once stripped.
    // Round 42: the provider writes quality/size lists with U+2212
    // MINUS SIGN ("۷۲۰−−−۱۰۸۰", Seance) as well as the ASCII hyphen —
    // normalise it at parse entry so the dash-split tokenisers in
    // this file and in DescriptionSizes see one separator.
    val description = description
        .replace("????", "")
        .replace("\u0640", "")
        .replace("\u2212", "-")
        // Round 42 (batch 2): the provider writes a doubled
        // separator before the colon ("امتیاز فیلم؛: 5.9/10") —
        // collapse it, or the label regex never sees the label and
        // the whole line glues onto the previous card.
        .replace("؛:", ":")
        .replace(cachedRegex("""medal-\d+""", RegexOption.IGNORE_CASE), "")
        .map { ch ->
            if (ch in '٠'..'٩') '۰' + (ch - '٠') else ch
        }.joinToString("")
    // Flatten to one segment stream first: blank and separator-only
    // lines carry nothing, so the "value on the next line" case below
    // only ever looks at the next real segment.
    val segments = description.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !SEPARATOR_LINE_REGEX.matches(it) }
        .flatMap { splitDescriptionLine(it) }
        .toMutableList()
    val fields = mutableListOf<DescriptionField>()
    val plotLines = mutableListOf<String>()
    val plotHeadLines = mutableListOf<String>()
    val aboutLines = mutableListOf<String>()
    var inPlot = false
    var expectDubCast = false
    var currentFilm: String? = null
    // Distinct film titles the description actually names (§7-24):
    // a "(film)" attribution is only meaningful when the description
    // concatenates more than one film — on a single-film item it is
    // noise ("(شکار)", "(زیبایی آمریکایی)").
    val seenFilms = mutableSetOf<String>()
    var pendingLabel: String? = null
    var pendingLabelValue: String? = null
    // Round 21 (F): the null segment right after a درباره label is
    // about-text, even when awards clauses were just extracted from
    // it — its remainder must not fall through to the plot.
    var aboutLabelPending = false
    var lastWasBlockBoundary = false
    var index = 0

    fun addField(label: String, value: String, film: String? = null) =
        mergeDescriptionField(
            fields, label, value,
            // Attribution only once a second distinct film has been
            // named: a merge while only one film is known carries no
            // "(film)" suffix.
            if (film != null && seenFilms.size > 1) film else null
        )
    // Round 20: a descriptor+digits join in a note ("BluRay720",
    // Clockwork Orange) splits at the boundary — the note reads as
    // a descriptor and a quality, not one glued word.
    fun addNote(value: String) {
        val cleaned = value
            .replace(cachedRegex("""(?i)(bluray|brrip|web-?dl|dvdrip|hdrip|fullhd)([0-9]{3,4})"""), "$1 $2")
            .replace(cachedRegex("""([0-9]{3,4})(bluray|brrip|web-?dl|dvdrip|hdrip|fullhd)""", RegexOption.IGNORE_CASE), "$1 $2")
        mergeDescriptionField(fields, NOTE_LABEL, cleaned)
    }
    /** A search hint for a term an earlier note already covers
     * ("برای تماشای … سرچ کنید X" + "برای فصل دوم … سرچ کنید X",
     * Haunting of Hill House) is the same hint twice — keep one, in
     * یادداشت. */
    fun addHintNote(value: String) {
        val term = searchHintTerm(value)
        if (term != null && fields.any { field ->
                field.label == NOTE_LABEL && searchHintTerm(field.value) == term
            }
        ) return
        // A hint already present verbatim inside a رتبه value (the
        // old no-تماشای shape landed there) is the same hint — the
        // رتبه copy is dropped with the hint, not kept twice.
        val rankIdx = fields.indexOfFirst { it.label == RANKING_LABEL }
        if (rankIdx >= 0 && term != null &&
            searchHintTerm(fields[rankIdx].value) == term
        ) {
            fields[rankIdx] = fields[rankIdx].copy(
                value = fields[rankIdx].value.replace(
                    cachedRegex("""\s*برای\s+(?:تماشای\s+)?.*(سرچ|جستجو)\s*کنید\b.*$"""), ""
                ).trim()
            )
            if (fields[rankIdx].value.isBlank()) fields.removeAt(rankIdx)
        }
        addNote(withSearchHintColon(value))
    }
    fun addSubtitlePart(part: String) = addSubtitleParts(fields, part)

    fun extractRankingClause(text: String): Pair<String, String>? {
        // Word rank ("رتبه ی اول در بین 250 فیلم برتر", Shawshank).
        RANK_WORD_REGEX.find(text)?.let { wordMatch ->
            val rank = RANK_WORDS[wordMatch.groupValues[1]] ?: return@let
            val clause = RANKING_CLAUSE_REGEX.find(text, wordMatch.range.first)
            val total = clause?.groupValues?.get(1).orEmpty()
            val kind = clause?.groupValues?.get(2).orEmpty()
            val middle = clause?.groupValues?.get(3).orEmpty()
            if (total.isBlank()) return@let
            val end = clause!!.range.last + 1
            val value = "رتبه $rank از ${asciiDigits(total)}${if (kind.isNotBlank()) " $kind" else ""} برتر${if (middle.isNotBlank()) " $middle" else ""}"
            val remainder = (text.substring(0, wordMatch.range.first) + " " + text.substring(end))
                .replace(cachedRegex("\\s+"), " ").trim()
            return value to remainder
        }
        // Cardinal word rank ("جزو 250 فیلم برتر با رتبه پانزده",
        // Spider-Verse): the clause regex needs digits for its rank
        // group, so the total comes from the clause match and the
        // rank from the word match right after it.
        RANK_CARDINAL_REGEX.find(text)?.let { cardMatch ->
            val rank = parsePersianCardinalWord(cardMatch.groupValues[1]) ?: return@let
            val clause = RANKING_CLAUSE_REGEX.find(text) ?: return@let
            val total = clause.groupValues[1]
            val kind = clause.groupValues[2]
            val middle = clause.groupValues[3]
            if (total.isBlank()) return@let
            if (cardMatch.range.first > clause.range.last + 1 + 12) return@let
            val end = cardMatch.range.last + 1
            val value = "رتبه $rank از ${asciiDigits(total)}${if (kind.isNotBlank()) " $kind" else ""} برتر${if (middle.isNotBlank()) " $middle" else ""}"
            val remainder = (text.substring(0, clause.range.first) + " " + text.substring(end))
                .replace(cachedRegex("\\s+"), " ").trim()
            return value to remainder
        }
        // Bare rank, no جزء-prefix ("رتبه 131 از 250 سریال برتر",
        // Monster).
        RANKING_BARE_REGEX.find(text)?.let { bare ->
            val rank = bare.groupValues[1]
            val total = bare.groupValues[2]
            val kind = bare.groupValues[3]
            val value = "رتبه ${asciiDigits(rank)} از ${asciiDigits(total)}${if (kind.isNotBlank()) " $kind" else ""} برتر"
            val remainder = (text.substring(0, bare.range.first) + " " + text.substring(bare.range.last + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
            return value to remainder
        }
        // Round 20: rank written as prose ("در رده ۱۹۷ بایستد",
        // Endeavour) — a rank number with no 250 total. The value
        // is just the rank; the rest of the sentence stays put.
        // Round 21: the same shape with a word rank — ordinal or
        // cardinal word. Round 40: round 21's example ("در رده
        // سوم", FIFA World Cup 1998) was a MISREAD — "در رده سوم
        // این گروه" is a sports-table position, not a rank — so
        // both prose branches veto a group/table context
        // (isTablePosition) before extracting.
        RANK_PROSE_WORD_REGEX.find(text)?.let { proseWord ->
            if (isTablePosition(text, proseWord.range.last + 1)) return@let
            val rank = parsePersianCardinalWord(proseWord.groupValues[1])
                ?: RANK_WORDS[proseWord.groupValues[1]] ?: return@let
            val value = "رتبه $rank"
            val remainder = (text.substring(0, proseWord.range.first) + " " + text.substring(proseWord.range.last + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
            return value to remainder
        }
        RANK_PROSE_REGEX.find(text)?.let { prose ->
            if (isTablePosition(text, prose.range.last + 1)) return@let
            val rank = prose.groupValues[1]
            val value = "رتبه ${asciiDigits(rank)}"
            val remainder = (text.substring(0, prose.range.first) + " " + text.substring(prose.range.last + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
            return value to remainder
        }
        val match = RANKING_CLAUSE_REGEX.find(text) ?: return null
        val total = match.groupValues[1]
        val kind = match.groupValues[2].takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        val middle = match.groupValues[3].takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        val rank = match.groupValues[4]
        if (total.isBlank()) return null
        // Rank FIRST ("رتبه 134 از 250 فیلم برتر"): the old
        // "$rank از $total … برتر" put the number last, and bidi
        // rendering under the RTL card showed it at the end.
        val value = if (rank.isNotBlank()) "رتبه ${asciiDigits(rank)} از ${asciiDigits(total)}$kind برتر$middle"
        else "${asciiDigits(total)}$kind برتر$middle"
        val remainder = (text.substring(0, match.range.first) + " " + text.substring(match.range.last + 1))
            .replace(cachedRegex("\\s+"), " ").trim()
        return value to remainder
    }

    fun extractAwardsClause(text: String): Pair<String, String>? {
        var startMatch = cachedRegex("""(?:برنده|نامزد|کاندیدای|کاندید|جایزه)""").find(text) ?: return null
        // Round 42: "دریافت <award>" is an awards clause start too
        // ("یک بار دریافت اسکار ، 35 بار برنده جایزه", In the
        // Shadow of the Cypress) — the start list above found only
        // the wins clause, so the nomination's quantifier ("یک بار")
        // was orphaned in the plot. Only when the award name
        // follows immediately (a bare "دریافت کرد" in plot prose
        // never matches) and the دریافت-clause belongs to the same
        // passage: either it carries a leading quantifier ("یک بار
        // دریافت اسکار") or nothing precedes it at all. A stray
        // word before it ("امزد دریافت اسکار …", Bicycle Thieves —
        // a typo'd نامزد) is left where it is instead of being
        // orphaned. The gap to the keyword must be short and hold
        // no sentence terminator.
        cachedRegex("""دریافت\s+(?:جایزه\s+)?${KNOWN_AWARD_NAMES.pattern}""")
            .findAll(text)
            .filter { it.range.first < startMatch.range.first }
            .lastOrNull()
            ?.let { receive ->
                val gap = text.substring(receive.range.last + 1, startMatch.range.first)
                val receiveBefore = text.substring(0, receive.range.first)
                val hasQuantifier = AWARD_QUANTIFIER_REGEX.containsMatchIn(receiveBefore)
                val nothingBefore = receiveBefore.trim().trim('،', ',', '؛', ';', '.', ' ').isEmpty()
                if (gap.length <= 40 && !cachedRegex("""[.!?。؛]""").containsMatchIn(gap) &&
                    (hasQuantifier || nothingBefore)
                ) {
                    startMatch = receive
                }
            }
        // A leading "<number> بار" quantifier ("بیست و شش بار
        // برنده جایزه…", Seven/Casino) belongs to the clause — the
        // old code started at برنده and the quantifier was
        // re-appended at the end ("… سه بار ."). Round 20: a DIGIT
        // quantifier ("19 بار برنده جایزه …", Community) counts the
        // same way — the old word-only quantifier left the "19" to
        // be relocated to the end of the clause. Round 42: the
        // quantifier is a NUMBER only (see AWARD_QUANTIFIER_REGEX)
        // — the old pattern swallowed any 4 Persian words before
        // "بار" ("دریافت اسکار ،" in the Cypress line).
        var start = startMatch.range.first
        val before = text.substring(0, start)
        val quantifier = AWARD_QUANTIFIER_REGEX.find(before)
        if (quantifier != null && quantifier.groupValues[1].isNotBlank()) {
            start = quantifier.range.first
        }
        // A clause starting with a bare "جایزه" only counts when
        // another جایزه follows ("جایزه اسکار بهترین قطعه موسیقی …
        // جایزه اسکار بهترین فیلم انیمیشن", Coco) — a plot sentence
        // that merely mentions one award ("جایزه اسکار را برد") is
        // not an awards passage.
        if (startMatch.value == "جایزه") {
            val second = cachedRegex("""جایزه""").find(text, start + "جایزه".length)
                ?: return null
            if (second.range.first - start > 120) return null
        }
        var end = text.length
        // Sentence end: the first period (or "؛", which the provider
        // uses the same way) that is NOT followed (after
        // spaces/dots) by another برنده/نامزد — "برنده 1 جایزه اسکار..
        // برنده 65 جایزه ..." is one awards passage, not two. A
        // passage with no terminator (Rope's درباره block) must
        // still stop — see the boundary list below.
        var periodIndex = start
        while (true) {
            val period = cachedRegex("""[.!?。؛]""").find(text, periodIndex)?.range?.first ?: break
            val after = text.substring(period + 1).trimStart('.', '。', ' ', '،', '؛')
            if (after.startsWith("برنده") || after.startsWith("نامزد") ||
                after.startsWith("کاندیدای") || after.startsWith("کاندید")
            ) {
                periodIndex = period + 1
                continue
            }
            end = period
            break
        }
        val boundary = listOfNotNull(
            RANKING_CLAUSE_REGEX.find(text, start)?.range?.first,
            RANKING_BARE_REGEX.find(text, start)?.range?.first,
            DUB_VERSION_REGEX.find(text, start)?.range?.first,
            cachedRegex("""عوامل دوبلاژ\s*[:：]""").find(text, start)?.range?.first,
            cachedRegex("""مترجم\s*[:：]""").find(text, start)?.range?.first,
            cachedRegex("""مدیر دوبلاژ\s*[:：]""").find(text, start)?.range?.first,
            cachedRegex("""\bدرباره\b""").find(text, start)?.range?.first,
            DESCRIPTION_LABEL_REGEX.find(text, start)?.range?.first
        ).minOrNull()
        if (boundary != null && boundary < end) end = boundary
        // Round 21 (F): an awards clause is at most ~2 sentences /
        // ~300 chars — anything longer is about-text the extractor
        // ran past (a block with no period and no boundary token
        // used to swallow the whole remainder). Cut at the last
        // sentence terminator inside the cap; the tail stays in the
        // caller's remainder, so it becomes its own درباره card.
        if (end - start > 300) {
            val capEnd = start + 300
            val lastTerm = cachedRegex("""[.!?。؛]""")
                .findAll(text.substring(start, capEnd)).lastOrNull()
            end = if (lastTerm != null && lastTerm.range.first > 40) {
                start + lastTerm.range.first
            } else {
                val space = text.lastIndexOf(' ', capEnd)
                if (space > start + 40) space else capEnd
            }
        }
        var clause = text.substring(start, end).trim().trimEnd('.', '。', '،', ',', '؛', ' ', '|').trim()
        // Stray provider tails: "توتال" (Pride and Prejudice) and a
        // doubled word ("بهترین بهترین", Inception). Round 20: the
        // English "total" is the same tail ("… total 19", Community).
        clause = clause.removeSuffix("توتال").trim()
        clause = clause.replace(cachedRegex("""(?i)\s*total\s*$"""), "").trim()
        clause = cachedRegex("""\b([\u0600-\u06FF]{2,})\s+\1\b""").replace(clause, "$1")
        // Round 21 (F): a "،" after a complete awards predicate
        // ("نامزد دریافت جایزه اسکار شد، و آلیس در سرزمین عجایب
        // (2010) ادامه داد …", Johnny Depp) ends the award — the
        // clause after it is new filmography, not awards. Cut at
        // the first "،" when the text before it already states a
        // complete award (award word + past-tense verb).
        // Search the comma in the ORIGINAL text (from `start`), so
        // its offset can move `end` exactly — the clause string may
        // already have been shortened above (stray tails, doubled
        // word), which would shift a clause-relative offset.
        cachedRegex("""،""").find(text, start)?.takeIf { it.range.first < end }?.let { comma ->
            val beforeComma = text.substring(start, comma.range.first).trim()
            if (("جایزه" in beforeComma || isBareNomination(beforeComma)) &&
                cachedRegex("""(برنده|نامزد|کاندیدای|کاندید).*?(شد|شدند|گردید|برد|دریافت کرد|کسب کرد)\s*$""")
                    .containsMatchIn(beforeComma)
            ) {
                clause = beforeComma.trim()
                // Round 57 (census): move `end` to the comma too.
                // The remainder below is built from `end`, so
                // shortening only the clause DELETED the filmography
                // tail between the comma and the sentence end
                // ("و آلیس در سرزمین عجایب (2010) ادامه داد که با
                // موفقیت تجاری نیز همراه بودند" vanished from the
                // Johnny Depp about text). The tail now stays in
                // the remainder, where the caller routes it back
                // to prose.
                end = comma.range.first
            }
        }
        // Round 21 (F): vague awards prose ("برنده و نامزد دریافت
        // جوایز متعددی از جشنواره های هنری بین المللی …", Uncharted
        // 4) names no award and no count — it is about-prose, not
        // an awards listing. Leave it in the prose; do not mint a
        // جوایز card from it. (A quoted festival name does not
        // count as a named award.)
        if (cachedRegex("""جوایز\s+متعدد""").containsMatchIn(clause)) {
            val hasCount = cachedRegex("""[0-9۰-۹٠-٩]+""").containsMatchIn(clause) ||
                AWARD_COUNT_WORDS.keys.any { w ->
                    " $w " in " $clause " || clause.startsWith("$w ")
                }
            val unquoted = clause.replace(cachedRegex("""«[^»]*»"""), "")
            val named = cachedRegex("""(اسکار|گلدن گلوب|گلدن‌گلوب|امی|بفتا|سزار|گویا)""")
                .containsMatchIn(unquoted)
            if (!hasCount && !named) return null
        }
        // Round 20: a bare nomination names its award in quotes with
        // no "جایزه" word ("نامزد 2 "گلدن گلوب"", Narcos) — the
        // جایزه gate below used to reject it outright.
        if ("جایزه" !in clause && !isBareNomination(clause)) return null
        val remainder = (text.substring(0, start) + " " + text.substring(end))
            .replace(cachedRegex("\\s+"), " ").trim()
        return clause to remainder
    }

    /** Pull ranking / awards / dub-version clauses out of any text,
     * recording them as fields, and return the remainder. */
    fun extractEmbedded(text: String, film: String?): String {
        var rest = text
        var guard = 0
        while (guard++ < 5) {
            var changed = false
            extractRankingClause(rest)?.let { (value, remainder) ->
                mergeDescriptionField(fields, RANKING_LABEL, value, film)
                rest = remainder
                changed = true
            }
            if (!changed) {
                extractAwardsClause(rest)?.let { (value, remainder) ->
                    mergeDescriptionField(fields, AWARDS_LABEL, value, film)
                    rest = remainder
                    changed = true
                }
            }
            if (!changed) {
                val dubMatch = DUB_VERSION_REGEX.find(rest)
                if (dubMatch != null) {
                    addSubtitlePart("دوبله پارسی")
                    expectDubCast = true
                    var after = rest.substring(dubMatch.range.last + 1).trimStart()
                    // Round 43: the quoted title after the marker
                    // ("«درخشش»", "“اسم تو”") IS the item's title —
                    // keep it as نام پارسی when no نام card already
                    // shows it ("نسخه دوبله پارسی “مُبارز”" is the
                    // only place the Persian title appears). The
                    // strip loop below still removes it from the
                    // remainder; this only records it first.
                    val dubTitle = cachedRegex(
                        """^(?:(?:انیمیشن|فیلم|سریال)\s+)?[«“"]([^»”"]+)[»”"]"""
                    ).find(after)?.groupValues?.get(1)?.trim()
                    if (dubTitle != null && dubTitle.isNotEmpty() &&
                        dubTitle.length <= 60 &&
                        fields.none { f ->
                            f.label.startsWith("نام") && dubTitle in f.value
                        }
                    ) {
                        mergeDescriptionField(fields, "نام پارسی", dubTitle, film)
                    }
                    // Drop the quoted title that follows the marker
                    // ("«درخشش»", "“اسم تو”", "\"اسم تو\"") and a
                    // leading media word ("انیمیشن “اسم تو” …").
                    // Loop: the kind word comes before the title, so
                    // one pass is not enough.
                    var stripped: String
                    do {
                        stripped = after
                        after = after.replaceFirst(cachedRegex("""^(?:انیمیشن|فیلم|سریال)\s+"""), "")
                            .replaceFirst(cachedRegex("""^«[^»]*»\s*"""), "")
                            .replaceFirst(cachedRegex("""^“[^”]*”\s*"""), "")
                            .replaceFirst(cachedRegex("""^"[^"]*"\s*"""), "")
                    } while (after != stripped)
                    rest = (rest.substring(0, dubMatch.range.first) + " " + after)
                        .replace(cachedRegex("\\s+"), " ").trim()
                    changed = true
                }
            }
            if (!changed) {
                // "با دو دوبله جذاب و متفاوت" (Green Book): the dub
                // count is subtitle info. The trailing adjectives
                // ("جذاب و متفاوت") belong to it, not to the awards
                // that follow — consume up to 3 words after "دوبله"
                // unless a stop word (label / awards / ranking word,
                // preposition) starts.
                val dubCountMatch = DUB_COUNT_REGEX.find(rest)
                if (dubCountMatch != null) {
                    val after = rest.substring(dubCountMatch.range.last + 1)
                    var consumedEnd = 0
                    var consumed = 0
                    for (wordMatch in cachedRegex("""\S+""").findAll(after)) {
                        if (consumed >= 3) break
                        val word = wordMatch.value.trim('،', ',', '؛', ':', '.', '|')
                        if (word.isEmpty() || word in DUB_TAIL_STOP_WORDS ||
                            DESCRIPTION_LABEL_REGEX.containsMatchIn(word)
                        ) break
                        consumed++
                        consumedEnd = wordMatch.range.last + 1
                    }
                    val spanEnd = dubCountMatch.range.last + 1 + consumedEnd
                    addSubtitlePart("${dubCountMatch.groupValues[1]} دوبله")
                    rest = (rest.substring(0, dubCountMatch.range.first) + " " +
                        rest.substring(spanEnd)).replace(cachedRegex("\\s+"), " ").trim()
                    changed = true
                }
            }
            if (!changed) break
        }
        return rest
    }

    /** A "فیلم: <title> <year> …" info block: the title is the film
     * context for the ranking/awards that follow it in the same
     * value, so the title is read first, then the embedded clauses
     * are extracted with that film attached. */
    /** A plot/about heading without a colon inside a field value
     * ("فیلم: Siccin 9 خلاصه داستان فریاد…" — Siccin 9, Paris Texas,
     * Citizen Kane, The General): the heading words plus 40+ chars
     * of prose. The head stays in its field; the tail starts the
     * plot (خلاصه) or the about text (درباره). Round 40: the
     * heading only counts when the head before it is SHORT — a
     * title, not long prose. When the head is long prose, the
     * "درباره"/"خلاصه" is a word inside that prose, not a heading
     * ("یک داستان عمیق درباره اهمیت گوش دادن…", Magic Candies:
     * splitting there drops the preposition "درباره" and breaks
     * the sentence, and the tail lands in the wrong card). */
    fun splitPlotOrAbout(label: String, text: String, film: String?) {
        // Round 42: a status sentence under a روز label ("روزهای
        // پخش: به پایان رسیده است") belongs in a وضعیت card, never
        // in the airing-day card — the census expects the وضعیت
        // family for it, and a day card holding "finished airing"
        // reads as a contradiction.
        // Round 43: the same holds for a مدت-family label ("زمان
        // پخش: پایان فصل سوم", Camdaki Kiz) — a status sentence is
        // never a duration, and the old code put "پایان فصل سوم"
        // in the مدت زمان card.
        val effectiveLabel = when {
            (label == "روز پخش" || label == "روز های پخش") &&
                STATUS_SENTENCE_REGEX.containsMatchIn(text) -> "وضعیت سریال"
            (label == "زمان پخش" || label == "زمان" ||
                label == "مدت زمان" || label == "مدت") &&
                STATUS_SENTENCE_REGEX.containsMatchIn(text) -> "وضعیت سریال"
            else -> label
        }
        val plotStart = PLOT_START_IN_VALUE_REGEX.find(text)
            ?.takeIf { it.range.first <= HEADING_HEAD_MAX_CHARS }
        if (plotStart != null) {
            val head = text.substring(0, plotStart.range.first).trim()
            val tail = plotStart.groupValues[2].trim()
            if (head.isNotBlank()) addField(effectiveLabel, head, film)
            if (tail.isNotBlank()) {
                plotLines += tail
                inPlot = true
            }
            return
        }
        val aboutStart = ABOUT_START_IN_VALUE_REGEX.find(text)
            ?.takeIf { it.range.first <= HEADING_HEAD_MAX_CHARS }
        if (aboutStart != null) {
            val head = text.substring(0, aboutStart.range.first).trim()
            val tail = aboutStart.groupValues[2].trim()
            if (head.isNotBlank()) addField(effectiveLabel, head, film)
            if (tail.isNotBlank()) aboutLines += tail
            return
        }
        addField(effectiveLabel, text, film)
    }

    fun parseFilmBlockValue(raw: String) {
        var value = stripSeparatorRuns(raw)
        value = IMDB_LINK_FRAGMENT_REGEX.replace(value, "").trim()
        if (value.isBlank()) return
        val firstMarker = listOfNotNull(
            RANKING_CLAUSE_REGEX.find(value)?.range?.first,
            cachedRegex("""(?:برنده|نامزد)""").find(value)?.range?.first,
            DUB_VERSION_REGEX.find(value)?.range?.first,
            cachedRegex("""با\s+(?:دو|سه|چهار|پنج|یک)\s+دوبله""").find(value)?.range?.first
        ).minOrNull()
        val title = (if (firstMarker != null) value.substring(0, firstMarker) else value)
            .trim().trim('،', ',', '|', '-', '–', '—', ' ').trim()
        if (title.isNotBlank()) {
            currentFilm = title.replace(cachedRegex("""\s+(?:19|20)\d{2}\s*$"""), "").trim()
                .ifEmpty { title }
            currentFilm?.let { seenFilms.add(it) }
        }
        // "با دو دوبله جذاب و متفاوت" — the dub count is subtitle info.
        val dubCount = cachedRegex("""با\s+(دو|سه|چهار|پنج|یک)\s+دوبله""").find(value)
        if (dubCount != null) {
            addSubtitlePart("${dubCount.groupValues[1]} دوبله")
            value = (value.substring(0, dubCount.range.first) + " " + value.substring(dubCount.range.last + 1))
                .replace(cachedRegex("\\s+"), " ").trim()
        }
        value = extractEmbedded(value, currentFilm)
        value = value.trim().trim('،', ',', '|', '-', '–', '—', ' ').trim()
        if (value.isNotBlank()) splitPlotOrAbout(FILM_LABEL, value, currentFilm)
    }

    fun isNameList(text: String): Boolean {
        if (text.length < 10 || text.length > 400) return false
        if (!("،" in text || "," in text)) return false
        // A name list has no sentence punctuation and no label words.
        if (cachedRegex("""[.!?。]""").containsMatchIn(text)) return false
        if (DESCRIPTION_LABEL_REGEX.containsMatchIn(text)) return false
        return true
    }

    fun isBareTitle(text: String): Boolean {
        if (text.length < 3 || text.length > 50) return false
        if (!cachedRegex("""^[\p{IsLatin}]""").containsMatchIn(text)) return false
        if (text.any { it in '؀'..'ۿ' || it in 'ݐ'..'ݿ' }) return false
        if (!text.contains(' ')) return false
        if (text.last() in ".!?,;:") return false
        if (cachedRegex("""\b(and|the|of|with|in|on|for|to|is|are|was|were)\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(text) && !cachedRegex("""\d{4}""").containsMatchIn(text)
        ) return false
        return true
    }

    /** Round 42 (P1): the segment after an empty label is its
     * value — unless it is prose. A one-sentence plot must never
     * glue onto the preceding card (the "نام card holds the plot"
     * gap): a long sentence-like next segment stays for the null
     * branch, which routes it to the plot. */
    fun consumeNextValue(): String? {
        if (index >= segments.size || segments[index].label != null) return null
        val nextText = segments[index].text
        val isProse = nextText.length > 60 &&
            (cachedRegex("""[.。!؟?؛]\s""").containsMatchIn(nextText) ||
                looksLikeSentence(nextText))
        if (isProse) return null
        index++
        return nextText
    }

    while (index < segments.size) {
        val segment = segments[index]
        index++
        if (segment.label == null) {
            // The about flag covers the null segments after a
            // درباره label until a labelled segment arrives (a
            // multi-line about block) — it is consumed here and
            // re-armed below only when the segment actually lands
            // in the about text, so a field, note or title in
            // between breaks the chain. A labelled segment clears
            // it outright (see the labelled branch).
            val wasAboutPending = aboutLabelPending
            aboutLabelPending = false
            var rest = segment.text
            var extractionRemainder = false
            // A label split across two lines ("شرکت" + "تولید"):
            // its value is the segment after the completed label.
            // Round 42 (P1): never when the segment is plot prose —
            // a held label must not eat the plot that follows a
            // خلاصه label; the held value is dropped instead.
            if (pendingLabelValue != null) {
                if (inPlot) {
                    pendingLabelValue = null
                } else {
                    addField(pendingLabelValue!!, rest, currentFilm)
                    pendingLabelValue = null
                    inPlot = false
                    lastWasBlockBoundary = true
                    continue
                }
            }
            if (isSeparatorOnly(rest)) continue
            rest = IMDB_LINK_FRAGMENT_REGEX.replace(rest, "").trim()
            if (rest.isBlank()) continue
            // Link-navigation chrome inside the plot ("لینک اول از
            // سمت راست: کیفیت", Ran; "ام کی وی اول از سمت راست:
            // کیفیت 720 دوبله", Good/Bad/Ugly): dropped, it is not
            // content. So is the bare "720x264 زیرنویس" fragment
            // that continues such a chrome line.
            if (LINK_META_REGEX.matches(rest) || LINK_FRAGMENT_REGEX.matches(rest)) continue
            // A per-episode size line inside the حجم block: the
            // episode's own link list carries it.
            if (EPISODE_SIZE_LINE_REGEX.matches(rest)) {
                // Round 42 (batch 2b): the size is not always
                // carried elsewhere — when the حجم card does not
                // already hold it, the episode's size is lost
                // ("قسمت 24 (421 مگابایت)"). Claim it.
                val size = cachedRegex("""([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:مگابایت|گیگابایت|MB|GB))""").find(rest)
                if (size != null && fields.none { it.label == "حجم" && size.value in it.value }) {
                    addField("حجم", size.value, currentFilm)
                }
                continue
            }
            // Round 43: a download-chrome line ("دانلود رايگان فيلم
            // City of God 2002 با زيرنويس فارسی چسبيده") is provider
            // chrome — the title/year are already in نام — but the
            // trailing "با زیرنویس …" / "با دوبله …" clause is the
            // item's subtitle fact, and dropping the line whole
            // loses it (City of God has no subtitle card at all).
            // Harvest the clause into زیرنویس و دوبله, then drop
            // the line. The provider mixes Arabic and Persian yeh
            // here ("زيرنويس", "رايگان"), so the clause is
            // normalised before the subtitle machinery sees it.
            if (cachedRegex("""^دانلود\s+را[یي]گان\s+ف[یي]لم\s+""").containsMatchIn(rest)) {
                // The kind word ("زیرنویس"/"دوبله") is part of the
                // harvested clause — normalizeSubtitlePart needs it
                // to classify the track.
                cachedRegex("""\s+با\s+((?:ز[یي]رنو[یي]س|دوبله)\s+.+)$""").find(rest)?.let { clause ->
                    val harvested = clause.groupValues[1]
                        .replace('ي', 'ی').replace('ك', 'ک').trim()
                    if (harvested.isNotEmpty()) addSubtitleParts(fields, harvested)
                }
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // A bare "8.7/10" line — first line (Cuckoo) or the line
            // right after the title ("BluRay 8.3/10", The Hunt) — is
            // the rating, never the نام value.
            val bareRating = cachedRegex(
                """^(?:BluRay|BRrip|WEB-?DL|Full HD|FULLHD)?\s*([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*/\s*10)\s*$"""
            ).find(rest)
            if (bareRating != null) {
                mergeDescriptionField(fields, RATING_LABEL, bareRating.groupValues[1])
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42: an "IMDb : 7.8/10" line is a rating too —
            // the "IMDb" prefix is the source tag, not a title, and
            // the old code let the whole line glue onto the نام/فیلم
            // card instead of becoming the امتیاز field.
            val imdbRating = cachedRegex(
                """^(?:IMDb|IMDB)\s*[:：﹕∶]?\s*([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*/\s*10)\s*$"""
            ).find(rest)
            if (imdbRating != null) {
                mergeDescriptionField(fields, RATING_LABEL, imdbRating.groupValues[1])
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // A repeated title line ("سریال ”دوستان”", the prefix of a
            // paren-split duration line) is the name the نام card
            // already has — it must not land in the plot. Round 40:
            // the old guard ran unconditionally, with substring
            // containment in both directions and no length/shape
            // check, so it ate every plot/about sentence that
            // merely mentions its own title as its subject — all 5
            // round-40 titles lost their plot (and Baki + Dont Look
            // Up lost their about text too). Narrowed generally,
            // never per-title: (a) it never runs inside a plot block
            // or on the prose line right after a درباره label —
            // those segments ARE prose by definition; (b) the line
            // must be title-shaped — short (<= 60 chars, the size
            // of a real repeated-title line) and (near-)equal to a
            // نام value, or contained in one. The dangerous arm was
            // titleRepeat.contains(نام value): a long prose sentence
            // trivially contains a short title, so that arm is gone.
            val titleRepeat = rest
                .removePrefix("سریال").removePrefix("فیلم").removePrefix("انیمیشن")
                .trim().trim('"', '”', '“', '«', '»', ' ').trim()
            // Round 45: the repeat may squash the title's spaces
            // (a bare "لالالند" heading between La La Land's awards
            // lines, where the فیلم card holds "لا لا لند 2016") —
            // compare space/ZWNJ-insensitively, and against the
            // فیلم card as well as the نام cards, or the heading
            // glues onto جوایز ("…جایزه دیگر لالالند؛ جایزه اسکار…").
            val squashedRepeat = titleRepeat.replace(cachedRegex("""[\s‌]+"""), "")
            if (!inPlot && !wasAboutPending && titleRepeat.isNotEmpty() &&
                titleRepeat.length <= 60 && fields.any { f ->
                    (f.label.startsWith("نام") || f.label == FILM_LABEL) &&
                        (f.value.trim() == titleRepeat ||
                            f.value.contains(titleRepeat) ||
                            (squashedRepeat.length >= 3 &&
                                f.value.replace(cachedRegex("""[\s‌]+"""), "")
                                    .contains(squashedRepeat)))
                }) {
                lastWasBlockBoundary = true
                continue
            }
            // A format-only prose line ("فیلم دارای فرمت ام پی فور
            // هستند…", Justice League / Goodfellas): the container
            // becomes the فرمت card; the sentence itself is fully
            // represented by it and is not also kept as a note.
            if (FORMAT_ONLY_PROSE_REGEX.matches(rest)) {
                formatFromProse(rest)?.let { addField("فرمت", it) }
                lastWasBlockBoundary = true
                continue
            }
            // Round 40: provider playback chrome ("هر دو کیفیت
            // دوبله پارسی با لود پخش می شوند") is a note, kept
            // once — never a نام card, never glued onto the
            // previous field. Inside a plot/about block it stays
            // prose (a plot sentence mentioning playback is plot);
            // outside, both the leading and the repeated trailing
            // occurrence land here and merge into one یادداشت.
            if (!inPlot && !wasAboutPending && isPlaybackChrome(rest)) {
                addNote(rest)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Search hint: restored as its own note card (round 18),
            // not dropped (round 17). Round 20: deduped by search
            // term (Haunting of Hill House has the hint twice).
            if (SEARCH_HINT_REGEX.matches(rest)) {
                addHintNote(rest)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 20: a bare nomination line ("نامزد 2 "گلدن
            // گلوب"", Narcos/Ozark) is جوایز, never a continuation
            // of the previous field; a bare status line ("به اتمام
            // رسیده") is وضعیت سریال, never part of جوایز; a bare
            // genre word ("سیتکام"/"سینتکام") is ژانر, never part
            // of the شبکه card it follows.
            if (!wasAboutPending && rest.length <= 200 && isBareNomination(rest)) {
                addField(AWARDS_LABEL, rest, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            if (STATUS_BARE_REGEX.matches(rest)) {
                addField("وضعیت سریال", rest, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            if (rest.trim() in BARE_GENRE_WORDS) {
                addField("ژانر", rest.trim(), currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 43: a bare transliterated brand line ("دی سی")
            // is the production company, not a continuation of the
            // previous card.
            if (!inPlot && !wasAboutPending && rest.trim() in TRANSLITERATED_BRANDS) {
                addField("شرکت تولید", TRANSLITERATED_BRANDS.getValue(rest.trim()), currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (batch 2b): a bare country line ("ایالات
            // متحده آمریکا", "آمریکا") is the country, not a
            // continuation of the previous card.
            if (!inPlot && !wasAboutPending && CountryNames.isCountryName(rest)) {
                addField("محصول کشور", CountryNames.canonicalFaCountry(rest), currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // A نکته line: the repeated نکته is decorative; real
            // text after it is a note, an empty one is dropped.
            val noteMatch = NOTE_LINE_REGEX.find(rest)
            if (noteMatch != null && noteMatch.range.first == 0) {
                val noteText = rest.substring(noteMatch.range.last + 1).trim()
                    .trimStart(':', '：', '﹕', '∶', '*', ' ').trim()
                if (noteText.isNotBlank()) addNote(noteText)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // An awards-category heading ("بهترین موسیقی متن:",
            // "بهترین فیلم خارجی زبان:") starts its own جوایز
            // entry; the nominee lines that follow append to it.
            if (!wasAboutPending && rest.length <= 120 &&
                rest.startsWith("بهترین") && ':' in rest
            ) {
                addField("جوایز", rest, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // A bare awards entry on its own line after the plot
            // ("جایزه اسکار بهترین قطعه موسیقی در فیلم", Coco):
            // short, starts with جایزه + an award name. It is its
            // own جوایز entry, not a continuation of the last field.
            if (!inPlot && rest.length <= 120 && BARE_AWARDS_LINE_REGEX.containsMatchIn(rest)) {
                addField("جوایز", rest, currentFilm)
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (P5): a bare cast role line ("Lee Joon-gi as
            // Kim Hee-woo", Backstreet Rookie — 23 lines) is a cast
            // entry, not a film-context title and not a continuation
            // of the previous field. isBareTitle below rejects it
            // ("as" is a common word), so it is caught first; inside
            // the plot it stays prose.
            if (!inPlot && !wasAboutPending && rest.length <= 120 &&
                ROLE_LINE_REGEX.matches(rest)
            ) {
                // Round 47: under a cast heading (نقش های اصلی /
                // سایر بازیگران / ستارگان …) the entry belongs to
                // that card, not a new بازیگران card.
                val castFamily = setOf(
                    "بازیگران", "ستارگان", "بازیگران فیلم",
                    "نقش های اصلی", "صداپیشگان"
                )
                addField(
                    fields.lastOrNull()?.label?.takeIf { it in castFamily }
                        ?: "بازیگران",
                    rest, currentFilm
                )
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (batch 2): a cast line with a minor-role
            // marker ("Kim Ji-seok در نقش drunken man (نقش
            // کوتاه)", "Jung So-min (نقش کوتاه)") is a minor cast
            // entry — it glued onto حجم in the census. A plain
            // "Name در نقش Role" line is a cast entry, like the
            // Latin "as" line above. Checked before the bare-title
            // rules, which would reject both shapes.
            if (!inPlot && rest.length <= 120 && MINOR_ROLE_LINE_REGEX.containsMatchIn(rest)) {
                addField("سایر بازیگران", rest, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 45: a cast role line is SHORT. The unguarded
            // containsMatchIn routed a whole درباره essay to
            // بازیگران because the prose mentions "در نقش‌های
            // مثبت…" / "در نقش یک آنتی‌هیرو" (How to Make a
            // Killing) — and never inside an about block, where
            // the segment is prose by definition.
            if (!inPlot && !wasAboutPending && rest.length <= 120 &&
                PERSIAN_ROLE_LINE_REGEX.containsMatchIn(rest)
            ) {
                // سایر بازیگران is reused for a role-list block
                // under its heading (Twenty درنقش lines, Mr Queen
                // نقش های مکمل entries): its current value is
                // already role entries with no minor-role marker.
                // A spaced «در نقش» line after a lone minor-role
                // entry "(نقش کوتاه)" is a main-cast entry
                // (بازیگران), as before.
                val minorField = fields.lastOrNull()
                    ?.takeIf { it.label == "سایر بازیگران" }
                val minorIsRoleBlock = minorField != null &&
                    ("در نقش" in minorField.value ||
                        "درنقش" in minorField.value) &&
                    !MINOR_ROLE_LINE_REGEX.containsMatchIn(minorField.value)
                val castFamily = if ("درنقش" in rest || minorIsRoleBlock) {
                    setOf(
                        "بازیگران", "ستارگان", "بازیگران فیلم",
                        "نقش های اصلی", "سایر بازیگران", "صداپیشگان"
                    )
                } else {
                    setOf(
                        "بازیگران", "ستارگان", "بازیگران فیلم",
                        "نقش های اصلی", "صداپیشگان"
                    )
                }
                addField(
                    fields.lastOrNull()?.label?.takeIf { it in castFamily }
                        ?: "بازیگران",
                    rest, currentFilm
                )
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (batch 2): a bare rating statement ("دارای
            // امتیاز 8.0/10 از IMDB", "دارای امتیاز 6.2/10 از IMDb
            // |") is a rating, not a continuation of the previous
            // field — it glued onto حجم (7130) and نام اصلی (3487)
            // in the census. The rating itself is the content;
            // "دارای … از IMDB" is chrome. If an امتیاز-family
            // card already holds this rating, the line is a
            // duplicate annotation and is dropped; otherwise the
            // rating becomes its own امتیاز field.
            val ratingPhrase = cachedRegex(
                """^دارای امتیاز\s+([0-9۰-۹٠-٩]+(?:[.,٫][0-9۰-۹٠-٩]+)?\s*(?:/\s*10|از\s*10))\s*(?:از\s+IMDb?)?\s*[|]?\s*$""",
                RegexOption.IGNORE_CASE
            ).find(rest)
            if (!inPlot && ratingPhrase != null) {
                val rating = asciiDigits(ratingPhrase.groupValues[1])
                    .replace(cachedRegex("""\s*از\s*10\s*$"""), "/10")
                    .replace(cachedRegex("""\s+"""), "")
                val alreadyShown = fields.any { f ->
                    f.label.startsWith("امتیاز") &&
                        asciiDigits(f.value).replace(cachedRegex("""\s+"""), "") == rating
                }
                if (!alreadyShown) addField("امتیاز", rating, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (P5): a concatenated cast line ("SegelRussell
            // BrandJulie Andrews") — names glued without spaces —
            // right after a cast field is that field's continuation,
            // not a new film title. The tell is a mid-word
            // lowercase→uppercase join (two or more lowercase
            // letters before the capital, so "McDonald" does not
            // match); real titles never glue words that way.
            // Round 45: a concatenated cast line is SHORT. The
            // unguarded containsMatchIn appended a whole درباره
            // essay to بازیگران because a company name inside it
            // ("MacGuffin Pictures") has the lowercase→uppercase
            // join — 13 corpus items still carried a Wikipedia
            // intro in بازیگران after the prose-label guard.
            if (!inPlot && !wasAboutPending && rest.length <= 120 &&
                fields.isNotEmpty() &&
                CONCATENATED_NAMES_REGEX.containsMatchIn(rest) &&
                fields.last().label in CAST_LABELS
            ) {
                // Round 47: through addField, so the glued names
                // themselves split into comma-separated parts
                // (splitPeoplePart) instead of staying glued.
                addField(fields.last().label, rest, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 43: a bare "X یا Y" line of two Latin titles
            // ("Magnificent Century یا Muhteşem Yüzyıl") is two
            // alternate titles, not a continuation — each side
            // becomes its own نام value. Both sides must be
            // multi-word Latin titles (a Persian "X یا Y" line is
            // prose, and a single-word side is a name fragment).
            if (!inPlot && !wasAboutPending && fields.isNotEmpty() && rest.length <= 60) {
                val altTitle = cachedRegex(
                    """^([\p{IsLatin}][\p{IsLatin}'’\- ]+)\s+یا\s+([\p{IsLatin}][\p{IsLatin}'’\- ]+)$"""
                ).find(rest)
                if (altTitle != null &&
                    ' ' in altTitle.groupValues[1].trim() &&
                    ' ' in altTitle.groupValues[2].trim()
                ) {
                    addField("نام", altTitle.groupValues[1].trim(), currentFilm)
                    addField("نام", altTitle.groupValues[2].trim(), currentFilm)
                    inPlot = false
                    lastWasBlockBoundary = true
                    continue
                }
            }
            // A bare Latin title line marks a new film in a
            // concatenated multi-film description.
            if (fields.isNotEmpty() && (!inPlot || lastWasBlockBoundary) && isBareTitle(rest)) {
                // Round 42 (P5): the title is content, never
                // silently dropped — it is shown as the [فیلم] card
                // for the section it opens (the census expects a
                // title card for bare title lines: "DUNE: PART TWO",
                // "Paul Blart: Mall Cop", "I'm Not a Robot"). Under
                // a جوایز heading the same line is a ceremony
                // winner, not a new film — it appends to جوایز.
                if (fields.last().label == AWARDS_LABEL) {
                    addField(AWARDS_LABEL, rest, currentFilm)
                } else {
                    addField(FILM_LABEL, rest)
                }
                currentFilm = rest.replace(cachedRegex("""\s+(?:19|20)\d{2}\s*$"""), "").trim()
                    .ifEmpty { rest }
                currentFilm?.let { seenFilms.add(it) }
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // A label split across two lines: complete it, or flush
            // the held word back into the last field.
            // Round 42 (P1): never complete a split label against
            // plot prose or a long prose line. The fragment that set
            // it was <= 25 chars and a label continuation is short;
            // a long segment is prose — completing against it ate
            // whole plots as زبان/حجم/نام/مدت values (71 blank plots
            // in the round-42 census: "زبان فیلم:" left a pending
            // "زبان", "حجم کیفیت …:" a pending "حجم", "نام دیگر
            // انیمیشن :" a pending "نام دیگر"). Inside the plot the
            // fragment is dropped outright — it is a label word, and
            // the label it belonged to is already represented by the
            // field labels on screen.
            if (pendingLabel != null) {
                if (inPlot || rest.length > 60) {
                    pendingLabel = null
                } else {
                    val combined = normalizedLabelText("$pendingLabel $rest")
                    val completed = DESCRIPTION_LABEL_DEFS_BY_LENGTH.firstOrNull { def ->
                        val labelNorm = def.matchWords.joinToString(" ")
                        combined == labelNorm || combined.startsWith("$labelNorm ")
                    }
                    if (completed != null) {
                        val labelNorm = completed.matchWords.joinToString(" ")
                        val valueAfter = combined.removePrefix(labelNorm).trim()
                            .trimStart(':', '：', '﹕', '∶').trim()
                        pendingLabel = null
                        if (valueAfter.isNotBlank()) {
                            addField(completed.canonical, valueAfter, currentFilm)
                        } else {
                            pendingLabelValue = completed.canonical
                        }
                        inPlot = false
                        lastWasBlockBoundary = true
                        continue
                    }
                    val flushed = pendingLabel
                    pendingLabel = null
                    if (fields.isNotEmpty() && flushed != null) {
                        val last = fields.last()
                        fields[fields.lastIndex] = last.copy(value = "${last.value} $flushed")
                    }
                }
            }
            if (!inPlot) {
                val norm = normalizedLabelText(rest)
                val isPrefix = DESCRIPTION_LABEL_DEFS_BY_LENGTH.any { def ->
                    val labelNorm = def.matchWords.joinToString(" ")
                    labelNorm.startsWith("$norm ") && labelNorm != norm
                }
                if (isPrefix && rest.length <= 25 && fields.isNotEmpty()) {
                    pendingLabel = norm
                    continue
                }
            }
            // Ranking / awards / dub-version clauses: inside the plot
            // they only count when the line starts with one of them
            // (a plot sentence that merely mentions an award stays a
            // plot sentence); outside the plot any occurrence counts.
            val startsBlock = rest.startsWith("نسخه دوبله") ||
                RANKING_LINE_REGEX.matches(rest) ||
                (AWARDS_LINE_REGEX.matches(rest) && isAwardsLine(rest))
            if (!inPlot || startsBlock) {
                val before = rest
                rest = extractEmbedded(rest, currentFilm)
                if (rest != before) {
                    extractionRemainder = true
                    inPlot = false
                    lastWasBlockBoundary = true
                    if (rest.isBlank()) continue
                    // A remainder of pure punctuation ("| .") holds
                    // no content — drop it instead of appending it
                    // to the field the extraction just created.
                    if (rest.none { it.isLetterOrDigit() }) continue
                    // Round 42: a remainder of only the conjunction
                    // "و" ("جز ۲۵۰ فیلم برتر … با رتبه ۸۵ و برنده ۷
                    // جایزه اسکار", Lawrence of Arabia) is the
                    // joiner the extraction just consumed — it holds
                    // no content and must not glue onto the field
                    // the extraction created ("برنده ۷ جایزه اسکار
                    // و"). Only "و" is safe: a bare conjunction can
                    // never start a meaningful continuation.
                    if (rest.trim().split(cachedRegex("""\s+""")).all {
                            it.trim('،', ',', '؛', ';', '.', ' ') == "و"
                        }) continue
                    // Round 42 (sibling, The Sting): an extraction
                    // remainder that ENDS with the joiner the
                    // extraction just consumed ("|هشتادو هشتمین
                    // فیلم برتر تاریخ و برنده ۷ جایزه اسکار …" —
                    // the "و" joined the ranking fragment to the
                    // awards clause that is now in the جوایز field)
                    // dangles once the clause is gone, and so do
                    // the "|" separators around it. Strip them
                    // here, before the remainder is re-split or
                    // glued onto the field; the fragment itself
                    // stays (recognising "Nمین فیلم برتر تاریخ" as
                    // a رتبه is a separate ranking-shape job).
                    // Only inside this branch: an untouched line
                    // ending with "و" may still join to the NEXT
                    // line, but a remainder's trailing "و" has
                    // nothing left to join to in this line.
                    rest = rest.trim().trim('|', ' ').trim()
                        .replace(cachedRegex("""\s+و$"""), "")
                        .trim().trim('|', ' ').trim()
                    if (rest.isBlank()) continue
                    // The remainder may carry a fresh label
                    // ("عوامل دوبلاژ: …" after the dub-version
                    // marker): re-split it in place.
                    if (DESCRIPTION_LABEL_REGEX.containsMatchIn(rest) ||
                        BARE_QUALITY_REGEX.containsMatchIn(rest)
                    ) {
                        // Round 45: the remainder segments inherit
                        // the about block this segment belonged to.
                        if (wasAboutPending) aboutLabelPending = true
                        segments.addAll(index, splitDescriptionLine(rest))
                        continue
                    }
                }
            }
            // A plot heading without a colon ("خلاصه داستان <plot…>",
            // "خلاصه <plot…>"): the line starts the plot, it is not a
            // continuation of the previous field (Paris, Texas and
            // the Before films write the plot this way after a
            // "فیلم:" block). Round 20: a خلاصه heading that carries
            // only the title ("خلاصه داستان هرکول پوآرو Agatha
            // Christie Poirot :", Poirot; "خلاصه داستان فرار از
            // زندان :", Prison Break) is a heading, not prose — the
            // title is already in the نام card, and the old code put
            // the Poirot line at the head of the plot and appended
            // the Prison Break line to the گویندگان card. A heading
            // ends with a colon, or is a short repeat of a نام value
            // (never a sentence); it starts the plot but its text is
            // not kept. The length floor is 1, not 20: a short
            // genuine plot start ("خلاصه داستان مردی تنها.") is prose
            // and is kept — the heading test, not the length, decides.
            if (!inPlot) {
                val plotStart = cachedRegex(
                    """^(خلاصه داستان فیلم|خلاصه داستان سریال|خلاصه داستان|خلاصه سریال|خلاصه فیلم|خلاصه انیمه|خلاصه انیمیشن|خلاصه|داستان)\s+(.+)$"""
                ).find(rest)
                if (plotStart != null) {
                    val captured = plotStart.groupValues[2].trim()
                    // Round 42: a heading that carries the title
                    // WITH its year ("خلاصه داستان فیلم Little Women
                    // 2019") is still a heading — compare with the
                    // trailing year stripped too.
                    val capturedNoYear = captured
                        .replace(cachedRegex("""\s+(?:19|20)\d{2}\s*$"""), "").trim()
                    val isHeading = captured.endsWith(":") || captured.endsWith("：") ||
                        (captured.length <= 60 && fields.any { f ->
                            f.label.startsWith("نام") &&
                                (captured == f.value.trim() ||
                                    capturedNoYear == f.value.trim() ||
                                    f.value.trim().contains(captured) ||
                                    f.value.trim().contains(capturedNoYear))
                        })
                    inPlot = true
                    if (!isHeading) plotLines += captured
                    lastWasBlockBoundary = false
                    continue
                }
            }
            // Round 43: a colonless about heading ("درباره پاکسازی
            // ابدی", The Forever Purge) opens the about block — the
            // subject is the item's title (already in نام) and the
            // prose that follows is about-text, not plot. Without
            // this the heading glued onto نام and the about prose
            // landed in the plot. A bare "درباره" is the same
            // heading with no subject. A sentence starting with
            // "درباره" is prose, not a heading (it has sentence
            // markers or runs long).
            val aboutHead = cachedRegex("""^درباره(?:\s+(.{1,40}))?$""").find(rest)
            if (aboutHead != null && !hasSentenceMarkers(rest) &&
                !DESCRIPTION_LABEL_REGEX.containsMatchIn(
                    aboutHead.groupValues.getOrNull(1).orEmpty()
                )
            ) {
                aboutLabelPending = true
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // The name list after a "نسخه دوبله پارسی …" line is the
            // dub cast (عوامل دوبلاژ).
            if (expectDubCast && isNameList(rest)) {
                val cast = rest.trim().trimEnd('-', '–', '—', ' ').trim()
                if (cast.isNotBlank()) addField("عوامل دوبلاژ", cast, currentFilm)
                expectDubCast = false
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            expectDubCast = false
            // Round 20: a bare single-word Latin token ("hbomax")
            // after a short field is network/source junk — drop it
            // from the field value instead of appending it to the
            // previous card (Game of Thrones: مدت زمان "یک ساعت
            // hbomax").
            if (!inPlot && fields.isNotEmpty() && BARE_LATIN_TOKEN_REGEX.matches(rest)) {
                val lastLabel = fields.last().label
                if (lastLabel.startsWith("مدت") || lastLabel.startsWith("شبکه") ||
                    lastLabel.startsWith("محصول") || lastLabel.startsWith("تاریخ") ||
                    lastLabel.startsWith("زبان")
                ) {
                    lastWasBlockBoundary = false
                    continue
                }
            }
            if (wasAboutPending && (inPlot || fields.isEmpty())) {
                // Round 45: prose after a درباره label is about
                // text even when a plot block is open or no field
                // exists yet — the inPlot/fields-empty arms below
                // used to claim it as plot.
                aboutLines += rest
                aboutLabelPending = true
                inPlot = false
                lastWasBlockBoundary = false
            } else if (inPlot) {
                plotLines += rest
                lastWasBlockBoundary = false
            } else if (fields.isNotEmpty()) {
                // Round 40: a single-sentence prose block has no
                // INTERNAL terminator by definition (". " only
                // appears BETWEEN sentences), so requiring one dropped
                // every one-sentence about/plot block — Baki's and
                // Dont Look Up's درباره prose both glued onto the
                // previous field instead of becoming about-text. A
                // long line is prose when it has an internal
                // terminator (Persian "؛" counts, as in the awards
                // extractor) OR reads as a sentence (verb/terminator
                // markers, see looksLikeSentence). The length floor
                // stays: short lines are still field continuations.
                val isProseBlock = rest.length > 60 &&
                    (cachedRegex("""[.。!؟?؛]\s""").containsMatchIn(rest) ||
                        looksLikeSentence(rest))
                // Long prose before any plot has started is the plot
                // itself ("Remake" + a plot paragraph, no خلاصه label):
                // it must not be appended to the last (title) field.
                // Long prose after the plot has ended is a second
                // prose block (Wikipedia-style intro), not a field
                // continuation.
                if (wasAboutPending) {
                    // Round 21 (F): prose right after a درباره label
                    // is about-text even when no plot exists yet —
                    // it must not become the plot. Round 42 (batch
                    // 2): the same holds for a SHORT fragment — the
                    // paren rule splits "ترور (به انگلیسی:
                    // Assassination) فیلمی…" into a null "ترور" and
                    // the short fragment glued onto the last field
                    // (حجم) instead of opening the about block. The
                    // null segment right after a درباره label is
                    // about-text by definition, whatever its length.
                    // Round 43: re-arm the flag — an about block
                    // spans several lines (a Latin awards line and
                    // its tail after the first prose line), and the
                    // old one-shot flag let the later lines fall
                    // through to the glue arm (where they glued onto
                    // امتیاز and were deleted by the rating
                    // truncation).
                    aboutLines += rest
                    aboutLabelPending = true
                } else if (plotLines.isEmpty() && isProseBlock) {
                    plotLines += rest
                    inPlot = true
                } else if (plotLines.isNotEmpty() && isProseBlock) {
                    aboutLines += rest
                } else if (fields.last().label.startsWith("نام") &&
                    looksLikeSentence(rest)
                ) {
                    // Round 21 (E): a sentence-like continuation must
                    // never glue onto a name card (Iron Lung shape) —
                    // it is plot text.
                    plotLines += rest
                    inPlot = true
                } else if (extractionRemainder && rest.length > 60) {
                    // Round 43: an extraction remainder is the prose
                    // the clause was cut from, not a continuation of
                    // the field the extraction just created — a long
                    // remainder glued onto رتبه/جوایز corrupts it
                    // (Endeavour's rank prose became part of the
                    // رتبه value). A short remainder keeps the old
                    // glue (it is usually a title fragment the clause
                    // was cut from).
                    if (plotLines.isEmpty()) {
                        plotLines += rest
                        inPlot = true
                    } else {
                        aboutLines += rest
                    }
                } else {
                    val last = fields.last()
                    // Round 43: a rating value is closed — a
                    // following line is never its continuation. The
                    // old code glued it on, and the rating
                    // truncation in the final assembly then deleted
                    // it (the 6068 awards line, the 824 quality
                    // prefix, the 1102 download line). A
                    // long/sentence-like line is prose; a short
                    // fragment after a rating is a rating annotation
                    // and is dropped.
                    if (last.label.startsWith("امتیاز")) {
                        if (looksLikeSentence(rest) || rest.length > 60) {
                            if (plotLines.isEmpty()) {
                                plotLines += rest
                                inPlot = true
                            } else {
                                aboutLines += rest
                            }
                        }
                    } else if (last.label in PEOPLE_LABELS &&
                        ("," in rest || "،" in rest ||
                            "درنقش" in rest || "در نقش" in rest ||
                            "ایفای نقش" in rest ||
                            isShortNamePart(rest, 6)) &&
                        // A one-token continuation, or one after a
                        // one-token tail, is a name wrapped across
                        // lines ("Steve" / "Carell, …"), not the
                        // next entry — space-join those.
                        rest.split(cachedRegex("""\s+""")).size >= 2 &&
                        last.value.substringAfterLast('،')
                            .trim().split(cachedRegex("""\s+""")).size >= 2
                    ) {
                        // Round 47: a continuation line under a
                        // people card is the next entry (the next
                        // name, the next "Name درنقش Role"), not a
                        // wrap of the previous one — join with the
                        // list separator, not a plain space, or the
                        // entries run together (Twenty, Reply 1988).
                        fields[fields.lastIndex] =
                            last.copy(value = "${last.value}، $rest")
                    } else if (last.label.startsWith("نام") &&
                        isNearDuplicateFaTitle(last.value, rest)
                    ) {
                        // Round 69: a bare line after a name card
                        // that only repeats the name in a near
                        // spelling (bare «اودیسه» after «نام فیلم:
                        // اديسه ادیسه», The Odyssey) is the same
                        // name again, not a continuation — gluing
                        // it produced «ادیسه ادیسه اودیسه».
                    } else {
                        val joined = "${last.value} $rest"
                        fields[fields.lastIndex] = last.copy(
                            value = if (last.label.startsWith("نام")) {
                                dedupeRepeatedFaTitle(joined)
                            } else {
                                joined
                            }
                        )
                    }
                }
                lastWasBlockBoundary = false
            } else {
                // Round 20: a first line that is a long sentence
                // (>120 chars, no label) is the plot, not a name
                // (Poirot's نام card held a whole description
                // paragraph). Round 21: any sentence-like first
                // line is the plot, whatever its length — a short
                // sentence is still not a title (Iron Lung shape).
                if (looksLikeSentence(rest) &&
                    !DESCRIPTION_LABEL_REGEX.containsMatchIn(rest)
                ) {
                    plotLines += rest
                    inPlot = true
                } else if (isPlaybackChrome(rest) || hasQualityDubSubMarkers(rest)) {
                    // Round 40: belt-and-braces with the chrome
                    // branch above — a leading unlabelled line that
                    // talks about کیفیت/دوبله/زیرنویس is provider
                    // chrome, never a title, so it is a note.
                    addNote(rest)
                } else {
                    fields += DescriptionField("نام", rest)
                }
                lastWasBlockBoundary = false
            }
            continue
        }
        val label = segment.label
        expectDubCast = false
        // Round 42 (P1): a held split-label fragment / pending value
        // is stale once a real labelled segment arrives — the label
        // it belonged to never gets its value from a later line, and
        // keeping it lets it complete against the plot prose after a
        // خلاصه label. (A split label whose second half is itself a
        // labelled segment, e.g. "نام" + "پارسی: X", is complete on
        // its own — the held fragment is just its first word.)
        pendingLabel = null
        pendingLabelValue = null
        // A fresh label ends the about block: only the null
        // segment(s) right after a درباره label belong to it.
        if (label !in ABOUT_LABELS) aboutLabelPending = false
        // Subtitle/dub availability is its own field wherever it
        // appears (round 16): the bare line trails the plot in most
        // descriptions, so it must NOT end the plot or join it — the
        // two prose lines that follow it in a few items still do.
        if (label == SUBTITLE_DUB_LABEL || label == "زیرنویس" || label == "دوبله") {
            var value = segment.text
            if (value.isEmpty()) {
                consumeNextValue()?.let { value = it }
            }
            // Round 42 (P4): a size text under a subtitle label
            // ("کیفیت 720 زیرنویس: 1.3--1.6 گیگابایت") is a
            // per-quality size, not a subtitle — the splitter put
            // the size after the زیرنویس label, and the subtitle
            // machinery would drop it entirely (no kind word).
            if (SIZE_ONLY_VALUE_REGEX.matches(value.trim())) {
                addField("حجم", value.trim(), currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 43: "دوبله 45 دقیقه" is a duration, not a
            // subtitle track — the duration is the content and
            // "دوبله" qualifies it (the episode is dubbed and 45
            // minutes long). Route the whole value to مدت زمان; the
            // old code kept only the bare kind word "دوبله" and
            // dropped the 45 minutes entirely.
            val dubDuration = when {
                label == "دوبله" &&
                    cachedRegex("""^[0-9۰-۹٠-٩]+\s*(?:دقیقه|ساعت(?:\s*(?:و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه)?)$""")
                        .matches(value.trim()) -> "دوبله ${value.trim()}"
                cachedRegex("""^دوبله\s+[0-9۰-۹٠-٩]+\s*(?:دقیقه|ساعت(?:\s*(?:و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه)?)$""")
                    .matches(value.trim()) -> value.trim()
                else -> null
            }
            if (dubDuration != null) {
                addField("مدت زمان", dubDuration, currentFilm)
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (batch 2): "زیرنویس اضافه شد" is an
            // announcement that subtitles were added, not a
            // subtitle track — it is a note ("زیرنویس فارسی فصل
            // اول اضافه شد" likewise).
            if ("اضافه شد" in value) {
                addNote(value.trim())
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (batch 2): "دارد (…)" under a subtitle
            // label means the track exists — the parenthetical is
            // a qualifier, not a reason to drop the track. Derive
            // the kind from the label: HardSub is a burned-in
            // (چسبیده) track; any other qualifier is kept on the
            // part ("زیرنویس پارسی (با متن ترانه)").
            val hasQualifier = cachedRegex("""^دارد\s*\(([^)]*)\)\s*$""").find(value.trim())
            if (hasQualifier != null) {
                val qualifier = hasQualifier.groupValues[1].trim()
                val kinds = when (label) {
                    "زیرنویس" -> listOf("زیرنویس")
                    "دوبله" -> listOf("دوبله")
                    else -> listOf("زیرنویس", "دوبله")
                }
                for (kind in kinds) {
                    val part = if (qualifier.equals("HardSub", ignoreCase = true)) {
                        "$kind چسبیده پارسی"
                    } else if (qualifier.isNotBlank()) {
                        "$kind پارسی ($qualifier)"
                    } else {
                        "$kind پارسی"
                    }
                    addSubtitlePart(part)
                }
                inPlot = false
                lastWasBlockBoundary = true
                continue
            }
            // Round 42 (P16): a bare "دارد" under a subtitle label
            // ("زیرنویس فارسی: دارد", 76x in the census) is a
            // statement that the subtitle/dub exists — it is not
            // content to drop. normalizeSubtitlePart returns null
            // for a bare "دارد" (it has no kind word), so answer
            // from the label itself.
            if (value.trim() == "دارد") {
                when (label) {
                    "زیرنویس" -> addSubtitlePart("زیرنویس پارسی")
                    "دوبله" -> addSubtitlePart("دوبله پارسی")
                    else -> {
                        addSubtitlePart("زیرنویس پارسی")
                        addSubtitlePart("دوبله پارسی")
                    }
                }
            } else if (value.isNotBlank()) {
                // Round 43: "دوبله فارسی <type> <title>" ("دوبله
                // فارسی مستند زندگی", Life) carries the title after
                // the track words — the title is content, not a
                // subtitle language, so it becomes a نام پارسی value
                // when no نام card already shows it.
                extractDubTitleFragment(value.trim())?.let { title ->
                    val alreadyShown = fields.any { f ->
                        f.label.startsWith("نام") && title in f.value
                    }
                    if (!alreadyShown) addField("نام پارسی", title, currentFilm)
                }
                // Round 42 (batch 2b): the label's kind is the
                // default for a kind-less qualifier+language part
                // ("چسبیده پارسی" under a زیرنویس label).
                val kind = when (label) {
                    "زیرنویس" -> "زیرنویس"
                    "دوبله" -> "دوبله"
                    else -> null
                }
                addSubtitleParts(fields, value.trim(), kind)
            }
            inPlot = false
            lastWasBlockBoundary = true
            continue
        }
        if (label == "صوت دوبله") {
            var value = segment.text
            if (value.isEmpty()) {
                consumeNextValue()?.let { value = it }
            }
            val text = value.trim()
            if (text.isNotBlank()) {
                if ("دارد" in text) addSubtitlePart("دوبله پارسی")
                else addSubtitleParts(fields, text, "دوبله")
            }
            inPlot = false
            lastWasBlockBoundary = true
            continue
        }
        if (label in ABOUT_LABELS) {
            if (segment.text.isNotBlank()) aboutLines += segment.text
            // The prose that follows on the next line(s) belongs to
            // this about block, not to the plot (Johnny Depp).
            aboutLabelPending = true
            inPlot = false
            continue
        }
        if (label in PLOT_LABELS) {
            inPlot = true
            val plotHead = LINK_META_REGEX.replace(segment.text.trim(), "").trim()
            if (plotHead.isNotEmpty()) plotLines += plotHead
            continue
        }
        if (label == LANGUAGE_LABEL) {
            var value = segment.text
            if (value.isEmpty()) {
                consumeNextValue()?.let { value = it }
            }
            // Only the dub/sub parts belong in the subtitle card;
            // bare language names stay in زبان (round 16 merged the
            // whole value, duplicating "دوبله پارسی" and swallowing
            // "روسی"/"انگلیسی" into the subtitle card).
            val (subtitleParts, remainder) = extractSubtitleFromLanguage(value.trim())
            subtitleParts.forEach { addSubtitlePart(it) }
            if (remainder.isNotBlank()) addField(LANGUAGE_LABEL, remainder)
            inPlot = false
            lastWasBlockBoundary = false
            continue
        }
        if (label == FILM_LABEL) {
            var value = segment.text
            if (value.isEmpty()) {
                consumeNextValue()?.let { value = it }
            }
            inPlot = false
            parseFilmBlockValue(value.trim())
            lastWasBlockBoundary = true
            continue
        }
        if (label == QUALITY_LABEL) {
            var value = segment.text
            if (value.isEmpty()) {
                consumeNextValue()?.let { value = it }
            }
            var text = extractEmbedded(value.trim(), currentFilm)
            text = stripSeparatorRuns(text)
            text = IMDB_LINK_FRAGMENT_REGEX.replace(text, "").trim()
            // Round 42 (batch 2): only a فصل marker directly
            // before the word "کیفیت" is a section header ("فصل
            // دوم کیفیت 720 (333--457 مگابایت)") — a season list
            // ("فصل اول و سوم و چهارم 720") IS the content (which
            // seasons the track covers) and must survive as a note,
            // and a marker after the quality ("کیفیت 720 فصل دوم")
            // is the same content. The blanket strip deleted the
            // first season of the list.
            text = cachedRegex("""فصل\s+(?:[0-9۰-۹٠-٩]+|اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم)\b(?=\s*کیفیت\b)""")
                .replace(text, " ").replace(cachedRegex("\\s+"), " ").trim()
            // A حجم-block continuation ("کیفیت 720x265 (184-----207
            // مگابایت)", Severance): the parenthesised size belongs
            // to the explicit-size matcher, not to a note — strip it
            // before tokenising, and skip the line entirely when
            // nothing but the size remains.
            // Round 42 (batch 2): the size is real data, and the
            // matcher does NOT claim all of them — same-token
            // collisions drop some (11140's زیرنویس 211–215,
            // 2318's dubbed 720 392–593) and items with no حجم
            // block at all (11718, 12912) have no matcher output,
            // so the size vanished entirely. Route the stripped
            // size to the حجم card, its home: claimed sizes then
            // appear on both the حجم card and their pill, exactly
            // like a plain حجم line's sizes.
            val sizeInParens = cachedRegex("""\([^)]*(?:مگابایت|گیگابایت|MB|GB)[^)]*\)""")
            sizeInParens.findAll(text).forEach { sizeMatch ->
                val sizeText = stripSeparatorRuns(
                    sizeMatch.value.trim().trim('(', ')').trim()
                ).trim()
                if (sizeText.isNotEmpty()) addField("حجم", sizeText, currentFilm)
            }
            text = sizeInParens.replace(text, " ").replace(cachedRegex("\\s+"), " ").trim()
            // Round 42 (P4): a per-quality حجم line reaches here as
            // a کیفیت segment ("حجم کیفیت 720 دوبله: 535 مگابایت--
            // 1.6 گیگابایت", "کیفیت 720 زیرنویس: 1.3--1.6 گیگابایت"):
            // the sizes after the colon belong to the حجم matcher
            // (which reads them off the raw line) and to the حجم
            // card, not to the کیفیت pills and never to a note —
            // move the tail to حجم and strip it before tokenising.
            QUALITY_SIZE_TAIL_REGEX.find(text)?.let { tailMatch ->
                addField("حجم", tailMatch.value.substringAfter(':').trim(), currentFilm)
                text = text.removeRange(tailMatch.range)
                    .replace(cachedRegex("\\s+"), " ").trim()
            }
            if (text.isBlank()) {
                inPlot = false
                lastWasBlockBoundary = false
                continue
            }
            // Round 42 (P16): a کیفیت value that IS only a size
            // ("کیفیت: 837 مگابایت") is a حجم value, not a note and
            // not a quality pill — the size is real data and the
            // حجم card is its home.
            if (SIZE_ONLY_VALUE_REGEX.matches(text.trim())) {
                addField("حجم", text.trim(), currentFilm)
                inPlot = false
                lastWasBlockBoundary = false
                continue
            }
            // Round 43: a bare size range inside a MIXED کیفیت value
            // ("کیفیت 480 زیرنویس 587------740 مگابایت", "حجم:کیفیت
            // 480 دوبله 187---200 مگابایت") belongs to the حجم card,
            // not to the pills and never to a note — the size matcher
            // drops same-token collisions (the 480 pill already
            // claimed another range), so route it to حجم here, the
            // same treatment as the parenthesised sizes above. This
            // runs AFTER the SIZE_ONLY check above on purpose: a pure
            // size list ("453 + 673 + 906 مگابایت") goes wholly to
            // حجم there, and stripping one size out of it first
            // would break that match. The paren and colon-tail sizes
            // are already stripped from the text, so they cannot
            // match twice. A space-separated pair of known qualities
            // ("480 720 مگابایت") is two pills plus a stray unit, not
            // a size range — skip it and leave it in the text for the
            // tokeniser; a dash range is unambiguous and always kept.
            // Only the kept matches are removed from the text (a
            // blanket replace would delete a skipped quality pair
            // too).
            val keptSizeRanges = mutableListOf<IntRange>()
            BARE_SIZE_IN_QUALITY_REGEX.findAll(text).forEach { sizeMatch ->
                val raw = sizeMatch.value.trim()
                val sizeText = stripSeparatorRuns(raw).trim()
                if (sizeText.isEmpty()) return@forEach
                if (!raw.any { it in "-–—" }) {
                    val nums = cachedRegex("""[0-9۰-۹٠-٩]+""").findAll(raw)
                        .map { it.value }.toList()
                    if (nums.size >= 2 && nums.take(2).all { qualityNumberOf(it) != null }) {
                        return@forEach
                    }
                }
                addField("حجم", sizeText, currentFilm)
                keptSizeRanges += sizeMatch.range
            }
            if (keptSizeRanges.isNotEmpty()) {
                var cleaned = text
                for (range in keptSizeRanges.sortedByDescending { it.first }) {
                    cleaned = cleaned.removeRange(range)
                }
                text = cleaned.replace(cachedRegex("\\s+"), " ").trim()
            }
            val (tokens, prose) = extractQualityTokensWithProse(text)
            if (tokens.isEmpty()) {
                // No quality token at all: this is prose mislabelled
                // as کیفیت — a note, not a quality pill. A format
                // statement inside it still becomes the فرمت card.
                // Round 20: a lone release tag ("کیفیت: dvdrip",
                // Secret Army) is a format, not a note either.
                formatFromProse(text)?.let { addField("فرمت", it) }
                if (RELEASE_FORMAT_TAG_REGEX.matches(text.trim())) {
                    addField("فرمت", text.trim().lowercase())
                } else if (RELEASE_TAG_WORDS_ONLY_REGEX.matches(text.trim())) {
                    // Round 42 (batch 2): "بلوری BluRay" — only
                    // release-tag words, so the whole value is the
                    // format; keep the original words (بلوری stays).
                    addField("فرمت", text.trim())
                } else if (text.isNotBlank() && !FORMAT_ONLY_PROSE_REGEX.matches(text)) {
                    addNote(text)
                }
            } else {
                if (prose != null) {
                    formatFromProse(prose)?.let { addField("فرمت", it) }
                    // Round 43: prose that is only release-tag words
                    // ("بلوری") is a format statement, not a note —
                    // the tokens.isEmpty() branch above already
                    // routes it to فرمت; the same prose beside a
                    // real token ("بلوری 720p", Chaplin) was still
                    // becoming a یادداشت.
                    if (RELEASE_TAG_WORDS_ONLY_REGEX.matches(prose.trim())) {
                        addField("فرمت", prose.trim())
                    } else if (!FORMAT_ONLY_PROSE_REGEX.matches(prose)) addNote(prose)
                }
                // Round 43: store only the quality tokens, not the
                // raw text — the raw text carries prose ("480 این
                // فیلم دارای فرمت ام پی فور است و با 30 ثانیه لود
                // پخش می شود", Iron Giant) that the کیفیت card then
                // shows as a pill. The size matcher reads the raw
                // description, not this value, so nothing is lost;
                // the card renders the same pills via
                // parseQualityDisplayTokens.
                addField(QUALITY_LABEL, tokens.distinct().joinToString(" "), currentFilm)
            }
            inPlot = false
            lastWasBlockBoundary = false
            continue
        }
        if (inPlot) {
            // A real field after the plot ("وضعیت سریال: درحال پخش"
            // trails the plot in some descriptions) ends the plot.
            inPlot = false
        }
        var value = segment.text
        if (value.isEmpty()) {
            // Value on the next segment, unless that segment is another
            // label (e.g. "کارگردان :" followed by "بازیگران : …") —
            // or prose (round 42 P1: consumeNextValue refuses it).
            consumeNextValue()?.let { value = it }
        }
        // Round 20: a حجم value that is only a فصل marker ("حجم:
        // فصل اول", One Punch Man) is a section header for the
        // sizes that follow, not a size — no حجم card, and the
        // marker itself is not content to keep as a note either
        // (same structural-chrome rule as the link-meta lines).
        if (label.startsWith("حجم") &&
            FASIL_MARKER_REGEX.replace(value.trim(), "").trim().isEmpty()
        ) {
            lastWasBlockBoundary = false
            continue
        }
        // Round 42 (P4): a حجم value that is only a quality/kind
        // marker ("کیفیت 720 دوبله", from "حجم کیفیت 720 دوبله:
        // 535 مگابایت--1.6 گیگابایت" — the splitter puts the marker
        // under حجم and the sizes under کیفیت) is the same kind of
        // section header: the sizes that follow carry the data, and
        // a حجم card reading "کیفیت 720 دوبله" is a wrong display.
        // The unit guard keeps a real size ("720 مگابایت") intact.
        if (label.startsWith("حجم") &&
            VOLUME_MARKER_ONLY_REGEX.matches(value.trim()) &&
            !cachedRegex("""مگابایت|گیگابایت|کیلوبایت|ترابایت|MB|GB|KB|TB""", RegexOption.IGNORE_CASE)
                .containsMatchIn(value)
        ) {
            lastWasBlockBoundary = false
            continue
        }
        var text = stripSeparatorRuns(value.trim())
        text = IMDB_LINK_FRAGMENT_REGEX.replace(text, "").trim()
        if (text.isNotBlank()) {
            text = extractEmbedded(text, currentFilm)
            if (text.isNotBlank()) splitPlotOrAbout(label, text, currentFilm)
        }
        lastWasBlockBoundary = false
    }
    // A ranking badge / awards / search hint / note appended to the
    // last plot sentence on the SAME line ("... . جزء 250 فیلم برتر
    // با رتبه 81") is stripped the same way — the whole-line check
    // above only catches them on their own line. Loops so stacked
    // junk lines (badge, then hint) are all removed; the plot
    // sentence before the clause is kept.
    while (plotLines.isNotEmpty()) {
        val last = plotLines.last()
        var rest = extractEmbedded(last, null)
        SEARCH_HINT_CLAUSE_REGEX.find(rest)?.let { hint ->
            addHintNote(rest.substring(hint.range.first).trim())
            rest = rest.substring(0, hint.range.first).trim()
        }
        NOTE_LINE_REGEX.find(rest)?.let { noteMatch ->
            if (noteMatch.range.first == 0) {
                val noteText = rest.substring(noteMatch.range.last + 1).trim()
                    .trimStart(':', '：', '﹕', '∶', '*', ' ').trim()
                if (noteText.isNotBlank()) addNote(noteText)
                rest = rest.substring(0, noteMatch.range.first).trim()
            }
        }
        if (rest == last) break
        if (rest.isBlank()) plotLines.removeAt(plotLines.lastIndex)
        else plotLines[plotLines.lastIndex] = rest
    }
    // Round 20: awards at the START of the plot ("برنده 3 اسکار. 3
    // بار برنده جایزه و دو بار نامزد دریافت جایزه.", Sunrise — the
    // first lines of the plot paragraph, not a labelled field): the
    // extractor only ever ran over labelled field values, so the
    // passage stayed in the plot. Extract it to جوایز (and any
    // ranking clause to رتبه); the rest of the plot stays plot.
    // Never deleted — the plot card keeps everything else.
    if (plotLines.isNotEmpty()) {
        val first = plotLines[0]
        val cleaned = extractEmbedded(first, null)
        if (cleaned != first) {
            if (cleaned.isBlank()) plotLines.removeAt(0)
            else plotLines[0] = cleaned
        }
    }
    // Round 20: the plot's first line may open with the title as
    // its subject ("فرار از زندان داستان این مجموعهٔ…", Prison
    // Break; "Poirot هرکول پوآرو یک مجموعهٔ…", Poirot) — the title
    // is already in the نام card, so the plot should start with
    // the sentence, not the name. Strip a leading run of exact
    // title parts (a نام value, a " – " side of one, a side minus
    // a leading kind word, or the last Latin word of a side) when
    // what remains is still a long sentence. All pieces must come
    // from one نام value, and at least two words must be stripped,
    // so a plot that merely starts with a word from the title is
    // never touched.
    if (plotLines.isNotEmpty()) {
        val nameValues = fields.filter { it.label.startsWith("نام") }
            .map { it.value.trim() }.filter { it.isNotEmpty() }
        for (value in nameValues) {
            val parts = mutableSetOf<String>()
            parts += value
            val kindStripped = value
                .replace(cachedRegex("""^(سریال|فیلم|انیمیشن|مستند|مجموعه)\s+"""), "").trim()
            if (kindStripped.isNotEmpty()) parts += kindStripped
            for (side in value.split(cachedRegex("""\s*[–—-]\s*"""))) {
                val s = side.trim()
                if (s.isEmpty()) continue
                parts += s
                val sideStripped = s
                    .replace(cachedRegex("""^(سریال|فیلم|انیمیشن|مستند|مجموعه)\s+"""), "").trim()
                if (sideStripped.isNotEmpty()) parts += sideStripped
                val lastWord = s.split(cachedRegex("""\s+""")).lastOrNull().orEmpty()
                    .trim(',', '.', ':', '؛')
                if (lastWord.length >= 4 &&
                    lastWord.all { it in 'A'..'Z' || it in 'a'..'z' }
                ) {
                    parts += lastWord
                }
            }
            val ordered = parts.filter { it.isNotEmpty() }.sortedByDescending { it.length }
            var rest = plotLines[0].replace(cachedRegex("""\s+"""), " ").trim()
            val before = rest
            var stripped = false
            repeat(3) {
                val part = ordered.firstOrNull { rest.startsWith("$it ") } ?: return@repeat
                rest = rest.removePrefix(part).trim()
                stripped = true
            }
            val strippedChars = before.length - rest.length
            if (stripped && before.substring(0, strippedChars).trim()
                    .split(cachedRegex("""\s+""")).size >= 2 &&
                rest.length >= 40 &&
                cachedRegex(""" است | می|،|\.""").containsMatchIn(rest)
            ) {
                // Round 40: stripping the title head can leave a
                // dangling separator behind ("رایا و آخرین اژدها ،
                // نام فیلمی…" -> "، نام فیلمی…") — a sentence never
                // starts with one, so trim it.
                plotLines[0] = rest.trimStart('،', ',', ' ').trim()
                break
            }
        }
    }
    // Round 43: fragments rescued from مدت values by
    // extractDurationSideFragments (awards, years, qualities,
    // brands, prose) — collected during the loop below and added
    // to their own cards after it, via mergeDescriptionField.
    val durationSideFragments = mutableListOf<Pair<String, String>>()
    // Post-process every field: pull a trailing rating out of a name
    // value ("American Beauty 8.3/10" -> نام + امتیاز), normalise
    // HH:MM:SS durations to minutes, split a prose tail out of a
    // short field (title+year+plot, duration+plot), and strip spaces
    // around "/" in rating values ("8.1 / 10" -> "8.1/10", so the
    // LTR block renders it as one unit).
    for (field in fields.toList()) {
        val idx = fields.indexOf(field)
        if (idx < 0) continue
        var value = field.value
        // Round 45: a generic نام card is renamed to the proper
        // title field for its script (نام اصلی / نام پارسی) once
        // its value is cleaned — see the نام block below.
        var effectiveLabel = field.label
        // Round 41: a field value never starts or ends with a list
        // separator or a stray zero-width char (see
        // stripStrayZeroWidth — the provider's "label:‌ value"
        // shape puts a lone ZWNJ at the head of 40 values in the
        // fresh sample, and one فرمت value's ZWNJ + comma displayed
        // as a trailing "mkv ,"). A detached "+" is stripped only
        // when the value already joins with " + " (Avengers
        // Endgame's حجم ends "… 3.5 گیگابایت +") — a bare
        // "Disney+"/"Apple TV+" is the brand name, not a joiner.
        value = stripStrayZeroWidth(value).trim()
            .replace(cachedRegex("""^[\s،,؛;|/]+"""), "")
            .replace(cachedRegex("""[\s،,؛;|/]+$"""), "").trim()
        if (" + " in value) {
            value = value.replace(cachedRegex("""^\+\s*"""), "")
                .replace(cachedRegex("""\s*\+$"""), "").trim()
        }
        // Round 42 (P13): a detached "+" at either end ("+ 16" in
        // an age card) is provider noise — an attached "Disney+" is
        // the brand name and is kept; doubled list separators
        // (",,,,,,", "، ،") collapse to one.
        value = value.replace(cachedRegex("""^\+\s+"""), "")
            .replace(cachedRegex("""\s+\+$"""), "")
            .replace(cachedRegex("""[،,](?:\s*[،,])+"""), "، ")
            .replace(cachedRegex("""؛(?:\s*؛)+"""), "؛ ").trim()
        if (field.label.startsWith("نام")) {
            // Release tags and a leading bare digit ("4 rocky iv
            // 1985", Rocky IV) are not part of the title. Round 40
            // (revised — the first version only guarded a bare-year
            // remainder and still stripped real numeric titles):
            // a leading number is part of the title far more often
            // than a release tag ("68 Whiskey", "25 Years of You",
            // "100 Cooks", "7 Dogs", "12 Oz Mouse", "500 Miles",
            // "23 000 Lives" — 20 numeric titles in the 3,600-item
            // sample, every one a real title, and the strip showed
            // "Whiskey" / "Dogs" / "000 Lives" as the name). Strip
            // it only when there is positive evidence it duplicates
            // the title: a SINGLE leading digit, on a value that
            // ends with a year, whose remainder contains the Roman
            // numeral of that digit ("4 rocky iv 1985" — "iv" IS
            // 4). "8 Mile 2002" keeps its 8; "11 2017" keeps its
            // 11 (two digits, and the remainder would be just the
            // year).
            value = stripReleaseTags(value)
            val digitMatch = cachedRegex("""^\s*([0-9۰-۹٠-٩])\s+(.*)$""", RegexOption.DOT_MATCHES_ALL)
                .find(value)
            if (digitMatch != null) {
                val digit = asciiDigits(digitMatch.groupValues[1]).toIntOrNull()
                val rest = digitMatch.groupValues[2].trim()
                val endsWithYear = cachedRegex("""(?:19|20)\d{2}\s*$""")
                    .containsMatchIn(asciiDigits(rest))
                val restIsBareYear = cachedRegex("""^(?:19|20)\d{2}$""")
                    .matches(asciiDigits(rest))
                val roman = digit?.let { ROMAN_NUMERALS[it] }
                val restWords = rest.lowercase()
                    .split(cachedRegex("""[^a-z]+""")).filter { it.isNotEmpty() }.toSet()
                if (digit != null && endsWithYear && !restIsBareYear &&
                    roman != null && roman in restWords
                ) {
                    value = rest
                }
            }
            // Round 20: a Persian–Latin hyphen join ("بام-Fiddler on
            // the Roof", Fiddler) renders the hyphen as a tatweel
            // "ـ" between the scripts — split the join at parse
            // time; the tatweel is the rendering symptom.
            value = value.replace(cachedRegex("""([\u0600-\u06FF])-([\p{IsLatin}])"""), "$1 $2")
                .replace(cachedRegex("""([\p{IsLatin}])-([\u0600-\u06FF])"""), "$1 $2")
            value = splitConcatenatedLatinNames(value)
            // A name value that IS just a rating ("8.7/10", Cuckoo)
            // is the rating, not a name.
            if (cachedRegex("""^[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*/\s*10\s*$""").matches(value)) {
                mergeDescriptionField(fields, RATING_LABEL, value)
                fields.removeAt(idx)
                continue
            }
            val ratingMatch = RATING_AT_END_REGEX.find(value)
            if (ratingMatch != null && ratingMatch.groupValues[1].isNotBlank()) {
                val rating = ratingMatch.groupValues[2]
                    .replace('٫', '.')
                    .replace(cachedRegex("""\s*/\s*"""), "/").trim()
                mergeDescriptionField(fields, RATING_LABEL, rating)
                value = stripReleaseTags(ratingMatch.groupValues[1].trim())
                    .replace(cachedRegex("""^\s*[0-9۰-۹٠-٩]+\s+"""), "").trim()
            }
            // Round 45: a label fragment inside the name value
            // ("نام برزیلی : Central do Brasil", "نام فیلم La
            // Strada", "نام اصلیVishwaroopam", "Birds of Prey …
            // نام اصلی", "Enter the Fat Dragon نام صای") is the
            // label the title arrived under, not title text.
            // Only known label phrases strip, so a real title
            // starting with نام ("نام من خان است") survives.
            value = value
                .replace(
                    cachedRegex("""^نام\s+(?:اصلی|پارسی|فارسی|فیلم|سریال|انیمیشن|انیمه|اثر|دیگر)\s*[:：]?\s+"""), ""
                )
                .replace(cachedRegex("""^نام\s+\S+\s*[:：]\s*"""), "")
                .replace(cachedRegex("""^نام\s+(?:اصلی|پارسی|فیلم)(?=[\p{IsLatin}])"""), "")
                .replace(
                    cachedRegex("""\s+نام\s+(?:اصلی|پارسی|فارسی|فیلم|صای)\s*$"""), ""
                )
                .trim()
            // Round 45: a scraped web-header tail glued onto the
            // title ("La La Land 18 تیر 1398 0 نظر 417 بازدید" —
            // post date + comment count + view count from the
            // source site) is chrome, not title text. Census: the
            // نظر/بازدید shape occurs once in 13,014 items, but the
            // strip is shape-based, never per-title.
            value = value
                .replace(
                    cachedRegex(
                        """\s+[0-9۰-۹]{1,2}\s+(?:فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند)\s+1[34][0-9۰-۹]{2}\s+[0-9۰-۹]+\s+نظر\s+[0-9۰-۹]+\s+بازدید\s*$"""
                    ), ""
                )
                .replace(
                    cachedRegex("""\s+[0-9۰-۹]+\s+نظر\s+[0-9۰-۹]+\s+بازدید\s*$"""), ""
                )
                .trim()
            // Round 96: a label phrase where the title belongs
            // ("نام پارسی: عنوان اصلی برنامه") is not a title —
            // the card goes away and the real title (a repeated
            // نام پارسی / نام پارسی سریال line, deduped below)
            // stands alone. A label glued in front of the real
            // title strips instead.
            value = stripLeadingNameLabelPhrase(value)
            if (isNameLabelPhrase(value)) value = ""
            // Round 96: a Persian name polluted with a description
            // sentence and/or a native-script tail ("نام پارسی:
            // برزرک داستان گاتس … ベルセルク") truncates at the
            // sentence/label/script boundary; the prose tail is
            // plot text, not title text. Latin+Persian mixed
            // values keep their shape for the split below (only
            // the other-script tail strips there).
            if (value.isNotBlank() && hasPersianScript(value)) {
                val isPersianNameLabel = field.label == "نام پارسی" ||
                    field.label == "نام فارسی" ||
                    field.label == "نام پارسی فیلم" ||
                    field.label == "نام پارسی سریال"
                value = truncateNameAtOtherScript(value)
                if ((isPersianNameLabel && !hasLatinScript(value)) || !hasLatinScript(value)) {
                    val (head, tail) = splitNameSentenceTail(value)
                    if (tail != null && tail !in plotHeadLines &&
                        plotLines.none { tail in it }
                    ) {
                        plotHeadLines += tail
                    }
                    value = head
                }
                if (isNameLabelPhrase(value)) value = ""
            }
            // Round 21 (E) + round 45: the English/original title
            // and the Persian title each sit in their own field —
            // نام اصلی / نام پارسی (سریال variants for series
            // labels) — never mixed in one نام card ("The Big
            // Short، رکود بزرگ", "لوگان Logan", "Hardcore Henry
            // هنری سرسخت"). A generic نام/نام فیلم/نام سریال card
            // is renamed to the proper field for its script; a
            // mixed value splits (see splitMixedTitle). نام دیگر
            // cards are alternate-title lists and keep their
            // label and value as the provider wrote them.
            val genericNameLabels = setOf(
                "نام", "نام فیلم", "نام سریال", "نام انیمیشن", "نام انیمه", "نام اثر"
            )
            val isSeriesName = field.label == "نام سریال" ||
                field.label == "نام اصلی سریال" || field.label == "نام پارسی سریال"
            val latinLabel = if (isSeriesName) "نام اصلی سریال" else "نام اصلی"
            val persianLabel = if (isSeriesName) "نام پارسی سریال" else "نام پارسی"
            if (field.label in genericNameLabels ||
                field.label == "نام پارسی" || field.label == "نام فارسی" ||
                field.label == "نام پارسی فیلم" || field.label == "نام پارسی سریال" ||
                field.label == "نام اصلی" || field.label == "نام اصلی فیلم" ||
                field.label == "نام اصلی سریال"
            ) {
                val mixed = splitMixedTitle(value)
                if (mixed != null) {
                    val (persianParts, latinParts) = mixed
                    val persianText = persianParts.joinToString("، ")
                    val latinText = latinParts.joinToString("، ")
                    // A junk Persian fragment after an original
                    // title ("Death Note نام های دیگر", "The Big
                    // Year امایلز") is a heading/fragment, not a
                    // Persian title — splitting it would mint a
                    // wrong نام پارسی card, so the value stays.
                    // Round 96: a bare year is not a Persian title
                    // part ("نام دیگر: Berserk ۲۰۱۶" must not mint
                    // "۲۰۱۶" into نام پارسی).
                    val persianIsYearOnly = persianText.isNotBlank() &&
                        persianText.none { it.isLetter() }
                    val persianIsJunk = persianIsYearOnly ||
                        field.label.startsWith("نام اصلی") &&
                        (persianText.split(cachedRegex("""\s+""")).size < 2 ||
                            persianText in setOf("نام های دیگر", "نام دیگر", "سایر عناوین"))
                    // Round 70: some mixed values are ONE title,
                    // not two titles side by side — a partial
                    // translation whose subject stayed Latin
                    // ("نام پارسی سریال: Blackadder می رود",
                    // Blackadder Goes Forth, verified live) or a
                    // short title with an embedded run
                    // ("هانتر x هانتر", "لارا کرفت: Tomb Raider -
                    // گهواره زندگی"). Splitting those mints a
                    // fragment نام پارسی card ("می رود") and a
                    // wrong-field Latin fragment in نام اصلی, so
                    // the provider's whole value stays in the
                    // نام پارسی card. Two complete titles still
                    // split into their own fields as before.
                    val keepWholeMixed = isSingleMixedTitle(
                        value, persianText,
                        hasOriginalCard = fields.any {
                            it !== field && (it.label == latinLabel ||
                                it.label == "نام اصلی" ||
                                it.label == "نام اصلی سریال")
                        }
                    ) && (persianLabel == field.label ||
                        fields.none { it !== field && it.label == persianLabel })
                    if (!persianIsJunk) {
                        when {
                            keepWholeMixed -> {
                                effectiveLabel = persianLabel
                            }
                            looksLikeSentence(persianText) -> {
                                // The Persian side is prose, not a
                                // title: it goes to the plot and
                                // the Latin title stands alone.
                                plotHeadLines += persianText
                                value = latinText
                                effectiveLabel = latinLabel
                            }
                            field.label.startsWith("نام اصلی") -> {
                                mergeDescriptionField(fields, persianLabel, persianText)
                                value = latinText
                                effectiveLabel = latinLabel
                            }
                            else -> {
                                mergeDescriptionField(fields, latinLabel, latinText)
                                value = persianText
                                effectiveLabel = persianLabel
                            }
                        }
                    }
                } else if (field.label in genericNameLabels ||
                    field.label == "نام فارسی" || field.label == "نام پارسی فیلم" ||
                    field.label == "نام اصلی فیلم"
                ) {
                    // Single-script generic card: rename to the
                    // proper field. A value with neither script
                    // (a bare year/number) keeps its label.
                    effectiveLabel = when {
                        hasLatinScript(value) && !hasPersianScript(value) -> latinLabel
                        hasPersianScript(value) && !hasLatinScript(value) -> persianLabel
                        else -> field.label
                    }
                }
                // Renaming onto an existing card of the same label
                // merges into it instead of duplicating the card.
                if (effectiveLabel != field.label && value.isNotBlank() &&
                    fields.any { it !== field && it.label == effectiveLabel }
                ) {
                    mergeDescriptionField(fields, effectiveLabel, value)
                    value = ""
                }
            }
            // Round 21 (E): a sentence in a نام value is not a name
            // (Iron Lung shape) — keep a short title head if there
            // is one, route the sentence to the plot.
            if (value.isNotBlank() && looksLikeSentence(value)) {
                val (head, sentence) = splitSentenceOutOfName(value)
                if (sentence != null) {
                    plotHeadLines += sentence
                    value = head
                }
            }
        }
        // Round 45: a short Persian فیلم card that is just the
        // film's Persian title (+ year) — "فیلم : لا لا لند 2016"
        // — is the نام پارسی value when no نام پارسی card exists,
        // so the two titles sit in their proper fields. Narrow by
        // shape: Persian-only, short, no list separators, not a
        // junk heading word ("مشخصات", "معرفی", "دانلود"), and no
        // existing نام پارسی/نام فارسی card (a multi-film block's
        // فیلم attribution stays فیلم). The year stays in the
        // value, as provider نام values often carry it.
        if (field.label == FILM_LABEL && value.length in 2..40 &&
            hasPersianScript(value) && !hasLatinScript(value) &&
            !cachedRegex("""[،,؛;|]""").containsMatchIn(value) &&
            value.trim() !in setOf(
                "مشخصات", "معرفی", "دانلود", "بیشتر در مورد", "رباره", "درباره"
            ) &&
            fields.none {
                it.label == "نام پارسی" || it.label == "نام فارسی" ||
                    it.label == "نام پارسی فیلم"
            }
        ) {
            effectiveLabel = "نام پارسی"
        }
        // Round 43: the bare "مدت" label (57 movies) is the same field
        // as "مدت زمان" — it gets the same value normalisation.
        if (field.label == DURATION_LABEL || field.label == "مدت") {
            // Round 20: strip a single pair of surrounding parens
            // ("(۵۰ دقیقه)", Dexter — balanceParens keeps matched
            // pairs, but a duration value is never parenthesised
            // content) and normalise میانگین / word-hour phrasings
            // (see normalizeDurationValue).
            value = value.trim().removeSurrounding("(", ")").trim()
            // Round 43: a مدت value may carry a non-duration
            // fragment glued onto it (a bare awards line, a typo
            // date label, a quality in parens, a brand, a prose
            // tail). The normalisation below would drop that
            // fragment; extract it first and route it to its own
            // card (see extractDurationSideFragments), so nothing
            // is lost.
            val (durationPart, sideFragments) = extractDurationSideFragments(value)
            durationSideFragments += sideFragments
            value = durationPart
            normalizeDurationValue(value)?.let { value = it }
        }
        if (field.label.startsWith("زبان")) {
            // Round 42 (batch 2): "زبان اصلی" is the original
            // language, not a placeholder — it stays as the زبان
            // value. The old strip deleted the language (and left
            // a doubled separator behind when it sat between two
            // list parts: "فارسی، ، انگلیسی").
            value = value.replace(cachedRegex("""[+،,|]\s*$"""), "")
                .replace(cachedRegex("""^\s*[+،,|]\s*"""), "").replace(cachedRegex("\\s+"), " ").trim()
        }
        if (field.label.startsWith("ستارگان") || field.label.startsWith("بازیگران") ||
            field.label.startsWith("کارگردان") || field.label.startsWith("صداپیشگان") ||
            field.label.startsWith("نویسنده") || field.label.startsWith("تهیه") ||
            field.label.startsWith("سازندگان") || field.label.startsWith("عوامل") ||
            field.label.startsWith("مترجم") || field.label.startsWith("مدیر")
        ) {
            // Round 20: the provider concatenates Latin names with
            // no separator ("PaulsonAlfred", "ThompsonDaniel",
            // Ratched) — split at lowercase→Uppercase transitions.
            // Round 21 (J): group the resulting token run into
            // Firstname Lastname pairs ("Vince VaughnSkyler
            // Gisondo…", The Binge).
            value = splitConcatenatedLatinNames(value)
            value = groupCastNamePairs(value)
        }
        if (field.label.startsWith("فرمت")) {
            value = normalizeFormatValue(value)
        }
        if (field.label.startsWith("حجم")) {
            // Round 43: a حجم value built by gluing a continuation
            // line ("قسمت اول )874 مگابایت)", Kurulus Osman)
            // bypasses mergeDescriptionField, so its stray parens
            // never got balanceParens — the card read "قسمت اول
            // )874 مگابایت)". Matched pairs are untouched.
            value = balanceParens(value)
        }
        if (field.label.startsWith("سال") || field.label.startsWith("تاریخ")) {
            // "تاریخ انتشار: سال 1948" (Rope) / "سال تولید: 2010
            // میلادی" (Inception) / "سال2017" (Lego Batman, no
            // space after سال): the label word and the era word are
            // not part of the value.
            value = value.replace(cachedRegex("""^سال\s*"""), "")
                .replace(cachedRegex("""\s*میلادی\s*$"""), "").trim()
            // Round 20: a dangling range dash ("سالهای پخش: ۲۰۰۹-",
            // Life — the raw trailing dash bidi-mirrors to a leading
            // "-2009" on display) is not a range: strip it and
            // render the single year. A single year in سالهای پخش
            // (Dexter "2006") has no end year in any live data — it
            // is rendered as-is, never with an invented end year.
            value = value.replace(cachedRegex("""\s*[-–—]\s*$"""), "")
                .replace(cachedRegex("""^\s*[-–—]\s*"""), "").trim()
        }
        if (field.label.startsWith("محصول")) {
            value = value.replace(cachedRegex("""^کشور\s+"""), "").trim()
        }
        if (field.label.startsWith("امتیاز")) {
            // Round 20 (C): "N از 10" -> "N/10" in Latin digits.
            // The old code only ever stripped spaces around "/" and
            // left "8.6 از 10" (ASCII digits, Money Heist / GoT /
            // Fiddler / Paradiso / Chernobyl / One Punch Man) in the
            // card, where bidi rendering garbled it to "8.6 10 از".
            // A Persian-digit "۸٫۶ از ۱۰" never garbled only because
            // the header-rating comparison parsed it as null (no
            // digit conversion before toDoubleOrNull) and fell back
            // to the clean field value (Poirot / Ozark) — the two
            // bugs cooperated to hide each other. Normalise here,
            // and convert digits to Latin before any parsing.
            // Round 42: the "10" needs a digit boundary after it —
            // "88 از 100" (Taboo) matched "10" as a prefix of
            // "100" and became "88/10".
            val az10 = cachedRegex("""([0-9۰-۹٠-٩]+(?:[.,٫][0-9۰-۹٠-٩]+)?)\s*از\s*(?:10|۱۰)(?![0-9۰-۹٠-٩])""")
                .find(value)
            if (az10 != null) {
                val num = asciiDigits(az10.groupValues[1]).replace('٫', '.').replace(',', '.')
                value = (value.substring(0, az10.range.first) + "$num/10" +
                    value.substring(az10.range.last + 1)).trim()
            }
            // U+066B "٫" is an Arabic decimal separator, but the app
            // font renders it like "/" — "۸٫۷" read as "۸/۷"
            // (Matrix). Normalise it to "." before any parsing.
            value = value.replace('٫', '.')
            // Reversed "10/7.0" / "10/5.5" / "۱۰/6.7" (Malang):
            // a /10 rating with 10 first and a valid decimal second
            // is the provider writing the fraction backwards — read
            // it as "7.0/10". The numerator accepts Persian digits
            // (round 42: the old ASCII-only "10" never matched "۱۰").
            // Unanchored at the start: a leaked title in front of
            // the rating ("Malang ۱۰/6.7") must not leave the
            // reversed fraction for the bare-decimal fallback below
            // to turn into "10/6.7/10".
            value = cachedRegex("""(^|[^\d])(?:10|۱۰)\s*/\s*([0-9۰-۹٠-٩]+(?:[.,٫][0-9۰-۹٠-٩]+)?)\s*$""")
                .replace(value) { m ->
                    "${m.groupValues[1]}${asciiDigits(m.groupValues[2]).replace('٫', '.').replace(',', '.')}/10"
                }
            // Round 42 (P7): a doubled first digit ("77/10",
            // Doctor Strange — the provider typed the rating twice)
            // is a "7.7/10" typo; "10/10" is a real score and is
            // left alone. Unanchored like the reversed fix above:
            // the typo line is usually "امتیاز فیلم: 77/10", whose
            // value reaches here as "فیلم: 77/10".
            // Round 42 (batch 2): the prefix class must exclude
            // decimal separators — "7.37/10" matched "37/10" after
            // the decimal point and became "3.7/10".
            value = cachedRegex("""(^|[^\d.,٫/])([0-9۰-۹٠-٩])([0-9۰-۹٠-٩])/10$""").replace(value) { m ->
                val pre = m.groupValues[1]
                val d1 = asciiDigits(m.groupValues[2])
                val d2 = asciiDigits(m.groupValues[3])
                if (d1 == "1" && d2 == "0") m.value else "$pre$d1.$d2/10"
            }
            value = value.replace(cachedRegex("""(\d)\s*/\s*(\d)"""), "$1/$2")
            // A bare "9.3 از" (Shawshank: the "10" is missing in the
            // raw text itself) gets its "/10" like a bare decimal.
            value = value.replace(
                cachedRegex("""^([0-9۰-۹٠-٩]+[.,][0-9۰-۹٠-٩]+)\s*از\s*$"""), "$1 از 10"
            )
            // A rating field must hold only the rating: a title
            // leaked in front of it ("Incendies 8.3/10") or a
            // leading invisible char is dropped, and a bare decimal
            // ("8.1", "7.110" = "7.1/10" with the slash lost) gets
            // its "/10". A "میانگین رای …" suffix after the rating
            // is kept.
            // Round 20 (E39): keep ONLY the rating ("7.4/10
            // Ratched" -> "7.4/10") — the old substring kept
            // everything after the rating too, so a bare title line
            // appended to the rating value survived in the card.
            RATING_VALUE_REGEX.find(value)?.let { ratingMatch ->
                val after = value.substring(ratingMatch.range.last + 1).trim()
                    // Round 42 (batch 2): the vote-count suffix may
                    // start with a dash ("8.4 از 10 – میانگین رای
                    // 257,970 نفر") — strip it before the میانگین
                    // check, or the suffix (and the votes) are lost.
                    .trimStart('–', '—', '-', ' ').trim()
                val suffix = if (after.startsWith("میانگین")) " $after" else ""
                value = ratingMatch.value + suffix
            } ?: run {
                cachedRegex("""^([0-9۰-۹٠-٩]+[.,/٫][0-9۰-۹٠-٩])10$""")
                    .find(asciiDigits(value.trim()))?.let {
                        value = "${it.groupValues[1]}/10"
                    } ?: cachedRegex("""^[0-9۰-۹٠-٩]+[.,/٫][0-9۰-۹٠-٩]+$""")
                    .find(value.trim())?.let { value = "${value.trim()}/10" }
            }
            value = value.replace(cachedRegex("""(\d)\s*از\s*(\d)"""), "$1 از $2")
        }
        splitShortFieldProse(field.label, value)?.let { (head, tail) ->
            if (tail.length >= 40) {
                value = head
                plotHeadLines += tail
            }
        }
        if (value != field.value || effectiveLabel != field.label) {
            if (value.isBlank()) fields.removeAt(idx)
            else fields[idx] = field.copy(label = effectiveLabel, value = value)
        }
    }
    // Round 43: fragments rescued from مدت values (see
    // extractDurationSideFragments) go to their own cards now —
    // after the post-processing loop, so they are not re-processed,
    // and via mergeDescriptionField, so they merge with an existing
    // card of the same label instead of duplicating it. A prose
    // fragment goes to the plot heads.
    for ((label, fragment) in durationSideFragments) {
        if (label == PLOT_FRAGMENT_LABEL) plotHeadLines += fragment
        else {
            // A تعداد قسمت ها field holding only a version prefix
            // ("های زیرنویس چسبیده فارسی و" — the segmenter split a
            // "تعداد قسمت های ..." version line at the label) has
            // no episode count in it; a real count replaces it
            // instead of merging into the junk.
            if (label == "تعداد قسمت ها") {
                val idx = fields.indexOfFirst { it.label == label }
                if (idx >= 0 && fields[idx].value.none { it.isDigit() }) {
                    fields.removeAt(idx)
                }
            }
            mergeDescriptionField(fields, label, fragment)
        }
    }
    // Round 20: the same value in two cards of the same family
    // (نام + نام سریال both "When They See Us" — a null title prefix
    // before "نام سریال:" became a separate نام field; روز پخش +
    // وضعیت سریال both "پایان فصل سوم", One Punch Man, when the
    // trailing وضعیت line bypassed the merge dedupe): keep the first
    // card, drop the repeat. Cross-family duplicates are NOT dropped
    // — the same person can legitimately be both a star and a
    // director, and the same word can be both a country and a
    // language name in the raw data.
    // Round 96: name duplicates dedupe normalised (digit script,
    // punctuation, year-only differences) and the نام پارسی /
    // نام اصلی families each collapse to one card — see
    // collapseDuplicateNameFields.
    collapseDuplicateNameFields(fields)
    run {
        val statusSeen = mutableSetOf<String>()
        val statusLabels = setOf(
            "روز پخش", "روز های پخش", "وضعیت", "وضعیت سریال",
            "وضعیت مینی سریال", "وضعیت انیمیشن", "وضعیت پخش"
        )
        val dupIdx = mutableListOf<Int>()
        fields.forEachIndexed { i, f ->
            if (f.label in statusLabels && !statusSeen.add(f.value)) dupIdx += i
        }
        dupIdx.sortedDescending().forEach { fields.removeAt(it) }
    }
    // Round 42: the year-conflict drop is removed — production and
    // release years are both real data (Death Note: سال تولید 2006
    // vs تاریخ انتشار 2007); dropping the release year deleted a
    // token the census expects to see, and two different bare years
    // side by side are the provider's own data, not a contradiction
    // the parser should resolve by deleting one of them.
    // Round 40: a حجم value lists per-quality sizes ("کیفیت 480
    // (320 مگابایت) کیفیت 720 (…) کیفیت 1080 (450 مگابایت)",
    // Cadfael) — a quality that appears ONLY there (the item's own
    // کیفیت line lists fewer) would be missing from the کیفیت
    // card. Promote those numbers into the کیفیت field (union,
    // appearance order); qualities already listed are untouched.
    val volumeQualities = fields.filter { it.label.startsWith("حجم") }
        .flatMap { field ->
            cachedRegex("""کیفیت\s+([0-9۰-۹٠-٩]{3,4})""").findAll(field.value)
                .map { asciiDigits(it.groupValues[1]) }.toList()
        }.distinct()
    if (volumeQualities.isNotEmpty()) {
        val qualityIdx = fields.indexOfFirst { it.label == QUALITY_LABEL }
        val existing = if (qualityIdx >= 0) {
            fields[qualityIdx].value.split(cachedRegex("""[\s,،]+"""))
                .map { asciiDigits(it).filter { c -> c.isDigit() } }
                .filter { it.isNotEmpty() }.toSet()
        } else emptySet()
        val missing = volumeQualities.filter { it !in existing }
        if (missing.isNotEmpty()) {
            if (qualityIdx >= 0) {
                val old = fields[qualityIdx]
                fields[qualityIdx] = old.copy(
                    value = (old.value.trim() + " " + missing.joinToString(" ")).trim()
                )
            } else {
                fields += DescriptionField(QUALITY_LABEL, missing.joinToString(" "))
            }
        }
    }
    // A dangling ")" left at the end of the plot (Friends / Better
    // Call Saul paren-split lines) and link-meta lines are not plot
    // text.
    val cleanPlotLines = plotLines
        .filter { !LINK_META_REGEX.matches(it.trim()) && !LINK_FRAGMENT_REGEX.matches(it.trim()) }
        .map { balanceParens(it) }
    // Round 41: stray zero-width chars in prose (a lone ZWNJ/ZWSP
    // at a line edge or between spaces — "‌\nرویداد…", "… داره. ‌
    // شو …") go; in-word ZWNJ ("می‌کند") stays (see
    // stripStrayZeroWidth).
    val repairedPlot = repairFilmTitleFields(
        fields, (plotHeadLines + cleanPlotLines).joinToString("\n")
    )
    return ParsedDescription(
        fields = fields.filter { it.value.isNotBlank() }.sortedBy { it.order },
        plot = stripStrayZeroWidth(repairedPlot.trim()),
        about = stripStrayZeroWidth(aboutLines.joinToString("\n").trim())
    )
}

/** A line that is an awards passage: starts with برنده/نامزد and,
 * right after it, a number, a number word, "دریافت" or "جایزه" —
 * so a plot sentence like "برنده شدن در جشنواره …" does not match. */
private fun isAwardsLine(text: String): Boolean {
    if ("جایزه" !in text) return false
    val match = cachedRegex("""^(برنده|نامزد)\s+(\S+)""").find(text) ?: return false
    val second = match.groupValues[2]
    if (second == "جایزه" || second == "دریافت") return true
    if (second.all { Character.digit(it, 10) >= 0 }) return true
    return second in setOf(
        "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه", "ده",
        "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده",
        "هفده", "هجده", "نوزده", "بیست"
    )
}

/** "زبان: دوبله فارسی + انگلیسی | زیرنویس فارسی: دارد" ->
 * subtitle parts ["دوبله فارسی", "زیرنویس فارسی"], remainder
 * "انگلیسی". A bare "دارد" part is dropped. */
/** A dub/subtitle line that carries a title after the track words
 * ("دوبله فارسی مستند زندگی", Life; "دوبله فارسی فیلم تسلیم
 * ناپذیر"): the type word (مستند/فیلم/سریال/…) and the title are
 * not subtitle languages — the title is a نام پارسی value. Returns
 * null for a pure track statement ("دوبله فارسی چسبیده پارسی"),
 * a multi-part value, a bare kind word, or a sentence. */
private fun extractDubTitleFragment(value: String): String? {
    if ('+' in value || '،' in value || ',' in value || '|' in value) return null
    val m = cachedRegex(
        """^(?:زیرنویس|دوبله)\s+(?:فارسی|پارسی)\s+(?:(?:مینی\s+سریال|مستند|فیلم|سریال|انیمیشن|انیمه|کارتون|برنامه|مسابقه)\s+)?(.+)$"""
    ).find(value.trim()) ?: return null
    val title = m.groupValues[1].trim().trim('"', '”', '“', '«', '»', ' ').trim()
    if (title.isEmpty() || title.length > 60) return null
    if (hasSentenceMarkers(title) || DESCRIPTION_LABEL_REGEX.containsMatchIn(title)) return null
    // A bare qualifier+language ("چسبیده پارسی") or a bare kind
    // word ("فیلم") is a track, not a title.
    val notTitle = setOf(
        "چسبیده", "پارسی", "فارسی", "اختصاصی", "زیرنویس", "دوبله", "گزارش",
        "مستند", "فیلم", "سریال", "انیمیشن", "انیمه", "کارتون", "برنامه", "مسابقه"
    )
    if (title.split(cachedRegex("""\s+""")).all { it in notTitle }) return null
    return title
}

private fun extractSubtitleFromLanguage(value: String): Pair<List<String>, String> {
    val parts = value.split(cachedRegex("""[+،,|]""")).map { it.trim() }.filter { it.isNotEmpty() }
    val subtitleParts = mutableListOf<String>()
    val restParts = mutableListOf<String>()
    for (part in parts) {
        // Round 42 (batch 2): a "زبان اصلی (هندی)" phrase inside
        // a subtitle part names the ORIGINAL language — it belongs
        // in the زبان remainder, not in the subtitle card (the
        // kind words around it still classify the rest: "زبان
        // اصلی (هندی) همراه با دوبله پارسی" keeps "زبان اصلی
        // (هندی)" as the language and "دوبله پارسی" as the track).
        var p = part
        val langMatch = cachedRegex("""زبان\s+اصلی(?:\s*\([^)]*\))?""").find(p)
        if (langMatch != null) {
            restParts += langMatch.value.trim()
            p = (p.substring(0, langMatch.range.first) + " " +
                p.substring(langMatch.range.last + 1)).replace(cachedRegex("\\s+"), " ").trim()
            if (p.isEmpty()) continue
        }
        val subHas = cachedRegex("""^(زیرنویس(?:\s+چسبیده)?(?:\s+\S+)?)\s*:\s*دارد$""").find(p)
        if (subHas != null) {
            subtitleParts += subHas.groupValues[1]
            continue
        }
        if (p == "دارد") continue
        val words = p.split(cachedRegex("\\s+"))
        // Round 42: "گزارش" is a track kind (see
        // normalizeSubtitlePart).
        if (words.any { it == "زیرنویس" || it == "دوبله" || it == "گزارش" }) subtitleParts += p
        else restParts += p
    }
    return subtitleParts to restParts.joinToString(" + ")
}

/**
 * Normalise a subtitle/dub segment into the single "زیرنویس و دوبله"
 * field, merging duplicates ("زیرنویس چسبیده پارسی + دوبله پارسی"
 * when the item has both). Parts split on "+" / "،" / "," / "|";
 * "دوبله فارسی" is the same as "دوبله پارسی"; a bare language name
 * ("ژاپنی", "انگلیسی") or a stray quantifier ("دو") is dropped;
 * "زیرنویس فارسی: دارد" becomes "زیرنویس پارسی". The value keeps
 * the leading word so the card reads as a statement ("زیرنویس
 * چسبیده پارسی"), not a bare fragment ("چسبیده پارسی").
 */
private fun addSubtitleParts(fields: MutableList<DescriptionField>, value: String, defaultKind: String? = null) {
    // Round 42: a part joining two track kinds ("دوبله پارسی و
    // گزارش پارسی") holds two subtitle parts — split on "و" before
    // a گزارش kind so the second track survives (the old code kept
    // only the first kind word and dropped the rest).
    // Round 43: the same split before زیرنویس/دوبله ("پنج فصل اول
    // دوبله و 3 فصل اخر زیرنویس چسبیده پارسی" holds two season
    // tracks — without the split the second track's season
    // qualifier is lost). The lookahead also allows a season
    // prefix before the kind ("3 فصل اخر زیرنویس…").
    val parts = value.split(cachedRegex("""[+،,|]"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .flatMap {
            it.split(
                cachedRegex(
                    """\s+و\s+(?=(?:(?:دو|سه|چهار|پنج|یک|[0-9۰-۹٠-٩]+)\s+)?(?:فصل\s+(?:[0-9۰-۹٠-٩]+|اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم|آخر|اخر)\s+)?(?:زیرنویس|دوبله|گزارش)\b)"""
                )
            )
        }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    // Round 42 (batch 2b): a "زبان اصلی" part inside a subtitle
    // value ("زیرنویس چسبیده پارسی +زبان اصلی+ دوبله پارسی",
    // Titanic) names the original language — it belongs in the
    // زبان field, not in the subtitle card (and not dropped).
    val langParts = parts.filter { cachedRegex("""^زبان\s+اصلی(?:\s*\([^)]*\))?$""").matches(it) }
    for (lang in langParts) mergeDescriptionField(fields, LANGUAGE_LABEL, lang)
    val canonical = parts.filter { it !in langParts }
        .map {
            // Round 42 (batch 2b): the label was stripped, so a
            // qualifier+language part ("چسبیده پارسی" under a
            // زیرنویس label) lost its kind word — prepend the
            // label's kind so it survives as a track. A bare
            // language ("پارسی") is still dropped by design.
            if (defaultKind != null && cachedRegex("""^چسبیده\s+\S+$""").matches(it)) "$defaultKind $it" else it
        }
        .mapNotNull { normalizeSubtitlePart(it) }
        .distinctBy { subtitlePartKey(it) }
    if (canonical.isEmpty()) return
    val existing = fields.indexOfFirst { it.label == SUBTITLE_DUB_LABEL }
    if (existing >= 0) {
        val old = fields[existing]
        val merged = (old.value.split(cachedRegex("""\s*\+\s*""")) + canonical)
            .map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { subtitlePartKey(it) }
        fields[existing] = old.copy(value = merged.joinToString(" + "))
    } else {
        fields += DescriptionField(SUBTITLE_DUB_LABEL, canonical.joinToString(" + "))
    }
}

private fun normalizeSubtitlePart(raw: String): String? {
    var part = raw.trim()
    val subHas = cachedRegex("""^(زیرنویس(?:\s+چسبیده)?(?:\s+\S+)?)\s*:\s*دارد$""").find(part)
    if (subHas != null) part = subHas.groupValues[1]
    if (part == "دارد") return null
    // Round 42 (batch 2): a trailing parenthetical qualifier
    // ("زیرنویس پارسی (با متن ترانه)", "دوبله پارسی (HardSub)").
    // HardSub is a burned-in track (چسبیده); a single known
    // language in parens ("زیرنویس (هندی)") joins as a language
    // word; anything else is kept verbatim on the part, or the
    // track's detail is lost.
    var qualifier: String? = null
    cachedRegex("""\(([^)]*)\)\s*$""").find(part)?.let { qm ->
        val q = qm.groupValues[1].trim()
        part = part.substring(0, qm.range.first).trim()
        when {
            q.equals("HardSub", ignoreCase = true) -> part = "$part چسبیده"
            q in KNOWN_SUBTITLE_LANGUAGES -> part = "$part $q"
            q.isNotBlank() -> qualifier = q
        }
    }
    part = part.replace("فارسی", "پارسی").replace("چسببیده", "چسبیده")
        .replace("جسبیده", "چسبیده").replace("چسبده", "چسبیده")
        .replace("چسیده", "چسبیده")
        // Round 43: "اخر" for "آخر" ("3 فصل اخر زیرنویس…") — the
        // same whole-word typo fix as the چسبیده spellings above.
        .replace(cachedRegex("""(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])اخر(?![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])"""), "آخر")
        // Round 42 (batch 2): more چسبیده typos ("چسبید",
        // "چسپیده", "پسبیده") and "پارس" for پارسی — whole-word
        // only, so the correct "چسبیده"/"پارسی" are never touched
        // (a plain replace would turn "چسبیده" into "چسبیدهه").
        .replace(cachedRegex("""(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])چسبید(?![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])"""), "چسبیده")
        .replace(cachedRegex("""(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])چسپیده(?![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])"""), "چسبیده")
        .replace(cachedRegex("""(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])پسبیده(?![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])"""), "چسبیده")
        .replace(cachedRegex("""(?<![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])پارس(?![\u0600-\u06FF\uFB50-\uFDFF\uFE70-\uFEFF])"""), "پارسی")
        .removePrefix("نسخه ").trim()
    if (part in setOf("دو", "سه", "یک", "چهار", "پنج")) return null
    val words = part.split(cachedRegex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    // Round 43: a leading digit is a quantifier too ("3 فصل اخر
    // زیرنویس…" — three seasons of subtitles), like the word
    // quantifiers above.
    val quantifier = words.firstOrNull { it in setOf("دو", "سه", "چهار", "پنج", "یک") }
        ?: words.firstOrNull()?.takeIf { it.all { ch -> ch.isDigit() } }
    // Round 42: "گزارش" is a track kind like دوبله/زیرنویس ("دوبله
    // پارسی و گزارش پارسی" — the گزارش track is a Persian audio
    // track, not a language name to drop).
    val kind = words.firstOrNull { it == "زیرنویس" || it == "دوبله" || it == "گزارش" } ?: return null
    // Round 43: a season qualifier ("پنج فصل اول دوبله", "3 فصل
    // اخر زیرنویس چسبیده پارسی") names which seasons the track
    // covers — the فصل phrase survives in the card, between the
    // quantifier and the kind word. The فصل words are not subtitle
    // languages, so they are already excluded from `rest` below.
    val seasonOrdinals = setOf(
        "اول", "دوم", "سوم", "چهارم", "پنجم", "ششم", "هفتم", "هشتم", "نهم", "دهم", "آخر"
    )
    val seasonIdx = words.indexOf("فصل")
    val seasonPhrase = if (seasonIdx >= 0 && seasonIdx + 1 < words.size &&
        (words[seasonIdx + 1] in seasonOrdinals || words[seasonIdx + 1].all { it.isDigit() })
    ) "فصل ${words[seasonIdx + 1]}" else null
    // Round 20: only a known language word may follow the kind word
    // ("زیرنویس انگلیسی"); anything else is a title fragment the
    // bare subtitle line carried along ("دوبله فارسی مستند زندگی",
    // Life — "مستند زندگی" is the documentary's title, not a
    // subtitle language) and is dropped from the subtitle card.
    val rest = words.filter {
        it != quantifier && it != kind && it != "چسبیده" && it != "پارسی" &&
            it in KNOWN_SUBTITLE_LANGUAGES
    }
    val out = mutableListOf<String>()
    if (quantifier != null) out += quantifier
    if (seasonPhrase != null) out += seasonPhrase
    out += kind
    // Round 40: "اختصاصی" (exclusive) is a subtitle qualifier like
    // "چسبیده" (burned-in), not a language — "زیرنویس اختصاصی"
    // (46 items in the sample) lost the word entirely because it
    // is not a known language. It is kept in the card; prose that
    // merely contains the word ("زیرنویس فارسی اختصاصی اضافه شد"
    // inside a plot sentence) never reaches this function.
    if ("اختصاصی" in words) out += "اختصاصی"
    if ("چسبیده" in words) out += "چسبیده"
    if ("پارسی" in words) out += "پارسی"
    out += rest
    val base = out.joinToString(" ")
    return if (qualifier != null) "$base ($qualifier)" else base
}

private fun subtitlePartKey(part: String): String =
    part.split(cachedRegex("\\s+")).sorted().joinToString(" ")

/** A rating at the end of a name value: "American Beauty 8.3/10"
 * -> group 1 "American Beauty", group 2 "8.3/10". */
private val RATING_AT_END_REGEX =
    cachedRegex("""^(.*?)\s*([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*/\s*10|[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*از\s*10)\s*$""")

/** A rating value inside an امتیاز field ("8.3/10", "8.6 از 10").
 * Round 42 (batch 2): the "10" needs a digit boundary after it —
 * "88 از 100" matched "10" as a prefix of "100" and became
 * "88/10" (same class as the az10 fix in the post-process). */
private val RATING_VALUE_REGEX =
    cachedRegex("""[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:/\s*10|از\s*10)(?![0-9۰-۹٠-٩])""")

private fun asciiDigits(text: String): String {
    val out = StringBuilder()
    for (ch in text) {
        out.append(
            when (ch) {
                in '۰'..'۹' -> '0' + (ch - '۰')
                in '٠'..'٩' -> '0' + (ch - '٠')
                else -> ch
            }
        )
    }
    return out.toString()
}

/**
 * Round 20: split Latin names the provider concatenated with no
 * separator ("PaulsonAlfred", "ThompsonDaniel", "HagenFinn",
 * Ratched): a lowercase→Uppercase transition splits, guarded to a
 * lowercase run of >= 2 chars so real surnames survive ("McDonald"
 * has a single lowercase "c" before the "D"; "McKeel" the same).
 * Only applied to name/credit values, never to prose.
 *
 * Round 21 (J): the >= 2 guard is not enough — real camelCase
 * names were mangled ("Hayley MacFarlane" -> "Mac Farlane",
 * "Bernard MacMahon", "George MacKay", "Don E. FauntLeRoy",
 * "AnnaSophia Robb" -> "Anna Sophia"). A boundary is now skipped
 * when the text before the capital IS a surname prefix ("Mac" /
 * "Mc" / "Fitz" / "O'") or the second element is a "LeRoy"-style
 * surname, and a small set of single-person compound first names
 * is never split at all.
 */
private val PROTECTED_COMPOUND_NAMES = setOf(
    "AnnaSophia", "MaryKate", "MaryJane", "SarahMichelle"
)
private val SURNAME_PREFIXES = setOf("Mac", "Mc", "Fitz", "O'")
private fun splitConcatenatedLatinNames(text: String): String {
    val splitRegex = cachedRegex("""([\p{Ll}]{2,})(\p{Lu}\p{Ll})""")
    fun splitWord(word: String): String {
        if (word in PROTECTED_COMPOUND_NAMES) return word
        val out = StringBuilder()
        var pos = 0
        var searchFrom = 0
        while (true) {
            val m = splitRegex.find(word, searchFrom) ?: break
            val capitalAt = m.groups[2]!!.range.first
            val beforeCapital = word.substring(0, capitalAt)
            val secondPart = word.substring(capitalAt)
            val guarded = beforeCapital in SURNAME_PREFIXES ||
                secondPart.startsWith("LeRoy") || secondPart.startsWith("LeRoi")
            if (guarded) {
                searchFrom = m.range.last + 1
                continue
            }
            out.append(word.substring(pos, capitalAt)).append(' ')
            pos = capitalAt
            searchFrom = m.range.last + 1
        }
        out.append(word.substring(pos))
        return out.toString()
    }
    return text.split(" ").joinToString(" ") { splitWord(it) }
}

/**
 * Round 21 (J): after the splitter, a separator-less cast value
 * is one space-joined run of tokens ("Vince Vaughn Skyler
 * Gisondo Dexter Darden Eduardo Franco", The Binge). When the run
 * tokenises into an EVEN number (>= 4) of plain Latin name tokens,
 * group them into Firstname Lastname PAIRS joined with "، ".
 * An odd token count is never force-paired — a mangled name is
 * worse than an unseparated one — and parts that already carry a
 * separator, Persian script, a role dash or parens are untouched.
 */
private fun groupCastNamePairs(value: String): String {
    val nameToken = cachedRegex("""^[\p{IsLatin}][\p{IsLatin}'’\-]*$""")
    return value.split("،").joinToString("، ") { part ->
        val trimmed = part.trim()
        if (trimmed.isEmpty() || trimmed.any { it in '\u0600'..'\u06FF' } ||
            '—' in trimmed || '–' in trimmed || '(' in trimmed || ')' in trimmed
        ) {
            return@joinToString trimmed
        }
        // Round 43: a standalone "and" / "&" joins two name lists
        // ("Mary Lynn Rajskub and Carlos Bernard", 24) — split there
        // first, then pair each side on its own, or the conjunction
        // pairs with the surname before it ("Rajskub and").
        val subParts = trimmed.split(cachedRegex("""\s+(?:and|&)\s+""", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (subParts.size > 1) {
            return@joinToString subParts.joinToString("، ") { sub -> pairLatinNames(sub, nameToken) }
        }
        pairLatinNames(trimmed, nameToken)
    }
}

/** Pair an even run (>= 4) of plain Latin name tokens into
 * Firstname Lastname pairs; anything else is returned unchanged. */
private fun pairLatinNames(trimmed: String, nameToken: Regex): String {
    val tokens = trimmed.split(cachedRegex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.size < 4 || tokens.size % 2 != 0 ||
        tokens.any { !nameToken.matches(it) }
    ) {
        return trimmed
    }
    return tokens.chunked(2).joinToString("، ") { it.joinToString(" ") }
}

/** Whether the text contains Persian/Arabic-script letters. */
private fun hasPersianScript(text: String): Boolean =
    text.any {
        it in '\u0600'..'\u06FF' || it in '\uFB50'..'\uFDFF' || it in '\uFE70'..'\uFEFF'
    }

/** Whether the text contains Latin-script letters (ASCII or
 * diacritics: ü/ı/ğ/ş/ç/ö …). The ASCII-only 'A'..'Z' test shreds
 * Turkish/Azeri names at every diacritic ("Gülseren" -> "Gü" +
 * "lseren", Camdaki Kiz). */
private fun hasLatinScript(text: String): Boolean =
    text.any {
        it.code in 0x0041..0x005A || it.code in 0x0061..0x007A ||
            it.code in 0x00C0..0x024F || it.code in 0x1E00..0x1EFF
    }

/** Sentence markers: a verb ending or a sentence terminator that
 * says "this is prose, not a title". Round 43: more Persian verb
 * forms (می‌گردد/می‌رود/می‌آید, شده است, کرده بود/است,
 * می‌خواهد/می‌تواند/می‌باشد) — a plot sentence built on one of
 * them ("…باز میگردد…", Never Back Down) read as a field value and
 * glued onto مدت زمان instead of becoming the plot. */
private fun hasSentenceMarkers(text: String): Boolean =
    cachedRegex("""\.\s| است که | می‌شود| می‌شد| می‌کند| می‌کنند| می‌کرد| است\.| می‌گردد| میگردد| می‌رود| میرود| می‌آید| میاید| شده است| شده‌اند| کرده بود| کرده است| کرده‌اند| می‌خواهد| میخواهد| می‌تواند| میتواند| می‌باشد| میباشد""")
        .containsMatchIn(text)

/** A name-candidate value that reads as a sentence (long, with a
 * verb ending or terminator) rather than a title. */
private fun looksLikeSentence(text: String): Boolean =
    text.length > 40 && hasSentenceMarkers(text)

/**
 * Round 70 — whether a mixed Latin+Persian نام value is ONE title
 * that must stay whole in the نام پارسی card instead of splitting
 * into نام اصلی + نام پارسی (see the call site):
 *
 * 1. The Persian side is a verb fragment with no subject
 *    ([isPersianTitleFragment]) — a partial translation whose
 *    subject stayed Latin ("Blackadder می رود"). Splitting shows
 *    the fragment alone as the Persian name.
 * 2. A short title (<= 8 tokens, no list separator) whose scripts
 *    alternate once around an embedded run — a single-letter
 *    token that is part of the title ("هانتر x هانتر"), or an
 *    embedded Latin run with no نام اصلی card to absorb it
 *    ("لارا کرفت: Tomb Raider - گهواره زندگی" would otherwise
 *    mint a نام اصلی card holding only "Tomb Raider"). When a
 *    نام اصلی card exists the embedded run is a substring of it
 *    and the split dedupes against it, so splitting stays.
 *
 * Long multi-alternation values are credit prose, not a title
 * ("دختری در شیشه اقتباس شده از کتاب Camdaki Kiz اثر …"), and
 * comma lists are two titles — both still split.
 */
private fun isSingleMixedTitle(
    value: String,
    persianText: String,
    hasOriginalCard: Boolean
): Boolean {
    if (cachedRegex("""[،,؛;|]""").containsMatchIn(value)) return false
    val tokens = value.split(cachedRegex("""\s+""")).filter { it.isNotEmpty() }
    // Script runs over the tokens; digit/punctuation tokens attach
    // to the run before them and never start one.
    val runs = mutableListOf<Pair<Boolean, MutableList<String>>>()
    for (token in tokens) {
        val tokenFa = hasPersianScript(token)
        val tokenLatin = hasLatinScript(token)
        if (tokenFa && tokenLatin) return false
        if (!tokenFa && !tokenLatin) {
            runs.lastOrNull()?.second?.add(token)
            continue
        }
        if (runs.isNotEmpty() && runs.last().first == tokenFa) {
            runs.last().second += token
        } else {
            runs += tokenFa to mutableListOf(token)
        }
    }
    if (runs.size == 2) return isPersianTitleFragment(persianText)
    if (runs.size != 3 || tokens.size > 8) return false
    val embedded = runs[1].second
    val embeddedIsSingleLetter = embedded.all {
        it.trim('(', ')', '«', '»', '"', ':', '–', '—', '-').length <= 1
    }
    return embeddedIsSingleLetter || !hasOriginalCard
}

/**
 * Round 45: split a mixed Latin+Persian title value into its Latin
 * (original) and Persian parts — "The Big Short، رکود بزرگ",
 * "خشم اژدها، The Chinese Connection", "لوگان Logan",
 * "موانا Moana", "Hardcore Henry هنری سرسخت",
 * "جنگنده ی سایه – Shadow Fighter 2018". Jason: the English and
 * Persian titles must each sit in their own field (نام اصلی /
 * نام پارسی), never mixed in one نام card. Census (13,014 items):
 * 137 mixed نام, 40 نام فیلم, 54 نام اصلی, 21 نام پارسی-family —
 * shapes comma Latin-first 101, Persian-first no-comma 108,
 * Latin-first no-comma 103, comma Persian-first 9, with-year 32.
 *
 * Returns (Persian parts, Latin parts), or null when the value is
 * not cleanly separable (scripts alternate more than once inside a
 * part — a genuinely bilingual title stays whole). Comma/semicolon
 * parts are classified first; a mixed part splits at its single
 * script boundary, digits attaching to the group before them
 * ("Despicable Me 2 مرد نفرت انگیز 2"). A trailing label fragment
 * on the Persian side ("ماشین حساب نام روسی: Vychislitel") is
 * dropped with the label it belonged to.
 */
private fun splitMixedTitle(value: String): Pair<List<String>, List<String>>? {
    if (!hasPersianScript(value) || !hasLatinScript(value)) return null
    val persianParts = mutableListOf<String>()
    val latinParts = mutableListOf<String>()
    for (rawPart in value.split(cachedRegex("""[،,؛;|]"""))) {
        val part = rawPart.trim().trim('(', ')', '«', '»', '"', ' ').trim()
        if (part.isEmpty()) continue
        val partHasFa = hasPersianScript(part)
        val partHasLatin = hasLatinScript(part)
        when {
            partHasLatin && !partHasFa -> latinParts += part
            partHasFa && !partHasLatin -> persianParts += part
            !partHasFa && !partHasLatin -> {
                // Digits/punctuation only (a bare year part): it
                // belongs to whichever side came before it.
                if (latinParts.isNotEmpty() && persianParts.isEmpty()) {
                    latinParts[latinParts.lastIndex] += " $part"
                } else if (persianParts.isNotEmpty()) {
                    persianParts[persianParts.lastIndex] += " $part"
                }
            }
            else -> {
                // Script boundaries inside the part: one boundary
                // is the two titles side by side; more is credit
                // prose, separated by script runs below.
                val tokens = part.split(cachedRegex("""\s+""")).filter { it.isNotEmpty() }
                val groups = mutableListOf<Pair<Boolean, MutableList<String>>>()
                for (token in tokens) {
                    val tokenFa = hasPersianScript(token)
                    val tokenLatin = hasLatinScript(token)
                    if (tokenFa && tokenLatin) return null
                    if (!tokenFa && !tokenLatin) {
                        // Digits/dashes attach to the previous group
                        // (a year after either title), or lead the
                        // next one when nothing precedes them.
                        if (groups.isEmpty()) {
                            groups += false to mutableListOf(token)
                        } else {
                            groups.last().second += token
                        }
                        continue
                    }
                    if (groups.isNotEmpty() && groups.last().first == tokenFa &&
                        groups.last().second.any { hasPersianScript(it) || hasLatinScript(it) }
                    ) {
                        groups.last().second += token
                    } else if (groups.isNotEmpty() &&
                        groups.last().second.none { hasPersianScript(it) || hasLatinScript(it) }
                    ) {
                        // A leading digit/dash group takes this
                        // token's script ("۸ – The Fast…": the ۸
                        // is Persian-script already; "2 مرد…" the
                        // digit leads the Persian group).
                        groups[groups.lastIndex] =
                            tokenFa to (groups.last().second + token).toMutableList()
                    } else {
                        groups += tokenFa to mutableListOf(token)
                    }
                }
                // More than one script alternation is credit prose
                // inside a title card ("دختری در شیشه اقتباس شده از
                // کتاب Camdaki Kiz اثر Gülseren Budayıcıoğlu",
                // Camdaki Kiz) — the scripts still separate: Persian
                // runs rejoin with spaces, Latin runs with "، ".
                if (groups.size != 2) {
                    val faRuns = groups.filter { it.first }
                        .map { it.second.joinToString(" ") }
                    val latinRuns = groups.filter { !it.first }
                        .map { it.second.joinToString(" ") }
                    if (faRuns.isEmpty() || latinRuns.isEmpty()) return null
                    persianParts += faRuns.joinToString(" ")
                        .trim('(', ')', '«', '»', '"', '–', '—', '-', ':', ' ').trim()
                    latinParts += latinRuns.joinToString("، ")
                        .trim('(', ')', '«', '»', '"', '–', '—', '-', ':', ' ').trim()
                    continue
                }
                for ((isFa, groupTokens) in groups) {
                    val text = groupTokens.joinToString(" ")
                        .trim('(', ')', '«', '»', '"', '–', '—', '-', ':', ' ').trim()
                    if (text.isEmpty()) continue
                    if (isFa) {
                        // "ماشین حساب نام روسی:" — the trailing
                        // "نام <language>:" is the label the Latin
                        // title arrived under, not title text.
                        val cleaned = text.replace(
                            cachedRegex("""\s*نام\s+\S+\s*[:：]?\s*$"""), ""
                        ).trim()
                        if (cleaned.isNotEmpty()) persianParts += cleaned
                    } else {
                        latinParts += text
                    }
                }
            }
        }
    }
    if (persianParts.isEmpty() || latinParts.isEmpty()) return null
    return persianParts to latinParts
}

/**
 * Round 21 (E): split a sentence out of a نام value. Returns
 * (title head, sentence) — the head is the text before the first
 * "،" / terminator when it is short and title-like; otherwise the
 * whole value is the sentence ("", value) and the نام card goes
 * away with it.
 */
private fun splitSentenceOutOfName(value: String): Pair<String, String?> {
    val cut = cachedRegex("""[،,.。!؟]""").find(value)?.range?.first
    if (cut != null && cut in 1..60) {
        val head = value.substring(0, cut).trim()
            .trim('»', '«', '"', '”', '“', ' ').trim()
        val rest = value.substring(cut + 1).trim().trimStart('،', ' ').trim()
        if (head.isNotEmpty() && rest.length >= 20 && !hasSentenceMarkers(head)) {
            return head to rest
        }
    }
    return "" to value
}

/** "01:45:02" -> "105 دقیقه", "2:17:23" -> "137 دقیقه"; null when
 * the value is not a whole HH:MM:SS duration.
 * Round 20: the provider also writes durations as میانگین phrasing
 * ("هر قسمت میانگین 60 دقیقه", The Last Ship; "میانگین هر قسمت 60
 * دقیقه", Prison Break; "به طور میانگین …") and as a word hour
 * ("یک ساعت", Game of Thrones) — all normalise to "N دقیقه". */
/** Sentinel label for a rescued fragment that is prose — it goes
 * to the plot, not to a card. */
private const val PLOT_FRAGMENT_LABEL = "@@plot@@"

/** Round 43: the first duration-shaped span inside a value — the
 * same shapes normalizeDurationValue recognises (clock, digit or
 * word hour + minutes, bare minutes/hours, میانگین). Used by
 * extractDurationSideFragments to separate the runtime from a
 * non-duration fragment glued onto the same مدت value. */
private val DURATION_SPAN_REGEX = cachedRegex(
    """\d{1,2}:\d{2}(?::\d{2})?""" +
        """|[0-9۰-۹٠-٩]+\s*ساعت\s*(?:و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه""" +
        """|(یک|دو|سه|چهار)\s*ساعت\s*(?:و\s*)?[0-9۰-۹٠-٩]+\s*دقیقه""" +
        """|(?:به\s+طور\s+)?میانگین(?:\s+هر\s+قسمت)?\s*[0-9۰-۹٠-٩]+\s*دقیقه""" +
        """|هر\s+قسمت\s+میانگین\s*[0-9۰-۹٠-٩]+\s*دقیقه""" +
        """|[0-9۰-۹٠-٩]+\s*دقیقه""" +
        """|[0-9۰-۹٠-٩]+\s*ساعت""" +
        """|(یک|دو|سه|چهار)\s*ساعت(?:\s*و\s*نیم)?""" +
        // Round 110: Latin forms ("100min", "100 min",
        // "2h 15m") — the مدت card kept them raw / dropped
        // them as junk while the header normalised them.
        """|[0-9]+\s*h\s*[0-9]+\s*(?:mins?|minutes?|m)\b""" +
        """|[0-9]+\s*(?:mins?|minutes?)\b|[0-9]+\s*h\b""",
    RegexOption.IGNORE_CASE
)

/** Awards vocabulary — a fragment carrying one of these words is
 * an awards entry, not duration junk. */
private val DURATION_FRAGMENT_AWARD_WORDS = setOf(
    "برنده", "نامزد", "نامز", "جایزه", "کاندیدا", "کاندید",
    "emmy", "oscar", "اسکار", "گلدن"
)

/**
 * Round 43: split a مدت value into its duration part and any
 * non-duration fragment glued onto it, routing each fragment to
 * its own home. The segmenter takes everything up to the next
 * recognised label as a field's value, so a bare awards line, a
 * typo date label, a quality in parens, a brand, or a prose tail
 * can land inside a مدت value — and normalizeDurationValue would
 * drop it (the seven genuine losses Worker C found: 2230 "نامزد 1
 * Primetime Emmy", 2671 "برنده 9 جايزه و نامزد 2 جايزه ديگر",
 * 2640 year "2002" ("اتشار: 2002"), 2742 year "2014" ("تاریخ
 * اننتشار: 2014"), 5095 "(720)", 2734 "دی سی", 9125 "می شوند").
 * Returns (durationPart, fragments) where each fragment is
 * (label, text); label is a card label, or PLOT_FRAGMENT_LABEL
 * for prose. A value with no duration span, or with no remainder
 * after the span, returns (value, emptyList()).
 */
private fun extractDurationSideFragments(
    value: String
): Pair<String, List<Pair<String, String>>> {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return trimmed to emptyList()
    // Arabic letter forms (دقيقه) are flattened for matching — the
    // same flattening normalizeDurationValue does. Indices are
    // preserved (one char maps to one char), so the span's range
    // applies to the flattened string.
    val flattened = trimmed.replace('ي', 'ی').replace('ك', 'ک')
    val span = DURATION_SPAN_REGEX.find(flattened)
    if (span == null) {
        // No duration at all in the value: it is a mis-labelled
        // fragment, not a runtime — a quality from "کیفیت پخش:
        // 720" ("پخش" is a duration label word, so the segmenter
        // put the quality under مدت), or a prose tail from "پخش
        // می شوند". Route the whole value by content and blank the
        // مدت card; anything unclassifiable stays as the مدت value
        // (a bare "دقیقه", "N/A").
        val whole = classifyDurationRemainder(flattened)
        return if (whole.isNotEmpty()) "" to whole else trimmed to emptyList()
    }
    val durationPart = span.value
    val remainder = flattened.removeRange(span.range)
        .trim(' ', '؛', ';', '|', '،', ',', ':', '»', '«').trim()
    if (remainder.isEmpty()) return durationPart to emptyList()
    // A trailing per-episode / average qualifier ("هر قسمت",
    // "میانگین هر قسمت") belongs to the duration — the value stays
    // whole (normalizeDurationValue's own "هر قسمت" guard keeps it
    // verbatim). Splitting it off would drop the qualifier (Fargo:
    // "53 دقیقه میانگین هر قسمت").
    if ("هر قسمت" in remainder || "میانگین" in remainder) {
        return trimmed to emptyList()
    }
    // A qualifier, not a fragment: a kind word ("دوبله") or the
    // per-episode marker ("هر قسمت") belongs to the duration
    // itself — the value stays whole (normalizeDurationValue's own
    // guards keep it verbatim: "دوبله 45 دقیقه", "هر قسمت 1 ساعت
    // 10 دقیقه").
    val remainderWords = remainder.replace('\u200C', ' ')
        .split(' ').filter { it.isNotEmpty() }
    if (remainderWords.isNotEmpty() &&
        remainderWords.all { it in DURATION_QUALIFIER_WORDS }
    ) {
        return trimmed to emptyList()
    }
    val fragments = mutableListOf<Pair<String, String>>()
    // Strong separators split independent fragments; a colon does
    // NOT split (typo date labels use it: "اتشار: 2002").
    for (rawClause in remainder.split('؛', '|')) {
        fragments += classifyDurationRemainder(rawClause)
    }
    return durationPart to fragments
}

/**
 * Round 43: a version-prefix fragment, not a label value — the
 * plural suffix detached from "تعداد قسمت های ..." ("های زیرنویس
 * چسبیده فارسی و"), or a bare dub/sub version phrase of only kind
 * words with no content word. Such a fragment is the tail of a
 * version line that glued onto the مدت value; its tokens are
 * already shown elsewhere (the زیرنویس و دوبله card, the episode
 * count), so it is dropped rather than routed to a card.
 */
private fun isVersionPrefixFragment(value: String): Boolean {
    val words = value.split(' ', '،', ',').filter { it.isNotEmpty() }
    if (words.isEmpty()) return false
    if (words.first() == "های" || words.first() == "ها") return true
    if (words.size < 2) return false
    val kindWords = setOf("دوبله", "زیرنویس", "چسبیده", "فارسی", "پارسی", "و", "های", "ها")
    return words.all { it in kindWords }
}

/**
 * Round 43: classify one non-duration clause rescued from a مدت
 * value. Returns the fragments it yields (possibly several, possibly
 * none) — a clause may carry an episode count AND an annotation.
 * A clause that is junk (a bare duplicate duration, a lone number,
 * a single junk word) yields nothing and stays dropped. Order
 * matters: episode count first, then a labelled fragment, awards,
 * a bare year, a quality, a known brand, a prose verb phrase, a
 * long plot line, and finally a short release annotation.
 */
private fun classifyDurationRemainder(clause: String): List<Pair<String, String>> {
    val cleaned = clause
        .trim(' ', '؛', ';', '|', '،', ',', ':', '»', '«', '✔', '✓', '*', '"', '“', '”', '‘', '’')
        .replace('ي', 'ی').replace('ك', 'ک')
        .replace(cachedRegex("""\s+"""), " ").trim()
    if (cleaned.isEmpty()) return emptyList()
    val fragments = mutableListOf<Pair<String, String>>()
    var rest = cleaned
    // Episode count: "<N> قسمت" inside the clause (a multi-version
    // episode record: "31 قسمت 100 دقیقه کامل بدون حذفیات") is the
    // episode count for that version. Pull it out and keep
    // classifying the rest.
    cachedRegex("""\b([0-9۰-۹٠-٩]+)\s*قسمت(?:\s*ها)?\b""").find(rest)?.let { m ->
        fragments += "تعداد قسمت ها" to "${asciiDigits(m.groupValues[1])} قسمت"
        rest = rest.removeRange(m.range)
            .replace(cachedRegex("""\s+"""), " ").trim(' ', '؛', ';', '|', '،', ',', ':').trim()
    }
    if (rest.isEmpty()) return fragments
    val lower = rest.lowercase()
    // A labelled fragment ("بازیگران Jitendra Kumar ...",
    // "محصول کشور آمریکا") — the fragment is itself a "label
    // value" pair glued onto the مدت value. Route the value to
    // that label's card (longest def first, so "محصول کشور" wins
    // over "محصول"). The value must not itself contain a colon (a
    // nested label — "تاریخ اننتشار: 2014" is a year, handled
    // below — or "پخش: (720)", a quality), must not start with
    // another label word, and must not read as a sentence.
    val labelFragment = DESCRIPTION_LABEL_DEFS_BY_LENGTH.firstOrNull { def ->
        val labelNorm = def.matchWords.joinToString(" ")
        rest == labelNorm ||
            rest.startsWith("$labelNorm ") ||
            rest.startsWith("$labelNorm:")
    }
    if (labelFragment != null) {
        val labelNorm = labelFragment.matchWords.joinToString(" ")
        val valueAfter = rest.removePrefix(labelNorm).trim()
            .trimStart(':', '：', '﹕', '∶').trim()
        val startsWithLabel = DESCRIPTION_LABEL_DEFS_BY_LENGTH.any { def ->
            val other = def.matchWords.joinToString(" ")
            valueAfter == other || valueAfter.startsWith("$other ") ||
                valueAfter.startsWith("$other:")
        }
        if (valueAfter.isNotEmpty() && !startsWithLabel &&
            ':' !in valueAfter && '：' !in valueAfter &&
            !hasSentenceMarkers(valueAfter) && !isVersionPrefixFragment(valueAfter)
        ) {
            return fragments + (labelFragment.canonical to valueAfter)
        }
    }
    // Awards: a clause carrying an awards word and real content
    // (a count, a Latin award name, another word) — not the bare
    // word alone, which is a label, not content.
    if (DURATION_FRAGMENT_AWARD_WORDS.any { it in lower }) {
        val contentWords = rest.split(' ').filter { it.isNotEmpty() }
        val hasContent = contentWords.size > 1 ||
            contentWords.any { w ->
                w.any { c -> c.isDigit() } ||
                    w.any { c -> c in 'A'..'Z' || c in 'a'..'z' }
            }
        if (hasContent) return fragments + (AWARDS_LABEL to rest)
        return fragments
    }
    // A bare year, optionally with a short (typo) date label in
    // front of it ("اتشار: 2002", "تاریخ اننتشار: 2014", "سال 2002").
    cachedRegex("""^(?:[^\d]{0,20}?\s*[:：]?\s*)?((?:19|20)\d{2})(?:\s*میلادی)?\s*$""")
        .find(rest)?.let { return fragments + ("تاریخ انتشار" to it.groupValues[1]) }
    // A quality: the clause is only quality tokens (optionally with
    // a "کیفیت ..." label prefix and parens — "کیفیت پخش: (720)").
    // The prefix and parens are stripped before tokenising: a
    // parenthesised "(720)" yields no tokens from
    // extractQualityTokensWithProse (the parens break it), so the
    // bare "(720)" would otherwise be dropped as junk.
    val qualityClause = rest
        .replace(cachedRegex("""^کیفیت(?:\s+\S+){0,2}?\s*[:：]?\s*"""), "")
        .replace(cachedRegex("""[()]"""), " ").trim()
    val (tokens, prose) = extractQualityTokensWithProse(qualityClause)
    if (tokens.isNotEmpty() && (prose ?: "").trim().isEmpty()) {
        return fragments + (QUALITY_LABEL to tokens.distinct().joinToString(" "))
    }
    // A known transliterated brand ("دی سی" — DC).
    if (rest in TRANSLITERATED_BRANDS) {
        return fragments + ("شرکت تولید" to TRANSLITERATED_BRANDS.getValue(rest))
    }
    // Prose: a verb phrase (present-tense "می ..." or a sentence
    // marker) is provider prose, not junk — it goes to the plot.
    // A label-like clause ("محصول کشور آمریکا") is routed by the
    // label-fragment check above; anything else unclassifiable
    // (a bare number, a junk word) stays dropped.
    if (cachedRegex("""(?:^|\s)می[‌\s]""").containsMatchIn(rest) ||
        hasSentenceMarkers(rest)
    ) {
        return fragments + (PLOT_FRAGMENT_LABEL to rest)
    }
    // A long unclassified remainder is a plot line glued onto the
    // مدت value (there is no خلاصه label, so the segmenter took
    // the plot's first line as the مدت value's continuation:
    // Detective Chinatown 2, Paddington 2, Buffalo Boys — all lost
    // their plot this way). It goes to the plot, its home. The
    // 40-char floor mirrors splitShortFieldProse; junk remainders
    // ("اره", "720x265", a duplicate duration) are far shorter.
    if (rest.length >= 40) {
        return fragments + (PLOT_FRAGMENT_LABEL to rest)
    }
    // A second duration in the clause ("100 دقیقه" after the first
    // runtime) is dropped by design (first fragment wins) — remove
    // it before the annotation check, so it does not block routing
    // the annotation that follows it.
    rest = DURATION_SPAN_REGEX.replace(rest, " ")
        .replace(cachedRegex("""\s+"""), " ").trim(' ', '؛', ';', '|', '،', ',', ':').trim()
    // A short leftover annotation ("کامل بدون حذفیات" — complete,
    // without deletions) is a release note, not junk. It must be at
    // least two words, carry no digits and no label words, and not
    // read as a sentence (prose is caught above).
    val words = rest.split(' ').filter { it.isNotEmpty() }
    val hasLabelWord = DESCRIPTION_LABEL_DEFS_BY_LENGTH.any { def ->
        val labelNorm = def.matchWords.joinToString(" ")
        words.any { it == labelNorm } || rest.startsWith("$labelNorm ")
    }
    if (words.size >= 2 &&
        words.none { w -> w.any { c -> c.isDigit() } } &&
        !hasLabelWord && !hasSentenceMarkers(rest)
    ) {
        fragments += "یادداشت" to rest
    }
    return fragments
}

/** Duration qualifier words — a kind word ("دوبله") or the
 * per-episode marker ("هر قسمت") belongs to the duration itself,
 * not to a side fragment. */
private val DURATION_QUALIFIER_WORDS = setOf(
    "هر", "قسمت", "دوبله", "زیرنویس", "چسبیده", "فارسی", "پارسی"
)

private fun normalizeDurationValue(value: String): String? {
    val trimmed = value.trim()
    cachedRegex("""^(\d{1,2}):(\d{2}):(\d{2})$""")
        .find(asciiDigits(trimmed))?.let { match ->
            val hours = match.groupValues[1].toIntOrNull() ?: return null
            val minutes = match.groupValues[2].toIntOrNull() ?: return null
            val seconds = match.groupValues[3].toIntOrNull() ?: return null
            val total = hours * 60 + minutes + if (seconds >= 30) 1 else 0
            return "$total دقیقه"
        }
    // Round 21 (B): "1 ساعت و 48 دقیقه" (The Binge) / "2 ساعت
    // 30 دقیقه" — a digit hour plus minutes, not just the word
    // hour ("یک ساعت") the old code handled.
    cachedRegex("""^([0-9۰-۹٠-٩]+)\s*ساعت\s*(?:و\s*)?([0-9۰-۹٠-٩]+)\s*دقیقه$""")
        .find(trimmed)?.let {
            val hours = asciiDigits(it.groupValues[1]).toIntOrNull() ?: return null
            val minutes = asciiDigits(it.groupValues[2]).toIntOrNull() ?: return null
            return "${hours * 60 + minutes} دقیقه"
        }
    // Round 43: bare digit hours ("3 ساعت", Khakee; "2 ساعت",
    // the kid who would be king) — an hour count with no minutes.
    cachedRegex("""^([0-9۰-۹٠-٩]+)\s*ساعت$""").find(trimmed)?.let {
        val hours = asciiDigits(it.groupValues[1]).toIntOrNull() ?: return null
        return "${hours * 60} دقیقه"
    }
    val wordHours = mapOf("یک" to 60, "دو" to 120, "سه" to 180, "چهار" to 240)
    // Round 43: word hour plus digit minutes ("یک ساعت و 42 دقیقه",
    // Midnight; "یک ساعت و 31 دقیقه", Siccin 2) — the word-hour
    // loop below only matched a bare "یک ساعت". Anchored with $: a
    // long value starting with a word hour may carry a prose tail
    // that splitShortFieldProse must extract as the plot — the
    // find-first below handles short junk-suffixed values instead.
    cachedRegex("""^(یک|دو|سه|چهار)\s*ساعت\s*(?:و\s*)?([0-9۰-۹٠-٩]+)\s*دقیقه$""")
        .find(trimmed)?.let {
            val base = wordHours[it.groupValues[1]] ?: return null
            val minutes = asciiDigits(it.groupValues[2]).toIntOrNull() ?: return null
            return "${base + minutes} دقیقه"
        }
    for ((word, minutes) in wordHours) {
        if (trimmed == "$word ساعت" || trimmed == "$word ساعت و نیم" ||
            cachedRegex("""^$word ساعت$""").matches(trimmed)
        ) {
            return if ("نیم" in trimmed) "${minutes + 30} دقیقه" else "$minutes دقیقه"
        }
    }
    val miangin = cachedRegex(
        """^(?:به\s+طور\s+)?میانگین(?:\s+هر\s+قسمت)?\s+([0-9۰-۹٠-٩]+)\s*دقیقه$"""
    ).find(trimmed)
        ?: cachedRegex(
            """^هر\s+قسمت\s+میانگین\s+([0-9۰-۹٠-٩]+)\s*دقیقه$"""
        ).find(trimmed)
    miangin?.let {
        val minutes = asciiDigits(it.groupValues[1]).toIntOrNull() ?: return null
        return "$minutes دقیقه"
    }
    // Round 43: trailing junk after a valid head ("128 دقیقه 720x265",
    // "103 دقیقه اره", "134 دقیقه؛ ۱۳۳ دقیقه", "59 دقیقه | محصول کشور
    // آمریکا", "-178 دقیقه"), a duration mid-value ("می شوند؛ 129
    // دقیقه", The Trial of the Chicago 7), a clock with junk
    // ("01:39:13 زیرنویس چسبیده فارسی: دارد", White Snake) and Arabic
    // letter forms ("112 دقيقه", Rango) — take the first
    // duration-shaped fragment in reading order instead of leaving
    // the raw junk. One combined alternation, so find() returns the
    // leftmost fragment; same rule as formatDuration, so the header
    // and the مدت card never disagree. A "هر قسمت" value is
    // per-episode, not a film runtime — it stays verbatim.
    // Round 43: a value that is already exactly "N دقیقه" needs no
    // rewriting — leave the provider's own digits alone (Raya:
    // "۱۰۷ دقیقه" must stay Persian-digit; the display localises
    // digits anyway). A glued "99دقیقه" is not clean — it still goes
    // through the fragment extraction below and gains its space.
    // Round 110: a whole Latin duration ("100min", "100 min",
    // "2h15m", "1h") normalises to "N دقیقه" like every
    // other shape, instead of staying raw Latin in the card.
    cachedRegex(
        """^(?:([0-9]+)\s*h\s*(?:([0-9]+)\s*(?:mins?|minutes?|m))?|([0-9]+)\s*(?:mins?|minutes?))$""",
        RegexOption.IGNORE_CASE
    ).find(asciiDigits(trimmed))?.let { match ->
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val minutes = match.groupValues[2].toIntOrNull()
            ?: match.groupValues[3].toIntOrNull() ?: 0
        val total = hours * 60 + minutes
        if (total > 0) return "$total دقیقه"
    }
    if (cachedRegex("""^[0-9۰-۹٠-٩]+\s+دقیقه$""").matches(trimmed)) return null
    if ("هر قسمت" in trimmed.replace('\u200C', ' ')) return null
    // Round 43: a kind-qualified duration ("دوبله 45 دقیقه",
    // "زیرنویس چسبیده 90 دقیقه") is already in its proper form —
    // the kind word says WHICH version the runtime belongs to.
    // The fragment extraction below would strip it and leave a
    // bare "45 دقیقه"; leave the value alone instead.
    if (cachedRegex("""^(?:دوبله|زیرنویس|چسبیده)(?:\s+(?:فارسی|پارسی|چسبیده))*\s+[0-9۰-۹٠-٩]""")
            .containsMatchIn(trimmed)
    ) return null
    // Round 43 (plot-loss guard): the fragment extraction below
    // must NOT run on long values. A long مدت value is a duration
    // head followed by a prose tail, and the post-processing loop
    // calls splitShortFieldProse AFTER this normalisation to move
    // that tail into the plot — normalising first shortens the value
    // and the tail (the plot) is lost (Divergent, 12 Years a Slave,
    // Never Back Down). Threshold 45 mirrors splitShortFieldProse's
    // own minimum; every junk-suffixed duration in the corpus is
    // shorter than that.
    if (trimmed.length >= 45) return null
    val flattened = trimmed.replace('ي', 'ی').replace('ك', 'ک')
    val fragmentRegex = cachedRegex(
        """(\d{1,2}):(\d{2})(?::(\d{2}))?""" +
            """|([0-9۰-۹٠-٩]+)\s*ساعت\s*(?:و\s*)?([0-9۰-۹٠-٩]+)\s*دقیقه""" +
            """|([0-9۰-۹٠-٩]+)\s*دقیقه|([0-9۰-۹٠-٩]+)\s*ساعت"""
    )
    val asciiFlat = asciiDigits(flattened)
    fragmentRegex.find(asciiFlat)?.let { match ->
        val groups = match.groupValues
        val total = when {
            groups[1].isNotEmpty() -> {
                val hours = groups[1].toIntOrNull() ?: return null
                val minutes = groups[2].toIntOrNull() ?: return null
                val seconds = groups[3].toIntOrNull() ?: 0
                hours * 60 + minutes + if (seconds >= 30) 1 else 0
            }
            groups[4].isNotEmpty() -> {
                val hours = groups[4].toIntOrNull() ?: return null
                val minutes = groups[5].toIntOrNull() ?: return null
                hours * 60 + minutes
            }
            groups[6].isNotEmpty() -> groups[6].toIntOrNull() ?: return null
            groups[7].isNotEmpty() -> (groups[7].toIntOrNull() ?: return null) * 60
            else -> return null
        }
        return "$total دقیقه"
    }
    return null
}

/** A long prose tail inside a short field card (نام/مدت زمان/تاریخ
 * انتشار): the head stays in the card, the tail (≥ 40 chars) is a
 * plot head. Returns (head, tail) or null. */
private fun splitShortFieldProse(label: String, value: String): Pair<String, String>? {
    val trimmed = value.trim()
    if (trimmed.length < 45) return null
    when {
        // Round 43: the bare "مدت" label is the same field as
        // "مدت زمان" — its prose tails split off as plot heads too
        // (Never Back Down 3994: "101 دقیقه کیس واکر...").
        label == DURATION_LABEL || label == "مدت" -> {
            val head = cachedRegex(
                """^(\d{1,2}:\d{2}(?::\d{2})?|\d+\s*دقیقه|\d+\s*ساعت(?:\s*\d+\s*دقیقه)?)"""
            ).find(trimmed) ?: return null
            val tail = trimmed.substring(head.range.last + 1).trim()
            if (tail.length < 40) return null
            val headText = normalizeDurationValue(head.groupValues[1]) ?: head.groupValues[1]
            return headText to tail
        }
        label.startsWith("نام") -> {
            val head = cachedRegex("""^(.*?\b(?:19|20)\d{2}\b)\s+(.{40,})$""", RegexOption.DOT_MATCHES_ALL)
                .find(trimmed) ?: return null
            return head.groupValues[1].trim() to head.groupValues[2].trim()
        }
        label.startsWith("سال") || label.startsWith("تاریخ") -> {
            val head = cachedRegex("""^((?:19|20)\d{2}\b|[^ ]+\s+(?:19|20)\d{2}\b)""")
                .find(trimmed) ?: return null
            val tail = trimmed.substring(head.range.last + 1).trim()
            if (tail.length < 40) return null
            return head.groupValues[1].trim() to tail
        }
        label.startsWith("امتیاز") -> {
            val head = cachedRegex(
                """^([0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?\s*(?:/\s*10|از\s*10))"""
            ).find(trimmed) ?: return null
            val tail = trimmed.substring(head.range.last + 1).trim()
            if (tail.length < 40) return null
            return head.groupValues[1].trim() to tail
        }
    }
    return null
}

private fun normalizedLabelText(text: String): String =
    stripTatweel(text).replace('‌', ' ').replace('ٔ', ' ')
        .replace(cachedRegex("\\s+"), " ").trim()

/**
 * Round 128 (item 9): is [label] a fact the details header
 * already shows, so its info row would only duplicate it?
 * «تاریخ انتشار» (full release date) is NOT a duplicate of the
 * header year and stays; only the bare year labels drop.
 */
internal fun isHeaderDuplicateField(
    label: String,
    headerShowsCountry: Boolean,
    headerShowsYear: Boolean,
    headerShowsDuration: Boolean,
    headerRating: Double?
): Boolean = when {
    headerShowsCountry && (label == "محصول کشور" || label == "کشور") -> true
    headerShowsYear && (label == "سال انتشار" || label == "سال تولید") -> true
    headerShowsDuration && label == "مدت زمان" -> true
    headerRating != null && headerRating > 0 && label in setOf(
        "امتیاز", "امتیاز فیلم", "امتیاز سریال", "امتیاز انیمیشن", "امتیاز انیمه"
    ) -> true
    else -> false
}

/** Round 128 (item 9): collapsed summary line count. */
internal const val SUMMARY_COLLAPSED_LINES = 3

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DescriptionDetailsSection(
    description: String,
    modifier: Modifier = Modifier,
    /**
     * Container format (e.g. "mkv") derived from the item's source
     * URLs by the caller (round 16): ~7% of older items carry no
     * "فرمت:" line in their description, so without this the format
     * card would be missing entirely. Only used when the description
     * itself has no فرمت field — never shown twice.
     */
    fallbackFormat: String? = null,
    /**
     * (Token, size) pairs read off the item's own sources (round 18):
     * sizes the provider embeds at the head of a source quality
     * string ("949 MB دوبله 720X265") for items whose description
     * carries no حجم line at all (Logan). A token the description
     * could not size takes a fallback pair only when exactly one is
     * compatible by number and variant; a fallback pair for a token
     * the description never listed renders as an extra pill.
     */
    fallbackPairs: List<QualitySizePair> = emptyList(),
    /**
     * The item's source quality strings (round 19): when the
     * description's token/size counts mismatch, the card recovers
     * sizes only for the qualities the sources actually carry
     * ("Im Beginning To See the Light": tokens 720/1080/480, sizes
     * 990 MB + 2.03 GB, sources only 720 + 1080) — the same rule
     * [withDescriptionSizes] applies to the sources themselves.
     */
    sourceQualities: List<String> = emptyList(),
    /**
     * Exact probed (token, size) pairs already known for the
     * item's movie sources (SourceSizeProbe's cached peek,
     * wired by the movie screen — no new probe starts for
     * the chips). An exact size outranks the description's
     * stated size on its chip. Series passes none: its chip
     * states the per-episode size, which one episode's
     * exact bytes must not replace.
     */
    exactPairs: List<QualitySizePair> = emptyList(),
    /**
     * The `imdb` field the header shows (round 19, §7-26): the
     * description's parsed rating disagrees with it on 3.8% of
     * items (125/3,300), so the app showed two different numbers
     * for one title. When present, the امتیاز card uses this value
     * (same source, fresher) instead of the stale text rating.
     */
    headerRating: Double? = null,
    /**
     * Round 58, item 8: the plot card heading names the type —
     * «خلاصه فیلم» / "Movie summary" for a movie, «خلاصه سریال» /
     * "Series summary" for a series. Heading text only; parsing is
     * untouched. Defaults to movie (the original heading site).
     */
    isSeries: Boolean = false,
    /**
     * Round 58 (item 7): the item title as shown in the details
     * header; it heads the copied description text. Null copies the
     * fields/plot only.
     */
    copyTitle: String? = null,
    /**
     * Cast & Crew card tap: (person search name, credit kind).
     * Round 130: the details screens navigate to the dedicated
     * person-results screen (genre-results screen type), where
     * the name filters both tabs. Null renders the cards
     * non-tappable (no caller today — both details screens
     * pass it).
     */
    onCreditClick: ((String, CreditKind) -> Unit)? = null,
    /**
     * Round 128 (item 9): facts the details header already shows
     * (country / year / duration) are not repeated as info rows
     * below it; the main rating row likewise drops when
     * [headerRating] is shown in the header. Copy text is
     * unchanged — it still carries every field.
     */
    headerShowsCountry: Boolean = false,
    headerShowsYear: Boolean = false,
    headerShowsDuration: Boolean = false,
    /**
     * Computed average episode duration in minutes (series
     * only, passed by the series screen from the probed
     * episode durations). Rendered as one توضیحات fact —
     * «مدت میانگین هر قسمت» / "Average episode duration" —
     * right after the episode count, in the collapsed card
     * and in the copy text. Null (unknown / movie) shows
     * nothing; a provider مدت زمان row is relabelled to
     * this fact instead of duplicating it (see
     * [withAverageEpisodeDuration]).
     */
    averageDurationMinutes: Int? = null
) {
    val context = LocalContext.current
    val language = LanguageUtils.getSavedLanguage(context)
    val parsed = remember(description, headerRating) {
        val base = parseDescriptionSectionsCached(description)
        if (headerRating != null && headerRating > 0) {
            // Only the main /10 rating ("امتیاز", "امتیاز فیلم",
            // "امتیاز سریال", …) — never "امتیاز منتقدین", which is
            // a 0–100 critic score (Seven: 65) and must not be
            // replaced by the /10 field.
            val isMainRating = { label: String ->
                label == "امتیاز" || label == "امتیاز فیلم" ||
                    label == "امتیاز سریال" || label == "امتیاز انیمیشن" ||
                    label == "امتیاز انیمه"
            }
            val formatted = formatRatingOutOf10(headerRating, language)
            val descRating = base.fields.firstOrNull { isMainRating(it.label) }
                ?.value?.let { cachedRegex("""[0-9۰-۹٠-٩]+(?:[.,/٫][0-9۰-۹٠-٩]+)?""").find(it)?.value }
                ?.let {
                    // Round 20 (C): convert Persian/Arabic-Indic
                    // digits to Latin BEFORE toDoubleOrNull — the old
                    // code parsed "۸٫۶" as null and fell back to the
                    // stale text rating, hiding the garble for
                    // Persian-digit items while ASCII-digit items
                    // garbled.
                    asciiDigits(it).replace('٫', '.').replace(',', '.')
                        .let { num -> num.toDoubleOrNull() }
                }
            if (descRating == null || kotlin.math.abs(descRating - headerRating) > 0.05) {
                val replaced = base.fields.map { f ->
                    if (isMainRating(f.label)) f.copy(value = formatted) else f
                }
                val withRating = if (replaced.any { isMainRating(it.label) }) replaced
                else (replaced + DescriptionField("امتیاز", formatted)).sortedBy { it.order }
                base.copy(fields = withRating)
            } else base
        } else base
    }
    // Format fallback: inject the caller's format as a parsed field
    // (same order as a real "فرمت" line) only when the description
    // has none of its own.
    val averageDurationLabel =
        stringResource(R.string.average_episode_duration)
    val fields = remember(
        parsed, fallbackFormat, averageDurationMinutes,
        averageDurationLabel, language
    ) {
        val withFormat = if (fallbackFormat.isNullOrBlank() ||
            parsed.fields.any { it.label.startsWith("فرمت") }) {
            parsed.fields
        } else {
            (parsed.fields + DescriptionField("فرمت", fallbackFormat))
                .sortedBy { it.order }
        }
        // The average fact joins the field list itself, so
        // the info card and the copy text show it in the
        // same position (after the episode count). The
        // value goes through the shared duration formatter
        // («۵۴ دقیقه», «۱ ساعت و … دقیقه» in fa) exactly
        // like every other duration in the app.
        withAverageEpisodeDuration(
            fields = withFormat,
            averageDurationMinutes = averageDurationMinutes,
            label = averageDurationLabel,
            formattedValue = averageDurationMinutes?.let {
                formatDurationText(formatDurationMinutes(it), language)
            }.orEmpty()
        )
    }
    // The whole section expands/collapses like the old description
    // text did (round 16): collapsed it shows the first few fields +
    // the plot, expanded everything. Reset per item.
    var sectionExpanded by remember(description) { mutableStateOf(false) }
    // Collapse brings the section toggle back into view (same
    // rule as the summary toggle in ExpandableText).
    val sectionToggleBringIntoView =
        remember { BringIntoViewRequester() }
    val sectionToggleScope = rememberCoroutineScope()

    // Nothing parsed: keep the old plain rendering so no information
    // is ever lost to a parser miss.
    if (fields.isEmpty() && parsed.plot.isBlank()) {
        // No real description (blank, or the legacy English
        // "No description available" placeholder older versions
        // stored): show the localized placeholder instead of raw
        // English in the Persian UI (round 55).
        val fallback = if (description.isBlank() ||
            description.trim() == "No description available"
        ) {
            stringResource(R.string.no_description_available)
        } else {
            description
        }
        ExpandableText(text = fallback, modifier = modifier, copyTitle = copyTitle)
        return
    }

    // Round 58 (item 7): the quality/size computation is hoisted
    // above the section Column (it used to sit after the header row)
    // so the header copy button can build the copied text from the
    // same pairs/range the quality card renders. Same remembers,
    // same keys, same values — display is unchanged.
    val qualitySizes = remember(description, fields) {
        val base = parseDescriptionQualitySizesCached(description)
        // Round 20: a حجم value the parser split out of another
        // line ("حجم آن 2.48 گیگابایت است", Road Runner) has no
        // حجم line in the raw description, so the matcher sees no
        // sizes at all — re-run it on the parsed حجم field value
        // so the size still lands on its quality pill instead
        // of vanishing with the حجم aggregate row.
        if (base.pairs.isEmpty() && base.sharedRange == null &&
            base.unmatchedSizes.isEmpty() && base.mismatchTokens.isEmpty()
        ) {
            val volValue = fields.firstOrNull { it.isVolume }?.value
            if (!volValue.isNullOrBlank()) {
                parseDescriptionQualitySizesCached("حجم: $volValue")
            } else base
        } else base
    }
    val qualitySharedRange = qualitySizes.sharedRange
    // Source-restricted recovery (see sourceQualities): the
    // description matcher returns no pairs on a count mismatch,
    // but the pills can still be sized when the mismatch
    // disappears once tokens the item has no source for are
    // excluded.
    val qualitySizePairs = remember(qualitySizes, sourceQualities) {
        if (qualitySizes.pairs.isNotEmpty() ||
            qualitySizes.mismatchTokens.isEmpty() ||
            qualitySizes.mismatchSizes.isEmpty()
        ) {
            qualitySizes.pairs
        } else {
            // A teaser's number is not a film quality the item
            // has a source for: it must not keep a mismatch
            // token (and its size) alive for the chips.
            val sourceNumbers = sourceQualities
                .filter { !isTrailerQuality(it) }
                .mapNotNull { qualityNumberOf(it) }.toSet()
            val restricted = qualitySizes.mismatchTokens
                .filter { qualityNumberOf(it) in sourceNumbers }
                .distinctBy { normalizeQualityToken(it) }
            if (restricted.size == qualitySizes.mismatchSizes.size) {
                val ordered = restricted.withIndex().sortedWith(
                    compareBy(
                        { qualityNumberOf(it.value)?.toIntOrNull() ?: Int.MAX_VALUE },
                        { qualityVariantRank(it.value) },
                        { it.index }
                    )
                )
                val sortedSizes = qualitySizes.mismatchSizes.sortedBy { it.bytes }
                ordered.zip(sortedSizes).map { (indexed, size) ->
                    QualitySizePair(indexed.value, size)
                }
            } else qualitySizes.pairs
        }
    }
    // There is no separate حجم aggregate row, movie or
    // series: matched sizes fold into the quality chips,
    // and sizes no quality claimed (unmatchedSizes — Clear
    // and Present Danger: 2 qualities, 4 sizes, one sub +
    // one dub track per quality) are not listed anywhere —
    // each chip shows its exact size when one is known
    // (probed, description, or a single compatible source
    // size) and the quality alone when none is. A حجم value
    // that is prose rather than a size list keeps its
    // یادداشت row below.
    val hasFoldedSizes = qualitySizePairs.isNotEmpty() ||
        qualitySizes.sharedRange != null

    // This Column does NOT animate, and neither does any
    // animateContentSize (removed — see EXPAND_ANIMATION_MS):
    // the summary text changes height in one layout pass and
    // the info card's extra rows + quality animate through
    // AnimatedVisibility, so siblings glide/move with the
    // expanding block instead of jumping or overlapping.
    // Round 128 (item 9): 24dp between sections, 8dp inside
    // each. Slice A order: summary, info («توضیحات»), cast &
    // crew below it, about — cast sat above the info card
    // before, Jason moved it below «توضیحات».
    // The header meta above stays frameless (Jason's standing
    // rule); the description field boxes that already existed
    // merge into ONE info card of label:value rows with subtle
    // dividers. Round 130: the quality chips live INSIDE that
    // «توضیحات» / Description info card; round 132: at its
    // very END, shown ONLY after «نمایش کامل توضیحات» expands it.
    // Summary/cast/about are frameless.
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        val renderFields = fields.filter {
            !it.isGenre && !isHeaderDuplicateField(
                it.label, headerShowsCountry, headerShowsYear,
                headerShowsDuration, headerRating
            )
        }
        // Cast/crew fields that split cleanly into person names
        // merge into the ONE «دست‌اندرکاران» / Cast & Crew photo
        // section below (round 129 addition, CastCrewSection.kt);
        // fields that do not split keep their info-card text row.
        val creditChipsByField = remember(renderFields) {
            renderFields.associateWith { splitCreditNames(it.label, it.value) }
        }
        val creditFields = renderFields.filter { creditChipsByField[it] != null }
        // No quality section in the description any more
        // (Jason's request): the کیفیت field and the
        // quality/size chips do not render here. The copy
        // text below still includes quality.
        // Info rows: everything else. A حجم size list never
        // renders as its own aggregate row — matched,
        // unmatched, or unparseable as pairs — while a
        // size-less حجم prose line stays a یادداشت row
        // (round 20).
        val infoFields = renderFields.filter {
            creditChipsByField[it] == null && !it.isQuality &&
                // ژانر/موضوع and فرمت do not display in the
                // description (Jason's request); genre chips
                // above the plot summary collect ژانر/موضوع
                // from the text, and the copy text still
                // carries all of them.
                !it.label.trim().startsWith("موضوع") &&
                !it.label.trim().startsWith("ژانر") &&
                !it.label.trim().startsWith("فرمت") &&
                !(it.isVolume && (hasFoldedSizes ||
                    qualitySizes.unmatchedSizes.isNotEmpty() ||
                    isVolumeSizeList(it.value)))
        }.map {
            if (it.isVolume) it.copy(label = NOTE_LABEL) else it
        }.let { orderDescriptionInfoFields(it) }
        // Collapsed: at most four priority facts for the
        // type (series episode|average, network|status;
        // movie duration|date, language|age), filled from
        // the next priorities when one is missing; names,
        // format, rank, awards, subtitle/dub and other
        // titles are expanded-only (see
        // splitDescriptionInfoFields). The font scale
        // feeds the full-width threshold so large fonts
        // pair fewer values.
        val infoFontScale = LocalDensity.current.fontScale
        // Always-composed head rows; the rest (+ quality) live
        // in AnimatedVisibility below, so expanding animates
        // only the extra block's height and the head rows
        // never move.
        val (collapsedInfoFields, extraInfoFields) =
            splitDescriptionInfoFields(
                infoFields, isSeries, infoFontScale
            )

        // Copy button: copies the FULL description as clean
        // ordered text exactly as displayed (round 58, item 7),
        // never the raw block, and confirms with the
        // «توضیحات کپی شد» toast. Small (40dp button, 18dp
        // icon) and seated immediately beside the
        // «توضیحات» / Description heading — it copies the
        // descriptions, so it no longer sits on the summary
        // heading (Jason's screenshot); only when there is no
        // info card at all does it stay beside the summary
        // (or the lone description heading), so the copy
        // action is never lost. The button carries the
        // «کپی توضیحات» semantics label itself; the icon is
        // decorative.
        val copyLabel = stringResource(R.string.copy_description)
        @Composable
        fun CopyButton() {
            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                            context.getString(R.string.description_clipboard_label),
                            buildDescriptionCopyText(
                                title = copyTitle,
                                fields = fields,
                                plot = parsed.plot,
                                about = parsed.about,
                                plotHeading = context.getString(
                                    if (isSeries) R.string.plot_summary_series_label
                                    else R.string.plot_summary_movie_label
                                ),
                                language = language,
                                qualityPairs = qualitySizePairs,
                                fallbackPairs = fallbackPairs,
                                exactPairs = exactPairs,
                                sourceQualities = sourceQualities,
                                sharedRange = qualitySharedRange
                            )
                        )
                    )
                    android.widget.Toast.makeText(
                        context, R.string.description_copied,
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.size(40.dp)
                    .tvFocusItem("description-copy")
                    .tvFocusBorder(CircleShape)
                    .semantics {
                        contentDescription = copyLabel
                    }
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // The card exists whenever any info field does —
        // an item whose fields are all expanded-only
        // (names/format/…) has an empty collapsed head and
        // the card itself waits behind the toggle, like
        // the quality-only shape.
        val hasInfoCard = infoFields.isNotEmpty()
        // Summary first, frameless, 3 lines collapsed with
        // Show more / Show less (round 128, item 9; was a card
        // after the fields, collapsed to 2 lines).
        if (parsed.plot.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeading(
                        text = stringResource(
                            if (isSeries) R.string.plot_summary_series_label
                            else R.string.plot_summary_movie_label
                        ),
                        icon = Icons.Default.Description
                    )
                    // Copy lives on the «توضیحات» heading
                    // below; here only as the fallback when
                    // there is no info card to carry it.
                    if (!hasInfoCard) CopyButton()
                }
                ExpandableText(
                    text = parsed.plot,
                    collapsedMaxLines = SUMMARY_COLLAPSED_LINES,
                    showCopyButton = false,
                    toggleOnCard = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeading(
                    text = stringResource(R.string.description_label),
                    icon = Icons.Default.Description
                )
                CopyButton()
            }
        }

        // Info («توضیحات» / Description): ONE card, label:value
        // rows, subtle dividers. The quality chips (کیفیت
        // فیلم/سریال with their sizes) sit at the very END of
        // this card and appear ONLY after the «نمایش کامل
        // توضیحات» toggle expands it — never while collapsed,
        // never as a standalone section. The toggle therefore
        // also shows when quality is the only hidden row
        // (few/no info rows), so the chips stay reachable.
        // Chips are smaller, flat informational tags
        // (32dp, no fill, not tappable) with their size
        // merged in, flowing from the card's start side
        // in ascending quality order.
        //
        // Expand/collapse (Claude's fix): the head rows are
        // always composed; the EXTRA rows + quality live in
        // AnimatedVisibility (expand/shrinkVertically + fade),
        // whose animated height the parent sees every frame —
        // the toggle and everything below glide with it, no
        // jump, no overlap (the old animateContentSize card
        // box laid children out at final positions instantly).
        // Collapsing brings the toggle back into view.
        @Composable
        fun InfoDivider() {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant
                    .copy(alpha = 0.5f)
            )
        }
        // One fact cell: small muted label above, stronger
        // value below (the old side-by-side label column
        // wasted half the card width and made every fact a
        // tall row). Short facts pair two-to-a-row; names,
        // rank/awards, subtitle/dub, other titles, notes and
        // long values take the full width (see
        // DescriptionInfoLayout.kt for the rules).
        @Composable
        fun InfoFieldCell(
            field: DescriptionField,
            modifier: Modifier = Modifier
        ) {
            Column(
                modifier = modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = field.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                // Value block pinned to the start edge under
                // its label: a Latin value (original name,
                // "54m", mkv) renders in an LTR paragraph
                // inside DescriptionFieldValue, which would
                // otherwise hug the far edge of the cell.
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopStart
                ) {
                    DescriptionFieldValue(
                        field = field,
                        language = language,
                        maxLines = Int.MAX_VALUE,
                        fontWeight = if (
                            isDescriptionNameField(field)
                        ) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Medium
                        }
                    )
                }
            }
        }
        @Composable
        fun InfoRow(row: List<DescriptionField>) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.Top
            ) {
                row.forEachIndexed { index, field ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier.width(1.dp)
                                .fillMaxHeight()
                                .padding(vertical = 8.dp)
                                .background(
                                    MaterialTheme.colorScheme
                                        .outlineVariant
                                        .copy(alpha = 0.5f)
                                )
                        )
                    }
                    InfoFieldCell(
                        field = field,
                        modifier = Modifier.weight(1f).padding(
                            start = if (index == 0) 12.dp else 8.dp,
                            end = if (index == row.lastIndex &&
                                row.size > 1
                            ) {
                                12.dp
                            } else if (row.size == 1 &&
                                descriptionInfoFieldIsFullWidth(
                                    field, infoFontScale
                                )
                            ) {
                                12.dp
                            } else {
                                8.dp
                            }
                        )
                    )
                }
                // A lone short fact (its pair partner is in
                // the extra block or does not exist) keeps
                // its half width instead of stretching.
                if (row.size == 1 &&
                    !descriptionInfoFieldIsFullWidth(
                        row[0], infoFontScale
                    )
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        @Composable
        fun InfoRows(
            fields: List<DescriptionField>,
            leadingDivider: Boolean = false
        ) {
            descriptionInfoRows(fields, infoFontScale)
                .forEachIndexed { index, row ->
                    if (index > 0 || leadingDivider) InfoDivider()
                    InfoRow(row)
                }
        }
        // An extra block of at most two rows needs no
        // «نمایش کامل توضیحات» toggle: it simply shows.
        val extraRowCount = remember(
            extraInfoFields, infoFontScale
        ) {
            descriptionInfoRows(extraInfoFields, infoFontScale).size
        }
        val showExtraAlways = extraRowCount <= 2
        val hasExtraInfo = extraInfoFields.isNotEmpty() &&
            !showExtraAlways
        val showInfoToggle = hasExtraInfo
        if (hasInfoCard) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (parsed.plot.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeading(
                            text = stringResource(R.string.description_label),
                            icon = Icons.Default.Description
                        )
                        CopyButton()
                    }
                }
                // Outer AnimatedVisibility only bites in the
                // quality-only shape (no head rows): collapsed
                // there is no empty card frame, expanding
                // animates the whole card in. With head rows
                // it is always visible and the inner
                // AnimatedVisibility animates the extra block.
                AnimatedVisibility(
                    visible = collapsedInfoFields.isNotEmpty() ||
                        sectionExpanded || showExtraAlways,
                    enter = expandVertically(
                        animationSpec = tween(
                            durationMillis = EXPAND_ANIMATION_MS
                        )
                    ) + fadeIn(
                        animationSpec = tween(
                            durationMillis = EXPAND_ANIMATION_MS
                        )
                    ),
                    exit = shrinkVertically(
                        animationSpec = tween(
                            durationMillis = EXPAND_ANIMATION_MS
                        )
                    ) + fadeOut(
                        animationSpec = tween(
                            durationMillis = EXPAND_ANIMATION_MS
                        )
                    )
                ) {
                    Card(
                        shape = SmallCardShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            InfoRows(collapsedInfoFields)
                            AnimatedVisibility(
                                // Quality-only: the outer
                                // AnimatedVisibility already
                                // animates, so the extra block
                                // stays composed inside it
                                // (one animation, not two).
                                visible = sectionExpanded ||
                                    showExtraAlways ||
                                    collapsedInfoFields.isEmpty(),
                                enter = expandVertically(
                                    animationSpec = tween(
                                        durationMillis =
                                            EXPAND_ANIMATION_MS
                                    )
                                ) + fadeIn(
                                    animationSpec = tween(
                                        durationMillis =
                                            EXPAND_ANIMATION_MS
                                    )
                                ),
                                exit = shrinkVertically(
                                    animationSpec = tween(
                                        durationMillis =
                                            EXPAND_ANIMATION_MS
                                    )
                                ) + fadeOut(
                                    animationSpec = tween(
                                        durationMillis =
                                            EXPAND_ANIMATION_MS
                                    )
                                )
                            ) {
                                Column {
                                    InfoRows(
                                        extraInfoFields,
                                        leadingDivider =
                                            collapsedInfoFields
                                                .isNotEmpty() &&
                                                extraInfoFields
                                                    .isNotEmpty()
                                    )
                                }
                            }
                        }
                    }
                }
                if (showInfoToggle) {
                    ShowMoreLessButton(
                        expanded = sectionExpanded,
                        onClick = {
                            val collapsing = sectionExpanded
                            sectionExpanded = !sectionExpanded
                            if (collapsing) {
                                // Once the shrink animation has
                                // landed, scroll the toggle back
                                // into view if the collapse left
                                // it above the viewport; a no-op
                                // when it is already visible.
                                sectionToggleScope.launch {
                                    delay(
                                        EXPAND_ANIMATION_MS.toLong() + 32
                                    )
                                    if (!sectionExpanded) {
                                        try {
                                            sectionToggleBringIntoView
                                                .bringIntoView()
                                        } catch (
                                            _: IllegalStateException
                                        ) {
                                            // Detached mid-scroll.
                                        }
                                    }
                                }
                            }
                        },
                        focusKey = "description-section-toggle",
                        onCard = false,
                        moreLabelRes =
                            R.string.description_info_show_more,
                        lessLabelRes =
                            R.string.description_info_show_less,
                        modifier = Modifier.bringIntoViewRequester(
                            sectionToggleBringIntoView
                        )
                    )
                }
            }
        }

        // «دست‌اندرکاران» / Cast & Crew (round 129 addition;
        // slice A: BELOW the «توضیحات» info card above, on
        // movie and series alike — this one shared section):
        // every credit field merged into one horizontal
        // photo-card row, frameless like the sliders it replaces
        // (the 24dp section gap and 8dp inner gap only). A
        // person in several fields is one card with combined
        // roles; tapping opens that person's results screen.
        val castCrewPeople = remember(creditFields, creditChipsByField) {
            mergeCastCrew(
                creditFields.map { it.label to creditChipsByField[it]!! }
            )
        }
        if (castCrewPeople.isNotEmpty()) {
            CastCrewSection(
                people = castCrewPeople,
                onCreditClick = onCreditClick,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // A second prose block (Wikipedia-style intro, "درباره …:"
        // blocks): frameless after the cast section, labelled
        // درباره — never swallowed into a field or the plot.
        if (parsed.about.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DescriptionFieldLabel("درباره")
                ExpandableText(
                    text = parsed.about,
                    collapsedMaxLines = SUMMARY_COLLAPSED_LINES,
                    showCopyButton = false,
                    toggleOnCard = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DescriptionFieldLabel(
    label: String,
    /** Inside the info card the label matches the fact
     * cells: small and muted above the value. */
    muted: Boolean = false
) {
    if (label.isNotBlank()) {
        Text(
            text = label,
            style = if (muted) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.bodySmall
            },
            fontWeight = if (muted) {
                FontWeight.SemiBold
            } else {
                FontWeight.Bold
            },
            color = if (muted) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.padding(bottom = 2.dp)
        )
    }
}

@Composable
private fun DescriptionFieldCard(
    field: DescriptionField,
    language: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = SmallCardShape,
        modifier = modifier
    ) {
        // Round 94: the column fills the (equal-height) grid
        // row and spreads label/value to its two edges, so a
        // one-line card beside a wrapped neighbour no longer
        // leaves all the dead space under its value — labels
        // align at the top, values at the bottom, both rows.
        // Full-width cards size to content, so nothing moves.
        // Round 96: compact — label and value together at top,
        // no SpaceBetween dead space in equal-height rows.
        Column(
            modifier = Modifier.fillMaxHeight()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            DescriptionFieldLabel(field.label)
            DescriptionFieldValue(
                field = field,
                language = language,
                maxLines = if (field.isFullWidth) Int.MAX_VALUE else 4
            )
        }
    }
}

/**
 * Round 128 (item 9): a field's displayed value, shared by the
 * legacy field card and the one-card info rows so country/network
 * translation, digit localisation and the LTR-block rules cannot
 * drift between them.
 */
@Composable
private fun DescriptionFieldValue(
    field: DescriptionField,
    language: String,
    maxLines: Int,
    fontWeight: FontWeight = FontWeight.Normal
) {
        // Round 20: country values come from the Persian
        // description text ("آمریکا، انگلستان"), so in EN locale
        // translate each country token — same CountryNames helper
        // as the filters and the Search flag row. Unknown tokens
        // pass through unchanged.
        // Round 53 (item 5): remembered — toggling the section
        // recomposes every field card, and the country lookup +
        // digit localisation are regex scans that should not
        // rerun on the tap frame.
        val displayValue = remember(field, language) {
            val raw = when {
                language != "fa" &&
                    (field.label == "محصول کشور" || field.label == "کشور") ->
                    CountryNames.displayCountryList(field.value, language)
                // Round 59 item 14 + round 60 item 7: network
                // names Persian + English together in the fa
                // UI («شبکه: نتفلیکس · Netflix»); en keeps the
                // original. Unknown networks pass through
                // unchanged — display only, matching/filtering
                // stays on the original names.
                language == "fa" && field.label == "شبکه" ->
                    StreamingPlatforms.displayNetworkList(field.value, language)
                else -> field.value
            }
            val localised = localizeDescriptionFieldValue(
                field.label, raw, language
            )
            // «زیرنویس چسبیده پارسی + دوبله پارسی» must not
            // orphan the last «پارسی» on its own line.
            if (field.label.startsWith("زیرنویس") ||
                field.label.startsWith("دوبله")
            ) {
                subtitleDubBreakGuard(localised)
            } else {
                localised
            }
        }
        // Ratings ("8.1/10") render in an LTR block: under the
        // RTL section the bidi algorithm reorders "8.1 / 10"
        // into "10 / 8.1".
        // Round 59 item 14: judged on the DISPLAY value, so a
        // fa network card stays RTL while an en / unknown Latin
        // network name keeps the LTR block. Round 60 item 7:
        // the fa display is mixed («نتفلیکس · Netflix») and must
        // stay an RTL paragraph (Persian first, at the start
        // edge, Latin embedded) — only a value with NO Persian
        // letters at all gets the LTR block.
        // Round 67, item 2: the رتبه card follows the same rule.
        // It was forced LTR, which rendered the number-first
        // no-rank value «۲۵۰ سریال برتر دنیا» as «سریال برتر
        // دنیا ۲۵۰» (Jason's screenshot) — in an LTR paragraph
        // the leading number lands at the far end of the RTL
        // run. A Persian ranking value is an RTL paragraph
        // («رتبه ۸۵ از ۲۵۰ فیلم برتر IMDB» renders identically
        // either way; the number-first shape only reads
        // correctly RTL). Only a ranking value with no Persian
        // letters keeps the LTR block.
        val latinLetters = displayValue.count { it in 'A'..'Z' || it in 'a'..'z' }
        val persianLetters = displayValue.count { it in '\u0600'..'\u06FF' && !it.isDigit() }
        val isLtrValue = latinLetters > persianLetters ||
            field.label.startsWith("امتیاز") ||
            (field.label == RANKING_LABEL &&
                displayValue.none { it in '\u0600'..'\u06FF' }) ||
            (field.label == "شبکه" &&
                displayValue.any { it in 'A'..'Z' || it in 'a'..'z' } &&
                displayValue.none { it in '\u0600'..'\u06FF' })
        val valueText = @Composable {
            Text(
                text = displayValue,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = fontWeight,
                color = MaterialTheme.colorScheme.onSurface,
                // A grid value is capped so one long value cannot tower
                // over its row neighbour; full-width cards wrap in full.
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isLtrValue) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) { valueText() }
        } else {
            valueText()
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DescriptionQualityCard(
    qualityField: DescriptionField?,
    pairs: List<QualitySizePair>,
    fallbackPairs: List<QualitySizePair> = emptyList(),
    exactPairs: List<QualitySizePair> = emptyList(),
    sourceQualities: List<String> = emptyList(),
    sharedRange: QualitySize? = null,
    language: String,
    modifier: Modifier = Modifier,
    /**
     * Round 130: true when rendered as a row inside the
     * «توضیحات» info card — the unparseable raw fallback
     * then draws label + value frameless (a field card inside
     * the info card would be a frame in a frame). The chips
     * themselves are identical either way.
     */
    inInfoCard: Boolean = false
) {
    // One pill per quality, with its size merged INTO the pill
    // («۱۰۸۰ · ۲ گیگابایت» / "1080 · 2 GB" — round 16, unit
    // localised with the digits): no separate حجم aggregate
    // row anywhere, so the card is half as tall.
    // Pills come from the matched pairs (round 17: token-keyed, so
    // "720 x265" and "720" hold different sizes); a quality the
    // matcher could not size (count mismatch) still gets its pill
    // with no size, from the کیفیت list. When there is no list at
    // all (series: sizes only), pills come from the pairs' own
    // quality numbers, ascending. A quality with no confidently
    // matched size keeps its pill and shows no size.
    //
    // Round 18: a token with no description pair takes a fallback
    // pair (from the item's own sources) only when exactly one is
    // compatible by number AND variant — an x265 fallback never
    // sizes a plain token and vice versa. A fallback pair for a
    // token the description never listed renders as an extra pill.
    // Sizes no token claimed never render — not as bare-size
    // pills (Clear and Present Danger's "۵۵۰ مگابایت" pills
    // next to bare "۴۸۰"/"۷۲۰" misread) and not as a حجم
    // aggregate row. An exact probed size outranks the
    // description's stated size on its pill; a quality with
    // no known size shows the quality alone.
    // Round 58 (item 7): the pill computation itself lives in
    // [descriptionQualityPills] (DescriptionCopyText.kt) so the
    // copied کیفیت line is built from the identical list; the
    // rules it implements are the ones summarised above.
    val pills = descriptionQualityPills(
        qualityField, pairs, fallbackPairs, exactPairs,
        sourceQualities
    )
    if (pills.isEmpty() && sharedRange == null) {
        // Nothing parseable: keep the raw value as plain text rather
        // than dropping the information.
        if (qualityField != null) {
            if (inInfoCard) {
                Column(
                    modifier = modifier,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DescriptionFieldLabel(qualityField.label, muted = true)
                    DescriptionFieldValue(
                        field = qualityField,
                        language = language,
                        maxLines = Int.MAX_VALUE
                    )
                }
            } else {
                DescriptionFieldCard(
                    field = qualityField,
                    language = language,
                    modifier = modifier
                )
            }
        }
        return
    }
    // Label above, chips below, same start edge and
    // spacing as every other info-cell in the card
    // (muted label, 2dp under it, value at the start
    // side). The chips are flat informational tags —
    // smaller (32dp), no fill, no click/ripple — never
    // tappable-looking buttons; they carry no handler.
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DescriptionFieldLabel(
            qualityField?.label ?: "کیفیت", muted = true
        )
        // Chips, one per quality, ascending from the
        // start side (descriptionQualityPills sorts
        // ascending; the FlowRow follows the card's own
        // layout direction — right in Persian, left in
        // English, under the label), wrapping cleanly to
        // the next line, never clipped at the card edge.
        // No forced LTR: that put the chips on the
        // opposite side from the label and bidi-reordered
        // the Persian chip text unit-first («گیگابایت
        // ۱٫۴ · ۷۲۰»). In the card's direction the logical
        // text reads quality-first in both languages
        // («۷۲۰ · ۱٫۴ گیگابایت» / "720 · 1.4 GB").
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            pills.forEach { (token, size) ->
                DetailsChipSurface(
                    informational = true,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Text(
                            // Shared with the copy text
                            // (round 58, item 7).
                            text = qualityPillText(token, size, language),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        // A single per-episode size range with no per-quality
        // split ("119 تا 285 مگابایت", House MD) belongs to the
        // quality card as a range, not to a separate حجم
        // row and not to any one pill. Persian digits and
        // unit in FA, like the pills.
        if (sharedRange != null) {
            Text(
                text = formatMovieLinkSizeText(
                    CacheUtils.formatSizeRange(
                        sharedRange.bytes,
                        sharedRange.maxBytes ?: sharedRange.bytes,
                        language
                    ),
                    language
                ) ?: "", 
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        // No bare-size pills and no حجم aggregate row (see
        // the header comment).
    }
}
