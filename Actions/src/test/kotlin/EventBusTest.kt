import buses.EventBus
import events.EventStates
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.*
import kotlin.time.TimeSource

class EventBusTest {
    private val bus = EventBus()

    @Test
    fun expiresRunningEventAndKeepsStoppedEvent() {
        bus.createNewEvent(EventStates.RUNNING, "lift", 50)
        bus.createNewEvent(EventStates.STOPPED, "drive", 0)
        assertEquals("lift", bus.getFirstEvent().additionalInfo)
        val executor = Executors.newSingleThreadExecutor()
        val worker = executor.submit { bus.eventBusStart() }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            while (bus.getAllEvents().size == 2 && !worker.isDone && System.nanoTime() < deadline) {
                Thread.sleep(5)
            }
            assertEquals(listOf("drive"), bus.getAllEvents().map { it.additionalInfo })
        } finally {
            bus.isStopped = true
            executor.shutdown()
            try { worker.get(2, TimeUnit.SECONDS) } finally { executor.shutdownNow() }
        }
    }

    @Test
    fun preStartAndLateEventsEachReceiveTheirFullLifetime() {
        val duration = 500
        bus.createNewEvent(EventStates.RUNNING, "drive", duration)
        Thread.sleep(600) // Время в INIT не входит в срок drive.
        bus.createNewEvent(EventStates.RUNNING, "first sweep", 0)
        val executor = Executors.newSingleThreadExecutor()
        val worker = executor.submit { bus.eventBusStart() }
        try {
            fun awaitRemoval(name: String, lifetime: Int) {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
                while (bus.getId(EventStates.RUNNING, name, lifetime) >= 0) {
                    if (worker.isDone) worker.get()
                    assertTrue(System.nanoTime() < deadline, "Событие $name осталось после истечения срока")
                    Thread.sleep(10)
                }
            }
            awaitRemoval("first sweep", 0)
            assertTrue(bus.getId(EventStates.RUNNING, "drive", duration) >= 0)
            awaitRemoval("drive", duration)
            bus.createNewEvent(EventStates.RUNNING, "lift", duration)
            bus.createNewEvent(EventStates.RUNNING, "next sweep", 0)
            awaitRemoval("next sweep", 0)
            assertTrue(bus.getId(EventStates.RUNNING, "lift", duration) >= 0)
            awaitRemoval("lift", duration)
        } finally {
            bus.isStopped = true
            executor.shutdown()
            try { worker.get(2, TimeUnit.SECONDS) } finally { executor.shutdownNow() }
        }
    }

    @Test
    fun removalByIndexObjectAndTailPreservesOrder() {
        for (name in listOf("A", "B", "C")) bus.createNewEvent(EventStates.IDLE, name, 0)
        val snapshot = bus.getAllEvents()
        assertEquals(snapshot[1], bus.removeEvent(1))
        assertEquals(snapshot[2], bus.getLastEvent())
        assertTrue(bus.removeEvent(snapshot[0]))
        assertFalse(bus.removeEvent(snapshot[0]))
        assertEquals(snapshot[2], bus.removeEvent())
        assertEquals(3, snapshot.size)
        assertEquals(-1, bus.getId(snapshot[2]))
        assertEquals(EventStates.ERROR, bus.getFirstEvent().state)
    }
}
