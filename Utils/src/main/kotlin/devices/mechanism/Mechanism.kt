package devices.mechanism

import com.qualcomm.robotcore.hardware.HardwareDevice
import java.util.concurrent.ConcurrentHashMap

/**
 * Класс, представляющий механизм и хранящий карту имен и классов его устройств.
 */
class Mechanism {
    private val mechanismName = ConcurrentHashMap<String, Class<out HardwareDevice>>()

    /**
     * Добавляет имя и класс устройства в карту механизма.
     *
     * @param deviceName Имя устройства из конфигурации.
     * @param deviceClass Класс устройства, наследующий [HardwareDevice].
     */
    fun addDeviceToMap(deviceName: String, deviceClass: Class<out HardwareDevice>) {
        mechanismName[deviceName] = deviceClass
    }
    /**
     * Возвращает карту устройств механизма.
     */
    fun getMap(): ConcurrentHashMap<String, Class<out HardwareDevice>> {
        return mechanismName
    }
}