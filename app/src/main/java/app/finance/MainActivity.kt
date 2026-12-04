@file:OptIn(ExperimentalMaterial3Api::class)

package app.finance

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Api.init(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Surface(Modifier.fillMaxSize()) { Root() }
                }
            }
        }
    }
}

private fun fmt(v: Double) = String.format(Locale.US, "%.3f", v)
private val Green = Color(0xFF2E7D32)
private val Red = Color(0xFFC62828)

@Composable
fun Root() {
    var loggedIn by remember { mutableStateOf(Api.loggedIn) }
    if (loggedIn) Home(onLogout = { Api.logout(); loggedIn = false })
    else Login(onDone = { loggedIn = true })
}

@Composable
fun Login(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("مصاريفي", style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(email, { email = it }, label = { Text("الإيميل") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        OutlinedTextField(pass, { pass = it }, label = { Text("كلمة السر") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        err?.let { Text(it, color = Red, modifier = Modifier.padding(top = 8.dp)) }
        Button(
            onClick = {
                busy = true
                scope.launch {
                    try { Api.signIn(email.trim(), pass); onDone() }
                    catch (e: Exception) { err = e.message ?: "خطأ" }
                    busy = false
                }
            },
            enabled = !busy && email.isNotBlank() && pass.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) { Text("دخول") }
    }
}

@Composable
fun Home(onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var month by remember { mutableStateOf(YearMonth.now(ZONE)) }
    var cats by remember { mutableStateOf(listOf<Category>()) }
    var txs by remember { mutableStateOf(listOf<Tx>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Tx?>(null) }
    var showBudgets by remember { mutableStateOf(false) }

    var amountText by remember { mutableStateOf("") }
    var pickedCat by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(month, reload) {
        try {
            Api.flush()
            Api.ensureDefaults()
            cats = Api.categories()
            txs = Api.transactions(month)
            error = null
        } catch (e: ApiException) {
            if (e.code == 401) onLogout() else error = "خطأ ${e.code}"
        } catch (e: Exception) {
            error = "ما في اتصال"
        }
    }

    val income = txs.filter { it.type == "income" }.sumOf { it.amount }
    val spent = txs.filter { it.type == "expense" }.sumOf { it.amount }
    val budgetTotal = cats.filter { it.kind == "expense" }.sumOf { it.budget ?: 0.0 }
    val today = LocalDate.now(ZONE)
    val daysLeft = if (month == YearMonth.from(today)) month.lengthOfMonth() - today.dayOfMonth + 1 else 0
    val left = budgetTotal - spent

    fun add(type: String) {
        val v = amountText.replace(',', '.').toDoubleOrNull() ?: return
        if (v <= 0) return
        scope.launch {
            try {
                Api.addTx(v, type, pickedCat)
                amountText = ""; pickedCat = null; reload++
            } catch (e: Exception) { error = "ما انحفظ" }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ month = month.minusMonths(1) }) { Text("›") }
                Text("${month.year}-${"%02d".format(month.monthValue)}",
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton({ month = month.plusMonths(1) }) { Text("‹") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("دخل: ${fmt(income)}", color = Green)
                    Text("مصروف: ${fmt(spent)}", color = Red)
                    Text("الصافي: ${fmt(income - spent)}", fontWeight = FontWeight.Bold)
                    if (budgetTotal > 0) {
                        Text("المتبقي من الميزانية: ${fmt(left)}",
                            color = if (left < 0) Red else Color.Unspecified)
                        if (daysLeft > 0 && left > 0) Text("مسموح لك باليوم: ${fmt(left / daysLeft)}")
                    }
                    error?.let { Text(it, color = Red) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        amountText, { amountText = it }, label = { Text("المبلغ") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(cats) { c ->
                            FilterChip(
                                selected = pickedCat == c.id,
                                onClick = { pickedCat = if (pickedCat == c.id) null else c.id },
                                label = { Text(c.name) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ add("expense") }, Modifier.weight(1f)) { Text("مصروف") }
                        OutlinedButton({ add("income") }, Modifier.weight(1f)) { Text("دخل") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ showBudgets = true }) { Text("الميزانيات") }
                OutlinedButton({
                    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }) { Text("قراءة إشعارات البنك") }
                TextButton(onLogout) { Text("خروج") }
            }
        }
        if (budgetTotal > 0) {
            val bySpent = txs.filter { it.type == "expense" }.groupBy { it.categoryId }
                .mapValues { e -> e.value.sumOf { it.amount } }
            items(cats.filter { it.kind == "expense" && (it.budget ?: 0.0) > 0 }) { c ->
                val s = bySpent[c.id] ?: 0.0
                Text("${c.name}: ${fmt(s)} / ${fmt(c.budget ?: 0.0)}",
                    color = if (s > (c.budget ?: 0.0)) Red else Color.Unspecified)
            }
        }
        items(txs, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth().clickable { editing = t }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.merchant ?: t.categoryName ?: "—", fontWeight = FontWeight.Medium)
                        Text(
                            (t.categoryName ?: "بدون فئة") + " · " + t.occurredAt.take(10) +
                                if (t.needsReview) "  ⚠ راجعها" else "",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        (if (t.type == "income") "+" else "-") + fmt(t.amount),
                        color = if (t.type == "income") Green else Red,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        item { Text("", Modifier.padding(24.dp)) }
    }

    editing?.let { t ->
        var rememberMerchant by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(t.merchant ?: "عملية ${fmt(t.amount)}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    t.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (!t.merchant.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(rememberMerchant, { rememberMerchant = it })
                            Text("تذكر هالتاجر")
                        }
                    }
                    cats.filter { it.kind == t.type }.forEach { c ->
                        TextButton({
                            scope.launch {
                                try { Api.setCategory(t, c.id, rememberMerchant); editing = null; reload++ }
                                catch (e: Exception) { error = "ما انحفظ" }
                            }
                        }) { Text(c.name) }
                    }
                }
            },
            confirmButton = {
                TextButton({
                    scope.launch {
                        try { Api.deleteTx(t.id); editing = null; reload++ }
                        catch (e: Exception) { error = "ما انحذف" }
                    }
                }) { Text("حذف", color = Red) }
            },
            dismissButton = { TextButton({ editing = null }) { Text("إغلاق") } },
        )
    }

    if (showBudgets) {
        val edits = remember { mutableStateOf(cats.filter { it.kind == "expense" }.associate { it.id to (it.budget?.let(::fmt) ?: "") }) }
        AlertDialog(
            onDismissRequest = { showBudgets = false },
            title = { Text("الميزانية الشهرية") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    cats.filter { it.kind == "expense" }.forEach { c ->
                        OutlinedTextField(
                            edits.value[c.id].orEmpty(),
                            { edits.value = edits.value + (c.id to it) },
                            label = { Text(c.name) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton({
                    scope.launch {
                        try {
                            edits.value.forEach { (id, s) -> Api.setBudget(id, s.replace(',', '.').toDoubleOrNull()) }
                            showBudgets = false; reload++
                        } catch (e: Exception) { error = "ما انحفظ" }
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton({ showBudgets = false }) { Text("إغلاق") } },
        )
    }
}
