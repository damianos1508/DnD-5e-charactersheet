package dev.charsheet.pdf;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

/** Which field of a PDF form shows which value of {@link PdfValues}, read from a YAML file in resources/pdf. */
record PdfTemplate(
        Map<String, String> fields, Map<String, NumberedList> lists, Map<String, Map<String, String>> options) {

    /** Values numbered from 1, such as attack.1.name, shown in the given rows of the form. */
    record NumberedList(String heading, List<Integer> slots, Map<String, String> fields) {
    }

    static PdfTemplate load(String resource) {
        try (InputStream yaml = PdfTemplate.class.getResourceAsStream(resource)) {
            if (yaml == null) {
                throw new IllegalStateException("Missing PDF template mapping " + resource);
            }
            Map<String, Object> root = map(new Yaml().load(yaml));
            Map<String, NumberedList> lists = new LinkedHashMap<>();
            map(root.get("lists")).forEach((prefix, list) -> {
                Map<String, Object> entry = map(list);
                lists.put(prefix, new NumberedList(String.valueOf(entry.get("heading")),
                        slots(String.valueOf(entry.get("slots"))), strings(entry.get("fields"))));
            });
            Map<String, Map<String, String>> options = new LinkedHashMap<>();
            map(root.get("options")).forEach((field, values) -> options.put(field, strings(values)));
            return new PdfTemplate(strings(root.get("fields")), lists, options);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** "1-38, 42-55" to the numbers 1 to 38 and 42 to 55. */
    static List<Integer> slots(String ranges) {
        List<Integer> slots = new ArrayList<>();
        for (String range : ranges.split(",")) {
            if (range.isBlank()) {
                continue;
            }
            String[] ends = range.strip().split("-");
            int first = Integer.parseInt(ends[0].strip());
            int last = Integer.parseInt(ends[ends.length - 1].strip());
            for (int slot = first; slot <= last; slot++) {
                slots.add(slot);
            }
        }
        return slots;
    }

    private static Map<String, Object> map(Object yaml) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (yaml instanceof Map<?, ?> entries) {
            entries.forEach((key, value) -> map.put(String.valueOf(key), value));
        }
        return map;
    }

    private static Map<String, String> strings(Object yaml) {
        Map<String, String> strings = new LinkedHashMap<>();
        map(yaml).forEach((key, value) -> strings.put(key, String.valueOf(value)));
        return strings;
    }
}
