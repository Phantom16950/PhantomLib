
package devices.mechanism

import com.qualcomm.robotcore.hardware.HardwareDevice
import com.qualcomm.robotcore.hardware.HardwareMap
import devices.Robot
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Инициализатор механизмов робота.
 *
 * Класс отвечает за получение экземпляров устройств [HardwareDevice] из [HardwareMap]
 * на основе описаний механизмов [Mechanism] и их сохранение в локальный список [devices],
 * а также в глобальный список [Robot.devicesList].
 *
 * @property hw Экземпляр [HardwareMap], используемый для получения устройств от контроллера.
 */
class MechanismIniter(val hw: HardwareMap) {
    private val mutex = Mutex()
    /**
     * Список всех устройств [HardwareDevice], инициализированных данным инициализатором.
     */
    val devices = CopyOnWriteArrayList<HardwareDevice>()

    /**
     * Список зарегистрированных механизмов для последующей инициализации.
     */
    private val mechanisms = mutableListOf<Mechanism>()

    /**
     * Добавляет один механизм [Mechanism] в список для инициализации.
     *
     * @param mechanism Механизм для добавления.
     * @see addMechanisms
     */
    fun addMechanism(mechanism: Mechanism) {
        mechanisms.add(mechanism)
    }

    /**
     * Добавляет несколько механизмов [Mechanism] в список для инициализации.
     *
     * @param mechanism Варарг механизмов.
     * @see addMechanism
     */
    fun addMechanisms(vararg mechanism: Mechanism) {
        mechanisms.addAll(mechanism)
    }

    /**
     * Инициализирует конкретный механизм [Mechanism], получает его устройства из [HardwareMap]
     * и добавляет их в список [devices] и в глобальный [Robot.devicesList].
     *
     * @param mechanism Механизм для инициализации.
     * @return Список инициализированных устройств данного механизма.
     */
    fun initMechanism(mechanism: Mechanism)  = runBlocking {
        mutex.withLock {
            for ((deviceName, deviceClass) in mechanism.getMap()) {
                val device = hw.get(deviceClass, deviceName)
                if (!devices.contains(device)) {
                    devices.add(device)
                }
                if (!Robot.obj.devicesList.contains(device)) {
                    Robot.obj.devicesList.add(device)
                }
            }
        }
    }

    /**
     * Инициализирует все ранее добавленные через [addMechanism] и [addMechanisms] механизмы.
     */
    fun initMechanisms() {
        for (mechanism in mechanisms) {
            initMechanism(mechanism)
        }
    }
}