package groups

import actions.Action
import java.util.concurrent.CopyOnWriteArrayList

interface Group: Action {

    val actions: CopyOnWriteArrayList<Action>
}