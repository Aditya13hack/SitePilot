package com.chanakya4code.sitepilot.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.model.SignatureVerification
import com.chanakya4code.sitepilot.data.model.TicketCategory
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class OfflinePdfExporter(private val context: Context) {
    private val appContext = context.applicationContext

    suspend fun exportShiftReport(
        tickets: List<SnagTicketEntity>,
        inspectorName: String,
        deviceId: String,
        roleLabel: String = "",
        badgeFingerprint: String = "",
        siteCode: String = ""
    ): File = withContext(Dispatchers.IO) {
        val reportsDir = File(appContext.filesDir, "reports").apply { mkdirs() }
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outputFile = File(reportsDir, "SitePilot_Report_$fileStamp.pdf")
        val displayStamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())

        val document = PdfDocument()
        var pageNumber = 1
        var page = startNewPage(document, pageNumber)
        var canvas = page.canvas
        var y = MARGIN

        // Header banner
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SLATE }
        canvas.drawRoundRect(
            RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 78f),
            8f,
            8f,
            bannerPaint
        )
        val amberBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_AMBER }
        canvas.drawRect(MARGIN, y, MARGIN + 6f, y + 78f, amberBar)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 9.5f
        }
        val rolePart = if (roleLabel.isNotBlank()) " ($roleLabel)" else ""
        val sitePart = if (siteCode.isNotBlank()) "   |   Site: $siteCode" else "   |   Site: Open"
        val badgePart = if (badgeFingerprint.isNotBlank()) "   |   Key: $badgeFingerprint" else ""
        canvas.drawText("SITEPILOT — OFFLINE SITE INSPECTION REPORT", MARGIN + 18f, y + 28f, titlePaint)
        canvas.drawText(
            ellipsize("Prepared by: $inspectorName$rolePart   |   Device: $deviceId   |   $displayStamp", subtitlePaint, CONTENT_WIDTH - 28f),
            MARGIN + 18f,
            y + 48f,
            subtitlePaint
        )
        canvas.drawText(
            ellipsize("Zero-Cloud Signed Ledger$sitePart$badgePart", subtitlePaint, CONTENT_WIDTH - 28f),
            MARGIN + 18f,
            y + 64f,
            subtitlePaint
        )
        y += 92f

        // Summary counters
        val criticalCount = tickets.count { it.severity == TicketSeverity.CRITICAL.name }
        val highCount = tickets.count { it.severity == TicketSeverity.HIGH.name }
        val mediumCount = tickets.count { it.severity == TicketSeverity.MEDIUM.name }
        val lowCount = tickets.count { it.severity == TicketSeverity.LOW.name }
        val resolvedCount = tickets.count { it.status == TicketStatus.RESOLVED.name }

        val stats = listOf(
            "TOTAL" to tickets.size.toString() to COLOR_SLATE,
            "CRITICAL" to criticalCount.toString() to COLOR_CRITICAL,
            "HIGH" to highCount.toString() to COLOR_HIGH,
            "MEDIUM" to mediumCount.toString() to COLOR_MEDIUM,
            "LOW" to lowCount.toString() to COLOR_LOW,
            "RESOLVED" to resolvedCount.toString() to COLOR_EMERALD
        )
        val boxWidth = (CONTENT_WIDTH - (stats.size - 1) * 6f) / stats.size
        stats.forEachIndexed { idx, (pair, color) ->
            val left = MARGIN + idx * (boxWidth + 6f)
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.rgb(241, 245, 249) }
            canvas.drawRoundRect(RectF(left, y, left + boxWidth, y + 42f), 5f, 5f, boxPaint)
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            canvas.drawRect(left, y, left + boxWidth, y + 4f, accentPaint)
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = COLOR_SLATE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = COLOR_MUTED
                textSize = 7.5f
            }
            canvas.drawText(pair.second, left + 8f, y + 23f, numPaint)
            canvas.drawText(pair.first, left + 8f, y + 35f, lblPaint)
        }
        y += 58f

        if (tickets.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 11f
            }
            canvas.drawText("No snag tickets recorded on this device.", MARGIN, y + 20f, emptyPaint)
        } else {
            val dateFmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US)
            for (ticket in tickets) {
                val estimatedHeight = 132f
                if (y + estimatedHeight > PAGE_BREAK_Y) {
                    drawFooter(canvas, pageNumber)
                    document.finishPage(page)
                    pageNumber += 1
                    page = startNewPage(document, pageNumber)
                    canvas = page.canvas
                    y = MARGIN
                }
                y = drawTicketCard(canvas, ticket, y, dateFmt) + 10f
            }
        }

        drawFooter(canvas, pageNumber)
        document.finishPage(page)

        try {
            outputFile.outputStream().use { stream ->
                document.writeTo(stream)
            }
        } finally {
            document.close()
        }

        outputFile
    }

    fun buildShareIntent(pdfFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SitePilot Offline Inspection Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun startNewPage(document: PdfDocument, pageNumber: Int): PdfDocument.Page {
        val pageInfo = PdfDocument.PageInfo.Builder(
            PAGE_WIDTH.toInt(),
            PAGE_HEIGHT.toInt(),
            pageNumber
        ).create()
        return document.startPage(pageInfo)
    }

    private fun drawTicketCard(
        canvas: Canvas,
        ticket: SnagTicketEntity,
        top: Float,
        dateFmt: SimpleDateFormat
    ): Float {
        val cardHeight = 122f
        val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + cardHeight)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(rect, 6f, 6f, bgPaint)
        canvas.drawRoundRect(rect, 6f, 6f, borderPaint)

        val severity = TicketSeverity.fromRaw(ticket.severity)
        val severityColor = severityColor(severity)
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = severityColor }
        canvas.drawRect(MARGIN, top + 6f, MARGIN + 4f, top + cardHeight - 6f, stripePaint)

        // Thumbnail 90x90 pt
        val thumbRect = RectF(MARGIN + 12f, top + 16f, MARGIN + 102f, top + 106f)
        val bitmap = loadScaledThumbnail(ticket.photoLocalPath, 180)
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, null, thumbRect, null)
            bitmap.recycle()
        } else {
            val placeholderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
            canvas.drawRoundRect(thumbRect, 4f, 4f, placeholderBg)
            val placeholderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 8f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("NO PHOTO", thumbRect.centerX(), thumbRect.centerY() + 3f, placeholderText)
        }

        val textX = MARGIN + 114f
        val maxTextWidth = PAGE_WIDTH - MARGIN - textX - 10f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ellipsize(ticket.title, titlePaint, maxTextWidth), textX, top + 20f, titlePaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = severityColor
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.2f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.6f
        }

        val catLabel = TicketCategory.fromRaw(ticket.category).displayLabel
        val statusLabel = TicketStatus.fromRaw(ticket.status).displayLabel
        canvas.drawText(
            "${severity.name}  •  $catLabel  •  $statusLabel",
            textX,
            top + 34f,
            badgePaint
        )

        val compassText = if (ticket.compassAzimuth != null && !ticket.compassCardinal.isNullOrBlank()) {
            "${ticket.compassAzimuth.roundToInt()}° ${ticket.compassCardinal}"
        } else {
            "N/A"
        }
        val gpsText = if (ticket.latitude != null && ticket.longitude != null) {
            String.format(Locale.US, "%.5f, %.5f", ticket.latitude, ticket.longitude)
        } else {
            "No GPS fix"
        }

        canvas.drawText(
            ellipsize("Location: ${ticket.locationHint}   |   Bearing: $compassText", metaPaint, maxTextWidth),
            textX,
            top + 48f,
            metaPaint
        )
        canvas.drawText(
            ellipsize("GPS: $gpsText   |   Source: ${if (ticket.receivedViaMesh) "Mesh Sync" else "Local"}", metaPaint, maxTextWidth),
            textX,
            top + 60f,
            metaPaint
        )

        val actionLines = wrapLines("Action: ${ticket.actionRequired}", bodyPaint, maxTextWidth, maxLines = 2)
        var lineY = top + 76f
        for (line in actionLines) {
            canvas.drawText(line, textX, lineY, bodyPaint)
            lineY += 11f
        }

        val createdText = dateFmt.format(Date(ticket.createdAtEpochMs))
        val creatorRole = ticket.createdByRole?.let { " [${UserRole.fromRaw(it).shortCode}]" }.orEmpty()
        val sigStatus = SignatureVerification.fromRaw(ticket.signatureVerified).displayLabel
        val resolvedSuffix = ticket.resolvedByUserName?.let { resolver ->
            val resRole = ticket.resolvedByRole?.let { " [${UserRole.fromRaw(it).shortCode}]" }.orEmpty()
            val resSig = SignatureVerification.fromRaw(ticket.resolutionVerified).displayLabel
            "   |   Sign-off: $resolver$resRole ($resSig)"
        }.orEmpty()
        canvas.drawText(
            ellipsize("By: ${ticket.createdByUserName}$creatorRole ($createdText · $sigStatus)$resolvedSuffix", metaPaint, maxTextWidth),
            textX,
            top + 111f,
            metaPaint
        )

        return top + cardHeight
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8f
        }
        canvas.drawText(
            "SitePilot Offline Report · Page $pageNumber",
            MARGIN,
            PAGE_HEIGHT - 16f,
            footerPaint
        )
    }

    private fun loadScaledThumbnail(path: String?, maxDim: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun wrapLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val lines = ArrayList<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                lines.add(current)
                current = word
                if (lines.size == maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            val remainingText = if (lines.size == maxLines - 1) ellipsize(current, paint, maxWidth) else current
            lines.add(remainingText)
        }
        return lines
    }

    private fun severityColor(severity: TicketSeverity): Int = when (severity) {
        TicketSeverity.CRITICAL -> COLOR_CRITICAL
        TicketSeverity.HIGH -> COLOR_HIGH
        TicketSeverity.MEDIUM -> COLOR_MEDIUM
        TicketSeverity.LOW -> COLOR_LOW
    }

    companion object {
        private const val PAGE_WIDTH = 595f
        private const val PAGE_HEIGHT = 842f
        private const val MARGIN = 28f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2f
        private const val PAGE_BREAK_Y = 790f

        private val COLOR_SLATE = Color.rgb(15, 23, 42)
        private val COLOR_AMBER = Color.rgb(245, 158, 11)
        private val COLOR_CRITICAL = Color.rgb(239, 68, 68)
        private val COLOR_HIGH = Color.rgb(249, 115, 22)
        private val COLOR_MEDIUM = Color.rgb(202, 138, 4)
        private val COLOR_LOW = Color.rgb(14, 165, 233)
        private val COLOR_EMERALD = Color.rgb(16, 185, 129)
        private val COLOR_MUTED = Color.rgb(100, 116, 139)
    }
}
