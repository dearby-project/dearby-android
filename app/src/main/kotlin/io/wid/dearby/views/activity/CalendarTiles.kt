package io.wid.dearby.views.activity

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import io.wid.dearby.R
import io.wid.dearby.entities.calendar.CalendarFileApi
import io.wid.dearby.features.calendarfile.CalendarFileOpener
import io.wid.dearby.shared.api.ApiException
import io.wid.dearby.shared.ui.DearbyTile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 행동 타일 "캘린더 구독": 설정 › 캘린더 구독으로(로그인하지 않았으면 로그인 뒤 그리로, 웹과 같다) */
@Composable
internal fun CalendarSubscribeTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    DearbyTile(
        icon = Icons.Outlined.DateRange,
        label = stringResource(R.string.activity_calendar_subscribe),
        on = false,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * 행동 타일 "파일로 받기"(캘린더 구독과 같은 계층): 이 활동의 ics(`GET /v1/activities/{id}/calendar.ics?trackIds=`)를 받아 캘린더 앱으로
 * 연다(없으면 공유). 받은 시점의 내용이다. 승인이 필요한 활동을 확정 전에 받으면 409 `NOT_CONFIRMED` →
 * "참여가 확정된 뒤에 파일로 받을 수 있어요", 404 → "파일로 받을 일정이 없어요"(웹과 같은 문구).
 * 받는 동안은 다시 누를 수 없다. [trackIds]는 확정되지 않은 방문자가 고른 구분(빈 목록이면 공통 일정만)
 */
@Composable
internal fun CalendarFileTile(
    activityId: String,
    activityName: String,
    trackIds: List<String>,
    api: CalendarFileApi,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val notConfirmed = stringResource(R.string.calendar_file_not_confirmed)
    val none = stringResource(R.string.calendar_file_none)
    val failed = stringResource(R.string.calendar_file_failed)
    val noApp = stringResource(R.string.calendar_file_no_app)
    DearbyTile(
        icon = ImageVector.vectorResource(R.drawable.ic_download),
        label = stringResource(R.string.activity_calendar_file),
        on = false,
        enabled = !busy,
        clickLabel = stringResource(R.string.activity_calendar_file_hint),
        onClick = {
            busy = true
            scope.launch {
                try {
                    val ics = api.activity(activityId, trackIds)
                    val file = CalendarFileOpener.save(context, activityName, ics)
                    if (!CalendarFileOpener.open(context, file)) showMessage(noApp)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ApiException) {
                    showMessage(
                        when {
                            e.status == 409 && e.code == CalendarFileApi.NOT_CONFIRMED ->
                                notConfirmed

                            e.status == 404 -> none

                            else -> failed
                        },
                    )
                } catch (_: Exception) {
                    showMessage(failed)
                } finally {
                    busy = false
                }
            }
        },
        modifier = modifier,
    )
}
