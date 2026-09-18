package events;

/**
 * Ошибка события.
 *
 */
public class EventException extends RuntimeException {
    public EventException(String message) {
        super(message);
    }
}
