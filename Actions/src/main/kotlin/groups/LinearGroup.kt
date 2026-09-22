package groups

import actions.Action
import actions.ActionStates
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds

/**
 * Класс линейной группы. Выполняется последовательно
 */
class LinearGroup: Group {
    /**
     * Класс линейной группы. Выполняется последовательно
     * @param action действия или группы которые будут выполнены
     */
    constructor(vararg action: Action){
        actions.addAll(action)
    }
    override val actions: CopyOnWriteArrayList<Action> = CopyOnWriteArrayList()
    override val telemetryMap: ConcurrentHashMap<String, Any> = ConcurrentHashMap()
    override var actionState: ActionStates = ActionStates.IDLE

    override suspend fun execute() = coroutineScope {
        var isRunning = false
        var currentAction: Action? = null
        val actionJob = launch {
            isRunning = true
            actions.forEach {
                currentAction = it
                delay(10.milliseconds)

                currentAction.execute()
            }
            isRunning = false
        }
        val stateRefresherJob = launch {
            while (isRunning) {
                if (currentAction != null) {
                    actionState = currentAction.actionState
                }
                delay(10.milliseconds)
            }
        }
        val telemetryUpdaterJob = launch {
            while (isRunning) {
                currentAction?.let { telemetryMap.putAll(it.telemetryMap) }
                delay(10.milliseconds)
            }
        }
        joinAll(actionJob, stateRefresherJob, telemetryUpdaterJob)
        actionState = ActionStates.FINISHED
    }

    override fun telemetryUpdater() {

    }
}