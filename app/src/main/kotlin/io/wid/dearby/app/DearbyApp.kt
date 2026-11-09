package io.wid.dearby.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.wid.dearby.R
import io.wid.dearby.shared.ui.DearbyTheme

// 앱의 루트. 화면이 생기면 여기서 이동을 조립한다
@Composable
fun DearbyApp() {
    DearbyTheme {
        Scaffold { contentPadding ->
            Text(stringResource(R.string.app_name), Modifier.padding(contentPadding))
        }
    }
}
