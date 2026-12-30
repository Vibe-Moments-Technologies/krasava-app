@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.jetbrains.kmpapp.data.network

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.Network.*
import platform.darwin.dispatch_get_main_queue

internal actual fun networkAvailable(): Flow<ScheduleNetwork> = callbackFlow {
    val monitor = nw_path_monitor_create()
    nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
    nw_path_monitor_set_update_handler(monitor) { path ->
        trySend(ScheduleNetwork(nw_path_get_status(path) == nw_path_status_satisfied, detectVpnActive()))
    }
    nw_path_monitor_start(monitor)
    awaitClose { nw_path_monitor_cancel(monitor) }
}
