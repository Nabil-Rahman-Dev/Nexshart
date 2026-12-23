package com.nabil.nexshart

import android.app.Application
import android.content.Context
import com.nabil.nexshart.core.database.NexShaRTDatabase
import com.nabil.nexshart.core.network.OfflineDiscoveryManager
import com.nabil.nexshart.core.security.SessionSecurityManager
import com.nabil.nexshart.data.repository.NexShaRTRepository
import com.nabil.nexshart.transfer.engine.NexShaRTTransferEngine

class AppContainer(context: Context) {
    val database: NexShaRTDatabase = NexShaRTDatabase.getInstance(context)
    val repository: NexShaRTRepository = NexShaRTRepository(database)
    val securityManager: SessionSecurityManager = SessionSecurityManager(context)
    val discoveryManager: OfflineDiscoveryManager = OfflineDiscoveryManager(context, securityManager)
    val transferEngine: NexShaRTTransferEngine = NexShaRTTransferEngine(context, repository, securityManager)
}

class NexShaRTApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
