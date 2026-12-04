package com.myanmar.ledger2d.core.domain

import com.myanmar.ledger2d.core.model.ExpandedBet

enum class QuickFormat(val label: String) {
    MANUAL("လက်ဖြင့်"),
    POWER("ပါဝါ"), ASTROLOGY("နက္ခတ်"), DOUBLES("အပူး"),
    SIBLINGS("ညီအကို"), COMBINATION("အခွေ"),
    COMBINATION_DOUBLES("အခွေပူး"), ROUND("ပတ်သီး"),
    HEAD("ထိပ်စည်း"), TAIL("နောက်ပိတ်"),
    EVEN_ODD("စုံမ"), ODD_EVEN("မစုံ"),
    EVEN_EVEN("စုံစုံ"), ODD_ODD("မမ"),
}

sealed interface ParseResult {
    data class Success(val bets: List<ExpandedBet>, val total: Long) : ParseResult
    data class Error(val message: String) : ParseResult
}

data class SmartLine(val source: String, val format: QuickFormat, val result: ParseResult, val sourceLine: Int = 1)
data class SmartParseResult(val lines: List<SmartLine>, val bets: List<ExpandedBet>, val total: Long) {
    val hasErrors get() = lines.any { it.result is ParseResult.Error }
}

/** Convert Myanmar numerals only for parsing; the original message is persisted untouched. */
private fun normalDigits(raw: String): String = buildString(raw.length) {
    raw.forEach { ch ->
        when (ch) {
            '\u200b', '\u200c', '\u200d', '\ufeff', '\u200e', '\u200f' -> Unit
            '\n', '\r' -> append(ch)
            '，' -> append(',')
            '．' -> append('.')
            '／' -> append('/')
            '：' -> append(':')
            '＝' -> append('=')
            '－', '–', '—' -> append('-')
            '＋' -> append('+')
            else -> when {
                ch.isDigit() && Character.digit(ch, 10) >= 0 -> append(('0'.code + Character.digit(ch, 10)).toChar())
                ch.isWhitespace() || Character.isSpaceChar(ch) -> append(' ')
                else -> append(ch)
            }
        }
    }
}

/**
 * Distinguish money "1,000" from the separator in "01=1000,02=500".
 * Empty entries between commas remain errors, never silently accepted.
 * Blank Messenger lines are harmless.
 */
private fun entrySegments(raw: String): List<String> {
    // A grouped-money comma must end at a delimiter, space, or 'ကျပ်'.
    // "11 500,456အခွေ1000" is TWO bets, not 500456 kyats.
    val normalized = Regex("""(?<!\d)[0-9]{1,3}(?:,[0-9]{3})+(?=$|[\s,၊]|ကျပ်)""")
        .replace(normalDigits(raw)) { it.value.replace(",", "") }
    val result = mutableListOf<String>()
    for (line in normalized.lines()) {
        if (line.isBlank()) continue
        val commaParts = line.split(Regex("[,၊]"), limit = Int.MAX_VALUE)
        commaParts.forEachIndexed { index, part ->
            if (part.isBlank()) {
                if (index != commaParts.lastIndex) result += ""
            } else {
                // A two-digit token followed by ":" may also be another
                // digit in "01 02 03:1000", NOT a second bet. Only separate
                // adjacent entries when the left side has a clear amount.
                val source = part.trim()
                val boundary = Regex("""\s+(?=\d{2}\s*[=:/-]\s*\d)""")
                val separated = mutableListOf<String>()
                var start = 0
                for (match in boundary.findAll(source)) {
                    val left = source.substring(start, match.range.first).trim()
                    val priced = Regex("""[=:]\s*\d+(?:[kK]|ထောင်|ကျပ်)?$""").containsMatchIn(left) ||
                        Regex("""[.\-/\s]\s*\d{3,}(?:[kK]|ထောင်|ကျပ်)?$""").containsMatchIn(left)
                    if (priced) {
                        separated += left
                        start = match.range.last + 1
                    }
                }
                separated += source.substring(start).trim()
                result += separated
            }
        }
    }
    return result
}

