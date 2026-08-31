package com.churchsoundai.app

import android.app.Application
import android.content.Context
import com.churchsoundai.app.data.EquipmentRepositoryImpl
import com.churchsoundai.app.data.AndroidEquipmentImagePermissionManager
import com.churchsoundai.app.data.local.ChurchSoundDatabase
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.audio.ChurchAudioEngine
import com.churchsoundai.app.runtime.ChurchSoundRuntimeRepository

class ChurchSoundApplication : Application() {
    val container: AppContainer by lazy { AppContainer(applicationContext) }
}

class AppContainer(context: Context) {
    private val database = ChurchSoundDatabase.getInstance(context)
    val equipmentRepository: EquipmentRepository = EquipmentRepositoryImpl(
        database.equipmentDao(),
        imagePermissionManager = AndroidEquipmentImagePermissionManager(context),
    )
    val runtimeRepository = ChurchSoundRuntimeRepository(context)
    val audioEngine = ChurchAudioEngine(context)
}
