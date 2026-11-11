package io.wid.dearby.entities.program.ui

import androidx.annotation.DrawableRes
import io.wid.dearby.R

/** 종류 아이콘(시안 `kd`). 해커톤과 워크숍은 같은 키보드이고, 모르는 종류는 점 셋이다 */
@DrawableRes
fun programKindIcon(kind: String): Int = when (kind) {
    "BOOTCAMP" -> R.drawable.ic_kind_bootcamp
    "CLUB" -> R.drawable.ic_kind_club
    "CONTEST" -> R.drawable.ic_kind_contest
    "HACKATHON", "WORKSHOP" -> R.drawable.ic_kind_keyboard
    "STUDY" -> R.drawable.ic_kind_study
    "CONFERENCE" -> R.drawable.ic_kind_conference
    "MEETUP" -> R.drawable.ic_kind_meetup
    "LECTURE" -> R.drawable.ic_kind_lecture
    else -> R.drawable.ic_kind_other
}
