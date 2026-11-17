package io.wid.dearby.views.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.wid.dearby.R
import io.wid.dearby.entities.myactivity.StageQuestion
import io.wid.dearby.shared.ui.DearbyCard
import io.wid.dearby.shared.ui.DearbySpacing
import io.wid.dearby.widgets.activitylist.StageAnswerButtons

/**
 * 선발 결과 질문 카드(시안 ㉖-b3): 활동 상세 머리 바로 아래 첫 카드. 단계 이름 라벨 → `○○ 결과를 남겨 주세요` → 통과 · 탈락 · 아직 몰라요.
 * 홈 · 내 활동 행 아래의 질문과 같은 조건 · 같은 기록이다. 결과는 내가 남기는 기록이고 주최 측이 확인한 것이 아니다
 */
@Composable
internal fun StageQuestionCard(
    question: StageQuestion,
    onAnswer: (StageQuestion, Boolean) -> Unit,
) {
    var later by rememberSaveable(question.scheduleId) { mutableStateOf(false) }
    if (later) return
    DearbyCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = DearbySpacing.cardInset, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                question.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.stage_question_title, question.title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            StageAnswerButtons(
                onPass = { onAnswer(question, true) },
                onFail = { onAnswer(question, false) },
                onLater = { later = true },
            )
        }
    }
}
