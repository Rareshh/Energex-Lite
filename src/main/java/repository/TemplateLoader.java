package repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

final class TemplateLoader {
    private final ObjectMapper mapper = new ObjectMapper();

    // Reads a template from a JSON file
    ObjectNode load(final String file) {
        Path path = Path.of("template", file);

        try {
            return mapper.readValue(path.toFile(), ObjectNode.class);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read template: " + path, exception);
        }
    }
}
