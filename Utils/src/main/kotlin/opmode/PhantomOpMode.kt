package opmode

import buses.ActionBus
import buses.EventBus
import com.qualcomm.robotcore.eventloop.opmode.Autonomous
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import com.qualcomm.robotcore.eventloop.opmode.TeleOp
import com.qualcomm.robotcore.eventloop.opmode.Utility
import devices.mechanism.Mechanism
import devices.mechanism.MechanismIniter
import events.Event
import events.EventStates
import groups.Group
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.time.TimeSource

abstract class PhantomOpMode : LinearOpMode() {
    fun setCustomProperties() {
        val annotations = this::class.annotations
        when {
            annotations.any { it is TeleOp } -> opModeState = OpModeState.TELEOP
            annotations.any { it is Autonomous } -> opModeState = OpModeState.AUTONOMOUS
            annotations.any { it is Utility } -> opModeState = OpModeState.UTILITY
        }
    }

    private var opModeState = OpModeState.TELEOP
    private lateinit var group: Group
    private var mechanism = mutableListOf<Mechanism>()

    fun addMechanism(mechanism: Mechanism) {
        this.mechanism.add(mechanism)
    }

    fun setGroup(group: Group) {
        this.group = group
    }

    override fun runOpMode() {

        setCustomProperties()
        val mechInit = MechanismIniter(this.hardwareMap)
        for (mech in mechanism) {
            mechInit.addMechanism(mech)
        }
        mechInit.initMechanisms()
        ActionBus.addLinearOpMode(this)
        ActionBus.createObj()
        ActionBus.obj?.setGroup(group)
        EventBus.obj.isStopped = false
        ActionBus.obj?.isStopped = false
        runBlocking {
            coroutineScope {
                waitForStart()
                val opModeStart = TimeSource.Monotonic.markNow()
                if (opModeIsActive()) {
                    when (opModeState) {
                        OpModeState.AUTONOMOUS -> EventBus.obj.createNewEvent(object : Event() {
                            override val state: EventStates
                                get() = EventStates.RUNNING
                            override val additionalInfo: String
                                get() = "OpMode is running"
                            override val duration: Int
                                get() = 30_000

                        })

                        OpModeState.TELEOP -> EventBus.obj.createNewEvent(object : Event() {
                            override val state: EventStates
                                get() = EventStates.RUNNING
                            override val additionalInfo: String
                                get() = "OpMode is running"
                            override val duration: Int
                                get() = 90_000

                        })

                        OpModeState.UTILITY -> EventBus.obj.createNewEvent(object : Event() {
                            override val state: EventStates
                                get() = EventStates.IDLE
                            override val additionalInfo: String
                                get() = "OpMode is running"
                            override val duration: Int
                                get() = 0

                        })
                    }
                    val jobEventBus = launch { EventBus.obj.eventBusStart() }
                    val jobActionBus = launch {
                        ActionBus.obj?.runActions()
                        EventBus.obj.isStopped = true
                    }
                    joinAll(jobEventBus, jobActionBus)
                }
            }
        }
    }
}
