import buses.EventBus
import events.Event
import events.EventStates
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds

class EventBusTest {
    val eventBus = EventBus()

    @Test
    suspend fun timeTest() {
        val event = object : Event {
            override val state: EventStates = EventStates.RUNNING
            override val additionalInfo: String = "test"
            override val duration: Int = 100
        }

        print("work")
        coroutineScope {
            val job1 = launch { eventBus.eventBusStart() }
            val job2 = launch { eventBus.createNewEvent(event)
                println(eventBus.getFirstEvent().additionalInfo)
                delay(1000.milliseconds)
                println(eventBus.getFirstEvent().additionalInfo)
                eventBus.isStopped = true
            }
            joinAll(job1, job2)
            println("Happy")
        }
    }

}