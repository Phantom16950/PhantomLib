package devices

import buses.EventBus
import com.qualcomm.robotcore.hardware.DcMotorEx
import events.Event
import events.EventStates
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds


class Motor(val motor: DcMotorEx, motorName: String) {
    val name = motorName
    suspend fun setTimedPower(power: Double, timer: Int){
        if (power.equals(0.0)){
            motor.power = power
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.STOPPED
                override val additionalInfo: String
                    get() = name
                override val duration: Int
                    get() = 0
            })
        }
        else {
            motor.power = power
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.RUNNING
                override val additionalInfo: String
                    get() = name
                override val duration: Int
                    get() = timer
            })
            delay(timer.milliseconds)
            motor.power = 0.0
            EventBus.obj.createNewEvent(object : Event {
                override val state: EventStates
                    get() = EventStates.STOPPED
                override val additionalInfo: String
                    get() = name
                override val duration: Int
                    get() = 0
            })
        }
    }

    fun getMotorSpeed(tickEncoderRes: Int): Double{
        return motor.velocity / 60 * tickEncoderRes
    }
}