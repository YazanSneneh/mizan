package app.finance

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

val ZONE: ZoneId = ZoneId.of("Asia/Amman")

class ApiException(val code: Int, message: String) : Exception(message)

data class Category(val id: Long, val name: String, val kind: String, val budget: Double?)

data class Tx(
    val id: Long,
    val amount: Double,
    val type: String,
    val categoryId: Long?,
    val categoryName: String?,
    val merchant: String?,
    val note: String?,
    val occurredAt: String,
    val needsReview: Boolean,
)

private fun JSONObject.str(k: String): String? = if (isNull(k)) null else getString(k)

object Api {
    private lateinit var app: Context
    private val http = OkHttpClient()
    private val jsonType = "application/json".toMediaType()
    private val base get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val auth get() = app.getSharedPreferences("auth", Context.MODE_PRIVATE)
    private val queue get() = app.getSharedPreferences("queue", Context.MODE_PRIVATE)

    fun init(c: Context) { app = c.applicationContext }

    val loggedIn: Boolean get() = auth.getString("refresh", null) != null
    fun logout() { auth.edit().clear().apply() }

    // ---------- low level ----------

    private fun call(
        method: String, url: String, body: String?, token: String?,
        extra: Map<String, String> = emptyMap(),
    ): Pair<Int, String> {
        val rb = Request.Builder().url(url).header("apikey", BuildConfig.SUPABASE_ANON_KEY)
        if (token != null) rb.header("Authorization", "Bearer $token")
        extra.forEach { (k, v) -> rb.header(k, v) }
        rb.method(method, body?.toRequestBody(jsonType))
        http.newCall(rb.build()).execute().use { return it.code to (it.body?.string() ?: "") }
    }

    private fun save(j: JSONObject) {
        auth.edit()
            .putString("access", j.getString("access_token"))
            .putString("refresh", j.getString("refresh_token"))
            .apply()
    }

