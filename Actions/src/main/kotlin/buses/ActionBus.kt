package buses

import actions.ActionStates
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import groups.Group
import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.milliseconds

/**
 * Шина для управления и выполнения групп действий ([Group]) в рамках FTC [LinearOpMode].
 *
 * Класс использует паттерн Singleton для доступа к методам и управляет как логикой
 * исполнения действий, так и регулярным обновлением телеметрии для каждого действия.
 *
 * Последовательность запуска:
 * 1. [addLinearOpMode] — передача активного [LinearOpMode].
 * 2. [createObj] — создание единственного экземпляра [obj].
 * 3. [setGroup] — установка исполняемой группы действий [Group].
 * 4. [runActions] — запуск выполнения действий и сбора телеметрии.
 *
 * @see addLinearOpMode
 * @see createObj
 * @see setGroup
 * @see runActions
 * @see actions.Action
 * @see Group
 */
class ActionBus {
    companion object {
        /**
         * Устанавливает активный [LinearOpMode], необходимый для работы шины действий.
         *
         * @param opMode Экземпляр [LinearOpMode], в рамках которого выполняется программа.
         * @see LinearOpMode
         */
        fun addLinearOpMode(opMode: LinearOpMode) {
            this.opMode = opMode
        }

        /**
         * Временное хранилище [LinearOpMode], используемое для создания экземпляра [ActionBus].
         */
        private var opMode: LinearOpMode? = null

        /**
         * Приостанавливает выполнение текущего потока [LinearOpMode] на заданное время.
         *
         * @param time Время паузы в миллисекундах.
         */
        fun sleep(time: Long) {
            opMode?.sleep(time)
        }

        /**
         * Создает экземпляр шины действий [ActionBus] и сохраняет его в [obj].
         *
         * @throws NullPointerException Если [LinearOpMode] не был предварительно задан через [addLinearOpMode].
         * @see addLinearOpMode
         * @see obj
         */
        fun createObj() {
            if (opMode != null) {
                obj = ActionBus(opMode!!)
            } else {
                throw NullPointerException("OpMode cannot be null")
            }
        }

        /**
         * Глобальный экземпляр [ActionBus] (синглтон).
         * Доступен после вызова [createObj].
         */
        var obj: ActionBus? = null
    }

    /**
     * Приватный конструктор [ActionBus].
     * Экземпляр класса должен создаваться через метод [createObj].
     *
     * @param opMode Экземпляр [LinearOpMode], управляющий выполнением.
     */
    private constructor(opMode: LinearOpMode) {
        this.opMode = opMode
    }

    /**
     * Внутреннее хранилище [LinearOpMode].
     */
    private val opMode: LinearOpMode

    /**
     * Исполняемая группа действий.
     */
    private lateinit var group: Group

    /**
     * Устанавливает группу действий [Group], предназначенную для последующего запуска.
     *
     * @param group Группа действий, реализующая интерфейс [Group].
     * @see Group
     */
    fun setGroup(group: Group) {
        this.group = group
    }

    /**
     * Флаг принудительной остановки выполнения действий и фонового процесса телеметрии.
     */
    @Volatile
    var isStopped = false

    /**
     * Флаг остановки обновления телеметрии FTC.
     */
    @Volatile
    var isTelemetryStopped = false

    /**
     * Запускает выполнение группы действий [group] и фоновое обновление телеметрии FTC.
     *
     * Метод блокирует текущий поток до тех пор, пока действия из группы не завершатся или не произойдет
     * остановка через [isStopped] или флаг [LinearOpMode.opModeIsActive].
     *
     * Параллельно запускаются корутины для:
     * - Сбора и вывода телеметрии FTC с частотой 20Гц для каждого действия в группе.
     * - Выполнения целевой группы действий ([Group.execute]).
     * - Отслеживания статуса остановки ([isStopped]).
     *
     * По завершении выполнения переводит статус каждого действия в группе в состояние [ActionStates.FINISHED],
     * если оно не завершилось с [ActionStates.ERROR].
     *
     * @see Group.execute
     * @see ActionStates.FINISHED
     */
    fun runActions() = runBlocking {
        isStopped = false
        coroutineScope {
            val telemetryJob = launch {
                while (currentCoroutineContext().isActive && !isStopped && !isTelemetryStopped && opMode.opModeIsActive()) {
                    group.actions.forEach {
                        it.telemetryUpdater()
                        for ((name, data) in it.telemetryMap) opMode.telemetry.addData(name, data)
                        delay(5.milliseconds)
                    }
                    opMode.telemetry.update()
                    delay(50.milliseconds)
                }
            }
            val actionJob = launch {
                try {
                    if (opMode.opModeIsActive()) {
                        group.execute()
                    }
                } finally {
                    isStopped = true
                }
            }
            val cancelJob = launch {
                while (actionJob.isActive) {
                    if (isStopped || opMode.isStopRequested) {
                        telemetryJob.cancel()
                        actionJob.cancel()
                        break
                    }
                    delay(10.milliseconds)
                }
            }
            joinAll(actionJob, cancelJob, telemetryJob)
            group.actions.forEach {
                if (it.actionState == ActionStates.RUNNING){
                    it.actionState = ActionStates.FINISHED
                }
            }
        }
    }
}
