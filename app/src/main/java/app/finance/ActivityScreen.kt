package app.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

@Composable
fun ActivityScreen(onBack: () -> Unit, onChanged: () -> Unit) {
    val co = rememberCoroutineScope()
    var month by remember { mutableStateOf(YearMonth.now(ZONE)) }
    var txs by remember { mutableStateOf(listOf<Tx>()) }
    var prevSpent by remember { mutableStateOf(0.0) }
    var onlyReview by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Tx?>(null) }
    var bump by remember { mutableStateOf(0) }
    var err by remember { mutableStateOf<String?>(null) }

    fun range(m: YearMonth) = m.atDay(1).atStartOfDay(ZONE).toInstant() to m.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant()

    LaunchedEffect(month, bump, Store.version) {
        try {
            val (a, b) = range(month)
            txs = Api.txs(a, b)
            val (pa, pb) = range(month.minusMonths(1))
            prevSpent = Api.txs(pa, pb).filter { it.type == "expense" }.sumOf { it.amount }
            err = null
        } catch (e: Exception) { err = t("ما في اتصال", "No connection") }
    }

    val shown = if (onlyReview) txs.filter { it.needsReview } else txs
    val income = txs.filter { it.type == "income" }.sumOf { it.amount }
    val spent = txs.filter { it.type == "expense" }.sumOf { it.amount }
    val monthName = month.month.getDisplayName(JTextStyle.FULL, if (Lang.isAr) Locale("ar") else Locale.ENGLISH) + " " + month.year

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = t("رجوع", "Back")) }
            Text(t("العمليات", "Activity"), Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { month = month.minusMonths(1) }) { Text(if (Lang.isAr) "›" else "‹", fontSize = 20.sp) }
            Text(monthName, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { month = month.plusMonths(1) }) { Text(if (Lang.isAr) "‹" else "›", fontSize = 20.sp) }
        }
        err?.let { Text(it, color = C.coral) }
        Panel {
            Text(t("دخل: ", "Income: ") + money(income) + " " + cur(), color = C.good)
            Text(t("مصروف: ", "Spent: ") + money(spent) + " " + cur(), color = C.coral)
            if (prevSpent > 0) {
                val delta = (spent - prevSpent) / prevSpent
                Text(
                    t("مقارنة بالشهر السابق: ", "Vs last month: ") + (if (delta >= 0) "+" else "") + pct(delta),
                    color = if (delta > 0.1) C.coral else C.mute, fontSize = 13.sp,
                )
            }
        }
        val budgeted = Store.cats.filter { it.kind == "expense" && (it.budget ?: 0.0) > 0 }
        if (budgeted.isNotEmpty()) {
            Panel {
                H2(t("الميزانيات", "Budgets"))
                budgeted.forEach { c ->
                    val sp = txs.filter { it.type == "expense" && it.categoryId == c.id }.sumOf { it.amount }
                    val b = c.budget ?: 0.0
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("${c.label}: ${money(sp)} / ${money(b)}", fontSize = 13.sp, color = if (sp > b) C.coral else C.ink)
                        Bar((sp / b).toFloat(), if (sp > b) C.coral else C.green, Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(t("الكل", "All"), !onlyReview, { onlyReview = false })
            Pill(t("تحتاج مراجعة", "Needs review"), onlyReview, { onlyReview = true })
        }
        Panel {
            if (shown.isEmpty()) Text(t("ما في عمليات.", "No transactions."), color = C.mute)
            shown.forEach { TxRow(it) { editing = it } }
        }
    }

    editing?.let { tx ->
        var rememberMerchant by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(txTitle(tx)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text((if (tx.type == "income") "+" else "-") + money(tx.amount) + " " + cur(), fontWeight = FontWeight.Bold)
                    tx.note?.let { Text(it, fontSize = 12.sp, color = C.mute) }
                    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(t("عائلي", "Family"), tx.scope == "family", {
                            co.launch { try { Api.update("transactions", tx.id, JSONObject().put("scope", "family")); editing = null; bump++; onChanged() } catch (e: Exception) { err = t("ما انحفظ", "Could not save") } }
                        })
                        Pill(t("شخصي", "Personal"), tx.scope == "personal", {
                            co.launch { try { Api.update("transactions", tx.id, JSONObject().put("scope", "personal")); editing = null; bump++; onChanged() } catch (e: Exception) { err = t("ما انحفظ", "Could not save") } }
                        })
                    }
                    if (!tx.merchant.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(rememberMerchant, { rememberMerchant = it })
                            Text(t("تذكر هالتاجر", "Remember this merchant"))
                        }
                    }
                    Store.cats.filter { it.kind == tx.type }.forEach { c ->
                        TextButton(onClick = {
                            co.launch {
                                try { Api.setCategory(tx, c.id, rememberMerchant); editing = null; bump++; onChanged() }
                                catch (e: Exception) { err = t("ما انحفظ", "Could not save") }
                            }
                        }) { Text(c.label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    co.launch {
                        try { Api.remove("transactions", tx.id); editing = null; bump++; onChanged() }
                        catch (e: Exception) { err = t("ما انحذف", "Could not delete") }
                    }
                }) { Text(t("حذف", "Delete"), color = C.coral) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(t("إغلاق", "Close")) } },
        )
    }
}
