package app.finance

import org.json.JSONObject

fun numStr(v: Double?): String = if (v == null) "" else if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

fun openingSpec() = FormSpec(
    t("الرصيد الافتتاحي", "Opening balance"),
    listOf(Field("v", t("رصيدك الآن في البنك والكاش", "Your bank and cash right now"), FK.Number, initial = numStr(Store.opening))),
    onSave = { m -> Api.setOpening((m["v"] ?: "").toNum() ?: 0.0) },
)

fun sourceSpec(x: Source?) = FormSpec(
    t("مصدر دخل", "Income source"),
    listOf(
        Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
        Field("kind", t("النوع", "Type"), FK.Choice, listOf("regular" to t("ثابت", "Regular"), "occasional" to t("إضافي", "Occasional")), x?.kind ?: "regular"),
        Field("expected", t("المبلغ المتوقع شهرياً", "Expected per month"), FK.Number, initial = numStr(x?.expected)),
        Field("day", t("يوم الراتب (اختياري)", "Pay day (optional)"), FK.Number, initial = numStr(x?.payDay?.toDouble())),
    ),
    onSave = { m ->
        val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("دخل", "Income") }).put("kind", m["kind"] ?: "regular")
            .put("expected", (m["expected"] ?: "").toNum() ?: 0.0).put("pay_day", (m["day"] ?: "").toNum()?.toInt() ?: JSONObject.NULL)
        if (x == null) Api.insert("income_sources", body) else Api.update("income_sources", x.id, body)
    },
    onDelete = if (x == null) null else ({ Api.remove("income_sources", x.id); Unit }),
)

fun commitmentSpec(x: Commitment?) = FormSpec(
    t("دفعة ثابتة", "Fixed payment"),
    listOf(
        Field("name", t("الاسم (إيجار، إنترنت، قسط سيارة…)", "Name (rent, internet, car installment…)"), initial = x?.name ?: ""),
        Field("amount", t("المبلغ", "Amount"), FK.Number, initial = numStr(x?.amount)),
        Field("day", t("يوم الدفع (1-31)", "Due day (1-31)"), FK.Number, initial = numStr(x?.dueDay?.toDouble())),
        Field("method", t("طريقة الدفع", "Payment method"), FK.Choice, listOf("card", "cliq", "cash").map { it to methodLabel(it) }, x?.method ?: "card"),
    ),
    onSave = { m ->
        val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("دفعة", "Payment") }).put("amount", (m["amount"] ?: "").toNum() ?: 0.0)
            .put("due_day", ((m["day"] ?: "").toNum()?.toInt() ?: 1).coerceIn(1, 31)).put("payment_method", m["method"] ?: "card")
        if (x == null) Api.insert("commitments", body) else Api.update("commitments", x.id, body)
    },
    onDelete = if (x == null) null else ({ Api.remove("commitments", x.id); Unit }),
)

fun goalSpec(x: Goal?) = FormSpec(
    t("هدف ادخار", "Savings goal"),
    listOf(
        Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
        Field("kind", t("النوع", "Type"), FK.Choice, listOf("emergency" to t("طوارئ", "Emergency"), "savings" to t("ادخار", "Savings"), "car" to t("سيارة", "Car"), "other" to t("آخر", "Other")), x?.kind ?: "savings"),
        Field("target", t("المبلغ المستهدف", "Target amount"), FK.Number, initial = numStr(x?.target)),
        Field("saved", t("الموفّر حتى الآن", "Saved so far"), FK.Number, initial = numStr(x?.saved)),
        Field("date", t("تاريخ الهدف (YYYY-MM-DD، اختياري)", "Target date (YYYY-MM-DD, optional)"), initial = x?.targetDate ?: ""),
    ),
    onSave = { m ->
        val date = (m["date"] ?: "").trim()
        val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("هدف", "Goal") }).put("kind", m["kind"] ?: "savings")
            .put("target", (m["target"] ?: "").toNum() ?: 0.0).put("saved", (m["saved"] ?: "").toNum() ?: 0.0)
            .put("target_date", if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) date else JSONObject.NULL)
        if (x == null) Api.insert("goals", body) else Api.update("goals", x.id, body)
    },
    onDelete = if (x == null) null else ({ Api.remove("goals", x.id); Unit }),
)

fun investSpec(x: Invest?) = FormSpec(
    t("استثمار", "Investment"),
    listOf(
        Field("name", t("الاسم", "Name"), initial = x?.name ?: ""),
        Field("contributed", t("إجمالي ما استثمرته", "Total contributed"), FK.Number, initial = numStr(x?.contributed)),
        Field("value", t("القيمة الحالية", "Current value"), FK.Number, initial = numStr(x?.value)),
    ),
    onSave = { m ->
        val body = JSONObject().put("name", (m["name"] ?: "").ifBlank { t("استثمار", "Investment") })
            .put("contributed", (m["contributed"] ?: "").toNum() ?: 0.0).put("current_value", (m["value"] ?: "").toNum() ?: 0.0)
        if (x == null) Api.insert("investments", body) else Api.update("investments", x.id, body)
    },
    onDelete = if (x == null) null else ({ Api.remove("investments", x.id); Unit }),
)

fun budgetSpec(): FormSpec {
    val cats = Store.cats.filter { it.kind == "expense" }
    return FormSpec(
        t("الميزانية الشهرية لكل فئة", "Monthly budget per category"),
        cats.map { Field(it.id.toString(), it.label, FK.Number, initial = numStr(it.budget)) },
        onSave = { m ->
            cats.forEach { c ->
                val nv = (m[c.id.toString()] ?: "").toNum()
                if (nv != c.budget) Api.update("categories", c.id, JSONObject().put("monthly_budget", nv ?: JSONObject.NULL))
            }
        },
    )
}

