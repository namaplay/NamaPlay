package com.namaplay.app.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namaplay.app.R
import coil.compose.AsyncImage
import com.namaplay.app.data.model.Country
import com.namaplay.app.data.repository.CountryNames
import com.namaplay.app.utils.CardCountryDisplay
import com.namaplay.app.utils.localizeDigits
import com.namaplay.app.data.repository.IptvRepository

/**
 * Round 67, item 1 — Jason: «این پرچم خرچنگی رو به پرچم شیر و خورشید
 * تغییر بده» (and anywhere else it appears). Iran is ALWAYS shown with
 * the real 1964–1980 Lion and Sun flag (lion passant holding a sword;
 * plain rayed half-disc sun behind the lion, no face — the same
 * artwork as Jason's Lexy app), bundled as
 * `res/drawable-nodpi/flag_iran_lion_sun.png` so it renders offline
 * and identically everywhere. Never the 🇮🇷 emoji (the Islamic
 * Republic emblem) and never the catalogue server's flag image for
 * Iran (same emblem). Every other country keeps its existing
 * rendering (server image in the Search flag row, emoji in Live TV).
 */

/** Whether a country name (catalogue Persian title «ایران», iptv-org
 * English "Iran", or a CLDR long form) is Iran. */
fun isIranCountryName(name: String): Boolean = CountryNames.isIranName(name)

/** The bundled Lion and Sun flag image. [modifier] carries the size
 * (and any clip, e.g. the Search row's circle); crop matches the
 * other flags' ContentScale.Crop. */
