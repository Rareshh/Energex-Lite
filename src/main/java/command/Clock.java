package command;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

final class Clock {
    private LocalDateTime current;

    void advanceTo(final String timestamp) {
        LocalDateTime next = LocalDateTime.parse(timestamp);

        if (current == null) {
            current = next;
            return;
        }

        long ticks = ChronoUnit.MINUTES.between(current, next);
        current = current.plusMinutes(ticks);
    }

    boolean isPublicationTime() {
        return current.getMinute() % 15 == 0;
    }
}
