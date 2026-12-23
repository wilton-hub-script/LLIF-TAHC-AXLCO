package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.NotificationSound
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexo_prefs")

data class NexoPreferences(
    val accentTheme: AccentTheme = AccentTheme.CYAN,
    val bubbleStyle: BubbleStyle = BubbleStyle.MODERN,
    val notificationSound: NotificationSound = NotificationSound.DEFAULT,
    val chatWallpaper: ChatWallpaper = ChatWallpaper.OBSIDIAN,
    val notificationsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val typingIndicatorEnabled: Boolean = true,
    val lowBandwidthMode: Boolean = false,
    val callQualityMode: String = "hd",
    val fontScale: Float = 1.0f,
    val sendWithEnter: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        val NOTIFICATION_SOUND = stringPreferencesKey("notification_sound")
        val CHAT_WALLPAPER = stringPreferencesKey("chat_wallpaper")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val READ_RECEIPTS_ENABLED = booleanPreferencesKey("read_receipts_enabled")
        val TYPING_INDICATOR_ENABLED = booleanPreferencesKey("typing_indicator_enabled")
        val LOW_BANDWIDTH_MODE = booleanPreferencesKey("low_bandwidth_mode")
        val CALL_QUALITY_MODE = stringPreferencesKey("call_quality_mode")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val SEND_WITH_ENTER = booleanPreferencesKey("send_with_enter")
    }

    val preferencesFlow: Flow<NexoPreferences> = context.nexoDataStore.data.map { prefs ->
        NexoPreferences(
            accentTheme = AccentTheme.fromKey(prefs[Keys.ACCENT_THEME]),
            bubbleStyle = BubbleStyle.fromKey(prefs[Keys.BUBBLE_STYLE]),
            notificationSound = NotificationSound.fromKey(prefs[Keys.NOTIFICATION_SOUND]),
            chatWallpaper = ChatWallpaper.fromKey(prefs[Keys.CHAT_WALLPAPER]),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            readReceiptsEnabled = prefs[Keys.READ_RECEIPTS_ENABLED] ?: true,
            typingIndicatorEnabled = prefs[Keys.TYPING_INDICATOR_ENABLED] ?: true,
            lowBandwidthMode = prefs[Keys.LOW_BANDWIDTH_MODE] ?: false,
            callQualityMode = prefs[Keys.CALL_QUALITY_MODE] ?: "hd",
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            sendWithEnter = prefs[Keys.SEND_WITH_ENTER] ?: false
        )
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.nexoDataStore.edit { it[Keys.ACCENT_THEME] = theme.key }
    }

    suspend fun setBubbleStyle(style: BubbleStyle) {
        context.nexoDataStore.edit { it[Keys.BUBBLE_STYLE] = style.key }
    }

    suspend fun setNotificationSound(sound: NotificationSound) {
        context.nexoDataStore.edit { it[Keys.NOTIFICATION_SOUND] = sound.key }
    }

    suspend fun setChatWallpaper(wallpaper: ChatWallpaper) {
        context.nexoDataStore.edit { it[Keys.CHAT_WALLPAPER] = wallpaper.key }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.READ_RECEIPTS_ENABLED] = enabled }
    }

    suspend fun setTypingIndicatorEnabled(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.TYPING_INDICATOR_ENABLED] = enabled }
    }

    suspend fun setLowBandwidthMode(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.LOW_BANDWIDTH_MODE] = enabled }
    }

    suspend fun setCallQualityMode(mode: String) {
        context.nexoDataStore.edit { it[Keys.CALL_QUALITY_MODE] = mode }
    }

    suspend fun setFontScale(scale: Float) {
        context.nexoDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.3f) }
    }

    suspend fun setSendWithEnter(enabled: Boolean) {
        context.nexoDataStore.edit { it[Keys.SEND_WITH_ENTER] = enabled }
    }
}
