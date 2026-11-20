package repository;

import fileio.MarketDataInput;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.HashMap;

public final class DataRepository {
    private final Map<LocalDateTime, MarketDataInput> damPrices = new HashMap<>();

    public void saveDamPrice(MarketDataInput point) {
        String startTime = point.interval().split("-")[0].trim();
        LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);
        damPrices.put(start, point);
    }

    public MarketDataInput findDamPrice(LocalDateTime start) {
        return damPrices.get(start);
    }
}
