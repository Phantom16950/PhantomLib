package events

/**
 * Базовый класс ивента. Ивенты равны, если совпадают [state], [additionalInfo] и [duration]
 * @see EventStates
 * @see buses.EventBus
 */
abstract class Event {
    /**
     * Состояние ивента
     */
    abstract val state: EventStates

    /**
     * Информация об ивенте
     */
    abstract val additionalInfo: String

    /**
     * Время длительности ивента в мс
     */
    abstract val duration: Int

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Event) return false

        if (duration != other.duration) return false
        if (state != other.state) return false
        if (additionalInfo != other.additionalInfo) return false

        return true
    }

    override fun hashCode(): Int {
        var result = duration
        result = 31 * result + state.hashCode()
        result = 31 * result + additionalInfo.hashCode()
        return result
    }
}