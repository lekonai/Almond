package nasapower;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;

/** Run this to check the client works from your machine (needs internet). */
public class Example {
        public static void main(String[] args) {
                PowerClient power = PowerClient.builder().cacheDirectory(Path.of("power-cache"))
                                .build();

                double lat = -2.41875, lon = 36.85425; // the location from Sabina's code

                // Monthly: rain, temperature, soil wetness
                PowerData<YearMonth> monthly = power.monthly(lat, lon, 2020, 2024,
                                Parameters.PRECTOTCORR, Parameters.T2M, Parameters.GWETTOP);

                System.out.printf("Grid cell elevation: %.0f m%n", monthly.elevationMetres());
                for (var row : monthly.completeRows()) {
                        System.out.printf(
                                        "%s  rain %.2f mm/day | temp %.1f °C | soil wetness %.2f%n",
                                        row.time(), row.get(Parameters.PRECTOTCORR),
                                        row.get(Parameters.T2M), row.get(Parameters.GWETTOP));
                }
                System.out.println("2023 annual mean temp: "
                                + monthly.annual(Parameters.T2M).get(2023));

                // Daily: a few weeks of min/max temperature
                PowerData<LocalDate> daily = power.daily(lat, lon, LocalDate.of(2024, 3, 1),
                                LocalDate.of(2024, 3, 14), Parameters.T2M_MIN, Parameters.T2M_MAX);

                var info = daily.info(Parameters.T2M_MAX);
                System.out.println(Parameters.T2M_MAX + " = " + (info == null ? "?"
                                : info.longName() + " (" + info.units() + ")"));
                daily.series(Parameters.T2M_MAX)
                                .forEach((day, v) -> System.out.println(day + "  " + v));
        }
}
