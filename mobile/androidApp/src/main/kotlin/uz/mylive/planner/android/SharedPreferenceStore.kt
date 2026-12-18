package uz.mylive.planner.android

import android.content.Context
import uz.mylive.planner.core.common.PreferenceStore

class SharedPreferenceStore(context: Context) : PreferenceStore {
    private val prefs = context.getSharedPreferences("mlp_prefs", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
