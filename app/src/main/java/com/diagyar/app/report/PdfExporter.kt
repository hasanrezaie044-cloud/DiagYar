package com.diagyar.app.report

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.diagyar.app.R
import com.diagyar.app.core.JalaliDate
import com.diagyar.app.data.SessionEntity
import java.io.File

/**
 * Persian PDF reports (readable documents — NOT restorable backups; the
 * JSON backup is the restorable format). Multi-page A4 with page numbers,
 * embedded Vazirmatn when available, Jalali dates, RTL right-aligned text
 * shaped by the platform text stack.
 */
object PdfExporter {

    private class Pager(context: Context, private val file: File, title: String) {
        private val doc = PdfDocument()
        private val regular: Typeface? = runCatching { context.resources.getFont(R.font.vazirmatn_regular) }.getOrNull()
        private val bold: Typeface? = runCatching { context.resources.getFont(R.font.vazirmatn_bold) }.getOrNull()
        private val titlePaint = Paint().apply { textSize = 19f; typeface = bold; isFakeBoldText = true }
        private val headPaint = Paint().apply { textSize = 14f; typeface = bold; isFakeBoldText = true }
        private val bodyPaint = Paint().apply { textSize = 11.5f; typeface = regular }
        private val smallPaint = Paint().apply { textSize = 10f; typeface = regular }
        private var page: PdfDocument.Page? = null
        private var canvas: android.graphics.Canvas? = null
        private var y = 56f
        private var pageNo = 0

        init { newPage(); line(title, titlePaint, 30f) }

        private fun newPage() {
            pageNo++
            val info = PdfDocument.PageInfo.Builder(595, 842, pageNo).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            y = 56f
        }

        private fun finishPage() {
            // Footer: page number + product mark, drawn on every page.
            val c = canvas ?: return
            val footer = "صفحه $pageNo — DiagYar"
            val w = smallPaint.measureText(footer)
            c.drawText(footer, (595 - w) / 2f, 812f, smallPaint)
            doc.finishPage(page!!)
        }

        /** Lines prefixed "# " render as headings; everything else as body text. */
        fun line(text: String, paint: Paint = bodyPaint, advance: Float = 21f) {
            if (y > 770f) { finishPage(); newPage() }
            val p = if (text.startsWith("# ")) headPaint else paint
            val t = text.removePrefix("# ")
            val w = p.measureText(t)
            canvas?.drawText(t, 595 - 40 - w, y, p)
            y += if (p === headPaint) advance + 6f else advance
        }

        fun gap(h: Float = 10f) { y += h }

        fun close() {
            finishPage()
            file.outputStream().use { doc.writeTo(it) }
            doc.close()
        }
    }

    private fun reportsDir(context: Context): File =
        File(context.filesDir, "reports").apply { mkdirs() }

    /** Single diagnostic-session report (existing behaviour, Jalali date). */
    fun export(context: Context, s: SessionEntity, extraLines: List<String>): File {
        val file = File(reportsDir(context), "DiagYar_${s.id}_${s.startedAt}.pdf")
        val pager = Pager(context, file, "DiagYar — گزارش عیب‌یابی خودرو")
        pager.line("خودرو: ${s.vehicleLabel}")
        pager.line("تاریخ: ${JalaliDate.formatDateTime(s.startedAt)}")
        pager.line("آداپتور: ${s.adapterName}")
        pager.line("پروتکل: ${s.protocol}")
        pager.line("VIN: ${s.vin ?: "خوانده نشد"}")
        if (s.isDemo) pager.line("توجه: این گزارش از داده‌های دمو (ساختگی) تولید شده است")
        pager.line("خطاهای ذخیره‌شده: ${s.storedDtcs.ifBlank { "ندارد" }}")
        pager.line("خطاهای در انتظار: ${s.pendingDtcs.ifBlank { "ندارد" }}")
        pager.line("خطاهای دائمی: ${s.permanentDtcs.ifBlank { "ندارد" }}")
        extraLines.forEach { pager.line(it) }
        pager.gap()
        pager.line("محدودیت: این گزارش فقط بر پایه OBD-II استاندارد است؛ ماژول‌هایی مانند ABS و ایربگ با ELM327 استاندارد بررسی نشده‌اند.")
        pager.line("این فایل گزارش خواندنی است و پشتیبان قابل‌بازیابی نیست؛ برای بازیابی از پشتیبان JSON استفاده کنید.")
        pager.close()
        return file
    }

    /**
     * Vehicle workbook / combined report. [lines] is pre-composed content
     * (dates already Jalali-formatted by the caller); "# " marks headings.
     */
    fun exportWorkbook(context: Context, fileName: String, title: String, lines: List<String>): File {
        val file = File(reportsDir(context), fileName)
        val pager = Pager(context, file, title)
        lines.forEach { pager.line(it) }
        pager.gap()
        pager.line("این فایل گزارش خواندنی است و پشتیبان قابل‌بازیابی نیست؛ برای بازیابی از پشتیبان JSON استفاده کنید.")
        pager.close()
        return file
    }
}
