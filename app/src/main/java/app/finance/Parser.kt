package app.finance

/** Best-effort parser for bank notifications (English + Arabic). Unknown formats return null. */
object Parser {
    data class Parsed(val amount: Double, val type: String, val merchant: String?, val method: String)

    private val amountPatterns = listOf(
        Regex("""(?i)(?:JOD|JD|د\.أ|دينار)\s*([0-9][0-9,]*(?:\.[0-9]+)?)"""),
        Regex("""(?i)([0-9][0-9,]*(?:\.[0-9]+)?)\s*(?:JOD|JD|د\.أ|دينار)"""),
    )
    private val incomeWords =
        Regex("""(?i)credited|deposit|received|salary|incoming|إيداع|ايداع|راتب|وارد|استلام|دائن""")
    private val expenseWords =
        Regex("""(?i)purchase|\bpos\b|debited|withdraw|paid|payment|spent|charged|شراء|سحب|خصم|دفع|مدين""")
    private val merchantPatterns = listOf(
        Regex("""(?i)\b(?:at|@)\s+([A-Za-z0-9][A-Za-z0-9 .&'\-]{1,38}?)(?=\s+(?:on|with|using|ref)\b|[.,;]|$)"""),
        Regex("""(?:لدى|عند|في)\s+([^.،\n]{2,40}?)(?=\s+(?:بتاريخ|يوم|بمبلغ)|[.،]|$)"""),
    )

    fun normalize(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            sb.append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    '٫' -> '.'
                    '٬' -> ','
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    fun parse(raw: String): Parsed? {
        val t = normalize(raw).replace("\n", " ")
        val amount = amountPatterns.firstNotNullOfOrNull { it.find(t) }
            ?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        if (amount <= 0) return null

        val e = expenseWords.find(t)?.range?.first
        val i = incomeWords.find(t)?.range?.first
        val type = when {
            e == null && i == null -> return null
            e == null -> "income"
            i == null -> "expense"
            e < i -> "expense"
            else -> "income"
        }
        val merchant = merchantPatterns.firstNotNullOfOrNull { it.find(t) }
            ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        val method = if (Regex("(?i)cliq|كليك").containsMatchIn(t)) "cliq" else "card"
        return Parsed(amount, type, merchant, method)
    }
}
