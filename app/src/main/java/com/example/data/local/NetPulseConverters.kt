package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.CheckMethod
import com.example.data.model.IncidentEventType
import com.example.data.model.ServerStatus

class NetPulseConverters {
    @TypeConverter
    fun fromCheckMethod(value: CheckMethod): String = value.name

    @TypeConverter
    fun toCheckMethod(value: String): CheckMethod =
        CheckMethod.entries.firstOrNull { it.name == value } ?: CheckMethod.HTTP_GET

    @TypeConverter
    fun fromServerStatus(value: ServerStatus): String = value.name

    @TypeConverter
    fun toServerStatus(value: String): ServerStatus =
        ServerStatus.entries.firstOrNull { it.name == value } ?: ServerStatus.PENDING

    @TypeConverter
    fun fromIncidentEventType(value: IncidentEventType): String = value.name

    @TypeConverter
    fun toIncidentEventType(value: String): IncidentEventType =
        IncidentEventType.entries.firstOrNull { it.name == value } ?: IncidentEventType.DOWN
}
