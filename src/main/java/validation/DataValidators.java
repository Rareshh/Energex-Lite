package validation;

import fileio.MarketDataInput;
import repository.DataRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public final class DataValidators {
    private final Map<String, DataValidator> validators = new HashMap<>();

    // Registers a validator for each data type
    public DataValidators() {
        validators.put("DAM_PRICE", new DamPriceValidator());
        validators.put("DAM_PRICE_PREDICTION", new DamPricePredictionValidator());
        validators.put("GRID_LOAD_PREDICTION", new GridLoadPredictionValidator());
        validators.put("GRID_LOAD", new GridLoadValidator());
        validators.put("IMBALANCE_PRICE", new ImbalancePriceValidator());
        validators.put("IMBALANCE_VOLUME", new ImbalanceVolumeValidator());
    }

    // Returns the validator registered for the given data type
    public DataValidator findByType(final String type) {
        return validators.get(type);
    }

    // Checks the DAM price and its allowed range
    private static final class DamPriceValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            Double price = point.priceAmount();

            if (price == null) {
                return "PriceAmount is null; interval skipped.";
            }
            if (price < -500 || price > 4000) {
                return "PriceAmount " + price + " is outside the market range "
                        + "[-500, 4000] EUR/MWh; interval skipped.";
            }

            return null;
        }
    }

    // Checks the predicted price and spike probability
    private static final class DamPricePredictionValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            Double predictedPrice = point.predictedPriceEurMwh();
            Double probability = point.spikeProbability();

            if (predictedPrice == null) {
                return "PredictedPriceEurMwh is null; interval skipped.";
            }
            if (predictedPrice < -500 || predictedPrice > 4000) {
                return "PredictedPriceEurMwh " + predictedPrice + " is outside the "
                        + "market range [-500, 4000] EUR/MWh; interval skipped.";
            }
            if (probability == null) {
                return "SpikeProbability is null; interval skipped.";
            }
            if (probability < 0.0 || probability > 1.0) {
                return "SpikeProbability " + probability + " is outside the valid "
                        + "range [0.0, 1.0]; interval skipped.";
            }

            return null;
        }
    }

    // Checks the load quantity and required reserves
    private static final class GridLoadPredictionValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            var quantity = point.quantity();
            Double reservesRequiredMW = point.reservesRequiredMW();

            if (quantity == null) {
                return "Quantity is null; interval skipped.";
            }
            if (quantity.signum() < 0) {
                return "Quantity " + quantity + " is below the minimum allowed "
                        + "value 0; interval skipped.";
            }
            if (reservesRequiredMW == null) {
                return "ReservesRequiredMW is null; interval skipped.";
            }
            if (reservesRequiredMW <= 0) {
                return "ReservesRequiredMW " + reservesRequiredMW + " is not "
                        + "positive; interval skipped.";
            }

            return null;
        }
    }

    // Checks the load quantity and its change from the previous point
    private static final class GridLoadValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            var quantity = point.quantity();

            if (quantity == null) {
                return "Quantity is null; interval skipped.";
            }
            if (quantity.signum() < 0) {
                return "Quantity " + quantity + " is below the minimum allowed "
                        + "value 0; interval skipped.";
            }

            String startTime = point.interval().split("-")[0].trim();
            LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);
            var prev = repository.findPrevious(point.id(), start);

            if (prev != null) {
                var difference = quantity.subtract(prev.quantity()).abs();
                if (difference.compareTo(BigDecimal.valueOf(10000)) > 0) {
                    return "Quantity change exceeds 10000 MW compared with "
                            + "the previous interval; interval skipped.";
                }
            }

            return null;
        }
    }

    // Checks the positive and negative imbalance prices
    private static final class ImbalancePriceValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            Double positivePrice = point.positiveImbalancePrice();
            Double negativePrice = point.negativeImbalancePrice();

            if (positivePrice == null) {
                return "PositiveImbalancePrice is null; interval skipped.";
            }
            if (Math.abs(positivePrice) > 15000) {
                return "PositiveImbalancePrice " + positivePrice
                        + " exceeds the maximum allowed value 15000 EUR/MWh; interval skipped.";
            }
            if (negativePrice == null) {
                return "NegativeImbalancePrice is null; interval skipped.";
            }
            if (Math.abs(negativePrice) > 15000) {
                return "NegativeImbalancePrice " + negativePrice
                        + " exceeds the maximum allowed value 15000 EUR/MWh; interval skipped.";
            }

            return null;
        }
    }

    // Checks the positive and negative imbalance volumes
    private static final class ImbalanceVolumeValidator implements DataValidator {
        @Override
        public String validate(final MarketDataInput point, final DataRepository repository) {
            Double positiveVolume = point.positiveImbalanceVol();
            Double negativeVolume = point.negativeImbalanceVol();

            if (positiveVolume == null) {
                return "PositiveImbalanceVol is null; interval skipped.";
            }
            if (positiveVolume < 0) {
                return "PositiveImbalanceVol " + positiveVolume
                        + " is below the minimum allowed value 0; interval skipped.";
            }
            if (negativeVolume == null) {
                return "NegativeImbalanceVol is null; interval skipped.";
            }
            if (negativeVolume < 0) {
                return "NegativeImbalanceVol " + negativeVolume
                        + " is below the minimum allowed value 0; interval skipped.";
            }

            return null;
        }
    }
}
