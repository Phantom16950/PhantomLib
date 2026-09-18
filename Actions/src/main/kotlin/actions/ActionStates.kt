package actions

/**
 * Состояние действия
 * @see Action
 * @see buses.ActionBus
 */
enum class ActionStates {
    RUNNING,
    FINISHED,
    ERROR,
    IDLE
}