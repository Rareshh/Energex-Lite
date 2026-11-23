package repository;

import fileio.MarketDataInput;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;

public final class DataRepository {

    // Each data type has its own map
    private final List<Map<LocalDateTime, MarketDataInput>> points = new ArrayList<>();

    public DataRepository() {
        for (int i = 0; i < 6; i++) {
            points.add(new HashMap<>());
        }
    }

    // Returns the index of the map for the given data type
    public int findByType(final String name) {
        if (name == null) {
            return -1;
        }

        switch (name) {
            case "DAM_PRICE":
                return 0;
            case "DAM_PRICE_PREDICTION":
                return 1;
            case "GRID_LOAD":
                return 2;
            case "GRID_LOAD_PREDICTION":
                return 3;
            case "IMBALANCE_PRICE":
                return 4;
            case "IMBALANCE_VOLUME":
                return 5;
            default:
                return -1;
        }
    }

    // Saves a point by its data type and interval start time
    public void save(final MarketDataInput point) {
        int idx = findByType(point.id());
        if (idx == -1) {
            return;
        }

        String startTime = point.interval().split("-")[0].trim();
        LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);

        points.get(idx).put(start, point);
    }

    // Finds a point by its data type and interval start time
    public MarketDataInput find(final String type, final LocalDateTime start) {
        int idx = findByType(type);
        if (idx == -1) {
            return null;
        }

        return points.get(idx).get(start);
    }

    // Finds the most recent stored point that starts before the given interval
    public MarketDataInput findPrevious(final String type, final LocalDateTime start) {
        int idx = findByType(type);
        if (idx == -1) {
            return null;
        }

        var pointByType = points.get(idx);
        LocalDateTime prevStart = null;

        for (LocalDateTime current : pointByType.keySet()) {
            if (current.isBefore(start) && (prevStart == null || current.isAfter(prevStart))) {
                prevStart = current;
            }
        }

        if (prevStart == null) {
            return null;
        }

        return pointByType.get(prevStart);
    }

    // Searches the start of the latest stored interval or null if none exist
    public LocalDateTime findLatestStart(final String type) {
        int idx = findByType(type);
        if (idx == -1) {
            return null;
        }

        LocalDateTime latest = null;
        for (LocalDateTime current : points.get(idx).keySet()) {
            if (latest == null || current.isAfter(latest)) {
                latest = current;
            }
        }

        return latest;
    }

    public void remove(final String type, final LocalDateTime start) {
        int idx = findByType(type);
        if (idx != -1) {
            points.get(idx).remove(start);
        }
    }
}