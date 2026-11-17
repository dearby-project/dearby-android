package io.wid.dearby.features.follow

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbyMintButton

/**
 * 팔로우 단추(작은 캡슐): 팔로우하지 않았으면 민트 면에 `+ 팔로우`(시안 ⑦), 팔로우 중이면 바탕색 면에 `✓ 팔로잉`. 면 색 · 아이콘 · 글이 함께
 * 바뀐다(색만으로 알리지 않는다). 로그아웃이면 [following]이 false로 와 `팔로우`로 보이고 누르면 로그인부터 한다
 */
@Composable
fun FollowButton(
    following: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    DearbyMintButton(onClick = onClick, modifier = modifier, enabled = enabled, mint = !following) {
        Icon(
            if (following) Icons.Outlined.Check else Icons.Outlined.Add,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(if (following) R.string.follow_on else R.string.follow_off))
    }
}

/** `팔로워 1,204명`: 숫자는 굵은 본문색, 나머지는 보조색(개수 줄과 같은 모양). 누가 팔로우했는지는 어디에도 보이지 않는다 */
@Composable
fun FollowerCountLine(count: Int, modifier: Modifier = Modifier) {
    val numberColor = MaterialTheme.colorScheme.onSurface
    val text = stringResource(R.string.follow_count, count)
    val number = "%,d".format(count)
    val start = text.indexOf(number)
    Text(
        buildAnnotatedString {
            append(text)
            if (start >= 0) {
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = numberColor),
                    start,
                    start + number.length,
                )
            }
        },
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
