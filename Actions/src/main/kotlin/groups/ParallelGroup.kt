package groups

import actions.Action
import actions.ActionStates
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

/**
 * Класс параллельной группы. Выполняется параллельно
 */
class ParallelGroup : Group {
    /**
     * Класс параллельной группы. Выполняется параллельно
     * @param action действия или группы которые будут выполнены
     */
    constructor(vararg action: Action) {
        actions.addAll(action)
    }

    override val actions: CopyOnWriteArrayList<Action> = CopyOnWriteArrayList()

    override val telemetryMap: ConcurrentHashMap<String, Any> = ConcurrentHashMap()

    override var actionState: ActionStates = ActionStates.IDLE

    override suspend fun execute() = coroutineScope {
        val isRunning = true
        val currentActions: MutableList<Action> = mutableListOf()
        val threads: MutableList<Thread> = mutableListOf()
        val actionJob = launch {
            for (action in actions) {
                threads.add(
                    thread {
                        runBlocking {
                            currentActions.add(action)
                            delay(10.milliseconds)
                            action.execute()
                            delay(10.milliseconds)
                            currentActions.remove(action)
                        }
                    })
            }
            threads.forEach { thread -> thread.start() }
            threads.forEach { thread -> thread.join() }
        }
        val stateRefresherJob = launch {
            while (isRunning) {
                for (action in currentActions) {
                    actionState = currentActions.last().actionState
                    delay(10.milliseconds)
                }
            }
        }
        val telemetryUpdaterJob = launch {
            while (isRunning) {
                for (action in currentActions) {
                    telemetryMap.putAll(action.telemetryMap)
                }
                delay(10.milliseconds)
            }
        }
    }

    override fun telemetryUpdater() {
    }
}