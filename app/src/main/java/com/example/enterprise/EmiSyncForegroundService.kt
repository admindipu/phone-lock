package com.example.enterprise

import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DeviceLockStatus
import com.example.data.model.EnrollmentStatus
import com.example.data.model.FinancedDevice
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Keeps a live background Firestore listener active on Customer devices so remote Lock/Unlock,
 * FRP policy updates, and Admin Release commands execute immediately even when Mobi Care is
 * minimized or another app is open on screen.
 */
class EmiSyncForegroundService : Service() {

    private var listenerRegistration: ListenerRegistration? = null
    private var lastObservedLockState: Boolean? = null
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private var watchdogActive = false

    private val lockWatchdogRunnable = object : Runnable {
        override fun run() {
            if (!watchdogActive) return
            val roleStore = DeviceRoleLockStore(this@EmiSyncForegroundService)
            if (!roleStore.isLocallyLocked()) {
                watchdogActive = false
                return
            }

            val inDialerGrace = SystemClock.elapsedRealtime() < dialerGraceUntilElapsedMs
            val controller = EnterpriseDeviceController(this@EmiSyncForegroundService)
            val caps = controller.inspectCapabilities()

            if (!inDialerGrace && !isLockScreenInForeground) {
                if (caps.isDeviceOwnerActive) {
                    if (controller.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_LOCKED) {
                        controller.applyDeviceOwnerHardening(
                            frpAdminAccount = roleStore.readState().boundShopEmail ?: roleStore.readCustomerEmail(),
                            enableFrp = true
                        )
                        bringLockScreenToFront(true)
                    }
                } else if (caps.isAdminActive) {
                    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    val keyguardLocked = km?.isKeyguardLocked == true
                    if (!keyguardLocked && controller.getLockTaskModeState() == ActivityManager.LOCK_TASK_MODE_NONE) {
                        controller.executeOfficialLock()
                        bringLockScreenToFront(false)
                    }
                }
            }

            watchdogHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SYNC) {
            stopWatchdog()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val ongoingNotification = buildSyncNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    SYNC_NOTIFICATION_ID,
                    ongoingNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(SYNC_NOTIFICATION_ID, ongoingNotification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enter foreground service mode: ${e.localizedMessage}")
        }

        val roleStore = DeviceRoleLockStore(this)
        if (roleStore.isLocallyLocked()) {
            val controller = EnterpriseDeviceController(this)
            val caps = controller.inspectCapabilities()
            if (caps.isDeviceOwnerActive) {
                controller.applyDeviceOwnerHardening(
                    frpAdminAccount = roleStore.readState().boundShopEmail ?: roleStore.readCustomerEmail(),
                    enableFrp = true
                )
            }
            postCachedUrgentLockNotification(
                dueAmount = roleStore.readCachedDueAmount(),
                monthlyEmi = roleStore.readCachedMonthlyEmi()
            )
            startWatchdog()
            if (!isLockScreenInForeground) {
                if (caps.canEnforceOsLock) {
                    controller.executeOfficialLock()
                }
                bringLockScreenToFront(caps.isDeviceOwnerActive)
            }
        }

        attachCustomerFirestoreListener()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val roleStore = DeviceRoleLockStore(this)
        if (roleStore.isLocallyLocked() || !roleStore.readCustomerEmail().isNullOrBlank()) {
            startOrEnsureRunning(applicationContext)
            if (roleStore.isLocallyLocked() && EnterpriseDeviceController(this).inspectCapabilities().isDeviceOwnerActive) {
                bringLockScreenToFront(true)
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopWatchdog()
        listenerRegistration?.remove()
        listenerRegistration = null
        super.onDestroy()
    }

    private fun startWatchdog() {
        if (watchdogActive) return
        watchdogActive = true
        watchdogHandler.removeCallbacks(lockWatchdogRunnable)
        watchdogHandler.postDelayed(lockWatchdogRunnable, WATCHDOG_INTERVAL_MS)
    }

    private fun stopWatchdog() {
        watchdogActive = false
        watchdogHandler.removeCallbacks(lockWatchdogRunnable)
    }

    private fun attachCustomerFirestoreListener() {
        listenerRegistration?.remove()
        val roleStore = DeviceRoleLockStore(this)
        val email = (Firebase.auth.currentUser?.email ?: roleStore.readCustomerEmail())
            ?.trim()
            ?.lowercase()
            .orEmpty()
        if (email.isBlank()) {
            Log.d(TAG, "No customer email bound yet for background EMI sync.")
            return
        }
        roleStore.saveCustomerEmail(email)

        val dbId = getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)

        listenerRegistration = db.collection("devices")
            .whereEqualTo("customerEmail", email)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Background EMI listener error: ${error.localizedMessage}")
                    return@addSnapshotListener
                }
                val devices = snapshot?.documents
                    ?.mapNotNull { it.toObject(FinancedDevice::class.java) }
                    .orEmpty()

                val controller = EnterpriseDeviceController(this)
                val caps = controller.inspectCapabilities()

                // Check Admin-explicit release command
                val releasedDevice = devices.firstOrNull {
                    it.enrollmentStatusEnum == EnrollmentStatus.DEMO_MODE_UNENROLLED && !it.frpPolicyActive
                }
                if (releasedDevice != null && caps.canEnforceOsLock) {
                    controller.releaseDeviceOwnerAndAdmin(null)
                } else if (caps.isDeviceOwnerActive && devices.isNotEmpty()) {
                    val primary = devices.first()
                    controller.applyDeviceOwnerHardening(
                        frpAdminAccount = roleStore.readState().boundShopEmail ?: email,
                        enableFrp = primary.frpPolicyActive
                    )
                }

                val lockedDevice = devices.firstOrNull { it.lockStatusEnum == DeviceLockStatus.LOCKED }
                if (lockedDevice != null) {
                    roleStore.setLockGuardState(
                        locked = true,
                        dueAmount = lockedDevice.outstandingBalance,
                        monthlyEmi = lockedDevice.monthlyInstallment,
                        agreementId = lockedDevice.emiAgreementId
                    )
                    startWatchdog()
                    postUrgentLockNotification(lockedDevice)
                    if (lastObservedLockState != true) {
                        lastObservedLockState = true
                        if (caps.canEnforceOsLock) {
                            controller.executeOfficialLock()
                        }
                        bringLockScreenToFront(caps.isDeviceOwnerActive)
                    }
                } else {
                    lastObservedLockState = false
                    stopWatchdog()
                    roleStore.setLockGuardState(locked = false)
                    clearUrgentLockNotification()
                }
            }
    }

