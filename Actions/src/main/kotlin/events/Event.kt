package events

interface Event {
    val state: EventStates
    val additionalInfo: String
    val duration: Int
}