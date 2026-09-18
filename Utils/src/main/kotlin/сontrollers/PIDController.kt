package сontrollers


import сoefficients.PIDCoefficients
import kotlin.math.abs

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
    fun calculateVelocity(): Double {
        val current = System.currentTimeMillis()
        P = targetVelocity * coefs.kP
        val error = targetVelocity - motorVelocity
        val dT = System.currentTimeMillis() - current
        sum += error * dT
        if (abs(sum) >= sumLimit) {
            sum = sumLimit
        }
        I = sum * coefs.kI

        derivative = filt * previousError + (1 - filt) * error
        D = derivative * coefs.kD

        res = P + I + D
        if (res > 1) {
            res = 1.0
        } else if (res < -1) {
            res = -1.0
        }

        previousError = error
        return res
    }

    fun calculatePositional(): Double {
        while (abs(currentPose - targetPose) > tolerance && !stopCalculating){
            val current = System.currentTimeMillis()
            P = targetPose * coefs.kP
            val error = targetPose - currentPose
            val dT = System.currentTimeMillis() - current
            sum += error * dT
            if (abs(sum) >= sumLimit) {
                sum = sumLimit
            }
            I = sum * coefs.kI
            derivative = filt * previousError + (1 - filt) * error
            D = derivative * coefs.kD

            res = P + I + D
            if (res > 1) {
                res = 1.0
            } else if (res < -1) {
                res = -1.0
            }

            previousError = error
            return res
        }
        return 0.0
    }

}