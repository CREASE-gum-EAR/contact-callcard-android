package io.github.creasegumear.callcard.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.creasegumear.callcard.model.CardSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object SettingsRepository {
    private val KEY = stringPreferencesKey("card_settings")

    fun flow(ctx: Context): Flow<CardSettings> =
        ctx.applicationContext.settingsStore.data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .map { CardSettings.fromJson(it[KEY]) }

    suspend fun update(ctx: Context, transform: (CardSettings) -> CardSettings) {
        ctx.applicationContext.settingsStore.edit { prefs ->
            prefs[KEY] = transform(CardSettings.fromJson(prefs[KEY])).toJson()
        }
    }

    /** Used on the ring path (receiver / listener). The file is tiny; this takes a few ms. */
    fun loadBlocking(ctx: Context): CardSettings = runBlocking { flow(ctx).first() }
}
