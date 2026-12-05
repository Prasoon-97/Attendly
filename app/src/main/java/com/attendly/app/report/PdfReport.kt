package com.attendly.app.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.attendly.app.data.Event
import com.attendly.app.util.FileUtils
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Builds a clean, printable A4 attendance report with Android's built-in PdfDocument. */
object PdfReport {

    private const val PAGE_W = 595 // A4 in points
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    private val ink = 0xFF0B1220.toInt()
    private val muted = 0xFF5B6475.toInt()
    private val faint = 0xFF9AA3B2.toInt()
    private val line = 0xFFE5E9F0.toInt()
    private val blue = 0xFF2563EB.toInt()
    private val blueSoft = 0xFFEAF1FF.toInt()
    private val red = 0xFFEF4444.toInt()

    fun generate(context: Context, event: Event, start: YearMonth, end: YearMonth): File {
        val from = if (start <= end) start else end
        val to = if (start <= end) end else start
        val months = generateSequence(from) { if (it < to) it.plusMonths(1) else null }.toList()

        val writer = Writer(event.name)
        writer.newPage()

        // ---------- title block ----------
        writer.text("ATTENDANCE REPORT", MARGIN, writer.y + 10f, paint(9f, faint, bold = true, spacing = 0.15f))
        writer.y += 18f
        writer.text(event.name, MARGIN, writer.y + 22f, paint(24f, ink, bold = true))
        writer.y += 32f
        val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
        val period = if (from == to) from.format(fmt) else "${from.format(fmt)} – ${to.format(fmt)}"
        writer.text(period, MARGIN, writer.y + 12f, paint(11.5f, muted))
        val generated = "Generated " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault()))
        writer.textRight(generated, PAGE_W - MARGIN, writer.y + 12f, paint(9f, faint))
        writer.y += 26f

        // ---------- summary tiles ----------
        val attendedByMonth = months.associateWith { event.attendedIn(it) }
        val total = attendedByMonth.values.sumOf { it.size }
        val notes = event.days.count { (d, e) -> e.hasNote && YearMonth.from(d) in months }
        val avg = if (months.isEmpty()) 0.0 else total.toDouble() / months.size
        val best = attendedByMonth.maxByOrNull { it.value.size }?.takeIf { it.value.isNotEmpty() }
        val tiles = listOf(
            "Days attended" to total.toString(),
            "Months" to months.size.toString(),
            "Avg / month" to String.format(Locale.US, "%.1f", avg),
            "Best month" to (best?.key?.format(DateTimeFormatter.ofPattern("MMM yy", Locale.getDefault())) ?: "—"),
        )
        val gap = 10f
        val tileW = (PAGE_W - 2 * MARGIN - gap * (tiles.size - 1)) / tiles.size
        tiles.forEachIndexed { i, (label, value) ->
            val x = MARGIN + i * (tileW + gap)
            val r = RectF(x, writer.y, x + tileW, writer.y + 58f)
            writer.canvas.drawRoundRect(r, 10f, 10f, fill(if (i == 0) blue else blueSoft))
            writer.text(value, x + 12f, writer.y + 30f, paint(18f, if (i == 0) 0xFFFFFFFF.toInt() else ink, bold = true))
            writer.text(label.uppercase(), x + 12f, writer.y + 47f, paint(7.5f, if (i == 0) 0xCCFFFFFF.toInt() else muted, bold = true, spacing = 0.08f))
        }
        writer.y += 58f + 10f
        writer.text("$notes ${if (notes == 1) "note" else "notes"} recorded in this period.", MARGIN, writer.y + 10f, paint(9f, faint))
        writer.y += 26f

        // ---------- months ----------
        months.forEach { month ->
            val attended = attendedByMonth[month].orEmpty()
            val rows = event.days.filter { YearMonth.from(it.key) == month && (it.value.marked || it.value.hasNote) }
                .toSortedMap()

            val calH = 16f + 6 * 17f
            writer.ensureSpace(34f + calH + 20f)

            // heading
            writer.text(month.format(fmt), MARGIN, writer.y + 16f, paint(15f, ink, bold = true))
            writer.textRight(
                "${attended.size} ${if (attended.size == 1) "day" else "days"} attended",
                PAGE_W - MARGIN, writer.y + 16f, paint(10.5f, blue, bold = true),
            )
            writer.y += 26f
            writer.canvas.drawLine(MARGIN, writer.y, PAGE_W - MARGIN, writer.y, stroke(line, 1f))
            writer.y += 10f

            // mini calendar on the left
            val calTop = writer.y
            drawMiniCalendar(writer.canvas, month, event, MARGIN, calTop)

            // attended-date list on the right of the calendar
            val listX = MARGIN + 7 * 22f + 26f
            var ly = calTop + 10f
            if (attended.isEmpty()) {
                writer.text("No sessions marked this month.", listX, ly, paint(10f, faint))
            } else {
                val dayFmt = DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())
                val chips = attended.map { it.format(dayFmt) }
                var cx = listX
                val chipPaint = paint(9f, blue, bold = true)
                chips.forEach { c ->
                    val w = chipPaint.measureText(c) + 14f
                    if (cx + w > PAGE_W - MARGIN) {
                        cx = listX
                        ly += 20f
                    }
                    writer.canvas.drawRoundRect(RectF(cx, ly - 11f, cx + w, ly + 5f), 8f, 8f, fill(blueSoft))
                    writer.text(c, cx + 7f, ly + 1f, chipPaint)
                    cx += w + 6f
                }
            }
            writer.y = maxOf(calTop + calH, ly + 12f) + 8f

            // detail table
            if (rows.isNotEmpty()) {
                writer.ensureSpace(40f)
                val cols = floatArrayOf(MARGIN, MARGIN + 86f, MARGIN + 160f, MARGIN + 236f)
                val head = paint(7.5f, muted, bold = true, spacing = 0.08f)
                writer.text("DATE", cols[0], writer.y + 10f, head)
                writer.text("DAY", cols[1], writer.y + 10f, head)
                writer.text("STATUS", cols[2], writer.y + 10f, head)
                writer.text("NOTE", cols[3], writer.y + 10f, head)
                writer.y += 16f
                val body = paint(9.5f, ink)
                val noteW = PAGE_W - MARGIN - cols[3]
                rows.forEach { (date, entry) ->
                    val noteLines = entry.note?.let { wrap(it, body, noteW) } ?: listOf("—")
                    val rowH = 8f + noteLines.size * 13f + 4f
                    writer.ensureSpace(rowH)
                    writer.canvas.drawLine(MARGIN, writer.y, PAGE_W - MARGIN, writer.y, stroke(line, 0.7f))
                    val base = writer.y + 15f
                    writer.text(date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())), cols[0], base, body)
                    writer.text(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()), cols[1], base, paint(9.5f, muted))
                    if (entry.marked) {
                        writer.canvas.drawCircle(cols[2] + 4f, base - 3.5f, 3.5f, fill(blue))
                        writer.text("Attended", cols[2] + 12f, base, paint(9.5f, blue, bold = true))
                    } else {
                        writer.canvas.drawCircle(cols[2] + 4f, base - 3.5f, 3.5f, fill(red))
                        writer.text("Note only", cols[2] + 12f, base, paint(9.5f, muted))
                    }
                    noteLines.forEachIndexed { i, l ->
                        writer.text(l, cols[3], base + i * 13f, paint(9.5f, if (entry.note == null) faint else ink))
                    }
                    writer.y += rowH
                }
            }
            writer.y += 22f
        }

        writer.finish()

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep only the latest report in cache
        val name = "Attendly_${FileUtils.safeFileName(event.name)}_${from}_to_${to}.pdf"
        val out = File(dir, name)
        out.outputStream().use { writer.doc.writeTo(it) }
        writer.doc.close()
        return out
    }

    private fun drawMiniCalendar(canvas: Canvas, month: YearMonth, event: Event, left: Float, top: Float) {
        val cell = 22f
        val rowH = 17f
        val order = listOf(
            DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
        )
        val head = paint(7f, faint, bold = true, align = Paint.Align.CENTER)
        order.forEachIndexed { i, d ->
            canvas.drawText(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), left + i * cell + cell / 2, top + 8f, head)
        }
        val lead = month.atDay(1).dayOfWeek.value % 7
        val numPaint = paint(8f, ink, align = Paint.Align.CENTER)
        val numWhite = paint(8f, 0xFFFFFFFF.toInt(), bold = true, align = Paint.Align.CENTER)
        for (day in 1..month.lengthOfMonth()) {
            val idx = lead + day - 1
            val cx = left + (idx % 7) * cell + cell / 2
            val cy = top + 16f + (idx / 7) * rowH + rowH / 2
            val entry = event.days[month.atDay(day)]
            if (entry?.marked == true) {
                canvas.drawCircle(cx, cy, 7.5f, fill(blue))
                canvas.drawText(day.toString(), cx, cy + 3f, numWhite)
            } else {
                canvas.drawText(day.toString(), cx, cy + 3f, numPaint)
            }
            if (entry?.hasNote == true) canvas.drawCircle(cx + 7f, cy - 6f, 2f, fill(red))
        }
    }

    // ---------------- helpers ----------------

    private class Writer(val title: String) {
        val doc = PdfDocument()
        lateinit var canvas: Canvas
        private var page: PdfDocument.Page? = null
        private var number = 0
        var y = PdfReport.MARGIN

        fun newPage() {
            closePage()
            number++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(PdfReport.PAGE_W, PdfReport.PAGE_H, number).create())
            page = p
            canvas = p.canvas
            y = PdfReport.MARGIN
        }

        fun ensureSpace(h: Float) {
            if (y + h > PdfReport.PAGE_H - PdfReport.MARGIN - 18f) newPage()
        }

        fun text(s: String, x: Float, baseline: Float, p: Paint) = canvas.drawText(s, x, baseline, p)

        fun textRight(s: String, right: Float, baseline: Float, p: Paint) =
            canvas.drawText(s, right - p.measureText(s), baseline, p)

        private fun closePage() {
            val p = page ?: return
            val footer = PdfReport.paint(8f, PdfReport.faint)
            canvas.drawLine(PdfReport.MARGIN, PdfReport.PAGE_H - PdfReport.MARGIN + 2f, PdfReport.PAGE_W - PdfReport.MARGIN, PdfReport.PAGE_H - PdfReport.MARGIN + 2f, PdfReport.stroke(PdfReport.line, 0.7f))
            canvas.drawText("Attendly · $title", PdfReport.MARGIN, PdfReport.PAGE_H - PdfReport.MARGIN + 16f, footer)
            val pg = "Page $number"
            canvas.drawText(pg, PdfReport.PAGE_W - PdfReport.MARGIN - footer.measureText(pg), PdfReport.PAGE_H - PdfReport.MARGIN + 16f, footer)
            doc.finishPage(p)
            page = null
        }

        fun finish() = closePage()
    }

    private fun paint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        spacing: Float = 0f,
        align: Paint.Align = Paint.Align.LEFT,
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        letterSpacing = spacing
        textAlign = align
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    private fun wrap(text: String, paint: Paint, width: Float): List<String> {
        val out = mutableListOf<String>()
        text.split("\n").forEach { para ->
            var rest = para.trim()
            if (rest.isEmpty()) return@forEach
            while (rest.isNotEmpty()) {
                var n = paint.breakText(rest, true, width, null)
                if (n <= 0) n = 1
                if (n < rest.length) {
                    val space = rest.lastIndexOf(' ', n)
                    if (space > 0) n = space
                }
                out += rest.substring(0, n).trimEnd()
                rest = rest.substring(n).trimStart()
            }
        }
        return out.ifEmpty { listOf("—") }
    }
}
