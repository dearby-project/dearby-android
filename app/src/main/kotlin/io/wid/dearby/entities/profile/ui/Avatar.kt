package io.wid.dearby.entities.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 사진이 없어 이름 첫 글자 원(민트 바탕에 청록 글자). 글자는 꾸밈이라 화면 읽기는 건너뛴다.
 * 시안의 32/700은 글자 계층 열 가지에 없어 화면 제목 26/700(headlineLarge)을 기본으로 쓴다. 프로필 머리 80dp,
 * 설정 카드 56dp, 프로필 수정 96dp가 함께 쓴다
 */
@Composable
fun Avatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    textStyle: TextStyle = MaterialTheme.typography.headlineLarge,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (name.isEmpty()) "" else String(Character.toChars(name.codePointAt(0))),
            style = textStyle,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
