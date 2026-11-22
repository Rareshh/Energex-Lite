package main;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.node.ArrayNode;
import fileio.InputLoader;

import java.io.File;
import java.io.IOException;

import repository.DataRepository;
import java.time.LocalDateTime;

/**
 * The entry point to this homework. It runs the checker that tests your implementation.
 */
public final class Main {

    private Main() {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    public static final ObjectWriter WRITER = MAPPER.writer().withDefaultPrettyPrinter();

    /**
     * @param inputPath input file path
     * @param outputPath output file path
     * @throws IOException when files cannot be loaded.
     */
    public static void action(final String inputPath,
                              final String outputPath) throws IOException {

        InputLoader inputLoader = new InputLoader(inputPath);
        ArrayNode output = MAPPER.createArrayNode();

        boolean importData = false;
        DataRepository repository = new DataRepository();

        for (var command : inputLoader.getCommands()) {
            String name = command.getCommand();

            switch (name) {
                case "startImport":
                    importData = true;
                    break;

                case "stopImport":
                    importData = false;
                    break;

                case "import":
                    /* In progress */
                    if (importData) {
                        for (var point : command.getParameters().getData()) {
                            String message;
                            if ("DAM_PRICE".equals(point.id())) {
                                Double price = point.priceAmount();

                                if (price == null) {
                                    message = "PriceAmount is null; interval skipped.";
                                } else if (price < -500 || price > 4000) {
                                    message = "PriceAmount " + price + " is outside the market range [-500, 4000] EUR/MWh; interval skipped.";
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
                                    message = "PredictedPriceEurMwh " + predictedPrice + " is outside the market range [-500, 4000] EUR/MWh; interval skipped.";
                                } else if (probability == null) {
                                    message = "SpikeProbability is null; interval skipped.";
                                } else if (probability < 0.0 || probability > 1.0) {
                                    message = "SpikeProbability " + probability + " is outside the valid range [0.0, 1.0]; interval skipped.";
                                } else {
                                    repository.save(point);
                                    continue;
                                }
                            } else {
                                continue;
                            }

                            String[] times = point.interval().split("-");
                            String startTime = times[0].trim();
                            String endTime = times[1].trim();

                            LocalDateTime start = LocalDateTime.parse(point.date() + "T" + startTime);
                            int minutesSinceMidnight = start.getHour() * 60 + start.getMinute();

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
                    break;

                case "patch":
                    /* In progress */
                    break;

                case "get":
                    /* In progress */
                    var parameters = command.getParameters();
                    String target = parameters.getTarget();
                    String type = parameters.getDataType();

                    LocalDateTime to;
                    LocalDateTime from;

                    if (target != null) {
                        from = LocalDateTime.parse(target);
                        to = from.plusMinutes(15);
                    } else {
                        from = LocalDateTime.parse(parameters.getStart());
                        to = LocalDateTime.parse(parameters.getEnd());
                    }

                    var response = MAPPER.createObjectNode();
                    response.put("command", "get");
                    response.put("timestamp", command.getTimestamp());
                    response.put("from", from.toString());
                    response.put("to", to.toString());

                    var day = response.putArray("data").addObject();
                    day.put("id", parameters.getDataType());
                    day.put("date", from.toLocalDate().toString());
                    var intervals = day.putArray("data");

                    for (LocalDateTime current = from; current.isBefore(to); current = current.plusMinutes(15)) {
                        var point = repository.find(type, current);
                        if (point == null) {
                            continue;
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
                        }
                    }

                    if (intervals.isEmpty()) {
                        response.put("status", "WARNING");
                        response.putNull("data");
                        response.put("message", "Data is not yet available. Try again later.");
                    } else {
                        response.put("status", "SUCCESS");
                    }

                    output.add(response);

                    break;
            }
        }
        /*
         * TODO Implement your function here
         *
         * How to add output to the output array?
         * There are multiple ways to do this, here is one example:
         *
         *
         * ObjectNode objectNode = MAPPER.createObjectNode();
         * objectNode.put("field_name", "field_value");
         *
         * ArrayNode arrayNode = MAPPER.createArrayNode();
         * arrayNode.add(objectNode);
         *
         * output.add(arrayNode);
         * output.add(objectNode);
         *
         */

        File outputFile = new File(outputPath);
        outputFile.getParentFile().mkdirs();
        WRITER.writeValue(outputFile, output);
    }
}
