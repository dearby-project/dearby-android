package io.wid.dearby.entities.activity

/** 고른 구분으로 정한 값(서버 activity.md "해석 규칙"). 아무것도 고르지 않았으면 활동의 기본값 그대로다 */
data class ResolvedActivity(
    val place: ActivityPlace?,
    val eligibility: List<String>,
    val preferredEligibility: List<String>,
    val fee: String?,
    val benefits: List<String>,
    val period: ActivityRange,
    val schedules: List<ActivitySchedule>,
)

/**
 * 아직 고르지 않은 묶음 가운데 그 칸의 값을 바꿀 수 있는 묶음의 이름(서버 activity.md "표시 규칙", 묶음 순서).
 * 비어 있지 않으면 그 칸은 값 대신 `〈묶음〉을 선택하면 볼 수 있어요`를 보인다
 */
data class PendingChoices(
    private val fields: Map<ActivityChoices.Field, List<String>>,
    /** 기본 일정 id별 */
    private val schedules: Map<String, List<String>>,
    /** 더하는 일정을 가진 항목이 있고 아직 고르지 않은 묶음 */
    val adding: List<String>,
) {
    fun of(field: ActivityChoices.Field): List<String> = fields[field].orEmpty()

    fun schedule(id: String): List<String> = schedules[id].orEmpty()
}

/** 일정 카드의 한 줄: 해석된 일정, 또는 남은 묶음이 바꾸는 기본 일정(날짜 대신 안내) */
sealed interface ScheduleRow {
    data class Shown(val schedule: ActivitySchedule) : ScheduleRow

    data class Pending(val base: ActivitySchedule, val groups: List<String>) : ScheduleRow
}

/**
 * 구분(캠퍼스 · 트랙)의 해석과 표시 규칙(서버 activity.md "해석 규칙" · "표시 규칙(고르기 전 · 일부만 고름)").
 * 고른 구분은 항목 id 목록(참가 기록의 `trackIds`와 같은 모양)으로 받는다. 묶음마다 그 목록에 든 첫 항목(묶음의 항목 순서)을 고른 것으로 보고
 * 모르는 id는 버린다. 같은 칸을 여러 묶음의 항목이 덮어쓰면 뒤 묶음이 이긴다. 모두 순수 함수다
 */
object ActivityChoices {
    /** 항목이 덮어쓸 수 있는 칸(일정 제외). 순서는 서버의 칸 순서다 */
    enum class Field { Place, Eligibility, PreferredEligibility, Fee, Benefits, Period }

    /** 묶음마다 고른 항목(묶음 순서, 고르지 않은 묶음은 null) */
    fun chosen(activity: Activity, trackIds: Collection<String>): List<ActivityTrack?> =
        activity.trackGroups.map { group -> group.tracks.firstOrNull { it.id in trackIds } }

    fun resolve(activity: Activity, trackIds: Collection<String>): ResolvedActivity {
        val picked = chosen(activity, trackIds).filterNotNull()

        // 그 칸을 덮어쓴 마지막 항목의 값(통째로), 없으면 기본값
        fun <T : Any> last(get: (ActivityTrackOverrides) -> T?): T? =
            picked.asReversed().firstNotNullOfOrNull { get(it.overrides) }

        val schedules = slots(activity, picked).flatten() + additions(picked)
        return ResolvedActivity(
            place = last { it.place } ?: activity.place,
            eligibility = last { it.eligibility } ?: activity.eligibility,
            preferredEligibility = last { it.preferredEligibility }
                ?: activity.preferredEligibility,
            fee = last { it.fee } ?: activity.fee,
            benefits = last { it.benefits } ?: activity.benefits,
            period = last { it.period } ?: activity.period,
            schedules = schedules,
        )
    }

