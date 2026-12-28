package com.example.internetapi.config

import android.content.Context
import com.example.internetapi.constant.Constant

/** Sets [Constant.BASE_URL] from the stored address; false if none. */
fun applyStoredHostAddress(context: Context): Boolean {
    val preferences = context.getSharedPreferences("accountSharedPreferences", Context.MODE_PRIVATE)
    val normalized = Constant.normalizeBaseUrl(preferences.getString("hostAddress", "")) ?: return false
    Constant.BASE_URL = normalized
    return true
}
