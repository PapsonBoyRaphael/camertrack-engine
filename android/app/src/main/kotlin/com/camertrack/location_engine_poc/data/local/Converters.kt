package com.camertrack.location_engine_poc.data.local

import androidx.room.TypeConverter
import com.camertrack.location_engine_poc.data.local.entity.EventLevel
import com.camertrack.location_engine_poc.data.local.entity.SyncState
import com.camertrack.location_engine_poc.data.local.entity.SessionStatus

class Converters {
    @TypeConverter
    fun fromSyncState(value: SyncState): String = value.name

    @TypeConverter
    fun toSyncState(value: String): SyncState = try {
        SyncState.valueOf(value)
    } catch (e: Exception) {
        SyncState.FAILED
    }

    @TypeConverter
    fun fromEventLevel(value: EventLevel): String = value.name

    @TypeConverter
    fun toEventLevel(value: String): EventLevel = try {
        EventLevel.valueOf(value)
    } catch (e: Exception) {
        EventLevel.INFO
    }

    @TypeConverter
    fun fromSessionStatus(value: SessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(value: String): SessionStatus = try {
        SessionStatus.valueOf(value)
    } catch (e: Exception) {
        SessionStatus.CRASHED
    }
}
