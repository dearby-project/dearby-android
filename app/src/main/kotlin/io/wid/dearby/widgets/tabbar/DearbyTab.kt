package io.wid.dearby.widgets.tabbar

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector
import io.wid.dearby.R

// 탭 막대의 다섯 탭(순서 고정, 계약 02 "QR 교환": 홈 · 발견 · QR · 연락처 · 내 프로필). QR 탭은 다른 탭과 같은 모양이다. 이동할 화면은 모르고, 어느 화면인지는 app이 짝짓는다
enum class DearbyTab(
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home),
    Discover(R.string.tab_discover, Icons.Outlined.Search, Icons.Filled.Search),
    Qr(R.string.tab_qr, Icons.Outlined.QrCode2, Icons.Filled.QrCode2),
    Contacts(R.string.tab_contacts, Icons.Outlined.Contacts, Icons.Filled.Contacts),
    Profile(R.string.tab_profile, Icons.Outlined.Person, Icons.Filled.Person),
}
