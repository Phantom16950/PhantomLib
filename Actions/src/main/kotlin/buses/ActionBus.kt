package buses

import actions.ActionStates
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import groups.Group
import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.milliseconds

class ActionBus {
    constructor(opMode: LinearOpMode) {
        this.opMode = opMode
    }

    private val opMode: LinearOpMode
    private lateinit var group: Group

    var isStopped = false
    var isTelemetryStopped = false
    suspend fun runActions() = coroutineScope {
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