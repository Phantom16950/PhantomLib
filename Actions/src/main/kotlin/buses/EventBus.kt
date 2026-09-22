package buses

import events.Event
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
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Шина для выполнения ивентов
 * @see Event
 * @see EventStates
 */
class EventBus {
    /**
     * Синглтон для доступа к шине
     */
    companion object {
        /**
         * Экземпляр шины ивентов
         */
        val obj = EventBus()
    }

    /**
     * Пустой ивент на случай ошибки или отсутствия ивентов
     */
    private val emptyEvent = object : Event {
        override val state: EventStates
            get() = EventStates.ERROR
        override val additionalInfo: String
            get() = "EMPTY"
        override val duration: Int
            get() = 0
    }

    /**
     * Map для хранения временных снимков ивентов
     */
    private val timeMap = mutableMapOf<Event, TimeSource.Monotonic.ValueTimeMark>()

    /**
     * Список ивентов. Потокобезопасен
     */
    private val eventList = CopyOnWriteArrayList<Event>()

    /**
     * Мьютекс для блокировки и синхронизации доступа к списку ивентов
     */
    private val mutex = Mutex()

    /**
     * Функция для создания ивента. Блокирует поток
     * @param eventStates состояние ивента
     * @param data дополнительная информация
     * @param time время выполнения в мс
     * @throws IllegalArgumentException если такой ивент уже существует в списке
     */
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

    /**
     * Функция для создания ивента. Блокирует поток
     * @param event ивент, добавляемый в список
     * @throws IllegalArgumentException если такой ивент уже существует в списке
     */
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

    /**
     * Функция для получения последнего ивента
     * @return возвращает последний ивент в списке или [emptyEvent], если список пуст
     */
    fun getLastEvent(): Event = runBlocking {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return@runBlocking emptyEvent
            } else {
                return@runBlocking eventList.last()
            }
        }
    }

    /**
     * Функция для получения всех ивентов
     * @return возвращает список ивентов в виде [List]
     */
    fun getAllEvents(): List<Event> = runBlocking {
        mutex.withLock {
            return@runBlocking eventList
        }
    }

    /**
     * Функция для получения id ивента
     * @param eventStates состояние ивента
     * @param data дополнительная информация
     * @param time время выполнения в мс
     * @return возвращает id (индекс) ивента или -1, если ивент не найден
     */
    fun getId(eventStates: EventStates, data: String, time: Int): Int = runBlocking {
        mutex.withLock {
            return@runBlocking eventList.indexOf(object : Event {
                override val state: EventStates = eventStates
                override val additionalInfo: String = data
                override val duration: Int = time
            })
        }
    }

    /**
     * Функция для получения id ивента
     * @param event ивент для поиска
     * @return возвращает id (индекс) ивента или -1, если ивент не найден
     */
    fun getId(event: Event): Int = runBlocking {
        mutex.withLock {
            return@runBlocking eventList.indexOf(event)
        }
    }

    /**
     * Функция для получения первого ивента
     * @return возвращает первый ивент в списке или [emptyEvent], если список пуст
     */
    fun getFirstEvent(): Event = runBlocking {
        mutex.withLock {
            if (eventList.isEmpty()) {
                return@runBlocking emptyEvent
            } else {
                return@runBlocking eventList.first()
            }
        }
    }

    /**
     * Функция для удаления последнего ивента из списка
     * @return возвращает удаленный ивент
     */
    fun removeEvent(): Event = runBlocking {
        mutex.withLock {
            eventList.removeAt(eventList.lastIndex)
        }
    }

    /**
     * Функция для удаления ивента по его id (индексу)
     * @param id индекс ивента в списке
     * @return возвращает удаленный ивент
     */
    fun removeEvent(id: Int): Event = runBlocking {
        mutex.withLock {
            eventList.removeAt(id)
        }
    }

    /**
     * Функция для удаления конкретного ивента
     * @param event ивент для удаления
     * @return возвращает true, если ивент был успешно удален
     */
    fun removeEvent(event: Event): Boolean = runBlocking {
        mutex.withLock {
            eventList.remove(event)
        }
    }

    /**
     * Переменная для остановки работы шины ивентов
     */
    var isStopped = false

    /**
     * Основной цикл работы шины ивентов.
     * Блокирует поток и регулярно отслеживает длительность ивентов,
     * удаляет завершенные и конфликтующие ивенты, а также выбрасывает исключение
     * при обнаружении ивента в состоянии ошибки [EventStates.ERROR].
     * @throws RuntimeException если найден ивент с состоянием [EventStates.ERROR]
     */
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
                        throw RuntimeException("error in event: ${event.additionalInfo}")
                    }
                }
            }
        }
    }
}