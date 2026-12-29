package com.jetbrains.kmpapp.data.network

import kotlinx.coroutines.flow.Flow

/** Only a trigger to recheck the cache. An available path does not guarantee a working server. */
internal expect fun networkAvailable(): Flow<Boolean>
