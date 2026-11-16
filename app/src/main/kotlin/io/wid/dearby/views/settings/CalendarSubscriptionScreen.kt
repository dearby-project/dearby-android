package io.wid.dearby.views.settings

import android.content.ClipData
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.wid.dearby.R
import io.wid.dearby.entities.calendar.CalendarFeed
import io.wid.dearby.entities.calendar.CalendarFeedApi
import io.wid.dearby.shared.lib.openExternal
import io.wid.dearby.shared.ui.DearbyGroup
import io.wid.dearby.shared.ui.DearbyGroupDivider
import io.wid.dearby.shared.ui.DearbyGroupHeader
import io.wid.dearby.shared.ui.dearbyDialogOutline
import io.wid.dearby.widgets.loadstate.LoadFailureRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Google 캘린더 웹의 설정 › 캘린더 추가 › URL로 추가
private const val GOOGLE_ADD_BY_URL = "https://calendar.google.com/calendar/r/settings/addbyurl"

private sealed interface FeedLoad {
    data object Loading : FeedLoad

    data class Failed(val error: Throwable) : FeedLoad

    data class Loaded(val feed: CalendarFeed) : FeedLoad
}

/**
 * 캘린더 구독(계약 02 "캘린더로 내보내기", 서버 calendar-feed.md, iOS와 같은 문구): 담은 활동의 일정을 캘린더 앱이 주기적으로 가져가는
 * 주소 하나(`GET /v1/calendar-feeds/me`).
 * - `Google 캘린더에 구독`: `webcal` 주소를 받는 캘린더 앱이 있으면 그 앱으로 열고, 없으면(Google 캘린더 앱은 `webcal`도 URL 구독도
 *   받지 않는다) https 주소를 복사한 뒤 Google 캘린더 웹의 "URL로 추가"에 붙여 넣으라고 안내하고 그 페이지를 열 수 있게 한다
 * - `주소 복사`: https 주소(Google 캘린더 · Outlook의 "URL로 구독")
 * - `새 주소 만들기`: 지금 주소가 바로 끊긴다고 물은 뒤 `POST`
 */
@Composable
fun CalendarSubscriptionScreen(
    api: CalendarFeedApi,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var load by remember { mutableStateOf<FeedLoad>(FeedLoad.Loading) }
    var renewing by remember { mutableStateOf(false) }
    var confirmRenew by rememberSaveable { mutableStateOf(false) }
    var googleGuide by rememberSaveable { mutableStateOf(false) }
    val copied = stringResource(R.string.copied)
    val renewed = stringResource(R.string.calendar_renewed)
    val renewFailed = stringResource(R.string.calendar_renew_failed)
    val openFailed = stringResource(R.string.link_open_failed)

    fun show(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    suspend fun copy(text: String) {
        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text)))
    }

    suspend fun fetch() {
        load = FeedLoad.Loading
        load = try {
            FeedLoad.Loaded(api.mine())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FeedLoad.Failed(e)
        }
    }
    LaunchedEffect(Unit) { fetch() }

    fun subscribe(feed: CalendarFeed) {
        val webcal = Intent(Intent.ACTION_VIEW, feed.webcalUrl.toUri())
        val handled = webcal.resolveActivity(context.packageManager) != null &&
            runCatching { context.startActivity(webcal) }.isSuccess
        if (handled) return
        // Google 캘린더 앱은 webcal도 URL 구독도 받지 않는다: https 주소를 복사해 두고 웹의 "URL로 추가"를 안내한다
        scope.launch {
            copy(feed.url)
            googleGuide = true
        }
    }

    SettingsPage(
        title = stringResource(R.string.calendar_title),
        onBack = onBack,
        modifier = modifier,
        snackbar = snackbar,
        busy = renewing,
    ) {
        Text(
            stringResource(R.string.calendar_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp),
        )
        when (val state = load) {
            FeedLoad.Loading -> Unit

            is FeedLoad.Failed -> LoadFailureRow(
                error = state.error,
                generic = R.string.calendar_failed,
                onRetry = { scope.launch { fetch() } },
            )

            is FeedLoad.Loaded -> {
                DearbyGroup {
                    SettingsRow(
                        title = stringResource(R.string.calendar_subscribe_google),
                        icon = Icons.Outlined.EventAvailable,
                        end = RowEnd.External,
                        clickLabel = stringResource(R.string.calendar_subscribe_hint),
                        onClick = { subscribe(state.feed) },
                    )
                    DearbyGroupDivider()
                    SettingsRow(
                        title = stringResource(R.string.calendar_copy),
                        icon = Icons.Outlined.ContentCopy,
                        onClick = {
                            scope.launch {
                                copy(state.feed.url)
                                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) show(copied)
                            }
                        },
                    )
                }
                Text(
                    stringResource(R.string.calendar_copy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
                DearbyGroup(Modifier.padding(top = 16.dp)) {
                    SettingsRow(
                        title = stringResource(R.string.calendar_renew),
                        icon = Icons.Outlined.Refresh,
                        enabled = !renewing,
                        onClick = { confirmRenew = true },
                    )
                }
            }
        }
        DearbyGroupHeader(stringResource(R.string.calendar_contents))
        DearbyGroup {
            Explanation(
                R.string.calendar_contents_confirmed,
                R.string.calendar_contents_confirmed_value,
            )
            DearbyGroupDivider()
            Explanation(
                R.string.calendar_contents_selecting,
                R.string.calendar_contents_selecting_value,
            )
            DearbyGroupDivider()
            Explanation(
                R.string.calendar_contents_bookmarked,
                R.string.calendar_contents_bookmarked_value,
            )
        }
        Text(
            stringResource(R.string.calendar_delay_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        )
    }

    if (googleGuide) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { googleGuide = false },
            title = { Text(stringResource(R.string.calendar_google_title)) },
            text = { Text(stringResource(R.string.calendar_google_message)) },
            confirmButton = {
                TextButton(onClick = {
                    googleGuide = false
                    if (!context.openExternal(GOOGLE_ADD_BY_URL)) show(openFailed)
                }) { Text(stringResource(R.string.calendar_google_open)) }
            },
            dismissButton = {
                TextButton(onClick = { googleGuide = false }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        )
    }

    if (confirmRenew) {
        AlertDialog(
            modifier = dearbyDialogOutline(),
            onDismissRequest = { confirmRenew = false },
            title = { Text(stringResource(R.string.calendar_renew_title)) },
            text = { Text(stringResource(R.string.calendar_renew_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRenew = false
                    renewing = true
                    scope.launch {
                        try {
                            load = FeedLoad.Loaded(api.renew())
                            show(renewed)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            show(renewFailed)
                        } finally {
                            renewing = false
                        }
                    }
                }) {
                    Text(
                        stringResource(R.string.calendar_renew),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRenew = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun Explanation(title: Int, value: Int) {
    ListItem(
        headlineContent = {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        },
        supportingContent = {
            Text(stringResource(value), style = MaterialTheme.typography.bodySmall)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
