package devices

import com.qualcomm.robotcore.hardware.HardwareDevice
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Класс, предоставляющий синглтон робота и глобальный доступ к списку его устройств [HardwareDevice].
 */
class Robot {
    companion object {
        /**
         * Единственный экземпляр класса [Robot] (синглтон).
         */
        val obj = Robot()
    }

    /**
     * Потокобезопасный список всех зарегистрированных устройств робота.
     */
    val devicesList = CopyOnWriteArrayList<HardwareDevice>()
}