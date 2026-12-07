package app.finance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

object C {
    val bg = Color(0xFFF6F4EF)
    val ink = Color(0xFF14231F)
    val mute = Color(0xFF5B6762)
    val line = Color(0xFFE6E2D8)
    val green = Color(0xFF0E4D41)
    val good = Color(0xFF1B7F5C)
    val amber = Color(0xFFE0A526)
    val coral = Color(0xFFB3432D)
    val mint = Color(0xFFDDEFE7)
    val seg = Color(0xFFEAE6DB)
    val warnBg = Color(0xFFFFF6DD)
    val warnLine = Color(0xFFF0DFA8)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.green, onPrimary = Color.White, background = C.bg, surface = C.bg,
            onSurface = C.ink, secondary = C.good, error = C.coral,
        ),
        content = content,
    )
}

/** 1,234.500 with the digits kept left-to-right inside Arabic text. */
fun money(v: Double): String = "⁦" + String.format(Locale.US, "%,.3f", v) + "⁩"
fun cur(): String = t("د.أ", "JOD")
fun pct(v: Double): String = "⁦" + String.format(Locale.US, "%.0f%%", v * 100) + "⁩"
fun String.toNum(): Double? = Parser.normalize(this).replace(',', '.').trim().toDoubleOrNull()

@Composable
fun Panel(
    modifier: Modifier = Modifier, pad: Dp = 16.dp, color: Color = Color.White,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(color).border(BorderStroke(1.dp, C.line), shape).padding(pad),
        content = content,
    )
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.clip(shape).background(if (selected) C.mint else Color.White)
            .border(BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) C.green else C.line), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = if (selected) C.green else C.ink, fontSize = 13.sp, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun Seg(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.seg).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) Color.White else Color.Transparent).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) C.ink else C.mute)
            }
        }
    }
}

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(containerColor = C.green, contentColor = Color.White),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun H2(text: String) = Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = C.ink)

@Composable
fun Bar(frac: Float, color: Color = C.green, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.seg)) {
        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
fun Dot(color: Color) = Box(Modifier.size(8.dp).clip(CircleShape).background(color))

@Composable
fun NavIcon(kind: String, color: Color, dp: Dp = 24.dp) {
    Canvas(Modifier.size(dp)) {
        val s = this.size.width / 24f
        val w = 1.8f * s
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            "home" -> {
                val p = Path().apply {
                    moveTo(3 * s, 11 * s); lineTo(12 * s, 3 * s); lineTo(21 * s, 11 * s); lineTo(21 * s, 20 * s)
                    lineTo(15 * s, 20 * s); lineTo(15 * s, 14 * s); lineTo(9 * s, 14 * s); lineTo(9 * s, 20 * s)
                    lineTo(3 * s, 20 * s); close()
                }
                drawPath(p, color, style = st)
            }
            "plan" -> {
                drawCircle(color, radius = 9 * s, center = Offset(12 * s, 12 * s), style = st)
                drawLine(color, Offset(12 * s, 3 * s), Offset(12 * s, 12 * s), w, StrokeCap.Round)
                drawLine(color, Offset(12 * s, 12 * s), Offset(21 * s, 12 * s), w, StrokeCap.Round)
            }
            "debts" -> {
                drawRoundRect(color, topLeft = Offset(3 * s, 6 * s), size = Size(18 * s, 14 * s), cornerRadius = CornerRadius(2 * s), style = st)
                drawLine(color, Offset(3 * s, 10 * s), Offset(21 * s, 10 * s), w, StrokeCap.Round)
            }
            "ask" -> {
                val p = Path().apply {
                    moveTo(12 * s, 3 * s); lineTo(13.8f * s, 8.2f * s); lineTo(19 * s, 10 * s); lineTo(13.8f * s, 11.8f * s)
                    lineTo(12 * s, 17 * s); lineTo(10.2f * s, 11.8f * s); lineTo(5 * s, 10 * s); lineTo(10.2f * s, 8.2f * s); close()
                }
                drawPath(p, color, style = st)
            }
            "mic" -> {
                drawRoundRect(color, topLeft = Offset(9 * s, 3 * s), size = Size(6 * s, 11 * s), cornerRadius = CornerRadius(3 * s), style = st)
                drawArc(color, 0f, 180f, false, topLeft = Offset(5 * s, 4 * s), size = Size(14 * s, 14 * s), style = st)
                drawLine(color, Offset(12 * s, 18 * s), Offset(12 * s, 21 * s), w, StrokeCap.Round)
            }
            "plus" -> {
                drawLine(color, Offset(12 * s, 5 * s), Offset(12 * s, 19 * s), 2.2f * s, StrokeCap.Round)
                drawLine(color, Offset(5 * s, 12 * s), Offset(19 * s, 12 * s), 2.2f * s, StrokeCap.Round)
            }
        }
    }
}

// ------------------------------------------------------------------ generic form dialog

enum class FK { Text, Number, Choice }

data class Field(
    val key: String, val label: String, val kind: FK = FK.Text,
    val options: List<Pair<String, String>> = emptyList(), val initial: String = "",
)

class FormSpec(
    val title: String, val fields: List<Field>,
    val onSave: suspend (Map<String, String>) -> Unit,
    val onDelete: (suspend () -> Unit)? = null,
)

@Composable
fun FormDialog(
    title: String, fields: List<Field>, onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null, onSave: (Map<String, String>) -> Unit,
) {
    val values = remember { mutableStateMapOf<String, String>().also { m -> fields.forEach { m[it.key] = it.initial } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEach { f ->
                    if (f.kind == FK.Choice) {
                        Text(f.label, fontSize = 12.sp, color = C.mute)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            f.options.forEach { (v, l) -> Pill(l, values[f.key] == v, { values[f.key] = v }) }
                        }
                    } else {
                        OutlinedTextField(
                            value = values[f.key] ?: "", onValueChange = { values[f.key] = it },
                            label = { Text(f.label) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = if (f.kind == FK.Number) KeyboardType.Decimal else KeyboardType.Text),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(values.toMap()) }) { Text(t("حفظ", "Save")) } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(t("حذف", "Delete"), color = C.coral) }
                TextButton(onClick = onDismiss) { Text(t("إغلاق", "Close")) }
            }
        },
    )
}

/** Shows a FormSpec as a dialog; runs its save/delete off the UI thread, then refreshes everything. */
@Composable
fun FormHost(spec: FormSpec?, close: () -> Unit, after: () -> Unit) {
    val co = rememberCoroutineScope()
    if (spec != null) {
        FormDialog(
            title = spec.title, fields = spec.fields, onDismiss = close,
            onDelete = spec.onDelete?.let { del ->
                {
                    co.launch {
                        try { del(); close(); after() } catch (e: Exception) { Store.error = t("ما انحذف: ", "Could not delete: ") + (e.message ?: "") }
                    }
                    Unit
                }
            },
            onSave = { m ->
                co.launch {
                    try { spec.onSave(m); close(); after() } catch (e: Exception) { Store.error = t("ما انحفظ: ", "Could not save: ") + (e.message ?: "") }
                }
            },
        )
    }
}
