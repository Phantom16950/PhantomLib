package buses

import events.Event
import events.EventException
import events.EventStates
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Шина для выполнения ивентов
 * @see Event
 * @see EventStates
 * @see EventException
 */
class EventBus {
    companion object {
        val obj = EventBus()

    }

    private val emptyEvent = object : Event {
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
    fun createNewEvent(eventStates: EventStates, data: String, time: Int) = runBlocking {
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

    fun createNewEvent(event: Event) = runBlocking {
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

    fun getLastEvent(): Event = runBlocking {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return@runBlocking emptyEvent
            } else {
                return@runBlocking eventList.last()
            }
        }
    }

    fun getAllEvents(): List<Event> = runBlocking {
        mutex.withLock {
            return@runBlocking eventList
        }
    }

    fun getId(eventStates: EventStates, data: String, time: Int): Int = runBlocking {
        mutex.withLock {
            return@runBlocking eventList.indexOf(object : Event {
                override val state: EventStates = eventStates
                override val additionalInfo: String = data
                override val duration: Int = time
            })
        }
    }

    fun getId(event: Event): Int = runBlocking {
        mutex.withLock {
            return@runBlocking eventList.indexOf(event)
        }
    }

    fun getFirstEvent(): Event = runBlocking {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return@runBlocking emptyEvent
            } else {
                return@runBlocking eventList.first()
            }
        }
    }

    fun removeEvent() = runBlocking {
        mutex.withLock {
            eventList.removeAt(eventList.lastIndex)
        }
    }

    fun removeEvent(id: Int) = runBlocking {
        mutex.withLock {
            eventList.removeAt(id)
        }
    }

    fun removeEvent(event: Event) = runBlocking {
        mutex.withLock {
            eventList.remove(event)
        }
    }

    var isStopped = false
    fun eventBusStart() = runBlocking {
        coroutineScope {
            while (currentCoroutineContext().isActive and !isStopped) {
                val eventForDeletion = mutableListOf<Event>()
                delay(50.milliseconds)
                val time = TimeSource.Monotonic
                val jobTimerList = launch {
                    if (eventList.isNotEmpty()) {
                        for (event in eventList) {
                            if (event in timeMap.keys) {
                                val isItEnded: Boolean =
                                    (timeMap[event]!! + event.duration.milliseconds).hasPassedNow()
                                if (isItEnded && (event.state != EventStates.IDLE || event.state != EventStates.STOPPED)) {
                                    eventForDeletion.add(event)
                                    timeMap.remove(event)
                                }
                            } else {
                                timeMap[event] = time.markNow()
                            }
                            delay(10.milliseconds)
                        }
                    }
                }
                val jobDeletionSameList = launch {
                    if (eventList.isNotEmpty()) {
                        for (event in eventList) {
                            val eventState = event.state
                            val eventInfo = event.additionalInfo
                            for (eventToCompare in eventList) {
                                val eventToCompareState = eventToCompare.state
                                if (eventInfo == eventToCompare.additionalInfo) {
                                    if (eventState == EventStates.RUNNING && eventToCompareState == EventStates.RUNNING) {
                                        val a = event.duration > eventToCompare.duration
                                        if (a) {
                                            eventForDeletion.add(eventToCompare)
                                        } else {
                                            eventForDeletion.add(event)
                                        }
                                    } else if ((eventState == EventStates.IDLE ||
                                                eventState == EventStates.STOPPED)
                                        && eventToCompareState == EventStates.RUNNING
                                    ) {
                                        eventForDeletion.add(event)
                                    } else if (eventState == EventStates.RUNNING
                                        && (eventToCompareState == EventStates.IDLE
                                                || eventToCompareState == EventStates.STOPPED)){
                                        eventForDeletion.add(eventToCompare)
                                    } else if (eventState == eventToCompareState){
                                        eventForDeletion.add(event)
                                    }
                                }
                            }
                        }
                    }
                }

                val jobDeletion = launch {
                    if (eventForDeletion.isNotEmpty()) {
                        for (event in eventForDeletion) {
                            mutex.withLock { eventList.remove(event) }
                        }
                    }
                }
                joinAll(jobTimerList, jobDeletionSameList, jobDeletion)
                for (event in eventList){
                    if (event.state == EventStates.ERROR){
                        throw EventException("error in event: ${event.additionalInfo}")
                    }
                }
            }
        }
    }
}