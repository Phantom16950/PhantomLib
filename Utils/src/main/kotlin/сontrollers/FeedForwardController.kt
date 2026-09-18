package сontrollers

import devices.Motor
import сoefficients.FeedForwardCoefficients

class FeedForwardController {
    var coefficients: FeedForwardCoefficients

    constructor(coefficients: FeedForwardCoefficients){
        this.coefficients = coefficients
    }

    var referenceVelocity = 0.0
    var referenceAcceleration = 0.0;
    var referenceAngle = 0.0;

    fun calculate(): Double = (referenceVelocity * coefficients.kV + referenceAcceleration * coefficients.kA
            + referenceAngle * coefficients.kG)

}