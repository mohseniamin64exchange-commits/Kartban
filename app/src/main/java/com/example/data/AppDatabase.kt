package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [PersonEntity::class, BankCardEntity::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun kartYarDao(): KartYarDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN isDefault INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE persons ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN orderIndex INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN useCustomAppearance INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA secure_delete = ON")
                db.execSQL("UPDATE bank_cards SET cvv2 = '', expiryDate = ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: openProtectedDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun openProtectedDatabase(context: Context): AppDatabase {
            val password = DatabaseProtection.prepare(context)
            val database = Room.databaseBuilder(context, AppDatabase::class.java, DatabaseProtection.DATABASE_NAME)
                .openHelperFactory(SupportOpenHelperFactory(password))
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
            if (context.getDatabasePath(DatabaseProtection.LEGACY_NAME).exists()) {
                // Commit and validate the Room upgrade before removing the old plaintext files.
                try {
                    database.openHelper.writableDatabase.query("PRAGMA quick_check").use {
                        check(it.moveToFirst() && it.getString(0) == "ok")
                    }
                    check(context.deleteDatabase(DatabaseProtection.LEGACY_NAME))
                } catch (e: Exception) {
                    database.close()
                    throw e
                }
            }
            return database
        }
    }
}