    fun pending(activity: Activity, trackIds: Collection<String>): PendingChoices {
        val chosen = chosen(activity, trackIds)

        // 바꾸는 묶음 가운데 고르지 않았고, 그보다 뒤 묶음에서 그것을 바꾸는 항목을 고르지 않은 묶음.
        // 뒤 묶음에서 고른 항목이 이미 덮어썼으면 앞 묶음을 무엇으로 골라도 값이 같다
        fun remaining(laterWins: Boolean, changes: (ActivityTrack) -> Boolean): List<String> =
            activity.trackGroups.filterIndexed { index, group ->
                chosen[index] == null &&
                    group.tracks.any(changes) &&
                    (!laterWins || chosen.drop(index + 1).none { it != null && changes(it) })
            }.map { it.name }
        return PendingChoices(
            fields = Field.entries.associateWith { field ->
                remaining(laterWins = true) { it.overrides.changes(field) }
            },
            schedules = activity.schedules.associate { base ->
                base.id to remaining(laterWins = true) { it.replaces(base.id) }
            },
            // 더하는 일정은 고른 항목의 것이 모두 붙으므로 고르지 않았으면 늘 남는다
            adding = remaining(laterWins = false) { track ->
                track.overrides.schedules.any { it.adds }
            },
        )
    }

    /**
     * 일정 카드에 그릴 줄(해석된 일정 순서). 남은 묶음이 바꾸는 기본 일정은 그 자리에 안내 줄 하나로 둔다.
     * 더하는 일정의 남은 묶음은 [PendingChoices.adding]이 따로 알린다
     */
    fun scheduleRows(
        activity: Activity,
        trackIds: Collection<String>,
        pending: PendingChoices = pending(activity, trackIds),
    ): List<ScheduleRow> {
        val picked = chosen(activity, trackIds).filterNotNull()
        val slots = slots(activity, picked)
        return activity.schedules.flatMapIndexed { index, base ->
            val groups = pending.schedule(base.id)
            if (groups.isEmpty()) {
                slots[index].map(ScheduleRow::Shown)
            } else {
                listOf(ScheduleRow.Pending(base, groups))
            }
        } + additions(picked).map(ScheduleRow::Shown)
    }

    /**
     * [before]에서 [after]로 고른 구분을 바꿨을 때 화면 값이 달라진 칸의 이름(장소 · 자격 · 참여비 · 혜택 · 활동 기간 · 일정 순서).
     * 바꾼 뒤에 값이 보이고 그 값이 전과 다르면(새로 보이거나 달라지면) 바뀐 것이다. 안내나 빈 칸이 된 칸은 세지 않는다.
     * 자격은 필수와 우대 어느 쪽이 바뀌어도 하나로 센다(iOS와 같은 판정)
     */
    fun changedFields(
        activity: Activity,
        before: Collection<String>,
        after: Collection<String>,
    ): List<String> {
        val old = visible(activity, before)
        val new = visible(activity, after)
        return old.keys.filter { name ->
            old.getValue(name).zip(new.getValue(name)).any { (a, b) -> b != Hidden && a != b }
        }
    }

    // 칸 이름별로 보이는 값들. 안내나 빈 값처럼 보이는 값이 없으면 Hidden이다. 일정은 줄 목록 하나로 견준다(안내 줄은 묶음 이름을 지운다)
    private object Hidden

    private fun visible(activity: Activity, trackIds: Collection<String>): Map<String, List<Any?>> {
        val resolved = resolve(activity, trackIds)
        val pending = pending(activity, trackIds)
        fun shown(field: Field, value: Any?): Any? {
            val empty = value == null || value == "" || value == emptyList<Any>() ||
                value == ActivityRange()
            return if (pending.of(field).isNotEmpty() || empty) Hidden else value
        }
        val rows = scheduleRows(activity, trackIds, pending).map {
            if (it is ScheduleRow.Pending) it.copy(groups = emptyList()) else it
        }
        return linkedMapOf(
            "장소" to listOf(shown(Field.Place, resolved.place)),
            "자격" to listOf(
                shown(Field.Eligibility, resolved.eligibility),
                shown(Field.PreferredEligibility, resolved.preferredEligibility),
            ),
            "참여비" to listOf(shown(Field.Fee, resolved.fee)),
            "혜택" to listOf(shown(Field.Benefits, resolved.benefits)),
            "활동 기간" to listOf(shown(Field.Period, resolved.period)),
            "일정" to listOf(rows.ifEmpty { Hidden }),
        )
    }

