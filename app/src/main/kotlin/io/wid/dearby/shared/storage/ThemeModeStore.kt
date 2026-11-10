package io.wid.dearby.shared.storage

import android.content.Context
import androidx.core.content.edit
import io.wid.dearby.shared.ui.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 화면 모드를 이 기기에 둔다(SharedPreferences `settings.xml`, 토큰이 아니라 암호화하지 않는다).
 * 앱 범위 객체라 값이 바뀌면 [mode]를 보는 화면 전체가 바로 바뀐다. 알 수 없는 저장값은 시스템으로 읽는다
 */
class ThemeModeStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(read())
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun set(mode: ThemeMode) {
        prefs.edit { putString(KEY, mode.name) }
        _mode.value = mode
    }

    private fun read(): ThemeMode = ThemeMode.entries.firstOrNull {
        it.name == prefs.getString(KEY, null)
    } ?: ThemeMode.System

    private companion object {
        const val FILE = "settings"
        const val KEY = "themeMode"
    }
}
