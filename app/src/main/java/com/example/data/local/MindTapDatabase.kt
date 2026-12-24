package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TapSessionEntity::class,
        DeveloperNoticeEntity::class,
        LocalUserEntity::class,
        WalletLedgerEntity::class,
        SubscriptionRequestEntity::class,
        LocalAppConfigEntity::class,
        AdminAuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MindTapDatabase : RoomDatabase() {
    abstract fun tapSessionDao(): TapSessionDao
    abstract fun developerNoticeDao(): DeveloperNoticeDao
    abstract fun localUserDao(): LocalUserDao
    abstract fun walletLedgerDao(): WalletLedgerDao
    abstract fun subscriptionRequestDao(): SubscriptionRequestDao
    abstract fun localAppConfigDao(): LocalAppConfigDao
    abstract fun adminAuditLogDao(): AdminAuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: MindTapDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_users` (
                        `id` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `tapBalance` INTEGER NOT NULL,
                        `welcomeBonusGranted` INTEGER NOT NULL,
                        `welcomeBonusAmount` INTEGER NOT NULL,
                        `totalTapsUsed` INTEGER NOT NULL,
                        `subscriptionTier` TEXT NOT NULL,
                        `subscriptionStatus` TEXT NOT NULL,
                        `subscriptionExpiresAtMs` INTEGER,
                        `createdAtMs` INTEGER NOT NULL,
                        `lastActiveAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallet_ledger` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `balanceBefore` INTEGER NOT NULL,
                        `balanceAfter` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_wallet_ledger_idempotencyKey` ON `wallet_ledger` (`idempotencyKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_wallet_ledger_createdAtMs` ON `wallet_ledger` (`createdAtMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscription_requests` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `planLabel` TEXT NOT NULL,
                        `requestedPriceEgp` INTEGER NOT NULL,
                        `requestedDurationDays` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `adminNote` TEXT,
                        `createdAtMs` INTEGER NOT NULL,
                        `reviewedAtMs` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_subscription_requests_createdAtMs` ON `subscription_requests` (`createdAtMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_app_config` (
                        `id` INTEGER NOT NULL,
                        `welcomeFreeTaps` INTEGER NOT NULL,
                        `monthlyPriceEgp` INTEGER NOT NULL,
                        `monthlyDurationDays` INTEGER NOT NULL,
                        `whatsappNumber` TEXT NOT NULL,
                        `whatsappMessageTemplate` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `admin_audit_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `action` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): MindTapDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MindTapDatabase::class.java,
                    "mindtap_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
