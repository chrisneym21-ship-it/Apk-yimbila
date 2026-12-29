package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LivreEntity::class,
        CategorieEntity::class,
        ContenuEntity::class,
        ListeCulteEntity::class,
        ListeCulteItemEntity::class,
        AnnonceEntity::class,
        SyncStateEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class HymnalDatabase : RoomDatabase() {
    abstract fun livreDao(): LivreDao
    abstract fun categorieDao(): CategorieDao
    abstract fun contenuDao(): ContenuDao
    abstract fun listeCulteDao(): ListeCulteDao
    abstract fun annonceDao(): AnnonceDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        @Volatile
        private var instance: HymnalDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livres ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE livres ADD COLUMN preambule TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE livres ADD COLUMN mentionFinale TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE livres ADD COLUMN editionDate TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE contenus ADD COLUMN kind TEXT NOT NULL DEFAULT 'cantique'")
                db.execSQL("ALTER TABLE contenus ADD COLUMN label TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE contenus ADD COLUMN hierarchie TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE contenus ADD COLUMN chapitre TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE contenus ADD COLUMN section TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE contenus ADD COLUMN noteOrigine TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contenus ADD COLUMN annotationsJson TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE livres ADD COLUMN estArchive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE categories ADD COLUMN estArchive INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE contenus ADD COLUMN estArchive INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS annonces (
                        id TEXT NOT NULL PRIMARY KEY,
                        titre TEXT NOT NULL,
                        texte TEXT NOT NULL,
                        imagePath TEXT,
                        changedAt TEXT NOT NULL,
                        estLue INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_state (
                        cle TEXT NOT NULL PRIMARY KEY,
                        valeur TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): HymnalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HymnalDatabase::class.java,
                    "yimbila_hymnal.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