private fun hasExplicitNegativeAmount(raw: String): Boolean =
    Regex("""(?:[=:]\s*-\s*|\s+-\s*)\d""").containsMatchIn(raw) ||
        // "--" is a malformed/possibly negative amount, never a harmless separator.
        Regex("""-\s*-""").containsMatchIn(raw)

// Decimal notation is allowed only with an explicit thousands unit, and
// the resulting amount must be an exact positive whole kyat.
private const val MONEY_ATOM = """(?:[0-9]+(?:\.[0-9]+)?\s*(?:[kK]|ထောင်)|[0-9]+|တစ်ထောင်)(?:\s*ကျပ်)?"""
private val amountTail = Regex("""(?<![0-9])$MONEY_ATOM(?:\s*\+\s*$MONEY_ATOM)*$""")
private fun positiveAmount(raw: String): Long? {
    val normalized = normalDigits(raw).trim()
    if (normalized.length > 160) return null
    var total = 0L
    for (part in normalized.split('+')) {
        val cleaned = part.trim().removeSuffix("ကျပ်").trim()
        val amount = if (cleaned == "တစ်ထောင်") 1000L else {
            val m = Regex("""^([0-9]+(?:\.[0-9]+)?)\s*([kK]|ထောင်)?$""").matchEntire(cleaned) ?: return null
            if (m.groupValues[2].isEmpty() && '.' in m.groupValues[1]) return null
            try {
                val number = java.math.BigDecimal(m.groupValues[1])
                (if (m.groupValues[2].isEmpty()) number else number.movePointRight(3)).longValueExact()
            } catch (_: ArithmeticException) { return null }
            catch (_: NumberFormatException) { return null }
        }
        if (amount <= 0L || amount > MoneyMath.MaxSafeAmount - total) return null
        total += amount
    }
    return total.takeIf { it > 0L }
}

class BetParser {
    private val reverse = Regex(
        """^([0-9]{2}(?:[.\-/=:\s]+[0-9]{2})*)\s*(?:[Rr]|ပြောင်းပြန်|ပြန်)\s*[=:/-]?\s*([0-9]+\s*(?:[kK]|ထောင်|ကျပ်)?)$""",
    )
    private val separators = Regex("""[.\-/=:\s]+""")

    fun parse(raw: String): ParseResult {
        if (raw.isBlank()) return ParseResult.Error("Input is required")
        val expanded = mutableListOf<ExpandedBet>()
        val segments = entrySegments(raw)
        if (segments.isEmpty()) return ParseResult.Error("Enter digit and amount")
        for (line in segments) {
            if (line.isEmpty()) return ParseResult.Error("Each entry must contain a digit and amount")
            if (hasExplicitNegativeAmount(line)) {
                return ParseResult.Error("Amount must be a positive MMK integer")
            }
            if (Regex("""\d+\s+-\s*\d+""").containsMatchIn(line)) {
                return ParseResult.Error("Amount must be a positive MMK integer")
            }
            if (Regex("""\d+\s+\d+\.\d+""").containsMatchIn(line)) {
                return ParseResult.Error("Amount must be a positive MMK integer")
            }
            val reversed = reverse.matchEntire(line)
            if (reversed != null) {
                val amount = positiveAmount(reversed.groupValues[2])
                    ?: return ParseResult.Error("Amount must be a positive MMK integer")
                val digits = reversed.groupValues[1].split(separators).filter(String::isNotBlank)
                for (digit in digits) {
                    if (!validDigit(digit)) return ParseResult.Error("Digit must be exactly 00–99")
                    expanded += ExpandedBet(digit, amount)
                    // Includes doubles: 11R1000 is 11 = 2000, as requested.
                    expanded += ExpandedBet(digit.reversed(), amount)
                }
            } else {
                val tokens = line.split(separators).filter(String::isNotBlank)
                if (tokens.size < 2) return ParseResult.Error("Enter digit and amount")
                val amount = positiveAmount(tokens.last())
                    ?: return ParseResult.Error("Amount must be a positive MMK integer")
                for (digit in tokens.dropLast(1)) {
                    if (!validDigit(digit)) return ParseResult.Error("Digit must be exactly 00–99")
                    expanded += ExpandedBet(digit, amount)
                }
            }
        }
        return aggregate(expanded)
    }

