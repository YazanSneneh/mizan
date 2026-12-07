package app.finance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.YearMonth

/** Everything the screens need, loaded in one go. `window` = this month and the two before it. */
object Store {
    var cats by mutableStateOf(listOf<Category>())
    var window by mutableStateOf(listOf<Tx>())
    var sources by mutableStateOf(listOf<Source>())
    var commitments by mutableStateOf(listOf<Commitment>())
    var debts by mutableStateOf(listOf<Debt>())
    var goals by mutableStateOf(listOf<Goal>())
    var invests by mutableStateOf(listOf<Invest>())
    var rules by mutableStateOf(listOf<Rule>())
    var balance by mutableStateOf(0.0)
    var opening by mutableStateOf(0.0)
    var version by mutableIntStateOf(0)
    var loaded by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun cat(id: Long?): Category? = if (id == null) null else cats.firstOrNull { it.id == id }

    suspend fun reload() {
        var seedError: String? = null
        Api.flush()
        try { Api.ensureDefaults() } catch (e: Exception) { seedError = e.message }
        val ym = YearMonth.now(ZONE)
        val from = ym.minusMonths(2).atDay(1).atStartOfDay(ZONE).toInstant()
        val to = ym.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant()
        coroutineScope {
            val a = async { Api.categories() }
            val b = async { Api.txs(from, to) }
            val c = async { Api.sources() }
            val d = async { Api.commitments() }
            val e = async { Api.debts() }
            val f = async { Api.goals() }
            val g = async { Api.invests() }
            val h = async { Api.rules() }
            val i = async { Api.balance() }
            val j = async { Api.opening() }
            cats = a.await(); window = b.await(); sources = c.await(); commitments = d.await()
            debts = e.await(); goals = f.await(); invests = g.await(); rules = h.await()
            balance = i.await(); opening = j.await()
        }
        loaded = true
        error = seedError
        version++
    }
}
