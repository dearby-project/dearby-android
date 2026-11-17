package io.wid.dearby.entities.myactivity.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.wid.dearby.entities.myactivity.ProgressTrack
import io.wid.dearby.entities.myactivity.TrackState
import io.wid.dearby.shared.ui.trackFill

/**
 * 진행 트랙(시안 `trk`): 칸마다 높이 6 막대와 그 아래 이름 11. 지난 칸은 청록 채움, 지금 칸은 바탕색에 청록 테두리(이름은 굵게),
 * 남은 칸은 옅은 트랙색(시안 `--fill`)이다. 창 뒤에 칸이 더 있으면 막대 끝에 `+N`. 꾸밈이라 화면 읽기는 행의 읽기 글이 맡는다
 */
@Composable
fun ProgressTrackView(track: ProgressTrack, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        track.cells.forEach { cell ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bar(cell.state)
                Text(
                    cell.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (cell.state ==
                        TrackState.Current
                    ) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    },
                    color = if (cell.state == TrackState.Current) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (track.more > 0) {
            // 막대 높이에 가운데를 맞춘다
            Box(Modifier.height(BarHeight), contentAlignment = Alignment.Center) {
                Text(
                    "+${track.more}",
                    modifier = Modifier.wrapContentHeight(
                        Alignment.CenterVertically,
                        unbounded = true,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val BarHeight = 6.dp

@Composable
private fun Bar(state: TrackState) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(BarHeight / 2)
    val modifier = Modifier.fillMaxWidth().height(BarHeight)
    Box(
        when (state) {
            TrackState.Past -> modifier.background(colors.primary, shape)

            TrackState.Current -> modifier.background(colors.background, shape)
                .border(BorderStroke(1.5.dp, colors.primary), shape)

            TrackState.Upcoming -> modifier.background(trackFill(), shape)
        },
    )
}
