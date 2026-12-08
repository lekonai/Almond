# NASA POWER weather client

Gets real historical weather and soil data for any location, from [NASA POWER](https://power.larc.nasa.gov/). It's free and needs no API key.

## How to use it

### 1. Inject it into your class:

```java
@Inject PowerClient power;
```
Quarkus will fill it in for you, with caching pre set up, so don't create one yourself with `new` or `PowerClient.builder()`. Once you have `power`, it has two methods, `power.monthly(...)` and `power.daily(...)`.

### 2. Ask for data:  
Both methods take the location, the time range, then the weather values you want:

```java
var data = power.monthly(lat, lon, 2020, 2024, Parameters.T2M, Parameters.PRECTOTCORR);
var data = power.daily(lat, lon, startDate, endDate, Parameters.T2M_MAX);
```    
| Argument | Meaning |
|---|---|
| `51.38, -2.33` | Latitude and longitude of the farm |
| `2020, 2024` | **monthly:** first and last year (both included) |
| `LocalDate.of(...), LocalDate.of(...)` | **daily:** first and last day (both included) |
| `Parameters.T2M, ...` | Which values you want: one or more from the [table below](#parameters) |


### 3. Read it:

```java
for (var row : data.completeRows()) {
    row.time();                   // the month (YearMonth) or day (LocalDate)
    row.get(Parameters.T2M);      // the value
}
```

That covers most cases.

 
## Parameters
 
| Use | Meaning | Unit |
|---|---|---|
| `Parameters.T2M` | Average temperature | °C |
| `Parameters.T2M_MAX` / `T2M_MIN` | Highest / lowest temperature | °C |
| `Parameters.PRECTOTCORR` | Rainfall | mm per day |
| `Parameters.RH2M` | Humidity | % |
| `Parameters.WS2M` | Wind speed | m/s |
| `Parameters.ALLSKY_SFC_SW_DWN` | Sunlight | kWh/m²/day |
| `Parameters.GWETTOP` | Surface soil wetness | 0 (dry) to 1 (soaked) |
| `Parameters.GWETROOT` | Root-zone soil wetness | 0 to 1 |
| `Parameters.FROST_DAYS` | Frost days (monthly only) | days |
 
You can ask for ***up to 20 at once***. For monthly data, rainfall is the **daily average** for that month.
 
## Other ways to read results
 
| Call | Gives you |
|---|---|
| `data.completeRows()` | Every day or month that has all the values you asked for |
| `data.series(Parameters.T2M)` | All values for one parameter, by date |
| `data.get(Parameters.T2M, date)` | One value, or empty if missing |
| `data.annual(Parameters.T2M)` | Yearly averages (monthly only) |
 
## Important notes
 
- **Missing data is already removed.** You'll never see NASA's `-999` placeholder.
- **Responses are cached** in a `power-cache` folder, so the same request doesn't call NASA twice. Don't commit it. Delete it to get fresh data.
- **Errors:** bad input (e.g. latitude over 90) throws `IllegalArgumentException`, and NASA problems throw `PowerApiException`. Rate limits and short outages are retried automatically.
- **Nearby points give the same data** (NASA's grid is about 50 km), so use one location per farm.
- **To check it works on your computer,** run `Example.java`.
