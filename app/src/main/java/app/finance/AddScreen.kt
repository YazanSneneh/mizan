package app.finance

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun AddScreen(onClose: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    var type by remember { mutableStateOf("expense") }
    var amount by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf<Long?>(null) }
    var method by remember { mutableStateOf("cash") }
    var spendScope by remember { mutableStateOf("family") }
    var srcId by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (said != null) {
            val text = Parser.normalize(said)
            Regex("[0-9]+(?:[.,][0-9]+)?").find(text)?.value?.let { amount = it.replace(',', '.') }
            val isIncome = Regex("(?i)salary|income|received|راتب|دخل|استلمت|قبضت").containsMatchIn(text)
            type = if (isIncome) "income" else "expense"
            val low = text.lowercase()
            catId = Store.cats.firstOrNull { it.kind == type && (low.contains(it.nameAr) || (it.nameEn != null && low.contains(it.nameEn.lowercase()))) }?.id
            note = said
        }
    }

    val cats = Store.cats.filter { it.kind == type }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("عملية جديدة", "New transaction"), Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = t("إغلاق", "Close")) }
            }
            Seg(listOf(t("مصروف", "Expense"), t("دخل", "Income")), if (type == "expense") 0 else 1) {
                type = if (it == 0) "expense" else "income"; catId = null
            }
            OutlinedTextField(
                value = amount, onValueChange = { amount = it },
                textStyle = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                placeholder = { Text("0.000", Modifier.fillMaxWidth(), fontSize = 40.sp, textAlign = TextAlign.Center, color = C.mute) },
                suffix = { Text(cur()) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            H2(t("الفئة", "Category"))
            cats.chunked(3).forEach { rowCats ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowCats.forEach { c -> Pill(c.label, catId == c.id, { catId = if (catId == c.id) null else c.id }, Modifier.weight(1f)) }
                    repeat(3 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            if (type == "expense") {
                H2(t("طريقة الدفع", "Payment method"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("card", "cliq", "cash").forEach { m -> Pill(methodLabel(m), method == m, { method = m }, Modifier.weight(1f)) }
                }
                H2(t("لمين المصروف", "Spent for"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(t("عائلي", "Family"), spendScope == "family", { spendScope = "family" }, Modifier.weight(1f))
                    Pill(t("شخصي", "Personal"), spendScope == "personal", { spendScope = "personal" }, Modifier.weight(1f))
                }
            } else if (Store.sources.isNotEmpty()) {
                H2(t("مصدر الدخل", "Income source"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Store.sources.take(3).forEach { s -> Pill(s.name, srcId == s.id, { srcId = if (srcId == s.id) null else s.id }, Modifier.weight(1f)) }
                }
            }

            OutlinedTextField(
                value = note, onValueChange = { note = it }, label = { Text(t("ملاحظة (اختياري)", "Note (optional)")) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            err?.let { Text(it, color = C.coral) }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White)
                    .border(1.dp, C.line, CircleShape).clickable {
                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.isAr) "ar-JO" else "en-US")
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, t("مثلاً: 12.5 بقالة", "e.g. 12.5 groceries"))
                        try { voice.launch(i) } catch (e: ActivityNotFoundException) {
                            err = t("التسجيل الصوتي غير متوفر على جوالك", "Voice input is not available on this phone")
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { NavIcon("mic", C.green) }
            BigButton(
                t("حفظ", "Save"),
                onClick = {
                    val v = amount.toNum()
                    if (v == null || v <= 0) { err = t("اكتب مبلغ صحيح", "Enter a valid amount"); return@BigButton }
                    busy = true
                    co.launch {
                        try {
                            Api.addTx(
                                NewTx(
                                    amount = v, type = type, categoryId = catId, note = note.ifBlank { null },
                                    method = if (type == "expense") method else "other",
                                    scope = spendScope, sourceId = if (type == "income") srcId else null,
                                )
                            )
                            onSaved()
                        } catch (e: Exception) { err = t("ما انحفظ: ", "Could not save: ") + (e.message ?: "") }
                        busy = false
                    }
                },
                enabled = !busy, modifier = Modifier.weight(1f),
            )
        }
    }
}
