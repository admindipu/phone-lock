package com.example.enterprise

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.FinancedDevice
import com.example.data.model.WallpaperTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WallpaperRenderer {

    fun renderReminderWallpaper(
        context: Context,
        device: FinancedDevice,
        customMessage: String?,
        theme: WallpaperTheme
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Base background artwork
        val baseDrawable = BitmapFactory.decodeResource(context.resources, R.drawable.img_mobi_wallpaper_gold)
        if (baseDrawable != null) {
            val scaled = Bitmap.createScaledBitmap(baseDrawable, width, height, true)
            canvas.drawBitmap(scaled, 0f, 0f, null)
            if (scaled != baseDrawable) scaled.recycle()
            baseDrawable.recycle()
        } else {
            canvas.drawColor(Color.parseColor("#0A0A0C"))
        }

        // Theme tint overlay
        val overlayColor = when (theme) {
            WallpaperTheme.OBSIDIAN_GOLD -> Color.argb(145, 10, 10, 14)
            WallpaperTheme.MATTE_CARBON -> Color.argb(185, 16, 17, 22)
            WallpaperTheme.ROYAL_EMERALD -> Color.argb(165, 9, 26, 20)
        }
        canvas.drawColor(overlayColor)

        val accentColor = when (theme) {
            WallpaperTheme.OBSIDIAN_GOLD -> Color.parseColor("#D4AF37")
            WallpaperTheme.MATTE_CARBON -> Color.parseColor("#E2C46D")
            WallpaperTheme.ROYAL_EMERALD -> Color.parseColor("#34D399")
        }

        // Luxury center card
        val cardRect = RectF(90f, 520f, 990f, 1340f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(228, 18, 19, 24)
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                accentColor, Color.parseColor("#6E5412"), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.16f
        }
        canvas.drawText("MOBI WORLD", 150f, 620f, brandPaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B5B7C0")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("AUTHORIZED EMI CARE PORTAL", 150f, 670f, subtitlePaint)

        val dividerPaint = Paint().apply {
            color = Color.argb(90, 212, 175, 55)
            strokeWidth = 2f
        }
        canvas.drawLine(150f, 710f, 930f, 710f, dividerPaint)

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3EE")
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("EMI ₹${device.monthlyInstallment}/mo", 150f, 800f, headlinePaint)

        val dueFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val dueText = "Next Due: ${dueFmt.format(Date(device.nextDueDateMillis))}  •  ${device.paidInstallments}/${device.totalInstallments} Paid"
        val duePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(dueText, 150f, 865f, duePaint)

        val msg = customMessage?.takeIf { it.isNotBlank() }
            ?: "Friendly reminder for ${device.brand} ${device.model} (${device.emiAgreementId}). Thank you for choosing Mobi World."

        val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8DAE0")
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val staticLayout = StaticLayout.Builder.obtain(msg, 0, msg.length, bodyTextPaint, 780)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(10f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(150f, 935f)
        staticLayout.draw(canvas)
        canvas.restore()

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7D818E")
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("AGREEMENT: ${device.emiAgreementId}", 150f, 1240f, footerPaint)
        canvas.drawText("SUPPORT: +91 9088220753", 150f, 1285f, footerPaint)

        return bitmap
    }

    suspend fun applyVoluntaryWallpaper(
        context: Context,
        device: FinancedDevice,
        customMessage: String?,
        theme: WallpaperTheme
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val bitmap = renderReminderWallpaper(context, device, customMessage, theme)
            val manager = WallpaperManager.getInstance(context.applicationContext)
            manager.setBitmap(bitmap)
            bitmap.recycle()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
