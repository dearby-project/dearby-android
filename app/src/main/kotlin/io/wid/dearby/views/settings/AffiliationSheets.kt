package io.wid.dearby.views.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.affiliation.ClubRequestRules
import io.wid.dearby.entities.organization.Organization
import io.wid.dearby.entities.organization.OrganizationApi
import io.wid.dearby.entities.organization.subtitle
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.EntrySheetFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val SEARCH_DELAY_MS = 300L
private const val QUERY_MAX = 100
private val EmailShape = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""")

/** 조직과 상위 조직의 홈페이지 도메인(가까운 것부터). 비면 메일로 확인할 수 없는 조직이다 */
private fun Organization.domains(): List<String> =
    (listOf(homepageDomain) + ancestors.reversed().map { it.homepageDomain })
        .mapNotNull { it?.trim()?.lowercase()?.takeIf(String::isNotEmpty) }
        .distinct()

/** 주소의 도메인이 [domains] 가운데 하나와 같거나 그 하위 도메인인지(서버와 같은 판정) */
private fun matchesDomain(email: String, domains: List<String>): Boolean {
    val domain = email.substringAfterLast('@').lowercase()
    return domains.any { domain == it || domain.endsWith(".$it") }
}

/**
 * 소속 추가 시트: 조직 찾기(이름, `GET /v1/organizations?q=`) → 하위 조직이 있으면 그 아래에서 고르기(학과처럼 최하위 조직만 소속이
 * 된다) → 기관 메일 주소 → "인증 메일 받기". 동아리는 메일로 인증하지 않아 고르지 않는다. 고른 조직과 상위 조직에 홈페이지 도메인이
 * 없으면 메일로 확인할 수 없다고 알리고, 주소의 도메인이 맞지 않으면 보내기 전에 막는다(서버 400 `EMAIL_DOMAIN_MISMATCH`를 피한다).
 * [initial]이 있으면(기한이 지난 소속의 "다시 인증") 그 조직의 메일 단계로 연다
 */
@Composable
internal fun AddAffiliationSheet(
    organizations: OrganizationApi,
    initial: Organization?,
    onSend: (Organization, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Organization>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    var parent by remember { mutableStateOf<Organization?>(null) }
    var picked by remember { mutableStateOf<Organization?>(null) }
    // 고른 조직: 상위 사슬 · 도메인을 받으려고 한 건으로 다시 받는다(목록 항목에는 이름 사슬만 있다)
    var target by remember { mutableStateOf(initial) }
    var loadingPick by remember { mutableStateOf(false) }
    var clubHint by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }

    suspend fun pick(organization: Organization) {
        loadingPick = true
        try {
            picked = organizations.get(organization.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            searchFailed = true
            target = null
        } finally {
            loadingPick = false
        }
    }
    LaunchedEffect(target?.id) { target?.let { pick(it) } }
    // 이름으로 찾기(입력이 멈추면), 상위 조직을 골랐으면 그 하위 조직
    LaunchedEffect(query, parent?.id) {
        val under = parent
        if (under == null && query.isBlank()) {
            results = emptyList()
            return@LaunchedEffect
        }
        if (under == null) delay(SEARCH_DELAY_MS)
        searching = true
        searchFailed = false
        try {
            results = if (under != null) {
                organizations.children(under.id).items
            } else {
                organizations.search(query.trim().take(QUERY_MAX)).items
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            searchFailed = true
        } finally {
            searching = false
        }
    }

    val chosen = picked
    val domains = chosen?.domains().orEmpty()
    val trimmed = email.trim()
    val shaped = EmailShape.matches(trimmed)
    val matches = shaped && matchesDomain(trimmed, domains)
    EntrySheetFrame(
        title = stringResource(R.string.affiliation_add_title),
        saveLabel = stringResource(R.string.affiliation_send),
        hasChanges = chosen != null || trimmed.isNotEmpty(),
        canSave = chosen != null && domains.isNotEmpty() && matches,
        busy = false,
        errorMessage = null,
        scrollContent = true,
        onSave = {
            chosen?.let { onSend(it, trimmed) }
            true
        },
        onDismiss = onDismiss,
    ) {
        if (chosen != null) {
            ListItem(
                overlineContent = chosen.ancestors.takeIf { it.isNotEmpty() }?.let { chain ->
                    { Text(chain.joinToString(" › ") { it.name }) }
                },
                headlineContent = {
                    Text(chosen.name, style = MaterialTheme.typography.titleMedium)
                },
                trailingContent = if (initial == null) {
                    {
                        TextButton(onClick = {
                            picked = null
                            target = null
                            email = ""
                        }) { Text(stringResource(R.string.affiliation_change_org)) }
                    }
                } else {
                    null
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            if (domains.isEmpty()) {
                Hint(stringResource(R.string.affiliation_failed_no_domain), error = true)
            } else {
                val domainText = domains.joinToString(" · ")
                DearbyTextField(
                    value = email,
                    onValueChange = { email = it.take(254) },
                    label = { Text(stringResource(R.string.affiliation_email_label)) },
                    singleLine = true,
                    isError = shaped && !matches,
                    supportingText = {
                        Text(
                            if (shaped && !matches) {
                                stringResource(R.string.affiliation_email_mismatch, domainText)
                            } else {
                                stringResource(R.string.affiliation_email_hint, domainText)
                            },
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Hint(stringResource(R.string.affiliation_email_note))
            }
        } else if (loadingPick || target != null) {
            Progress()
        } else {
            val under = parent
            if (under != null) {
                ListItem(
                    headlineContent = {
                        Text(stringResource(R.string.affiliation_pick_child, under.name))
                    },
                    trailingContent = {
                        TextButton(onClick = { parent = null }) {
                            Text(stringResource(R.string.affiliation_back_to_search))
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            } else {
                DearbyTextField(
                    value = query,
                    onValueChange = {
                        query = it.take(QUERY_MAX)
                        clubHint = false
                    },
                    label = { Text(stringResource(R.string.affiliation_search_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (clubHint) Hint(stringResource(R.string.affiliation_club_hint))
            when {
                searching -> Progress()

                searchFailed -> Hint(
                    stringResource(R.string.affiliation_search_failed),
                    error = true,
                )

                results.isEmpty() && (parent != null || query.isNotBlank()) ->
                    Hint(stringResource(R.string.affiliation_search_empty))
            }
            OrganizationChoices(results) { organization ->
                when {
                    organization.kind == "CLUB" -> clubHint = true
                    (organization.childCount ?: 0) > 0 -> parent = organization
                    else -> target = organization
                }
            }
        }
    }
}

@Composable
private fun OrganizationChoices(items: List<Organization>, onPick: (Organization) -> Unit) {
    Column {
        items.forEach { organization ->
            ListItem(
                overlineContent = organization.subtitle()?.let { { Text(it) } },
                headlineContent = { Text(organization.name) },
                supportingContent = if ((organization.childCount ?: 0) > 0) {
                    { Text(stringResource(R.string.affiliation_pick_child, organization.name)) }
                } else {
                    null
                },
                modifier = Modifier.clickableRow(enabled = true) { onPick(organization) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

@Composable
private fun Hint(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun Progress() {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
}

/**
 * 동아리 등록 요청 시트(계약 02 "동아리", 서버 affiliation.md "동아리 등록 요청"): 이름(100자) · 소개(1000자, 선택) · 공식 링크(https) ·
 * 교내 동아리면 학교(이름으로 찾아 고른다, 선택). 운영자가 확인하고 등록한다. 실패하면 시트에 문장을 둔다
 */
@Composable
internal fun ClubRequestSheet(
    organizations: OrganizationApi,
    onSend: suspend (String, String?, String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var schoolQuery by remember { mutableStateOf("") }
    var schools by remember { mutableStateOf<List<Organization>>(emptyList()) }
    var school by remember { mutableStateOf<Organization?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.club_request_failed)
    LaunchedEffect(schoolQuery) {
        if (schoolQuery.isBlank() || school != null) {
            schools = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DELAY_MS)
        schools = runCatching {
            organizations.search(schoolQuery.trim().take(QUERY_MAX)).items
                .filter { it.kind == "SCHOOL" && it.ancestorNames.isEmpty() }
                .take(5)
        }.getOrDefault(emptyList())
    }
    val urlValid = ClubRequestRules.validUrl(url)
    EntrySheetFrame(
        title = stringResource(R.string.club_request_title),
        saveLabel = stringResource(R.string.club_request_send),
        hasChanges = name.isNotBlank() || description.isNotBlank() || url.isNotBlank(),
        canSave = name.isNotBlank() && urlValid,
        busy = false,
        errorMessage = error,
        scrollContent = true,
        onSave = {
            error = null
            try {
                onSend(
                    name.trim(),
                    description.trim().ifEmpty { null },
                    url.trim(),
                    school?.id,
                )
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = failed
                false
            }
        },
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DearbyTextField(
                value = name,
                onValueChange = { name = it.replace("\n", "").take(ClubRequestRules.NAME_MAX) },
                label = { Text(stringResource(R.string.club_request_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            DearbyTextField(
                value = description,
                onValueChange = { description = it.take(ClubRequestRules.DESCRIPTION_MAX) },
                label = { Text(stringResource(R.string.club_request_description)) },
                modifier = Modifier.fillMaxWidth(),
            )
            DearbyTextField(
                value = url,
                onValueChange = { url = it.trim().take(ClubRequestRules.URL_MAX) },
                label = { Text(stringResource(R.string.club_request_url)) },
                singleLine = true,
                isError = url.isNotEmpty() && !urlValid,
                supportingText = if (url.isNotEmpty() && !urlValid) {
                    { Text(stringResource(R.string.club_request_url_error)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            val chosen = school
            if (chosen != null) {
                ListItem(
                    overlineContent = { Text(stringResource(R.string.club_request_school)) },
                    headlineContent = { Text(chosen.name) },
                    trailingContent = {
                        TextButton(onClick = {
                            school = null
                            schoolQuery = ""
                        }) { Text(stringResource(R.string.club_request_school_clear)) }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            } else {
                DearbyTextField(
                    value = schoolQuery,
                    onValueChange = { schoolQuery = it.take(QUERY_MAX) },
                    label = { Text(stringResource(R.string.club_request_school)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OrganizationChoices(schools) { school = it }
            }
        }
    }
}
