package io.wid.dearby.entities.activity

/**
 * 구분(캠퍼스 · 트랙)의 "표시 규칙"(서버 activity.md "표시 규칙(고르기 전 · 일부만 고름)"): 고르기 전에는 항목이 덮어쓰는 칸의 값을
 * 나열하지 않고 어떤 묶음을 골라야 볼 수 있는지 안내한다. 이 앱은 아직 고르는 화면이 없어 모든 묶음이 "고르지 않음"이고,
 * 그래서 남은 묶음은 그 칸을 덮어쓰는 항목이 하나라도 있는 묶음 전부다. 덮어쓰기가 없는 칸은 기본값 그대로다.
 * iOS `ActivityChoices`, 웹 `entities/activity/lib/choices.ts`와 같은 판정과 문구다
 */
object ActivityChoices {
    /** 항목이 덮어쓸 수 있는 칸(일정 제외) */
    enum class Field { Place, Eligibility, Fee, Benefits, Period }

    /** 그 칸을 덮어쓰는 항목이 있는 묶음의 이름(묶음 순서) */
    fun groupsChanging(activity: Activity, field: Field): List<String> =
        activity.trackGroups.filter { group ->
            group.tracks.any { track ->
                val overrides = track.overrides
                when (field) {
                    Field.Place -> overrides.place != null
                    Field.Eligibility -> overrides.eligibility != null
                    Field.Fee -> overrides.fee != null
                    Field.Benefits -> overrides.benefits != null
                    Field.Period -> overrides.period != null
                }
            }
        }.map { it.name }

    /** 그 기본 일정을 대신하는 일정을 가진 항목이 있는 묶음의 이름 */
    fun groupsReplacing(activity: Activity, scheduleId: String): List<String> =
        activity.trackGroups.filter { group ->
            group.tracks.any { track ->
                track.overrides.schedules.any { it.replacesScheduleId == scheduleId }
            }
        }.map { it.name }

    /** 기본 일정에 더하는 일정을 가진 항목이 있는 묶음의 이름 */
    fun groupsAdding(activity: Activity): List<String> = activity.trackGroups.filter { group ->
        group.tracks.any { track ->
            track.overrides.schedules.any { it.replacesScheduleId == null }
        }
    }.map { it.name }

    /** 목록 요약에서 본 장소를 덮어쓰는 항목이 있는 묶음의 이름 */
    fun groupsChangingPlace(activity: ActivitySummary): List<String> =
        activity.trackGroups.filter { group -> group.tracks.any { it.place != null } }
            .map { it.name }

    /** `캠퍼스·트랙을 선택하면 볼 수 있어요`(시안 ③-f). [what]은 `볼 수 있는 일정이에요` 같은 뒷말 */
    fun chooseText(groupNames: List<String>, what: String = "볼 수 있어요"): String {
        val joined = groupNames.joinToString("·")
        return "$joined${objectParticle(joined)} 선택하면 $what"
    }

    // 받침이 있으면 `을`, 없으면 `를`(한글이 아닌 끝 글자는 `을(를)`)
    private fun objectParticle(word: String): String {
        val last = word.lastOrNull()?.code ?: return "을(를)"
        if (last !in 0xAC00..0xD7A3) return "을(를)"
        return if ((last - 0xAC00) % 28 == 0) "를" else "을"
    }
}
