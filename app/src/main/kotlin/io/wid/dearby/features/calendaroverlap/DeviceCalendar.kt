package io.wid.dearby.features.calendaroverlap

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import androidx.core.content.edit
import io.wid.dearby.entities.calendar.CalendarOverlap
import io.wid.dearby.entities.calendar.OverlapPlan
import io.wid.dearby.entities.calendar.OverlapResult
import io.wid.dearby.entities.calendar.PersonalEvent
import io.wid.dearby.entities.calendar.TimeSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 기기 캘린더(`CalendarContract`)에서 개인 일정을 읽어 활동의 회차와 비교한다. 읽기 권한(`READ_CALENDAR`)이 있을 때만 부른다.
 * 기기 안에서만 비교한다: 읽은 일정은 서버로 보내지 않고 저장하지 않으며 결과를 돌려준 뒤 버린다
 */
object DeviceCalendar {
    // 한 번에 묻는 이벤트 수(SQLite 변수 한도 아래)
    private const val ID_CHUNK = 400

    // 펼친 회차 쪽에서는 모든 제공자가 주는 칸만 읽는다. 거를 칸(한가함 · 거절 · 취소 · UID · 설명)은 이벤트 표에서 읽는다
    private val InstanceProjection = arrayOf(
        CalendarContract.Instances.EVENT_ID,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
    )

    private val EventProjection = arrayOf(
        CalendarContract.Events._ID,
        CalendarContract.Events.AVAILABILITY,
        CalendarContract.Events.SELF_ATTENDEE_STATUS,
        CalendarContract.Events.STATUS,
        CalendarContract.Events.UID_2445,
        CalendarContract.Events.DESCRIPTION,
    )

    /**
     * [plan]의 회차와 겹치는 개인 일정을 찾아 결과를 만든다. 반복 일정은 `Instances`로 펼쳐 읽는다.
     * 세지 않는 것: 종일, 거절한 일정(`SELF_ATTENDEE_STATUS`), "한가함"(`AVAILABILITY`), 취소된 항목,
     * Dearby에서 내보낸 같은 활동의 항목(`UID_2445` · 설명, [CalendarOverlap.isFromActivity])
     */
    suspend fun compare(context: Context, plan: OverlapPlan): OverlapResult =
        withContext(Dispatchers.IO) {
            val spans = plan.spans
            if (spans.isEmpty()) return@withContext CalendarOverlap.result(spans, emptyList())
            val resolver = context.applicationContext.contentResolver
            val personal = instances(
                resolver,
                spans.minOf { it.span.start },
                spans.maxOf { it.span.end },
            )
            // 시간이 겹치는 것만 이벤트 표를 본다
            val candidates = CalendarOverlap.candidates(spans, personal)
            val skipped = skippedEventIds(resolver, candidates.map { it.eventId }.distinct(), plan)
            CalendarOverlap.result(spans, candidates.filter { it.eventId !in skipped })
        }

    // [begin, end] 안에 걸치는 일정의 회차들(반복 일정은 펼친 회차). 종일은 여기서 뺀다
    private fun instances(resolver: ContentResolver, begin: Long, end: Long): List<PersonalEvent> {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .also {
                ContentUris.appendId(it, begin)
                ContentUris.appendId(it, end)
            }
            .build()
        val out = mutableListOf<PersonalEvent>()
        resolver.query(uri, InstanceProjection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getInt(4) == 1) continue
                val start = cursor.getLong(2)
                out += PersonalEvent(
                    eventId = cursor.getLong(0),
                    title = cursor.getString(1).orEmpty().trim(),
                    span = TimeSpan(start, maxOf(start, cursor.getLong(3))),
                )
            }
        }
        return out
    }

    // 세지 않을 이벤트 id: 한가함 · 거절 · 취소, 그리고 이 활동에서 내보낸 항목
    private fun skippedEventIds(
        resolver: ContentResolver,
        ids: List<Long>,
        plan: OverlapPlan,
    ): Set<Long> {
        val out = mutableSetOf<Long>()
        ids.chunked(ID_CHUNK).forEach { chunk ->
            val selection = "${CalendarContract.Events._ID} IN (${chunk.joinToString(",") { "?" }})"
            resolver.query(
                CalendarContract.Events.CONTENT_URI,
                EventProjection,
                selection,
                chunk.map { it.toString() }.toTypedArray(),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val free = cursor.getInt(1) == CalendarContract.Events.AVAILABILITY_FREE
                    val declined =
                        cursor.getInt(2) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                    val canceled = cursor.getInt(3) == CalendarContract.Events.STATUS_CANCELED
                    val exported = CalendarOverlap.isFromActivity(
                        uid = cursor.getString(4),
                        description = cursor.getString(5),
                        activityId = plan.activityId,
                        scheduleIds = plan.scheduleIds,
                    )
                    if (free || declined || canceled || exported) out += cursor.getLong(0)
                }
            }
        }
        return out
    }
}

/**
 * 캘린더 권한을 이 앱이 물어 봤는지 기억한다(설정 › 권한의 "아직 묻지 않음"과 "허용 안 됨"을 가른다). 사용자 데이터가 아니다
 */
class CalendarPermissionMemory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val asked: Boolean get() = prefs.getBoolean(ASKED, false)

    fun markAsked() = prefs.edit { putBoolean(ASKED, true) }

    private companion object {
        const val PREFS = "calendar_permission"
        const val ASKED = "asked"
    }
}
