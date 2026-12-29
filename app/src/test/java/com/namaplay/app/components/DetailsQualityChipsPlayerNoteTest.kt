package com.namaplay.app.components

import com.namaplay.app.data.model.Source
import com.namaplay.app.data.repository.QualitySize
import com.namaplay.app.data.repository.QualitySizePair
import com.namaplay.app.data.repository.embeddedQualitySizePairs
import com.namaplay.app.data.repository.exactProbedQualitySizePairs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Details quality chips + server player note census:
 * one chip per quality with its exact size when known
 * (probed first, then the description's, then a single
 * compatible source size) and the quality alone when not;
 * never a separate حجم aggregate row/list; Persian digits
 * and units in FA, clean Latin in EN. The «با پلیر vlc km
 * mx پخش می شود» server note is kept, normalised, in both
 * languages — and only when nothing else rides along.
 */
class DetailsQualityChipsPlayerNoteTest {

    private fun mb(value: Long) = QualitySize(value * 1024 * 1024)

    // ---- chip text: digits AND unit localised ----

    @Test
    fun chipTextPersianDigitsAndUnitInFaCleanInEn() {
        val size = QualitySize((1.9 * 1024 * 1024 * 1024).toLong())
        assertEquals("۱۰۸۰ · ۱٫۹ گیگابایت", qualityPillText("1080", size, "fa"))
        assertEquals("1080 · 1.9 GB", qualityPillText("1080", size, "en"))
        assertEquals("۷۲۰ · ۹۰۰ مگابایت", qualityPillText("720", mb(900), "fa"))
        assertEquals("720 · 900 MB", qualityPillText("720", mb(900), "en"))
        // Range (dubbed/subtitled bracket) localises too.
        val range = QualitySize(654L * 1024 * 1024, 738L * 1024 * 1024)
        assertEquals(
            "۷۲۰ · ۶۵۴–۷۳۸ مگابایت", qualityPillText("720", range, "fa")
        )
        assertEquals(
            "720 · 654–738 MB", qualityPillText("720", range, "en")
        )
        // Unknown size: the quality alone, nothing invented.
        assertEquals("۷۲۰", qualityPillText("720", null, "fa"))
        assertEquals("720", qualityPillText("720", null, "en"))
    }

    @Test
    fun chipsAscendingFromStartSideWithQualityFirstText() {
        // Jason's screenshot order was 720, 480, then 1080
        // on the next line, with unit-first size text. The
        // pill list itself is ascending whatever order the
        // description/sources stated, and the logical text
        // is quality-first with the Persian decimal
        // separator — rendered from the card's start side
        // (no forced LTR in the card) that is exactly how
        // it reads in both languages.
        val pills = descriptionQualityPills(
            qualityField = DescriptionField(
                "کیفیت", "720-----480-----1080"
            ),
            pairs = listOf(
                QualitySizePair("720", mb(1400)),
                QualitySizePair("480", mb(700)),
                QualitySizePair(
                    "1080",
                    QualitySize(
                        (2.8 * 1024 * 1024 * 1024).toLong()
                    )
                )
            )
        )
        assertEquals(
            listOf("480", "720", "1080"),
            pills.map { it.first }
        )
        val size14 = QualitySize(
            (1.4 * 1024 * 1024 * 1024).toLong()
        )
        assertEquals(
            "۷۲۰ · ۱٫۴ گیگابایت",
            qualityPillText("720", size14, "fa")
        )
        assertEquals(
            "720 · 1.4 GB",
            qualityPillText("720", size14, "en")
        )
    }

    // ---- chip computation census ----

    @Test
    fun exactProbedSizeOutranksDescriptionSize() {
        val pills = descriptionQualityPills(
            qualityField = DescriptionField("کیفیت", "720 1080"),
            pairs = listOf(
                QualitySizePair("720", mb(900)),
                QualitySizePair("1080", mb(1900))
            ),
            exactPairs = listOf(QualitySizePair("720", mb(845)))
        )
        assertEquals(
            listOf("720" to mb(845), "1080" to mb(1900)), pills
        )
    }

    @Test
    fun dubbedSubtitledExactSizesBracketAsRange() {
        // Two tracks at one quality: neither exact size may
        // stand for both — the chip brackets them.
        val pills = descriptionQualityPills(
            qualityField = DescriptionField("کیفیت", "720"),
            pairs = emptyList(),
            exactPairs = listOf(
                QualitySizePair("720", mb(654)),
                QualitySizePair("720", mb(738))
            )
        )
        assertEquals(1, pills.size)
        assertEquals(
            QualitySize(654L * 1024 * 1024, 738L * 1024 * 1024),
            pills[0].second
        )
    }

    @Test
    fun x265KeepsItsOwnChipAndDuplicatesMerge() {
        val pills = descriptionQualityPills(
            qualityField = DescriptionField(
                "کیفیت", "720-----720 x265-----720-----1080"
            ),
            pairs = listOf(
                QualitySizePair("720", mb(900)),
                QualitySizePair("720 x265", mb(600)),
                QualitySizePair("1080", mb(1900))
            )
        )
        assertEquals(3, pills.size)
        assertEquals(
            setOf(mb(900), mb(600), mb(1900)),
            pills.map { it.second }.toSet()
        )
    }

