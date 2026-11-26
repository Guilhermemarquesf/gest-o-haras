package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.model.Horse
import com.example.model.HorseCategory
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

object QrCodeHelper {

    fun buildHorseQrPayload(orgId: String, horseId: String): String =
        "EQUIGESTAO://horse/$orgId/$horseId"

    fun parseHorseIdFromQr(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.startsWith("EQUIGESTAO://horse/", ignoreCase = true)) {
            val parts = cleaned.removePrefix("EQUIGESTAO://horse/")
                .removePrefix("equigestao://horse/")
                .split("/")
            return parts.lastOrNull()?.takeIf { it.isNotBlank() }
        }
        return cleaned.takeIf { it.isNotBlank() }
    }

    fun findHorseByQrPayload(raw: String, horses: List<Horse>): Horse? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        if (cleaned.startsWith("EQUIGESTAO://stall/", ignoreCase = true)) {
            val stallQuery = cleaned.substringAfter("://stall/").trim()
            if (stallQuery.isNotBlank()) {
                return horses.firstOrNull {
                    it.location.equals(stallQuery, ignoreCase = true) ||
                        it.location.contains(stallQuery, ignoreCase = true)
                }
            }
        }
        val parsedId = parseHorseIdFromQr(cleaned)
        return horses.firstOrNull { h ->
            (parsedId != null && h.id == parsedId) ||
                h.name.equals(cleaned, ignoreCase = true) ||
                (h.location.isNotBlank() && h.location.equals(cleaned, ignoreCase = true)) ||
                (h.registrationNumber.isNotBlank() && h.registrationNumber.equals(cleaned, ignoreCase = true)) ||
                (h.microchip.isNotBlank() && h.microchip.equals(cleaned, ignoreCase = true))
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        return bmp
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val scaled = if (maxOf(bitmap.width, bitmap.height) > 1200) {
            val ratio = 1200f / maxOf(bitmap.width, bitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val width = scaled.width
        val height = scaled.height
        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        return runCatching {
            MultiFormatReader().decode(binary, hints).text
        }.getOrNull()
    }

    fun decodeQrFromYuvPlane(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int
    ): String? {
        if (width <= 0 || height <= 0) return null
        val normalized = if (rowStride == width && yBytes.size >= width * height) {
            yBytes
        } else {
            val compact = ByteArray(width * height)
            for (row in 0 until height) {
                val srcPos = row * rowStride
                if (srcPos + width <= yBytes.size) {
                    System.arraycopy(yBytes, srcPos, compact, row * width, width)
                }
            }
            compact
        }
        val source = PlanarYUVLuminanceSource(
            normalized,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val binary = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
        return runCatching {
            MultiFormatReader().decode(binary, hints).text
        }.getOrNull()
    }

    fun shareHorseQrLabel(
        context: Context,
        orgName: String,
        orgId: String,
        horse: Horse,
        dietSummary: String
    ) {
        val w = 900
        val h = 1160
        val label = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(label)
        canvas.drawColor(Color.WHITE)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#09090B") }
        canvas.drawRect(0f, 0f, w.toFloat(), 210f, headerPaint)

        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15") }
        canvas.drawRect(0f, 200f, w.toFloat(), 212f, goldPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FACC15")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("EQUIGESTÃO PRO • ETIQUETA DE BAIA", 48f, 70f, brandPaint)

        val orgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(orgName.take(28), 48f, 134f, orgPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4D4D8")
            textSize = 28f
        }
        canvas.drawText("Baia / Local: ${horse.location.ifBlank { "Sem baia" }}", 48f, 178f, subPaint)

        val horsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111215")
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(horse.name.take(22), 48f, 300f, horsePaint)

        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3F3F46")
            textSize = 30f
        }
        canvas.drawText("${horse.breed} • ${HorseCategory.fromRaw(horse.category).label}", 48f, 352f, infoPaint)
        canvas.drawText("Dieta: ${dietSummary.ifBlank { "Consultar ficha no app" }.take(44)}", 48f, 398f, infoPaint)

        val qrPayload = buildHorseQrPayload(orgId, horse.id)
        val qrBmp = generateQrBitmap(qrPayload, 560)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E4E7")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val boxRect = RectF(150f, 445f, 750f, 1045f)
        canvas.drawRoundRect(boxRect, 28f, 28f, borderPaint)
        canvas.drawBitmap(qrBmp, 170f, 465f, null)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#52525B")
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Aponte o app na baia para abrir dieta, medicação e alertas GTA", w / 2f, 1105f, footerPaint)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = horse.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cavalo" }
        val file = File(dir, "etiqueta_qr_$safeName.png")
        FileOutputStream(file).use { out ->
            label.compress(Bitmap.CompressFormat.PNG, 95, out)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Etiqueta QR Baia - ${horse.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar / Imprimir Etiqueta QR"))
    }
}
