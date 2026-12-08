package nasapower;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The parsed result of a POWER request.
 *
 * @param <K> the time key: {@link java.time.LocalDate} for daily data, {@link java.time.YearMonth}
 *        for monthly data.
 *
 *        Missing values (POWER's -999 fill value) are never stored, so you don't have to filter
 *        them yourself: a missing value just isn't in the map.
 */
public final class PowerData<K extends Comparable<? super K>> {

    /** Metadata POWER gives for each parameter. */
    public record ParameterInfo(String units, String longName) {
    }

    /** One time step with every requested parameter present. */
    public record Row<K>(K time, Map<String, Double> values) {
        public double get(String parameter) {
            Double v = values.get(parameter);
            if (v == null) {
                throw new IllegalArgumentException("No parameter " + parameter + " in this row");
            }
            return v;
        }
    }

    private final double latitude;
    private final double longitude;
    private final double elevationMetres;
    private final Map<String, NavigableMap<K, Double>> series;
    private final Map<String, ParameterInfo> info;
    private final Map<String, Map<Integer, Double>> annual;

    PowerData(double latitude, double longitude, double elevationMetres,
            Map<String, NavigableMap<K, Double>> series, Map<String, ParameterInfo> info,
            Map<String, Map<Integer, Double>> annual) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.elevationMetres = elevationMetres;
        this.series = series;
        this.info = info;
        this.annual = annual;
    }

    public double latitude() {
        return latitude;
    }

    public double longitude() {
        return longitude;
    }

    /** Elevation of the POWER grid cell (may be NaN if not reported). */
    public double elevationMetres() {
        return elevationMetres;
    }

    /** Parameter codes present in this result, e.g. "T2M". */
    public Set<String> parameters() {
        return Collections.unmodifiableSet(series.keySet());
    }

    /** Units and description for a parameter, or null if POWER didn't send them. */
    public ParameterInfo info(String parameter) {
        return info.get(parameter);
    }

    /** All valid values for one parameter, sorted by time. */
    public NavigableMap<K, Double> series(String parameter) {
        NavigableMap<K, Double> s = series.get(parameter);
        if (s == null) {
            throw new IllegalArgumentException(
                    "Parameter not in response: " + parameter + " (have " + series.keySet() + ")");
        }
        return Collections.unmodifiableNavigableMap(s);
    }

    /** One value, or empty if it was missing (-999) or outside the range. */
    public OptionalDouble get(String parameter, K time) {
        Double v = series(parameter).get(time);
        return v == null ? OptionalDouble.empty() : OptionalDouble.of(v);
    }

    /**
     * Annual values (POWER's month "13" / ANN column) for monthly requests, keyed by year. Empty
     * for daily data.
     */
    public Map<Integer, Double> annual(String parameter) {
        return Collections.unmodifiableMap(annual.getOrDefault(parameter, Map.of()));
    }

    /**
     * Time steps where every parameter has a value, in order. This is usually what a simulation
     * wants: one row per day or month, nothing missing.
     */
    public List<Row<K>> completeRows() {
        TreeSet<K> times = new TreeSet<>();
        series.values().forEach(s -> times.addAll(s.keySet()));
        List<Row<K>> rows = new java.util.ArrayList<>();
        outer: for (K t : times) {
            Map<String, Double> values = new LinkedHashMap<>();
            for (var e : series.entrySet()) {
                Double v = e.getValue().get(t);
                if (v == null)
                    continue outer;
                values.put(e.getKey(), v);
            }
            rows.add(new Row<>(t, Collections.unmodifiableMap(values)));
        }
        return Collections.unmodifiableList(rows);
    }

    /** Merges results for the same location (used to join daily chunks). */
    PowerData<K> mergedWith(PowerData<K> other) {
        Map<String, NavigableMap<K, Double>> s = new LinkedHashMap<>();
        series.forEach((k, v) -> s.put(k, new TreeMap<>(v)));
        other.series.forEach((k, v) -> s.computeIfAbsent(k, x -> new TreeMap<>()).putAll(v));
        Map<String, ParameterInfo> i = new LinkedHashMap<>(info);
        other.info.forEach(i::putIfAbsent);
        Map<String, Map<Integer, Double>> a = new LinkedHashMap<>();
        annual.forEach((k, v) -> a.put(k, new TreeMap<>(v)));
        other.annual.forEach((k, v) -> a.computeIfAbsent(k, x -> new TreeMap<>()).putAll(v));
        return new PowerData<>(latitude, longitude, elevationMetres, s, i, a);
    }
}
