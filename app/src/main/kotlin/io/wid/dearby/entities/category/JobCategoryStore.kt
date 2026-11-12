package io.wid.dearby.entities.category

/**
 * 직무 분류 나무를 앱 안에서 한 번만 받아 나눠 쓴다(운영자가 관리하는 짧은 목록이라 프로세스가 사는 동안 둔다).
 * 받지 못하면 예외를 그대로 던지고 아무것도 남기지 않아 다음 부르기가 다시 받는다
 */
class JobCategoryStore(private val api: JobCategoryApi) {
    @Volatile
    private var cached: List<CategoryNode>? = null

    suspend fun tree(): List<CategoryNode> = cached ?: api.tree().also { cached = it }
}
