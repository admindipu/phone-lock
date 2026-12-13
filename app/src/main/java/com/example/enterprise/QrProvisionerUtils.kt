package com.example.enterprise

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONObject
import java.io.File

data class ParsedCustomerQr(
    val shopEmail: String? = null,
    val agreementId: String? = null,
    val isEnterpriseJson: Boolean = false
)

object QrProvisionerUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    fun buildCustomerBindDeepLink(
        shopOwnerEmail: String,
        agreementId: String? = null
    ): String {
        val builder = Uri.Builder()
            .scheme("mobiworld")
            .authority("customer-setup")
            .appendQueryParameter("shopEmail", shopOwnerEmail.trim().lowercase())
        if (!agreementId.isNullOrBlank()) {
            builder.appendQueryParameter("agreementId", agreementId.trim())
        }
        return builder.build().toString()
    }

    fun parseCustomerSetupScan(raw: String): ParsedCustomerQr? {
        val trimmed = raw.trim()
        if (trimmed.startsWith("mobiworld://customer-setup")) {
            val uri = Uri.parse(trimmed)
            return ParsedCustomerQr(
                shopEmail = uri.getQueryParameter("shopEmail"),
                agreementId = uri.getQueryParameter("agreementId"),
                isEnterpriseJson = false
            )
        }
        if (trimmed.startsWith("{")) {
            return runCatching {
                val obj = JSONObject(trimmed)
                val extras = obj.optJSONObject("android.app.extra.PROVISIONING_ADMIN_EXTRAS_BUNDLE")
                val shop = extras?.optString("mobi_world_shop_admin")?.takeIf { it.isNotBlank() }
                val agr = extras?.optString("emi_agreement_id")?.takeIf { it.isNotBlank() }
                if (obj.has("android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME") || shop != null) {
                    ParsedCustomerQr(
                        shopEmail = shop,
                        agreementId = agr,
                        isEnterpriseJson = true
                    )
                } else {
                    null
                }
            }.getOrNull()
        }
        return null
    }

    fun extractImeiFromBarcode(raw: String): String? {
        val digitsOnly = raw.filter { it.isDigit() }
        if (digitsOnly.length >= 15) {
            // Find any 15-digit window that passes Luhn, or return first 15 digits
            for (start in 0..(digitsOnly.length - 15)) {
                val candidate = digitsOnly.substring(start, start + 15)
                if (SecurityCryptoUtils.isValidImei15(candidate)) {
                    return candidate
                }
            }
            return digitsOnly.take(15)
        }
        return null
    }

    fun decodeBarcodeYuv(
        yuvBytes: ByteArray,
        width: Int,
        height: Int
    ): String? {
        return runCatching {
            val cropW = (width * 0.85f).toInt().coerceAtLeast(1)
            val cropH = (height * 0.85f).toInt().coerceAtLeast(1)
            val left = (width - cropW) / 2
            val top = (height - cropH) / 2
            val source = PlanarYUVLuminanceSource(
                yuvBytes,
                width,
                height,
                left,
                top,
                cropW,
                cropH,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.TRY_HARDER to true,
                        DecodeHintType.POSSIBLE_FORMATS to listOf(
                            BarcodeFormat.QR_CODE,
                            BarcodeFormat.CODE_128,
                            BarcodeFormat.CODE_39,
                            BarcodeFormat.EAN_13,
                            BarcodeFormat.UPC_A
                        )
                    )
                )
            }
            reader.decode(bitmap).text
        }.getOrNull()
    }

    fun shareInstalledCustomerApk(context: Context): Result<Unit> {
        return runCatching {
            val appInfo = context.packageManager.getApplicationInfo(context.packageName, 0)
            val sourceApk = File(appInfo.sourceDir)
            val exportDir = File(context.cacheDir, "shared_apk").apply { mkdirs() }
            val outApk = File(exportDir, "MobiWorld-Customer.apk")
            sourceApk.copyTo(outApk, overwrite = true)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outApk
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Mobi World Customer App Installer")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Install Mobi World on your financed smartphone, sign in with your Google account, and scan the shop QR to activate Customer Care."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Send Mobi World Customer APK").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun shareInstallLink(context: Context, apkUrl: String, shopEmail: String) {
        val text = if (apkUrl.isNotBlank()) {
            "Download Mobi World Customer App: $apkUrl\nAfter installing, scan the Shop Owner QR ($shopEmail) to bind your EMI device."
        } else {
            "Mobi World Customer Onboarding Link:\n${buildCustomerBindDeepLink(shopEmail)}"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share Customer Install Link").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
