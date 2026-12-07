package app.finance

data class Category(
    val id: Long, val nameAr: String, val nameEn: String?, val kind: String,
    val tag: String?, val budget: Double?,
) {
    val label: String get() = if (Lang.isAr) nameAr else (nameEn ?: nameAr)
}

data class Tx(
    val id: Long, val amount: Double, val type: String, val categoryId: Long?,
    val sourceId: Long?, val merchant: String?, val note: String?, val occurredAt: String,
    val method: String, val scope: String, val needsReview: Boolean,
)

data class NewTx(
    val amount: Double, val type: String, val categoryId: Long? = null, val merchant: String? = null,
    val note: String? = null, val source: String = "manual", val needsReview: Boolean = false,
    val hash: String? = null, val method: String = "card", val scope: String = "family",
    val sourceId: Long? = null,
)

data class Source(val id: Long, val name: String, val kind: String, val expected: Double, val payDay: Int?)
data class Commitment(val id: Long, val name: String, val amount: Double, val dueDay: Int, val method: String?)
data class Debt(
    val id: Long, val name: String, val dir: String, val original: Double, val remaining: Double,
    val rate: Double?, val monthly: Double?, val dueDay: Int?,
)
data class Goal(val id: Long, val name: String, val kind: String, val target: Double, val saved: Double, val targetDate: String?)
data class Invest(val id: Long, val name: String, val contributed: Double, val value: Double)
data class Rule(val id: Long, val appliesTo: String, val bucket: String, val kind: String, val value: Double)

fun bucketLabel(b: String): String = when (b) {
    "household" -> t("البيت", "Household")
    "child" -> t("الطفل", "Child")
    "debt" -> t("الديون", "Debts")
    "savings" -> t("الادخار", "Savings")
    "emergency" -> t("صندوق الطوارئ", "Emergency fund")
    "investment" -> t("الاستثمار", "Investments")
    "personal" -> t("شخصي", "Personal")
    else -> t("أخرى", "Other")
}

val BUCKETS = listOf("household", "child", "debt", "savings", "emergency", "investment", "personal", "other")

fun methodLabel(m: String): String = when (m) {
    "card" -> t("بطاقة", "Card")
    "cliq" -> t("كليك", "CliQ")
    "cash" -> t("كاش", "Cash")
    else -> t("أخرى", "Other")
}
