package io.wid.dearby.features.editproject

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.project.PreviewFailure
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectInput
import io.wid.dearby.entities.project.ProjectLimits
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.RelatedAppPreview
import io.wid.dearby.entities.project.toPreviewFailure
import io.wid.dearby.entities.project.ui.RelatedAppLabel
import io.wid.dearby.shared.lib.singleLine
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.dearbyTextFieldColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private sealed interface Preview {
    data object Idle : Preview

    data object Loading : Preview

    /** [link]는 이 미리 보기를 받은 입력이다(입력이 바뀌었는데 낡은 미리 보기로 추가하지 않게) */
    data class Loaded(val link: String, val app: RelatedAppPreview) : Preview

    data class Failed(val failure: PreviewFailure) : Preview
}

/**
 * 관련 앱을 링크로 추가하는 시트(시안 ㉙-u8의 링크로 추가): 링크를 넣고 0.4초 멈추면 미리 보기(`GET /v1/related-apps/preview`)로
 * 이름 · 아이콘 · 출시 여부를 보이고 추가한다. 찾지 못한 앱(Google Play · 웹, App Store에서 못 찾음)은 이름을 받는다.
 * [added]는 이미 넣은 앱의 주소(서버가 바꾼 모양)이고 같은 앱이면 넣지 않는다. App Store Connect · Play Console에서 가져오기는 웹에만 있다
 */
@Composable
fun AppAddSheet(
    added: List<String>,
    api: ProjectApi,
    onAdd: (RelatedApp) -> Unit,
    onDismiss: () -> Unit,
) {
    var link by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<Preview>(Preview.Idle) }
    // 다시 시도를 누른 횟수(입력이 바뀔 때와 같이 앞의 요청을 취소하고 새로 건다)
    var retries by remember { mutableIntStateOf(0) }
    val describe = rememberPreviewText()
    val focus = remember { FocusRequester() }

    val trimmedLink = link.trim()
    val trimmedName = name.trim()
    val loaded = (preview as? Preview.Loaded)?.takeIf { it.link == trimmedLink }?.app
    val duplicate = loaded?.let { ProjectInput.isAppAdded(it.url, added) } == true
    val resolvedName = loaded?.name ?: trimmedName

    LaunchedEffect(trimmedLink, retries) {
        if (trimmedLink.isEmpty()) {
            preview = Preview.Idle
            return@LaunchedEffect
        }
        preview = Preview.Loading
        // 입력이 바뀌면 이 작업이 취소돼 앞의 답은 버려진다
        delay(PREVIEW_DELAY_MILLIS)
        preview = try {
            Preview.Loaded(trimmedLink, api.preview(trimmedLink))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Preview.Failed(e.toPreviewFailure())
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    EntrySheetFrame(
        title = stringResource(R.string.app_add_title),
        saveLabel = stringResource(R.string.entry_sheet_add),
        hasChanges = trimmedLink.isNotEmpty(),
        canSave = loaded != null && !duplicate && resolvedName.isNotEmpty(),
        busy = false,
        errorMessage = null,
        onSave = {
            loaded?.let { onAdd(it.toApp(trimmedName)) }
            true
        },
        onDismiss = onDismiss,
        scrollContent = true,
    ) {
        TextField(
            value = link,
            onValueChange = { link = it.singleLine(ProjectLimits.APP_URL) },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(stringResource(R.string.app_add_link)) },
            placeholder = { Text(stringResource(R.string.app_add_link_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            ),
            colors = dearbyTextFieldColors(),
        )
        if (trimmedLink.isNotEmpty()) {
            when (val state = preview) {
                Preview.Idle, Preview.Loading -> Loading()

                is Preview.Loaded -> if (state.link == trimmedLink) {
                    Found(state.app, resolvedName, duplicate, name) {
                        name = it.singleLine(ProjectLimits.APP_NAME)
                    }
                } else {
                    Loading()
                }

                is Preview.Failed -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        describe(state.failure),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (state.failure.canRetry) {
                        TextButton(onClick = { retries++ }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
        }
    }
}

private const val PREVIEW_DELAY_MILLIS = 400L

@Composable
private fun Loading() {
    val label = stringResource(R.string.app_add_loading)
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun Found(
    app: RelatedAppPreview,
    resolvedName: String,
    duplicate: Boolean,
    name: String,
    onName: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            RelatedAppLabel(
                app.toApp(resolvedName.ifEmpty { app.url.removePrefix("https://") }),
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                iconSize = 34.dp,
            )
        }
        if (duplicate) {
            Text(
                stringResource(R.string.app_add_duplicate),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else if (app.name == null) {
            TextField(
                value = name,
                onValueChange = onName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.app_add_name)) },
                supportingText = {
                    Text(
                        stringResource(
                            when (app.appLinkType) {
                                "APP_STORE" -> R.string.app_add_name_app_store
                                "GOOGLE_PLAY" -> R.string.app_add_name_google_play
                                else -> R.string.app_add_name_web
                            },
                        ),
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = dearbyTextFieldColors(),
            )
        }
    }
}
