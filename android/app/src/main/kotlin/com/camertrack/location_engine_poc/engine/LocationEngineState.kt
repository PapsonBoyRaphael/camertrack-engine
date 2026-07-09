package com.camertrack.location_engine_poc.engine

import com.camertrack.location_engine_poc.engine.domain.EngineEnvelope
import com.camertrack.location_engine_poc.engine.domain.EngineStatus
import com.camertrack.location_engine_poc.sync.SyncStatistics
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

object LocationEngineState {
    private val _status = MutableStateFlow(EngineStatus.STOPPED)
    val status: StateFlow<EngineStatus> = _status.asStateFlow()

    // ExtraCapacity et BufferOverflow pour éviter de bloquer l'émetteur si le client est lent
    private val _events = MutableSharedFlow<EngineEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<EngineEnvelope> = _events.asSharedFlow()

    // Sprint 5 : Métriques de synchronisation en temps réel
    private val _syncStatistics = MutableStateFlow(SyncStatistics())
    val syncStatistics: StateFlow<SyncStatistics> = _syncStatistics.asStateFlow()

    fun updateStatus(newStatus: EngineStatus) {
        _status.value = newStatus
    }

    fun emitEvent(envelope: EngineEnvelope) {
        _events.tryEmit(envelope)
    }

    fun updateSyncStatistics(stats: SyncStatistics) {
        _syncStatistics.value = stats
    }
}
