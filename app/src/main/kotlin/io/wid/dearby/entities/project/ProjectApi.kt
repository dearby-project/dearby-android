package io.wid.dearby.entities.project

import io.wid.dearby.shared.api.ApiClient
import kotlinx.serialization.Serializable

@Serializable
private data class Projects(val items: List<Project>)

/** 서버 project.md의 프로젝트 API(로그인한 사용자용, Bearer를 붙인다). 지금은 내 프로젝트 목록만 쓴다 */
class ProjectApi(private val api: ApiClient) {
    /** 내 프로젝트(만든 순서) */
    suspend fun mine(): List<Project> = api.get<Projects>("/v1/projects/me").items
}
