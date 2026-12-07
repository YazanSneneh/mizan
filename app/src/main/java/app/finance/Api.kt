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
import java.time.ZoneId

val ZONE: ZoneId = ZoneId.of("Asia/Amman")

class ApiException(val code: Int, message: String) : Exception(message)

private fun JSONObject.s(k: String): String? = if (isNull(k)) null else getString(k)
private fun JSONObject.d(k: String): Double? = if (isNull(k)) null else getDouble(k)
private fun JSONObject.l(k: String): Long? = if (isNull(k)) null else getLong(k)
private fun JSONObject.i(k: String): Int? = if (isNull(k)) null else getInt(k)
private fun JSONArray.objs(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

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
        if (res.first !in 200..299) throw ApiException(res.first, "HTTP ${res.first} $method $path -> ${res.second.take(300)}")
        return res.second
    }

    suspend fun signIn(email: String, password: String) = withContext(Dispatchers.IO) {
        val (c, b) = call(
            "POST", "$base/auth/v1/token?grant_type=password",
            JSONObject().put("email", email).put("password", password).toString(), null,
        )
        if (c !in 200..299) throw ApiException(c, t("بيانات الدخول غلط", "Wrong email or password"))
        save(JSONObject(b))
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }
    private fun list(path: String): List<JSONObject> = JSONArray(rest("GET", path)).objs()

    // ---------- generic writes ----------

    suspend fun insert(table: String, body: JSONObject) = io {
        rest("POST", "/rest/v1/$table", body.toString(), mapOf("Prefer" to "return=minimal"))
    }

    suspend fun update(table: String, id: Long, body: JSONObject) = io {
        rest("PATCH", "/rest/v1/$table?id=eq.$id", body.toString(), mapOf("Prefer" to "return=minimal"))
    }

    suspend fun remove(table: String, id: Long) = io { rest("DELETE", "/rest/v1/$table?id=eq.$id") }

    // ---------- reads ----------

    fun categoriesBlocking(): List<Category> = list("/rest/v1/categories?select=*&order=id").map {
        Category(it.getLong("id"), it.getString("name"), it.s("name_en"), it.getString("kind"), it.s("tag"), it.d("monthly_budget"))
    }

    suspend fun categories() = io { categoriesBlocking() }

    private fun toTx(o: JSONObject) = Tx(
        id = o.getLong("id"), amount = o.getDouble("amount"), type = o.getString("type"),
        categoryId = o.l("category_id"), sourceId = o.l("income_source_id"),
        merchant = o.s("merchant"), note = o.s("note"), occurredAt = o.getString("occurred_at"),
        method = o.getString("payment_method"), scope = o.getString("scope"),
        needsReview = o.getBoolean("needs_review"),
    )

    suspend fun txs(from: Instant, to: Instant): List<Tx> = io {
        list("/rest/v1/transactions?select=*&occurred_at=gte.$from&occurred_at=lt.$to&order=occurred_at.desc&limit=3000").map(::toTx)
    }

    suspend fun sources() = io {
        list("/rest/v1/income_sources?select=*&order=id").map {
            Source(it.getLong("id"), it.getString("name"), it.getString("kind"), it.getDouble("expected"), it.i("pay_day"))
        }
    }

    suspend fun commitments() = io {
        list("/rest/v1/commitments?select=*&order=due_day").map {
            Commitment(it.getLong("id"), it.getString("name"), it.getDouble("amount"), it.getInt("due_day"), it.s("payment_method"))
        }
    }

    suspend fun debts() = io {
        list("/rest/v1/debts?select=*&order=id").map {
            Debt(
                it.getLong("id"), it.getString("name"), it.getString("direction"), it.getDouble("original"),
                it.getDouble("remaining"), it.d("interest_rate"), it.d("monthly_payment"), it.i("due_day"),
            )
        }
    }

    suspend fun goals() = io {
        list("/rest/v1/goals?select=*&order=id").map {
            Goal(it.getLong("id"), it.getString("name"), it.getString("kind"), it.getDouble("target"), it.getDouble("saved"), it.s("target_date"))
        }
    }

    suspend fun invests() = io {
        list("/rest/v1/investments?select=*&order=id").map {
            Invest(it.getLong("id"), it.getString("name"), it.getDouble("contributed"), it.getDouble("current_value"))
        }
    }

    suspend fun rules() = io {
        list("/rest/v1/allocation_rules?select=*&order=id").map {
            Rule(it.getLong("id"), it.getString("applies_to"), it.getString("bucket"), it.getString("kind"), it.getDouble("value"))
        }
    }

    suspend fun balance(): Double = io {
        rest("POST", "/rest/v1/rpc/account_balance", "{}").trim().toDoubleOrNull() ?: 0.0
    }

    suspend fun opening(): Double = io {
        list("/rest/v1/settings?select=opening_balance").firstOrNull()?.getDouble("opening_balance") ?: 0.0
    }

    suspend fun setOpening(v: Double) = io {
        rest(
            "POST", "/rest/v1/settings?on_conflict=user_id",
            JSONObject().put("opening_balance", v).toString(),
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
    }

    // ---------- first-run defaults ----------

    suspend fun ensureDefaults() = io {
        if (categoriesBlocking().isEmpty()) {
            val arr = JSONArray()
            fun cat(ar: String, en: String, kind: String, tag: String? = null) {
                // every object in a bulk insert must have the same keys, so tag is always present
                arr.put(JSONObject().put("name", ar).put("name_en", en).put("kind", kind).put("tag", tag ?: JSONObject.NULL))
            }
            cat("أغراض الطفل", "Baby", "expense"); cat("بقالة", "Groceries", "expense")
            cat("البيت", "Home", "expense"); cat("فواتير", "Bills", "expense")
            cat("ديون وأقساط", "Debt payments", "expense"); cat("مواصلات", "Transport", "expense")
            cat("أكل برا", "Eating out", "expense"); cat("صحة", "Health", "expense")
            cat("وقود", "Fuel", "expense", "car"); cat("صيانة السيارة", "Car maintenance", "expense", "car")
            cat("تأمين وترخيص", "Car insurance", "expense", "car"); cat("أخرى", "Other", "expense")
            cat("راتب", "Salary", "income"); cat("فريلانس", "Freelance", "income"); cat("دخل إضافي", "Other income", "income")
            rest(
                "POST", "/rest/v1/categories?on_conflict=user_id,name", arr.toString(),
                mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"),
            )
        }
        if (list("/rest/v1/allocation_rules?select=id&limit=1").isEmpty()) {
            val arr = JSONArray()
            fun rule(applies: String, bucket: String, kind: String, v: Double) {
                arr.put(JSONObject().put("applies_to", applies).put("bucket", bucket).put("kind", kind).put("value", v))
            }
            rule("regular", "household", "fixed", 0.0); rule("regular", "child", "fixed", 0.0)
            rule("regular", "debt", "fixed", 0.0); rule("regular", "savings", "percent", 10.0)
            rule("regular", "emergency", "percent", 5.0); rule("regular", "investment", "percent", 5.0)
            rule("occasional", "debt", "percent", 50.0); rule("occasional", "savings", "percent", 30.0)
            rest("POST", "/rest/v1/allocation_rules", arr.toString(), mapOf("Prefer" to "return=minimal"))
        }
    }

    // ---------- transactions ----------

    private fun txBody(n: NewTx): String {
        val o = JSONObject().put("amount", n.amount).put("type", n.type).put("source", n.source)
            .put("needs_review", n.needsReview).put("payment_method", n.method).put("scope", n.scope)
        if (n.categoryId != null) o.put("category_id", n.categoryId)
        if (n.sourceId != null) o.put("income_source_id", n.sourceId)
        if (!n.merchant.isNullOrBlank()) o.put("merchant", n.merchant)
        if (!n.note.isNullOrBlank()) o.put("note", n.note)
        if (n.hash != null) o.put("dedupe_hash", n.hash)
        return o.toString()
    }

    private fun postTx(body: String) {
        rest(
            "POST", "/rest/v1/transactions?on_conflict=user_id,dedupe_hash", body,
            mapOf("Prefer" to "resolution=ignore-duplicates,return=minimal"),
        )
    }

    /** Saves a transaction; if the network is down it is queued and retried later. */
    fun addTxBlocking(n: NewTx) {
        val body = txBody(n)
        try {
            flushPending()
            postTx(body)
        } catch (e: IOException) {
            val arr = JSONArray(queue.getString("items", "[]"))
            arr.put(body)
            queue.edit().putString("items", arr.toString()).apply()
        }
    }

    suspend fun addTx(n: NewTx) = io { addTxBlocking(n) }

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

    suspend fun flush() = io { flushPending() }

    fun rulesBlocking(): List<Pair<String, Long>> =
        list("/rest/v1/merchant_rules?select=pattern,category_id").map { it.getString("pattern") to it.getLong("category_id") }

    suspend fun setCategory(tx: Tx, categoryId: Long, remember: Boolean) = io {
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
}
