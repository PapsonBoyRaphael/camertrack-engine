package com.camertrack.location_engine_poc.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.camertrack.location_engine_poc.data.local.dao.EventDao
import com.camertrack.location_engine_poc.data.local.dao.LocationDao
import com.camertrack.location_engine_poc.data.local.dao.SessionDao
import com.camertrack.location_engine_poc.data.local.dao.SosDao
import com.camertrack.location_engine_poc.data.local.entity.EventEntity
import com.camertrack.location_engine_poc.data.local.entity.LocationEntity
import com.camertrack.location_engine_poc.data.local.entity.SosEntity
import com.camertrack.location_engine_poc.data.local.entity.TrackingSessionEntity

@Database(entities = [LocationEntity::class, EventEntity::class, TrackingSessionEntity::class, SosEntity::class], version = 4, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun eventDao(): EventDao
    abstract fun sessionDao(): SessionDao
    abstract fun sosDao(): SosDao

    companion object {
        /**
         * Migration 1 → 2 : Ajout des colonnes de suivi des tentatives de synchronisation.
         * Sprint 5 — Moteur de synchronisation Offline-First.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE locations ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE locations ADD COLUMN lastRetryAt INTEGER")
            }
        }

        /**
         * Migration 2 → 3 : Ajout de firstRetryAt pour le monitoring de l'ancienneté des blocages.
         * Sprint 5 (complément) — Moteur de synchronisation Offline-First.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE locations ADD COLUMN firstRetryAt INTEGER")
            }
        }

        /**
         * Migration 3 → 4 : Ajout de la table sos_alerts.
         * Sprint 6 — SOS Engine.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sos_alerts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `accuracy` REAL,
                        `severity` TEXT NOT NULL,
                        `syncState` TEXT NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `lastRetryAt` INTEGER,
                        `firstRetryAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }
    }
}
