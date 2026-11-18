package io.wid.dearby.shared.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * 입력 칸(시안 `.search`): 옅은 트랙색(`--fill`) 면에 모서리 12, 테두리 없음, 글자 17/400(bodyLarge).
 * Material 3 OutlinedTextField 그대로라 라벨은 위로 올라가고 초점은 청록 2dp 선, 오류는 오류색 선이다.
 * 색 · 모서리가 화면마다 달라지지 않게 시트의 입력 칸은 모두 이것을 쓴다
 */
@Composable
fun DearbyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        supportingText = supportingText,
        isError = isError,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.small,
        colors = dearbyOutlinedTextFieldColors(),
    )
}

/** 입력 칸 색: 면은 트랙색, 쉬는 상태의 테두리는 3:1 선([fieldBorder]), 초점은 청록 */
@Composable
fun dearbyOutlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = trackFill(),
    unfocusedContainerColor = trackFill(),
    errorContainerColor = trackFill(),
    disabledContainerColor = trackFill(),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    // 쉬는 상태의 경계선은 3:1(트랙색 면만으로는 흰 바탕과 1.13:1이라 칸이 안 보인다)
    unfocusedBorderColor = fieldBorder(),
    errorBorderColor = MaterialTheme.colorScheme.error,
    disabledBorderColor = fieldBorder().copy(alpha = 0.5f),
)

/** 묶음 카드 안에 놓는 입력 칸: 면도 밑줄도 없다(카드의 바탕색과 선이 칸을 감싼다. 웹 FieldGroup 안의 Input) */
@Composable
fun dearbyInlineTextFieldColors(): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)
