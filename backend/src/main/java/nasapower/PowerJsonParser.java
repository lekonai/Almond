package nasapower;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Turns POWER's GeoJSON response into a {@link PowerData}. The shape is:
 * 
 * <pre>
 * { "geometry":   { "coordinates": [lon, lat, elevation] },
 *   "properties": { "parameter": { "T2M": { "20200101": 4.2, ... }, ... } },
 *   "header":     { "fill_value": -999, ... },
 *   "parameters": { "T2M": { "units": "C", "longname": "..." } } }
 * </pre>
 */
final class PowerJsonParser {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE; // yyyyMMdd

    private PowerJsonParser() {}

    static PowerData<LocalDate> parseDaily(String json) {
        return parse(json, (key, sink) -> {
            if (key.length() != 8)
                throw new PowerApiException("Unexpected daily key: " + key);
            sink.accept(LocalDate.parse(key, DAY), null);
        });
    }

    static PowerData<YearMonth> parseMonthly(String json) {
        return parse(json, (key, sink) -> {
            if (key.length() != 6)
                throw new PowerApiException("Unexpected monthly key: " + key);
            int year = Integer.parseInt(key.substring(0, 4));
            int month = Integer.parseInt(key.substring(4, 6));
            if (month == 13) {
                sink.accept(null, year); // annual value
            } else {
                sink.accept(YearMonth.of(year, month), null);
            }
        });
    }

    /**
     * keyParser receives a raw key and calls sink with either (time, null) for a normal value or
     * (null, year) for an annual value.
     */
    private static <K extends Comparable<? super K>> PowerData<K> parse(String json,
            BiConsumer<String, BiConsumer<K, Integer>> keyParser) {
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            throw new PowerApiException("Response was not valid JSON", -1, e);
        }

        double fill = root.path("header").path("fill_value").asDouble(-999.0);

        JsonNode coords = root.path("geometry").path("coordinates");
        double lon = coords.path(0).asDouble(Double.NaN);
        double lat = coords.path(1).asDouble(Double.NaN);
        double elev = coords.path(2).asDouble(Double.NaN);

        JsonNode params = root.path("properties").path("parameter");
        if (!params.isObject() || params.isEmpty()) {
            throw new PowerApiException("Response has no properties.parameter data. Messages: "
                    + root.path("messages"));
        }

        Map<String, NavigableMap<K, Double>> series = new LinkedHashMap<>();
        Map<String, Map<Integer, Double>> annual = new LinkedHashMap<>();

        for (Map.Entry<String, JsonNode> p : params.properties()) {
            NavigableMap<K, Double> values = new TreeMap<>();
            Map<Integer, Double> yearly = new TreeMap<>();

            for (Map.Entry<String, JsonNode> v : p.getValue().properties()) {
                double value = v.getValue().asDouble(fill);
                if (isMissing(value, fill))
                    continue;
                keyParser.accept(v.getKey(), (time, year) -> {
                    if (time != null)
                        values.put(time, value);
                    else
                        yearly.put(year, value);
                });
            }
            series.put(p.getKey(), values);
            if (!yearly.isEmpty())
                annual.put(p.getKey(), yearly);
        }

        Map<String, PowerData.ParameterInfo> info = new LinkedHashMap<>();
        root.path("parameters").properties()
                .forEach(e -> info.put(e.getKey(),
                        new PowerData.ParameterInfo(e.getValue().path("units").asText(""),
                                e.getValue().path("longname").asText(""))));

        return new PowerData<>(lat, lon, elev, series, info, annual);
    }

    private static boolean isMissing(double value, double fill) {
        return Double.isNaN(value) || Math.abs(value - fill) < 1e-6;
    }
}
