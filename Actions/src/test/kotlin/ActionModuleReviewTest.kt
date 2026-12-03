import actions.Action
import actions.ActionStates
import buses.ActionBus
import buses.EventBus
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import events.Event
import events.EventStates
import groups.LinearGroup
import groups.ParallelGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.firstinspires.ftc.robotcore.external.Telemetry
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds

/**
 * Тесты проверяют ожидаемое (корректное) поведение модуля Actions.
 * Упавший тест = подтверждённая ошибка.
 */
class ActionModuleReviewTest {

    // ---------- helpers ----------

    /** Тестовое действие: RUNNING -> delay -> FINISHED (или ERROR). */
    class TestAction(
        private val name: String,
        private val durationMs: Long = 50,
        private val throwError: Boolean = false,
        private val silentError: Boolean = false,
    ) : Action {
        override val telemetryMap = ConcurrentHashMap<String, Any>()
        @Volatile
        override var actionState = ActionStates.IDLE
        val updaterCalls = AtomicInteger()
        @Volatile
        var finishedAtNanos = 0L

        override suspend fun execute() {
            actionState = ActionStates.RUNNING
            telemetryMap["$name.executed"] = true
            delay(durationMs.milliseconds)
            finishedAtNanos = System.nanoTime()
            if (throwError) {
                actionState = ActionStates.ERROR
                throw IllegalStateException("$name failed")
            }
            actionState = if (silentError) ActionStates.ERROR else ActionStates.FINISHED
        }

        override fun telemetryUpdater() {
            telemetryMap["$name.calls"] = updaterCalls.incrementAndGet()
        }
    }

    /** Фейковая телеметрия: auto-clear, как в FTC SDK. Хранит кадры, отправленные через update(). */
    class FakeTelemetry {
        private val current = mutableListOf<String>()
        val frames = CopyOnWriteArrayList<List<String>>()

