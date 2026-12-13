package com.example.enterprise

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle

enum class DevicePortalMode {
    UNBOUND,
    SHOP_ADMIN,
    CUSTOMER_ONLY
}

data class CustomerBindingInfo(
    val mode: DevicePortalMode,
    val boundShopEmail: String? = null,
    val boundAgreementId: String? = null,
    val savedApkUrl: String = ""
)

/**
 * Persists strict device-level portal binding so a customer-enrolled phone
 * cannot switch to or access the Shop Owner Admin Console.
 */
class DeviceRoleLockStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readState(): CustomerBindingInfo {
        val rawMode = prefs.getString(KEY_MODE, DevicePortalMode.UNBOUND.name)
        val mode = DevicePortalMode.entries.firstOrNull { it.name == rawMode } ?: DevicePortalMode.UNBOUND
        return CustomerBindingInfo(
            mode = mode,
            boundShopEmail = prefs.getString(KEY_SHOP_EMAIL, null),
            boundAgreementId = prefs.getString(KEY_AGREEMENT_ID, null),
            savedApkUrl = prefs.getString(KEY_APK_URL, "").orEmpty()
        )
    }

    fun lockToCustomerOnly(shopEmail: String? = null, agreementId: String? = null) {
        prefs.edit().apply {
            putString(KEY_MODE, DevicePortalMode.CUSTOMER_ONLY.name)
            if (!shopEmail.isNullOrBlank()) putString(KEY_SHOP_EMAIL, shopEmail.trim().lowercase())
            if (!agreementId.isNullOrBlank()) putString(KEY_AGREEMENT_ID, agreementId.trim())
            apply()
        }
    }

    fun markAsShopAdmin() {
        // Never downgrade a CUSTOMER_ONLY device back to SHOP_ADMIN automatically
        if (readState().mode == DevicePortalMode.CUSTOMER_ONLY) return
        prefs.edit()
            .putString(KEY_MODE, DevicePortalMode.SHOP_ADMIN.name)
            .apply()
    }

    fun ensureCustomerMode() {
        if (readState().mode != DevicePortalMode.CUSTOMER_ONLY) {
            prefs.edit()
                .putString(KEY_MODE, DevicePortalMode.CUSTOMER_ONLY.name)
                .apply()
        }
    }

    fun forceShopAdminMode() {
        // No-op in standalone Mobi Care Customer APK: never downgrade or clear customer lock guard
    }

    fun resetBindingForTestingOnly() {
        prefs.edit().remove(KEY_MODE).remove(KEY_SHOP_EMAIL).remove(KEY_AGREEMENT_ID).apply()
    }

    fun saveApkDownloadUrl(url: String) {
        prefs.edit().putString(KEY_APK_URL, url.trim()).apply()
    }

    fun handleIncomingIntent(intent: Intent?): Boolean {
        val uri: Uri = intent?.data ?: return false
        return applyOnboardingUri(uri)
    }

    fun applyOnboardingUri(uri: Uri): Boolean {
        if (uri.scheme == "mobiworld" && uri.host == "customer-setup") {
            val shopEmail = uri.getQueryParameter("shopEmail")
            val agreementId = uri.getQueryParameter("agreementId")
            AppLauncherSplitter.lockPhoneToCustomerAppOnly(
                context = appContext,
                shopEmail = shopEmail,
                agreementId = agreementId
            )
            return true
        }
        return false
    }

    fun applyProvisioningExtras(extras: PersistableBundle?) {
        if (extras == null) return
        val portalLock = extras.getString("portal_lock")
        val shopAdmin = extras.getString("mobi_world_shop_admin")
        val agreementId = extras.getString("emi_agreement_id")
        if (portalLock == "CUSTOMER_ONLY" || !shopAdmin.isNullOrBlank()) {
            lockToCustomerOnly(shopEmail = shopAdmin, agreementId = agreementId)
        }
    }

    fun saveCustomerEmail(email: String?) {
        if (email.isNullOrBlank()) return
        prefs.edit().putString(KEY_CUSTOMER_EMAIL, email.trim().lowercase()).apply()
    }

    fun readCustomerEmail(): String? = prefs.getString(KEY_CUSTOMER_EMAIL, null)

    fun setLockGuardState(
        locked: Boolean,
        dueAmount: Long = 0L,
        monthlyEmi: Long = 0L,
        agreementId: String? = null
    ) {
        prefs.edit().apply {
            putBoolean(KEY_LOCAL_LOCKED, locked)
            if (locked) {
                putLong(KEY_DUE_AMOUNT, dueAmount)
                putLong(KEY_MONTHLY_EMI, monthlyEmi)
                if (!agreementId.isNullOrBlank()) putString(KEY_LOCKED_AGREEMENT, agreementId)
            } else {
                remove(KEY_DUE_AMOUNT)
                remove(KEY_MONTHLY_EMI)
                remove(KEY_LOCKED_AGREEMENT)
            }
            apply()
        }
    }

    fun isLocallyLocked(): Boolean = prefs.getBoolean(KEY_LOCAL_LOCKED, false)

    fun readCachedDueAmount(): Long = prefs.getLong(KEY_DUE_AMOUNT, 0L)

    fun readCachedMonthlyEmi(): Long = prefs.getLong(KEY_MONTHLY_EMI, 0L)

    fun readCachedAgreementId(): String = prefs.getString(KEY_LOCKED_AGREEMENT, "").orEmpty()

    private companion object {
        const val PREFS_NAME = "mobiworld_role_lock"
        const val KEY_MODE = "device_portal_mode"
        const val KEY_SHOP_EMAIL = "bound_shop_email"
        const val KEY_AGREEMENT_ID = "bound_agreement_id"
        const val KEY_APK_URL = "customer_apk_url"
        const val KEY_CUSTOMER_EMAIL = "bound_customer_email"
        const val KEY_LOCAL_LOCKED = "is_locally_locked"
        const val KEY_DUE_AMOUNT = "cached_due_amount"
        const val KEY_MONTHLY_EMI = "cached_monthly_emi"
        const val KEY_LOCKED_AGREEMENT = "cached_locked_agreement"
    }
}
