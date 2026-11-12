package io.wid.dearby.shared.lib

import io.wid.dearby.shared.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow

/** 공개 상세 한 건(프로그램 · 조직)을 받은 상태 */
sealed interface DetailState<out T> {
    data object Loading : DetailState<Nothing>

    data class Loaded<T>(val value: T) : DetailState<T>

    /** 없는 것(404)이거나 id 모양이 틀리다(400) */
    data object NotFound : DetailState<Nothing>

    data class Failed(val error: Throwable) : DetailState<Nothing>
}

/**
 * [fetch]로 한 건을 받아 이 상태에 반영한다. 이미 받은 것이 있으면 새로 받는 동안과 받지 못했을 때 그대로 둔다
 * (없던 것만 [DetailState.Loading] · [DetailState.NotFound] · [DetailState.Failed]로 바꾼다)
 */
suspend fun <T> MutableStateFlow<DetailState<T>>.load(fetch: suspend () -> T) {
    if (value !is DetailState.Loaded) value = DetailState.Loading
    try {
        value = DetailState.Loaded(fetch())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (value !is DetailState.Loaded) {
            value = if (e is ApiException && (e.status == 404 || e.status == 400)) {
                DetailState.NotFound
            } else {
                DetailState.Failed(e)
            }
        }
    }
}
