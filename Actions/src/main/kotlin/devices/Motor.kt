package devices

import buses.EventBus
import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareMap
import events.Event
import events.EventStates
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.time.Duration.Companion.milliseconds


class Motor {
    constructor(motorName: String, hw: HardwareMap){
        name = motorName
        motor = hw.get(DcMotorEx::class.java, motorName)
    }
    constructor(motor: DcMotorEx){
        this.motor = motor
        name = motor.deviceName
    }
    val motor: DcMotorEx
    val name: String
    fun setTimedPower(power: Double, timer: Int) = runBlocking {
        if (power.equals(0.0)) {
            motor.power = power
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.STOPPED
                override val additionalInfo: String
                    get() = "$name motor"
                override val duration: Int
                    get() = 0
            })
        } else {
            motor.power = power
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.RUNNING
                override val additionalInfo: String
                    get() = "$name motor"
                override val duration: Int
                    get() = timer
            })
            delay(timer.milliseconds)
            motor.power = 0.0
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.STOPPED
                override val additionalInfo: String
                    get() = "$name motor"
                override val duration: Int
                    get() = 0
            })
        }
    }

    fun getMotorSpeed(tickEncoderRes: Int): Double {
        return motor.velocity / 60 * tickEncoderRes
    }
}