    internal fun isExplicitReverse(raw: String): Boolean =
        reverse.matches(normalDigits(raw))

    internal fun aggregate(values: List<ExpandedBet>): ParseResult = try {
        val grouped = linkedMapOf<String, Long>()
        values.forEach { bet ->
            // Match the same safe-money boundary used by the ledger validator.
            // Catch oversized stakes here, before async Preview can throw.
            if (bet.amount !in 1..MoneyMath.MaxSafeAmount) {
                return ParseResult.Error("Amount is too large")
            }
            val next = Math.addExact(grouped[bet.digit] ?: 0L, bet.amount)
            if (next > MoneyMath.MaxSafeAmount) {
                return ParseResult.Error("Amount is too large")
            }
            grouped[bet.digit] = next
        }
        val bets = grouped.map { ExpandedBet(it.key, it.value) }.sortedBy { it.digit }
        val total = bets.fold(0L) { sum, bet -> Math.addExact(sum, bet.amount) }
        if (total > MoneyMath.MaxSafeAmount) {
            ParseResult.Error("Amount is too large")
        } else {
            ParseResult.Success(bets, total)
        }
    } catch (_: ArithmeticException) {
        ParseResult.Error("Amount is too large")
    }

    companion object {
        fun validDigit(value: String) = value.length == 2 && value.all { it in '0'..'9' }
    }
}

class BetExpansionEngine(private val parser: BetParser = BetParser()) {
    private val power = TwoDigitGroups.power
    private val astrology = TwoDigitGroups.astrology
    private val doubles = TwoDigitGroups.doubles
    private val siblings = TwoDigitGroups.siblings
    // Longest matching alias wins. E.g. ပါဝါ before ပါ, ခွေပူး before ခွေ.
    private val aliases = listOf(
        "အခွေပူး" to QuickFormat.COMBINATION_DOUBLES,
        "အခေပူး" to QuickFormat.COMBINATION_DOUBLES,
        "ခွေပူး" to QuickFormat.COMBINATION_DOUBLES,
        "ခေပူး" to QuickFormat.COMBINATION_DOUBLES,
        "အခွေ" to QuickFormat.COMBINATION, "အခေ" to QuickFormat.COMBINATION,
        "ခွေ" to QuickFormat.COMBINATION, "ခေ" to QuickFormat.COMBINATION,
        "ပတ်သီး" to QuickFormat.ROUND, "အပါ" to QuickFormat.ROUND,
        "ပတ်" to QuickFormat.ROUND, "ပါ" to QuickFormat.ROUND,
        "ပါဝါ" to QuickFormat.POWER, "Power" to QuickFormat.POWER,
        "နက္ခတ်" to QuickFormat.ASTROLOGY, "နက်ခတ်" to QuickFormat.ASTROLOGY,
        "အပူးစုံ" to QuickFormat.DOUBLES, "ပူးစုံ" to QuickFormat.DOUBLES,
        "စုံအပူး" to QuickFormat.DOUBLES, "စုံပူး" to QuickFormat.DOUBLES,
        "မအပူး" to QuickFormat.DOUBLES, "မပူး" to QuickFormat.DOUBLES,
        "အပူး" to QuickFormat.DOUBLES, "ပူး" to QuickFormat.DOUBLES,
        "ညီအကို" to QuickFormat.SIBLINGS, "ညီကို" to QuickFormat.SIBLINGS, "ညီအစ်ကို" to QuickFormat.SIBLINGS,
        "ထိပ်စည်း" to QuickFormat.HEAD, "ထိပ်စီး" to QuickFormat.HEAD, "ထိပ်" to QuickFormat.HEAD,
        "နောက်ပိတ်" to QuickFormat.TAIL, "နောက်" to QuickFormat.TAIL, "ပိတ်" to QuickFormat.TAIL,
        "စုံမ" to QuickFormat.EVEN_ODD, "မစုံ" to QuickFormat.ODD_EVEN,
        "စုံစုံ" to QuickFormat.EVEN_EVEN, "မမ" to QuickFormat.ODD_ODD,
    ).sortedByDescending { it.first.length }

