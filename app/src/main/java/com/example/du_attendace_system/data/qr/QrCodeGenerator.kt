package com.example.du_attendace_system.data.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeGenerator {

    fun generateQrBitmap(
        content: String,
        width: Int = 512,
        height: Int = 512
    ): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, width, height)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    fun generateBackupSessionPayload(sessionId: String, courseCode: String): String {
        val timestamp = System.currentTimeMillis()
        val signature = (sessionId + timestamp).hashCode().toString().takeLast(6)
        return "DU-ATTENDANCE-QR|SESSION:$sessionId|COURSE:$courseCode|TS:$timestamp|SIG:$signature"
    }
}