        val proxy: Telemetry = Proxy.newProxyInstance(
            Telemetry::class.java.classLoader, arrayOf(Telemetry::class.java)
        ) { _, method, args ->
            when (method.name) {
                "addData" -> synchronized(current) { current.add(args[0].toString()) }
                "update" -> synchronized(current) { frames.add(current.toList()); current.clear() }
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as Telemetry
    }

    class TestOpMode : LinearOpMode() {
        override fun runOpMode() {}
    }

    private fun startedOpMode(telemetry: FakeTelemetry): LinearOpMode {
        val op = TestOpMode()
        val internal = Class.forName("com.qualcomm.robotcore.eventloop.opmode.OpModeInternal")
        internal.getDeclaredField("isStarted").apply { isAccessible = true }.setBoolean(op, true)
        op.telemetry = telemetry.proxy
        return op
    }

    private fun stopOpMode(op: LinearOpMode) {
        val internal = Class.forName("com.qualcomm.robotcore.eventloop.opmode.OpModeInternal")
        internal.getDeclaredField("stopRequested").apply { isAccessible = true }.setBoolean(op, true)
    }

    private val openOpModes = mutableListOf<LinearOpMode>()

    @AfterEach
    fun cleanup() {
        // останавливаем «зависшие» фоновые потоки предыдущих тестов
        openOpModes.forEach { stopOpMode(it) }
        openOpModes.clear()
    }

    /** Запускает блокирующий код в фоне. Возвращает true, если он завершился за [timeoutMs]. */
    private fun completesWithin(timeoutMs: Long, block: () -> Unit): Boolean {
        var error: Throwable? = null
        val t = thread(isDaemon = true) {
            try { block() } catch (e: Throwable) { error = e }
        }
        t.join(timeoutMs)
        error?.let { throw it }
        return !t.isAlive
    }

    private fun bus(group: groups.Group, telemetry: FakeTelemetry = FakeTelemetry()): Pair<ActionBus, LinearOpMode> {
        val op = startedOpMode(telemetry)
        openOpModes += op
        ActionBus.addLinearOpMode(op)
        ActionBus.createObj()
        val bus = ActionBus.obj!!
        bus.setGroup(group)
        return bus to op
    }

    // ---------- ParallelGroup ----------

    @Test
    fun parallelGroup_executeCompletes() {
        val group = ParallelGroup(TestAction("a"), TestAction("b"))
        val done = completesWithin(2000) { runBlocking { group.execute() } }
        assertTrue(done, "ParallelGroup.execute() не завершился за 2с при действиях по 50мс")
    }

    @Test
    fun parallelGroup_actionsRunConcurrently() {
        val a = TestAction("a", 300)
        val b = TestAction("b", 300)
        val start = System.nanoTime()
        completesWithin(2000) { runBlocking { ParallelGroup(a, b).execute() } }
        Thread.sleep(700) // даём действиям завершиться, даже если execute() завис
        val maxMs = (maxOf(a.finishedAtNanos, b.finishedAtNanos) - start) / 1_000_000
        assertTrue(a.finishedAtNanos > 0 && b.finishedAtNanos > 0, "действия не выполнились")
        assertTrue(maxMs < 550, "действия выполнялись не параллельно: $maxMs мс")
    }

    // ---------- LinearGroup ----------

    @Test
    fun linearGroup_runsSequentiallyAndFinishes() {
        val a = TestAction("a", 100)
        val b = TestAction("b", 100)
        val group = LinearGroup(a, b)
        val done = completesWithin(2000) { runBlocking { group.execute() } }
        assertTrue(done, "LinearGroup.execute() не завершился")
        assertTrue(a.finishedAtNanos < b.finishedAtNanos)
        assertEquals(ActionStates.FINISHED, group.actionState)
    }

    @Test
    fun linearGroup_errorStateIsNotOverwrittenWithFinished() {
        val group = LinearGroup(TestAction("a", 50, silentError = true))
        runBlocking { group.execute() }
        assertNotEquals(ActionStates.FINISHED, group.actionState, "ERROR дочернего действия затёрт на FINISHED")
    }

    @Test
    fun linearGroup_collectsChildTelemetryOnMultiThreadedDispatcher() {
        var misses = 0
        repeat(50) { i ->
            val group = LinearGroup(TestAction("a$i", 30))
            runBlocking { withContext(Dispatchers.Default) { group.execute() } }
            if (group.telemetryMap.isEmpty()) misses++
        }
        assertEquals(0, misses, "телеметрия дочернего действия не скопирована в $misses из 50 запусков")
    }

    @Test
    fun linearGroup_collectsChildTelemetryOnSingleThread_control() {
        var misses = 0
        repeat(50) { i ->
            val group = LinearGroup(TestAction("a$i", 30))
            runBlocking { group.execute() }
            if (group.telemetryMap.isEmpty()) misses++
        }
        assertEquals(0, misses, "однопоточный запуск: телеметрия потеряна в $misses из 50")
    }

    // ---------- ActionBus ----------

    @Test
    fun actionBus_completesWhenTelemetryIsEmpty() {
        // действие без телеметрии: telemetryMap всегда пуст
        val silent = object : Action {
            override val telemetryMap = ConcurrentHashMap<String, Any>()
            override var actionState = ActionStates.IDLE
            override suspend fun execute() { delay(50.milliseconds) }
            override fun telemetryUpdater() {}
        }
        val (bus, _) = bus(LinearGroup(silent))
        val done = completesWithin(2000) { bus.runActions() }
        assertTrue(done, "runActions() завис: цикл телеметрии без delay не отдаёт поток")
    }

    @Test
    fun actionBus_showsAllTelemetryLinesInOneFrame() {
        val telemetry = FakeTelemetry()
        val a = object : Action {
            override val telemetryMap = ConcurrentHashMap<String, Any>(mapOf("x" to 1, "y" to 2, "z" to 3))
            override var actionState = ActionStates.IDLE
            override suspend fun execute() { delay(500.milliseconds) }
            override fun telemetryUpdater() {}
        }
        val (bus, _) = bus(LinearGroup(a), telemetry)
        completesWithin(2000) { bus.runActions() }
        val maxLines = telemetry.frames.maxOfOrNull { it.size } ?: 0
        assertEquals(3, maxLines, "в одном кадре телеметрии максимум $maxLines строк(и) из 3")
    }

    @Test
    fun actionBus_callsTelemetryUpdaterOfNestedActions() {
        val child = TestAction("child", 400)
        // соседнее действие с телеметрией, чтобы цикл телеметрии ActionBus не ушёл в busy-loop
        val (bus, _) = bus(LinearGroup(LinearGroup(child), TestAction("sibling", 10)))
        completesWithin(2000) { bus.runActions() }
        assertTrue(child.updaterCalls.get() > 0, "telemetryUpdater() вложенного действия ни разу не вызван")
    }

    @Test
    fun actionBus_isStoppedInterruptsExecution() {
        val long = TestAction("long", 5000)
        val (bus, _) = bus(LinearGroup(long))
        val t = thread(isDaemon = true) { bus.runActions() }
        Thread.sleep(300)
        bus.isStopped = true
        t.join(1500)
        assertTrue(!t.isAlive, "isStopped = true не остановил выполнение действия")
    }

    @Test
    fun actionBus_errorStateIsNotOverwrittenWithFinished() {
        val a = TestAction("a", 100, silentError = true)
        val (bus, _) = bus(LinearGroup(a))
        val done = completesWithin(2000) { bus.runActions() }
        assertTrue(done, "runActions() не завершился")
        assertEquals(ActionStates.ERROR, a.actionState, "ERROR затёрт на FINISHED")
    }

    @Test
    fun actionBus_secondRunStillUpdatesTelemetry() {
        val telemetry = FakeTelemetry()
        val a = TestAction("a", 300)
        val (bus, _) = bus(LinearGroup(a), telemetry)
        assertTrue(completesWithin(2000) { bus.runActions() }, "первый запуск не завершился")
        val framesAfterFirst = telemetry.frames.size
        bus.setGroup(LinearGroup(TestAction("b", 300)))
        assertTrue(completesWithin(2000) { bus.runActions() }, "второй запуск не завершился")
        assertTrue(telemetry.frames.size > framesAfterFirst, "при втором запуске телеметрия не выводится")
    }

    // ---------- EventBus ----------

    private fun event(state: EventStates, info: String, duration: Int) = object : Event() {
        override val state = state
        override val additionalInfo = info
        override val duration = duration
    }

    @Test
    fun eventBus_singleRunningEventSurvivesBeforeItsDuration() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.RUNNING, "lift", 2000))
        val t = thread(isDaemon = true) { bus.eventBusStart() }
        Thread.sleep(300)
        val info = bus.getFirstEvent().additionalInfo
        bus.isStopped = true
        t.join(1000)
        assertEquals("lift", info, "единственный RUNNING-ивент удалён раньше своей длительности (2000мс)")
    }

    @Test
    fun eventBus_idleEventWithoutConflictsSurvives() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.IDLE, "claw", 2000))
        val t = thread(isDaemon = true) { bus.eventBusStart() }
        Thread.sleep(300)
        val size = bus.getAllEvents().size
        bus.isStopped = true
        t.join(1000)
        assertEquals(1, size, "единственный IDLE-ивент удалён")
    }

    @Test
    fun eventBus_runningEventIsRemovedAfterDuration() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.RUNNING, "arm", 200))
        val t = thread(isDaemon = true) { bus.eventBusStart() }
        Thread.sleep(800)
        val size = bus.getAllEvents().size
        bus.isStopped = true
        t.join(1000)
        assertEquals(0, size, "ивент не удалён после истечения длительности")
    }

    @Test
    fun eventBus_duplicateByValuesIsRejected() {
        val bus = EventBus()
        bus.createNewEvent(EventStates.RUNNING, "lift", 100)
        assertThrows(IllegalArgumentException::class.java) {
            bus.createNewEvent(EventStates.RUNNING, "lift", 100)
        }
    }

    @Test
    fun eventBus_getIdByValuesFindsEvent() {
        val bus = EventBus()
        bus.createNewEvent(EventStates.RUNNING, "lift", 100)
        assertEquals(0, bus.getId(EventStates.RUNNING, "lift", 100))
    }

    // ---------- после исправлений ----------

    @Test
    fun eventBus_createByValuesOnEmptyListAddsEvent() {
        val bus = EventBus()
        bus.createNewEvent(EventStates.RUNNING, "lift", 100)
        assertEquals(1, bus.getAllEvents().size, "createNewEvent(state, data, time) на пустом списке ничего не добавил")
    }

    @Test
    fun eventBus_createByValuesAddsExactlyOnce() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.IDLE, "a", 100))
        bus.createNewEvent(event(EventStates.IDLE, "b", 100))
        bus.createNewEvent(EventStates.RUNNING, "lift", 100)
        assertEquals(3, bus.getAllEvents().size, "ивент добавлен не один раз")
    }

    @Test
    fun eventBus_getIdByValuesFindsEventCreatedElsewhere() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.RUNNING, "lift", 100))
        assertEquals(0, bus.getId(EventStates.RUNNING, "lift", 100),
            "ивенты с одинаковыми полями из разных мест кода не равны (equals сравнивает javaClass)")
    }

    @Test
    fun parallelGroup_silentErrorIsNotOverwrittenWithFinished() {
        val group = ParallelGroup(TestAction("a", 50, silentError = true), TestAction("b", 150))
        assertTrue(completesWithin(2000) { runBlocking { group.execute() } }, "execute() не завершился")
        assertEquals(ActionStates.ERROR, group.actionState, "ERROR дочернего действия затёрт на FINISHED")
    }

    @Test
    fun actionBus_parallelGroupDoesNotFreezeTelemetry() {
        val telemetry = FakeTelemetry()
        val (bus, _) = bus(LinearGroup(TestAction("a", 800), ParallelGroup(TestAction("p", 50))), telemetry)
        val t = thread(isDaemon = true) { bus.runActions() }
        Thread.sleep(500)
        val frames = telemetry.frames.size
        t.join(2000)
        assertTrue(frames > 2, "за 500мс выведено $frames кадров телеметрии: ParallelGroup.telemetryUpdater() блокирует поток")
    }

    @Test
    fun actionBus_doesNotHangWhenParallelChildThrows() {
        val (bus, _) = bus(LinearGroup(ParallelGroup(TestAction("boom", 50, throwError = true)), TestAction("s", 10)))
        val done = completesWithin(2000) { runCatching { bus.runActions() } }
        assertTrue(done, "runActions() завис после исключения в ParallelGroup")
    }

    // ---------- после второго раунда исправлений ----------

    @Test
    fun stoppingOpModeCancelsAnActiveAction() {
        val entered = java.util.concurrent.CountDownLatch(1)
        val cleanedUp = java.util.concurrent.atomic.AtomicBoolean(false)
        val action = object : Action {
            override val telemetryMap = ConcurrentHashMap<String, Any>()
            override var actionState = ActionStates.IDLE
            override suspend fun execute() {
                entered.countDown()
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    cleanedUp.set(true)
                }
            }
            override fun telemetryUpdater() {}
        }
        val (bus, mode) = bus(LinearGroup(action))
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        val worker = executor.submit { bus.runActions() }
        try {
            assertTrue(entered.await(2, java.util.concurrent.TimeUnit.SECONDS))
            stopOpMode(mode)
            worker.get(2, java.util.concurrent.TimeUnit.SECONDS)
            assertTrue(cleanedUp.get(), "После STOP действие должно выполнить finally")
        } finally {
            bus.isStopped = true
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(2, java.util.concurrent.TimeUnit.SECONDS))
        }
    }

    @Test
    fun busLeavesSkippedActionIdleAfterError() {
        val skipped = TestAction("skipped")
        val (bus, _) = bus(LinearGroup(TestAction("bad", 1, silentError = true), skipped))
        bus.runActions()
        assertEquals(0L, skipped.finishedAtNanos)
        assertEquals(ActionStates.IDLE, skipped.actionState)
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = [false, true])
    fun groupFinishesChildThatReturnsNormally(parallel: Boolean) {
        val child = object : Action {
            override val telemetryMap = ConcurrentHashMap<String, Any>()
            override var actionState = ActionStates.IDLE
            override suspend fun execute() {}
            override fun telemetryUpdater() {}
        }
        val group = if (parallel) ParallelGroup(child) else LinearGroup(child)
        runBlocking { group.execute() }
        assertEquals(ActionStates.FINISHED, child.actionState)
    }

    @Test
    fun linearGroup_errorInEarlierActionIsReported() {
        val group = LinearGroup(TestAction("a", 30, silentError = true), TestAction("b", 30))
        runBlocking { group.execute() }
        assertEquals(ActionStates.ERROR, group.actionState, "ошибка первого действия потеряна")
    }

    @Test
    fun parallelGroup_finishesWithFinishedState() {
        val group = ParallelGroup(TestAction("a", 30), TestAction("b", 100))
        assertTrue(completesWithin(2000) { runBlocking { group.execute() } }, "execute() не завершился")
        assertEquals(ActionStates.FINISHED, group.actionState)
    }

    @Test
    fun parallelGroup_keepsTrackingAfterFirstChildFinishes() {
        val group = ParallelGroup(TestAction("fast", 20), TestAction("slow", 400))
        val t = thread(isDaemon = true) { runBlocking { group.execute() } }
        Thread.sleep(200)
        val runningMidway = group.isRunning
        t.join(2000)
        assertTrue(runningMidway, "isRunning сброшен после завершения первого действия")
    }

    @Test
    fun eventBus_sameInfoAndStateKeepsLongest() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.IDLE, "claw", 1000))
        bus.createNewEvent(event(EventStates.IDLE, "claw", 2000))
        val t = thread(isDaemon = true) { bus.eventBusStart() }
        Thread.sleep(300)
        val left = bus.getAllEvents().map { it.duration }
        bus.isStopped = true
        t.join(1000)
        assertEquals(listOf(2000), left, "из двух одинаковых ивентов должен остаться более длинный")
    }

    @Test
    fun eventBus_errorEventStopsBus() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.ERROR, "motor", 1000))
        bus.createNewEvent(event(EventStates.ERROR, "motor", 2000))
        var error: Throwable? = null
        val t = thread(isDaemon = true) { try { bus.eventBusStart() } catch (e: Throwable) { error = e } }
        t.join(1500)
        bus.isStopped = true
        assertTrue(error is RuntimeException, "ERROR-ивент не остановил шину исключением")
    }

    @Test
    fun eventBus_idleEventDoesNotExpire() {
        val bus = EventBus()
        bus.createNewEvent(event(EventStates.IDLE, "claw", 100))
        val t = thread(isDaemon = true) { bus.eventBusStart() }
        Thread.sleep(500)
        val size = bus.getAllEvents().size
        bus.isStopped = true
        t.join(1000)
        assertEquals(1, size, "IDLE-ивент удалён по истечении длительности")
    }

    // ---------- остановка групп на ошибке ----------

    /** Действие, которое выставляет ERROR через [errorAtMs], но продолжает работать до [durationMs]. */
    class ErrorMidwayAction(private val errorAtMs: Long, private val durationMs: Long) : Action {
        override val telemetryMap = ConcurrentHashMap<String, Any>()
        @Volatile
        override var actionState = ActionStates.IDLE
        @Volatile
        var completed = false

        override suspend fun execute() {
            actionState = ActionStates.RUNNING
            delay(errorAtMs.milliseconds)
            actionState = ActionStates.ERROR
            delay((durationMs - errorAtMs).milliseconds)
            completed = true
        }

        override fun telemetryUpdater() {}
    }

    @Test
    fun linearGroup_stopsOnErrorState() {
        val next = TestAction("next", 30)
        val group = LinearGroup(TestAction("bad", 30, silentError = true), next)
        runBlocking { group.execute() }
        assertEquals(ActionStates.ERROR, group.actionState)
        assertEquals(0L, next.finishedAtNanos, "после ERROR запущено следующее действие")
    }

    @Test
    fun linearGroup_stopsOnException() {
        val next = TestAction("next", 30)
        val group = LinearGroup(TestAction("boom", 30, throwError = true), next)
        assertThrows(IllegalStateException::class.java) { runBlocking { group.execute() } }
        assertEquals(ActionStates.ERROR, group.actionState)
        assertEquals(0L, next.finishedAtNanos, "после исключения запущено следующее действие")
    }

    @Test
    fun linearGroup_interruptsActionOnErrorStateMidway() {
        val bad = ErrorMidwayAction(50, 3000)
        val next = TestAction("next", 30)
        val group = LinearGroup(bad, next)
        assertTrue(completesWithin(1000) { runBlocking { group.execute() } }, "группа не прервала действие с ERROR")
        assertEquals(ActionStates.ERROR, group.actionState)
        assertTrue(!bad.completed && next.finishedAtNanos == 0L)
    }

    @Test
    fun parallelGroup_cancelsOthersOnErrorState() {
        val slow = TestAction("slow", 3000)
        val group = ParallelGroup(TestAction("bad", 50, silentError = true), slow)
        assertTrue(completesWithin(1000) { runBlocking { group.execute() } }, "остальные действия не отменены")
        assertEquals(ActionStates.ERROR, group.actionState)
        assertEquals(0L, slow.finishedAtNanos)
    }

    @Test
    fun parallelGroup_cancelsOthersOnException() {
        val slow = TestAction("slow", 3000)
        val group = ParallelGroup(TestAction("boom", 50, throwError = true), slow)
        var thrown: Throwable? = null
        assertTrue(completesWithin(1000) {
            try { runBlocking { group.execute() } } catch (e: Throwable) { thrown = e }
        }, "остальные действия не отменены")
        assertTrue(thrown is IllegalStateException, "исключение не проброшено: $thrown")
        assertEquals(ActionStates.ERROR, group.actionState)
        assertEquals(0L, slow.finishedAtNanos)
    }

    @Test
    fun parallelGroup_cancelsOthersOnErrorStateMidway() {
        val bad = ErrorMidwayAction(50, 3000)
        val slow = TestAction("slow", 3000)
        val group = ParallelGroup(bad, slow)
        assertTrue(completesWithin(1000) { runBlocking { group.execute() } }, "группа не остановилась на ERROR")
        assertEquals(ActionStates.ERROR, group.actionState)
        assertTrue(!bad.completed && slow.finishedAtNanos == 0L)
    }

    @Test
    fun nestedGroups_errorInParallelStopsOuterLinear() {
        val next = TestAction("next", 30)
        val group = LinearGroup(ParallelGroup(TestAction("bad", 30, silentError = true), TestAction("ok", 100)), next)
        assertTrue(completesWithin(1000) { runBlocking { group.execute() } })
        assertEquals(ActionStates.ERROR, group.actionState)
        assertEquals(0L, next.finishedAtNanos, "ошибка во вложенной группе не остановила внешнюю")
    }

    @Test
    fun groups_canBeReExecutedAfterError() {
        val flaky = TestAction("a", 30, silentError = true)
        val group = LinearGroup(flaky)
        runBlocking { group.execute() }
        // повторный запуск с исправным действием не должен считать старый ERROR
        val ok = TestAction("b", 30)
        group.actions.clear(); group.actions.add(ok)
        runBlocking { group.execute() }
        assertEquals(ActionStates.FINISHED, group.actionState)
    }
}
