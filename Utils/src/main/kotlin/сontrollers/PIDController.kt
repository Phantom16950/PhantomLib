// Ошибка. В обоих методах P зависит от задания, поэтому при достигнутой ненулевой скорости пропорциональная составляющая остаётся ненулевой.
// Ошибка. dT измеряет время между соседними строками одного вызова. Обычно оно равно нулю, и интеграл не накапливается. При достижении отрицательного предела сумма меняет знак.
// Ошибка. D вычисляется по среднему взвешенному двух ошибок. При постоянной ненулевой ошибке производная должна быть нулевой.

package сontrollers


import сoefficients.PIDCoefficients
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.time.TimeSource

class PIDController {
    var coefs: PIDCoefficients
    var sum: Double = 0.0
    var sumLimit: Double = 1000.0
    var filt: Double
    var targetVelocity = 0.0
    var targetPose = 0.0
    var motorVelocity = 0.0
    var currentPose = 0.0
    var tolerance = 250
    var stopCalculating = false

    constructor(coefficients: PIDCoefficients, integralSumLimit: Double, filter: Double) {
        coefs = coefficients
        this.sumLimit = integralSumLimit
        this.filt = filter
    }

    private var P = 0.0
    private var derivative = 0.0
    private var I = 0.0
    private var D = 0.0
    private var res = 0.0
    private var previousError = 0.0
    private var previousTime = TimeSource.Monotonic.markNow()
    private var previousDerivative = 0.0
    private var firstRun = true
    fun calculateVelocityPID(): Double {
        if (!stopCalculating){

            val error = targetVelocity - motorVelocity
            val time = TimeSource.Monotonic.markNow()
            if (firstRun){
                previousError = error
                firstRun = false
            }
            val dt =  time - previousTime
            P = coefs.kP * error
            sum += error * (dt.inWholeNanoseconds / 10.0.pow(9.0))
            if (abs(sum) > sumLimit) {
                sum = sumLimit * sign(sum)
            }
            I = sum * coefs.kI
            derivative = filt * previousDerivative + (1 - filt) * ((error - previousError) / (dt.inWholeNanoseconds / 10.0.pow(9.0)))
            D = coefs.kD * derivative
            previousError = error
            previousTime = time
            previousDerivative = derivative
            res = P+I+D
            if (abs(res) >= 1){
                res = sign(res) * 1
            }
            return res
        }
        return 0.0
    }

}