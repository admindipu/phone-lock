package com.example.enterprise

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.app.admin.FactoryResetProtectionPolicy
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserManager
import com.example.data.model.EnrollmentStatus
import com.example.data.model.OemIntegration
import org.json.JSONObject

data class EnterpriseCapabilities(
    val isDeviceOwnerActive: Boolean,
    val isAdminActive: Boolean,
    val canEnforceOsLock: Boolean,
    val isDemoMode: Boolean,
    val detectedManufacturer: String,
    val detectedModel: String,
    val androidApiLevel: Int,
    val enrollmentStatus: EnrollmentStatus,
    val oemIntegration: OemIntegration,
    val supportsOfficialFrpApi: Boolean,
    val statusHeadline: String,
    val statusDetail: String
)

sealed interface EnterpriseExecutionResult {
    data class Executed(val message: String) : EnterpriseExecutionResult
    data class CloudSyncedOnly(val reason: String) : EnterpriseExecutionResult
    data class Failed(val error: String) : EnterpriseExecutionResult
}

/**
 * Interfaces with official Android DevicePolicyManager APIs:
 * - Device Owner mode: Full Kiosk LockTask (LOCK_TASK_FEATURE_NONE), setUninstallBlocked(true),
 *   DISALLOW_FACTORY_RESET, DISALLOW_SAFE_BOOT, FactoryResetProtectionPolicy, and OS lockNow().
 * - Device Admin mode (activated via ACTION_ADD_DEVICE_ADMIN): Real OS lockNow() screen lock +
 *   official Android Screen Pinning + Mobi World EMI Lock Screen.
 * - Unenrolled mode: Real-time Cloud Firestore lock-state synchronization + prompt to activate Device Admin.
 */
class EnterpriseDeviceController(private val context: Context) {

    private val dpm: DevicePolicyManager? =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    private val activityManager: ActivityManager? =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val adminComponent = ComponentName(context, MobiDeviceAdminReceiver::class.java)

    fun inspectCapabilities(): EnterpriseCapabilities {
        val isDeviceOwner = try {
            dpm?.isDeviceOwnerApp(context.packageName) == true
        } catch (_: SecurityException) {
            false
        }
        val isAdminActive = try {
            dpm?.isAdminActive(adminComponent) == true
        } catch (_: SecurityException) {
            false
        }

        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Android" }
        val model = Build.MODEL.orEmpty().ifBlank { "Device" }
        val canOsLock = isDeviceOwner || isAdminActive

        val enrollment = when {
            isDeviceOwner -> EnrollmentStatus.DEVICE_OWNER_ACTIVE
            isAdminActive -> EnrollmentStatus.DEVICE_ADMIN_ACTIVE
            else -> EnrollmentStatus.PENDING_PROVISIONING
        }

        val integration = when {
            isDeviceOwner -> OemIntegration.ANDROID_ENTERPRISE_DPC
            isAdminActive -> OemIntegration.ANDROID_DEVICE_ADMIN
            else -> OemIntegration.CLOUD_POLICY_SYNC
        }

        val headline = when {
            isDeviceOwner -> "Device Owner Protected (Unremovable)"
            isAdminActive -> "Standard Device Admin Only (Removable)"
            else -> "Cloud Sync Only • Device Owner Not Enrolled"
        }

        val detail = when {
            isDeviceOwner ->
                "Android Enterprise Device Owner active on $manufacturer $model. Device Admin cannot be removed, uninstall is blocked, and FRP Factory Reset lock is controlled exclusively from Admin Panel."
            isAdminActive ->
                "WARNING on $manufacturer $model: Standard Device Admin enables OS screen lock, but Android OS still allows users to turn off Device Admin in Settings and does NOT block Factory Reset. Enroll as Device Owner (QR Hub / USB ADB) for unbreakable lock."
            else ->
                "Cloud policy sync is live. To make Device Admin & FRP impossible to bypass until released from Admin Panel, provision the handset as Device Owner via QR Hub or USB ADB."
        }

        return EnterpriseCapabilities(
            isDeviceOwnerActive = isDeviceOwner,
            isAdminActive = isAdminActive,
            canEnforceOsLock = canOsLock,
            isDemoMode = false,
            detectedManufacturer = manufacturer,
            detectedModel = model,
            androidApiLevel = Build.VERSION.SDK_INT,
            enrollmentStatus = enrollment,
            oemIntegration = integration,
            supportsOfficialFrpApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
            statusHeadline = headline,
            statusDetail = detail
        )
    }

    fun buildAdbDeviceOwnerCommand(): String {
        return "adb shell dpm set-device-owner $CUSTOMER_PACKAGE_NAME/${MobiDeviceAdminReceiver::class.java.name}"
    }

    companion object {
        const val CUSTOMER_PACKAGE_NAME = "com.aistudio.mobiworld.kqmzvx"
    }