    @Test
    fun sourceQualitiesChipSizelessAndTeaserNeverChips() {
        // No کیفیت field at all: the sources' qualities chip
        // alone (unknown size), the teaser contributes none.
        val pills = descriptionQualityPills(
            qualityField = null,
            pairs = emptyList(),
            sourceQualities = listOf(
                "720 زیرنویس", "1080 دوبله", "تیزر 720", "(سرور سریع)"
            )
        )
        assertEquals(2, pills.size)
        assertTrue(pills.all { it.second == null })
        assertTrue(pills[0].first.contains("720"))
        assertTrue(pills[1].first.contains("1080"))
    }

    @Test
    fun twoFallbackTracksLeaveChipSizeless() {
        val pills = descriptionQualityPills(
            qualityField = DescriptionField("کیفیت", "720"),
            pairs = emptyList(),
            fallbackPairs = listOf(
                QualitySizePair("720", mb(654)),
                QualitySizePair("720", mb(738))
            )
        )
        assertEquals(listOf("720" to null), pills)
    }

    @Test
    fun exactPairsComeOnlyFromProbedMovieSources() {
        val sources = listOf(
            Source(quality = "720 زیرنویس", url = "https://x/a.mkv"),
            Source(quality = "1080 دوبله", url = "https://x/b.mkv"),
            Source(quality = "تیزر 720", url = "https://x/t.mp4"),
            Source(quality = "(سرور سریع)", url = "https://x/c.mkv")
        )
        val exact = mapOf(
            "https://x/a.mkv" to 845L * 1024 * 1024,
            "https://x/t.mp4" to 20L * 1024 * 1024,
            "https://x/c.mkv" to 900L * 1024 * 1024
        )
        val pairs = sources.exactProbedQualitySizePairs { exact[it] }
        // 1080 unprobed, teaser excluded, unlabelled server
        // link has no quality token to size.
        assertEquals(1, pairs.size)
        assertTrue(pairs[0].token.contains("720"))
        assertEquals(mb(845), pairs[0].size)
    }

    @Test
    fun embeddedTeaserSizeNeverSizesOrCreatesFilmChip() {
        // The embedded-size fallback must skip teasers like
        // the exact-probed path does: a teaser's «45 MB تیزر
        // 720» (or an attached size) neither sizes the film's
        // 720 chip nor creates one only the teaser has.
        val sources = listOf(
            Source(quality = "720 زیرنویس", url = "https://x/a.mkv"),
            Source(
                quality = "45 MB تیزر 720",
                url = "https://x/t.mp4",
                size = 45L * 1024 * 1024
            ),
            Source(
                quality = "تیزر 1080",
                url = "https://x/t2.mp4",
                size = 60L * 1024 * 1024
            )
        )
        val fallback = sources.embeddedQualitySizePairs()
        assertTrue(fallback.isEmpty())
        val pills = descriptionQualityPills(
            qualityField = DescriptionField("کیفیت", "720"),
            pairs = emptyList(),
            fallbackPairs = fallback,
            sourceQualities = sources.map { it.quality }
        )
        assertEquals(listOf("720" to null), pills)
    }

    // ---- no حجم aggregate row/list ----

    @Test
    fun volumeSizeListDetectionKeepsProse() {
        assertTrue(isVolumeSizeList("751 مگابایت + 1.3 گیگابایت"))
        assertTrue(isVolumeSizeList("500 + 900 مگابایت"))
        assertTrue(isVolumeSizeList("500 + 900"))
        assertTrue(
            isVolumeSizeList(
                "کیفیت 480 ( 500 مگابایت ) کیفیت 720 ( 900 مگابایت )"
            )
        )
        assertFalse(isVolumeSizeList("برخی فصل ها کیفیت 480 هست"))
        assertFalse(isVolumeSizeList(""))
    }

    @Test
    fun copyHasNoVolumeAggregateMovieOrSeries() {
        val movie = buildDescriptionCopyText(
            title = null,
            fields = listOf(
                DescriptionField("کیفیت", "720 1080"),
                DescriptionField("حجم", "900 مگابایت + 1.9 گیگابایت")
            ),
            plot = "", plotHeading = "خلاصه فیلم", language = "fa",
            qualityPairs = listOf(
                QualitySizePair("720", mb(900)),
                QualitySizePair(
                    "1080", QualitySize((1.9 * 1024 * 1024 * 1024).toLong())
                )
            )
        )
        assertTrue(movie, "کیفیت: ۷۲۰ · ۹۰۰ مگابایت، ۱۰۸۰ · ۱٫۹ گیگابایت" in movie)
        assertFalse(movie, "حجم" in movie)

        val series = buildDescriptionCopyText(
            title = null,
            fields = listOf(
                DescriptionField(
                    "حجم",
                    "کیفیت 480 ( 500 مگابایت ) کیفیت 720 ( 900 مگابایت )"
                )
            ),
            plot = "", plotHeading = "خلاصه سریال", language = "en",
            qualityPairs = listOf(
                QualitySizePair("480", mb(500)),
                QualitySizePair("720", mb(900))
            )
        )
        assertTrue(series, "کیفیت: 480 · 500 MB, 720 · 900 MB" in series)
        assertFalse(series, "حجم" in series)
    }

