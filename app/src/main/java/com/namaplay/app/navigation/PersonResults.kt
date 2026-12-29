package com.namaplay.app.navigation

import com.namaplay.app.data.model.ExploreFilters

/**
 * Which credit role a tapped cast/crew card on a details screen
 * came from. ACTOR cards (ستارگان / بازیگران / صداپیشگان …) filter
 * by the actor name search; DIRECTOR cards (کارگردان / سازندگان …)
 * by the director name search. CREW cards (نویسنده / تهیه کننده /
 * موسیقی / تدوین …) have no dedicated name filter — the only name
 * filters are actors and directors, both description-substring
 * searches (see ActorFilter.kt / DirectorFilter.kt) — so behind-
 * camera names go through the director-name search, whose results
 * are the same filmography a name search returns either way.
 */
enum class CreditKind { ACTOR, DIRECTOR, CREW }

/**
 * Round 130 — tapping a cast/crew card opens the dedicated
 * person-results screen (the same filtered-grid screen type as a
 * genre tap: title + back, Movies/Series tabs, sorts), NOT
 * Explore. The route is `person/{kind}/{isSeries}/{name}`: kind
 * picks the name filter, isSeries picks the tab the screen opens
 * on (the details screen's own type; both tabs are filtered by
 * the person), and the name travels percent-encoded so Persian
 * names, spaces and punctuation never break the route. Back
 * returns to the details page, and Explore's filter state is
 * never touched (the results screen owns fresh, destination-
 * scoped view models, exactly like genre results).
 */
fun personResultsRoute(name: String, kind: CreditKind, isSeries: Boolean): String =
    "person/${kind.name}/$isSeries/${encodeRouteSegment(name.trim())}"

/** Percent-encode one route segment (UTF-8, RFC 3986 unreserved
 * characters kept). Pure Kotlin so the route building is unit-
 * testable without Android's Uri. */
internal fun encodeRouteSegment(segment: String): String {
    val sb = StringBuilder()
    for (byte in segment.toByteArray(Charsets.UTF_8)) {
        val c = byte.toInt().toChar()
        if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
            c == '-' || c == '.' || c == '_' || c == '~'
        ) {
            sb.append(c)
        } else {
            sb.append('%')
            sb.append("%02X".format(byte.toInt() and 0xFF))
        }
    }
    return sb.toString()
}

/**
 * The filter state a person-results screen lands on: exactly the
 * tapped person and nothing else — no genre/country/year filter
 * can silently narrow the filmography (the genre-chip precedent:
 * a dedicated, unfiltered result list).
 */
fun personResultsFilters(name: String, kind: CreditKind): ExploreFilters =
    when (kind) {
        CreditKind.ACTOR -> ExploreFilters(actors = setOf(name))
        CreditKind.DIRECTOR, CreditKind.CREW ->
            ExploreFilters(directors = setOf(name))
    }
