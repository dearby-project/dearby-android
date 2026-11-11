package io.wid.dearby.entities.program

/** 프로그램 종류의 화면 이름(서버 program.md "종류"의 표). 서버가 종류를 늘리면 모르는 값은 글을 그리지 않는다 */
object ProgramKind {
    /** 화면 이름. 모르는 종류면 null */
    fun label(kind: String): String? = when (kind) {
        "BOOTCAMP" -> "부트캠프"
        "CLUB" -> "동아리"
        "CONTEST" -> "공모전"
        "HACKATHON" -> "해커톤"
        "STUDY" -> "스터디"
        "OTHER" -> "기타"
        "CONFERENCE" -> "컨퍼런스"
        "MEETUP" -> "밋업"
        "LECTURE" -> "강연"
        "WORKSHOP" -> "워크숍"
        else -> null
    }
}