    /** 목록 요약에서 본 장소를 덮어쓰는 항목이 있는 묶음의 이름(목록에는 고른 구분이 없다) */
    fun groupsChangingPlace(activity: ActivitySummary): List<String> =
        activity.trackGroups.filter { group -> group.tracks.any { it.place != null } }
            .map { it.name }

    /** `캠퍼스·트랙을 선택하면 볼 수 있어요`(시안 ③-f). [what]은 `볼 수 있는 일정이에요` 같은 뒷말 */
    fun chooseText(groupNames: List<String>, what: String = "볼 수 있어요"): String {
        val joined = groupNames.joinToString("·")
        return "$joined${particle(joined, "을", "를")} 선택하면 $what"
    }

    /**
     * 상세 머리의 구분 표시(시안 ③-c~③-g): 고른 값은 ` · `로 잇고 고르지 않은 묶음은 가운뎃점으로 붙여
     * `서울 · 피지컬 AI`, `서울 · 트랙을 선택해주세요`, `캠퍼스·트랙을 선택해주세요`
     */
    fun pickerText(activity: Activity, trackIds: Collection<String>): String {
        val chosen = chosen(activity, trackIds)
        val left = activity.trackGroups.filterIndexed { index, _ -> chosen[index] == null }
            .joinToString("·") { it.name }
        val ask = if (left.isEmpty()) null else "$left${particle(left, "을", "를")} 선택해주세요"
        return (chosen.mapNotNull { it?.name } + listOfNotNull(ask)).joinToString(" · ")
    }

    /**
     * 구분을 바꾼 직후의 알림(시안 ③-i): `장소와 일정이 서울 캠퍼스 기준으로 바뀌었어요`, 셋 이상이면 `장소 외 2개 정보가 …`.
     * [changed]는 바뀐 칸 이름(알림 순서), [basis]는 `서울 캠퍼스`. 바뀐 칸이 없으면 null
     */
    fun changeText(changed: List<String>, basis: String): String? {
        val subject = when (changed.size) {
            0 -> return null
            1 -> changed[0].withSubject()
            2 -> "${changed[0]}${particle(changed[0], "과", "와")} ${changed[1].withSubject()}"
            else -> "${changed[0]} 외 ${changed.size - 1}개 정보가"
        }
        return "$subject $basis 기준으로 바뀌었어요"
    }

    private fun String.withSubject() = this + particle(this, "이", "가")

    // 끝 글자에 받침이 있으면 [withFinal], 없으면 [withoutFinal](한글이 아닌 끝 글자는 `을(를)`처럼 둘 다)
    private fun particle(word: String, withFinal: String, withoutFinal: String): String {
        val last = word.lastOrNull()?.code ?: return "$withFinal($withoutFinal)"
        if (last !in 0xAC00..0xD7A3) return "$withFinal($withoutFinal)"
        return if ((last - 0xAC00) % 28 == 0) withoutFinal else withFinal
    }

    private fun ActivityTrackOverrides.changes(field: Field): Boolean = when (field) {
        Field.Place -> place != null
        Field.Eligibility -> eligibility != null
        Field.PreferredEligibility -> preferredEligibility != null
        Field.Fee -> fee != null
        Field.Benefits -> benefits != null
        Field.Period -> period != null
    }

    // 기본 일정마다 그것을 대신하는 마지막 고른 항목의 일정들(항목 안 순서), 없으면 기본 일정. 진 항목의 대신하기는 버린다
    private fun slots(activity: Activity, picked: List<ActivityTrack>) =
        activity.schedules.map { base ->
            picked.lastOrNull { it.replaces(base.id) }
                ?.overrides?.schedules?.filter { it.replacesScheduleId == base.id }
                ?: listOf(base)
        }

    // 고른 항목의 더하는 일정을 묶음 순서로(날짜가 앞서도 끝에 온다)
    private fun additions(picked: List<ActivityTrack>) =
        picked.flatMap { track -> track.overrides.schedules.filter { it.adds } }

    private fun ActivityTrack.replaces(scheduleId: String) =
        overrides.schedules.any { it.replacesScheduleId == scheduleId }

    // 대신하는 기본 일정이 없는 항목 일정은 기본 일정 뒤에 더한다
    private val ActivitySchedule.adds get() = replacesScheduleId == null
}
