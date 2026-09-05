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
}