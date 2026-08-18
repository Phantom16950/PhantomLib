package groups

import actions.Action
import actions.ActionStates
import java.util.concurrent.CopyOnWriteArrayList

interface Group: Action {
    val actions: CopyOnWriteArrayList<Action>
}