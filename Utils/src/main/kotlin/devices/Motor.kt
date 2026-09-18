package devices

import buses.EventBus
import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareMap
import events.Event
import events.EventStates
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import сoefficients.FeedForwardCoefficients
import сoefficients.PIDCoefficients
import сontrollers.PIDController
import kotlin.time.Duration.Companion.milliseconds


class Motor {
    constructor(motorName: String, hw: HardwareMap){
        name = motorName
        motor = hw.get(DcMotorEx::class.java, motorName)
    }
    constructor(motorName: String, hw: HardwareMap, tickEncoderRes: Int){
        this.ticksEncoderRes = tickEncoderRes
        name = motorName
        motor = hw.get(DcMotorEx::class.java, motorName)
    }
    constructor(motor: DcMotorEx, tickEncoderRes: Int){
        this.ticksEncoderRes = tickEncoderRes
        this.motor = motor
        name = motor.deviceName
    }
    constructor(motor: DcMotorEx){
        this.motor = motor
        name = motor.deviceName
    }
    val integralsumLimit = 1000.0
    val filter = 0.0
    val coefs = PIDCoefficients(.0,0.0,0.0)

    val coefsFeedForward = FeedForwardCoefficients(0.0,0.0,0.0)
    val motor: DcMotorEx
    val name: String
    var ticksEncoderRes: Int? = null
    fun setPower(power: Double){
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
                    get() = EventStates.IDLE
                override val additionalInfo: String
                    get() = "$name motor"
                override val duration: Int
                    get() = 0
            })
        }
    }


    fun setTimedPower(power: Double, time: Int) = runBlocking {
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
                    get() = time
            })
            delay(time.milliseconds)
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

    fun setPIDVelocityPower(){
        val pidController = PIDController(coefs, integralsumLimit,filter)
    }

    fun getMotorSpeed(tickEncoderRes: Int): Double {
        this.ticksEncoderRes = tickEncoderRes
        return motor.velocity / 60 * tickEncoderRes
    }
}