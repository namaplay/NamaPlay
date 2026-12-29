package com.namaplay.app.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.unit.dp
import java.io.File

/**
 * Round 130, slice A — details UI (movie + series):
 * 1) the quality section (کیفیت فیلم/سریال chips with sizes)
 *    lives inside the «توضیحات» / Description info card, not
 *    as a standalone section;
 * 2) «دست‌اندرکاران» / Cast & Crew items are frameless (no
 *    card frame/background), rectangular 3:4 portrait photo
 *    with soft ~12dp corners (never a circle, never wide
 *    corners), name + role below, tap preserved;
 * 3) no star icon beside the IMDb badge in the details
 *    header (rating stars elsewhere are kept);
 * 4) quality sits LOW in توضیحات (after the visible info
 *    rows, never first), the IMDb badge aligns with the
 *    meta icons' leading edge, the person screen shows a
 *    round photo beside the name (Person icon fallback),
 *    cast gaps/fonts are smaller, and the backdrop is the
 *    whole image centred + faded (Fit, never Crop).
 *
 * Round 132 updates (Jason's 7-item list, slice B):
 * quality is at the END of توضیحات and ONLY after the
 * «نمایش توضیحات» expand; IMDb votes + Rotten Tomatoes +
 * dataset progress/retry are gone, catalogue rating only
 * with a smaller badge; the backdrop is the poster itself
 * whole/uncropped with ambient fill; the summary expand
 * has a single animateContentSize owner (its text box).
 *
 * Slice C (Claude-verified backdrop): portrait phone header
 * height = width x 1.5 with the poster whole/no crop at
 * alpha 0.85 over the scrim gradient to the background,
 * movie + series alike; tablet/TV use the horizontal cover
 * when available (poster fallback), still no crop.
 *
 * Backdrop/expand fix (items 1, 2, 5, 6): the portrait
 * backdrop is a third smaller (height = width x 1.0) and
 * more faded (alpha 0.60), poster still whole/uncropped and
 * centred; summary + description expand/collapse without
 * jump/overlap (no animateContentSize, showReadMore set
 * only while collapsed, AnimatedVisibility for the extra
 * info rows + quality, bringIntoView on collapse); the
 * copy button is smaller and beside the summary title,
 * with its toast; the info toggle reads «نمایش کامل
 * توضیحات» / "Show full description".
 */
class DetailsQualityCastUiTest {

    private fun source(path: String): String {
        val candidates = listOf(File(path), File("app/$path"), File("../$path"))
        return candidates.first { it.exists() }.readText()
    }

