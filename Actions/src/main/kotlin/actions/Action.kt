package actions

import java.util.concurrent.ConcurrentHashMap

interface Action {
    val telemetryMap: ConcurrentHashMap<String, Any>
    var actionState: ActionStates
    suspend fun start()
    fun telemetryUpdater()
}