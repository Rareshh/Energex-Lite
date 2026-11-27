package repository;

import fileio.MarketDataInput;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;

public final class DataRepository {

    // Each data type has a map of documents indexed by date
    private final List<Map<LocalDate, DailyMarket>> documents = new ArrayList<>();
    private final List<ObjectNode> templates = new ArrayList<>();

    // Loads the templates and prepares storage for each data type
    public DataRepository() {
        TemplateLoader loader = new TemplateLoader();

        templates.add(loader.load("dam_prices.json"));
        templates.add(loader.load("dam_prices_prediction.json"));
        templates.add(loader.load("grid_load.json"));
        templates.add(loader.load("grid_load_prediction.json"));
        templates.add(loader.load("imbalance_prices.json"));
        templates.add(loader.load("imbalance_volumes.json"));

        for (int i = 0; i < templates.size(); i++) {
            documents.add(new HashMap<>());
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

    // Returns the daily document, creating it if needed
    private DailyMarket getDocument(final int idx, final LocalDate date) {
        Map<LocalDate, DailyMarket> documentsByType = documents.get(idx);
        DailyMarket document = documentsByType.get(date);

        // Create the daily document from its template the first time we need to write to it
        if (document == null) {
            document = new DailyMarket(date, templates.get(idx));
            documentsByType.put(date, document);
        }

        return document;
    }

    // Saves a data point in its daily document
    public void save(final MarketDataInput point) {
        int idx = findByType(point.id());
        if (idx == -1) {
            return;
        }

        String startTime = point.interval().split("-")[0].trim();
        LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);

        DailyMarket document = getDocument(idx, start.toLocalDate());
        document.savePoint(start, point);
    }

    //Finds the point for the given type and interval start
    public MarketDataInput find(final String type, final LocalDateTime start) {
        int idx = findByType(type);
        if (idx == -1) {
            return null;
        }

        DailyMarket document = documents.get(idx).get(start.toLocalDate());
        if (document == null) {
            return null;
        }

        return document.findPoint(start);
    }

    // Removes a point from its daily document
    public void remove(final String type, final LocalDateTime start) {
        int idx = findByType(type);
        if (idx == -1) {
            return;
        }

        DailyMarket document = getDocument(idx, start.toLocalDate());
        document.removePoint(start);
    }

    // Finds the most recent point before the given interval
    public MarketDataInput findPrevious(final String type, final LocalDateTime start) {
        LocalDateTime prevStart = findLatestStartBefore(type, start);
        if (prevStart == null) {
            return null;
        }
        return find(type, prevStart);
    }

    // Returns the start time of the latest stored point
    public LocalDateTime findLatestStart(final String type) {
        return findLatestStartBefore(type, LocalDateTime.MAX);
    }

    // Finds the latest stored interval before a time limit
    private LocalDateTime findLatestStartBefore(final String type, final LocalDateTime limit) {
        int idx = findByType(type);
        if (idx == -1) {
            return null;
        }

        LocalDateTime latest = null;
        for (DailyMarket document : documents.get(idx).values()) {
            LocalDateTime current = document.findLatestPointStartBefore(limit);
            if (current != null && (latest == null || current.isAfter(latest))) {
                latest = current;
            }
        }

        return latest;
    }
}
