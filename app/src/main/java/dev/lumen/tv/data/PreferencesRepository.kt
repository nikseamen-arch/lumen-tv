package dev.lumen.tv.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

data class UserPrefs(
    val dockOrder: List<String> = emptyList(),
    val dockReady: Boolean = false,
    val hidden: Set<String> = emptySet(),
    val customHero: String? = null,
    val theme: String = "standard",
)

private val Context.lumenStore by preferencesDataStore(
    name = "lumen",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class PreferencesRepository(context: Context) {
    private val store = context.applicationContext.lumenStore

    // При ошибке чтения ждём и повторяем: настройки по умолчанию не подставляются.
    val flow: Flow<UserPrefs> = store.data
        .retryWhen { cause, _ ->
            if (cause is IOException) {
                delay(1_000)
                true
            } else {
                false
            }
        }
        .map { prefs -> prefs.toUserPrefs() }

    suspend fun setDock(order: List<String>) {
        store.edit { prefs -> prefs.writeDock(order) }
    }

    suspend fun initDock(order: List<String>) {
        store.edit { prefs -> if (prefs[Keys.READY] != true) prefs.writeDock(order) }
    }

    suspend fun hide(packageName: String) {
        store.edit { prefs ->
            prefs[Keys.HIDDEN] = (prefs[Keys.HIDDEN] ?: emptySet()) + packageName
            prefs.writeDock(prefs.toUserPrefs().dockOrder - packageName)
        }
    }

    suspend fun unhide(packageName: String) {
        store.edit { prefs -> prefs[Keys.HIDDEN] = (prefs[Keys.HIDDEN] ?: emptySet()) - packageName }
    }

    private fun MutablePreferences.writeDock(order: List<String>) {
        this[Keys.DOCK] = order.joinToString(",")
        this[Keys.READY] = true
    }

    suspend fun setTheme(id: String) {
        store.edit { prefs -> prefs[Keys.THEME] = id }
    }

    suspend fun setCustomHero(uri: String?) {
        store.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(Keys.HERO) else prefs[Keys.HERO] = uri
        }
    }

    private fun Preferences.toUserPrefs(): UserPrefs = UserPrefs(
        dockOrder = this[Keys.DOCK].orEmpty().split(',').filter { it.isNotBlank() },
        dockReady = this[Keys.READY] == true,
        hidden = this[Keys.HIDDEN] ?: emptySet(),
        customHero = this[Keys.HERO]?.takeIf { it.isNotBlank() },
        theme = this[Keys.THEME] ?: "standard",
    )

    private object Keys {
        val DOCK = stringPreferencesKey("dock_order")
        val READY = booleanPreferencesKey("dock_ready")
        val HIDDEN = stringSetPreferencesKey("hidden")
        val HERO = stringPreferencesKey("custom_hero")
        val THEME = stringPreferencesKey("theme")
    }
}
