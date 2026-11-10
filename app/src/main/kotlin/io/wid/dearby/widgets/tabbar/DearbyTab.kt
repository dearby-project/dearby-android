package io.wid.dearby.widgets.tabbar

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector
import io.wid.dearby.R

// 탭 막대의 네 탭(순서 고정). 이동할 화면은 모르고, 어느 화면인지는 app이 짝짓는다
enum class DearbyTab(
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home),
    Discover(R.string.tab_discover, Icons.Outlined.Search, Icons.Filled.Search),
    Cards(R.string.tab_cards, Icons.Outlined.AccountBox, Icons.Filled.AccountBox),
    Profile(R.string.tab_profile, Icons.Outlined.Person, Icons.Filled.Person),
}
