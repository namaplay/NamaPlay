package com.namaplay.app.data.model

import com.namaplay.app.utils.cachedRegex

import java.text.Normalizer

/**
 * Round 45 — actor filter («فیلتر برای انتخاب بازیگرها»).
 *
 * API reality (probed live 2026-12-11, see ExploreFilters KDoc):
 * there is NO actor endpoint (/api/actor/all, /api/cast/all, … all
 * 404), no actor/cast parameter on the filtres endpoints (query
 * params are ignored, extra path segments 404), and the one actor
 * route that exists (/api/movie/by/actor/{id}) returns [] for every
 * id — no actor ids exist in any payload. Items carry no structured
 * cast field; cast names live in the description's ستارگان /
 * بازیگران / صداپیشگان lines (Latin, comma-separated, present on
 * ~87% of a 600-item sample; Persian names appear only in plot
 * prose). What DOES work server-side is /api/search/<name>: it is a
 * description substring search, so an actor's full name returns
 * their filmography (Tom Cruise 34, Emma Stone 25, Robert De Niro
 * 66, Shah Rukh Khan 59; Persian تام کروز 15 — fewer, because the
 * Persian name is only in prose). It is diacritic-insensitive and
 * capped at 100 posters, which full-name queries stay under even
 * for the most prolific actors in the catalogue.
 *
 * So the filter is: selected actor NAMES ([ExploreFilters.actors],
 * Latin or Persian, picked from [PopularActors] or typed freely),
 * matched by [matchesActors] — normalised substring over the
 * description, the same signal /api/search uses. Explore
 * Movies/Series load the union of /api/search/<actor> results when
 * actors are selected (feed paging is far too sparse for one
 * actor); Home search and Country apply the predicate to items
 * already loaded, which is exactly search(query) ∩ search(actor)
 * because those items carry their descriptions.
 *
 * Honest limits: a name mentioned only in plot prose (or a
 * director's name) also matches — search is description-wide, not
 * cast-only (27/34 Tom Cruise results name him in the cast line,
 * the rest in prose, all genuinely his films). Items whose
 * description never names the actor (no cast line, ~13% of items,
 * mostly series) cannot be found by any means the API offers.
 * Iranian actors are largely absent from the catalogue itself
 * (شهاب حسینی / نوید محمدزاده return 0).
 */

/** Normalise a name / description for actor matching: lowercase,
 * diacritic-stripped (Björn = Bjorn, as /api/search behaves),
 * Arabic-script variants folded (ي→ی, ك→ک, ة→ه), ZWNJ/ZWJ and
 * punctuation to spaces, whitespace collapsed. */
