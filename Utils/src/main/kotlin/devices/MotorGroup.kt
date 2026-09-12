package devices

import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareMap

class MotorGroup {
    val motors: MutableList<Motor> = mutableListOf()
    constructor(vararg motor: Motor){
        motors.addAll(motor)
    }
    constructor(motors: List<Motor>) {
        this.motors.addAll(motors)
    }
    constructor(hw: HardwareMap, vararg names: String){
        for (name in names){
            motors.add(Motor(name, hw))
        }
    }
    constructor(vararg motor: DcMotorEx){
        for (motor in motor){
            motors.add(Motor(motor))
        }
    }

    fun setPower(power: Double){
        for (motor in motors){
            motor.setPower(power)
        }
    }
    fun setTimedPower(power:Double, time:Int){
        for (motor in motors){
            motor.setTimedPower(power,time)
        }
    }
    fun getMotorSpeed(): List<Double>{
        val listOfSpeeds = mutableListOf<Double>()
        for (motor in motors){
            listOfSpeeds.add(motor.getMotorSpeed(motor.ticksEncoderRes!!))
        }
        return listOfSpeeds
    }
}