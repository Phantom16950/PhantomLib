package buses

import actions.ActionStates
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import com.qualcomm.robotcore.eventloop.opmode.OpMode
import groups.Group
import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.milliseconds

/**
 * Шина для выполнения действий.
 * @see actions.Action
 * @see ActionStates
 */
class ActionBus {
    companion object {
        fun addOpMode(opMode: LinearOpMode) {
            this.opMode = opMode
        }

        private var opMode: LinearOpMode? = null
        fun sleep(time:Long){
            opMode?.sleep(time)
        }
        fun createObj() {
            if (opMode != null) {
                obj = ActionBus(opMode!!)
            } else {
                throw NullPointerException("OpMode cannot be null")
            }
        }

        var obj: ActionBus? = null
    }

    constructor(opMode: LinearOpMode) {
        this.opMode = opMode
    }


    private val opMode: LinearOpMode
    private lateinit var group: Group
    fun setGroup(group: Group) {
        this.group = group
    }

    var isStopped = false
    var isTelemetryStopped = false
    fun runActions() = runBlocking {
        coroutineScope {
            val telemetryJob = launch {
                while (currentCoroutineContext().isActive and !isStopped and !isTelemetryStopped and opMode.opModeIsActive()) {
                    group.actions.forEach {
                        it.telemetryUpdater()
                        for ((name, data) in it.telemetryMap) {
                            opMode.telemetry.addData(name, data)
                            opMode.telemetry.update()
                            delay(50.milliseconds)
                        }
                    }
                }
            }
            val actionJob = launch {
                if (opMode.opModeIsActive()) {
                    group.start()
                }
                isStopped = true
            }
            val cancelJob = launch {
                if (isStopped) {
                    this.cancel()
                }
            }
            joinAll(actionJob, cancelJob, telemetryJob)
            group.actions.forEach {
                it.actionState = ActionStates.FINISHED
            }
        }
    }
}