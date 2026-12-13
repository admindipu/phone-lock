package com.example.enterprise

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

enum class LaunchedAppEntry {
    ADMIN_APP,
    CUSTOMER_APP
}

/**
 * Splits Mobi World into two dedicated launcher apps ("Mobi Admin" and "Mobi Care")
 * inside the Android package and permanently hides the unused launcher icon once a
 * handset is provisioned as a Customer phone or Shop Owner phone.
 */
object AppLauncherSplitter {
    const val ADMIN_ALIAS = "com.example.MobiAdminLauncher"
    const val CUSTOMER_ALIAS = "com.example.MobiCustomerLauncher"

    fun resolveEntryMode(context: Context, intent: Intent?): LaunchedAppEntry {
        DeviceRoleLockStore(context.applicationContext).handleIncomingIntent(intent)
        return LaunchedAppEntry.CUSTOMER_APP
    }

    fun isAdminLauncherEnabled(context: Context): Boolean = false

    fun isCustomerLauncherEnabled(context: Context): Boolean = true

    fun lockPhoneToCustomerAppOnly(
        context: Context,
        shopEmail: String? = null,
        agreementId: String? = null
    ) {
        DeviceRoleLockStore(context.applicationContext).lockToCustomerOnly(
            shopEmail = shopEmail,
            agreementId = agreementId
        )
    }

    fun lockPhoneToAdminAppOnly(context: Context) {
        // Pure Mobi Care Customer APK never switches to Admin mode
    }

    fun restoreBothLaunchersForTesting(context: Context) {
        // Single-purpose Mobi Care Customer APK
    }

    private fun isComponentEnabled(context: Context, className: String): Boolean = true

    private fun setAliasState(context: Context, className: String, enabled: Boolean) = Unit
}
