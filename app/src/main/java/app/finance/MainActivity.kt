package app.finance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Api.init(this)
        Lang.load(this)
        setContent {
            AppTheme {
                val dir = if (Lang.isAr) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                    Surface(Modifier.fillMaxSize(), color = C.bg) { Root() }
                }
            }
        }
    }
}

enum class Tab { Home, Plan, Debts, Ask }
enum class Overlay { None, Add, Activity, Settings }

@Composable
fun Root() {
    var loggedIn by remember { mutableStateOf(Api.loggedIn) }
    if (loggedIn) Main(onLogout = { Api.logout(); loggedIn = false })
    else Login(onDone = { loggedIn = true })
}

@Composable
fun Login(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Mizan", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = C.green)
        Text(t("فلوسك واضحة، بلحظة", "Your money, clear at a glance"), color = C.mute, modifier = Modifier.padding(bottom = 16.dp))
        Seg(listOf("العربية", "English"), if (Lang.isAr) 0 else 1) { Lang.set(ctx, it == 0) }
        OutlinedTextField(
            email, { email = it }, label = { Text(t("الإيميل", "Email")) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
        OutlinedTextField(
            pass, { pass = it }, label = { Text(t("كلمة السر", "Password")) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        err?.let { Text(it, color = C.coral, modifier = Modifier.padding(top = 8.dp)) }
        BigButton(
            t("دخول", "Sign in"),
            onClick = {
                busy = true
                scope.launch {
                    try { Api.signIn(email.trim(), pass); onDone() } catch (e: Exception) { err = e.message ?: "Error" }
                    busy = false
                }
            },
            enabled = !busy && email.isNotBlank() && pass.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }
}

@Composable
fun Main(onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.Home) }
    var overlay by remember { mutableStateOf(Overlay.None) }

    fun refresh() {
        scope.launch {
            try { Store.reload() } catch (e: ApiException) {
                if (e.code == 401) onLogout() else Store.error = e.message ?: "Server error ${e.code}"
            } catch (e: Exception) {
                Store.error = (e.message ?: e.javaClass.simpleName)
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }
    BackHandler(enabled = overlay != Overlay.None) { overlay = Overlay.None }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (overlay) {
                Overlay.Add -> AddScreen(onClose = { overlay = Overlay.None }, onSaved = { overlay = Overlay.None; refresh() })
                Overlay.Activity -> ActivityScreen(onBack = { overlay = Overlay.None }, onChanged = { refresh() })
                Overlay.Settings -> SettingsScreen(onBack = { overlay = Overlay.None }, onChanged = { refresh() }, onLogout = onLogout)
                Overlay.None -> when (tab) {
                    Tab.Home -> HomeScreen(onActivity = { overlay = Overlay.Activity }, onSettings = { overlay = Overlay.Settings }, onChanged = { refresh() })
                    Tab.Plan -> PlanScreen(onChanged = { refresh() })
                    Tab.Debts -> DebtsScreen(onChanged = { refresh() })
                    Tab.Ask -> AskScreen()
                }
            }
        }
        if (overlay == Overlay.None) {
            BottomBar(tab, onTab = { tab = it }, onAdd = { overlay = Overlay.Add })
        }
    }
}

@Composable
fun BottomBar(tab: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit) {
    @Composable
    fun Item(target: Tab, icon: String, label: String) {
        val on = tab == target
        val c = if (on) C.green else C.mute
        Column(
            Modifier.clickable { onTab(target) }.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            NavIcon(icon, c)
            Text(label, fontSize = 12.sp, color = c, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
    Row(
        Modifier.fillMaxWidth().background(Color.White).border(1.dp, C.line).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
    ) {
        Item(Tab.Home, "home", t("الرئيسية", "Home"))
        Item(Tab.Plan, "plan", t("التوزيع", "Plan"))
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(C.green).clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) { NavIcon("plus", Color.White, 26.dp) }
        Item(Tab.Debts, "debts", t("الديون", "Debts"))
        Item(Tab.Ask, "ask", t("اسأل", "Ask"))
    }
}
