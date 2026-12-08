package nasapower;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.stream.Collectors;

/**
 * Client for the NASA POWER API (https://power.larc.nasa.gov/), single-point
 * daily and monthly data. No API key is needed.
 *
 * <pre>{@code
 * PowerClient power = PowerClient.builder()
 *         .cacheDirectory(Path.of("power-cache"))
 *         .build();
 *
 * PowerData<YearMonth> data = power.monthly(51.38, -2.33, 2020, 2024,
 *         Parameters.T2M, Parameters.PRECTOTCORR);
 *
 * for (var row : data.completeRows()) {
 *     System.out.println(row.time() + " " + row.get(Parameters.T2M));
 * }
 * }</pre>
 *
 * What it handles for you:
 * <ul>
 *   <li>-999 fill values are dropped, never returned as numbers</li>
 *   <li>daily ranges longer than 366 days are split into several requests and merged</li>
 *   <li>HTTP 429 (rate limited) and 5xx responses are retried with backoff</li>
 *   <li>optional disk cache so tests and repeated runs don't hit NASA again</li>
 * </ul>
 * A client is thread-safe and should be reused.
 */
public final class PowerClient {

    public static final String DEFAULT_BASE_URL = "https://power.larc.nasa.gov/api/temporal";
    /** POWER rejects point requests with more than this many parameters. */
    public static final int MAX_PARAMETERS = 20;
    /** Longest span POWER accepts in one daily request. */
    public static final int MAX_DAILY_SPAN_DAYS = 366;
    /** POWER's data record starts here. */
    public static final LocalDate EARLIEST_DATE = LocalDate.of(1981, 1, 1);
    /** Recent daily data is provisional and may still be -999, so it isn't cached. */
    static final int RECENT_DAYS_NOT_CACHED = 14;

    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

    // Package-private so tests can swap the network out.
    record HttpResult(int status, String body, OptionalLong retryAfterSeconds) {}

    interface Transport {
        HttpResult get(URI uri) throws IOException, InterruptedException;
    }

    interface Sleeper {
        void sleep(Duration d) throws InterruptedException;
    }

    private final String baseUrl;
    private final Community community;
    private final Path cacheDir;
    private final int maxRetries;
    private final Duration initialBackoff;
    private final Transport transport;
    private final Sleeper sleeper;
    private final Clock clock;

