package command;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import fileio.CommandInput;
import repository.DataRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.math.BigDecimal;

// Processing all the commands in input order
public final class CommandProcessor {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public ArrayNode process(final List<CommandInput> commands) {
        ArrayNode output = MAPPER.createArrayNode();

        boolean importData = false;
        DataRepository repository = new DataRepository();

        Clock clock = new Clock();

        for (var command : commands) {
            String name = command.getCommand();

            clock.advanceTo(command.getTimestamp());
            switch (name) {
                case "startImport":
                    importData = true;
                    break;

                case "stopImport":
                    importData = false;
                    break;

                case "import":
                    if (importData && clock.isPublicationTime()) {
                        commandImport(command, repository, output);
                    }
                    break;

                case "patch":
                    // Patch uses the same rules as import to validate and save points
                    commandImport(command, repository, output);
                    break;

                case "get":
                    commandGet(command, repository, output);
                    break;

                default:
                    break;
            }
        }

        return output;
    }

    // Implemented the Import command
    private void commandImport(final CommandInput command, final DataRepository repository,
                               final ArrayNode output) {
        for (var point : command.getParameters().getData()) {
            String message = null;

            if ("DAM_PRICE".equals(point.id())) {
                Double price = point.priceAmount();

                if (price == null) {
                    message = "PriceAmount is null; interval skipped.";
                } else if (price < -500 || price > 4000) {
                    message = "PriceAmount " + price + " is outside the market range "
                            + "[-500, 4000] " + "EUR/MWh; " + "interval skipped.";
                } else {
                    repository.save(point);
                    continue;
                }
            } else if ("DAM_PRICE_PREDICTION".equals(point.id())) {
                Double predictedPrice = point.predictedPriceEurMwh();
                Double probability = point.spikeProbability();

                if (predictedPrice == null) {
                    message = "PredictedPriceEurMwh is null; interval skipped.";
                } else if (predictedPrice < -500 || predictedPrice > 4000) {
                    message = "PredictedPriceEurMwh " + predictedPrice + " is outside the "
                            + "market range [-500, 4000] EUR/MWh; interval skipped.";
                } else if (probability == null) {
                    message = "SpikeProbability is null; interval skipped.";
                } else if (probability < 0.0 || probability > 1.0) {
                    message = "SpikeProbability " + probability + " is outside the valid "
                            + "range [0.0, 1.0]; interval skipped.";
                } else {
                    repository.save(point);
                    continue;
                }
            } else if ("GRID_LOAD_PREDICTION".equals(point.id())) {
                var quantity = point.quantity();
                Double reservesRequiredMW = point.reservesRequiredMW();

                if (quantity == null) {
                    message = "Quantity is null; interval skipped.";
                } else if (quantity.signum() < 0) {
                    message = "Quantity " + quantity + " is below the minimum allowed "
                            + "value 0; interval skipped.";
                } else if (reservesRequiredMW == null) {
                    message = "ReservesRequiredMW is null; interval skipped.";
                } else if (reservesRequiredMW <= 0) {
                    message = "ReservesRequiredMW " + reservesRequiredMW + " is not "
                            + "positive; interval skipped.";
                } else {
                    repository.save(point);
                    continue;
                }
            } else if ("GRID_LOAD".equals(point.id())) {
                var quantity = point.quantity();

                if (quantity == null) {
                    message = "Quantity is null; interval skipped.";
                } else if (quantity.signum() < 0) {
                    message = "Quantity " + quantity + " is below the minimum allowed value 0;"
                             + " interval skipped.";
                } else {
                    String startTime = point.interval().split("-")[0].trim();
                    LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);
                    var prev = repository.findPrevious(point.id(), start);

                    if (prev != null
                            && quantity.subtract(prev.quantity()).abs()
                            .compareTo(BigDecimal.valueOf(10000)) > 0) {
                        message = "Quantity change exceeds 10000 MW compared with "
                                + "the previous interval; interval skipped.";
                    } else {
                        repository.save(point);
                        continue;
                    }
                }
            } else if ("IMBALANCE_PRICE".equals(point.id())) {
                Double positivePrice = point.positiveImbalancePrice();
                Double negativePrice = point.negativeImbalancePrice();

                if (positivePrice == null) {
                    message = "PositiveImbalancePrice is null; interval skipped.";
                } else if (Math.abs(positivePrice) > 15000) {
                    message = "PositiveImbalancePrice " + positivePrice
                            + " exceeds the maximum allowed value 15000 EUR/MWh; interval skipped.";
                } else if (negativePrice == null) {
                    message = "NegativeImbalancePrice is null; interval skipped.";
                } else if (Math.abs(negativePrice) > 15000) {
                    message = "NegativeImbalancePrice " + negativePrice
                            + " exceeds the maximum allowed value 15000 EUR/MWh; interval skipped.";
                } else {
                    repository.save(point);
                    continue;
                }
            } else if ("IMBALANCE_VOLUME".equals(point.id())) {
                Double positiveVolume = point.positiveImbalanceVol();
                Double negativeVolume = point.negativeImbalanceVol();

                if (positiveVolume == null) {
                    message = "PositiveImbalanceVol is null; interval skipped.";
                } else if (positiveVolume < 0) {
                    message = "PositiveImbalanceVol " + positiveVolume
                            + " is below the minimum allowed value 0; interval skipped.";
                } else if (negativeVolume == null) {
                    message = "NegativeImbalanceVol is null; interval skipped.";
                } else if (negativeVolume < 0) {
                    message = "NegativeImbalanceVol " + negativeVolume
                            + " is below the minimum allowed value 0; interval skipped.";
                } else {
                    repository.save(point);
                    continue;
                }
            } else {
                continue;
            }

            // Building the output of the command
            String[] times = point.interval().split("-");
            String startTime = times[0].trim();
            String endTime = times[1].trim();

            LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);
            int minutesSinceMidnight = start.getHour() * 60 + start.getMinute();

