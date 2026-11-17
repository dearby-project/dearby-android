package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.assignment.Assignment
import io.wid.dearby.entities.assignment.AssignmentLabels
import io.wid.dearby.entities.assignment.Chapter
import java.time.Instant
import java.time.LocalDate

/**
 * 참가 중 카드의 한 줄 "3주차 과제 4개 중 1개를 냈어요"의 재료. [chapter]는 지금 챕터의 이름(`3주차`, 챕터가 없으면 null),
 * [total] · [submitted]는 그 챕터(없으면 활동 전체)의 과제 수와 낸 수, [nextDue]는 아직 내지 않은 과제 가운데 가장 가까운 마감이다
 */
data class ActivityTasks(
    val chapter: String?,
    val total: Int,
    val submitted: Int,
    val nextDue: Instant?,
) {
    companion object {
        /** 내가 대상인 [assignments]와 [chapters]로 만든다. 과제가 없으면 null */
        fun of(
            assignments: List<Assignment>,
            chapters: List<Chapter>,
            today: LocalDate,
            now: Instant,
        ): ActivityTasks? {
            if (assignments.isEmpty()) return null
            val currentId = AssignmentLabels.currentChapterId(chapters, today)
            val current = chapters.firstOrNull { it.id == currentId }
            val inChapter = assignments.filter { it.chapterId != null && it.chapterId == currentId }
            val group = inChapter.ifEmpty { assignments }
            val name = current?.takeIf { inChapter.isNotEmpty() }
                ?.name?.substringBefore('·')?.trim()?.takeIf { it.isNotEmpty() }
            val nextDue = assignments.filter { !it.done && !it.dueInstant.isBefore(now) }
                .minOfOrNull { it.dueInstant }
            return ActivityTasks(name, group.size, group.count { it.done }, nextDue)
        }
    }
}