@Composable
fun IranLionSunFlag(
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Image(
        painter = painterResource(R.drawable.flag_iran_lion_sun),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}

/**
 * A country label preceded by its flag: the Lion and Sun image for
 * Iran, the emoji flag for every other country (unchanged). Use this
 * instead of concatenating [IptvRepository.flagFor] into a string —
 * a string cannot carry the Iran flag image, and flagFor("Iran")
 * deliberately returns "" so no missed call site can resurrect the
 * 🇮🇷 emoji.
 */
@Composable
fun CountryFlagLabel(
    country: String,
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = LocalContentColor.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
    flagWidth: Dp = 20.dp
) {
    if (!isIranCountryName(country)) {
        Text(
            text = IptvRepository.flagFor(country) + " " + text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign
        )
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IranLionSunFlag(
            modifier = Modifier
                .width(flagWidth)
                .height(flagWidth * 2 / 3)
                .clip(RoundedCornerShape(2.dp)),
            contentDescription = text
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign
        )
    }
}


/**
 * Round 69, items 3+4 — flag for one catalogue [Country] (cards,
 * details header): the bundled Lion and Sun image for Iran, the
 * regional-indicator emoji derived from the title's ISO code for
 * every other known country, the catalogue server's flag image only
 * when the title is unknown but an image exists, and nothing when
 * there is no honest flag to show (the country name beside it still
 * renders). The emoji is derived, not taken from [Country.image],
 * because the feed's flag image is blank for every series entry
 * (round-21 census: 2,400/2,400 series blank, movies filled) — a
 * server-image flag would show a placeholder on every series card.
 */
@Composable
fun CatalogueCountryFlag(
    country: Country,
    modifier: Modifier = Modifier,
    flagWidth: Dp = 18.dp
) {
    when {
        country.id == 35 || isIranCountryName(country.title) ->
            IranLionSunFlag(
                modifier = modifier.width(flagWidth)
                    .height(flagWidth * 2 / 3)
                    .clip(RoundedCornerShape(2.dp)),
                contentDescription = country.title
            )
        else -> {
            val emoji = CountryNames.flagEmojiFor(country.title)
            when {
                emoji != null -> Box(
                    // Round 71, item 2 — the flag's bottom was cut
                    // flat on cards (Jason's shot: US flag). Root
                    // cause: the emoji was a bare Text with
                    // fontSize == lineHeight == flagWidth (16sp),
                    // so its line box was exactly one em tall;
                    // flag glyphs (Samsung/Noto colour emoji) ink
                    // below that box's bottom edge, and Compose
                    // clips text drawing to the layout bounds, so
                    // the waving bottom edge was sliced off. The
                    // fixed year row (16dp) also coerced any
                    // taller line box back down. Fix: a measured
                    // box no taller than the row it sits in
                    // (0.92 x flagWidth: 14.7dp on cards, inside
                    // the 16dp year line; 20.2dp in the details
                    // header, inside bodyLarge's 24dp line), with
                    // the glyph slightly smaller than flagWidth
                    // (its advance is ~1.25em, so it still spans
                    // ~flagWidth) and a line box 1.35x the font
                    // size that fully contains the ink. The Text
                    // is measured unbounded inside the box, so
                    // neither the box nor the fixed-height card
                    // row can coerce/clip it again; the small
                    // overflow lands in the card/chip padding.
                    // Iran (image, above) and the server-image
                    // fallback are unchanged.
                    modifier = modifier.width(flagWidth)
                        .height(flagEmojiBoxHeightDp(flagWidth.value).dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = flagEmojiFontSizeSp(flagWidth.value).sp,
                        lineHeight = flagEmojiLineHeightSp(flagWidth.value).sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.wrapContentSize(unbounded = true)
                    )
                }
                country.image.isNotBlank() -> Box(
                    modifier = modifier.width(flagWidth)
                        .height(flagWidth * 2 / 3)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = country.image,
                        contentDescription = country.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }
}

/** Round 71, item 2 — emoji-flag metrics (see [CatalogueCountryFlag]):
 * glyph font size for a flag slot [flagWidthDp] wide. Flag emoji
 * advance ~1.25em, so 0.85x still spans about the slot width. Pure,
 * so the no-clip invariants are unit-testable. */
fun flagEmojiFontSizeSp(flagWidthDp: Float): Float = flagWidthDp * 0.85f

/** Line box for the emoji flag: 1.35x the font size, tall enough to
 * contain the glyph ink that a 1.0x line box sliced off. */
fun flagEmojiLineHeightSp(flagWidthDp: Float): Float = flagWidthDp * 1.15f

/** Measured height of the emoji-flag slot: under the card year row
 * (16dp at flagWidth 16) and the details bodyLarge line (24dp at
 * flagWidth 22), so the slot never grows its row. */
fun flagEmojiBoxHeightDp(flagWidthDp: Float): Float = flagWidthDp * 0.92f

/** Extra-country suffix for a card label: «+۲» / "+2", empty for a
 * single country. Pure, so the mapping is unit-testable. */
fun extraCountriesSuffix(countryCount: Int, language: String): String =
    if (countryCount > 1)
        " +" + (countryCount - 1).toString().localizeDigits(language)
    else ""

/**
 * Round 69, item 3 — production country on a card: first country's
 * flag + localised name, with «+N» when there are more (the feed is
 * single-country in the census, but the model is a list). Renders
 * nothing for an empty list — a card with no country data shows no
 * invented country. The caller bounds the width (weight / max) and
 * the name ellipsises inside it; the flag never shrinks away.
 *
 * Round 70, items 1+2 — [display] is the Advanced card-display
 * choice (flag + name default, flag only, name only, none; the
 * «+N» suffix stays in every mode that shows anything, so extra
 * countries are never silently dropped). The name text carries a
 * weight inside the row, so within whatever width the caller
 * grants, the flag keeps its size and the name ellipsises first —
 * a long name can no longer push into neighbouring content (the
 * year it used to stick to). [alignEnd] pins the whole group to
 * the end of a width-filling modifier (the grid card's year line,
 * opposite the year); the flag stays at the group's start side,
 * next to the name, in both directions.
 */
@Composable
fun CardCountryLabel(
    countries: List<Country>,
    language: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    flagWidth: Dp = 16.dp,
    display: CardCountryDisplay = CardCountryDisplay.FLAG_AND_NAME,
    alignEnd: Boolean = false
) {
    val first = countries.firstOrNull() ?: return
    if (display == CardCountryDisplay.NONE) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            4.dp,
            if (alignEnd) Alignment.End else Alignment.Start
        )
    ) {
        if (display.showsFlag) {
            CatalogueCountryFlag(first, flagWidth = flagWidth)
        }
        // Name (with «+N»), or just «+N» in flag-only mode when
        // there are extra countries. Weighted with fill = false:
        // it takes only the width the flag leaves and ellipsises
        // inside it instead of overflowing the caller's bound.
        val label = when {
            display.showsName ->
                CountryNames.displayCountry(first.title, language) +
                    extraCountriesSuffix(countries.size, language)
            countries.size > 1 ->
                extraCountriesSuffix(countries.size, language).trim()
            else -> ""
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/**
 * Round 69, item 4 — flags for the details-header country line:
 * every country's flag up to three, then «+N». The names themselves
 * stay in the header text beside this row, so nothing is hidden by
 * the cap. Renders nothing when no country has a flag to show.
 */
@Composable
fun DetailsCountryFlags(
    countries: List<Country>,
    language: String,
    modifier: Modifier = Modifier,
    flagWidth: Dp = 22.dp
) {
    if (countries.isEmpty()) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        countries.take(3).forEach { country ->
            CatalogueCountryFlag(country, flagWidth = flagWidth)
        }
        if (countries.size > 3) {
            Text(
                text = "+" + (countries.size - 3).toString()
                    .localizeDigits(language),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
