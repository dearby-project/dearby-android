package io.wid.dearby.views.profileedit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.organization.ui.OrganizationThumbnail
import io.wid.dearby.entities.profile.CurrentJob
import io.wid.dearby.entities.profile.CurrentJobKey
import io.wid.dearby.entities.profile.EmploymentStatus
import io.wid.dearby.entities.profile.MyProfile
import io.wid.dearby.entities.profile.ProfileLimits
import io.wid.dearby.entities.profile.key
import io.wid.dearby.entities.profile.line
import io.wid.dearby.features.editprofile.PublicSwitchRow
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader

internal const val SHEET_NEW_JOB = "job-new"
internal const val SHEET_JOB = "job:"

// 현직업 줄을 가리키는 시트 이름: `job:<조직 id>|<직무 id 또는 빈 글>`. 같은 조직 · 직무는 두 번 없다
private fun CurrentJob.sheetId(): String =
    SHEET_JOB + key.organizationId + "|" + key.jobId.orEmpty()

internal fun currentJobKeyOf(sheetId: String): CurrentJobKey? {
    val (organizationId, jobId) = sheetId.removePrefix(SHEET_JOB).split("|", limit = 2)
        .takeIf { it.size == 2 } ?: return null
    return CurrentJobKey(organizationId, jobId.ifEmpty { null })
}

/**
 * 직업 묶음(세 플랫폼 구성안 v2): 지금 상태 줄(누르면 메뉴) → 고른 현직업 줄들 + `현직업 추가` → 공개 스위치.
 * 현직업 줄을 누르면 고치기 시트가 열린다. 무직일 때는 현직업 줄과 추가 줄을 숨긴다(서버: 무직이면 현직업이 없어야 한다).
 * 지금 상태와 공개는 바로 저장한다. 공개 줄은 지금 상태 · 현직업 · 희망 직무 가운데 하나라도 있어야 보인다
 * (서버는 값이 없으면 늘 비공개다)
 */
@Composable
internal fun JobGroup(
    profile: MyProfile,
    enabled: Boolean,
    onStatusChange: (EmploymentStatus?) -> Unit,
    onPublicChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
) {
    val status = EmploymentStatus.of(profile.employmentStatus)
    val jobs = profile.currentJobs
    DearbyGroupHeader(stringResource(R.string.job_group))
    DearbyGroup {
        StatusRow(status, jobs.size, enabled, onStatusChange)
        if (status != EmploymentStatus.Unemployed) {
            jobs.forEach { job ->
                DearbyGroupDivider()
                JobRow(job, enabled) { onOpen(job.sheetId()) }
            }
            if (jobs.size < ProfileLimits.CURRENT_JOBS) {
                DearbyGroupDivider()
                AddRow(stringResource(R.string.job_add), enabled) { onOpen(SHEET_NEW_JOB) }
            }
        }
        // 공개할 값이 하나도 없으면 줄을 숨긴다(서버는 그때 jobPublic을 늘 끈다. 처음 채우면 비공개로 시작한다)
        if (status != null || jobs.isNotEmpty() || profile.desiredJobs.isNotEmpty()) {
            DearbyGroupDivider()
            PublicSwitchRow(
                checked = profile.jobPublic,
                onCheckedChange = onPublicChange,
                enabled = enabled,
            )
        }
    }
}

// 지금 상태 줄: 누르면 메뉴(재직 · 학생 · 프리랜서 · 무직 · 선택 안 함). 현직업이 있는데 무직을 고르면 함께 지워진다고 한 번 묻는다
@Composable
private fun StatusRow(
    status: EmploymentStatus?,
    jobCount: Int,
    enabled: Boolean,
    onChange: (EmploymentStatus?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmingUnemployed by remember { mutableStateOf(false) }
    Box {
        ListItem(
            headlineContent = { Text(stringResource(R.string.job_status)) },
            modifier = Modifier.clickable(
                enabled = enabled,
                role = Role.DropdownList,
                onClick = { expanded = true },
            ),
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        status?.label ?: stringResource(R.string.job_status_none),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.small,
        ) {
            EmploymentStatus.entries.forEach { next ->
                DropdownMenuItem(
                    text = { Text(next.label) },
                    onClick = {
                        expanded = false
                        when {
                            next == status -> Unit

                            next == EmploymentStatus.Unemployed && jobCount > 0 ->
                                confirmingUnemployed = true

                            else -> onChange(next)
                        }
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.job_status_none)) },
                onClick = {
                    expanded = false
                    if (status != null) onChange(null)
                },
            )
        }
    }
    if (confirmingUnemployed) {
        AlertDialog(
            onDismissRequest = { confirmingUnemployed = false },
            title = { Text(stringResource(R.string.job_status_unemployed_title)) },
            text = { Text(stringResource(R.string.job_status_unemployed_message, jobCount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingUnemployed = false
                    onChange(EmploymentStatus.Unemployed)
                }) { Text(stringResource(R.string.job_status_unemployed_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingUnemployed = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

// 현직업 한 줄: 조직 로고 + `상위 조직 › 조직 · 직무 · 직급`. 줄 전체가 하나의 누르는 대상이다
@Composable
private fun JobRow(job: CurrentJob, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(job.line(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier.clickable(
            enabled = enabled,
            onClickLabel = stringResource(R.string.profile_edit_row_edit),
            role = Role.Button,
            onClick = onClick,
        ),
        leadingContent = { OrganizationThumbnail(job.organization, 40.dp) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
