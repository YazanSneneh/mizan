package app.finance

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.max

fun txTitle(tx: Tx): String = tx.merchant ?: Store.cat(tx.categoryId)?.label ?: "—"

fun txSubtitle(tx: Tx): String {
    val cat = Store.cat(tx.categoryId)?.label ?: t("بدون فئة", "No category")
    val scopeL = if (tx.scope == "personal") t("شخصي", "Personal") else t("عائلي", "Family")
    return "$cat · ${tx.occurredAt.take(10)} · ${methodLabel(tx.method)} · $scopeL" +
        if (tx.needsReview) "  ⚠" else ""
}

@Composable
fun TxRow(tx: Tx, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(txTitle(tx), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.ink)
            Text(txSubtitle(tx), fontSize = 12.sp, color = C.mute)
        }
        Text(
            (if (tx.type == "income") "+" else "-") + money(tx.amount),
            fontWeight = FontWeight.Bold, color = if (tx.type == "income") C.good else C.coral,
        )
    }
}

@Composable
class Step(
    val title: String, val desc: String, val done: Boolean, val optional: Boolean,
    val action: () -> Unit, val skip: (() -> Unit)? = null,
)

@Composable
fun HomeScreen(onActivity: () -> Unit, onSettings: () -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val ui = remember { ctx.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var form by remember { mutableStateOf<FormSpec?>(null) }
    var skipDebts by remember { mutableStateOf(ui.getBoolean("skip_debts", false)) }
    var skipNotif by remember { mutableStateOf(ui.getBoolean("skip_notif", false)) }
    var resumes by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumes++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val notifOn = remember(resumes) { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) }

    val steps = listOf(
        Step(
            t("رصيدك الآن", "Your balance today"),
            t("كم عندك بالبنك والكاش اليوم؟ منه بنحسب فلوسك الفعلية.", "How much do you hold in the bank and cash today? Your real balance is calculated from it."),
            Store.opening != 0.0 || Store.window.isNotEmpty(), false, { form = openingSpec() },
        ),
        Step(
            t("مصادر دخلك", "Your income"),
            t("ضيف راتبك ودخل الفريلانس والمبلغ المتوقع شهرياً.", "Add your salary and freelance income with the amount you expect each month."),
            Store.sources.isNotEmpty(), false, { form = sourceSpec(null) },
        ),
        Step(
            t("دفعاتك الثابتة", "Your fixed payments"),
            t("الإيجار، الفواتير، قسط السيارة… وبأي يوم بالشهر بتنخصم.", "Rent, bills, car installment… and the day of the month each is due."),
            Store.commitments.isNotEmpty(), false, { form = commitmentSpec(null) },
        ),
        Step(
            t("ديونك (اختياري)", "Your debts (optional)"),
            t("سجل ما عليك وما لك لنقول لك أي دين تسدد أول.", "Record what you owe and are owed so Mizan can tell you which to pay first."),
            Store.debts.isNotEmpty() || skipDebts, true, { form = debtSpec(null) },
            { ui.edit().putBoolean("skip_debts", true).apply(); skipDebts = true },
        ),
        Step(
            t("قراءة إشعارات البنك (اختياري)", "Read bank notifications (optional)"),
            t("فعّل ميزان لتتسجل عملياتك تلقائياً من إشعارات البنك.", "Turn Mizan on so your transactions are recorded from bank notifications."),
            notifOn || skipNotif, true, { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            { ui.edit().putBoolean("skip_notif", true).apply(); skipNotif = true },
        ),
    )
    val requiredDone = steps.filter { !it.optional }.all { it.done }
    val firstUndone = steps.firstOrNull { !it.done }
    val s = remember(Store.version) { summarize() }
    val ym = YearMonth.now(ZONE)
    val monthName = ym.month.getDisplayName(JTextStyle.FULL, if (Lang.isAr) Locale("ar") else Locale.ENGLISH) + " " + ym.year

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mizan", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = C.green)
                Text(monthName, fontSize = 13.sp, color = C.mute)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = t("الإعدادات", "Settings"), tint = C.ink) }
        }

        Store.error?.let { Text(it, color = C.coral, fontSize = 13.sp) }

        if (firstUndone != null) {
            Panel(color = C.mint) {
                Text(t("جهّز ميزان", "Set up Mizan"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = C.green)
                Text(
                    t("${steps.count { it.done }} من ${steps.size} خطوات. هيك بتصير الأرقام دقيقة.", "${steps.count { it.done }} of ${steps.size} steps. This makes the numbers accurate."),
                    fontSize = 13.sp, color = C.mute, modifier = Modifier.padding(bottom = 4.dp),
                )
                steps.forEachIndexed { i, st ->
                    val current = st === firstUndone
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(if (st.done) C.green else if (current) Color.White else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (st.done) "✓" else "${i + 1}", color = if (st.done) Color.White else C.green, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.title, fontWeight = if (current) FontWeight.Bold else FontWeight.Medium, color = if (st.done) C.mute else C.ink)
                            if (current) {
                                Text(st.desc, fontSize = 13.sp, color = C.mute, modifier = Modifier.padding(top = 2.dp))
                                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    BigButton(t("ابدأ", "Start"), onClick = st.action, modifier = Modifier.weight(1f))
                                    st.skip?.let { sk -> TextButton(onClick = sk) { Text(t("تخطي", "Skip"), color = C.mute) } }
                                }
                            }
                        }
                    }
                }
            }
        }

        // hero: what can I safely spend today
        Panel(color = C.green, pad = 20.dp) {
            Text(t("تقدر تصرف اليوم بأمان", "You can safely spend today"), color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
                Text(money(s.safeToday), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(cur(), color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
            }
            Text(
                if (requiredDone) t("${money(s.free)} حرة لمدة ${s.daysLeft} يوم", "${money(s.free)} free for ${s.daysLeft} days")
                else t("كمّل الخطوات فوق لتصير الأرقام دقيقة.", "Finish the steps above so this number becomes accurate."),
                color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp,
            )
            Text(
                t("في البنك ", "In the bank ") + money(s.balance),
                color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
            )
            val committed = max(0.0, s.committedLeft + s.reserved)
            val spentV = max(0.0, s.spent)
            val freeV = max(0.0, s.free)
            val total = committed + spentV + freeV
            Row(
                Modifier.padding(top = 14.dp).fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.15f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (total > 0) {
                    if (committed > 0) Box(Modifier.weight(committed.toFloat()).fillMaxHeight().background(C.amber))
                    if (spentV > 0) Box(Modifier.weight(spentV.toFloat()).fillMaxHeight().background(Color(0xFF7FB5A4)))
                    if (freeV > 0) Box(Modifier.weight(freeV.toFloat()).fillMaxHeight().background(Color.White))
                }
            }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Legend(C.amber, t("ملتزم به", "Committed"), committed)
                Legend(Color(0xFF7FB5A4), t("مصروف", "Spent"), spentV)
                Legend(Color.White, t("حر", "Free"), s.free)
            }
        }

        if (s.needsReview > 0) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.warnBg).clickable(onClick = onActivity).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Dot(C.amber)
                Text(
                    t("${s.needsReview} عمليات تحتاج تصنيف", "${s.needsReview} transactions need a category"),
                    Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 14.sp,
                )
                Text(t("راجعها", "Review"), color = C.green, fontWeight = FontWeight.Bold)
            }
        }

        Panel {
            H2(t("الدفعات القادمة", "Coming up"))
            if (s.upcoming.isEmpty()) {
                Text(t("ما في دفعات قادمة هالشهر. ضيف دفعاتك الثابتة من الإعدادات.", "Nothing due this month. Add fixed payments in Settings."), color = C.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
            s.upcoming.take(4).forEach { u ->
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.mint),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) { Text("${u.day}", fontWeight = FontWeight.Bold, color = C.green, fontSize = 16.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(u.name, fontWeight = FontWeight.SemiBold)
                        Text(if (u.isDebt) t("دين", "Debt") else t("ثابت", "Fixed"), fontSize = 12.sp, color = C.mute)
                    }
                    Text(money(u.amount), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            H2(t("صحتك المالية", "Financial health"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(t("صافي الثروة", "Net worth"), money(s.netWorth), t("مع الاستثمارات", "incl. investments"), Modifier.weight(1f))
                Tile(t("نسبة الادخار", "Savings rate"), s.savingsRate?.let { pct(it) } ?: "—", t("هذا الشهر", "this month"), Modifier.weight(1f))
                Tile(
                    t("صندوق الطوارئ", "Emergency fund"),
                    s.emergencyMonths?.let { String.format(Locale.US, "%.1f", it) + t(" شهر", " mo") } ?: "—",
                    t("الهدف 6 أشهر", "target 6 mo"), Modifier.weight(1f),
                )
            }
        }

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { H2(t("آخر العمليات", "Recent activity")) }
                TextButton(onClick = onActivity) { Text(t("عرض الكل", "See all"), color = C.green) }
            }
            if (Store.window.isEmpty()) Text(t("ما في عمليات بعد.", "No transactions yet."), color = C.mute, fontSize = 13.sp)
            Store.window.take(4).forEach { TxRow(it, onActivity) }
        }
    }
    FormHost(form, { form = null }, onChanged)
}

@Composable
private fun Legend(color: Color, label: String, value: Double) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Dot(color)
            Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        }
        Text(money(value), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun Tile(label: String, value: String, note: String, modifier: Modifier) {
    Panel(modifier, pad = 12.dp) {
        Text(label, fontSize = 12.sp, color = C.mute)
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        Text(note, fontSize = 12.sp, color = C.good)
    }
}
