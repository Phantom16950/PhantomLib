package actions

import java.util.concurrent.ConcurrentHashMap

/**
 * Интерфейс для действий, котороые можно запускать в шине
 * @see buses.ActionBus
 * @see ActionStates
 */
interface Action {
    val telemetryMap: ConcurrentHashMap<String, Any>
    var actionState: ActionStates
    suspend fun start()
    fun telemetryUpdater()
}