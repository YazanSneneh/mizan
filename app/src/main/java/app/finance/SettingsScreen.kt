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
