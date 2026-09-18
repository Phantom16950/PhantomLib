package events

/**
 * Интерфейс ивента
 * @see EventStates
 * @see buses.EventBus
 * @see EventException
 */
interface Event {
    val state: EventStates
    val additionalInfo: String
    val duration: Int
}