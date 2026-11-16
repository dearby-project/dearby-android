package io.wid.dearby.entities.activity

import android.content.Context
import androidx.core.content.edit
import io.wid.dearby.shared.lib.isUuid

/**
 * 활동 상세의 일정 카드에서 고른 트랙을 이 기기에 기억한다(계약 "트랙을 골라야 일정이 보입니다": 다시 열 때 그대로 둔다).
 * 열쇠는 활동 id다(웹 localStorage `dearby:tracks:{id}` · iOS UserDefaults `dearby-tracks-{id}`와 같은 뜻)
 */
class RememberedTracks(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 기억해 둔 항목 id들. 없으면 null */
    fun read(activityId: String): List<String>? = prefs.getString(activityId, null)
        ?.split(',')?.filter(::isUuid)

    fun remember(activityId: String, trackIds: List<String>) {
        prefs.edit { putString(activityId, trackIds.filter(::isUuid).joinToString(",")) }
    }

    private companion object {
        const val PREFS = "timeline_tracks"
    }
}
