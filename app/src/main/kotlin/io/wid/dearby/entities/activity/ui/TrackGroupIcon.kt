package io.wid.dearby.entities.activity.ui

import androidx.annotation.DrawableRes
import io.wid.dearby.R

/** 구분 묶음 아이콘 키(서버 activity.md "묶음") → 그림. 없거나 모르는 값은 `FORK`(갈림길) */
@DrawableRes
fun trackGroupIcon(icon: String?): Int = when (icon) {
    "LAYERS" -> R.drawable.ic_group_layers
    "BRIEFCASE" -> R.drawable.ic_group_briefcase
    "PIN" -> R.drawable.ic_group_pin
    "SCHOOL" -> R.drawable.ic_group_school
    "BOOK" -> R.drawable.ic_group_book
    else -> R.drawable.ic_group_fork
}
