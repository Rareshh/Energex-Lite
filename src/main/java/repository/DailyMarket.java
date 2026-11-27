package repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fileio.MarketDataInput;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

final class DailyMarket {
    private final LocalDate date;
    private final ObjectNode metadata;
    private final MarketDataInput[] points;
    private final long intervalMinutes;

    // Creates a daily document from its template
    DailyMarket(final LocalDate date, final ObjectNode template) {
        this.date = date;

        // Copy the template so each day can have its own period start and end
        metadata = template.deepCopy();
        JsonNode templatePoints = metadata.remove("points");
        points = new MarketDataInput[templatePoints.size()];
        intervalMinutes = Duration.parse(metadata.get("resolution").asText()).toMinutes();

        ZoneId marketZone = ZoneId.of("Europe/Bucharest");
        var periodStart = date.atStartOfDay(marketZone).toInstant();
        var periodEnd = date.plusDays(1).atStartOfDay(marketZone).toInstant().minusSeconds(1);

        metadata.put("periodStart", periodStart.toString());
        metadata.put("periodEnd", periodEnd.toString());
    }

    // Finds the array position for an interval start
    private int findPointIndex(final LocalDateTime start) {
        if (!date.equals(start.toLocalDate()) || start.getSecond() != 0 || start.getNano() != 0) {
            return -1;
        }

        int minutesSinceMidnight = start.getHour() * 60 + start.getMinute();
        if (minutesSinceMidnight % intervalMinutes != 0) {
            return -1;
        }

        // The first delivery interval is stored at index zero
        int index = (int) (minutesSinceMidnight / intervalMinutes);
        if (index >= points.length) {
            return -1;
        }
        return index;
    }

    // Stores a point in its interval slot
    void savePoint(final LocalDateTime start, final MarketDataInput point) {
        int index = findPointIndex(start);
        if (index != -1) {
            points[index] = point;
        }
    }

    // Returns the point stored at the given interval
    MarketDataInput findPoint(final LocalDateTime start) {
        int index = findPointIndex(start);
        if (index == -1) {
            return null;
        }
        return points[index];
    }

    // Removes the point stored at the given interval
    void removePoint(final LocalDateTime start) {
        int index = findPointIndex(start);
        if (index != -1) {
            points[index] = null;
        }
    }

    // Finds the latest stored interval before the given time
    LocalDateTime findLatestPointStartBefore(final LocalDateTime limit) {
        for (int index = points.length - 1; index >= 0; index--) {
            if (points[index] == null) {
                continue;
            }

            LocalDateTime current = date.atStartOfDay().plusMinutes(index * intervalMinutes);
            if (current.isBefore(limit)) {
                return current;
            }
        }
        return null;
    }
}