    private fun bringLockScreenToFront(isDeviceOwner: Boolean) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_FROM_LOCK_SERVICE, true)
        }
        if (isDeviceOwner || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            runCatching { startActivity(launchIntent) }
        } else {
            runCatching { startActivity(launchIntent) }
        }
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val syncChannel = NotificationChannel(
            CHANNEL_SYNC,
            "Mobi World EMI Protection",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Mobi World EMI status and remote lock protection synchronized."
            setShowBadge(false)
        }
        val lockChannel = NotificationChannel(
            CHANNEL_LOCK_ALERT,
            "Mobi World EMI Device Lock",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts and lock screen access when an installment becomes overdue."
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(syncChannel)
        nm.createNotificationChannel(lockChannel)
    }

    private fun buildSyncNotification(): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_FROM_LOCK_SERVICE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            101,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_SYNC)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mobi Care EMI Protection Active")
            .setContentText("Device status synced • Support: $SUPPORT_PHONE_DISPLAY")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun postCachedUrgentLockNotification(dueAmount: Long, monthlyEmi: Long) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_FROM_LOCK_SERVICE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            202,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_LOCK_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Phone Locked — EMI Overdue (₹$dueAmount Due)")
            .setContentText("Monthly EMI ₹$monthlyEmi. Call Mobi World: $SUPPORT_PHONE_DISPLAY")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
        nm.notify(LOCK_NOTIFICATION_ID, notification)
    }

    private fun postUrgentLockNotification(device: FinancedDevice) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_FROM_LOCK_SERVICE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            202,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_LOCK_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Phone Locked — EMI Overdue (₹${device.outstandingBalance} Due)")
            .setContentText("Monthly EMI ₹${device.monthlyInstallment}. Call Mobi World: $SUPPORT_PHONE_DISPLAY")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Your financed ${device.brand} ${device.model} is temporarily restricted.\nTotal Due: ₹${device.outstandingBalance} | Monthly EMI: ₹${device.monthlyInstallment}\nCall Mobi World: $SUPPORT_PHONE_DISPLAY"
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
        nm.notify(LOCK_NOTIFICATION_ID, notification)
    }

    private fun clearUrgentLockNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(LOCK_NOTIFICATION_ID)
    }

    companion object {
        private const val TAG = "EmiSyncService"
        private const val CHANNEL_SYNC = "mobi_emi_sync"
        private const val CHANNEL_LOCK_ALERT = "mobi_emi_lock"
        private const val SYNC_NOTIFICATION_ID = 4101
        private const val LOCK_NOTIFICATION_ID = 4102
        private const val WATCHDOG_INTERVAL_MS = 3500L
        const val ACTION_STOP_SYNC = "com.example.action.STOP_EMI_SYNC"
        const val EXTRA_FROM_LOCK_SERVICE = "extra_from_lock_service"
        const val SUPPORT_PHONE_DISPLAY = "9088220753"

        @Volatile
        var isLockScreenInForeground: Boolean = false

        @Volatile
        private var dialerGraceUntilElapsedMs: Long = 0L

        fun allowSupportCallGrace(durationMs: Long = 25_000L) {
            dialerGraceUntilElapsedMs = SystemClock.elapsedRealtime() + durationMs
        }

        fun startOrEnsureRunning(context: Context) {
            val intent = Intent(context.applicationContext, EmiSyncForegroundService::class.java)
            try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start EmiSyncForegroundService: ${e.localizedMessage}")
            }
        }

        fun stopSync(context: Context) {
            val intent = Intent(context.applicationContext, EmiSyncForegroundService::class.java).apply {
                action = ACTION_STOP_SYNC
            }
            runCatching { context.applicationContext.stopService(intent) }
        }
    }
}
