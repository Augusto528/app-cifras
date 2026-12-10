package com.augusto.cifras.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.augusto.cifras.data.dao.SetlistDao
import com.augusto.cifras.data.dao.SongDao
import com.augusto.cifras.data.entity.SetlistEntity
import com.augusto.cifras.data.entity.SetlistSongEntity
import com.augusto.cifras.data.entity.SongEntity

/**
 * Banco local. Cada mudança de versão tem uma migração explícita, para nunca apagar a
 * biblioteca. Os esquemas de cada versão ficam em app/schemas.
 */
@Database(
    entities = [SongEntity::class, SetlistEntity::class, SetlistSongEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun setlistDao(): SetlistDao

    companion object {
        private const val NAME = "cifras.db"

        /** Versão 2: repertórios e texto de pesquisa (preenchido ao abrir o app). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `search_text` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `setlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `setlist_songs` (`entry_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`setlist_id` TEXT NOT NULL, `song_id` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`setlist_id`) REFERENCES `setlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_setlist_songs_setlist_id` ON `setlist_songs` (`setlist_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_setlist_songs_song_id` ON `setlist_songs` (`song_id`)")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
