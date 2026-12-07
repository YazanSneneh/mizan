package app.finance

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private fun numStr(v: Double?): String = if (v == null) "" else if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

@Composable
private fun Section(title: String, addLabel: String?, onAdd: () -> Unit, content: @Composable () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { H2(title) }
            if (addLabel != null) TextButton(onClick = onAdd) { Text(addLabel, color = C.green) }
        }
        content()
    }
}

@Composable
private fun RowLine(title: String, sub: String, trailing: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = C.mute)
        }
        if (trailing.isNotEmpty()) Text(trailing, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onChanged: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    var form by remember { mutableStateOf<FormSpec?>(null) }
    val v = Store.version

    fun openingSpec() = FormSpec(
        t("الرصيد الافتتاحي", "Opening balance"),
        listOf(Field("v", t("رصيدك الآن في البنك والكاش", "Your bank and cash right now"), FK.Number, initial = numStr(Store.opening))),
        onSave = { m -> Api.setOpening((m["v"] ?: "").toNum() ?: 0.0) },
    )

    fun sourceSpec(x: Source?) = FormSpec(
        t("مصدر دخل", "Income source"),
        listOf(
            Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
            Field("kind", t("النوع", "Type"), FK.Choice, listOf("regular" to t("ثابت", "Regular"), "occasional" to t("إضافي", "Occasional")), x?.kind ?: "regular"),
            Field("expected", t("المبلغ المتوقع شهرياً", "Expected per month"), FK.Number, initial = numStr(x?.expected)),
            Field("day", t("يوم الراتب (اختياري)", "Pay day (optional)"), FK.Number, initial = numStr(x?.payDay?.toDouble())),
        ),
        onSave = { m ->
            val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("دخل", "Income") }).put("kind", m["kind"] ?: "regular")
                .put("expected", (m["expected"] ?: "").toNum() ?: 0.0).put("pay_day", (m["day"] ?: "").toNum()?.toInt() ?: JSONObject.NULL)
            if (x == null) Api.insert("income_sources", body) else Api.update("income_sources", x.id, body)
        },
        onDelete = if (x == null) null else ({ Api.remove("income_sources", x.id); Unit }),
    )

    fun commitmentSpec(x: Commitment?) = FormSpec(
        t("دفعة ثابتة", "Fixed payment"),
        listOf(
            Field("name", t("الاسم (إيجار، إنترنت، قسط سيارة…)", "Name (rent, internet, car installment…)"), initial = x?.name ?: ""),
            Field("amount", t("المبلغ", "Amount"), FK.Number, initial = numStr(x?.amount)),
            Field("day", t("يوم الدفع (1-31)", "Due day (1-31)"), FK.Number, initial = numStr(x?.dueDay?.toDouble())),
            Field("method", t("طريقة الدفع", "Payment method"), FK.Choice, listOf("card", "cliq", "cash").map { it to methodLabel(it) }, x?.method ?: "card"),
        ),
        onSave = { m ->
            val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("دفعة", "Payment") }).put("amount", (m["amount"] ?: "").toNum() ?: 0.0)
                .put("due_day", ((m["day"] ?: "").toNum()?.toInt() ?: 1).coerceIn(1, 31)).put("payment_method", m["method"] ?: "card")
            if (x == null) Api.insert("commitments", body) else Api.update("commitments", x.id, body)
        },
        onDelete = if (x == null) null else ({ Api.remove("commitments", x.id); Unit }),
    )

    fun goalSpec(x: Goal?) = FormSpec(
        t("هدف ادخار", "Savings goal"),
        listOf(
            Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
            Field("kind", t("النوع", "Type"), FK.Choice, listOf("emergency" to t("طوارئ", "Emergency"), "savings" to t("ادخار", "Savings"), "car" to t("سيارة", "Car"), "other" to t("آخر", "Other")), x?.kind ?: "savings"),
            Field("target", t("المبلغ المستهدف", "Target amount"), FK.Number, initial = numStr(x?.target)),
            Field("saved", t("الموفّر حتى الآن", "Saved so far"), FK.Number, initial = numStr(x?.saved)),
            Field("date", t("تاريخ الهدف (YYYY-MM-DD، اختياري)", "Target date (YYYY-MM-DD, optional)"), initial = x?.targetDate ?: ""),
        ),
        onSave = { m ->
            val date = (m["date"] ?: "").trim()
            val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("هدف", "Goal") }).put("kind", m["kind"] ?: "savings")
                .put("target", (m["target"] ?: "").toNum() ?: 0.0).put("saved", (m["saved"] ?: "").toNum() ?: 0.0)
                .put("target_date", if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) date else JSONObject.NULL)
            if (x == null) Api.insert("goals", body) else Api.update("goals", x.id, body)
        },
        onDelete = if (x == null) null else ({ Api.remove("goals", x.id); Unit }),
    )

    fun investSpec(x: Invest?) = FormSpec(
        t("استثمار", "Investment"),
        listOf(
            Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
            Field("contributed", t("إجمالي ما استثمرته", "Total contributed"), FK.Number, initial = numStr(x?.contributed)),
            Field("value", t("القيمة الحالية", "Current value"), FK.Number, initial = numStr(x?.value)),
        ),
        onSave = { m ->
            val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("استثمار", "Investment") })
                .put("contributed", (m["contributed"] ?: "").toNum() ?: 0.0).put("current_value", (m["value"] ?: "").toNum() ?: 0.0)
            if (x == null) Api.insert("investments", body) else Api.update("investments", x.id, body)
        },
        onDelete = if (x == null) null else ({ Api.remove("investments", x.id); Unit }),
    )

    fun budgetSpec(): FormSpec {
        val cats = Store.cats.filter { it.kind == "expense" }
        return FormSpec(
            t("الميزانية الشهرية لكل فئة", "Monthly budget per category"),
            cats.map { Field(it.id.toString(), it.label, FK.Number, initial = numStr(it.budget)) },
            onSave = { m ->
                cats.forEach { c ->
                    val nv = (m[c.id.toString()] ?: "").toNum()
                    if (nv != c.budget) Api.update("categories", c.id, JSONObject().put("monthly_budget", nv ?: JSONObject.NULL))
                }
            },
        )
    }

    val ym = YearMonth.now(ZONE)
    val carIds = Store.cats.filter { it.tag == "car" }.map { it.id }.toSet()
    val carTx = Store.window.filter { it.type == "expense" && it.categoryId in carIds }
    val carMonth = carTx.filter { YearMonth.from(txDate(it)) == ym }.sumOf { it.amount }
    val car3 = carTx.sumOf { it.amount }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = t("رجوع", "Back")) }
            Text(t("الإعدادات", "Settings"), Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Store.error?.let { Text(it, color = C.coral, fontSize = 13.sp) }

        Section(t("اللغة", "Language"), null, {}) {
            Seg(listOf("العربية", "English"), if (Lang.isAr) 0 else 1) { Lang.set(ctx, it == 0) }
        }

        Section(t("الرصيد الافتتاحي", "Opening balance"), null, {}) {
            RowLine(t("رصيدك عند البداية", "Your starting balance"), t("منه بنحسب فلوسك الفعلية", "Your real balance is calculated from it"), money(Store.opening) + " " + cur()) { form = openingSpec() }
        }

        Section(t("مصادر الدخل", "Income sources"), t("+ إضافة", "+ Add"), { form = sourceSpec(null) }) {
            if (Store.sources.isEmpty()) Text(t("ضيف راتبك ودخل الفريلانس.", "Add your salary and freelance income."), color = C.mute, fontSize = 13.sp)
            Store.sources.forEach { x ->
                RowLine(x.name, (if (x.kind == "regular") t("ثابت", "Regular") else t("إضافي", "Occasional")) + (x.payDay?.let { " · " + t("يوم $it", "day $it") } ?: ""), money(x.expected)) { form = sourceSpec(x) }
            }
        }

        Section(t("الدفعات الثابتة", "Fixed payments"), t("+ إضافة", "+ Add"), { form = commitmentSpec(null) }) {
            if (Store.commitments.isEmpty()) Text(t("إيجار، فواتير، قسط سيارة…", "Rent, bills, car installment…"), color = C.mute, fontSize = 13.sp)
            Store.commitments.forEach { x ->
                RowLine(x.name, t("يوم ${x.dueDay}", "day ${x.dueDay}") + " · " + methodLabel(x.method ?: "card"), money(x.amount)) { form = commitmentSpec(x) }
            }
        }

        Section(t("الميزانيات", "Budgets"), null, {}) {
            RowLine(t("ميزانية كل فئة", "Budget for each category"), t("بتظهر في صفحة العمليات", "Shown on the Activity page"), "") { form = budgetSpec() }
        }

        Section(t("أهداف الادخار", "Savings goals"), t("+ إضافة", "+ Add"), { form = goalSpec(null) }) {
            if (Store.goals.isEmpty()) Text(t("اعمل هدف «صندوق طوارئ» وهدف للسيارة أو أي شي.", "Create an emergency fund goal and others (car, trip…)."), color = C.mute, fontSize = 13.sp)
            Store.goals.forEach { x ->
                val need = x.targetDate?.let { d ->
                    val left = ChronoUnit.MONTHS.between(LocalDate.now(ZONE), LocalDate.parse(d))
                    if (left > 0 && x.target > x.saved) t("يلزم ${money((x.target - x.saved) / left)} شهرياً", "needs ${money((x.target - x.saved) / left)} / month") else null
                }
                Column(Modifier.clickable { form = goalSpec(x) }.padding(vertical = 8.dp)) {
                    Row { Text(x.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Text("${money(x.saved)} / ${money(x.target)}", fontSize = 13.sp) }
                    Bar(if (x.target > 0) (x.saved / x.target).toFloat() else 0f, modifier = Modifier.padding(top = 4.dp))
                    if (need != null) Text(need, fontSize = 12.sp, color = C.mute)
                }
            }
        }

        Section(t("الاستثمارات", "Investments"), t("+ إضافة", "+ Add"), { form = investSpec(null) }) {
            if (Store.invests.isEmpty()) Text(t("سجّل استثماراتك لتظهر في صافي الثروة.", "Record investments so they count in net worth."), color = C.mute, fontSize = 13.sp)
            Store.invests.forEach { x ->
                val gain = x.value - x.contributed
                RowLine(x.name, t("المستثمر ${money(x.contributed)}", "contributed ${money(x.contributed)}"), (if (gain >= 0) "+" else "") + money(gain)) { form = investSpec(x) }
            }
        }

        Section(t("السيارة", "Car"), null, {}) {
            Text(t("هذا الشهر: ", "This month: ") + money(carMonth) + " " + cur(), fontWeight = FontWeight.SemiBold)
            Text(t("آخر 3 شهور: ", "Last 3 months: ") + money(car3) + " " + cur(), color = C.mute, fontSize = 13.sp)
            Text(t("سجّل البنزين والصيانة والتأمين بفئات السيارة، وأضف القسط من الدفعات الثابتة.", "Log fuel, maintenance and insurance under the car categories, and add the installment under fixed payments."), color = C.mute, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }

        Section(t("قراءة إشعارات البنك", "Bank notifications"), null, {}) {
            Text(t("فعّل Mizan ليسجل عملياتك تلقائياً من إشعارات البنك.", "Turn Mizan on so it records your transactions from bank notifications."), fontSize = 13.sp, color = C.mute)
            TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                Text(t("فتح إعدادات الإشعارات", "Open notification access"), color = C.green)
            }
        }

        TextButton(onClick = onLogout) { Text(t("تسجيل الخروج", "Sign out"), color = C.coral) }
    }
    FormHost(form, { form = null }, onChanged)
}
