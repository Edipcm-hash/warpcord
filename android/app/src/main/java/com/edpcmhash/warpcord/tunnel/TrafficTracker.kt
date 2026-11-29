package com.edpcmhash.warpcord.tunnel

import libbox.ConnectionEvents
import libbox.Libbox

/**
 * Sums the counters of every connection libbox knows about. `applyEvents` keeps
 * closed connections in the set, so the totals only grow.
 */
class TrafficTracker {

    private val connections = Libbox.newConnections()
    private val events = ConnectionEvents()

    var uplink: Long = 0L
        private set
    var downlink: Long = 0L
        private set

    fun poll() {
        connections.applyEvents(events)
        connections.filterState(Libbox.ConnectionStateAll.toInt())
        var up = 0L
        var down = 0L
        val iterator = connections.iterator()
        while (iterator.hasNext()) {
            val connection = iterator.next()
            up += connection.uplinkTotal
            down += connection.downlinkTotal
        }
        uplink = up
        downlink = down
    }

}
