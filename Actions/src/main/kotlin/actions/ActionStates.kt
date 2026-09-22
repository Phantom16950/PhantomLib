package actions

/**
 * Состояние действия
 * @see Action
 * @see buses.ActionBus
 * @see RUNNING
 * @see FINISHED
 * @see ERROR
 * @see IDLE
 */
enum class ActionStates {
    RUNNING,
    FINISHED,
    ERROR,
    IDLE
}