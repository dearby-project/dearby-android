package io.wid.dearby.features.calendarfile

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.wid.dearby.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 받은 캘린더 파일(ics 글)을 앱 캐시(`cache/calendar`)에 두고 캘린더 앱으로 연다(계약 02 "캘린더로 내보내기"의 "파일로 받기").
 * 여는 앱이 없으면 공유 시트로 건넨다(파일 앱 · 메일 등에 저장). 읽기 권한은 그 Intent에만 주고(FileProvider), 앞서 받은 파일은
 * 새로 받을 때 지운다(한 번에 한 파일만 남긴다)
 */
object CalendarFileOpener {
    private const val MIME = "text/calendar"

    /** [name](활동 이름)으로 파일을 만든다. 파일 이름에 쓸 수 없는 글자는 뺀다 */
    suspend fun save(context: Context, name: String, ics: String): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val safe = name.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), " ").trim().take(60)
                .ifEmpty { "dearby" }
            File(dir, "$safe.ics").apply { writeText(ics) }
        }

    /** 캘린더 앱으로 연다. 열 앱이 없으면 공유 시트. 둘 다 없으면 false */
    fun open(context: Context, file: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(view)
            return true
        } catch (_: ActivityNotFoundException) {
            // 공유로 넘긴다
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(
                Intent.createChooser(send, context.getString(R.string.calendar_file_share))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
