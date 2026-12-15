package com.yandex.div.compose.network

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create

/**
 * Reports whether the system network path is usable: first the path present when the collection
 * starts, then every path update. Each collection owns one `nw_path_monitor`, cancelled together
 * with the collection. Completes without values when the monitor cannot be created.
 *
 * Only `nw_path_status_satisfied` counts as available. A `satisfiable` path still has to be
 * activated by a connection attempt, and reporting it as available would hide the later
 * transition to `satisfied`.
 */
internal fun networkPathAvailability(): Flow<Boolean> = callbackFlow {
    val monitor = nw_path_monitor_create()
    if (monitor == null) {
        close()
        return@callbackFlow
    }
    nw_path_monitor_set_update_handler(monitor) { path ->
        trySend(nw_path_get_status(path) == nw_path_status_satisfied)
    }
    // A serial queue keeps path updates in the order the system reported them.
    nw_path_monitor_set_queue(monitor, dispatch_queue_create(QUEUE_LABEL, null))
    nw_path_monitor_start(monitor)
    awaitClose { nw_path_monitor_cancel(monitor) }
}.buffer(Channel.UNLIMITED)

private const val QUEUE_LABEL = "com.yandex.div.compose.network.path-monitor"