    fun expand(raw: String, format: QuickFormat = QuickFormat.MANUAL): ParseResult =
        if (format == QuickFormat.MANUAL) parser.parse(raw) else expandParts(raw, format)

    private val aliasPattern = aliases.joinToString("|") { Regex.escape(it.first) }
    private val selector = Regex("""([0-9]+)?\s*($aliasPattern)""", RegexOption.IGNORE_CASE)
    private val separator = Regex("""[.\-/=:,၊×\s]+""")
    private val manualList = Regex("""[0-9]{2}(?:[.\-/=:,၊×\s]+[0-9]{2})*""")
    private val reverseSuffix = Regex("""(?:[Rr]|ပြောင်းပြန်|ပြန်)$""")
    private val groupedMoney = Regex("""(?<!\d)[0-9]{1,3}(?:,[0-9]{3})+(?=$|[\s,၊]|ကျပ်)""")
    private val totalHeader = Regex("""^(စုစုပေါင်းငွေ|စုစုပေါင်း|total)(?:\s*[:=]\s*|\s+|(?=[0-9]))(.*)$""", RegexOption.IGNORE_CASE)
    private fun isSeparator(ch: Char) = ch.isWhitespace() || ch in "./-=:,၊×"
    private fun formatFor(alias: String) = aliases.first { it.first.equals(alias, ignoreCase = true) }.second

