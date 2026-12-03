package groups

import actions.Action
import actions.ActionStates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

/**
 * Класс параллельной группы. Выполняется параллельно.
 *
 * Останавливается на первой ошибке: если любое действие перешло в [ActionStates.ERROR] (во время
 * выполнения или по завершении) или выбросило исключение, остальные действия отменяются,
 * а группа переходит в [ActionStates.ERROR]. Исключение пробрасывается дальше.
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

    @Volatile
    override var actionState: ActionStates = ActionStates.IDLE
    @Volatile
    var isRunning = false
    override suspend fun execute() = coroutineScope {
        isRunning = true
        val currentActions = CopyOnWriteArrayList<Action>()
        actionState = ActionStates.RUNNING
        val hasError = AtomicBoolean(false)
        val actionJob = launch {
            val actionScope = this
            try {
                // Dispatchers.IO, т.к. действия могут блокировать поток (sleep, чтение железа)
                actions.map { action ->
                    // сбрасываем состояние, оставшееся с прошлого запуска, чтобы не принять его за ошибку
                    action.actionState = ActionStates.RUNNING
                    currentActions.add(action)
                    launch(Dispatchers.IO) {
                        try {
                            action.execute()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // исключение само отменит остальные действия группы
                            action.actionState = ActionStates.ERROR
                            hasError.set(true)
                            actionState = ActionStates.ERROR
                            throw e
                        } finally {
                            telemetryMap.putAll(action.telemetryMap)
                            currentActions.remove(action)
                        }
                        if (action.actionState == ActionStates.ERROR) {
                            hasError.set(true)
                            actionScope.cancel()
                        } else{
                            action.actionState = ActionStates.FINISHED
                        }
                    }
                }.joinAll()
            } finally {
                isRunning = false
            }
        }
        val stateRefresherJob = launch {
            while (isRunning) {
                if (currentActions.any { it.actionState == ActionStates.ERROR }) {
                    // ошибка во время выполнения: отменяем все действия группы
                    hasError.set(true)
                    actionState = ActionStates.ERROR
                    actionJob.cancel()
                }
                delay(10.milliseconds)
            }
        }
        joinAll(actionJob, stateRefresherJob)
        actionState = if (hasError.get()) ActionStates.ERROR else ActionStates.FINISHED
    }

    override fun telemetryUpdater() {
        if (isRunning) {
            for (action in actions) {
                action.telemetryUpdater()
                telemetryMap.putAll(action.telemetryMap)
            }
        }
    }
}