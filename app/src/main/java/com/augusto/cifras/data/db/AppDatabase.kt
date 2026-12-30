package com.augusto.cifras.data.db

import com.augusto.cifras.data.dao.ScoreDao
import com.augusto.cifras.data.entity.ScoreEntity
import com.augusto.cifras.data.entity.FolderEntity
import com.augusto.cifras.data.entity.FolderScoreEntity
import com.augusto.cifras.data.entity.FolderSongEntity
import com.augusto.cifras.data.dao.FolderDao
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
    entities = [SongEntity::class, SetlistEntity::class, SetlistSongEntity::class, ScoreEntity::class, FolderEntity::class,
        FolderSongEntity::class, FolderScoreEntity::class,
        com.augusto.cifras.data.entity.SongHistoryEntity::class, com.augusto.cifras.data.entity.LibraryGroupEntity::class,
        com.augusto.cifras.data.entity.RehearsalEntity::class, com.augusto.cifras.data.entity.TrashEntity::class],
    version = 15,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun setlistDao(): SetlistDao
    abstract fun scoreDao(): ScoreDao
    abstract fun folderDao(): FolderDao
    abstract fun historyDao(): com.augusto.cifras.data.dao.HistoryDao
    abstract fun groupDao(): com.augusto.cifras.data.dao.LibraryGroupDao
    abstract fun rehearsalDao(): com.augusto.cifras.data.dao.RehearsalDao
    abstract fun trashDao(): com.augusto.cifras.data.dao.TrashDao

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

        /** Anotações, desenho, BPM, duração, capotraste para tocar e "aberta por último". */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `ink` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `bpm` INTEGER")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `duration_seconds` INTEGER")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `play_capo` INTEGER")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `last_opened_at` INTEGER")
            }
        }

        /**
         * Partituras em PDF e repertórios com cifras e partituras. A tabela de itens do
         * repertório é refeita (o SQLite não muda colunas existentes), copiando tudo.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scores` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`artist` TEXT NOT NULL, `file_name` TEXT NOT NULL, `page_count` INTEGER NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `last_opened_at` INTEGER, " +
                        "`ink` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `setlist_songs_new` (`entry_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`setlist_id` TEXT NOT NULL, `song_id` TEXT, `score_id` TEXT, `position` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`setlist_id`) REFERENCES `setlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`score_id`) REFERENCES `scores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "INSERT INTO `setlist_songs_new` (`entry_id`, `setlist_id`, `song_id`, `score_id`, `position`) " +
                        "SELECT `entry_id`, `setlist_id`, `song_id`, NULL, `position` FROM `setlist_songs`"
                )
                db.execSQL("DROP TABLE `setlist_songs`")
                db.execSQL("ALTER TABLE `setlist_songs_new` RENAME TO `setlist_songs`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_setlist_songs_setlist_id` ON `setlist_songs` (`setlist_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_setlist_songs_song_id` ON `setlist_songs` (`song_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_setlist_songs_score_id` ON `setlist_songs` (`score_id`)")
            }
        }

        /** Versão 5: pastas e subpastas para cifras e partituras. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folders` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`parent_id` TEXT, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `folder_id` TEXT")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `folder_id` TEXT")
            }
        }

        /**
         * Versão 6: as pastas passam a agrupar, sem tirar da biblioteca. Uma cifra ou partitura
         * pode estar em várias pastas. O que já estava numa pasta continua nela. As pastas
         * ganham cor.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folder_songs` (`folder_id` TEXT NOT NULL, `song_id` TEXT NOT NULL, " +
                        "PRIMARY KEY(`folder_id`, `song_id`), " +
                        "FOREIGN KEY(`folder_id`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_folder_songs_song_id` ON `folder_songs` (`song_id`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folder_scores` (`folder_id` TEXT NOT NULL, `score_id` TEXT NOT NULL, " +
                        "PRIMARY KEY(`folder_id`, `score_id`), " +
                        "FOREIGN KEY(`folder_id`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                        "FOREIGN KEY(`score_id`) REFERENCES `scores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_folder_scores_score_id` ON `folder_scores` (`score_id`)")
                db.execSQL(
                    "INSERT OR IGNORE INTO `folder_songs` (`folder_id`, `song_id`) SELECT `folder_id`, `id` FROM `songs` " +
                        "WHERE `folder_id` IN (SELECT `id` FROM `folders`)"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `folder_scores` (`folder_id`, `score_id`) SELECT `folder_id`, `id` FROM `scores` " +
                        "WHERE `folder_id` IN (SELECT `id` FROM `folders`)"
                )
                db.execSQL("ALTER TABLE `folders` ADD COLUMN `color` INTEGER")
                db.execSQL("UPDATE `songs` SET `folder_id` = NULL")
                db.execSQL("UPDATE `scores` SET `folder_id` = NULL")
            }
        }

        /** Versão 7: tom e capo por repertório; última página e corte de margens das partituras. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `transpose_steps` INTEGER")
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `play_capo` INTEGER")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `last_page` INTEGER")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `crop_margins` INTEGER NOT NULL DEFAULT 0")
                // Separadores e notas no repertório.
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `label` TEXT")
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `note` TEXT")
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `color` INTEGER")
                // Link para ouvir, vezes tocada e versões.
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `listen_url` TEXT")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `play_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `last_played_at` INTEGER")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `version_group` TEXT")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `version_name` TEXT")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `play_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `last_played_at` INTEGER")
                // Ordem das pastas escolhida à mão.
                db.execSQL("ALTER TABLE `folders` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Partituras favoritas, para o filtro igual ao das cifras. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `is_favorite` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Partes recolhidas de cada música num repertório. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `setlist_songs` ADD COLUMN `collapsed` TEXT")
            }
        }

        /** Data do evento de cada repertório. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `setlists` ADD COLUMN `event_date` INTEGER")
            }
        }

        /**
         * Versão 11: acordes de cada música (filtro), partitura e áudio ligados à cifra,
         * separadores da tela inicial e histórico de edições.
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `chord_text` TEXT")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `score_id` TEXT")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `audio_uri` TEXT")
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `group_id` TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`song_id` TEXT NOT NULL, `saved_at` INTEGER NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, " +
                        "`original_key` TEXT, `content` TEXT NOT NULL, " +
                        "FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_history_song_id` ON `song_history` (`song_id`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `library_groups` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL DEFAULT 0, `collapsed` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))"
                )
            }
        }

        /** Versão 12: separadores também nas partituras. */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `group_id` TEXT")
            }
        }

        /** Versão 13: ensaios no calendário (de um repertório ou avulsos). */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `rehearsals` (`id` TEXT NOT NULL, `day` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, `setlist_id` TEXT, PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`setlist_id`) REFERENCES `setlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rehearsals_setlist_id` ON `rehearsals` (`setlist_id`)")
            }
        }

        /** Versão 14: lixeira de 30 dias e ordem das páginas das partituras. */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `page_order` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `trash` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`kind` TEXT NOT NULL, `title` TEXT NOT NULL, `deleted_at` INTEGER NOT NULL, " +
                        "`file_name` TEXT, `content` TEXT NOT NULL)"
                )
            }
        }

        /** Versão 15: situação de estudo das músicas e marcadores das partituras. */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `songs` ADD COLUMN `study_status` TEXT")
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `markers` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
                .build()
    }
}
