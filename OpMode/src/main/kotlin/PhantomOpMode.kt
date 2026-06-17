import actions.Action
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import com.qualcomm.robotcore.hardware.HardwareDevice
import com.qualcomm.robotcore.hardware.HardwareMap
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mechanism.Mechanism
import util.Scheduler

abstract class PhantomOpMode : LinearOpMode() {
    lateinit var action: Action
    val mechanisms = ArrayList<Mechanism>()
    private lateinit var scheduler: Scheduler
    lateinit var device: LinkedHashMap<String, HardwareDevice>
    abstract fun customOpModeSettings()
    abstract fun launchOnInit()
    override fun runOpMode() {
        customOpModeSettings()
        scheduler = Scheduler.Builder()
            .addMechanisms(mechanisms)
            .addAction(action)
            .build()
        scheduler.initMechanisms()
        device.putAll(scheduler.devices)
        runBlocking {
            launchOnInit()
            launch{
                while (!isStopRequested){
                    for ((name, data) in scheduler.telemetryMap){
                        telemetry.addData(name, data)
                    }
                    telemetry.update()
                    sleep(10)
                }
            }
            launch {
                waitForStart()
                if (opModeIsActive()){
                    scheduler.run()
                }
            }
        }
        device.clear()
        mechanisms.clear()
    }

}