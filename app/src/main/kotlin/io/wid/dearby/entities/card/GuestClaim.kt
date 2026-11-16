package io.wid.dearby.entities.card

/**
 * 웹에서 가입하지 않은 채 받아 둔 명함을 이 계정으로 옮기는 일의 진행과 결과(card-exchange.md "가입한 뒤 옮기기(이관)").
 * 명함 탭이 토스트로 알리고, 끝나면(옮겼거나 실패) 받은 명함 목록을 다시 읽는다. android.*를 쓰지 않는다
 */
sealed interface ClaimNotice {
    /** "받아 둔 명함을 연락처함으로 옮기고 있어요" */
    data object Moving : ClaimNotice

    /** 옮긴(합친 것 포함) 받은 명함 [count]장. 0장이면 토스트 없이 목록만 새로 읽는다 */
    data class Moved(val count: Int) : ClaimNotice

    /** 코드를 쓸 수 없다(지남 · 이미 씀 · 틀림)거나 옮기지 못했다 */
    data object Failed : ClaimNotice
}

/** 이관 코드의 모양: 교환 코드와 같은 무작위 256비트의 base64url(43자, 패딩 없음) */
private val ClaimCode = Regex("""[A-Za-z0-9_-]{43}""")

/** 링크에서 받은 이관 코드가 모양에 맞는가(믿을 수 없는 입력이다) */
fun isClaimCode(value: String?): Boolean = value != null && ClaimCode.matches(value)
