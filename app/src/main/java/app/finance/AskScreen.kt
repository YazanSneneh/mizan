package app.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

data class Answer(val verdict: String, val level: Int, val rows: List<Triple<String, String, Color>>, val advice: String)

private fun months(v: Double) = "⁦" + String.format(Locale.US, "%.1f", v) + "⁩" + t(" شهر", " mo")

private fun answer(q: Int, s: Summary, amount: Double?, src: Source?): Answer {
    val noData = s.baselineIncome <= 0.0
    val none = Answer(t("ما في بيانات كفاية", "Not enough data yet"), 1, emptyList(),
        t("ضيف مصادر دخلك وسجّل عملياتك لشهر على الأقل.", "Add your income sources and log at least a month of transactions."))
    return when (q) {
        0 -> {
            if (amount == null || amount <= 0) return Answer(t("اكتب المبلغ الشهري", "Enter the monthly amount"), 1, emptyList(), "")
            if (noData) return none
            val after = s.monthlyFree - amount
            val level = if (after >= 0.15 * s.baselineIncome) 0 else if (after >= 0) 1 else 2
            val rows = mutableListOf(
                Triple(t("الحر شهرياً الآن", "Free per month now"), money(s.monthlyFree), C.ink),
                Triple(t("بعد المصروف الجديد", "After the new expense"), money(after), if (after < 0) C.coral else C.ink),
            )
            if (s.regularExpected > 0) {
                val regOnly = s.regularExpected - s.avgExpenses - amount
                rows += Triple(t("لو وقف الدخل الإضافي", "If occasional income stops"), money(regOnly), if (regOnly < 0) C.coral else C.ink)
            }
            Answer(
                when (level) { 0 -> t("تقدر، براحة", "Yes, comfortably"); 1 -> t("ممكن، بس الوضع ضيق", "Possible, but tight"); else -> t("ما بتقدر حالياً", "Not at the moment") },
                level, rows,
                when (level) { 0 -> t("بتبقى لك مساحة أمان.", "You keep a safety margin."); 1 -> t("ما بيبقى عندك هامش. فكّر بمبلغ أقل.", "No margin left. Consider a smaller amount."); else -> t("المصروف أكبر من الحر عندك. قلل الالتزامات أو زد الدخل أولاً.", "It exceeds what you have free. Cut commitments or raise income first.") },
            )
        }
        1 -> Answer(
            if (s.free > 0) t("تقدر تصرف بأمان", "You can spend safely") else t("لا يوجد حر هذا الشهر", "Nothing free this month"),
            if (s.free > 0) 0 else 2,
            listOf(
                Triple(t("الحر هذا الشهر", "Free this month"), money(s.free), if (s.free < 0) C.coral else C.ink),
                Triple(t("الآمن لكل يوم", "Safe per day"), money(s.safeToday), C.ink),
                Triple(t("أيام متبقية", "Days left"), "${s.daysLeft}", C.ink),
                Triple(t("التزامات قادمة", "Upcoming commitments"), money(s.committedLeft), C.ink),
                Triple(t("مخصص للادخار", "Set aside for savings"), money(s.reserved), C.ink),
            ),
            t("الحر = الدخل (الواصل والمتوقع) − المصروف − الالتزامات القادمة − المخصص للادخار.", "Free = income (received and expected) − spent − upcoming commitments − savings set aside."),
        )
        2 -> {
            if (noData) return none
            val saved = Store.goals.sumOf { it.saved }
            Answer(
                if (s.monthlyFree > 0) t("بتقدر توفر تقريباً ${money(s.monthlyFree * 12)} د.أ", "You can save about ${money(s.monthlyFree * 12)} JOD") else t("ما في فائض شهري حالياً", "No monthly surplus right now"),
                if (s.monthlyFree > 0) 0 else 2,
                listOf(
                    Triple(t("الحر شهرياً", "Free per month"), money(s.monthlyFree), C.ink),
                    Triple(t("خلال 12 شهر", "Over 12 months"), money(s.monthlyFree * 12), C.ink),
                    Triple(t("موفّر حالياً (أهداف)", "Saved so far (goals)"), money(saved), C.ink),
                ),
                t("مبني على متوسط مصاريفك ودخلك المتوقع.", "Based on your average spending and expected income."),
            )
        }
        3 -> {
            val top = Store.debts.filter { it.dir == "owe" && it.remaining > 0 }.maxByOrNull { it.rate ?: 0.0 }
            val em = s.emergencyMonths ?: 0.0
            if (top == null) return Answer(t("ما عندك ديون", "You have no debts"), 0, emptyList(), t("وجّه الفائض للادخار.", "Put surplus money into savings."))
            val rate = top.rate ?: 0.0
            val gap = 3 * s.avgExpenses - s.emergencyBase
            val rows = listOf(
                Triple(t("تغطية الطوارئ", "Emergency cover"), months(em), if (em < 3) C.coral else C.ink),
                Triple(t("أعلى دين فائدة", "Highest-interest debt"), "${top.name} · ${rate}%", C.ink),
            )
            when {
                em < 3 -> Answer(t("ابنِ صندوق طوارئ أولاً", "Build the emergency fund first"), 1, rows + Triple(t("ناقص لـ 3 أشهر", "Missing for 3 months"), money(gap), C.ink),
                    t("وصّل الطوارئ لـ 3 أشهر، وبعدها سدّد الدين.", "Reach 3 months of cover, then attack the debt."))
                rate >= 8 -> Answer(t("سدّد الدين أولاً", "Pay the debt first"), 0, rows, t("فائدة الدين أعلى من أي عائد ادخار متوقع.", "The debt's interest is higher than a typical savings return."))
                else -> Answer(t("وزّع بين الاثنين", "Split between both"), 0, rows, t("فائدة الدين منخفضة، فاستمر بالقسط العادي وادخر الباقي.", "The interest is low: keep the normal installment and save the rest."))
            }
        }
        4 -> {
            if (src == null) return Answer(t("اختار مصدر الدخل", "Pick an income source"), 1, emptyList(), "")
            val without = s.monthlyFree - src.expected
            val runway = if (without < 0) s.balance / (-without) else null
            Answer(
                if (without >= 0) t("بتكمل بدونه", "You would still be fine") else t("بيصير عندك عجز", "You would run a deficit"),
                if (without >= 0) 0 else 2,
                listOf(
                    Triple(t("الحر الآن", "Free now"), money(s.monthlyFree), C.ink),
                    Triple(t("بدون ${src.name}", "Without ${src.name}"), money(without), if (without < 0) C.coral else C.ink),
                    Triple(t("كم شهر بتكفي فلوسك", "Months your cash lasts"), runway?.let { months(it) } ?: "—", C.ink),
                ),
                if (without < 0) t("جهّز صندوق طوارئ يغطي العجز، أو قلل المصاريف.", "Build an emergency fund that covers the gap, or cut expenses.") else t("وضعك مستقر بدون هذا الدخل.", "Your position holds without this income."),
            )
        }
        else -> {
            if (s.avgExpenses <= 0) return none
            val target = 6 * s.avgExpenses
            val gap = target - s.emergencyBase
            Answer(
                t("الهدف ${money(target)} د.أ (6 أشهر)", "Target ${money(target)} JOD (6 months)"),
                if (gap <= 0) 0 else 1,
                listOf(
                    Triple(t("متوسط المصروف الشهري", "Average monthly spending"), money(s.avgExpenses), C.ink),
                    Triple(t("عندك الآن", "You have now"), money(s.emergencyBase), C.ink),
                    Triple(t("الناقص", "Still needed"), money(if (gap > 0) gap else 0.0), C.ink),
                    Triple(t("للوصول بالوضع الحالي", "To get there at current pace"), if (gap > 0 && s.monthlyFree > 0) months(gap / s.monthlyFree) else "—", C.ink),
                ),
                t("القاعدة المعتادة: 3 إلى 6 أشهر من المصاريف.", "Common rule of thumb: 3 to 6 months of expenses."),
            )
        }
    }
}

