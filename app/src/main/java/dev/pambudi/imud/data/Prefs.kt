package dev.pambudi.imud.data

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        if (!::prefs.isInitialized) prefs = context.applicationContext.getSharedPreferences("imud", Context.MODE_PRIVATE)
    }

    fun username(userId: String?): String? = userId?.let { prefs.getString("username_$it", null) }

    fun setUsername(userId: String, username: String) {
        prefs.edit().putString("username_$userId", username).apply()
    }
}
