package app.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.time.YearMonth

private fun ruleSpec(rule: Rule?, applies: String): FormSpec = FormSpec(
    title = t("قاعدة توزيع", "Allocation rule"),
    fields = listOf(
        Field("bucket", t("الوجهة", "Goes to"), FK.Choice, BUCKETS.map { it to bucketLabel(it) }, rule?.bucket ?: "savings"),
        Field("kind", t("النوع", "Type"), FK.Choice, listOf("fixed" to t("مبلغ ثابت", "Fixed amount"), "percent" to t("نسبة %", "Percent %")), rule?.kind ?: "percent"),
        Field("value", t("القيمة", "Value"), FK.Number, initial = rule?.value?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""),
    ),
    onSave = { m ->
        val body = JSONObject().put("applies_to", applies).put("bucket", m["bucket"] ?: "other")
            .put("kind", m["kind"] ?: "percent").put("value", (m["value"] ?: "").toNum() ?: 0.0)
        if (rule == null) Api.insert("allocation_rules", body) else Api.update("allocation_rules", rule.id, body)
    },
    onDelete = if (rule == null) null else ({ Api.remove("allocation_rules", rule.id); Unit }),
)

@Composable
fun PlanScreen(onChanged: () -> Unit) {
    var kind by remember { mutableStateOf("regular") }
    var form by remember { mutableStateOf<FormSpec?>(null) }
    val v = Store.version
    val ym = YearMonth.now(ZONE)
    val month = Store.window.filter { YearMonth.from(txDate(it)) == ym }
    val received = receivedOfKind(month, kind)
    val expected = if (kind == "regular") Store.sources.filter { it.kind == "regular" }.sumOf { it.expected } else 0.0
    val base = if (received > 0) received else expected
    val rules = Store.rules.filter { it.appliesTo == kind }
    val used = rules.sumOf { ruleAmount(it, base) }
    val left = base - used

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(t("توزيع الدخل", "Income plan"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(t("حدد وين بيروح كل دينار بيوصلك: التزامات ثابتة، ادخار، ديون.", "Decide where every dinar you receive goes: fixed obligations, savings, debts."), color = C.mute, fontSize = 13.sp)
        Seg(listOf(t("الدخل الثابت", "Regular"), t("دخل إضافي / فريلانس", "Occasional / freelance")), if (kind == "regular") 0 else 1) {
            kind = if (it == 0) "regular" else "occasional"
        }
        if (base == 0.0) {
            Panel(color = C.mint) {
                Text(t("ما في دخل مسجل لهالنوع بعد.", "No income recorded for this type yet."), fontWeight = FontWeight.SemiBold)
                Text(t("ضيف مصدر دخل (راتب أو فريلانس) ليتم التوزيع.", "Add an income source (salary or freelance) so the plan can split it."), fontSize = 13.sp, color = C.mute)
                TextButton(onClick = { form = sourceSpec(null) }) { Text(t("+ إضافة مصدر دخل", "+ Add income source"), color = C.green) }
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (received > 0) t("وصل هذا الشهر", "Received this month") else t("المتوقع هذا الشهر", "Expected this month"),
                    Modifier.weight(1f), color = C.mute, fontSize = 13.sp,
                )
                Text(money(base) + " " + cur(), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            rules.forEach { r ->
                val amt = ruleAmount(r, base)
                Column(Modifier.clickable { form = ruleSpec(r, kind) }.padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bucketLabel(r.bucket), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text(
                            if (r.kind == "fixed") t("ثابت", "Fixed") else "⁦${r.value.toInt()}%⁩",
                            fontSize = 12.sp, color = C.mute, modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        Text(money(amt), fontWeight = FontWeight.Bold)
                    }
                    Bar(if (base > 0) (amt / base).toFloat() else 0f, modifier = Modifier.padding(top = 4.dp))
                }
            }
            TextButton(onClick = { form = ruleSpec(null, kind) }) { Text(t("+ إضافة قاعدة", "+ Add rule"), color = C.green) }
        }
        Panel(color = if (left < 0) androidx.compose.ui.graphics.Color(0xFFFBE4DE) else C.warnBg) {
            Text(if (left < 0) t("تجاوزت الدخل بـ", "Over by") else t("المتبقي للتوزيع", "Left to allocate"), color = C.mute, fontSize = 13.sp)
            Text(money(left) + " " + cur(), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (left < 0) C.coral else C.ink)
            Text(
                t("وزّعه يدوياً: ادخار إضافي، سداد دين، أو مصروف شخصي.", "Allocate it by hand: extra savings, a debt payment, or personal spending."),
                fontSize = 13.sp, color = C.mute, modifier = Modifier.padding(top = 4.dp),
            )
        }
        Text(
            t("اضغط على أي سطر لتعديله. الدخل الثابت من مصادر الدخل في الإعدادات، وأي دخل ثاني بيحسب إضافي.", "Tap a row to edit it. Regular income comes from the income sources in Settings; anything else counts as occasional."),
            fontSize = 12.sp, color = C.mute,
        )
    }
    FormHost(form, { form = null }, onChanged)
}