@Composable
fun AskScreen() {
    val s = remember(Store.version) { summarize() }
    var q by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("220") }
    var src by remember { mutableStateOf<Source?>(null) }
    val questions = listOf(
        t("هل أقدر أدفع قسط شهري؟", "Can I afford a monthly payment?"),
        t("كم أصرف هذا الشهر بأمان؟", "How much can I safely spend this month?"),
        t("كم أقدر أوفر هالسنة؟", "How much can I save this year?"),
        t("أسدد ديون ولا أدخر؟", "Pay debt or save?"),
        t("لو وقف أحد مصادر دخلي؟", "What if an income source stops?"),
        t("كم لازم صندوق الطوارئ؟", "How big should my emergency fund be?"),
    )
    val a = answer(q, s, amount.toNum(), src)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(t("اسأل ميزان", "Ask Mizan"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(t("اختار سؤال وبجاوبك من أرقامك أنت.", "Pick a question and get an answer from your own numbers."), color = C.mute, fontSize = 13.sp)
        questions.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { i, text -> Pill(text, q == r * 2 + i, { q = r * 2 + i }, Modifier.weight(1f)) }
            }
        }
        if (q == 0) {
            OutlinedTextField(
                value = amount, onValueChange = { amount = it }, label = { Text(t("المبلغ الشهري", "Monthly amount") + " (" + cur() + ")") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (q == 4) {
            if (Store.sources.isEmpty()) Text(t("ضيف مصادر دخلك من الإعدادات أولاً.", "Add your income sources in Settings first."), color = C.mute)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Store.sources.take(3).forEach { x -> Pill(x.name, src?.id == x.id, { src = x }, Modifier.weight(1f)) }
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(when (a.level) { 0 -> C.good; 1 -> C.amber; else -> C.coral })
                Text(a.verdict, Modifier.padding(start = 10.dp), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            a.rows.forEach { (label, value, color) ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = C.mute, fontSize = 14.sp)
                    Text(value, fontWeight = FontWeight.Bold, color = color)
                }
            }
            if (a.advice.isNotEmpty()) Text(a.advice, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        }
        Text(
            t("الأرقام تقديرات مبنية على بياناتك المسجلة وليست نصيحة مالية.", "Figures are estimates from your recorded data, not financial advice."),
            fontSize = 12.sp, color = C.mute,
        )
    }
}
