package com.augusto.cifras.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.augusto.cifras.data.dao.SongDao
import com.augusto.cifras.data.entity.SongEntity

@Database(
    entities = [SongEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao

    companion object {
        private const val NAME = "cifras.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                // Migrações explícitas serão adicionadas a cada mudança de versão do banco,
                // para nunca apagar a biblioteca do usuário.
                .build()
    }
}
