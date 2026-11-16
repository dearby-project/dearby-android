package io.wid.dearby.features.cardexchange

import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

/**
 * 뒷면 카메라 미리 보기에서 QR을 읽는다(CameraX + ZXing, 기기 안에서만 읽고 사진을 남기지 않는다). 읽은 글은 [onScanned]로 넘긴다
 * (같은 글은 2초에 한 번). 카메라 권한은 부르는 쪽이 받은 뒤에 이것을 그린다. 카메라를 열 수 없으면 [onUnavailable]이다.
 * 화면에서 사라지거나 앱이 뒤로 가면 카메라를 놓는다
 */
@Composable
fun QrScanner(
    onScanned: (String) -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scanned by rememberUpdatedState(onScanned)
    val unavailable by rememberUpdatedState(onUnavailable)
    val previewView = remember {
        // 목록 안에서 모서리를 깎고 함께 스크롤되도록 TextureView로 그린다(기본 SurfaceView는 깎이지 않는다)
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(owner) {
        val worker = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener(
            {
                if (disposed) return@addListener
                try {
                    val cameras = future.get()
                    provider = cameras
                    val preview = Preview.Builder().build()
                        .also { it.surfaceProvider = previewView.surfaceProvider }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(
                        worker,
                        QrAnalyzer { text ->
                            main.execute { scanned(text) }
                        },
                    )
                    val selector = if (cameras.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    cameras.unbindAll()
                    cameras.bindToLifecycle(owner, selector, preview, analysis)
                } catch (_: Exception) {
                    // 카메라가 없거나 다른 앱이 쥐고 있다
                    unavailable()
                }
            },
            main,
        )
        onDispose {
            disposed = true
            provider?.unbindAll()
            worker.shutdown()
        }
    }
    AndroidView(factory = { previewView }, modifier = modifier)
}

// 밝기(Y) 면만으로 QR을 찾는다. 어두운 바탕의 QR(반전)도 한 번 더 본다
private class QrAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = QRCodeReader()
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )
    private var last: String? = null
    private var lastAt = 0L

    override fun analyze(image: ImageProxy) {
        image.use {
            val plane = it.planes[0]
            val data = ByteArray(plane.buffer.remaining())
            plane.buffer.get(data)
            val source = PlanarYUVLuminanceSource(
                data,
                plane.rowStride,
                it.height,
                0,
                0,
                it.width,
                it.height,
                false,
            )
            val text = decode(source) ?: decode(source.invert()) ?: return
            val now = SystemClock.elapsedRealtime()
            if (text == last && now - lastAt < REPEAT_GAP) return
            last = text
            lastAt = now
            onText(text)
        }
    }

    private fun decode(source: LuminanceSource): String? = try {
        reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
    } catch (_: ReaderException) {
        null
    } finally {
        reader.reset()
    }

    private companion object {
        const val REPEAT_GAP = 2_000L
    }
}