fun normalizeActorText(text: String): String {
    val folded = text.lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه')
        .replace('ؤ', 'و').replace('إ', 'ا').replace('أ', 'ا')
    val stripped = Normalizer.normalize(folded, Normalizer.Form.NFD)
        .replace(cachedRegex("\\p{Mn}+"), "")
    return stripped
        .replace(cachedRegex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(cachedRegex("\\s+"), " ")
}

/**
 * True when [description] names ANY of [actors] (union, like the
 * genre/platform multi-selects). Plain normalised substring — NOT
 * word-boundary — so it never drops a result /api/search returned
 * for the same name (the server matches substrings: "Tom Cru"
 * returns Tom Cruise's films, and so must this predicate).
 * Empty [actors] matches everything.
 */
fun matchesActors(description: String?, actors: Set<String>): Boolean {
    if (actors.isEmpty()) return true
    if (description.isNullOrBlank()) return false
    val haystack = normalizeActorText(description)
    return actors.any { actor ->
        val needle = normalizeActorText(actor)
        needle.isNotEmpty() && haystack.contains(needle)
    }
}

private val CAST_LABELS = listOf(
    "ستارگان", "بازیگران", "صداپیشگان", "هنرپیشگان", "هنرپیشه"
)

/**
 * Cast names parsed from a description's cast lines (ستارگان /
 * بازیگران / بازیگران فیلم / لیست بازیگران / نام ستارگان /
 * صداپیشگان — census 2026-12-11: 524/600 items carry one, names
 * Latin and comma-separated with `,` or `،`, voice cast sometimes
 * "Name — Character"). Own util for the actor filter; the detail
 * screens' description parser is separate and untouched.
 */
fun parseCastNames(description: String?): List<String> {
    if (description.isNullOrBlank()) return emptyList()
    val names = LinkedHashSet<String>()
    for (line in description.lines()) {
        val colon = line.indexOf(':')
        if (colon <= 0) continue
        val label = line.substring(0, colon)
        if (CAST_LABELS.none { it in label }) continue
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
 * Popular actors offered in the picker, each VERIFIED live against
 * /api/search on 2026-12-11: the count is how many posters that
 * name returned (movies + series), sorted descending. Every name
 * here is guaranteed present in the catalogue; anyone not listed
 * can still be typed freely in the picker (Latin or Persian) and
 * works the same way. Counts are a snapshot — the catalogue grows,
 * so treat them as approximate. "Yash" was dropped: a single short
 * word substring-matches unrelated text and hits the 100 cap.
 */
object PopularActors {
    val all: List<Pair<String, Int>> = listOf(
        "Akshay Kumar" to 88,
        "Jackie Chan" to 78,
        "Nicolas Cage" to 73,
        "Robert De Niro" to 66,
        "Amitabh Bachchan" to 63,
        "Samuel L. Jackson" to 61,
        "Salman Khan" to 61,
        "Bruce Willis" to 60,
        "Shah Rukh Khan" to 59,
        "Nicole Kidman" to 57,
        "Morgan Freeman" to 55,
        "Sylvester Stallone" to 50,
        "Liam Neeson" to 49,
        "Tom Hanks" to 48,
        "Keanu Reeves" to 48,
        "Clint Eastwood" to 47,
        "Johnny Depp" to 46,
        "Ryan Reynolds" to 45,
        "Mel Gibson" to 45,
        "Al Pacino" to 43,
        "Antonio Banderas" to 43,
        "Cate Blanchett" to 41,
        "Dwayne Johnson" to 41,
        "Colin Farrell" to 41,
        "Denzel Washington" to 40,
        "Matt Damon" to 40,
        "Jet Li" to 40,
        "Jason Statham" to 40,
        "David Attenborough" to 40,
        "Adam Sandler" to 40,
        "Willem Dafoe" to 40,
        "Brad Pitt" to 39,
        "Natalie Portman" to 38,
        "Russell Crowe" to 38,
        "George Clooney" to 37,
        "Ben Affleck" to 36,
        "Scarlett Johansson" to 36,
        "Gerard Butler" to 36,
        "Tom Cruise" to 34,
        "Angelina Jolie" to 34,
        "Meryl Streep" to 34,
        "Arnold Schwarzenegger" to 34,
        "Anne Hathaway" to 33,
        "Charlize Theron" to 33,
        "Daniel Radcliffe" to 33,
        "Donnie Yen" to 33,
        "Jean Reno" to 33,
        "Christian Bale" to 32,
        "Hugh Jackman" to 32,
        "Julia Roberts" to 32,
        "Jake Gyllenhaal" to 32,
        "Benedict Cumberbatch" to 32,
        "Emily Blunt" to 32,
        "Manoj Bajpayee" to 32,
        "Naomi Watts" to 32,
        "Will Smith" to 31,
        "Idris Elba" to 31,
        "Aamir Khan" to 31,
        "Kevin Hart" to 31,
        "Rajkummar Rao" to 31,
        "Keira Knightley" to 30,
        "Joaquin Phoenix" to 30,
        "Tom Hardy" to 30,
        "Kate Winslet" to 30,
        "Eddie Murphy" to 30,
        "Paul Rudd" to 30,
        "Leonardo DiCaprio" to 29,
        "Robert Pattinson" to 29,
        "Mark Ruffalo" to 29,
        "Jennifer Aniston" to 29,
        "Sandra Bullock" to 28,
        "Harrison Ford" to 28,
        "Kristen Stewart" to 28,
        "John Travolta" to 28,
        "Nawazuddin Siddiqui" to 28,
        "James McAvoy" to 27,
        "Javier Bardem" to 27,
        "Penelope Cruz" to 27,
        "Rachel Weisz" to 27,
        "Jim Carrey" to 27,
        "Cameron Diaz" to 27,
        "Chris Evans" to 26,
        "Priyanka Chopra" to 26,
        "Andy Lau" to 26,
        "Kevin Costner" to 26,
        "Jessica Chastain" to 26,
        "Jennifer Lopez" to 26,
        "Chris Pratt" to 25,
        "Robert Downey Jr." to 25,
        "Emma Stone" to 25,
        "Deepika Padukone" to 25,
        "Tom Holland" to 24,
        "Michael Fassbender" to 24,
        "Hrithik Roshan" to 24,
        "Hyun Bin" to 24,
        "Tilda Swinton" to 24,
        "Dave Bautista" to 24,
        "Chris Hemsworth" to 23,
        "Cillian Murphy" to 23,
        "Michelle Yeoh" to 23,
        "Salma Hayek" to 23,
        "Sean Bean" to 23,
        "Rosamund Pike" to 23,
        "John Cena" to 23,
        "Robin Williams" to 23,
        "Reese Witherspoon" to 23,
        "Daniel Craig" to 22,
        "Bryan Cranston" to 22,
        "Peter Dinklage" to 22,
        "Katrina Kaif" to 22,
        "Noomi Rapace" to 22,
        "Jamie Foxx" to 22,
        "Irrfan Khan" to 22,
        "Winona Ryder" to 22,
        "Ryan Gosling" to 21,
        "Vin Diesel" to 21,
        "Oscar Isaac" to 21,
        "Viggo Mortensen" to 21,
        "Mads Mikkelsen" to 21,
        "Alicia Vikander" to 21,
        "Helen Mirren" to 21,
        "Jennifer Garner" to 21,
        "Adam Driver" to 20,
        "Elijah Wood" to 20,
        "Alia Bhatt" to 20,
        "Alexander Skarsgard" to 20,
        "Emma Thompson" to 20,
        "Zoe Saldana" to 20,
        "Jack Black" to 20,
        "Jennifer Lawrence" to 19,
        "Margot Robbie" to 19,
        "Paul Walker" to 19,
        "Pedro Pascal" to 19,
        "Martin Freeman" to 19,
        "Ian McKellen" to 19,
        "Vijay Sethupathi" to 19,
        "Carey Mulligan" to 19,
        "Awkwafina" to 19,
        "Kriti Sanon" to 19,
        "Sean Astin" to 19,
        "Jason Momoa" to 18,
        "Anya Taylor-Joy" to 18,
        "Aaron Paul" to 18,
        "Ranbir Kapoor" to 18,
        "Suriya" to 18,
        "Eva Green" to 18,
        "Marion Cotillard" to 18,
        "Monica Bellucci" to 18,
        "Rashmika Mandanna" to 18,
        "Andrew Garfield" to 18,
        "Halle Berry" to 18,
        "Megan Fox" to 18,
        "Emma Watson" to 17,
        "Henry Cavill" to 17,
        "Orlando Bloom" to 17,
        "Olivia Colman" to 17,
        "Octavia Spencer" to 17,
        "Lucy Liu" to 17,
        "Jessica Alba" to 17,
        "Viola Davis" to 16,
        "Pankaj Tripathi" to 16,
        "Varun Dhawan" to 16,
        "Kiara Advani" to 16,
        "Ana de Armas" to 16,
        "Elizabeth Olsen" to 16,
        "Eddie Redmayne" to 16,
        "Drew Barrymore" to 16,
        "Selena Gomez" to 16,
        "Michael B. Jordan" to 15,
        "Kartik Aaryan" to 15,
        "Sidharth Malhotra" to 15,
        "Shraddha Kapoor" to 15,
        "Nayanthara" to 15,
        "Kate Hudson" to 15,
        "Florence Pugh" to 14,
        "Heath Ledger" to 14,
        "Jared Leto" to 14,
        "Ranveer Singh" to 14,
        "Ma Dong-seok" to 14,
        "Omar Sy" to 14,
        "Vicky Kaushal" to 14,
        "Samantha Ruth Prabhu" to 14,
        "Brie Larson" to 14,
        "Chris Rock" to 14,
        "Timothee Chalamet" to 13,
        "Jenna Ortega" to 13,
        "Kit Harington" to 13,
        "Dev Patel" to 13,
        "Karen Gillan" to 13,
        "Tony Leung" to 12,
        "Andrew Scott" to 12,
        "Alfred Molina" to 12,
        "Bruce Lee" to 11,
        "Jodie Comer" to 11,
        "Riz Ahmed" to 11,
        "Tiger Shroff" to 11,
        "Jacob Elordi" to 11,
        "Lakeith Stanfield" to 11,
        "Gal Gadot" to 10,
        "Zendaya" to 10,
        "Sydney Sweeney" to 10,
        "Daisy Ridley" to 10,
        "Prabhas" to 10,
        "Gong Yoo" to 10,
        "Stephen Chow" to 10,
        "Ken Watanabe" to 10,
        "Judi Dench" to 10,
        "Chadwick Boseman" to 10,
        "Steven Yeun" to 10,
        "Tobey Maguire" to 10,
        "Mahershala Ali" to 10,
        "Regina King" to 10,
        "Taylor Swift" to 10,
        "David Harbour" to 10,
        "Emilia Clarke" to 9,
        "Hiroyuki Sanada" to 9,
        "Simu Liu" to 9,
        "Jonathan Majors" to 9,
        "Angela Bassett" to 9,
        "Millie Bobby Brown" to 9,
        "Matthew Modine" to 9,
        "Allu Arjun" to 8,
        "Mahesh Babu" to 8,
        "Barry Keoghan" to 8,
        "Sofia Vergara" to 8,
        "Finn Wolfhard" to 8,
        "Maya Hawke" to 8,
        "Lee Jung-jae" to 7,
        "Sai Pallavi" to 7,
        "Austin Butler" to 7,
        "Daniel Kaluuya" to 7,
        "John David Washington" to 7,
        "Paul Mescal" to 6,
        "Eva Mendes" to 6,
        "Sadie Sink" to 6,
        "Dacre Montgomery" to 6,
        "Sophie Turner" to 5,
        "Lee Byung-hun" to 5,
        "Whoopi Goldberg" to 5,
        "Oprah Winfrey" to 5,
        "Beyonce" to 5,
        "Ariana Grande" to 5,
        "Billie Eilish" to 5,
        "Brett Gelman" to 5,
        "Lee Min-ho" to 4,
        "Justin Bieber" to 4,
        "Gaten Matarazzo" to 4,
        "Song Kang-ho" to 3,
        "Ji Chang-wook" to 3,
        "Shakira" to 3,
        "Dua Lipa" to 3,
        "Ed Sheeran" to 3,
        "Noah Schnapp" to 3
    )

    /** Picker suggestions for a typed query: normalised substring
     * over the verified list (empty query = the whole list). */
    fun suggestions(query: String): List<Pair<String, Int>> {
        val needle = normalizeActorText(query)
        if (needle.isEmpty()) return all
        return all.filter { normalizeActorText(it.first).contains(needle) }
    }
}
