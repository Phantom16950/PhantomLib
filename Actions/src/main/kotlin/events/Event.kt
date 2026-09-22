package events

/**
 * Интерфейс ивента
 * @see EventStates
 * @see buses.EventBus
 * @see EventException
 */
interface Event {
    /**
     * Состояние ивента
     */
    val state: EventStates

    /**
     * Информация об ивенте
     */
    val additionalInfo: String

    /**
     * Время длительности ивента в мс
     */
    val duration: Int
}