package io.wid.dearby.entities.project.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.project.Project
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.period

/** 행 오른쪽에 보이는 관련 앱 아이콘 수(시안 ㉙-u0) */
private const val MAX_APP_ICONS = 3

/**
 * 프로젝트 행(시안 ㉙-u0, 웹 ProjectRow와 같은 칸): 이름 · 작업 기간, 오른쪽에 관련 앱 아이콘 3개까지(없으면 이름 첫 글자)와
 * GitHub 저장소 수. 프로젝트 상세 화면이 아직 없어 누르는 행이 아니다
 */
@Composable
fun ProjectRow(project: Project, modifier: Modifier = Modifier) {
    val repositories = project.gitHubRepositories.size
    ListItem(
        headlineContent = {
            Text(
                project.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier.semantics(mergeDescendants = true) {},
        supportingContent = {
            Text(
                period(project.from, project.to),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    project.relatedApps.take(MAX_APP_ICONS).forEach { AppIcon(it) }
                }
                if (repositories > 0) Repositories(repositories)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 저장소 수: GitHub 마크와 숫자. 화면 읽기에는 "GitHub 저장소 N개" 한 덩이로 읽힌다
@Composable
private fun Repositories(count: Int) {
    val description = stringResource(R.string.project_repositories_count, count)
    Row(
        Modifier.semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            painterResource(R.drawable.logo_github),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Text(
            count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

// 관련 앱 아이콘(26dp): 이름 첫 글자를 청록 바탕에 보인다. 앱 이름은 상세 화면의 몫이라 화면 읽기는 건너뛴다
@Composable
private fun AppIcon(app: RelatedApp) {
    Box(
        Modifier
            .size(26.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.primary)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initialOf(app.name),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

// 이름 첫 글자(이모지처럼 두 칸 글자도 하나로)
private fun initialOf(name: String?): String =
    if (name.isNullOrEmpty()) "" else String(Character.toChars(name.codePointAt(0)))
