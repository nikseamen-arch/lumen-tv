package dev.lumen.tv.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

data class UserPrefs(
    val dockOrder: List<String> = emptyList(),
    val dockReady: Boolean = false,
    val hidden: Set<String> = emptySet(),
    val customHero: String? = null,
)

private val Context.lumenStore by preferencesDataStore(name = "lumen")

class PreferencesRepository(context: Context) {
    private val store = context.applicationContext.lumenStore

    // При ошибке чтения ждём и повторяем: пустые настройки поверх сохранённых не подставляются.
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

    suspend fun setDock(order: List<String>, ready: Boolean) {
        store.edit { prefs ->
            prefs[Keys.DOCK] = order.joinToString(",")
            prefs[Keys.READY] = ready
        }
    }

    suspend fun setVisibility(pkg: String, hidden: Boolean) {
        store.edit { prefs ->
            val current = prefs.toUserPrefs()
            prefs[Keys.HIDDEN] = if (hidden) current.hidden + pkg else current.hidden - pkg
            if (hidden) prefs[Keys.DOCK] = current.dockOrder.filterNot { it == pkg }.joinToString(",")
        }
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
    )

    private object Keys {
        val DOCK = stringPreferencesKey("dock_order")
        val READY = booleanPreferencesKey("dock_ready")
        val HIDDEN = stringSetPreferencesKey("hidden")
        val HERO = stringPreferencesKey("custom_hero")
    }
}
