package com.camertrack.location_engine_poc.data.local

import android.content.Context
import androidx.room.Room

/**
 * Singleton provisoire pour fournir l'instance de la base de données Room.
 * 
 * TODO: Ce provider devra être remplacé par un conteneur d'injection de dépendances (comme Hilt)
 * lors d'un prochain sprint pour respecter l'architecture cible de manière plus robuste.
 */
object DatabaseProvider {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "location_engine_db"
            )
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .build()
            INSTANCE = instance
            instance
        }
    }
}