    @Test
    fun copyChipsFromSourcesAloneAndProseVolumeStaysNote() {
        val copied = buildDescriptionCopyText(
            title = null,
            fields = listOf(
                DescriptionField("حجم", "برخی فصل ها کیفیت 480 هست")
            ),
            plot = "", plotHeading = "خلاصه سریال", language = "fa",
            fallbackPairs = listOf(QualitySizePair("720", mb(900))),
            sourceQualities = listOf("720 زیرنویس", "1080 دوبله")
        )
        assertTrue(copied, "یادداشت: برخی فصل ها کیفیت ۴۸۰ هست" in copied)
        assertTrue(copied, "۷۲۰ · ۹۰۰ مگابایت" in copied)
        assertTrue(copied, "۱۰۸۰" in copied)
        assertFalse(copied, "حجم:" in copied)
    }

    // ---- server player note ----

    @Test
    fun playerNoteNormalisedFa() {
        assertEquals(
            "با پخش‌کننده‌های VLC، KM و MX پخش می‌شود",
            normalizePlayerPlaybackNote(
                "با پلیر vlc km mx پخش می شود", "fa"
            )
        )
        // Provider order, case and «player» suffixes census.
        assertEquals(
            "با پخش‌کننده‌های MX و VLC پخش می‌شود",
            normalizePlayerPlaybackNote(
                "فیلم با MX Player و vlc پخش می‌شود", "fa"
            )
        )
        assertEquals(
            "با پخش‌کننده‌های VLC، KM و … پخش می‌شود",
            normalizePlayerPlaybackNote(
                "فیلم با vlc , km player ,.... پخش می شود", "fa"
            )
        )
        // Persian player name, singular.
        assertEquals(
            "با پخش‌کنندهٔ VLC پخش می‌شود",
            normalizePlayerPlaybackNote("با وی ال سی پخش می شود", "fa")
        )
        // فقط is meaning, kept.
        assertEquals(
            "فقط با پخش‌کنندهٔ VLC پخش می‌شود",
            normalizePlayerPlaybackNote("فقط با vlc پخش می شود", "fa")
        )
        // Imperative variants keep their force.
        assertEquals(
            "حتماً با پخش‌کنندهٔ VLC تماشا کنید",
            normalizePlayerPlaybackNote(
                "برای اینکه این فیلم نمایش یابد حتما با وی ال سی تماشا کنید",
                "fa"
            )
        )
        assertEquals(
            "با پخش‌کنندهٔ VLC تماشا کنید",
            normalizePlayerPlaybackNote(
                "برای تماشای انیمه با وی ال سی پخش کنید", "fa"
            )
        )
    }

    @Test
    fun playerNoteSensibleEn() {
        assertEquals(
            "Plays with the VLC, KM and MX players.",
            normalizePlayerPlaybackNote(
                "با پلیر vlc km mx پخش می شود", "en"
            )
        )
        assertEquals(
            "Plays only with the VLC player.",
            normalizePlayerPlaybackNote("فقط با vlc پخش می شود", "en")
        )
        assertEquals(
            "Make sure to watch with the VLC player.",
            normalizePlayerPlaybackNote(
                "حتما با وی ال سی تماشا کنید", "en"
            )
        )
    }

    @Test
    fun playerNoteWithExtraMeaningIsUntouched() {
        // Loading timing, negation, a quality, extra prose:
        // never rewritten, so nothing is dropped or claimed.
        assertNull(
            normalizePlayerPlaybackNote(
                "هر دو کیفیت دوبله پارسی با لود پخش می شوند", "fa"
            )
        )
        assertNull(
            normalizePlayerPlaybackNote("با vlc پخش نمی شود", "fa")
        )
        assertNull(
            normalizePlayerPlaybackNote(
                "کیفیت 720 با vlc پخش می شود", "fa"
            )
        )
        assertNull(
            normalizePlayerPlaybackNote(
                "این فیلم با vlc پخش می شود و دوبله دارد", "fa"
            )
        )
        assertNull(
            normalizePlayerPlaybackNote("با 30 ثانیه لود پخش می شود", "fa")
        )
    }

    @Test
    fun playerNoteFlowsThroughFieldDisplay() {
        assertEquals(
            "با پخش‌کننده‌های VLC، KM و MX پخش می‌شود",
            localizeDescriptionFieldValue(
                "یادداشت", "با پلیر vlc km mx پخش می شود", "fa"
            )
        )
        assertEquals(
            "Plays with the VLC, KM and MX players.",
            localizeDescriptionFieldValue(
                "یادداشت", "با پلیر vlc km mx پخش می شود", "en"
            )
        )
    }
}
