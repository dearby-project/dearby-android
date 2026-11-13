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
 * 조직 이름 앞에 붙는 상위 조직 사슬(`삼성 › `, 없으면 빈 글). 상위 조직이 셋 이상이면 가운데를 줄인다:
 * `맨 위 › … › 바로 위 › `. 글자 폭은 재지 않고, 그래도 넘치면 줄 끝을 말줄임으로 둔다
 */
fun Organization.chainPrefix(): String {
    val names = ancestors.map { it.name }
    val shown = if (names.size >= 3) listOf(names.first(), "…", names.last()) else names
    return shown.joinToString("") { "$it › " }
}

/** 현직업의 둘째 줄 글: `직무 · 직급`. 둘 다 없으면 null */
fun CurrentJob.detail(): String? =
    listOfNotNull(job?.name, rank?.name).joinToString(" · ").takeIf(String::isNotEmpty)

/** 구직 중인 사람의 직업 줄 글자: 재직 + 구직 중이면 `이직 중`, 그 밖에 구직 중이면 `구직 중`(서버 profile.md "직업") */
fun ProfileContent.seekingLabel(): String? = when {
    !jobSeeking -> null
    EmploymentStatus.of(employmentStatus) == EmploymentStatus.Employed -> "이직 중"
    else -> "구직 중"
}

/**
 * 프로필 머리와 프로필 수정의 `직업` 줄에 보일 한 줄: 첫 현직업 `조직 · 직무 · 직급`에 둘 이상이면 ` 외 N`을 붙이고,
 * 구직 중이면 끝에 `이직 중`/`구직 중`을 붙인다(`삼성전자 · 백엔드 · 대리 외 1 · 이직 중`). 첫 현직업이 학교 안의 단위
 * (학과 · 단과대학)면 학교 이름을 조직 앞에 둔다(`서울대학교 컴퓨터공학부`). 직무도 직급도 없는 줄은 지금 상태가 학생일 때만
 * `OO대학교 · 학생`이다. 현직업이 하나도 없으면 구직 중 글자, 구직 중이 아니면 지금 상태 이름 한 줄(없으면 null)이다.
 * 다른 사람 프로필은 주인이 직업을 비공개로 두면 서버가 모두 비워 보내므로 null이다
 */
fun ProfileContent.jobHeadline(): String? {
    val status = EmploymentStatus.of(employmentStatus)
    val seeking = seekingLabel()
    val first = currentJobs.firstOrNull() ?: return seeking ?: status?.label
    val organization = first.organization
    val school = organization.ancestors.firstOrNull()
        ?.takeIf { organization.kind == "SCHOOL" }?.name
    val parts = listOfNotNull(
        listOfNotNull(school, organization.name).joinToString(" "),
        first.job?.name,
        first.rank?.name,
        status?.label?.takeIf {
            status == EmploymentStatus.Student && first.job == null && first.rank == null
        },
    )
    val others = currentJobs.size - 1
    return parts.joinToString(" · ") + (if (others > 0) " 외 $others" else "") +
        (seeking?.let { " · $it" } ?: "")
}