    private PowerClient(Builder b) {
        this.baseUrl = b.baseUrl.replaceAll("/+$", "");
        this.community = b.community;
        this.cacheDir = b.cacheDir;
        this.maxRetries = b.maxRetries;
        this.initialBackoff = b.initialBackoff;
        this.sleeper = b.sleeper;
        this.clock = b.clock;
        this.transport = b.transport != null ? b.transport : defaultTransport(b.timeout);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** A client with default settings and no cache. */
    public static PowerClient create() {
        return builder().build();
    }

    // ---------------------------------------------------------------- daily

    /**
     * Daily values from start to end inclusive. Units are metric (e.g. °C, mm/day).
     * Ranges longer than 366 days are fetched in chunks.
     */
    public PowerData<LocalDate> daily(double latitude, double longitude,
                                      LocalDate start, LocalDate end, String... parameters) {
        validateLocation(latitude, longitude);
        String params = validateParameters(parameters);
        if (start == null || end == null) throw new IllegalArgumentException("start and end are required");
        if (end.isBefore(start)) throw new IllegalArgumentException("end " + end + " is before start " + start);
        if (start.isBefore(EARLIEST_DATE)) {
            throw new IllegalArgumentException("POWER data starts at " + EARLIEST_DATE + "; got " + start);
        }

        PowerData<LocalDate> result = null;
        LocalDate chunkStart = start;
        while (!chunkStart.isAfter(end)) {
            LocalDate chunkEnd = chunkStart.plusDays(MAX_DAILY_SPAN_DAYS - 1);
            if (chunkEnd.isAfter(end)) chunkEnd = end;

            URI uri = buildUri("daily", latitude, longitude,
                    chunkStart.format(DAY), chunkEnd.format(DAY), params);
            String cacheKey = cacheKey("daily", latitude, longitude,
                    chunkStart.format(DAY), chunkEnd.format(DAY), params);
            boolean cacheable = chunkEnd.isBefore(today().minusDays(RECENT_DAYS_NOT_CACHED));

            PowerData<LocalDate> chunk = PowerJsonParser.parseDaily(fetch(uri, cacheKey, cacheable));
            result = result == null ? chunk : result.mergedWith(chunk);
            chunkStart = chunkEnd.plusDays(1);
        }
        return result;
    }

    // -------------------------------------------------------------- monthly

    /**
     * Monthly values for whole years startYear..endYear inclusive. POWER only has
     * complete years, so endYear is usually last year at the latest. Annual values
     * are available through {@link PowerData#annual(String)}.
     */
    public PowerData<YearMonth> monthly(double latitude, double longitude,
                                        int startYear, int endYear, String... parameters) {
        validateLocation(latitude, longitude);
        String params = validateParameters(parameters);
        if (endYear < startYear) {
            throw new IllegalArgumentException("endYear " + endYear + " is before startYear " + startYear);
        }
        if (startYear < EARLIEST_DATE.getYear()) {
            throw new IllegalArgumentException("POWER data starts in " + EARLIEST_DATE.getYear() + "; got " + startYear);
        }
        URI uri = buildUri("monthly", latitude, longitude,
                String.valueOf(startYear), String.valueOf(endYear), params);
        String cacheKey = cacheKey("monthly", latitude, longitude,
                String.valueOf(startYear), String.valueOf(endYear), params);
        boolean cacheable = endYear < today().getYear();
        return PowerJsonParser.parseMonthly(fetch(uri, cacheKey, cacheable));
    }

    // ------------------------------------------------------------- internals

    URI buildUri(String temporal, double lat, double lon, String start, String end, String params) {
        String query = "parameters=" + URLEncoder.encode(params, StandardCharsets.UTF_8).replace("%2C", ",")
                + "&community=" + community.queryValue()
                + "&longitude=" + coord(lon)
                + "&latitude=" + coord(lat)
                + "&start=" + start
                + "&end=" + end
                + "&format=json"
                + "&units=metric";
        return URI.create(baseUrl + "/" + temporal + "/point?" + query);
    }

    private String fetch(URI uri, String cacheKey, boolean cacheable) {
        Path cacheFile = cacheDir == null ? null : cacheDir.resolve(cacheKey);
        if (cacheFile != null && cacheable && Files.isRegularFile(cacheFile)) {
            try {
                return Files.readString(cacheFile);
            } catch (IOException e) {
                // unreadable cache entry: fall through and fetch again
            }
        }

        String body = getWithRetries(uri);

        if (cacheFile != null && cacheable) {
            try {
                Files.createDirectories(cacheDir);
                Path tmp = Files.createTempFile(cacheDir, cacheKey, ".tmp");
                Files.writeString(tmp, body);
                Files.move(tmp, cacheFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                // caching is best-effort; the data is still returned
            }
        }
        return body;
    }

    private String getWithRetries(URI uri) {
        Duration backoff = initialBackoff;
        for (int attempt = 0; ; attempt++) {
            HttpResult res;
            try {
                res = transport.get(uri);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new PowerApiException("Interrupted while calling POWER", -1, e);
            } catch (IOException e) {
                if (attempt >= maxRetries) {
                    throw new PowerApiException("Network error calling " + uri + ": " + e.getMessage(), -1, e);
                }
                pause(backoff);
                backoff = backoff.multipliedBy(2);
                continue;
            }

            if (res.status() == 200) return res.body();

            boolean retryable = res.status() == 429 || res.status() >= 500;
            if (!retryable || attempt >= maxRetries) {
                throw new PowerApiException(describeError(res), res.status());
            }
            Duration wait = res.retryAfterSeconds().isPresent()
                    ? Duration.ofSeconds(res.retryAfterSeconds().getAsLong())
                    : backoff;
            pause(wait);
            backoff = backoff.multipliedBy(2);
        }
    }

    private void pause(Duration d) {
        try {
            sleeper.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PowerApiException("Interrupted while waiting to retry", -1, e);
        }
    }

    private static String describeError(HttpResult res) {
        String hint = switch (res.status()) {
            case 422 -> " (POWER rejected the request: check parameter names, dates and coordinates)";
            case 429 -> " (rate limited: too many requests, turn on the cache or slow down)";
            default -> "";
        };
        String body = res.body() == null ? "" : res.body();
        if (body.length() > 1000) body = body.substring(0, 1000) + "...";
        return "POWER API returned HTTP " + res.status() + hint + ": " + body;
    }

    private static void validateLocation(double lat, double lon) {
        if (!(lat >= -90 && lat <= 90)) throw new IllegalArgumentException("latitude must be -90..90, got " + lat);
        if (!(lon >= -180 && lon <= 180)) throw new IllegalArgumentException("longitude must be -180..180, got " + lon);
    }

    private static String validateParameters(String... parameters) {
        if (parameters == null || parameters.length == 0) {
            throw new IllegalArgumentException("At least one parameter is required, e.g. Parameters.T2M");
        }
        List<String> cleaned = Arrays.stream(parameters)
                .map(p -> p == null ? "" : p.trim().toUpperCase(Locale.ROOT))
                .filter(p -> !p.isEmpty())
                .distinct()
                .collect(Collectors.toList());
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Parameter names were blank");
        if (cleaned.size() > MAX_PARAMETERS) {
            throw new IllegalArgumentException("POWER allows at most " + MAX_PARAMETERS
                    + " parameters per request; got " + cleaned.size());
        }
        return String.join(",", cleaned);
    }

    /** Locale.ROOT so a machine set to e.g. German doesn't write "51,38". */
    private static String coord(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    private String cacheKey(String temporal, double lat, double lon, String start, String end, String params) {
        return String.join("_", temporal, community.queryValue(), coord(lat), coord(lon), start, end,
                params.replace(',', '-')) + ".json";
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static Transport defaultTransport(Duration timeout) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return uri -> {
            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(timeout)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            OptionalLong retryAfter = resp.headers().firstValue("Retry-After")
                    .flatMap(v -> {
                        try {
                            return java.util.Optional.of(Long.parseLong(v.trim()));
                        } catch (NumberFormatException e) {
                            return java.util.Optional.empty();
                        }
                    })
                    .map(OptionalLong::of).orElse(OptionalLong.empty());
            return new HttpResult(resp.statusCode(), resp.body(), retryAfter);
        };
    }

    // --------------------------------------------------------------- builder

    public static final class Builder {
        private String baseUrl = DEFAULT_BASE_URL;
        private Community community = Community.AG;
        private Path cacheDir;
        private Duration timeout = Duration.ofSeconds(60);
        private int maxRetries = 3;
        private Duration initialBackoff = Duration.ofSeconds(2);
        private Transport transport;
        private Sleeper sleeper = d -> Thread.sleep(d.toMillis());
        private Clock clock = Clock.systemDefaultZone();

        private Builder() {}

        /** Defaults to AG (agroclimatology). */
        public Builder community(Community community) {
            this.community = java.util.Objects.requireNonNull(community);
            return this;
        }

        /** Save responses as JSON files here and reuse them. Off by default. */
        public Builder cacheDirectory(Path dir) {
            this.cacheDir = dir;
            return this;
        }

        /** Per-request timeout; POWER can be slow for long daily ranges. Default 60 s. */
        public Builder timeout(Duration timeout) {
            this.timeout = java.util.Objects.requireNonNull(timeout);
            return this;
        }

        /** Retries after the first attempt for 429/5xx/network errors. Default 3. */
        public Builder maxRetries(int maxRetries) {
            if (maxRetries < 0) throw new IllegalArgumentException("maxRetries must be >= 0");
            this.maxRetries = maxRetries;
            return this;
        }

        /** Wait before the first retry; doubles each time. Default 2 s. */
        public Builder initialBackoff(Duration backoff) {
            this.initialBackoff = java.util.Objects.requireNonNull(backoff);
            return this;
        }

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = java.util.Objects.requireNonNull(baseUrl);
            return this;
        }

        Builder transport(Transport transport) {
            this.transport = transport;
            return this;
        }

        Builder sleeper(Sleeper sleeper) {
            this.sleeper = sleeper;
            return this;
        }

        Builder clock(Clock clock) {
            this.clock = clock;
            return this;
        }

        public PowerClient build() {
            return new PowerClient(this);
        }
    }
}
