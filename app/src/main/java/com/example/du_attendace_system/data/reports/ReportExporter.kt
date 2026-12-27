package com.example.du_attendace_system.data.reports

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.du_attendace_system.ui.screens.reports.CourseAttendanceSummary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    fun generatePdfFile(
        context: Context,
        instructorName: String,
        department: String,
        summaries: List<CourseAttendanceSummary>
    ): File? {
        return try {
            val pdfDocument = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val paint = Paint()
            val textPaint = Paint()

            // Header Background Bar (Dark Green)
            paint.color = Color.parseColor("#0F3822")
            canvas.drawRect(0f, 0f, 595f, 90f, paint)

            // Header Title
            textPaint.color = Color.WHITE
            textPaint.textSize = 18f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("DILLA UNIVERSITY - ATTENDANCE REPORT", 30f, 45f, textPaint)

            textPaint.textSize = 11f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Geofencing Student Attendance Management Platform", 30f, 68f, textPaint)

            // Metadata Section
            var y = 120f
            textPaint.color = Color.parseColor("#222222")
            textPaint.textSize = 11f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Faculty Instructor: $instructorName", 30f, y, textPaint)

            y += 20f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Department: $department", 30f, y, textPaint)

            val currentDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            y += 20f
            canvas.drawText("Generated Date: $currentDate", 30f, y, textPaint)

            // Divider Line
            y += 20f
            paint.color = Color.parseColor("#CCCCCC")
            paint.strokeWidth = 1f
            canvas.drawLine(30f, y, 565f, y, paint)

            // Section Header
            y += 25f
            textPaint.textSize = 13f
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textPaint.color = Color.parseColor("#0F3822")
            canvas.drawText("COURSE ATTENDANCE ANALYTICS BREAKDOWN", 30f, y, textPaint)

            y += 15f

            // Table Header Background
            paint.color = Color.parseColor("#EAEAEA")
            canvas.drawRect(30f, y, 565f, y + 25f, paint)

            // Table Headers
            textPaint.textSize = 10f
            textPaint.color = Color.parseColor("#333333")
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val headerY = y + 17f
            canvas.drawText("Course Code & Name", 40f, headerY, textPaint)
            canvas.drawText("Sessions", 320f, headerY, textPaint)
            canvas.drawText("Avg %", 400f, headerY, textPaint)
            canvas.drawText("Warnings (<80%)", 470f, headerY, textPaint)

            y += 25f

            // Data Rows
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            summaries.forEach { summary ->
                y += 22f
                if (y > 780f) return@forEach

                val titleText = if ("${summary.courseCode}: ${summary.courseName}".length > 38) {
                    "${summary.courseCode}: ${summary.courseName}".take(36) + "..."
                } else {
                    "${summary.courseCode}: ${summary.courseName}"
                }

                textPaint.color = Color.parseColor("#111111")
                canvas.drawText(titleText, 40f, y, textPaint)
                canvas.drawText("${summary.totalSessionsCount}", 330f, y, textPaint)

                val formattedPct = String.format(Locale.US, "%.1f%%", summary.averageAttendancePercentage)
                canvas.drawText(formattedPct, 405f, y, textPaint)

                if (summary.warningStudentsCount > 0) {
                    textPaint.color = Color.parseColor("#D32F2F")
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    textPaint.color = Color.parseColor("#2E7D32")
                    textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                canvas.drawText("${summary.warningStudentsCount} Students", 475f, y, textPaint)
                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

                paint.color = Color.parseColor("#F0F0F0")
                canvas.drawLine(30f, y + 6f, 565f, y + 6f, paint)
            }

            // Footer
            paint.color = Color.parseColor("#0F3822")
            canvas.drawRect(0f, 810f, 595f, 842f, paint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 9f
            canvas.drawText("Official Document - Dilla University Computer Science Attendance System", 130f, 828f, textPaint)

            pdfDocument.finishPage(page)

            val outputDir = context.getExternalFilesDir(null) ?: context.filesDir
            val pdfFile = File(outputDir, "DU_Attendance_Report_${System.currentTimeMillis()}.pdf")
            val outputStream = FileOutputStream(pdfFile)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()

            pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun generateCsvReport(
        instructorName: String,
        department: String,
        summaries: List<CourseAttendanceSummary>
    ): String {
        val builder = StringBuilder()
        builder.append("DILLA UNIVERSITY - COMPUTER SCIENCE DEPARTMENT\n")
        builder.append("ATTENDANCE SUMMARY REPORT\n")
        builder.append("Instructor: $instructorName\n")
        builder.append("Department: $department\n")
        builder.append("Generated On: 2026-12-04\n\n")

        builder.append("Course Code,Course Title,Total Conducted Sessions,Average Attendance (%),Students Under 80% Warning\n")

        summaries.forEach { item ->
            builder.append("\"${item.courseCode}\",")
            builder.append("\"${item.courseName}\",")
            builder.append("${item.totalSessionsCount},")
            builder.append("${item.averageAttendancePercentage}%,")
            builder.append("${item.warningStudentsCount}\n")
        }

        return builder.toString()
    }

    fun generatePdfDocumentText(
        instructorName: String,
        department: String,
        summaries: List<CourseAttendanceSummary>
    ): String {
        val builder = StringBuilder()
        builder.append("====================================================\n")
        builder.append("           DILLA UNIVERSITY - GREEN LAND            \n")
        builder.append("       COMPUTER SCIENCE DEPARTMENT REPORT           \n")
        builder.append("====================================================\n\n")
        builder.append("Faculty Instructor: $instructorName\n")
        builder.append("Department: $department\n")
        builder.append("Generated Date: 04 December 2026\n")
        builder.append("System: Geofencing Student Attendance Platform\n\n")

        builder.append("----------------------------------------------------\n")
        builder.append("COURSE ATTENDANCE ANALYTICS BREAKDOWN\n")
        builder.append("----------------------------------------------------\n")

        summaries.forEach { summary ->
            builder.append("• Course: ${summary.courseCode} - ${summary.courseName}\n")
            builder.append("  Total Sessions Conducted: ${summary.totalSessionsCount}\n")
            builder.append("  Average Class Attendance: ${summary.averageAttendancePercentage}%\n")
            builder.append("  Students <80% Warning Status: ${summary.warningStudentsCount}\n")
            builder.append("----------------------------------------------------\n")
        }

        return builder.toString()
    }
}