    /**
     * Parse a complete priced clause. No substring replacement: selectors must
     * consume the whole prefix, and the longest alias wins at each position.
     * A shared price is additive across explicitly written groups.
     */
    private fun clause(source: String, fallback: QuickFormat, physicalLine: Int): SmartLine? {
        val raw = source.trim()
        if (raw.isEmpty() || hasExplicitNegativeAmount(raw) || raw.first() in "-=:/.,၊×+" ||
            Regex("""\d+\s+\d+\.\d+$""").containsMatchIn(raw)) return null
        val money = amountTail.find(raw) ?: return null
        val amount = positiveAmount(money.value) ?: return null
        val prefixRaw = raw.substring(0, money.range.first)
        val prefix = prefixRaw.trimEnd(::isSeparator)
        if (prefix.isEmpty()) {
            if (prefixRaw.isNotBlank()) return null
            val parsed = expandSingle(amount.toString(), fallback)
            return (parsed as? ParseResult.Success)?.let { SmartLine(source, fallback, it, physicalLine) }
        }
        // Numeric lists and explicit R use the existing manual expansion and
        // aggregation, including leading zeroes and doubled double-number R.
        val reverse = reverseSuffix.find(prefix)
        if (reverse != null) {
            val numbers = prefix.substring(0, reverse.range.first).trimEnd(::isSeparator)
            if (manualList.matches(numbers)) {
                val canonical = numbers.split(separator).joinToString(".") + "R" + amount
                val parsed = parser.parse(canonical)
                return (parsed as? ParseResult.Success)?.let { SmartLine(source, QuickFormat.MANUAL, it, physicalLine) }
            }
        }
        if (prefixRaw.length > prefix.length && manualList.matches(prefix)) {
            val canonical = prefix.split(separator).joinToString(".") + " " + amount
            if (fallback == QuickFormat.MANUAL) {
                val parsed = parser.parse(canonical)
                return (parsed as? ParseResult.Success)?.let { SmartLine(source, fallback, it, physicalLine) }
            }
        }
        val groups = mutableListOf<ExpandedBet>()
        var position = 0
        var firstFormat: QuickFormat? = null
        while (position < prefix.length) {
            val match = selector.find(prefix, position) ?: break
            if (match.range.first != position) break
            val digits = match.groupValues[1]
            val alias = match.groupValues[2]
            val format = formatFor(alias)
            val needsDigits = format in setOf(QuickFormat.COMBINATION, QuickFormat.COMBINATION_DOUBLES,
                QuickFormat.ROUND, QuickFormat.HEAD, QuickFormat.TAIL)
            if (needsDigits != digits.isNotEmpty()) return null
            val input = if (needsDigits) "$digits $amount" else amount.toString()
            val expanded = expandSingle(input, format) as? ParseResult.Success ?: return null
            val selected = when (alias) {
                "စုံပူး", "စုံအပူး" -> expanded.bets.filter { (it.digit[0] - '0') % 2 == 0 }
                "မပူး", "မအပူး" -> expanded.bets.filter { (it.digit[0] - '0') % 2 == 1 }
                else -> expanded.bets
            }
            groups += selected
            if (firstFormat == null) firstFormat = format
            position = match.range.last + 1
            if (position < prefix.length) {
                if (!isSeparator(prefix[position])) return null
                while (position < prefix.length && isSeparator(prefix[position])) position++
            }
        }
        if (position == prefix.length && groups.isNotEmpty()) {
            val combined = parser.aggregate(groups) as? ParseResult.Success ?: return null
            return SmartLine(source, firstFormat ?: fallback, combined, physicalLine)
        }
        // Numeric shorthand under an explicitly selected format, e.g. 9r1000
        // or 123.1000. Explicit two-digit reverse took precedence above.
        if (fallback != QuickFormat.MANUAL) {
            val digits = prefix.removeSuffix("r").removeSuffix("R").trimEnd(::isSeparator)
            if (digits.all { it in '0'..'9' } && digits.isNotEmpty() &&
                (prefixRaw.length > prefix.length || reverse != null)) {
                val expanded = expandSingle("$digits $amount", fallback) as? ParseResult.Success
                if (expanded != null) return SmartLine(source, fallback, expanded, physicalLine)
            }
        }
        return null
    }

    private fun invalid(source: String, fallback: QuickFormat, line: Int): SmartLine {
        // Retain the specific repeated-combination-digit diagnosis.
        val matched = selector.find(source)
        if (matched != null && matched.range.first == 0) {
            val digits = matched.groupValues[1]
            val format = formatFor(matched.groupValues[2])
            if (format in setOf(QuickFormat.COMBINATION, QuickFormat.COMBINATION_DOUBLES) &&
                digits.toSet().size != digits.length) {
                return SmartLine(source, format, ParseResult.Error("အခွေဂဏန်းတွင် ဂဏန်းထပ်နေပါသည်"), line)
            }
        }
        return SmartLine(source, fallback, ParseResult.Error("စာရင်းပုံစံ သို့မဟုတ် ငွေပမာဏ ပြန်စစ်ပါ။"), line)
    }

