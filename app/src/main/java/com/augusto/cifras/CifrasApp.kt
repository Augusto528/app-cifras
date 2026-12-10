package com.augusto.cifras

import android.app.Application
import android.content.Context
import com.augusto.cifras.data.db.AppDatabase
import com.augusto.cifras.data.repository.RoomSongRepository
import com.augusto.cifras.domain.repository.SongRepository

class CifrasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Injeção de dependências manual: um único lugar cria e compartilha as dependências. */
class AppContainer(context: Context) {
    private val database: AppDatabase by lazy { AppDatabase.build(context) }

    val songRepository: SongRepository by lazy { RoomSongRepository(database.songDao()) }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as CifrasApp).container
