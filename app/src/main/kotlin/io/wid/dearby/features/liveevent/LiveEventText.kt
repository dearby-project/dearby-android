package io.wid.dearby.features.liveevent

import android.content.Context
import io.wid.dearby.R
import io.wid.dearby.entities.activity.ActivityLabels
import io.wid.dearby.entities.activity.ActivityPlace
import io.wid.dearby.entities.activity.ScheduleChanges

/**
 * 진행 중 알림의 글. [title]은 활동 이름(일정 이름이 있으면 함께, 홈의 "오늘" 카드와 같다), [text]는 접힌 한 줄(지금 · 시작 전의 첫 항목 ·
 * 끝났어요), [detail]은 펼친 두 줄(한 줄 + 다음 항목과 시각), [sub]는 머리에 붙는 표시(바뀐 일정 · 보강과 크로노미터가 무엇까지인지).
 * 고를 시간대는 제목 대신 "고를 항목 n개"다(계약: 고르는 화면이 아닌 곳에는 고를 항목의 제목을 보이지 않는다)
 */
data class LiveEventText(
    val title: String,
    val text: String,
    val detail: String?,
    val sub: String?,
) {
    companion object {
        fun of(context: Context, view: LiveEventView): LiveEventText {
            val block = view.card.block
            val title = listOfNotNull(
                ActivityLabels.nonEmpty(block.activityName),
                ActivityLabels.nonEmpty(block.title),
            ).joinToString(" · ").ifEmpty { context.getString(R.string.app_name) }
            val marks = listOfNotNull(
                ScheduleChanges.CHANGED.takeIf { block.changed },
                ScheduleChanges.MAKEUP.takeIf { block.makeup },
            )
            val blockPlace = place(block.place)

            fun line(entry: TimedEntry, withPlace: Boolean): String {
                val e = entry.entry
                val name = if (e.isChoice) {
                    context.getString(R.string.timetable_choice_count, e.count ?: 0)
                } else {
                    ActivityLabels.nonEmpty(e.item?.title).orEmpty()
                }
                val where = if (!withPlace ||
                    e.isChoice
                ) {
                    null
                } else {
                    place(e.item?.place) ?: blockPlace
                }
                return listOfNotNull(name, where).joinToString(" · ")
            }

            fun nextLine(entry: TimedEntry?): String? = entry?.let {
                context.getString(R.string.live_next, it.start.clock(), line(it, withPlace = false))
            }

            val text: String
            val detail: String?
            val until: String?
            when (view.phase) {
                LivePhase.Before -> {
                    val first = view.first
                    text = if (first != null) {
                        context.getString(
                            R.string.live_first,
                            first.start.clock(),
                            line(first, true),
                        )
                    } else {
                        listOfNotNull(
                            context.getString(R.string.live_starts, view.start.clock()),
                            blockPlace,
                        ).joinToString(" · ")
                    }
                    detail = nextLine(view.next)?.let { "$text\n$it" }
                    until = context.getString(R.string.live_until_start)
                }

                LivePhase.Live -> {
                    val current = view.current
                    val next = nextLine(view.next)
                    text = when {
                        current != null -> context.getString(R.string.live_now, line(current, true))

                        view.entries.isEmpty() -> listOfNotNull(
                            context.getString(R.string.live_until_end, view.end.clock()),
                            blockPlace,
                        ).joinToString(" · ")

                        // 일정 사이의 빈 시간: 다음 줄만
                        else -> next ?: context.getString(R.string.live_until_end, view.end.clock())
                    }
                    detail = next?.takeIf { current != null }?.let { "$text\n$it" }
                    until = context.getString(
                        if (view.next !=
                            null
                        ) {
                            R.string.live_until_next
                        } else {
                            R.string.live_until_finish
                        },
                    )
                }

                LivePhase.Ended -> {
                    text = context.getString(R.string.home_today_ended)
                    detail = null
                    until = null
                }
            }
            return LiveEventText(
                title = title,
                text = text,
                detail = detail,
                sub = (marks + listOfNotNull(until)).joinToString(" · ").ifEmpty { null },
            )
        }

        /** 항목의 제목. 고를 항목이면 제목 대신 "고를 항목 n개"(계약: 고르는 화면이 아닌 곳에는 고를 항목의 제목을 보이지 않는다) */
        fun entryTitle(context: Context, entry: TimedEntry): String = if (entry.entry.isChoice) {
            context.getString(R.string.timetable_choice_count, entry.entry.count ?: 0)
        } else {
            ActivityLabels.nonEmpty(entry.entry.item?.title).orEmpty()
        }

        /** 항목의 장소(없으면 칸의 장소). 고를 항목은 장소를 보이지 않는다 */
        fun entryPlace(entry: TimedEntry, view: LiveEventView): String? =
            if (entry.entry.isChoice) {
                null
            } else {
                place(entry.entry.item?.place) ?: place(entry.card.block.place)
            }

        /** 칸의 장소 */
        fun blockPlace(view: LiveEventView): String? = place(view.card.block.place)

        private fun place(place: ActivityPlace?): String? = place?.let {
            ActivityLabels.nonEmpty(it.name) ?: ActivityLabels.nonEmpty(it.short)
        }
    }
}