    @Synchronized
    private fun refresh(): Boolean {
        val rt = auth.getString("refresh", null) ?: return false
        val (c, b) = call(
            "POST", "$base/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", rt).toString(), null,
        )
        if (c !in 200..299) return false
        save(JSONObject(b))
        return true
    }

    fun rest(method: String, path: String, body: String? = null, extra: Map<String, String> = emptyMap()): String {
        var res = call(method, base + path, body, auth.getString("access", null), extra)
        if (res.first == 401 && refresh()) {
            res = call(method, base + path, body, auth.getString("access", null), extra)
        }
        if (res.first !in 200..299) throw ApiException(res.first, res.second)
        return res.second
    }

    suspend fun signIn(email: String, password: String) = withContext(Dispatchers.IO) {
        val (c, b) = call(
            "POST", "$base/auth/v1/token?grant_type=password",
            JSONObject().put("email", email).put("password", password).toString(), null,
        )
        if (c !in 200..299) throw ApiException(c, "بيانات الدخول غلط")
        save(JSONObject(b))
    }

    // ---------- data ----------

    fun categoriesBlocking(): List<Category> {
        val arr = JSONArray(rest("GET", "/rest/v1/categories?select=*&order=id"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Category(
                o.getLong("id"), o.getString("name"), o.getString("kind"),
                if (o.isNull("monthly_budget")) null else o.getDouble("monthly_budget"),
            )
        }
    }

    suspend fun categories() = withContext(Dispatchers.IO) { categoriesBlocking() }

    suspend fun ensureDefaults() = withContext(Dispatchers.IO) {
        if (categoriesBlocking().isNotEmpty()) return@withContext
        val exp = listOf("أغراض الطفل", "بقالة", "البيت", "فواتير", "ديون وأقساط", "مواصلات", "أكل برا", "صحة", "أخرى")
        val inc = listOf("راتب", "فريلانس")
        val arr = JSONArray()
        exp.forEach { arr.put(JSONObject().put("name", it).put("kind", "expense")) }
        inc.forEach { arr.put(JSONObject().put("name", it).put("kind", "income")) }
        rest(
            "POST", "/rest/v1/categories?on_conflict=user_id,name", arr.toString(),
            mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"),
        )
    }

    suspend fun transactions(m: YearMonth): List<Tx> = withContext(Dispatchers.IO) {
        val from: Instant = m.atDay(1).atStartOfDay(ZONE).toInstant()
        val to: Instant = m.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant()
        val q = "/rest/v1/transactions?select=*,categories(name)&occurred_at=gte.$from&occurred_at=lt.$to" +
            "&order=occurred_at.desc&limit=1000"
        val arr = JSONArray(rest("GET", q))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Tx(
                id = o.getLong("id"),
                amount = o.getDouble("amount"),
                type = o.getString("type"),
                categoryId = if (o.isNull("category_id")) null else o.getLong("category_id"),
                categoryName = o.optJSONObject("categories")?.str("name"),
                merchant = o.str("merchant"),
                note = o.str("note"),
                occurredAt = o.getString("occurred_at"),
                needsReview = o.getBoolean("needs_review"),
            )
        }
    }

    private fun txBody(
        amount: Double, type: String, categoryId: Long?, merchant: String?, note: String?,
        source: String, needsReview: Boolean, hash: String?,
    ): String {
        val o = JSONObject().put("amount", amount).put("type", type).put("source", source)
            .put("needs_review", needsReview)
        if (categoryId != null) o.put("category_id", categoryId)
        if (!merchant.isNullOrBlank()) o.put("merchant", merchant)
        if (!note.isNullOrBlank()) o.put("note", note)
        if (hash != null) o.put("dedupe_hash", hash)
        return o.toString()
    }

    private fun postTx(body: String) {
        rest(
            "POST", "/rest/v1/transactions?on_conflict=user_id,dedupe_hash", body,
            mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"),
        )
    }

    /** Saves a transaction; if the network is down it is queued and retried later. */
    fun addTxBlocking(
        amount: Double, type: String, categoryId: Long?, merchant: String?, note: String?,
        source: String, needsReview: Boolean, hash: String?,
    ) {
        val body = txBody(amount, type, categoryId, merchant, note, source, needsReview, hash)
        try {
            flushPending()
            postTx(body)
        } catch (e: IOException) {
            val arr = JSONArray(queue.getString("items", "[]"))
            arr.put(body)
            queue.edit().putString("items", arr.toString()).apply()
        }
    }

    suspend fun addTx(
        amount: Double, type: String, categoryId: Long?, merchant: String? = null, note: String? = null,
    ) = withContext(Dispatchers.IO) {
        addTxBlocking(amount, type, categoryId, merchant, note, "manual", false, null)
    }

    @Synchronized
    fun flushPending() {
        val arr = JSONArray(queue.getString("items", "[]"))
        if (arr.length() == 0) return
        val left = JSONArray()
        for (i in 0 until arr.length()) {
            val body = arr.getString(i)
            try { postTx(body) } catch (e: IOException) { left.put(body) }
        }
        queue.edit().putString("items", left.toString()).apply()
    }

    suspend fun flush() = withContext(Dispatchers.IO) { flushPending() }

    fun rulesBlocking(): List<Pair<String, Long>> {
        val arr = JSONArray(rest("GET", "/rest/v1/merchant_rules?select=pattern,category_id"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            o.getString("pattern") to o.getLong("category_id")
        }
    }

    suspend fun setCategory(tx: Tx, categoryId: Long, remember: Boolean) = withContext(Dispatchers.IO) {
        rest(
            "PATCH", "/rest/v1/transactions?id=eq.${tx.id}",
            JSONObject().put("category_id", categoryId).put("needs_review", false).toString(),
            mapOf("Prefer" to "return=minimal"),
        )
        val m = tx.merchant
        if (remember && !m.isNullOrBlank()) {
            rest(
                "POST", "/rest/v1/merchant_rules?on_conflict=user_id,pattern",
                JSONObject().put("pattern", m.lowercase()).put("category_id", categoryId).toString(),
                mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
            )
        }
    }

    suspend fun deleteTx(id: Long) = withContext(Dispatchers.IO) {
        rest("DELETE", "/rest/v1/transactions?id=eq.$id")
    }

    suspend fun setBudget(categoryId: Long, budget: Double?) = withContext(Dispatchers.IO) {
        val o = JSONObject().put("monthly_budget", budget ?: JSONObject.NULL)
        rest("PATCH", "/rest/v1/categories?id=eq.$categoryId", o.toString(), mapOf("Prefer" to "return=minimal"))
    }
}
