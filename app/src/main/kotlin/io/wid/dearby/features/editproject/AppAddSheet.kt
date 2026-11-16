package io.wid.dearby.features.editproject

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.wid.dearby.R
import io.wid.dearby.entities.project.ProjectApi
import io.wid.dearby.entities.project.ProjectInput
import io.wid.dearby.entities.project.RelatedApp
import io.wid.dearby.entities.project.RelatedAppPreview
import io.wid.dearby.entities.project.ui.RelatedAppLabel
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.DearbyTextField
import io.wid.dearby.shared.ui.EntrySheetFrame
import io.wid.dearby.shared.ui.cardFill
import io.wid.dearby.shared.ui.dearbyCardShadow
import io.wid.dearby.shared.ui.dearbyHairline
import io.wid.dearby.shared.ui.isDearbyDark

/**
 * 관련 앱을 링크로 추가하는 시트(시안 ㉙-u8의 링크로 추가): 링크를 넣고 0.4초 멈추면 미리 보기(`GET /v1/related-apps/preview`)로
 * 이름 · 아이콘 · 출시 여부를 보이고 추가한다. 찾지 못한 앱(Google Play · 웹, App Store에서 못 찾음)은 이름을 받는다.
 * [added]는 이미 넣은 앱의 주소(서버가 바꾼 모양)이고 같은 앱이면 넣지 않는다. App Store Connect · Play Console에서 가져오기는 웹에만 있다.
 * 입력과 미리 보기는 [AppAddViewModel]이 맡고 이 진입 Composable만 닿는다
 */
@Composable
fun AppAddSheet(
    added: List<String>,
    api: ProjectApi,
    onAdd: (RelatedApp) -> Unit,
    onDismiss: () -> Unit,
) {
    val model = viewModel { AppAddViewModel(createSavedStateHandle(), api) }
    val link by model.link.collectAsState()
    val name by model.name.collectAsState()
    val preview by model.preview.collectAsState()
    AppAddContent(
        added = added,
        link = link,
        name = name,
        preview = preview,
        onLinkChange = model::onLinkChange,
        onNameChange = model::onNameChange,
        onRetry = model::retry,
        onAdd = onAdd,
        // 시트가 닫히면 이 모델이 쥔 입력과 미리 보기를 비운다
        onDismiss = {
            model.reset()
            onDismiss()
        },
    )
}

@Composable
private fun AppAddContent(
    added: List<String>,
    link: String,
    name: String,
    preview: AppPreview,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onRetry: () -> Unit,
    onAdd: (RelatedApp) -> Unit,
    onDismiss: () -> Unit,
) {
    val describe = rememberPreviewText()
    val focus = remember { FocusRequester() }

    val trimmedLink = link.trim()
    val trimmedName = name.trim()
    val loaded = (preview as? AppPreview.Loaded)?.takeIf { it.link == trimmedLink }?.app
    val duplicate = loaded?.let { ProjectInput.isAppAdded(it.url, added) } == true
    val resolvedName = loaded?.name ?: trimmedName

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
        DearbyTextField(
            value = link,
            onValueChange = onLinkChange,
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
        )
        if (trimmedLink.isNotEmpty()) {
            when (val state = preview) {
                AppPreview.Idle, AppPreview.Loading -> Loading()

                is AppPreview.Loaded -> if (state.link == trimmedLink) {
                    Found(state.app, resolvedName, duplicate, name, onNameChange)
                } else {
                    Loading()
                }

                is AppPreview.Failed -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        describe(state.failure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (state.failure.canRetry) {
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
        }
    }
}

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
        // 줄 묶음과 같은 면: 외곽선 대신 그림자(다크는 0.5dp 선)
        Surface(
            modifier = Modifier.dearbyCardShadow(isDearbyDark(), MaterialTheme.shapes.small),
            shape = MaterialTheme.shapes.small,
            color = cardFill(),
            border = dearbyHairline(),
        ) {
            RelatedAppLabel(
                app.toApp(resolvedName.ifEmpty { app.url.removePrefix("https://") }),
                Modifier.fillMaxWidth().padding(
                    horizontal = DearbySpacing.rowInset,
                    vertical = 12.dp,
                ),
                iconSize = 34.dp,
            )
        }
        if (duplicate) {
            Text(
                stringResource(R.string.app_add_duplicate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else if (app.name == null) {
            DearbyTextField(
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
            )
        }
    }
}
