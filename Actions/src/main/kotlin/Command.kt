interface Command {
    var state:States
    fun run():States
}