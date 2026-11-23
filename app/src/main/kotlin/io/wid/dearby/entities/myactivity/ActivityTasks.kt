package io.wid.dearby.entities.myactivity

import io.wid.dearby.entities.assignment.Assignment
import io.wid.dearby.entities.assignment.AssignmentApi
import io.wid.dearby.entities.assignment.AssignmentLabels
import io.wid.dearby.entities.assignment.Chapter
import io.wid.dearby.shared.lib.SeoulZone
import kotlinx.coroutines.CancellationException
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
        /** 활동 하나의 과제 · 챕터를 받아 만든다. 과제가 없거나 받지 못하면 null(챕터만 못 받으면 챕터 없이 만든다) */
        suspend fun load(api: AssignmentApi, activityId: String, now: Instant): ActivityTasks? =
            try {
                val list = api.mine(activityId)
                if (list.isEmpty()) {
                    null
                } else {
                    val chapters = try {
                        api.chapters(activityId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                    of(list, chapters, now.atZone(SeoulZone).toLocalDate(), now)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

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
            // 웹의 `todoOf`와 `dueDday`가 같이 고르는 마감: 아직 안 낸 것 가운데 열렸고 마감이 지나지 않은 것 중 가장 가까운 것
            val nextDue = assignments.filter {
                !it.done && !it.notOpenYet(now) &&
                    !it.dueInstant.isBefore(now)
            }
                .minOfOrNull { it.dueInstant }
            return ActivityTasks(name, group.size, group.count { it.done }, nextDue)
        }
    }
}
