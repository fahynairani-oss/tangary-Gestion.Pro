package com.example

import android.app.Application
import com.example.core.activation.ActivationPreferences
import com.example.core.dashboard.DashboardPreferences
import com.example.core.notifications.NotificationHelper
import com.example.core.notifications.ReminderWorker
import com.example.core.security.SecurityPreferences
import com.example.core.update.UpdatePreferences
import com.example.data.local.DatabaseInitializer
import com.example.data.local.TangaryDatabase
import com.example.data.local.entity.AuditLogEntity
import com.example.data.repository.TangaryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class TangaryApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: TangaryDatabase by lazy { TangaryDatabase.getInstance(this) }
    val repository: TangaryRepository by lazy { TangaryRepository(database) }
    val securityPreferences: SecurityPreferences by lazy { SecurityPreferences(this) }
    val activationPreferences: ActivationPreferences by lazy { ActivationPreferences(this) }
    val dashboardPreferences: DashboardPreferences by lazy { DashboardPreferences(this) }
    val updatePreferences: UpdatePreferences by lazy { UpdatePreferences(this) }

    override fun onCreate() {
        super.onCreate()
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val migratedLegacy = if (!isRobolectric) {
            runBlocking(Dispatchers.IO) {
                val pinConfigured = securityPreferences.isPinConfiguredOnce()
                activationPreferences.initializeOrMigrateBeforeDbOpen(isPinConfigured = pinConfigured)
            }
        } else {
            false
        }
        NotificationHelper.createChannels(this)
        applicationScope.launch {
            DatabaseInitializer.ensureInitialized(database)
            if (migratedLegacy) {
                database.coreDao().insertAuditLog(
                    AuditLogEntity(
                        actionType = "ACTIVATION",
                        entityName = "Licence",
                        summary = "Licence permanente de transition accordée automatiquement (installation existante build ≤ 4 → build 5)"
                    )
                )
            }
            runCatching { ReminderWorker.schedulePeriodicChecks(this@TangaryApplication) }
        }
    }
}
