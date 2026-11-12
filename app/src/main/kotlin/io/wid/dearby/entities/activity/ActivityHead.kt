package io.wid.dearby.entities.activity

import io.wid.dearby.entities.program.Program

/**
 * 활동 상세 머리를 그리는 값. 목록 요약과 상세 응답이 같은 칸을 가져서 어느 쪽으로든 만든다.
 * 장소 · 활동 기간을 덮어쓰는 항목이 있는 묶음의 이름([placePending] · [periodPending])이 있으면
 * 값 대신 `〈묶음〉을 선택하면 볼 수 있어요`를 보인다
 */
data class ActivityHead(
    val id: String,
    val program: Program,
    val name: String,
    val status: RecruitmentStatus,
    val recruitment: ActivityRange,
    val period: ActivityRange,
    val place: ActivityPlace?,
    val placePending: List<String>,
    val periodPending: List<String>,
) {
    companion object {
        fun of(summary: ActivitySummary) = ActivityHead(
            id = summary.id,
            program = summary.program,
            name = summary.name,
            status = summary.recruitmentStatus,
            recruitment = summary.recruitment,
            // 목록 요약에는 항목의 활동 기간 덮어쓰기가 없다. 구분이 있으면 상세가 올 때까지 활동 기간 줄을 그리지 않는다
            period = if (summary.trackGroups.isEmpty()) summary.period else ActivityRange(),
            place = summary.place,
            placePending = ActivityChoices.groupsChangingPlace(summary),
            periodPending = emptyList(),
        )

        /** 상세 응답과 고른 구분([trackIds])으로: 장소 · 활동 기간은 해석된 값이고 남은 묶음이 있으면 안내다 */
        fun of(activity: Activity, trackIds: Collection<String>): ActivityHead {
            val resolved = ActivityChoices.resolve(activity, trackIds)
            val pending = ActivityChoices.pending(activity, trackIds)
            return ActivityHead(
                id = activity.id,
                program = activity.program,
                name = activity.name,
                status = activity.recruitmentStatus,
                recruitment = activity.recruitment,
                period = resolved.period,
                place = resolved.place,
                placePending = pending.of(ActivityChoices.Field.Place),
                periodPending = pending.of(ActivityChoices.Field.Period),
            )
        }
    }
}
