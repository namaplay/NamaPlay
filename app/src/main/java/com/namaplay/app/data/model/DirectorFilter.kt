package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

/**
 * Round 59 item 10 — director filter («کارگردان‌ها»), mirroring the
 * round-45 actor filter exactly (see ActorFilter.kt for the full
 * API reality): there is no director endpoint, no director filter
 * parameter and no structured director field. Director names live
 * in the description's کارگردان / کارگردانان lines (Latin,
 * comma-separated), and /api/search/<name> is a description
 * substring search, so a director's full name returns their
 * filmography (cap 100 posters per name).
 *
 * So the filter is selected director NAMES
 * ([ExploreFilters.directors], Latin or Persian, picked from
 * [PopularDirectors] or typed freely), matched by
 * [matchesDirectors] — the same normalised substring over the
 * description the actor filter uses. Explore Movies/Series load
 * the union of /api/search/<name> for the selected actors AND
 * directors, then the two predicates AND together: with both an
 * actor and a director picked, an item must name both. Home
 * search and Country apply the predicate to items already loaded.
 *
 * Honest limits (same class as actors): matching is
 * description-wide, not director-line-only — a name mentioned in
 * plot prose or in the cast line also matches, and a director who
 * also acts matches as a "director" for their acting titles.
 * Items whose description never names the director cannot be
 * found by any means the API offers. Persian spellings match
 * fewer items than Latin (the کارگردان line is Latin; Persian
 * names appear only in prose). Director names are NOT
 * transliterated in the UI (round 59 item 14) — they display
 * exactly as picked/typed.
 */

/**
 * True when [description] names ANY of [directors] (union, like
 * actors/genres/networks). Identical matching to [matchesActors]:
 * plain normalised substring, so it never drops a result
 * /api/search returned for the same name. Empty [directors]
 * matches everything.
 */
fun matchesDirectors(description: String?, directors: Set<String>): Boolean =
    matchesActors(description, directors)

private val DIRECTOR_LABELS = listOf(
    "کارگردانان", "کارگردان", "به کارگردانی", "اثری از کارگردان",
    "سازندگان سریال", "سازندگان فیلم", "سازندگان", "خالق اثر"
)

/**
 * Director names parsed from a description's director lines
 * (کارگردان / کارگردانان / به کارگردانی / سازندگان …), mirroring
 * [parseCastNames]: Latin, comma-separated with `,` or `،`,
 * sometimes "Name — role". Own util for the director filter and
 * Similar Titles; the detail screens' description parser is
 * separate and untouched. Cast labels are deliberately NOT read
 * here, and a label that also names another role (نویسنده،
 * تهیه کننده و کارگردانی) is skipped — its value mixes roles.
 */
fun parseDirectorNames(description: String?): List<String> {
    if (description.isNullOrBlank()) return emptyList()
    val names = LinkedHashSet<String>()
    for (line in description.lines()) {
        val colon = line.indexOf(':')
        if (colon <= 0) continue
        val label = line.substring(0, colon)
        if (DIRECTOR_LABELS.none { it in label }) continue
        // Mixed-role labels ("نویسنده و کارگردان:") name writers
        // and producers too; only pure director/creator labels
        // count. "به کارگردانی" contains no نویسنده/تهیه.
        if ("نویسنده" in label || "تهیه" in label) continue
        for (part in line.substring(colon + 1).split(',', '،', '/')) {
            val name = part.substringBefore('—')
                .substringBefore(" - ")
                .trim().trim('.').trim()
                .replace(cachedRegex("\\s+"), " ")
            if (name.length in 3..44 && name.any { it.isLetter() }) {
                names.add(name)
            }
        }
    }
    return names.toList()
}

