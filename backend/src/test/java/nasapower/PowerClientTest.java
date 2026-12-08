package nasapower;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** fake transport for offline tests */
class PowerClientTest {

    static final String MONTHLY_JSON = """
            {
              "type": "Feature",
              "geometry": { "type": "Point", "coordinates": [36.8543, -2.4188, 1123.45] },
              "properties": { "parameter": {
                "T2M":         { "202001": 21.5, "202002": 22.1, "202003": -999, "202013": 21.9 },
                "PRECTOTCORR": { "202001": 3.2,  "202002": 1.1,  "202003": 4.0,  "202013": 2.7 }
              }},
              "header": { "title": "NASA/POWER", "fill_value": -999 },
              "messages": [],
              "parameters": {
                "T2M": { "units": "C", "longname": "Temperature at 2 Meters" },
                "PRECTOTCORR": { "units": "mm/day", "longname": "Precipitation Corrected" }
              }
            }
            """;

    static final class FakeTransport implements PowerClient.Transport {
        final List<URI> requests = new ArrayList<>();
        final Deque<PowerClient.HttpResult> queued = new ArrayDeque<>();
        boolean echoDaily;

        @Override
        public PowerClient.HttpResult get(URI uri) {
            requests.add(uri);
            if (!queued.isEmpty())
                return queued.poll();
            if (echoDaily)
                return ok(dailyJsonFor(uri));
            return ok(MONTHLY_JSON);
        }
    }

    static PowerClient.HttpResult ok(String body) {
        return new PowerClient.HttpResult(200, body, OptionalLong.empty());
    }

    static PowerClient.HttpResult status(int code) {
        return new PowerClient.HttpResult(code, "{\"messages\":[\"nope\"]}", OptionalLong.empty());
    }

    static String param(URI uri, String name) {
        Matcher m = Pattern.compile("[?&]" + name + "=([^&]*)")
                .matcher(uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        return m.find() ? m.group(1) : null;
    }

    /** Daily JSON with T2M */
    static String dailyJsonFor(URI uri) {
        DateTimeFormatter f = DateTimeFormatter.BASIC_ISO_DATE;
        LocalDate start = LocalDate.parse(param(uri, "start"), f);
        LocalDate end = LocalDate.parse(param(uri, "end"), f);
        StringBuilder sb = new StringBuilder();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (sb.length() > 0)
                sb.append(',');
            sb.append('"').append(d.format(f)).append("\":").append(d.getDayOfMonth());
        }
        return "{\"geometry\":{\"coordinates\":[0,0,10]},\"properties\":{\"parameter\":{\"T2M\":{"
                + sb + "}}},\"header\":{\"fill_value\":-999}}";
    }

    static PowerClient.Builder client(FakeTransport t) {
        return PowerClient.builder().transport(t).sleeper(d -> {
        }).clock(Clock.fixed(java.time.Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC));
    }

    // ------------------------------------------------------------- parsing

    @Test
    void monthlyParsesValuesSkipsFillAndSeparatesAnnual() {
        FakeTransport t = new FakeTransport();
        PowerData<YearMonth> d =
                client(t).build().monthly(-2.41875, 36.85425, 2020, 2020, "T2M", "PRECTOTCORR");

        assertEquals(21.5, d.get("T2M", YearMonth.of(2020, 1)).getAsDouble());
        assertTrue(d.get("T2M", YearMonth.of(2020, 3)).isEmpty(), "-999 should be dropped");
        assertEquals(4.0, d.get("PRECTOTCORR", YearMonth.of(2020, 3)).getAsDouble());
        assertEquals(21.9, d.annual("T2M").get(2020));
        assertFalse(d.series("T2M").containsKey(YearMonth.of(2020, 12)), "month 13 isn't a month");

        assertEquals(1123.45, d.elevationMetres(), 1e-9);
        assertEquals(-2.4188, d.latitude(), 1e-9);
        assertEquals("mm/day", d.info("PRECTOTCORR").units());

        // March is missing T2M so it isn't a complete row
        var rows = d.completeRows();
        assertEquals(List.of(YearMonth.of(2020, 1), YearMonth.of(2020, 2)),
                rows.stream().map(PowerData.Row::time).toList());
        assertEquals(3.2, rows.get(0).get("PRECTOTCORR"));
    }

