package groups

import actions.Action
import actions.ActionStates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

/**
 * Класс линейной группы. Выполняется последовательно.
 *
 * Останавливается на первой ошибке: если действие перешло в [ActionStates.ERROR] (во время
 * выполнения или по завершении) или выбросило исключение, оставшиеся действия не запускаются,
 * а группа переходит в [ActionStates.ERROR]. Исключение пробрасывается дальше.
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
    @Volatile
    override var actionState: ActionStates = ActionStates.IDLE
    @Volatile
    var currentAction: Action? = null
    @Volatile
    var isRunning = false

    override suspend fun execute() = coroutineScope {
        isRunning = true
        actionState = ActionStates.RUNNING
        val hasError = AtomicBoolean(false)
        val actionJob = launch {
            try {
                for (action in actions) {
                    // сбрасываем состояние, оставшееся с прошлого запуска, чтобы не принять его за ошибку
                    action.actionState = ActionStates.RUNNING
                    currentAction = action
                    delay(10.milliseconds)
                    try {
                        action.execute()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        action.actionState = ActionStates.ERROR
                        hasError.set(true)
                        actionState = ActionStates.ERROR
                        throw e
                    } finally {
                        // последний снимок телеметрии после завершения действия
                        telemetryMap.putAll(action.telemetryMap)
                    }
                    if (action.actionState == ActionStates.ERROR) {
                        hasError.set(true)
                        break
                    }
                }
            } finally {
                isRunning = false
            }
        }
        val stateRefresherJob = launch {
            while (isRunning) {
                val action = currentAction
                if (action?.actionState == ActionStates.ERROR) {
                    // ошибка во время выполнения: прерываем текущее действие
                    hasError.set(true)
                    actionState = ActionStates.ERROR
                    actionJob.cancel()
                } else if (action != null) {
                    actionState = action.actionState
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
        actionState = if (hasError.get()) ActionStates.ERROR else ActionStates.FINISHED
        for (action in actions) {
            if (action.actionState == ActionStates.RUNNING) {
                action.actionState = ActionStates.FINISHED
            }
        }
    }

    override fun telemetryUpdater() {
        val action = currentAction
        if (isRunning && action != null) {
            action.telemetryUpdater()
            telemetryMap.putAll(action.telemetryMap)
        }
    }
}