package app.finance

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.security.MessageDigest

class BankNotificationService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Api.init(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || !Api.loggedIn) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        val parsed = Parser.parse("$title $body") ?: return
        val hash = sha256("${sbn.packageName}|$title|$body|${sbn.postTime / 60000}")

        scope.launch {
            try {
                val m = parsed.merchant?.lowercase()
                val catId = if (m == null) null else
                    runCatching { Api.rulesBlocking() }.getOrDefault(emptyList())
                        .firstOrNull { m.contains(it.first) }?.second
                Api.addTxBlocking(
                    NewTx(
                        amount = parsed.amount, type = parsed.type, categoryId = catId,
                        merchant = parsed.merchant, note = "$title $body".trim().take(300),
                        source = "notification", needsReview = catId == null, hash = hash,
                        method = parsed.method,
                    )
                )
            } catch (_: Exception) {
                // never crash the listener; the raw text is still in the phone's notification history
            }
        }
    }

    private fun sha256(s: String) =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