    private fun parsePhysicalLine(raw: String, fallback: QuickFormat, line: Int): List<SmartLine> {
        val source = groupedMoney.replace(raw.trim()) { it.value.replace(",", "") }
        val oldSegments = entrySegments(source)
        val prior = oldSegments.map { clause(it, fallback, line) }
        // Preserve established explicit boundaries, e.g. 12=20 30=50 and
        // separate comma-priced entries. A comma digit list with one common
        // price does not satisfy this test and proceeds to whole-clause parsing.
        if (prior.isNotEmpty() && prior.all { it != null }) return prior.filterNotNull()
        if (Regex("""(?:^|[,၊])\s*[,၊]""").containsMatchIn(source) || source.startsWith(',') || source.startsWith('၊')) {
            return oldSegments.map { clause(it, fallback, line) ?: invalid(it, fallback, line) }
        }
        val trimmed = source.trimEnd(',', '၊').trimEnd()
        clause(trimmed, fallback, line)?.let { return listOf(it) }
        // Search only bounded whitespace/comma boundaries. Do not invent a
        // split inside digits or aliases. Multiple complete splits are errors.
        val boundaries = Regex("""[\s,၊]+""").findAll(trimmed).toList()
        if (trimmed.length <= 8192 && boundaries.size <= 128) {
            val starts = listOf(0) + boundaries.map { it.range.last + 1 }
            val ends = boundaries.map { it.range.first } + trimmed.length
            val memo = mutableMapOf<Int, List<List<SmartLine>>>()
            var budget = 4096
            fun paths(index: Int): List<List<SmartLine>> {
                if (index == starts.size) return listOf(emptyList())
                memo[index]?.let { return it }
                val found = mutableListOf<List<SmartLine>>()
                for (j in index until ends.size) {
                    if (--budget < 0) break
                    val part = trimmed.substring(starts[index], ends[j])
                    val parsed = clause(part, fallback, line) ?: continue
                    for (tail in paths(j + 1)) {
                        found += listOf(parsed) + tail
                        if (found.size >= 2) break
                    }
                    if (found.size >= 2) break
                }
                memo[index] = found
                return found
            }
            val result = paths(0)
            if (budget >= 0 && result.size == 1) return result.single()
            if (result.size > 1 || budget < 0) return listOf(invalid(source, fallback, line))
        }
        // Keep successful explicit parts for diagnostic compatibility, but any
        // unknown segment blocks the whole draft and all database writes.
        return if (oldSegments.isEmpty()) listOf(invalid(source, fallback, line))
        else oldSegments.map { clause(it, fallback, line) ?: invalid(it, fallback, line) }
    }

    fun smartExpand(raw: String, fallback: QuickFormat = QuickFormat.MANUAL): SmartParseResult {
        val lines = mutableListOf<SmartLine>()
        val declared = mutableListOf<Triple<Int, String, Long?>>()
        normalDigits(raw).lines().forEachIndexed { index, physical ->
            val source = physical.trim()
            if (source.isBlank()) return@forEachIndexed
            val header = totalHeader.matchEntire(source)
            if (header != null) {
                val value = groupedMoney.replace(header.groupValues[2].trim()) { it.value.replace(",", "") }
                declared += Triple(index + 1, source, positiveAmount(value))
            } else if (!isMetadata(source)) {
                lines += parsePhysicalLine(source, fallback, index + 1)
            }
        }
        if (lines.isEmpty()) lines += invalid(raw, fallback, 1)
        val valid = lines.flatMap { (it.result as? ParseResult.Success)?.bets.orEmpty() }
        val combined = parser.aggregate(valid)
        if (combined is ParseResult.Error) {
            lines += SmartLine(raw, fallback, combined, 1)
            return SmartParseResult(lines, emptyList(), 0L)
        }
        combined as ParseResult.Success
        if (lines.none { it.result is ParseResult.Error }) {
            declared.forEach { (line, source, expected) ->
                if (expected != combined.total) lines += SmartLine(source, fallback,
                    ParseResult.Error("စုစုပေါင်းငွေ မကိုက်ပါ။ ရေးထားသောငွေ ${expected ?: "?"} / တွက်ထားသောငွေ ${combined.total}"), line)
            }
        }
        return SmartParseResult(lines, combined.bets, combined.total)
    }

    private fun isMetadata(source: String): Boolean {
        val s = source.trim()
        if (s.matches(Regex("""^(မနက်|ညနေ|နံနက်|မနက်ပိုင်း|ညနေပိုင်း)$"""))) return true
        return s.matches(Regex("""^(အမည်|နာမည်|name)\s*[:：].+$""", RegexOption.IGNORE_CASE))
    }

