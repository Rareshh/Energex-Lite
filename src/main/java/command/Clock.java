package command;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

final class Clock {
    private LocalDateTime current;

    // Updates the simulated time to the command timestamp
    void advanceTo(final String timestamp) {
        LocalDateTime next = LocalDateTime.parse(timestamp);

        if (current == null) {
            current = next;
            return;
        }

        // Each minute between commands advances the simulated clock by one tick
        long ticks = ChronoUnit.MINUTES.between(current, next);
        current = current.plusMinutes(ticks);
    }

    // Checks whether the current time is a publication time
    boolean isPublicationTime() {
        return current.getMinute() % 15 == 0;
    }
}
