package buses

import events.Event
import events.EventStates
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource


class EventBus {
    companion object {
        val obj = EventBus()

    }
    private val emptyEvent = object : Event{
        override val state: EventStates
            get() = EventStates.ERROR
        override val additionalInfo: String
            get() = "EMPTY"
        override val duration: Int
            get() = 0
    }
    private val timeMap = mutableMapOf<Event, TimeSource.Monotonic.ValueTimeMark>()
    private val eventList = mutableListOf<Event>()
    private val mutex = Mutex()
    suspend fun createNewEvent(eventStates: EventStates, data: String, time: Int) {
        val obj = object : Event {
            override val state: EventStates = eventStates
            override val additionalInfo: String = data
            override val duration: Int = time
        }
        mutex.withLock {
            when (obj in eventList) {
                true -> {
                    throw IllegalArgumentException("Duplicate event ${obj.state}, ${obj.additionalInfo}")
                }

                false -> {
                    eventList.add(obj)
                }
            }
        }
    }

    suspend fun createNewEvent(event: Event) {
        mutex.withLock {
            when (event in eventList) {
                true -> {
                    throw IllegalArgumentException("Duplicate event ${event.state}, ${event.additionalInfo}")
                }

                false -> {
                    eventList.add(event)
                }
            }
        }
    }

    suspend fun getLastEvent(): Event {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return emptyEvent
            }
            else{
                return eventList.last()
            }
        }
    }

    suspend fun getAllEvents(): List<Event> {
        mutex.withLock {
            return eventList
        }
    }

    suspend fun getId(eventStates: EventStates, data: String, time: Int): Int {
        mutex.withLock {
            return eventList.indexOf(object : Event {
                override val state: EventStates = eventStates
                override val additionalInfo: String = data
                override val duration: Int = time
            })
        }
    }

    suspend fun getId(event: Event): Int {
        mutex.withLock {
            return eventList.indexOf(event)
        }
    }

    suspend fun getFirstEvent(): Event {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return emptyEvent
            } else {
                return eventList.first()
            }
        }
    }

    suspend fun removeEvent() {
        mutex.withLock {
            eventList.removeAt(eventList.lastIndex)
        }
    }

    suspend fun removeEvent(id: Int) {
        mutex.withLock {
            eventList.removeAt(id)
        }
    }

    suspend fun removeEvent(event: Event) {
        mutex.withLock {
            eventList.remove(event)
        }
    }

    var isStopped = false
    suspend fun eventBusStart() {
        while (currentCoroutineContext().isActive and !isStopped) {
            val eventForDeletion = mutableListOf<Event>()
            delay(50.milliseconds)
            val time = TimeSource.Monotonic
            if (eventList.isNotEmpty()) {
                for (event in eventList) {
                    if (event in timeMap.keys) {
                        val isItEnded: Boolean = (timeMap[event]!! + event.duration.milliseconds).hasPassedNow()
                        if (isItEnded) {
                            eventForDeletion.add(event)
                            timeMap.remove(event)
                        }
                    } else {
                        timeMap[event] = time.markNow()
                    }
                }
            }
            if (eventForDeletion.isNotEmpty()) {
                for (event in eventForDeletion) {
                    mutex.withLock { eventList.remove(event) }
                }
            }

        }
    }
}