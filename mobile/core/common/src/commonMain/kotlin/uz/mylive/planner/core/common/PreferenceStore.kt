package uz.mylive.planner.core.common

/** Small user preferences (language, theme) kept between launches. Not for secrets. */
interface PreferenceStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

class InMemoryPreferenceStore : PreferenceStore {
    private val values = mutableMapOf<String, String>()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String) { values[key] = value }
}
