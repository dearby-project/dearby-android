package io.wid.dearby.views.regionactivities

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.region.RegionFilter
import io.wid.dearby.entities.region.RegionList
import io.wid.dearby.entities.region.RegionQuery
import io.wid.dearby.features.follow.SeriesFollowRow
import io.wid.dearby.shared.lib.ApproxLocation
import io.wid.dearby.shared.lib.openAppSettings
import io.wid.dearby.shared.lib.seoulToday
import io.wid.dearby.shared.ui.DearbyChip
import io.wid.dearby.shared.ui.DearbyEmptyState
import io.wid.dearby.shared.ui.DearbyOutlineButton
import io.wid.dearby.shared.ui.DearbyScreenTitle
import io.wid.dearby.shared.ui.DearbySnackbarHost
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.shared.ui.rememberNow
import io.wid.dearby.widgets.activitylist.FeedSectionTitle
import io.wid.dearby.widgets.activitylist.activityFeedItems
import kotlinx.coroutines.launch

/**
 * "지역으로 찾기"의 활동 목록(계약 "발견" › "지역으로 찾기"): 위에 조건 칩(내 주변 · 온라인 · 시 · 도, 하나만 고른다), 시 · 도면 시 · 군 · 구 칩,
 * 내 주변이면 반경 3 · 10 · 30km. 줄은 발견의 다른 목록과 같고 내 주변 · 조직 주변이면 줄마다 거리가 붙는다.
 * 조직 화면의 "주변 활동" "모두"로 열면(조직 주변) 조건 칩 없이 반경만 고른다.
 * "내 주변"을 누를 때(또는 그 조건으로 열 때) 처음으로 위치 권한을 묻는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegionActivitiesScreen(
    model: RegionActivitiesViewModel,
    onBack: () -> Unit,
    onOpenActivity: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ui by model.ui.collectAsState()
    val feed by model.feed.collectAsState()
    val followedSeries by model.followedSeries.collectAsState()
    val seriesBusy by model.seriesBusy.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val notice by model.notice.collectAsState()
    val noticeText = notice?.let { stringResource(it) }
    LaunchedEffect(noticeText) {
        if (noticeText != null) {
            model.noticeShown()
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(noticeText)
        }
    }
    val context = LocalContext.current
    val now = rememberNow()
    val today by remember { derivedStateOf { seoulToday(now.value) } }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val byOrganization = ui.filter is RegionFilter.Organization

    val request = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) model.locate(context) else model.locationDenied() }
    // "내 주변": 권한이 있으면 바로 읽는다. 없으면 안내 화면의 "내 위치로 찾기"를 누를 때 처음 묻는다
    val askLocation = {
        if (ApproxLocation.granted(context)) {
            model.locate(context)
        } else {
            request.launch(ApproxLocation.PERMISSION)
        }
    }
    // 회전해도 처음 한 번만(이미 허용한 기기에서 "내 주변"으로 열렸을 때)
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (asked) return@LaunchedEffect
        asked = true
        if (ui.filter is RegionFilter.Nearby && ApproxLocation.granted(context)) {
            model.locate(context)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    DearbyScreenTitle(
                        stringResource(
                            if (byOrganization) {
                                R.string.organization_section_nearby
                            } else {
                                R.string.region_title
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        snackbarHost = { DearbySnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    try {
                        model.refresh()
                    } finally {
                        refreshing = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            val location = ui.location
            val nearbyWaiting = ui.filter is RegionFilter.Nearby && location !is LocationState.Ready
            val widerRadius = model.widerRadius()
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (!byOrganization) {
                    item(key = "filters") {
                        FilterChips(
                            filter = ui.filter,
                            regions = ui.regions,
                            onNearby = {
                                model.chooseNearby()
                                if (ApproxLocation.granted(context)) model.locate(context)
                            },
                            onChoose = model::choose,
                        )
                    }
                    (ui.filter as? RegionFilter.Province)?.let { province ->
                        item(key = "cities") { CityChips(province, ui.regions, model::choose) }
                    }
                }
                if (ui.filter is RegionFilter.Nearby || byOrganization) {
                    item(key = "radius") { RadiusChips(ui.radiusKm, model::chooseRadius) }
                }
                item(key = "title") {
                    val radius = ui.radiusKm
                    val (title, sub) = when (val f = ui.filter) {
                        RegionFilter.Nearby ->
                            stringResource(R.string.region_title_nearby) to
                                stringResource(R.string.region_sub_nearby, radius)

                        RegionFilter.Online ->
                            stringResource(R.string.region_title_online) to
                                stringResource(R.string.region_sub_other)

                        is RegionFilter.Province ->
                            stringResource(R.string.region_title_of, f.city ?: f.province) to
                                stringResource(R.string.region_sub_other)

                        is RegionFilter.Organization ->
                            stringResource(R.string.organization_section_nearby) to
                                stringResource(R.string.region_sub_nearby, radius)
                    }
                    FeedSectionTitle(title, sub)
                }
                when {
                    nearbyWaiting && location is LocationState.Idle -> item(key = "prompt") {
                        DearbyEmptyState(
                            icon = Icons.Outlined.LocationOn,
                            title = stringResource(R.string.region_prompt_title),
                            description = stringResource(R.string.region_prompt_message),
                            actionLabel = stringResource(R.string.region_prompt_action),
                            onAction = { askLocation() },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        )
                    }

                    nearbyWaiting && location is LocationState.Denied -> item(key = "denied") {
                        DearbyEmptyState(
                            icon = Icons.Outlined.LocationOff,
                            title = stringResource(R.string.region_location_title),
                            description = stringResource(R.string.region_location_message),
                            actionLabel = stringResource(R.string.region_location_settings),
                            onAction = { context.openAppSettings() },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }

                    nearbyWaiting && location is LocationState.Failed -> item(key = "failed") {
                        DearbyEmptyState(
                            icon = Icons.Outlined.LocationOff,
                            title = stringResource(R.string.region_location_title),
                            description = stringResource(R.string.region_location_failed),
                            actionLabel = stringResource(R.string.region_location_retry),
                            onAction = { askLocation() },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }

                    nearbyWaiting -> item(key = "locating") {
                        val locating = stringResource(R.string.region_locating)
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 32.dp).semantics {
                                contentDescription = locating
                                liveRegion = LiveRegionMode.Polite
                            },
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator() }
                    }

                    else -> activityFeedItems(
                        keyPrefix = "r",
                        state = feed,
                        status = null,
                        today = { today },
                        onOpenActivity = onOpenActivity,
                        onRetry = model::retry,
                        onLoadMore = { model.loadMore() },
                        onRetryMore = { model.retryLoadMore() },
                        empty = {
                            DearbyEmptyState(
                                icon = Icons.Outlined.Explore,
                                title = stringResource(R.string.region_empty),
                                description = stringResource(
                                    if (byOrganization) {
                                        R.string.region_empty_hint_org
                                    } else {
                                        R.string.region_empty_hint
                                    },
                                ),
                                actionLabel = widerRadius
                                    ?.takeIf { ui.filter is RegionFilter.Nearby }
                                    ?.let { stringResource(R.string.region_widen, it) },
                                onAction = { widerRadius?.let(model::chooseRadius) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            )
                        },
                        dayHeaders = false,
                        pastSeries = true,
                        below = { activity ->
                            SeriesFollowRow(
                                activity = activity,
                                followed = activity.program.id in followedSeries,
                                busy = activity.program.id in seriesBusy,
                                onToggle = { model.toggleSeriesFollow(activity) },
                            )
                        },
                    )
                }
            }
        }
    }
}

// 조건 칩 한 줄: 내 주변 · 온라인 · 활동이 있는 시 · 도(많은 순). 하나만 고른다
@Composable
private fun FilterChips(
    filter: RegionFilter,
    regions: RegionList?,
    onNearby: () -> Unit,
    onChoose: (RegionFilter) -> Unit,
) {
    val provinces = regions?.items.orEmpty().filter { it.activityCount > 0 }
        .sortedByDescending { it.activityCount }
    val selectedProvince = (filter as? RegionFilter.Province)?.province
    LazyRow(
        contentPadding = PaddingValues(horizontal = DearbySpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "nearby") {
            DearbyChip(
                stringResource(R.string.region_nearby),
                selected = filter is RegionFilter.Nearby,
                onClick = onNearby,
            )
        }
        item(key = "online") {
            DearbyChip(
                stringResource(R.string.region_online),
                selected = filter is RegionFilter.Online,
                onClick = { onChoose(RegionFilter.Online) },
            )
        }
        items(provinces, key = { it.code }) { region ->
            DearbyChip(
                region.code,
                selected = region.code == selectedProvince,
                onClick = { onChoose(RegionFilter.Province(region.code)) },
            )
        }
    }
}

// 시 · 군 · 구 칩: "전체"와 활동이 있는 시 · 군 · 구
@Composable
private fun CityChips(
    filter: RegionFilter.Province,
    regions: RegionList?,
    onChoose: (RegionFilter) -> Unit,
) {
    val cities = regions?.items.orEmpty().firstOrNull { it.code == filter.province }
        ?.cities.orEmpty().filter { it.activityCount > 0 }
    if (cities.isEmpty()) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = DearbySpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "label") {
            Text(
                stringResource(R.string.region_cities),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item(key = "all") {
            DearbyChip(
                stringResource(R.string.region_all),
                selected = filter.city == null,
                onClick = { onChoose(RegionFilter.Province(filter.province)) },
            )
        }
        items(cities, key = { it.code }) { city ->
            DearbyChip(
                city.name,
                selected = city.code == filter.city,
                onClick = { onChoose(RegionFilter.Province(filter.province, city.code)) },
            )
        }
    }
}

// 반경 3 · 10 · 30km. 앞의 "반경" 글자는 칩 하나하나가 아니라 줄의 이름이다
@Composable
private fun RadiusChips(radiusKm: Int, onChoose: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = DearbySpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "label") {
            Text(
                stringResource(R.string.region_radius),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(RegionQuery.RADII, key = { it }) { km ->
            DearbyChip(
                stringResource(R.string.region_radius_km, km),
                selected = km == radiusKm,
                onClick = { onChoose(km) },
                spoken = stringResource(R.string.region_radius_spoken, km),
            )
        }
    }
}