/**
 * Popular directors offered in the picker, each VERIFIED live
 * against /api/search on 2026-12-14 (round 59 census: director
 * names harvested from the کارگردان lines of a 2,400-item
 * catalogue sample plus well-known directors, every name counted
 * via /api/search — the count is how many posters that name
 * returned, movies + series, sorted descending; names under 3
 * titles and single-word substring traps that hit the 100 cap
 * on unrelated text — Hari, Bala, Ram, Suri, Siva — were
 * dropped, like "Yash" in the actor list). Every name here is
 * guaranteed present in the catalogue; anyone not listed can
 * still be typed freely in the picker (Latin or Persian) and
 * works the same way. Counts are a snapshot — the catalogue
 * grows, so treat them as approximate.
 */
object PopularDirectors {
    val all: List<Pair<String, Int>> = listOf(
        "Clint Eastwood" to 47,
        "Shankar" to 40,
        "Steven Spielberg" to 34,
        "Cheh Chang" to 30,
        "Martin Scorsese" to 28,
        "Ridley Scott" to 26,
        "Kenneth Branagh" to 25,
        "Sukumar" to 24,
        "Ron Howard" to 23,
        "Anurag Kashyap" to 23,
        "Woody Allen" to 21,
        "Tim Burton" to 20,
        "Antoine Fuqua" to 19,
        "David Dhawan" to 19,
        "Priyadarshan" to 19,
        "Jon Favreau" to 18,
        "Alfred Hitchcock" to 18,
        "Luc Besson" to 18,
        "Guy Ritchie" to 17,
        "John Woo" to 17,
        "Sam Raimi" to 17,
        "Quentin Tarantino" to 16,
        "James Cameron" to 16,
        "Robert Zemeckis" to 16,
        "Wes Anderson" to 16,
        "Michael Bay" to 15,
        "Takashi Miike" to 15,
        "Tyler Perry" to 15,
        "Spike Lee" to 15,
        "Guillermo del Toro" to 14,
        "Akira Kurosawa" to 14,
        "Tony Scott" to 14,
        "Wes Craven" to 14,
        "Roman Polanski" to 14,
        "David Lynch" to 14,
        "Christopher Nolan" to 13,
        "Hayao Miyazaki" to 13,
        "Rohit Shetty" to 13,
        "Billy Wilder" to 13,
        "Anubhav Sinha" to 13,
        "Danny Boyle" to 12,
        "Ang Lee" to 12,
        "Roland Emmerich" to 12,
        "Brian De Palma" to 12,
        "Pedro Almodovar" to 12,
        "Stephen Frears" to 12,
        "Ali Bilgin" to 12,
        "David Fincher" to 11,
        "Peter Jackson" to 11,
        "Farhan Akhtar" to 11,
        "James Gunn" to 11,
        "Taika Waititi" to 11,
        "John Carpenter" to 11,
        "Ethan Coen" to 11,
        "Paolo Sorrentino" to 11,
        "Mohit Suri" to 11,
        "Prabhu Deva" to 11,
        "Denis Villeneuve" to 10,
        "Zack Snyder" to 10,
        "Stephen Chow" to 10,
        "Wilson Yip" to 10,
        "Imtiaz Ali" to 10,
        "David Yates" to 10,
        "Chris Columbus" to 10,
        "James Wan" to 10,
        "Stanley Kubrick" to 10,
        "Paul Thomas Anderson" to 10,
        "Greta Gerwig" to 10,
        "Hong Sang-soo" to 10,
        "Steve McQueen" to 10,
        "Ingmar Bergman" to 10,
        "Gore Verbinski" to 9,
        "Edgar Wright" to 9,
        "Sam Mendes" to 9,
        "Johnnie To" to 9,
        "Karan Johar" to 9,
        "Michael Mann" to 9,
        "Francis Ford Coppola" to 9,
        "Joel Coen" to 9,
        "Takeshi Kitano" to 9,
        "Gautham Vasudev Menon" to 9,
        "Murat Saraçoglu" to 9,
        "A.R. Murugadoss" to 9,
        "Alejandro G. Inarritu" to 9,
        "Yimou Zhang" to 9,
        "Sanjay Leela Bhansali" to 8,
        "Vishal Bhardwaj" to 8,
        "Mani Ratnam" to 8,
        "Anthony Russo" to 8,
        "Joe Russo" to 8,
        "F. Gary Gray" to 8,
        "Jordan Peele" to 8,
        "Kathryn Bigelow" to 8,
        "Hirokazu Koreeda" to 8,
        "John Huston" to 8,
        "Siddharth Anand" to 8,
        "Basil Joseph" to 8,
        "Matthew Vaughn" to 7,
        "Makoto Shinkai" to 7,
        "Joss Whedon" to 7,
        "Justin Lin" to 7,
        "David Leitch" to 7,
        "Sofia Coppola" to 7,
        "Mamoru Hosoda" to 7,
        "Hideaki Anno" to 7,
        "Anurag Basu" to 7,
        "Ali Abbas Zafar" to 7,
        "Vikramaditya Motwane" to 7,
        "Dante Lam" to 6,
        "Rajkumar Hirani" to 6,
        "Zoya Akhtar" to 6,
        "Kabir Khan" to 6,
        "Lokesh Kanagaraj" to 6,
        "Ryan Coogler" to 6,
        "Luca Guadagnino" to 6,
        "Nuri Bilge Ceylan" to 6,
        "Kim Ki-duk" to 6,
        "Mike Leigh" to 6,
        "Ken Loach" to 6,
        "Sergio Leone" to 6,
        "Andrei Tarkovsky" to 6,
        "Yash Chopra" to 6,
        "Subhash Ghai" to 6,
        "Ram Gopal Varma" to 6,
        "Shoojit Sircar" to 6,
        "Takeshi Furusawa" to 6,
        "Bong Joon Ho" to 5,
        "Chad Stahelski" to 5,
        "Andrea Arnold" to 5,
        "Charlie Chaplin" to 5,
        "Howard Hawks" to 5,
        "Orson Welles" to 5,
        "Jean-Luc Godard" to 5,
        "Dibakar Banerjee" to 5,
        "Milan Luthria" to 5,
        "Ahmed Khan" to 5,
        "Lijo Jose Pellissery" to 5,
        "Jeethu Joseph" to 5,
        "Trivikram Srinivas" to 5,
        "George Kay" to 5,
        "S.S. Rajamouli" to 5,
        "Alfonso Cuaron" to 4,
        "Tsui Hark" to 4,
        "Karthik Subbaraj" to 4,
        "Ari Aster" to 4,
        "Robert Eggers" to 4,
        "Ava DuVernay" to 4,
        "Madhur Bhandarkar" to 4,
        "Abhishek Kapoor" to 4,
        "Mysskin" to 4,
        "Dileesh Pothan" to 4,
        "Puri Jagannadh" to 4,
        "Ritesh Batra" to 4,
        "Atlee" to 3,
        "Prashanth Neel" to 3,
        "Vetrimaaran" to 3,
        "Patty Jenkins" to 3,
        "Asghar Farhadi" to 3,
        "Barry Jenkins" to 3,
        "Federico Fellini" to 3,
        "Ayan Mukerji" to 3,
        "Kunal Kohli" to 3,
        "Selvaraghavan" to 3,
        "Anil Ravipudi" to 3,
        "Boyapati Srinu" to 3,
        "Harish Shankar" to 3,
        "Rishab Shetty" to 3,
        "Pawan Kumar" to 3,
        "Devashish Makhija" to 3,
        "Jack Hannah" to 3,
        "Emma Freeman" to 3
    )

    /** Picker suggestions for a typed query: normalised substring
     * over the verified list (empty query = the whole list). */
    fun suggestions(query: String): List<Pair<String, Int>> {
        val needle = normalizeActorText(query)
        if (needle.isEmpty()) return all
        return all.filter { normalizeActorText(it.first).contains(needle) }
    }
}
