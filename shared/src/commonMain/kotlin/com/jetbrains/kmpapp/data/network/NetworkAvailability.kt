package com.jetbrains.kmpapp.data.network

import kotlinx.coroutines.flow.Flow

/** Only a trigger to recheck the cache. An available path does not guarantee a working server. */
internal data class ScheduleNetwork(
    val online: Boolean,
    val vpn: Boolean = false,
    val validated: Boolean = true,
    val route: Long = 0
)

internal expect fun networkAvailable(): Flow<ScheduleNetwork>
