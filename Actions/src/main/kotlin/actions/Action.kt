package actions

import java.util.concurrent.ConcurrentHashMap

/**
 * Интерфейс для действий, котороые можно запускать в шине
 * @see buses.ActionBus
 * @see ActionStates
 */
interface Action {
    /**
     * Хранилище телеметрии. При использовании ActionBus и групп содержимое обновляется автоматически
     * @see buses.ActionBus
     * @see telemetryUpdater
     */
    val telemetryMap: ConcurrentHashMap<String, Any>

    /**
     * Состояние действия. При использовании ActionBus и групп автоматически в конце устанавливается FINISHED (если не было ERROR)
     */
    var actionState: ActionStates

    /**
     * Функция для выполнения действия
     */
    suspend fun execute()

    /**
     * Функция для обновления телеметрии. Здесь необходимо добавлять данные в telemetryMap
     * @see telemetryMap
     */
    fun telemetryUpdater()
}