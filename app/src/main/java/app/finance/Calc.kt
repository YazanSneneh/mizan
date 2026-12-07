package app.finance

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import kotlin.math.max

data class Upcoming(val day: Int, val name: String, val amount: Double, val isDebt: Boolean)

data class Summary(
    val income: Double, val spent: Double, val committedLeft: Double, val reserved: Double,
    val pool: Double, val free: Double, val safeToday: Double, val daysLeft: Int,
    val savingsRate: Double?, val emergencyMonths: Double?, val emergencyBase: Double,
    val netWorth: Double, val balance: Double, val upcoming: List<Upcoming>,
    val avgExpenses: Double, val baselineIncome: Double, val regularExpected: Double,
    val monthlyFree: Double, val needsReview: Int,
)

fun txDate(t: Tx): LocalDate = OffsetDateTime.parse(t.occurredAt).atZoneSameInstant(ZONE).toLocalDate()

fun receivedOfKind(txs: List<Tx>, kind: String): Double =
    txs.filter { it.type == "income" }.filter { tx ->
        (Store.sources.firstOrNull { it.id == tx.sourceId }?.kind ?: "occasional") == kind
    }.sumOf { it.amount }

fun ruleAmount(r: Rule, base: Double): Double = if (r.kind == "fixed") r.value else base * r.value / 100.0

fun summarize(): Summary {
    val today = LocalDate.now(ZONE)
    val ym = YearMonth.from(today)
    val d = today.dayOfMonth
    val all = Store.window
    val month = all.filter { YearMonth.from(txDate(it)) == ym }

    val income = month.filter { it.type == "income" }.sumOf { it.amount }
    val spent = month.filter { it.type == "expense" }.sumOf { it.amount }

    val regExpected = Store.sources.filter { it.kind == "regular" }.sumOf { it.expected }
    val regReceived = receivedOfKind(month, "regular")
    val occReceived = receivedOfKind(month, "occasional")
    val pool = income + max(0.0, regExpected - regReceived)

    val commits = Store.commitments.filter { it.dueDay >= d }
    val debtsDue = Store.debts.filter {
        it.dir == "owe" && it.remaining > 0 && (it.monthly ?: 0.0) > 0 && it.dueDay != null && it.dueDay >= d
    }
    val committedLeft = commits.sumOf { it.amount } + debtsDue.sumOf { it.monthly ?: 0.0 }

    val reservedBuckets = setOf("savings", "emergency", "investment")
    val reserved = Store.rules.filter { it.bucket in reservedBuckets }
        .sumOf { r -> ruleAmount(r, if (r.appliesTo == "regular") regReceived else occReceived) }

    val free = pool - spent - committedLeft - reserved
    val daysLeft = ym.lengthOfMonth() - d + 1
    val safeToday = if (daysLeft > 0) max(0.0, free) / daysLeft else 0.0

    val expByMonth = all.filter { it.type == "expense" }.groupBy { YearMonth.from(txDate(it)) }
        .mapValues { e -> e.value.sumOf { it.amount } }
    val prev = expByMonth.filterKeys { it != ym }.values.toList()
    val avgExp = if (prev.isNotEmpty()) prev.average() else spent

    val monthsSeen = max(1, all.map { YearMonth.from(txDate(it)) }.distinct().size)
    val occTotal = receivedOfKind(all, "occasional")
    val incomeAvg = all.filter { it.type == "income" }.sumOf { it.amount } / monthsSeen
    val baseline = if (regExpected > 0) regExpected + occTotal / monthsSeen else incomeAvg
    val monthlyFree = baseline - avgExp

    val emergencyBase = Store.goals.firstOrNull { it.kind == "emergency" }?.saved ?: max(0.0, Store.balance)
    val emergencyMonths = if (avgExp > 0) emergencyBase / avgExp else null
    val netWorth = Store.balance + Store.invests.sumOf { it.value } +
        Store.debts.filter { it.dir == "owed" }.sumOf { it.remaining } -
        Store.debts.filter { it.dir == "owe" }.sumOf { it.remaining }

    val upcoming = (commits.map { Upcoming(it.dueDay, it.name, it.amount, false) } +
        debtsDue.map { Upcoming(it.dueDay ?: d, it.name, it.monthly ?: 0.0, true) }).sortedBy { it.day }

    return Summary(
        income = income, spent = spent, committedLeft = committedLeft, reserved = reserved, pool = pool,
        free = free, safeToday = safeToday, daysLeft = daysLeft,
        savingsRate = if (income > 0) (income - spent) / income else null,
        emergencyMonths = emergencyMonths, emergencyBase = emergencyBase, netWorth = netWorth,
        balance = Store.balance, upcoming = upcoming, avgExpenses = avgExp, baselineIncome = baseline,
        regularExpected = regExpected, monthlyFree = monthlyFree, needsReview = month.count { it.needsReview },
    )
}
