package io.wid.dearby.entities.profile.ui

import androidx.annotation.DrawableRes
import io.wid.dearby.R
import io.wid.dearby.entities.profile.ServiceKind

// 서비스 로고(벡터). 출처와 조건은 README "서비스 로고". 색은 글자색(검정 · 흰색)으로만 칠한다
@DrawableRes
internal fun ServiceKind.logo(): Int = when (this) {
    ServiceKind.Github -> R.drawable.logo_github
    ServiceKind.Discord -> R.drawable.logo_discord
    ServiceKind.Line -> R.drawable.logo_line
    ServiceKind.Whatsapp -> R.drawable.logo_whatsapp
    ServiceKind.Linkedin -> R.drawable.logo_linkedin
    ServiceKind.Behance -> R.drawable.logo_behance
    ServiceKind.Pinterest -> R.drawable.logo_pinterest
    ServiceKind.Threads -> R.drawable.logo_threads
    ServiceKind.Tiktok -> R.drawable.logo_tiktok
    ServiceKind.Facebook -> R.drawable.logo_facebook
    ServiceKind.X -> R.drawable.logo_x
    ServiceKind.Instagram -> R.drawable.logo_instagram
    ServiceKind.Notion -> R.drawable.logo_notion
}
