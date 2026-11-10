package io.wid.dearby.views.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.wid.dearby.R

// 빈 자리. 홈 이슈가 채운다
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(R.string.tab_home), style = MaterialTheme.typography.headlineLarge)
    }
}
