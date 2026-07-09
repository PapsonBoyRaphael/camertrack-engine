package com.camertrack.location_engine_poc.bridge

import com.camertrack.location_engine_poc.engine.LocationEngineState
import io.flutter.plugin.common.EventChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LocationEngineEventHandler : EventChannel.StreamHandler {

    private var eventJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
        eventJob = scope.launch {
            LocationEngineState.events.collect { envelope ->
                // Le moteur reste 100% Kotlin, seul le Bridge convertit en Map
                events?.success(EngineMappers.toMap(envelope))
            }
        }
    }

    override fun onCancel(arguments: Any?) {
        eventJob?.cancel()
        eventJob = null
    }
}
