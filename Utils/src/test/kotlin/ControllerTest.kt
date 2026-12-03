import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import сoefficients.FeedForwardCoefficients
import сoefficients.PIDCoefficients
import сontrollers.FeedForwardController
import сontrollers.PIDController
import kotlin.test.assertEquals

class ControllerTest {
    @ParameterizedTest
    @CsvSource("0,0,0,0", "2,0,0,4", "0,-2,0,-6", "0,0,0.5,2", "2,-2,0.5,0")
    fun feedForwardCombinesReferenceTerms(v: Double, a: Double, angle: Double, expected: Double) {
        val controller = FeedForwardController(FeedForwardCoefficients(2.0, 3.0, 4.0, 0.0))
        controller.referenceVelocity = v
        controller.referenceAcceleration = a
        controller.referenceAngle = angle
        assertEquals(expected, controller.calculate(), 1e-9)
    }

    private fun pid(p: Double = 0.0, i: Double = 0.0, d: Double = 0.0) =
        PIDController(PIDCoefficients(p, i, d), 0.5, 0.0)

    @ParameterizedTest
    @CsvSource("2,2,0", "2,3,-0.1", "3,2,0.1", "20,0,1", "-20,0,-1")
    fun velocityRespondsToSignedErrorAndLimitsOutput(target: Double, measured: Double, expected: Double) {
        val controller = pid(p = 0.1)
        controller.targetVelocity = target
        controller.motorVelocity = measured
        assertEquals(expected, controller.calculateVelocityPID(), 1e-9)
    }

    @Test
    fun staticFeedForwardAddsOffset() {
        val controller = FeedForwardController(FeedForwardCoefficients(0.0, 0.0, 0.0, 0.17))
        assertEquals(0.17, controller.calculate(), 1e-9)
    }

    @Test
    fun stoppedVelocityControllerPreservesIntegral() {
        val controller = pid(i = 0.2)
        controller.targetVelocity = 10.0
        controller.sum = 0.3
        controller.stopCalculating = true
        assertEquals(0.0, controller.calculateVelocityPID())
        assertEquals(0.3, controller.sum)
    }

    @Test
    fun firstSampleDoesNotInventADerivative() {
        val controller = pid(d = 1.0)
        controller.targetVelocity = 0.25
        assertEquals(0.0, controller.calculateVelocityPID(), 1e-9)
    }

    @Test
    fun integralUsesElapsedSecondsAndAppliesGainOnce() {
        val controller = pid(i = 0.2)
        controller.sumLimit = Double.MAX_VALUE
        val beforeFirst = System.nanoTime()
        controller.calculateVelocityPID()
        val afterFirst = System.nanoTime()
        controller.targetVelocity = 1.0
        Thread.sleep(25)
        val beforeSecond = System.nanoTime()
        val output = controller.calculateVelocityPID()
        val afterSecond = System.nanoTime()
        val minimumSeconds = (beforeSecond - afterFirst) / 1e9
        val maximumSeconds = (afterSecond - beforeFirst) / 1e9
        kotlin.test.assertTrue(controller.sum in minimumSeconds..maximumSeconds)
        assertEquals(controller.sum * 0.2, output, 1e-9)
    }

    @ParameterizedTest
    @ValueSource(doubles = [-2.0, 2.0])
    fun integralLimitPreservesSign(sum: Double) {
        val controller = pid(i = 1.0)
        controller.sum = sum
        assertEquals(if (sum < 0) -0.5 else 0.5, controller.calculateVelocityPID())
    }

    @Test
    fun constantVelocityErrorHasZeroDerivative() {
        val controller = pid(d = 1.0)
        controller.targetVelocity = 0.25
        controller.calculateVelocityPID()
        assertEquals(0.0, controller.calculateVelocityPID(), 1e-9)
    }
}
