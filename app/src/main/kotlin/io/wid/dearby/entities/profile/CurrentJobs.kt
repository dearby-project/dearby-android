package io.wid.dearby.entities.profile

import io.wid.dearby.entities.organization.Organization

// 직업(지금 상태 · 현직업)을 화면 글로 바꾼다. 내 프로필 · 다른 사람 프로필 · 프로필 수정이 같은 꼴을 쓴다.
// 세 플랫폼 공통 구성안 v2 "표시 꼴". android.*를 쓰지 않는다

/** 지금 상태(서버 profile.md "직업"). 화면 순서는 재직 · 학생 · 프리랜서 · 무직이다 */
enum class EmploymentStatus(val value: String, val label: String) {
    Employed("EMPLOYED", "재직"),
    Student("STUDENT", "학생"),
    Freelance("FREELANCE", "프리랜서"),
    Unemployed("UNEMPLOYED", "무직"),
    ;

    companion object {
        /** 서버가 값을 늘려도 깨지지 않게 모르는 값은 null이다(그 상태는 그리지 않는다) */
        fun of(value: String?): EmploymentStatus? = entries.firstOrNull { it.value == value }
    }
}

/**
 * 조직 이름 앞에 상위 조직 사슬을 붙인 글(`삼성 › 삼성전자`). 상위 조직이 셋 이상이면 가운데를 줄인다:
 * `맨 위 › … › 바로 위 › 조직`. 글자 폭은 재지 않고, 그래도 넘치면 줄 끝을 말줄임으로 둔다
 */
fun Organization.chain(): String {
    val names = ancestors.map { it.name }
    val shown = if (names.size >= 3) listOf(names.first(), "…", names.last()) else names
    return (shown + name).joinToString(" › ")
}

/** 현직업 한 줄의 글: `상위 조직 › 조직 · 직무 · 직급`. 직무 · 직급이 없으면 그 칸은 건너뛴다 */
fun CurrentJob.line(): String =
    listOfNotNull(organization.chain(), job?.name, rank?.name).joinToString(" · ")

/**
 * 프로필에 보일 직업 줄들. 현직업은 고른 순서로 한 줄씩이고, 직무도 직급도 없는 줄은 지금 상태가 학생일 때 `OO대학교 · 학생`이다.
 * 현직업이 하나도 없으면 지금 상태 이름 한 줄(없으면 줄 없음)이다. 다른 사람 프로필은 주인이 직업을 비공개로 두면
 * 서버가 둘 다 비워 보내므로 아무것도 그리지 않는다
 */
fun ProfileContent.jobLines(): List<String> {
    val status = EmploymentStatus.of(employmentStatus)
    if (currentJobs.isEmpty()) return listOfNotNull(status?.label)
    return currentJobs.map {
        val line = it.line()
        if (status == EmploymentStatus.Student && it.job == null && it.rank == null) {
            "$line · ${status.label}"
        } else {
            line
        }
    }
}
