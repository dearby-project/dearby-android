package io.wid.dearby.entities.project.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.project.ProjectLabels
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.Repository
import io.wid.dearby.entities.project.displayName

/**
 * 관련 앱 한 줄의 내용(시안 ㉙-u7 · ㉙-u9): 아이콘 · 이름 · 플랫폼 · 링크 종류, 오른쪽 캡슐(`출시` · `직접 입력`).
 * 화면 읽기는 `모아 가계부, iOS · App Store, 출시, 직접 입력` 한 덩이로 읽는다. 누르는 줄 안에 놓아 쓴다
 */
@Composable
fun RelatedAppLabel(app: RelatedApp, modifier: Modifier = Modifier, iconSize: Dp = 40.dp) {
    val description = ProjectLabels.accessibilityName(app)
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RelatedAppIcon(app, iconSize)
        Column(Modifier.weight(1f)) {
            Text(
                app.displayName(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ProjectLabels.appKind(app),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (app.released == true) {
            ProjectTag(stringResource(R.string.project_tag_released), released = true)
        }
        if (app.appSource == "LINK") {
            ProjectTag(stringResource(R.string.project_tag_manual), released = false)
        }
    }
}

/**
 * GitHub 저장소 한 줄의 내용(시안 ㉙-u7): GitHub 로고 · `소유자/저장소`, 아래에 내 역할(서버가 정한 값)과 내 기여 수.
 * 폼에서는 세는 동안([counting]) 숫자 자리에 진행 표시를, 세었는데 하나도 얻지 못했으면([countFailed]) "세지 못함"을 보인다
 */
@Composable
fun RepositoryLabel(
    repository: Repository,
    modifier: Modifier = Modifier,
    counting: Boolean = false,
    countFailed: Boolean = false,
) {
    val contribution = ProjectLabels.contribution(repository)
    val extra = when {
        counting -> stringResource(R.string.project_counting)
        contribution == null && countFailed -> stringResource(R.string.project_count_failed)
        else -> null
    }
    val description = listOfNotNull(ProjectLabels.accessibilityName(repository), extra)
        .joinToString(", ")
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { GitHubMark(22.dp) }
        Column(Modifier.weight(1f)) {
            Text(
                repository.fullName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ProjectLabels.role(repository)?.let { Caption(it) }
            when {
                counting -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
                    Caption(stringResource(R.string.project_counting))
                }

                contribution != null -> Caption(contribution)

                countFailed -> Caption(stringResource(R.string.project_count_failed))
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** GitHub 로고. 회사 지침대로 글자색(라이트 검정 · 다크 흰색) 한 가지로만 칠한다(README "서비스 로고") */
@Composable
fun GitHubMark(
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Icon(
        painterResource(R.drawable.logo_github),
        contentDescription = null,
        modifier = modifier.size(size).semantics {},
        tint = tint,
    )
}
