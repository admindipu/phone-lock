package com.example.enterprise

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import android.util.Log

/**
 * Official Android Enterprise / Device Admin receiver.
 *
 * When provisioned as Device Owner (Factory Reset QR / Zero-Touch or ADB dpm set-device-owner):
 * - Blocks uninstallation of Mobi World (`setUninstallBlocked`).
 * - Blocks Factory Reset, Safe Boot, Secondary Users, and App Force-Stop/Clear-Data.
 * - Configures LockTask features (`LOCK_TASK_FEATURE_NONE`) and `DISALLOW_CREATE_WINDOWS`
 *   so Home, Recents, Swipe-Up, Notification Shade, and floating overlays are completely locked.
 */
class MobiDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        val controller = EnterpriseDeviceController(context)
        if (controller.inspectCapabilities().isDeviceOwnerActive) {
            controller.applyDeviceOwnerHardening(enableFrp = true)
            Log.i(TAG, "Mobi World Device Owner hardening applied on enable.")
        } else {
            Log.i(TAG, "Mobi World Device Admin receiver enabled.")
        }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val admin = ComponentName(context, MobiDeviceAdminReceiver::class.java)
        try {
            if (dpm?.isAdminActive(admin) == true) {
                dpm.lockNow()
            }
        } catch (_: SecurityException) {
        }
        Log.w(TAG, "Device Admin deactivation requested; screen locked.")
        return "Mobi World EMI Protection is active on this device. Removing Device Admin without full EMI settlement is restricted under your financing agreement. Note: Full non-removable protection requires Android Enterprise Device Owner provisioning."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.i(TAG, "Mobi World Device Admin receiver disabled.")
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        super.onLockTaskModeEntering(context, intent, pkg)
        EnterpriseDeviceController(context).applyLockTaskRestrictions(entering = true)
        Log.i(TAG, "Entered LockTask mode for $pkg.")
    }

    override fun onLockTaskModeExiting(context: Context, intent: Intent) {
        super.onLockTaskModeExiting(context, intent)
        EnterpriseDeviceController(context).applyLockTaskRestrictions(entering = false)
        Log.i(TAG, "Exited LockTask mode.")
    }

    @Suppress("DEPRECATION")
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        val extras: PersistableBundle? = intent.getParcelableExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE)
        val roleStore = DeviceRoleLockStore(context)
        roleStore.applyProvisioningExtras(extras)
        val shopEmail = extras?.getString("mobi_world_shop_admin")
        // Always lock provisioned Device Owner handsets to Mobi Care Customer App only
        AppLauncherSplitter.lockPhoneToCustomerAppOnly(
            context = context,
            shopEmail = shopEmail,
            agreementId = extras?.getString("emi_agreement_id")
        )
        EnterpriseDeviceController(context).applyDeviceOwnerHardening(
            frpAdminAccount = shopEmail,
            enableFrp = true
        )
        Log.i(TAG, "Android Enterprise provisioning completed; Customer-Only + Device Owner hardening active.")
    }

    companion object {
        private const val TAG = "MobiDeviceAdmin"
    }
}
