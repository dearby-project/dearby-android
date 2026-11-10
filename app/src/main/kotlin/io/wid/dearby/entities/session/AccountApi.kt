package io.wid.dearby.entities.session

import io.wid.dearby.shared.api.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 계정 자체에 하는 일(서버 auth.md "탈퇴"). 로그인 상태는 [Session]이 쥔다 */
class AccountApi(private val api: ApiClient, private val session: Session) {
    /**
     * 탈퇴한다(`DELETE /v1/users/me`, 복구 없음). 204면 이 기기의 토큰도 지워 로그아웃 상태가 된다(서버에는 따로 알리지 않는다).
     * 이미 탈퇴한 계정이어도 서버는 204다. 오류는 [ApiException] · IOException으로 던지고 계정은 그대로다
     * (401은 토큰 문제라 탈퇴 여부를 모른다. refresh가 401이면 세션이 이미 지워져 로그아웃 상태가 되고 화면이 닫힌다)
     */
    suspend fun delete() {
        api.delete("/v1/users/me")
        // clear()는 진행 중인 refresh가 쥔 잠금을 기다리므로 메인 스레드에서 부르지 않는다
        withContext(Dispatchers.IO) { session.clear() }
    }
}
