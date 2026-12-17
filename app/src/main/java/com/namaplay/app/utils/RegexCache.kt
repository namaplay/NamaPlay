package com.namaplay.app.utils

import java.util.concurrent.ConcurrentHashMap

/**
 * Round 65 (item 4) — memoised [Regex] construction.
 *
 * The description parser (ExpandableTextComponent), the
 * quality/size matcher (DescriptionSizes) and the digit
 * localiser (PersianDigits) built their patterns inline:
 * `Regex("""…""")` inside functions that run per description
 * line, per field and per card. Every construction compiles a
 * fresh java.util.regex.Pattern — the trailing-label scan alone
 * built up to ~350 patterns for ONE description line — and all
 * of it ran on the main thread inside the details screen's
 * first composition, i.e. between the card tap and the first
 * details frame. That was the remaining card-tap delay after
 * round 60 took the file IO off the tap path.
 *
 * [cachedRegex] is a drop-in replacement for the [Regex]
 * constructor: same pattern, same options, same matching
 * behaviour (a compiled Pattern is immutable and thread-safe;
 * each match operation creates its own Matcher). Each distinct
 * pattern is compiled once per process and reused after that.
 * The cache is bounded by the number of distinct pattern
 * strings in the code — a few hundred small Patterns.
 */
private val regexCache = ConcurrentHashMap<Pair<String, Set<RegexOption>>, Regex>()

internal fun cachedRegex(pattern: String, vararg options: RegexOption): Regex =
    regexCache.getOrPut(pattern to options.toSet()) {
        if (options.isEmpty()) Regex(pattern) else Regex(pattern, options.toSet())
    }
