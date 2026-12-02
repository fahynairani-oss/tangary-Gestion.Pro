package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.BuildConfig
import com.example.data.local.dao.*
import com.example.data.local.entity.*

@Database(
    entities = [
        OwnerEntity::class,
        OrganizationEntity::class,
        CategoryEntity::class,
        AuditLogEntity::class,
        FinancialAccountEntity::class,
        TransactionEntity::class,
        TransferEntity::class,
        DebtEntity::class,
        ReceivableEntity::class,
        AnnualBudgetEntity::class,
        FinancialPlanEntity::class,
        ActionPlanEntity::class,
        ProjectEntity::class,
        ProjectActivityEntity::class,
        ContactEntity::class,
        LocationEntity::class,
        EventEntity::class,
        TaskEntity::class,
        MeetingEntity::class,
        ParticipantEntity::class,
        NoteEntity::class,
        DocumentEntity::class,
        ReminderEntity::class
    ],
    version = TangaryDatabase.CURRENT_DB_VERSION,
    exportSchema = true
)
abstract class TangaryDatabase : RoomDatabase() {
    abstract fun coreDao(): CoreDao
    abstract fun financeDao(): FinanceDao
    abstract fun planningDao(): PlanningDao
    abstract fun workDao(): WorkDao
    abstract fun directoryDao(): DirectoryDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val DB_NAME = "tangary_gestion_pro.db"
        const val CURRENT_DB_VERSION = 1

        @Volatile
        private var INSTANCE: TangaryDatabase? = null

        /**
         * Registre centralisé des migrations non destructives.
         * RÈGLE ABSOLUE : ne jamais utiliser fallbackToDestructiveMigration().
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Migration non destructive prête pour la future évolution de schéma v1 -> v2
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2
        )

        fun getInstance(context: Context): TangaryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    // Sauvegarde de sécurité automatique et vérifiée avant toute montée de version ou migration Room
                    DatabaseSafetyBackup.backupBeforeOpenIfNeeded(
                        context = appContext,
                        dbName = DB_NAME,
                        targetDbVersion = CURRENT_DB_VERSION,
                        currentAppVersionCode = BuildConfig.VERSION_CODE
                    )
                    Room.databaseBuilder(
                        appContext,
                        TangaryDatabase::class.java,
                        DB_NAME
                    )
                        .addMigrations(*ALL_MIGRATIONS)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
