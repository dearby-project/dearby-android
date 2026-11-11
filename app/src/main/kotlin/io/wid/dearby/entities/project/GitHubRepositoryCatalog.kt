package io.wid.dearby.entities.project

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 저장소 고르기에 보이는 공개 저장소 목록의 상태 */
data class CatalogState(
    val items: List<GitHubRepositorySummary> = emptyList(),
    val nextPage: Int? = null,
    val pagesLoaded: Int = 0,
    /** 첫 쪽을 기다리는 중 */
    val loadingFirst: Boolean = false,
    val loadingMore: Boolean = false,
    /** 첫 쪽을 받지 못했다(목록이 비어 있을 때만 보인다) */
    val firstError: Throwable? = null,
    /** 다음 쪽을 받지 못했다(이미 받은 목록은 그대로 둔다) */
    val moreError: Throwable? = null,
) {
    val isLoaded: Boolean get() = pagesLoaded > 0
    val hasNextPage: Boolean get() = nextPage != null
}

/**
 * 연결한 GitHub 계정의 공개 저장소 목록(쪽마다 100개, 이어 받기). 목록 · 가져오기는 사용자마다 10분에 30번이라 이미 받은 쪽은 다시 받지 않는다.
 * 비공개 · 조직 저장소는 GitHubController가 따로 들고 화면이 [mergeRepositories]로 합친다. 한 스레드(메인)에서만 부른다
 */
class GitHubRepositoryCatalog(private val fetch: suspend (page: Int) -> GitHubRepositoryPage) {
    private val _state = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    /** 공개 목록의 첫 쪽. 이미 받았으면 다시 받지 않는다 */
    suspend fun loadFirst() {
        val now = _state.value
        if (now.isLoaded || now.loadingFirst) return
        _state.value = now.copy(loadingFirst = true, firstError = null)
        try {
            val page = fetch(1)
            _state.value =
                CatalogState(items = page.items, nextPage = page.nextPage, pagesLoaded = 1)
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(loadingFirst = false)
            throw e
        } catch (e: Exception) {
            _state.value = _state.value.copy(loadingFirst = false, firstError = e)
        }
    }

    /** 다음 쪽을 이어 받는다. 이미 받는 중이거나 다음 쪽이 없으면 아무것도 하지 않는다 */
    suspend fun loadNext() {
        val now = _state.value
        val page = now.nextPage ?: return
        if (now.loadingMore || now.loadingFirst) return
        _state.value = now.copy(loadingMore = true, moreError = null)
        try {
            val next = fetch(page)
            _state.value = _state.value.copy(
                items = _state.value.items + next.items,
                nextPage = next.nextPage,
                pagesLoaded = _state.value.pagesLoaded + 1,
                loadingMore = false,
            )
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(loadingMore = false)
            throw e
        } catch (e: Exception) {
            _state.value = _state.value.copy(loadingMore = false, moreError = e)
        }
    }

    /** 받아 둔 목록을 비운다(시트를 닫고 다시 열면 새로 받는다) */
    fun reset() {
        _state.value = CatalogState()
    }

    /** 첫 쪽 오류를 지우고 다시 받는다 */
    suspend fun retryFirst() {
        _state.value = _state.value.copy(firstError = null)
        loadFirst()
    }

    companion object {
        /** 검색하는 동안 남은 쪽을 이어 받는 상한(첫 쪽 포함 5쪽 = 500개) */
        const val SEARCH_PAGE_LIMIT = 5
    }
}