            // Delete the old value only if the new import is invalid
            if ("import".equals(command.getCommand())) {
                repository.remove(point.id(), start);
            }

            var warning = MAPPER.createObjectNode();
            warning.put("command", command.getCommand());
            warning.put("timestamp", command.getTimestamp());
            warning.put("status", "WARNING");
            warning.put("id", point.id());
            warning.put("date", point.date());
            warning.put("interval", startTime + " - " + endTime);
            warning.put("intervalIndex", minutesSinceMidnight / 15 + 1);
            warning.put("message", message);

            output.add(warning);
        }
    }

    // Implemented the Get command
    private void commandGet(final CommandInput command, final DataRepository repository,
                            final ArrayNode output) {
        var parameters = command.getParameters();
        String target = parameters.getTarget();
        String type = parameters.getDataType();

        LocalDateTime to;
        LocalDateTime from;

        // Find the requested time range. LATEST uses the most recent stored interval,
        if ("LATEST".equals(target)) {
            from = repository.findLatestStart(type);
            if (from == null) {
                to = null;
            } else {
                to = from.plusMinutes(15);
            }
        } else if (target != null) {
            from = LocalDateTime.parse(target);
            to = from.plusMinutes(15);
        } else {
            from = LocalDateTime.parse(parameters.getStart());
            to = LocalDateTime.parse(parameters.getEnd());
        }

        var response = MAPPER.createObjectNode();
        response.put("command", "get");
        response.put("timestamp", command.getTimestamp());

        if (from == null) {
            response.putNull("from");
            response.putNull("to");
        } else {
            response.put("from", from.toString());
            response.put("to", to.toString());
        }

        if ("DAM_PRICE_PREDICTION".equals(type) && "FREE".equals(parameters.getClientTier())) {
            response.put("status", "ERROR");
            response.put("message", "Access denied: DAM_PRICE_PREDICTION requires"
                    + " PREMIUM subscription.");
            output.add(response);
            return;
        }

        var days = response.putArray("data");
        String currentDay = null;
        ArrayNode intervals = null;

        for (LocalDateTime current = from; current.isBefore(to);
                current = current.plusMinutes(15)) {
            var point = repository.find(type, current);
            if (point == null) {
                continue;
            }

            // Start a new group when the next point is from a different day
            String date = current.toLocalDate().toString();

            if (!date.equals(currentDay)) {
                var day = days.addObject();
                day.put("id", type);
                day.put("date", date);
                intervals = day.putArray("data");
                currentDay = date;
            }

            LocalDateTime intervalEnd = current.plusMinutes(15);
            int minutesSinceMidnight = current.getHour() * 60 + current.getMinute();

            var interval = intervals.addObject();
            interval.put("interval", current.toLocalTime() + " - " + intervalEnd.toLocalTime());
            interval.put("intervalIndex", minutesSinceMidnight / 15 + 1);
            if ("DAM_PRICE".equals(type)) {
                interval.put("priceAmount", point.priceAmount());
            } else if ("DAM_PRICE_PREDICTION".equals(type)) {
                interval.put("predictedPriceEurMwh", point.predictedPriceEurMwh());
                interval.put("spikeProbability", point.spikeProbability());
            } else if ("GRID_LOAD_PREDICTION".equals(type)) {
                interval.put("quantity", point.quantity());
            } else if ("GRID_LOAD".equals(type)) {
                interval.put("quantity", point.quantity());
            } else if ("IMBALANCE_PRICE".equals(type)) {
                interval.put("positiveImbalancePrice", point.positiveImbalancePrice());
                interval.put("negativeImbalancePrice", point.negativeImbalancePrice());
            } else if ("IMBALANCE_VOLUME".equals(type)) {
                interval.put("positiveImbalanceVol", point.positiveImbalanceVol());
                interval.put("negativeImbalanceVol", point.negativeImbalanceVol());
            }
        }

        if (days.isEmpty()) {
            response.put("status", "WARNING");
            response.putNull("data");
            response.put("message", "Data is not yet available. Try again later.");
        } else {
            response.put("status", "SUCCESS");
        }

        output.add(response);
    }
}
