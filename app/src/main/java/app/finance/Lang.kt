package app.finance

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object Lang {
    var isAr by mutableStateOf(true)

    fun load(c: Context) {
        isAr = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("ar", true)
    }

    fun set(c: Context, ar: Boolean) {
        isAr = ar
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("ar", ar).apply()
    }
}

/** Pick the Arabic or English text for the current UI language. */
fun t(ar: String, en: String): String = if (Lang.isAr) ar else en