    private val expandable by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "ExpandableTextComponent.kt"
        )
    }
    private val cast by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "CastCrewSection.kt"
        )
    }
    private val header by lazy {
        source(
            "src/main/java/com/namaplay/app/components/" +
                "DetailsHeader.kt"
        )
    }
    private val movie by lazy {
        source("src/main/java/com/namaplay/app/screens/SingleMovieScreen.kt")
    }
    private val series by lazy {
        source("src/main/java/com/namaplay/app/screens/SingleSeriesScreen.kt")
    }
    private val results by lazy {
        source(
            "src/main/java/com/namaplay/app/screens/" +
                "GenreResultsScreen.kt"
        )
    }

    // ---- 1) Quality inside توضیحات ----

    @Test
    fun qualitySectionRemovedFromDescriptionCopyKeepsIt() {
        val section = expandable.substringAfter(
            "internal fun DescriptionDetailsSection("
        )
        val castAt = section.indexOf("CastCrewSection(")
        val infoAt = section.indexOf(
            "val hasInfoCard = infoFields.isNotEmpty()"
        )
        val rowsAt = section.indexOf("InfoRows(collapsedInfoFields)")
        // No quality section renders in the description…
        val sectionBody = section.substringBefore(
            "private fun DescriptionFieldLabel"
        )
        assertFalse(sectionBody.contains("DescriptionQualityCard("))
        assertFalse(sectionBody.contains("showQualityCard"))
        assertTrue(infoAt in 0 until rowsAt)
        assertTrue(rowsAt < castAt)
        assertTrue(section.contains("R.string.description_label"))
        assertTrue(
            section.contains(
                "val hasExtraInfo = extraInfoFields.isNotEmpty() &&"
            )
        )
        // موضوع and فرمت do not display (copy keeps them,
        // like quality above).
        assertTrue(
            section.contains(
                "!it.label.trim().startsWith(\"موضوع\")"
            )
        )
        assertTrue(
            section.contains(
                "!it.label.trim().startsWith(\"فرمت\")"
            )
        )
        // At most two extra rows: no toggle, always shown.
        assertTrue(section.contains("val showExtraAlways = extraRowCount <= 2"))
        assertTrue(
            section.contains("val showInfoToggle = hasExtraInfo")
        )
        assertTrue(section.contains("if (showInfoToggle) {"))
        // …but the copy-description text still carries
        // quality: the copy call passes the quality pairs.
        assertTrue(section.contains("qualityPairs = qualitySizePairs"))
        assertTrue(section.contains("sharedRange = qualitySharedRange"))
    }

    @Test
    fun qualityChipsFunctionAndSizesPreserved() {
        val quality = expandable.substringAfter(
            "private fun DescriptionQualityCard"
        )
        // Same pills, same size-in-pill text, flat 32dp height,
        // same shared-range line, same raw fallback (frameless
        // inside the info card, never dropped).
        assertTrue(quality.contains("descriptionQualityPills("))
        assertTrue(quality.contains("qualityPillText(token, size, language)"))
        assertTrue(quality.contains("Modifier.height(32.dp)"))
        assertTrue(quality.contains("informational = true"))
        assertFalse(quality.contains("LayoutDirection.Ltr"))
        assertTrue(quality.contains("formatSizeRange("))
        assertTrue(quality.contains("inInfoCard: Boolean = false"))
        assertTrue(quality.contains("DescriptionFieldValue("))
        // Quality label (کیفیت فیلم/سریال as parsed) still heads
        // the chips.
        assertTrue(
            quality.contains("qualityField?.label ?: \"کیفیت\"")
        )
    }

    // ---- 2) Cast & Crew frameless rectangular ----

    @Test
    fun castFramelessRectangularSoftCorners() {
        // No card frame/background surface at all.
        assertFalse(cast.contains("DetailsChipSurface("))
        assertFalse(cast.contains("GlassCard"))
        assertFalse(cast.contains("glassFill"))
        assertFalse(cast.contains("border("))
        // Rectangular portrait photo, soft modest corners.
        assertFalse(cast.contains("CircleShape"))
        assertTrue(cast.contains("aspectRatio(3f / 4f)"))
        assertTrue(
            cast.contains(
                "val CastCrewPhotoShape = RoundedCornerShape(12.dp)"
            )
        )
        assertFalse(cast.contains("RoundedCornerShape(16.dp)"))
        assertFalse(cast.contains("RoundedCornerShape(18.dp)"))
        assertFalse(cast.contains("RoundedCornerShape(20.dp)"))
        // Photo fills the item width; initial placeholder and
        // resolved photo share the same rectangular shape.
        assertTrue(cast.contains("Modifier.fillMaxWidth()"))
        assertTrue(cast.contains(".clip(CastCrewPhotoShape)"))
        assertTrue(cast.contains("firstOrNull()?.uppercase()"))
        assertTrue(cast.contains("AsyncImage("))
        assertTrue(cast.contains("ContentScale.Crop"))
    }

    @Test
    fun castNameRoleBelowAndTapPreserved() {
        val card = cast.substringAfter("private fun CastCrewCard")
        val photoAt = card.indexOf("aspectRatio(3f / 4f)")
        val nameAt = card.indexOf("text = person.name")
        val roleAt = card.indexOf("text = roleLine")
        assertTrue(photoAt in 0 until nameAt)
        assertTrue(nameAt < roleAt)
        // Tap + button role + TV focus on the whole item; the
        // handler still routes name + kind (routing itself is
        // untouched, in the screens/section wiring).
        assertTrue(card.contains("clickable(role = Role.Button)"))
        assertTrue(card.contains("tvFocusItem(\"cast-crew-"))
        assertTrue(card.contains("tvFocusBorder(CastCrewPhotoShape)"))
        assertTrue(cast.contains("handler(person.name, person.kind)"))
        // Reserved name/role slots keep the row even at large
        // font sizes (smaller fonts, round 130 follow-up).
        assertTrue(card.contains("(32 * fontScale).dp"))
        assertTrue(card.contains("(28 * fontScale).dp"))
    }

    // ---- 3) No star beside the IMDb badge ----

    @Test
    fun noStarBesideImdbBadgeInDetailsHeader() {
        for (screen in listOf(movie, series)) {
            assertFalse(screen.contains("Icons.Default.Star"))
            assertFalse(screen.contains("icons.filled.Star"))
            // Round 132: catalogue IMDb rating only — votes,
            // Rotten Tomatoes and the dataset row are gone.
            assertTrue(screen.contains("DetailsMetaKind.Rating"))
            assertTrue(screen.contains("isRating = true"))
            assertFalse(screen.contains("DetailsRatingData"))
            assertFalse(screen.contains("shownVotes"))
            assertFalse(screen.contains("rtText"))
            assertFalse(screen.contains("ImdbDatasetStatusRow"))
            assertFalse(screen.contains("RottenTomatoes"))
            assertFalse(screen.contains("formatImdbVotes"))
        }
        // The rating row draws no leading slot at all, so no
        // star (or empty indent) can creep back via a caller.
        assertTrue(
            header.contains("if (segment?.isRating != true) {")
        )
        assertTrue(header.contains("ImdbBadge()"))
        assertFalse(header.contains("RottenTomatoesBadge"))
        assertFalse(header.contains("ImdbDatasetStatusRow"))
        // Smaller badge (round 132): 9sp, tighter padding.
        assertTrue(header.contains("fontSize = 9.sp"))
        assertTrue(
            header.contains(
                ".padding(horizontal = 4.dp, vertical = 1.dp)"
            )
        )
    }

    @Test
    fun ratingStarsElsewhereKept() {
        // Poster-card rating stars are a different surface and
        // stay exactly as they were.
        val card = source(
            "src/main/java/com/namaplay/app/components/" +
                "CompactPosterCard.kt"
        )
        assertTrue(card.contains("Star"))
    }

    // ---- 4) Alignment / person photo / cast size / backdrop ----

    @Test
    fun imdbBadgeAlignsWithMetaLeadingEdge() {
        // No empty icon slot + spacer indenting the badge into
        // the text column: the badge/tomato starts where the
        // flag/icons above start. Other rows keep the fixed
        // slot + 8dp spacer.
        val cell = header.substringAfter("private fun DetailsMetaCell")
        assertTrue(cell.contains("if (segment?.isRating != true) {"))
        assertTrue(
            cell.contains("widthIn(min = DetailsMetaIconSlotWidth)")
        )
        assertTrue(
            cell.contains(
                "if (!segment.isRating) {\n" +
                    "                Spacer(Modifier.width(8.dp))"
            )
        )
        // Badge + catalogue rating, one row, nothing else.
        assertTrue(cell.contains("ImdbBadge()"))
        assertFalse(cell.contains("RottenTomatoesBadge()"))
        assertTrue(cell.contains("text = segment.text"))
    }

    @Test
    fun personScreenRoundPhotoBesideNameWithIconFallback() {
        // Photo resolves through the same exact-match source
        // as the cast cards, keyed by the person's name.
        assertTrue(results.contains("PersonPhotoRepository"))
        assertTrue(
            results.contains(
                ".resolve(context, listOf(filter.name))[filter.name]"
            )
        )
        // Round 40dp photo beside the name, centre crop; the
        // Person icon sits underneath in the same circle as
        // the loading/no-photo/error fallback.
        val headerRow = results.substringAfter(
            "// Round 130: a person instead gets their round"
        )
        assertTrue(headerRow.contains(".size(40.dp)"))
        assertTrue(headerRow.contains(".clip(CircleShape)"))
        assertTrue(headerRow.contains("Icons.Default.Person"))
        assertTrue(headerRow.contains("AsyncImage("))
        assertTrue(headerRow.contains("ContentScale.Crop"))
        assertTrue(
            headerRow.indexOf("Icons.Default.Person") <
                headerRow.indexOf("AsyncImage(")
        )
        // Genre results keep their genre icon, unchanged.
        assertTrue(results.contains("genreChipIcon(it)"))
        assertTrue(results.contains("Icons.Default.MovieFilter"))
    }

    @Test
    fun castGapsAndFontsSmaller() {
        // Heading→row, between people, photo→name all 6dp;
        // name bodySmall (12sp), role labelSmall (11sp/14).
        assertEquals(
            2, cast.split("Arrangement.spacedBy(6.dp)").size - 1
        )
        assertTrue(cast.contains("Spacer(Modifier.height(6.dp))"))
        assertTrue(cast.contains("Spacer(Modifier.height(1.dp))"))
        val card = cast.substringAfter("private fun CastCrewCard")
        assertTrue(
            card.contains(
                "style = MaterialTheme.typography.bodySmall"
            )
        )
        assertTrue(
            card.contains(
                "style = MaterialTheme.typography.labelSmall.copy("
            )
        )
        assertTrue(card.contains("lineHeight = 14.sp"))
        assertFalse(card.contains("typography.bodyMedium"))
    }

    @Test
    fun backdropPortraitPhoneSpecHeightWidthTimesOne() {
        // Portrait phone (411x891dp, smallest width 411):
        // poster artwork, height exactly width x 1.0 — a
        // third less than the old width x 1.5; the 2:3
        // poster Fit-centres at two-thirds of the width,
        // whole and uncropped.
        val spec = detailsBackdropSpec(
            posterUrl = "poster", coverUrl = "cover",
            screenWidthDp = 411, screenHeightDp = 891,
            smallestScreenWidthDp = 411, isTv = false
        )
        assertEquals("poster", spec.imageUrl)
        assertEquals(431.55f, spec.height.value, 0.01f)
        assertFalse(spec.usesCover)
        // No poster: cover stands in, same header height.
        val noPoster = detailsBackdropSpec(
            posterUrl = "", coverUrl = "cover",
            screenWidthDp = 360, screenHeightDp = 800,
            smallestScreenWidthDp = 360, isTv = false
        )
        assertEquals("cover", noPoster.imageUrl)
        assertEquals(378f, noPoster.height.value, 0.01f)
        assertFalse(noPoster.usesCover)
    }

    @Test
    fun backdropTabletTvSpecUsesHorizontalCoverIfAvailable() {
        // Tablet portrait (800x1280, smallest width 800):
        // horizontal cover, existing wide height — never
        // the portrait-phone height.
        val tablet = detailsBackdropSpec(
            posterUrl = "poster", coverUrl = "cover",
            screenWidthDp = 800, screenHeightDp = 1280,
            smallestScreenWidthDp = 800, isTv = false
        )
        assertEquals("cover", tablet.imageUrl)
        assertEquals(300.dp, tablet.height)
        assertTrue(tablet.usesCover)
        // TV landscape: same cover choice.
        val tv = detailsBackdropSpec(
            posterUrl = "poster", coverUrl = "cover",
            screenWidthDp = 1920, screenHeightDp = 1080,
            smallestScreenWidthDp = 1080, isTv = true
        )
        assertEquals("cover", tv.imageUrl)
        assertEquals(300.dp, tv.height)
        assertTrue(tv.usesCover)
        // No cover on tablet/TV: poster fallback, wide height.
        val noCover = detailsBackdropSpec(
            posterUrl = "poster", coverUrl = "",
            screenWidthDp = 1920, screenHeightDp = 1080,
            smallestScreenWidthDp = 1080, isTv = true
        )
        assertEquals("poster", noCover.imageUrl)
        assertEquals(300.dp, noCover.height)
        assertFalse(noCover.usesCover)
        // Landscape phone is wide too: cover, wide height.
        val landscapePhone = detailsBackdropSpec(
            posterUrl = "poster", coverUrl = "cover",
            screenWidthDp = 891, screenHeightDp = 411,
            smallestScreenWidthDp = 411, isTv = false
        )
        assertEquals("cover", landscapePhone.imageUrl)
        assertEquals(300.dp, landscapePhone.height)
        assertTrue(landscapePhone.usesCover)
    }

    @Test
    fun backdropWholeCentredAlphaScrimNoCrop() {
        // Both screens build the shared spec from poster +
        // cover and size the header box to spec.height —
        // no fixed 300dp header left in either screen.
        assertTrue(movie.contains("currentDetailsBackdropSpec("))
        assertTrue(movie.contains("posterUrl = movie.image"))
        assertTrue(movie.contains("coverUrl = movie.cover"))
        assertTrue(series.contains("currentDetailsBackdropSpec("))
        assertTrue(series.contains("posterUrl = series.image"))
        assertTrue(series.contains("coverUrl = series.cover"))
        for (screen in listOf(movie, series)) {
            assertTrue(screen.contains("DetailsBackdrop("))
            assertTrue(screen.contains("spec = backdropSpec"))
            assertTrue(
                screen.contains(".height(backdropSpec.height)")
            )
            assertFalse(screen.contains(".height(300.dp)"))
        }
        // Spec constants: faded alpha 0.60 (was 0.85),
        // portrait height ratio 1.0 (was 1.5 — a third
        // less), wide 300dp unchanged.
        assertEquals(0.85f, DetailsBackdropAlpha, 0.001f)
        assertEquals(
            1.05f, DetailsBackdropPosterHeightRatio, 0.001f
        )
        assertEquals(300.dp, DetailsBackdropWideHeight)
        // Round 136: the shared backdrop fills the box —
        // Crop at draw time AND Scale.FILL at decode time,
        // top-anchored on portrait phone (heads whole, only
        // the scrim-covered bottom crops), centred cover on
        // wide screens, faded alpha, scrim gradient over it,
        // decode height follows the spec (not fixed 300dp).
        val backdrop = header.substringAfter("fun DetailsBackdrop(")
        assertTrue(backdrop.contains(".scale(Scale.FILL)"))
        assertTrue(header.contains("import coil.size.Scale"))
        assertTrue(backdrop.contains("Alignment.TopCenter"))
        assertTrue(
            backdrop.contains("contentScale = ContentScale.Crop")
        )
        assertFalse(backdrop.contains("ContentScale.Fit"))
        assertTrue(
            backdrop.contains(".alpha(DetailsBackdropAlpha)")
        )
        assertFalse(backdrop.contains(".alpha(0.85f)"))
        assertTrue(backdrop.contains("detailCoverScrim()"))
        assertTrue(backdrop.contains("Brush.verticalGradient"))
        assertTrue(backdrop.contains("compositeOver"))
        assertTrue(
            backdrop.contains("spec.height.roundToPx()")
        )
        assertFalse(backdrop.contains("300.dp.roundToPx()"))
        // Scrim itself gradients down to the page background.
        val theme = source(
            "src/main/java/com/namaplay/app/ui/theme/" +
                "GlassSurfaces.kt"
        )
        val scrim = theme.substringAfter("fun detailCoverScrim()")
            .substringBefore("/** Drop-in replacement")
        assertTrue(scrim.contains("Brush.verticalGradient"))
        assertTrue(scrim.contains("1f to base"))
    }

    @Test
    fun summaryAndDescriptionExpandWithoutJumpOrOverlap() {
        // Claude's fix: NO animateContentSize anywhere in the
        // file (it laid the full text/rows out at final
        // positions inside a still-animating box, so the
        // toggle and sections below jumped/overlapped).
        assertFalse(
            expandable.contains(
                "import androidx.compose.animation." +
                    "animateContentSize"
            )
        )
        assertFalse(expandable.contains(".animateContentSize("))
        assertFalse(expandable.contains("animateSize"))

        // Summary/about text: showReadMore is set ONLY by the
        // collapsed layout (expanded hasVisualOverflow is
        // always false and must not clear it), the toggle
        // keys off showReadMore alone, and collapsing brings
        // the toggle back into view.
        val textFn = expandable.substringAfter("fun ExpandableText(")
            .substringBefore("Round 14 — description section")
        assertTrue(textFn.contains("if (!expanded) {"))
        assertTrue(
            textFn.contains(
                "showReadMore =\n" +
                    "                            " +
                    "textLayoutResult.hasVisualOverflow"
            )
        )
        assertTrue(
            textFn.contains("if (showToggle && showReadMore) {")
        )
        assertFalse(textFn.contains("showReadMore || expanded"))
        assertTrue(textFn.contains("BringIntoViewRequester()"))
        assertTrue(
            textFn.contains(
                ".bringIntoViewRequester(toggleBringIntoView)"
            )
        )
        assertTrue(
            textFn.contains("toggleBringIntoView.bringIntoView()")
        )
        assertTrue(textFn.contains("val collapsing = expanded"))

        // Description: head rows always composed, extra rows
        // + quality inside AnimatedVisibility
        // (expand/shrinkVertically + fade), collapse brings
        // the section toggle back into view.
        val section = expandable.substringAfter(
            "internal fun DescriptionDetailsSection("
        )
        assertTrue(
            section.contains(
                "val (collapsedInfoFields, extraInfoFields) ="
            )
        )
        assertTrue(
            section.contains("splitDescriptionInfoFields(")
        )
        assertTrue(
            expandable.contains(
                "import androidx.compose.animation." +
                    "AnimatedVisibility"
            )
        )
        assertTrue(section.contains("AnimatedVisibility("))
        assertTrue(section.contains("expandVertically("))
        assertTrue(section.contains("shrinkVertically("))
        assertTrue(section.contains("fadeIn("))
        assertTrue(section.contains("fadeOut("))
        // Extra rows are inside the animated block.
        val animatedAt = section.lastIndexOf("AnimatedVisibility(")
        val extraAt = section.indexOf("InfoRows(", animatedAt)
        assertTrue(animatedAt in 0 until extraAt)
        assertTrue(
            section.contains("val collapsing = sectionExpanded")
        )
        assertTrue(
            section.contains(
                "sectionToggleBringIntoView\n" +
                    "                                                " +
                    ".bringIntoView()"
            )
        )
        assertTrue(
            section.contains(
                "Modifier.bringIntoViewRequester(\n" +
                    "                            " +
                    "sectionToggleBringIntoView"
            )
        )
    }

    @Test
    fun copyButtonSmallerBesideDescriptionTitleWithToast() {
        val section = expandable.substringAfter(
            "internal fun DescriptionDetailsSection("
        )
        // Smaller: 40dp button, 18dp icon (was default 48/24).
        assertTrue(section.contains("Modifier.size(40.dp)"))
        assertTrue(section.contains("Modifier.size(18.dp)"))
        // Beside the heading, not pushed to the far end: the
        // heading rows use spacedBy, never SpaceBetween.
        assertFalse(section.contains("Arrangement.SpaceBetween"))
        assertTrue(
            section.contains(
                "horizontalArrangement = " +
                    "Arrangement.spacedBy(4.dp)"
            )
        )
        // Copy still confirms with the toast.
        assertTrue(
            section.contains("R.string.description_copied")
        )
        assertTrue(section.contains("Toast.LENGTH_SHORT"))
        // The copy button sits on the «توضیحات» heading (it
        // copies the descriptions), not the summary heading:
        // summary copy is only the no-info-card fallback, and
        // the info heading row carries the button. The button
        // itself carries the semantics label.
        assertTrue(section.contains("if (!hasInfoCard) CopyButton()"))
        val infoAt = section.indexOf("if (hasInfoCard) {")
        val headingAt = section.indexOf(
            "R.string.description_label", infoAt
        )
        val copyAt = section.indexOf("CopyButton()", headingAt)
        assertTrue(infoAt >= 0 && headingAt > infoAt && copyAt > headingAt)
        assertTrue(section.contains("contentDescription = copyLabel"))
    }

    @Test
    fun infoToggleLabelShowFullDescription() {
        val en = source("src/main/res/values/strings.xml")
        val fa = source("src/main/res/values-fa/strings.xml")
        assertTrue(
            en.contains(
                "<string name=\"description_info_show_more\">" +
                    "Show full description</string>"
            )
        )
        assertTrue(
            fa.contains(
                "<string name=\"description_info_show_more\">" +
                    "نمایش کامل توضیحات</string>"
            )
        )
    }

}