    private fun expandParts(raw: String, format: QuickFormat): ParseResult {
        val parts = entrySegments(raw)
        if (parts.isEmpty()) return ParseResult.Error("Input is required")
        val values = mutableListOf<ExpandedBet>()
        for (part in parts) {
            if (part.isEmpty()) return ParseResult.Error("Each entry must contain a valid format")
            when (val parsed = expandSingle(part, format)) {
                is ParseResult.Error -> return parsed
                is ParseResult.Success -> values += parsed.bets
            }
        }
        return parser.aggregate(values)
    }

    private fun expandSingle(raw: String, format: QuickFormat): ParseResult = when (format) {
        QuickFormat.MANUAL -> parser.parse(raw)
        QuickFormat.POWER -> fixed(raw, power)
        QuickFormat.ASTROLOGY -> fixed(raw, astrology)
        QuickFormat.DOUBLES -> fixed(raw, doubles)
        QuickFormat.SIBLINGS -> fixed(raw, siblings)
        QuickFormat.COMBINATION -> combination(raw, false)
        QuickFormat.COMBINATION_DOUBLES -> combination(raw, true)
        QuickFormat.ROUND -> singleDigit(raw) { source ->
            (0..9).flatMap { listOf("$it$source", "$source$it") }.distinct()
        }
        QuickFormat.HEAD -> singleDigit(raw) { source ->
            (0..9).map { "$source$it" }
        }
        QuickFormat.TAIL -> singleDigit(raw) { source ->
            (0..9).map { "$it$source" }
        }
        QuickFormat.EVEN_ODD -> parity(0, 1, raw)
        QuickFormat.ODD_EVEN -> parity(1, 0, raw)
        QuickFormat.EVEN_EVEN -> parity(0, 0, raw)
        QuickFormat.ODD_ODD -> parity(1, 1, raw)
    }

    private fun fixed(raw: String, digits: List<String>): ParseResult {
        val amount = positiveAmount(raw) ?: return ParseResult.Error("Enter a positive amount")
        return parser.aggregate(digits.map { ExpandedBet(it, amount) })
    }

    private fun parity(first: Int, second: Int, raw: String): ParseResult {
        val amount = positiveAmount(raw) ?: return ParseResult.Error("Enter a positive amount")
        val bets = (first..9 step 2).flatMap { a ->
            (second..9 step 2).map { b -> ExpandedBet("$a$b", amount) }
        }
        return parser.aggregate(bets)
    }

    private fun sourceAndAmount(raw: String): Pair<String, Long>? {
        val match = Regex(
            """^([0-9]+)[.\-/=:\sRr]+([0-9]+\s*(?:[kK]|ထောင်|ကျပ်)?)$""",
        ).matchEntire(raw.trim()) ?: return null
        val amount = positiveAmount(match.groupValues[2]) ?: return null
        return match.groupValues[1] to amount
    }

    private fun combination(raw: String, withDoubles: Boolean): ParseResult {
        val (source, amount) = sourceAndAmount(raw)
            ?: return ParseResult.Error("Enter source digits and amount")
        if (source.length < 3) return ParseResult.Error("အခွေ requires at least 3 digits")
        // Repeated source digits are ambiguous, even if aggregation would work.
        if (source.toSet().size != source.length) {
            return ParseResult.Error("အခွေဂဏန်းတွင် ဂဏန်းထပ်နေပါသည်")
        }
        val values = mutableListOf<ExpandedBet>()
        source.indices.forEach { i ->
            ((i + 1)..source.lastIndex).forEach { j ->
                values += ExpandedBet("${source[i]}${source[j]}", amount)
                values += ExpandedBet("${source[j]}${source[i]}", amount)
            }
        }
        if (withDoubles) source.forEach { values += ExpandedBet("$it$it", amount) }
        return parser.aggregate(values)
    }

    private fun singleDigit(
        raw: String,
        producer: (Char) -> List<String>,
    ): ParseResult {
        val (source, amount) = sourceAndAmount(raw)
            ?: return ParseResult.Error("Enter one digit and amount")
        if (source.length != 1) return ParseResult.Error("Format requires one source digit")
        return parser.aggregate(producer(source.single()).map { ExpandedBet(it, amount) })
    }
}
