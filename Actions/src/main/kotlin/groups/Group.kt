package groups

import actions.Action
import actions.ActionStates
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Интерфейс групп. Наследуется от действий.
 * @see Action
 */
interface Group: Action {
    /**
     * Список для хранения групп. Лучше не использовать для записи много раз. Потокобезопасен.
     * @see Action
     */
    val actions: CopyOnWriteArrayList<Action>
}