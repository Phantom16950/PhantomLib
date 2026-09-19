package buses

import actions.ActionStates
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import groups.Group
import kotlinx.coroutines.*
import kotlin.time.Duration.Companion.milliseconds

/**
 * Шина для выполнения действий. Для запуска необходимо добавить LinearOpMode и создать объект.
 *
 * Последовательность запуска: addLinearOpMode -> createObj -> setGroup -> runActions
 * @see addLinearOpMode
 * @see createObj
 * @see setGroup
 * @see actions.Action
 */
class ActionBus {
    companion object {
        /**
         * Функция для добавления LinearOpMode
         * @see LinearOpMode
         */
        fun addLinearOpMode(opMode: LinearOpMode) {
            this.opMode = opMode
        }

        /**
         * LinearOpMode необходимый для запуска
         */
        private var opMode: LinearOpMode? = null

        /**
         * Метод для паузы
         */
        fun sleep(time: Long) {
            opMode?.sleep(time)
        }

        /**
         * Функция создания объекта
         */
        fun createObj() {
            if (opMode != null) {
                obj = ActionBus(opMode!!)
            } else {
                throw NullPointerException("OpMode cannot be null")
            }
        }

        /**
         * Объект для синглтона
         */
        var obj: ActionBus? = null
    }

    private constructor(opMode: LinearOpMode) {
        this.opMode = opMode
    }

    /**
     * Внутренне хранилище LinearOpMode
     */
    private val opMode: LinearOpMode
    /**
     * Внутренне хранилище Group
     */
    private lateinit var group: Group

    /**
     * Функция для добавления групп
     */
    fun setGroup(group: Group) {
        this.group = group
    }

    /**
     * Переменная для остановки ActionBus
     */
    var isStopped = false
    /**
     * Переменная для остановки обновления телеметрии
     */
    var isTelemetryStopped = false

    /**
     * Функция для выполнения действий. Блокирует корутин/поток при запуске
     */
    fun runActions() = runBlocking {
        coroutineScope {
            val telemetryJob = launch {
                while (currentCoroutineContext().isActive and !isStopped and !isTelemetryStopped and opMode.opModeIsActive()) {
                    group.actions.forEach {
                        it.telemetryUpdater()
                        for ((name, data) in it.telemetryMap) {
                            opMode.telemetry.addData(name, data)
                            opMode.telemetry.update()
                            delay(50.milliseconds)
                        }
                    }
                }
            }
            val actionJob = launch {
                if (opMode.opModeIsActive()) {
                    group.execute()
                }
                isStopped = true
            }
            val cancelJob = launch {
                if (isStopped) {
                    this.cancel()
                }
            }
            joinAll(actionJob, cancelJob, telemetryJob)
            group.actions.forEach {
                it.actionState = ActionStates.FINISHED
            }
        }
    }
}