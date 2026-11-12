package io.wid.dearby.entities.category

import kotlinx.serialization.Serializable

// 직무 분류(서버 job-category.md)와 직급 분류(rank-category.md)의 모양. 둘은 같은 계층 나무라 한 모양을 쓴다.
// `name`은 요청의 Accept-Language로 서버가 고른 글 하나다. 나무의 노드는 모든 언어의 글(`names`)도 함께 온다

/** 분류 이름의 모든 언어 글. 영어가 없으면 [en]은 null이다 */
@Serializable
data class CategoryNames(val ko: String? = null, val en: String? = null)

/** 분류 나무의 노드. 고르기 화면은 이름 · [names] · [aliases]로 거르고(서버 검색 API는 없다) 어느 깊이든 고른다 */
@Serializable
data class CategoryNode(
    val id: String,
    val name: String,
    /** 검색에만 쓴다: 한국어로 쓴 말로도 영어 이름이 찾히고 그 반대도 되게 한다 */
    val names: CategoryNames = CategoryNames(),
    /** 검색용 별칭(한국어 · 영어가 섞여 있다). 고르는 값이 아니라 찾기 위한 글이다 */
    val aliases: List<String> = emptyList(),
    val children: List<CategoryNode> = emptyList(),
)

/** `GET /v1/job-categories` · `GET /v1/rank-categories`의 나무: 맨 위 단계부터 `children`에 담겨 한 번에 온다 */
@Serializable
data class CategoryTree(val items: List<CategoryNode>)

/** 프로필 응답이 고른 분류를 나타내는 모양. [ancestors]는 맨 위부터 바로 위 부모까지다 */
@Serializable
data class CategoryRef(
    val id: String,
    val name: String,
    val ancestors: List<CategoryAncestor> = emptyList(),
)

@Serializable
data class CategoryAncestor(val id: String, val name: String)