    fun getLockTaskModeState(): Int {
        return try {
            activityManager?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
        } catch (_: Exception) {
            ActivityManager.LOCK_TASK_MODE_NONE
        }
    }

    fun isScreenLockedOrPinned(): Boolean {
        return getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun createActivateDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows Mobi World to enforce authorized EMI payment screen locks when an installment becomes overdue."
            )
        }
    }

    fun deactivateDeviceAdmin(): Boolean {
        // Customer app never allows local deactivation of Device Admin; only Shop Admin cloud release can deactivate
        return false
    }

    fun executeOfficialLock(): EnterpriseExecutionResult {
        val caps = inspectCapabilities()
        if (!caps.canEnforceOsLock) {
            return EnterpriseExecutionResult.CloudSyncedOnly(
                "Cloud lock command dispatched to customer device. Activate Device Admin on the customer phone to trigger OS screen lock."
            )
        }
        return try {
            if (caps.isDeviceOwnerActive) {
                applyDeviceOwnerHardening(enableFrp = true)
            }
            dpm?.lockNow()
            EnterpriseExecutionResult.Executed(
                if (caps.isDeviceOwnerActive) {
                    "Device Owner OS lock, anti-uninstall & kiosk enforcement triggered."
                } else {
                    "Android DevicePolicyManager.lockNow() executed on device."
                }
            )
        } catch (e: SecurityException) {
            EnterpriseExecutionResult.Failed("SecurityException invoking DevicePolicyManager: ${e.localizedMessage}")
        }
    }

    fun executeOfficialUnlock(activity: Activity? = null): EnterpriseExecutionResult {
        val caps = inspectCapabilities()
        releaseKioskLockIfDeviceOwner(activity)
        return if (caps.canEnforceOsLock) {
            EnterpriseExecutionResult.Executed("Authorized unlock synced and kiosk lock cleared.")
        } else {
            EnterpriseExecutionResult.CloudSyncedOnly("Unlock command synced to customer device.")
        }
    }

    fun applyLockTaskRestrictions(entering: Boolean) {
        val caps = inspectCapabilities()
        if (!caps.isDeviceOwnerActive) return
        try {
            if (entering) {
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_CREATE_WINDOWS)
                dpm?.setStatusBarDisabled(adminComponent, true)
            } else {
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_CREATE_WINDOWS)
                dpm?.setStatusBarDisabled(adminComponent, false)
            }
        } catch (_: SecurityException) {
        }
    }

    fun applyDeviceOwnerHardening(
        frpAdminAccount: String? = null,
        enableFrp: Boolean = true
    ): EnterpriseExecutionResult {
        val caps = inspectCapabilities()
        if (!caps.isDeviceOwnerActive) {
            return EnterpriseExecutionResult.CloudSyncedOnly(
                "Anti-uninstall, FRP, and non-removable Device Admin require Android Enterprise Device Owner provisioning (QR or USB ADB)."
            )
        }
        return try {
            // Only the Admin Panel controls whether uninstall, account changes, safe boot, and FRP stay locked
            dpm?.setUninstallBlocked(adminComponent, context.packageName, enableFrp)
            dpm?.setLockTaskPackages(adminComponent, arrayOf(context.packageName))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dpm?.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            }

            if (enableFrp) {
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_ADD_USER)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_APPS_CONTROL)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_UNINSTALL_APPS)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_MODIFY_ACCOUNTS)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_USB_FILE_TRANSFER)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA)
            } else {
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_ADD_USER)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_APPS_CONTROL)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_UNINSTALL_APPS)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_MODIFY_ACCOUNTS)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_USB_FILE_TRANSFER)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA)
            }

            configureOfficialFrpPolicy(
                adminGoogleAccountIds = listOfNotNull(frpAdminAccount?.trim()?.takeIf { it.isNotBlank() }),
                enable = enableFrp
            )
        } catch (e: SecurityException) {
            EnterpriseExecutionResult.Failed("Device Owner hardening failed: ${e.localizedMessage}")
        }
    }

    @Suppress("DEPRECATION")
    fun releaseDeviceOwnerAndAdmin(activity: Activity? = null): EnterpriseExecutionResult {
        releaseKioskLockIfDeviceOwner(activity)
        val caps = inspectCapabilities()
        return try {
            if (caps.isDeviceOwnerActive) {
                dpm?.setStatusBarDisabled(adminComponent, false)
                dpm?.setUninstallBlocked(adminComponent, context.packageName, false)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_FACTORY_RESET)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_ADD_USER)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_APPS_CONTROL)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_UNINSTALL_APPS)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_MODIFY_ACCOUNTS)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_USB_FILE_TRANSFER)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA)
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_CREATE_WINDOWS)
                configureOfficialFrpPolicy(emptyList(), enable = false)
                dpm?.clearDeviceOwnerApp(context.packageName)
                EnterpriseExecutionResult.Executed("Device Owner, FRP & Admin access released by Shop Admin.")
            } else if (caps.isAdminActive) {
                dpm?.removeActiveAdmin(adminComponent)
                EnterpriseExecutionResult.Executed("Device Admin access released by Shop Admin.")
            } else {
                EnterpriseExecutionResult.Executed("Protection already released.")
            }
        } catch (e: SecurityException) {
            EnterpriseExecutionResult.Failed("Unable to release protection: ${e.localizedMessage}")
        }
    }

    fun enforceLockScreenAndPinning(activity: Activity?): Int {
        if (activity == null) return ActivityManager.LOCK_TASK_MODE_NONE
        val caps = inspectCapabilities()
        val currentState = getLockTaskModeState()
        if (caps.isDeviceOwnerActive) {
            try {
                dpm?.setUninstallBlocked(adminComponent, context.packageName, true)
                dpm?.setLockTaskPackages(adminComponent, arrayOf(context.packageName))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dpm?.setLockTaskFeatures(adminComponent, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                }
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_CREATE_WINDOWS)
                dpm?.setStatusBarDisabled(adminComponent, true)
                if (currentState != ActivityManager.LOCK_TASK_MODE_LOCKED) {
                    activity.startLockTask()
                }
            } catch (_: Exception) {
            }
        } else {
            // Invoke official Android Screen Pinning on regular/Device Admin handsets to block Home/Recents swipe-up
            if (currentState == ActivityManager.LOCK_TASK_MODE_NONE) {
                try {
                    activity.startLockTask()
                } catch (_: Exception) {
                }
            }
        }
        return getLockTaskModeState()
    }

    fun enforceKioskLockIfDeviceOwner(activity: Activity?) {
        enforceLockScreenAndPinning(activity)
    }

    fun releaseKioskLockIfDeviceOwner(activity: Activity?) {
        applyLockTaskRestrictions(entering = false)
        if (activity == null) return
        try {
            if (getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE) {
                activity.stopLockTask()
            }
        } catch (_: Exception) {
        }
    }

    fun configureOfficialFrpPolicy(adminGoogleAccountIds: List<String>, enable: Boolean): EnterpriseExecutionResult {
        val caps = inspectCapabilities()
        if (!caps.isDeviceOwnerActive) {
            return EnterpriseExecutionResult.CloudSyncedOnly(
                "FactoryResetProtectionPolicy requires Android Enterprise Device Owner provisioning during initial setup (QR or USB ADB)."
            )
        }
        return try {
            if (enable) {
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_FACTORY_RESET)
                dpm?.addUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
            } else {
                dpm?.clearUserRestriction(adminComponent, UserManager.DISALLOW_FACTORY_RESET)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Only pass valid non-blank account IDs; some AOSP ROMs throw IllegalArgumentException for non-numeric IDs
                val cleanAccounts = adminGoogleAccountIds.map { it.trim() }.filter { it.isNotBlank() }
                try {
                    val policy = FactoryResetProtectionPolicy.Builder()
                        .setFactoryResetProtectionAccounts(cleanAccounts)
                        .setFactoryResetProtectionEnabled(enable)
                        .build()
                    dpm?.setFactoryResetProtectionPolicy(adminComponent, policy)
                } catch (_: IllegalArgumentException) {
                    // Fallback: keep DISALLOW_FACTORY_RESET active even if OEM rejects email string format
                }
            }
            EnterpriseExecutionResult.Executed(
                if (enable) "Factory Reset Block (DISALLOW_FACTORY_RESET) & Enterprise FRP Policy ACTIVE."
                else "Factory Reset Protection disabled by Shop Admin."
            )
        } catch (e: SecurityException) {
            EnterpriseExecutionResult.Failed("Unable to set FRP policy: ${e.localizedMessage}")
        }
    }

    fun buildZeroTouchQrPayload(
        shopAdminEmail: String,
        agreementId: String,
        apkDownloadUrl: String? = null
    ): String {
        val extras = JSONObject().apply {
            put("mobi_world_shop_admin", shopAdminEmail)
            put("emi_agreement_id", agreementId)
            put("portal_lock", "CUSTOMER_ONLY")
            put("enrollment_mode", "ANDROID_ENTERPRISE_DEVICE_OWNER")
        }
        val payload = JSONObject().apply {
            put(
                "android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME",
                "$CUSTOMER_PACKAGE_NAME/${MobiDeviceAdminReceiver::class.java.name}"
            )
            if (!apkDownloadUrl.isNullOrBlank()) {
                put(
                    "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION",
                    apkDownloadUrl.trim()
                )
            }
            put("android.app.extra.PROVISIONING_SKIP_ENCRYPTION", false)
            put("android.app.extra.PROVISIONING_ADMIN_EXTRAS_BUNDLE", extras)
        }
        return payload.toString(2)
    }
}
