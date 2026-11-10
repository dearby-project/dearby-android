package io.wid.dearby.features.editprofile

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import io.wid.dearby.entities.profile.EntryKind
import io.wid.dearby.entities.profile.ui.logo
import io.wid.dearby.shared.ui.isDearbyDark

/**
 * 종류의 아이콘. 서비스 로고는 회사 지침대로 검정(라이트) · 흰색(다크)만 쓰고(README "서비스 로고"),
 * 이메일 · 전화는 프로필의 줄과 같은 기호(청록)다. [description]이 화면 읽기 이름이다(null이면 건너뛴다)
 */
@Composable
fun EntryIcon(kind: EntryKind, description: String?, modifier: Modifier = Modifier) {
    val service = kind.service
    when {
        service != null -> Icon(
            painterResource(service.logo()),
            contentDescription = description,
            modifier = modifier,
            tint = if (isDearbyDark()) Color.White else Color.Black,
        )

        else -> Icon(
            if (kind == EntryKind.Email) Icons.Outlined.Email else Icons.Outlined.Phone,
            contentDescription = description,
            modifier = modifier,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