    @Test
    void buildsTheExpectedUrl() {
        FakeTransport t = new FakeTransport();
        client(t).build().monthly(-2.41875, 36.85425, 2020, 2025, "prectotcorr", "T2M", "T2M");
        URI uri = t.requests.get(0);
        assertEquals("/api/temporal/monthly/point", uri.getPath());
        assertEquals("PRECTOTCORR,T2M", param(uri, "parameters"), "upper-cased and de-duplicated");
        assertEquals("ag", param(uri, "community"));
        assertEquals("-2.4188", param(uri, "latitude"));
        assertEquals("36.8543", param(uri, "longitude"));
        assertEquals("2020", param(uri, "start"));
        assertEquals("2025", param(uri, "end"));
        assertEquals("json", param(uri, "format"));
    }

    @Test
    void coordinatesUseDotsEvenInCommaLocales() {
        java.util.Locale old = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY);
            FakeTransport t = new FakeTransport();
            client(t).build().monthly(51.38, -2.33, 2020, 2020, "T2M");
            assertEquals("51.3800", param(t.requests.get(0), "latitude"));
        } finally {
            java.util.Locale.setDefault(old);
        }
    }

    // --------------------------------------------------------- daily chunks

    @Test
    void longDailyRangesAreSplitAndMerged() {
        FakeTransport t = new FakeTransport();
        t.echoDaily = true;
        LocalDate start = LocalDate.of(2020, 1, 1), end = LocalDate.of(2022, 6, 30);
        PowerData<LocalDate> d = client(t).build().daily(51.38, -2.33, start, end, "T2M");

        assertEquals(3, t.requests.size(), "912 days -> 366 + 366 + 180");
        assertEquals("20200101", param(t.requests.get(0), "start"));
        assertEquals("20201231", param(t.requests.get(0), "end"));
        assertEquals("20210101", param(t.requests.get(1), "start"));
        assertEquals(start.datesUntil(end.plusDays(1)).count(), d.series("T2M").size(),
                "no gaps or overlaps");
        assertEquals(15.0, d.get("T2M", LocalDate.of(2021, 7, 15)).getAsDouble());
        assertEquals("/api/temporal/daily/point", t.requests.get(0).getPath());
    }

    @Test
    void shortDailyRangeIsOneRequest() {
        FakeTransport t = new FakeTransport();
        t.echoDaily = true;
        client(t).build().daily(0, 0, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "T2M"); // 366
                                                                                                    // days
        assertEquals(1, t.requests.size());
    }

    // -------------------------------------------------------------- retries

    @Test
    void retriesOn429ThenSucceeds() {
        FakeTransport t = new FakeTransport();
        t.queued.add(status(429));
        t.queued.add(status(503));
        List<Duration> waits = new ArrayList<>();
        PowerClient c = client(t).sleeper(waits::add).initialBackoff(Duration.ofSeconds(1)).build();

        c.monthly(0, 0, 2020, 2020, "T2M");
        assertEquals(3, t.requests.size());
        assertEquals(List.of(Duration.ofSeconds(1), Duration.ofSeconds(2)), waits);
    }

    @Test
    void honoursRetryAfter() {
        FakeTransport t = new FakeTransport();
        t.queued.add(new PowerClient.HttpResult(429, "", OptionalLong.of(7)));
        List<Duration> waits = new ArrayList<>();
        client(t).sleeper(waits::add).build().monthly(0, 0, 2020, 2020, "T2M");
        assertEquals(List.of(Duration.ofSeconds(7)), waits);
    }

    @Test
    void givesUpAfterMaxRetries() {
        FakeTransport t = new FakeTransport();
        for (int i = 0; i < 10; i++)
            t.queued.add(status(429));
        PowerApiException e = assertThrows(PowerApiException.class,
                () -> client(t).maxRetries(2).build().monthly(0, 0, 2020, 2020, "T2M"));
        assertEquals(429, e.statusCode());
        assertEquals(3, t.requests.size());
    }

    @Test
    void doesNotRetry422() {
        FakeTransport t = new FakeTransport();
        t.queued.add(status(422));
        PowerApiException e = assertThrows(PowerApiException.class,
                () -> client(t).build().monthly(0, 0, 2020, 2020, "NOT_A_PARAM"));
        assertEquals(422, e.statusCode());
        assertTrue(e.getMessage().contains("nope"), "error body is included");
        assertEquals(1, t.requests.size());
    }

    @Test
    void retriesNetworkErrors() {
        int[] calls = {0};
        PowerClient.Transport flaky = uri -> {
            if (calls[0]++ == 0)
                throw new IOException("connection reset");
            return ok(MONTHLY_JSON);
        };
        PowerClient c = PowerClient.builder().transport(flaky).sleeper(d -> {
        }).build();
        assertNotNull(c.monthly(0, 0, 2020, 2020, "T2M"));
        assertEquals(2, calls[0]);
    }

    // ---------------------------------------------------------------- cache

    @Test
    void cacheAvoidsSecondRequest(@TempDir Path dir) throws IOException {
        FakeTransport t = new FakeTransport();
        PowerClient c = client(t).cacheDirectory(dir).build();
        c.monthly(51.38, -2.33, 2020, 2020, "T2M");
        c.monthly(51.38, -2.33, 2020, 2020, "T2M");
        assertEquals(1, t.requests.size());
        try (var files = Files.list(dir)) {
            assertEquals(List.of("monthly_ag_51.3800_-2.3300_2020_2020_T2M.json"),
                    files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    void recentDailyDataIsNotCached(@TempDir Path dir) {
        FakeTransport t = new FakeTransport();
        t.echoDaily = true;
        PowerClient c = client(t).cacheDirectory(dir).build(); // "today" is 2026-11-28
        LocalDate s = LocalDate.of(2026, 11, 1), e = LocalDate.of(2026, 11, 20);
        c.daily(0, 0, s, e, "T2M");
        c.daily(0, 0, s, e, "T2M");
        assertEquals(2, t.requests.size(), "provisional data should be re-fetched");
    }

    @Test
    void errorsAreNotCached(@TempDir Path dir) {
        FakeTransport t = new FakeTransport();
        t.queued.add(status(422));
        PowerClient c = client(t).cacheDirectory(dir).build();
        assertThrows(PowerApiException.class, () -> c.monthly(0, 0, 2020, 2020, "T2M"));
        c.monthly(0, 0, 2020, 2020, "T2M");
        assertEquals(2, t.requests.size());
    }

    // ----------------------------------------------------------- validation

    @Test
    void rejectsBadInputBeforeCallingNasa() {
        FakeTransport t = new FakeTransport();
        PowerClient c = client(t).build();
        assertThrows(IllegalArgumentException.class, () -> c.monthly(91, 0, 2020, 2020, "T2M"));
        assertThrows(IllegalArgumentException.class, () -> c.monthly(0, 181, 2020, 2020, "T2M"));
        assertThrows(IllegalArgumentException.class, () -> c.monthly(0, 0, 2021, 2020, "T2M"));
        assertThrows(IllegalArgumentException.class, () -> c.monthly(0, 0, 1970, 2020, "T2M"));
        assertThrows(IllegalArgumentException.class, () -> c.monthly(0, 0, 2020, 2020));
        assertThrows(IllegalArgumentException.class,
                () -> c.monthly(0, 0, 2020, 2020, java.util.stream.IntStream.range(0, 21)
                        .mapToObj(i -> "P" + i).toArray(String[]::new)));
        assertThrows(IllegalArgumentException.class,
                () -> c.daily(0, 0, LocalDate.of(2020, 2, 1), LocalDate.of(2020, 1, 1), "T2M"));
        assertTrue(t.requests.isEmpty());
    }

    @Test
    void responseWithoutDataIsAnError() {
        FakeTransport t = new FakeTransport();
        t.queued.add(ok("{\"messages\":[\"No data\"],\"properties\":{}}"));
        assertThrows(PowerApiException.class,
                () -> client(t).build().monthly(0, 0, 2020, 2020, "T2M"));
    }
}
