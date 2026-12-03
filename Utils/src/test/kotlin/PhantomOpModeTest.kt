import actions.Action
import actions.ActionStates
import buses.EventBus
import com.qualcomm.robotcore.hardware.HardwareMap
import com.qualcomm.robotcore.hardware.Gamepad
import events.EventStates
import groups.LinearGroup
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import opmode.PhantomOpMode
import org.firstinspires.ftc.robotcore.external.Telemetry
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

class PhantomOpModeTest {
    private val bus = EventBus.obj

    private class TestMode : PhantomOpMode() {
        val waitingForStart = CountDownLatch(1)
        override fun waitForStart() {
            waitingForStart.countDown()
            super.waitForStart()
        }
    }

    private suspend fun awaitExpiration(name: String, lifetime: Duration) {
        withTimeout(3000) {
            while (bus.getId(EventStates.RUNNING, name, lifetime.inWholeMilliseconds.toInt()) >= 0) {
                delay(5)
            }
        }
    }

    @Test
    fun initAndRuntimeEventsExpireOnTwoConsecutiveStarts() {
        val lifetime = 400.milliseconds
        val durationMs = lifetime.inWholeMilliseconds.toInt()
        val executor = Executors.newSingleThreadExecutor()
        // Тот же переход SDK, который устанавливает isStarted и будит waitForStart().
        val start = Class.forName("com.qualcomm.robotcore.eventloop.opmode.OpModeInternal")
            .getDeclaredMethod("internalStart").apply { isAccessible = true }
        try {
            repeat(2) { run ->
                val mode = TestMode()
                mode.gamepad1 = mock(Gamepad::class.java)
                mode.gamepad2 = mock(Gamepad::class.java)
                mode.hardwareMap = mock(HardwareMap::class.java)
                mode.telemetry = mock(Telemetry::class.java)
                val initName = "drive"
                val runtimeName = "lift"
                var lateLifetime = Duration.ZERO
                var initExpiredAt: TimeSource.Monotonic.ValueTimeMark? = null
                val action = object : Action {
                    override val telemetryMap = ConcurrentHashMap<String, Any>()
                    override var actionState = ActionStates.IDLE
                    override fun telemetryUpdater() {}

                    override suspend fun execute() {
                        awaitExpiration(initName, lifetime)
                        initExpiredAt = TimeSource.Monotonic.markNow()
                        val added = TimeSource.Monotonic.markNow()
                        bus.createNewEvent(EventStates.RUNNING, runtimeName, durationMs)
                        awaitExpiration(runtimeName, lifetime)
                        lateLifetime = added.elapsedNow()
                    }
                }
                mode.setGroup(LinearGroup(action))
                val worker = executor.submit { mode.runOpMode() }
                assertTrue(mode.waitingForStart.await(3, TimeUnit.SECONDS))
                bus.createNewEvent(EventStates.RUNNING, initName, durationMs)
                Thread.sleep(durationMs + 100L)
                assertTrue(bus.getId(EventStates.RUNNING, initName, durationMs) >= 0, "Событие исчезло в INIT")
                val startedAt = TimeSource.Monotonic.markNow()
                start.invoke(mode)
                worker.get(8, TimeUnit.SECONDS)
                val expiredAt = assertNotNull(initExpiredAt, "Группа не завершилась при запуске №${run + 1}")
                assertTrue(expiredAt - startedAt >= lifetime, "В срок события попало ожидание START")
                assertTrue(lateLifetime >= lifetime, "Позднее событие истекло раньше своего срока")
                assertEquals(emptyList(), bus.getAllEvents(), "После завершения режима остались события")
            }
        } finally {
            bus.isStopped = true
            executor.shutdownNow()
            try {
                assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS))
            } finally {
                bus.getAllEvents().forEach { bus.removeEvent(it) }
                bus.isStopped = false
            }
        }
    }
}
