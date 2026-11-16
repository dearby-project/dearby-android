package io.wid.dearby.features.editprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.dearbyCheckboxColors

// 직업 시안의 고르기 쪽(조직 · 직무 · 직급 · 희망 직무)이 함께 쓰는 부품: 뒤로 + 제목, 알약 검색 칸, 흰 바탕 + 선 카드 안의 라디오 줄.
// 시트 안에서 본문만 갈아끼우므로 시트 높이가 쪽마다 널뛰지 않게 본문 높이를 화면에서 정한다

/**
 * 고르기 본문(제목 · 검색 칸 · 목록)의 가장 큰 높이. 위에 손잡이와 아래 `고르기` 단추가 붙어 시안의 "위에서 120dp"에 가깝게 닿는다.
 * 키보드가 올라와 창이 줄면 본문이 함께 줄도록 최대값으로만 쓴다
 */
@Composable
internal fun pickerBodyHeight(): Dp = (
    LocalConfiguration.current.screenHeightDp *
        PICKER_BODY_FRACTION
    ).dp

private const val PICKER_BODY_FRACTION = 0.66f

/** 고르기 쪽의 머리: 뒤로(폼으로) 화살표와 제목 */
@Composable
internal fun PickerTitleRow(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.job_picker_back),
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** 검색 칸: 높이 56dp의 알약에 1dp 선(회색 채움 없음). 처음 열 때 바로 입력할 수 있게 초점을 준다 */
@Composable
internal fun PickerSearchField(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(56.dp).focusRequester(focus),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Search,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

/** 카드 안의 라디오 줄: 줄 전체가 하나의 선택 대상이고 오른쪽 끝에 라디오가 있다 */
@Composable
internal fun RadioRow(
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    headline: @Composable () -> Unit,
) {
    ListItem(
        headlineContent = headline,
        modifier = modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onSelect,
        ),
        supportingContent = supporting?.let(::captionSlot),
        leadingContent = leading,
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** 카드 안의 체크 줄(여럿 고르기): 줄 전체가 하나의 체크 대상이고 오른쪽 끝에 체크 칸이 있다 */
@Composable
internal fun CheckRow(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supporting: (@Composable () -> Unit)? = null,
    headline: @Composable () -> Unit,
) {
    ListItem(
        headlineContent = headline,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Checkbox,
            onValueChange = { onToggle() },
        ),
        supportingContent = supporting?.let(::captionSlot),
        trailingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = dearbyCheckboxColors(),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

// 줄의 보조 글은 보조 13(웹 ItemDescription). ListItem 기본 칸(bodyMedium)은 본문 15라 글자 크기를 바꿔 넘긴다
private fun captionSlot(content: @Composable () -> Unit): @Composable () -> Unit = {
    ProvideTextStyle(MaterialTheme.typography.bodySmall, content)
}

@Composable
internal fun PickerLoading() {
    val label = stringResource(R.string.job_picker_loading)
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
internal fun PickerLoadFailed(onRetry: () -> Unit) {
    Column(
        Modifier.padding(DearbySpacing.rowInset),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.job_picker_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
