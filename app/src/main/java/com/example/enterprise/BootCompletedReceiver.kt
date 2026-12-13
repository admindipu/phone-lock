package com.example.enterprise

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity

/**
 * Restarts EMI background sync after device reboot or app update on Customer-Only phones,
 * and re-enforces lock immediately if the device was locked before reboot.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val store = DeviceRoleLockStore(context)
        if (store.readState().mode == DevicePortalMode.CUSTOMER_ONLY ||
            !store.readCustomerEmail().isNullOrBlank() ||
            store.isLocallyLocked()
        ) {
            EmiSyncForegroundService.startOrEnsureRunning(context)
            val controller = EnterpriseDeviceController(context)
            val caps = controller.inspectCapabilities()
            if (caps.isDeviceOwnerActive) {
                controller.applyDeviceOwnerHardening(
                    frpAdminAccount = store.readState().boundShopEmail ?: store.readCustomerEmail(),
                    enableFrp = true
                )
            }
            if (store.isLocallyLocked()) {
                if (caps.canEnforceOsLock) {
                    controller.executeOfficialLock()
                }
                runCatching {
                    context.startActivity(
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                    )
                }
            }
        }
    }
}
