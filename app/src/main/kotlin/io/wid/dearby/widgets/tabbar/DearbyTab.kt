package io.wid.dearby.widgets.tabbar

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.wid.dearby.R

// 탭 막대의 다섯 탭(순서 고정, 계약 02 "QR 교환": 홈 · 발견 · QR · 연락처 · 내 프로필). iOS 시스템 탭 막대와 같게 모든 탭이 채움 아이콘이고
// (SF Symbols `house.fill` · `magnifyingglass` · `qrcode` · `person.2.fill` · `person.crop.circle.fill`), 고른 탭도 같은 아이콘이다(색과 알약이 바뀐다).
// 이동할 화면은 모르고, 어느 화면인지는 app이 짝짓는다
enum class DearbyTab(
    @StringRes val label: Int,
    val icon: ImageVector,
    /** 그림이 차지하는 크기: SF Symbols는 그림마다 크기가 달라(측정: 집 27×24pt, 사람 둘 30×20pt) 같은 크기에 맞추지 않는다 */
    val iconSize: Dp = 28.dp,
) {
    Home(R.string.tab_home, Icons.Filled.Home, 33.dp),
    Discover(R.string.tab_discover, Icons.Filled.Search),
    Qr(R.string.tab_qr, QrSymbol, 26.dp),
    Contacts(R.string.tab_contacts, Icons.Filled.People, 33.dp),
    Profile(R.string.tab_profile, Icons.Filled.AccountCircle),
}

// SF Symbols `qrcode`의 모양: 왼쪽 위 · 오른쪽 위 · 왼쪽 아래의 고리 모양 위치 표시와 오른쪽 아래의 작은 점 무늬
private val QrSymbol: ImageVector = ImageVector.Builder(
    name = "QrSymbol",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    fun finder(x: Float, y: Float) {
        // 바깥 둥근 네모(구멍은 짝홀 채움으로 뚫는다)와 가운데 채운 네모
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            roundRect(x, y, 9f, 1.8f)
            roundRect(x + 2f, y + 2f, 5f, 0.6f)
        }
        path(fill = SolidColor(Color.Black)) { roundRect(x + 3.2f, y + 3.2f, 2.6f, 0.4f) }
    }
    finder(2f, 2f)
    finder(13f, 2f)
    finder(2f, 13f)
    path(fill = SolidColor(Color.Black)) {
        listOf(
            13.4f to 13.4f,
            17.7f to 13.4f,
            13.4f to 17.7f,
            17.7f to 17.7f,
            20.2f to 20.2f,
            15.6f to 20.2f,
        )
            .forEach { (x, y) -> roundRect(x, y, 2.4f, 0.4f) }
    }
}.build()

private fun androidx.compose.ui.graphics.vector.PathBuilder.roundRect(
    x: Float,
    y: Float,
    size: Float,
    r: Float,
) {
    moveTo(x + r, y)
    lineTo(x + size - r, y)
    quadTo(x + size, y, x + size, y + r)
    lineTo(x + size, y + size - r)
    quadTo(x + size, y + size, x + size - r, y + size)
    lineTo(x + r, y + size)
    quadTo(x, y + size, x, y + size - r)
    lineTo(x, y + r)
    quadTo(x, y, x + r, y)
    close()
}
