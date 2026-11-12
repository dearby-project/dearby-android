package io.wid.dearby.entities.category

/** 고르기 목록의 한 줄. [depth]는 들여쓰기 단계이고 [path]는 조상 이름 사슬이다(검색 결과의 부제로 쓴다) */
data class CategoryRow(val node: CategoryNode, val depth: Int, val path: List<String>)

/**
 * 고르기 화면이 받은 나무를 줄로 바꾼다(서버 검색 API는 없다). 검색어가 없으면 나무 전체를 위에서 아래로 들여쓰기 단계와 함께,
 * 있으면 이름 · 한국어 · 영어 이름 · 별칭에 검색어가 든 노드만 평평하게(대소문자 무시) 돌려준다
 */
fun List<CategoryNode>.rows(query: String): List<CategoryRow> {
    val needle = query.trim().lowercase()
    val out = mutableListOf<CategoryRow>()

    fun walk(nodes: List<CategoryNode>, depth: Int, path: List<String>) {
        for (node in nodes) {
            if (needle.isEmpty()) {
                out += CategoryRow(node, depth, path)
            } else if (node.matches(needle)) {
                out += CategoryRow(node, 0, path)
            }
            walk(node.children, depth + 1, path + node.name)
        }
    }
    walk(this, 0, emptyList())
    return out
}

private fun CategoryNode.matches(needle: String): Boolean =
    (listOfNotNull(name, names.ko, names.en) + aliases).any { it.lowercase().contains(needle) }
