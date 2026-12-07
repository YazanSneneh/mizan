package app.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlin.math.max

fun debtSpec(d: Debt?): FormSpec = FormSpec(
    title = t("دين", "Debt"),
    fields = listOf(
        Field("name", t("الاسم", "Name"), initial = d?.name ?: ""),
        Field("dir", t("النوع", "Type"), FK.Choice, listOf("owe" to t("عليّ", "I owe"), "owed" to t("لي عند الناس", "Owed to me")), d?.dir ?: "owe"),
        Field("original", t("المبلغ الأصلي", "Original amount"), FK.Number, initial = numStr(d?.original)),
        Field("remaining", t("المتبقي", "Remaining"), FK.Number, initial = numStr(d?.remaining)),
        Field("rate", t("الفائدة السنوية %", "Interest % per year"), FK.Number, initial = numStr(d?.rate)),
        Field("monthly", t("القسط الشهري", "Monthly installment"), FK.Number, initial = numStr(d?.monthly)),
        Field("day", t("يوم الاستحقاق (1-31)", "Due day (1-31)"), FK.Number, initial = numStr(d?.dueDay?.toDouble())),
    ),
    onSave = { m ->
        val original = (m["original"] ?: "").toNum() ?: 0.0
        val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("دين", "Debt") })
            .put("direction", m["dir"] ?: "owe").put("original", original)
            .put("remaining", (m["remaining"] ?: "").toNum() ?: original)
            .put("interest_rate", (m["rate"] ?: "").toNum() ?: JSONObject.NULL)
            .put("monthly_payment", (m["monthly"] ?: "").toNum() ?: JSONObject.NULL)
            .put("due_day", (m["day"] ?: "").toNum()?.toInt() ?: JSONObject.NULL)
        if (d == null) Api.insert("debts", body) else Api.update("debts", d.id, body)
    },
    onDelete = if (d == null) null else ({ Api.remove("debts", d.id); Unit }),
)

private fun paymentSpec(d: Debt): FormSpec = FormSpec(
    title = if (d.dir == "owe") t("تسجيل دفعة", "Record a payment") else t("تسجيل استلام", "Record money received"),
    fields = listOf(Field("amount", t("المبلغ", "Amount"), FK.Number, initial = numStr(d.monthly))),
    onSave = { m ->
        val amt = (m["amount"] ?: "").toNum() ?: 0.0
        if (amt > 0) {
            Api.update("debts", d.id, JSONObject().put("remaining", max(0.0, d.remaining - amt)))
            // keep the bank balance honest: a payment is an expense, money received is income
            val cat = Store.cats.firstOrNull { it.nameEn == if (d.dir == "owe") "Debt payments" else "Other income" }
            Api.addTx(
                NewTx(
                    amount = amt, type = if (d.dir == "owe") "expense" else "income", categoryId = cat?.id,
                    merchant = d.name, method = "other",
                )
            )
        }
    },
)

@Composable
fun DebtsScreen(onChanged: () -> Unit) {
    var form by remember { mutableStateOf<FormSpec?>(null) }
    val v = Store.version
    val owe = Store.debts.filter { it.dir == "owe" }.sortedByDescending { it.rate ?: 0.0 }
    val owed = Store.debts.filter { it.dir == "owed" }
    val firstId = owe.firstOrNull { it.remaining > 0 && (it.rate ?: 0.0) > 0 }?.id

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(t("الديون", "Debts"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(t("سجّل ديونك وميزان بيقول لك أي واحد تسدده أول.", "Record your debts and Mizan tells you which to pay first."), color = C.mute, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(Modifier.weight(1f), pad = 14.dp) {
                Text(t("عليّ", "I owe"), fontSize = 13.sp, color = C.mute)
                Text(money(owe.sumOf { it.remaining }), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.coral)
            }
            Panel(Modifier.weight(1f), pad = 14.dp) {
                Text(t("لي عند الناس", "Owed to me"), fontSize = 13.sp, color = C.mute)
                Text(money(owed.sumOf { it.remaining }), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.good)
            }
        }
        if (Store.debts.isEmpty()) Text(t("ما في ديون مسجلة. ضيف أول دين.", "No debts recorded. Add your first one."), color = C.mute)
        (owe + owed).forEach { d ->
            Panel(pad = 14.dp) {
                Text(d.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    t("المتبقي ${money(d.remaining)} من ${money(d.original)}", "${money(d.remaining)} left of ${money(d.original)}"),
                    fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
                val meta = listOfNotNull(
                    d.rate?.let { t("فائدة $it%", "$it% interest") },
                    d.monthly?.let { t("${money(it)} شهرياً", "${money(it)} / month") },
                    d.dueDay?.let { t("الاستحقاق يوم $it", "due day $it") },
                ).joinToString(" · ")
                if (meta.isNotEmpty()) Text(meta, fontSize = 12.sp, color = C.mute)
                Bar(if (d.original > 0) ((d.original - d.remaining) / d.original).toFloat() else 0f, modifier = Modifier.padding(vertical = 8.dp))
                if (d.id == firstId) {
                    Text(t("الأعلى فائدة · سدّده أولاً", "Highest interest · pay first"), color = C.coral, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row {
                    TextButton(onClick = { form = paymentSpec(d) }) {
                        Text(if (d.dir == "owe") t("تسجيل دفعة", "Record payment") else t("تسجيل استلام", "Record received"), color = C.green)
                    }
                    TextButton(onClick = { form = debtSpec(d) }) { Text(t("تعديل", "Edit"), color = C.mute) }
                }
            }
        }
        TextButton(onClick = { form = debtSpec(null) }) { Text(t("+ إضافة دين", "+ Add debt"), color = C.green) }
    }
    FormHost(form, { form = null }, onChanged)
}
