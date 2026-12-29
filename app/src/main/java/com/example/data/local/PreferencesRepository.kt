package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppFontStyle
import com.example.data.model.AppMotionLevel
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

private val Context.kgDataStore: DataStore<Preferences> by preferencesDataStore(name = "kg_manager_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_files")
        val GRID_MODE = booleanPreferencesKey("is_grid_mode")
        val GLASS_BLUR = booleanPreferencesKey("enable_glass_blur")
        val SLIDING_CAPSULE = booleanPreferencesKey("enable_sliding_capsule")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val MOTION_LEVEL = stringPreferencesKey("motion_level")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val FAVORITE_TRACK_IDS = stringSetPreferencesKey("favorite_track_ids")
        val FAVORITE_MEDIA_IDS = stringSetPreferencesKey("favorite_media_ids")
        val SERVER_PORT = intPreferencesKey("server_port")
        val PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val UPDATE_SOURCE_URL = stringPreferencesKey("update_source_url")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
    }

    val preferencesFlow: Flow<AppPreferences> = context.kgDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val savedThemeMode = prefs[Keys.THEME_MODE]
            val resolvedMode = if (savedThemeMode != null) {
                AppThemeMode.fromKey(savedThemeMode)
            } else {
                // Default to SYSTEM on first launch so app follows device theme automatically
                AppThemeMode.SYSTEM
            }
            AppPreferences(
                themeMode = resolvedMode,
                isDarkMode = prefs[Keys.DARK_MODE] ?: false,
                showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
                isGridMode = prefs[Keys.GRID_MODE] ?: false,
                enableGlassBlur = prefs[Keys.GLASS_BLUR] ?: true,
                enableSlidingCapsule = prefs[Keys.SLIDING_CAPSULE] ?: true,
                fontStyle = AppFontStyle.fromKey(prefs[Keys.FONT_STYLE] ?: AppFontStyle.DEFAULT.key),
                motionLevel = AppMotionLevel.fromKey(prefs[Keys.MOTION_LEVEL]),
                safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
                favoriteTrackIds = prefs[Keys.FAVORITE_TRACK_IDS] ?: emptySet(),
                favoriteMediaIds = prefs[Keys.FAVORITE_MEDIA_IDS] ?: emptySet(),
                serverPort = prefs[Keys.SERVER_PORT] ?: 8080,
                pinHash = prefs[Keys.PIN_HASH] ?: "",
                pinSalt = prefs[Keys.PIN_SALT] ?: "",
                updateSourceUrl = prefs[Keys.UPDATE_SOURCE_URL] ?: "",
                autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.kgDataStore.edit {
            it[Keys.THEME_MODE] = mode.key
            it[Keys.DARK_MODE] = (mode == AppThemeMode.DARK)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.kgDataStore.edit {
            it[Keys.DARK_MODE] = enabled
            it[Keys.THEME_MODE] = if (enabled) AppThemeMode.DARK.key else AppThemeMode.LIGHT.key
        }
    }

    suspend fun setShowHidden(enabled: Boolean) {
        context.kgDataStore.edit { it[Keys.SHOW_HIDDEN] = enabled }
    }

    suspend fun setGridMode(enabled: Boolean) {
        context.kgDataStore.edit { it[Keys.GRID_MODE] = enabled }
    }

    suspend fun setGlassBlur(enabled: Boolean) {
        context.kgDataStore.edit { it[Keys.GLASS_BLUR] = enabled }
    }

    suspend fun setSlidingCapsule(enabled: Boolean) {
        context.kgDataStore.edit { it[Keys.SLIDING_CAPSULE] = enabled }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        context.kgDataStore.edit { it[Keys.FONT_STYLE] = style.key }
    }

    suspend fun setMotionLevel(level: AppMotionLevel) {
        context.kgDataStore.edit { it[Keys.MOTION_LEVEL] = level.key }
    }

    suspend fun setUpdateSourceUrl(url: String) {
        context.kgDataStore.edit { it[Keys.UPDATE_SOURCE_URL] = url.trim() }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.kgDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.kgDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.kgDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current - uriString
        }
    }

    suspend fun toggleFavoriteTrack(trackId: String) {
        context.kgDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TRACK_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_TRACK_IDS] = if (trackId in current) current - trackId else current + trackId
        }
    }

    suspend fun toggleFavoriteMedia(mediaId: String) {
        context.kgDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_MEDIA_IDS] ?: emptySet()
            prefs[Keys.FAVORITE_MEDIA_IDS] = if (mediaId in current) current - mediaId else current + mediaId
        }
    }

    suspend fun saveVaultPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashPin(pin, salt)
        context.kgDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun clearVaultPin() {
        context.kgDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.PIN_HASH)
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val prefs = preferencesFlow.first()
        if (!prefs.isPinConfigured) return false
        return MessageDigest.isEqual(
            hashPin(pin, prefs.pinSalt).toByteArray(Charsets.UTF_8),
            prefs.pinHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val combined = "$salt:$pin:kg_manager_vault".toByteArray(Charsets.UTF_8)
        return Base64.encodeToString(digest.digest(combined), Base64.NO_WRAP)
    }
}
