import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareMap
import devices.Robot
import devices.mechanism.Mechanism
import devices.mechanism.MechanismIniter
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

class MechanismTest {
    @Test
    fun concurrentInitializationKeepsBothConfiguredDevicesOnce() {
        val hw = mock(HardwareMap::class.java)
        val left = mock(DcMotorEx::class.java)
        val right = mock(DcMotorEx::class.java)
        val mechanism = Mechanism()
        for ((name, device) in mapOf("left" to left, "right" to right)) {
            mechanism.addDeviceToMap(name, DcMotorEx::class.java)
            `when`(hw.get(DcMotorEx::class.java, name)).thenReturn(device)
        }
        val initializer = MechanismIniter(hw)
        initializer.addMechanism(mechanism)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(4)
        try {
            val workers = List(4) {
                executor.submit { start.await(); initializer.initMechanisms() }
            }
            start.countDown()
            workers.forEach { it.get(3, TimeUnit.SECONDS) }
            for (device in listOf(left, right)) {
                assertEquals(1, initializer.devices.count { it === device })
                assertEquals(1, Robot.obj.devicesList.count { it === device })
            }
        } finally {
            executor.shutdownNow()
            Robot.obj.devicesList.removeAll(listOf(left, right))
        }
    }
}
