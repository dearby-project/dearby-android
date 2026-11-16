package io.wid.dearby.entities.card

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.wid.dearby.core.exchangeCodeFromUrl
import io.wid.dearby.core.exchangeUrl

/**
 * QR에 넣는 것(card-exchange.md "QR에 넣는 것"): `https://<웹 주소>/x#<code>`. 코드는 주소의 조각에 있어 Dearby가 없는 사람이
 * 브라우저로 열어도 서버에 가지 않는다. 앱은 조각에서 코드를 읽어 교환 요청의 본문으로 보낸다. android.*를 쓰지 않는다
 */
object ExchangeQr {
    /** QR에 넣는 주소. 모양은 코어의 `exchangeUrl`이 정한다(세 클라이언트가 같은 주소를 만든다) */
    fun url(webOrigin: String, code: String): String = exchangeUrl(webOrigin, code)

    /**
     * 찍은 글에서 코드를 꺼낸다(코어의 `exchangeCodeFromUrl`). 이 빌드의 웹 주소([webOrigin])의 `/x#<코드>`일 때만이다:
     * 다른 QR을 서버에 보내면 못 쓰는 코드로 세어져(10분에 10번) 교환이 잠긴다. 찍은 글은 믿을 수 없는 입력이다
     */
    fun codeFrom(text: String, webOrigin: String): String? = exchangeCodeFromUrl(text, webOrigin)

    /**
     * QR의 칸([size] × [size], true가 검은 칸). 조용한 영역(여백)은 넣지 않아 그리는 쪽이 흰 바탕으로 둘러야 한다.
     * 만들 수 없는 글이면 null
     */
    fun modules(text: String): QrModules? = try {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            0,
            0,
            mapOf(
                EncodeHintType.MARGIN to 0,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            ),
        )
        QrModules(
            matrix.width,
            BooleanArray(matrix.width * matrix.height) {
                matrix.get(it % matrix.width, it / matrix.width)
            },
        )
    } catch (_: WriterException) {
        null
    }
}

class QrModules(val size: Int, private val dark: BooleanArray) {
    fun isDark(x: Int, y: Int): Boolean = dark[y * size + x]
}
