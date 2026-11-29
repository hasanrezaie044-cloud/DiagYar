package com.diagyar.app.report

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.diagyar.app.data.SessionEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object PdfExporter {
    /** Exports a session report as PDF in app-private files/reports. Persian text is written RTL-aware line by line. */
    fun export(context: Context, s: SessionEntity, extraLines: List<String>): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "DiagYar_${s.id}_${s.startedAt}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val title = Paint().apply { textSize = 20f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 12f }
        var y = 60f
        fun line(text: String, paint: Paint = body) {
            // Right-align for Persian RTL presentation.
            val w = paint.measureText(text)
            canvas.drawText(text, 595 - 40 - w, y, paint); y += 24f
        }
        line("DiagYar — گزارش عیب‌یابی خودرو", title)
        line("خودرو: ${s.vehicleLabel}")
        line("تاریخ: ${SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(s.startedAt))}")
        line("آداپتور: ${s.adapterName}")
        line("پروتکل: ${s.protocol}")
        line("VIN: ${s.vin ?: "خوانده نشد"}")
        if (s.isDemo) line("توجه: این گزارش از داده‌های دمو (ساختگی) تولید شده است")
        line("خطاهای ذخیره‌شده: ${s.storedDtcs.ifBlank { "ندارد" }}")
        line("خطاهای در انتظار: ${s.pendingDtcs.ifBlank { "ندارد" }}")
        line("خطاهای دائمی: ${s.permanentDtcs.ifBlank { "ندارد" }}")
        extraLines.forEach { line(it) }
        line("محدودیت: این گزارش فقط بر پایه OBD-II استاندارد است؛ ماژول‌هایی مانند ABS و ایربگ با ELM327 استاندارد بررسی نشده‌اند.")
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
