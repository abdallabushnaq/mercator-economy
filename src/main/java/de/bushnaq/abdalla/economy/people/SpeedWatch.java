package de.bushnaq.abdalla.economy.people;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * How long a month takes in worlds of different size, and how much of it is trade. Places keep their usual distance, so larger worlds are wider.
 * @param longestDay milliseconds of the day of the month with the most to calculate, on average
 */
record SpeedWatch(int places, int people, int ships, double millisPerMonth, double tradeMillis, double longestDay, double microsPerPerson, double unemployment, int starved, double luxuriesPerPerson, Map<String, Double> steps) {
    /** more places on a larger map, neighbours are as far away as usual */
    static Consumer<PeopleParams> size(int places) {
        return p -> {
            p.places        = places;
            p.longestTravel = (int) Math.round(p.longestTravel * Math.sqrt(places / 6.0));
        };
    }

    /** larger places start with more businesses and banks too */
    static Consumer<PeopleParams> size(int places, int people) {
        return size(places).andThen(p -> {
            double factor = people / (double) p.startPeople;
            p.startPeople     = people;
            p.farms           = Math.max(1, (int) Math.round(p.farms * factor));
            p.workshops       = Math.max(1, (int) Math.round(p.workshops * factor));
            p.luxuryWorkshops = Math.max(1, (int) Math.round(p.luxuryWorkshops * factor));
            p.banks           = Math.max(1, (int) Math.round(p.banks * factor));
        });
    }

    /** the years before "from" are not measured, there are few ships at the start */
    static SpeedWatch of(int places, int seed, int from, int years, Consumer<PeopleParams> setup) {
        World w       = new World(size(places).andThen(setup), seed);
        int   starved = 0, n = years * 12;
        for (int m = 0; m < from * 12; m++)
            starved += w.advanceMonth().stream().mapToInt(PeopleStats::starved).sum();
        Map<String, Long> before0 = steps(w);
        long   start = System.nanoTime(), trade = w.tradeNanos;
        double[] days = new double[World.DAYS];
        double persons = 0, jobless = 0, luxuries = 0;
        for (int m = 0; m < n; m++) {
            // the last day is part of advanceMonth
            for (int d = 0; d < World.DAYS - 1; d++) {
                long before = System.nanoTime();
                w.advanceDay();
                days[d] += System.nanoTime() - before;
            }
            long              before = System.nanoTime();
            List<PeopleStats> stats  = w.advanceMonth();
            days[World.DAYS - 1] += System.nanoTime() - before;
            starved += stats.stream().mapToInt(PeopleStats::starved).sum();
            persons += stats.stream().mapToInt(PeopleStats::people).sum();
            jobless += stats.stream().mapToDouble(PeopleStats::unemployment).average().orElse(0) / n;
            luxuries += w.luxuriesMoved;
        }
        double nanos = System.nanoTime() - start;
        Map<String, Double> share = new TreeMap<>();
        steps(w).forEach((k, v) -> share.put(k, (v - before0.getOrDefault(k, 0L)) / nanos));
        return new SpeedWatch(places, w.places.stream().mapToInt(e -> e.people.size()).sum(), w.ships(), nanos / n / 1e6, (w.tradeNanos - trade) / 1e6 / n, java.util.Arrays.stream(days).max().orElse(0) / n / 1e6, nanos / 1e3 / persons, jobless, starved, luxuries / persons, share);
    }

    private static Map<String, Long> steps(World w) {
        Map<String, Long> sum = new TreeMap<>();
        for (PeopleEconomy e : w.places)
            e.stepNanos.forEach((k, v) -> sum.merge(k, v, Long::sum));
        return sum;
    }

    /** where the time goes, largest part first */
    String details() {
        StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "  trade between places %.0f%%", 100 * tradeMillis / millisPerMonth));
        steps.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).forEach(s -> b.append(String.format(Locale.ROOT, ", %s %.0f%%", s.getKey(), 100 * s.getValue())));
        return b.toString();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%4d places %7d people %5d ships | month %8.1f ms, trade %8.1f ms (%2.0f%%), longest day %6.1f ms, %6.2f us per person | jobless %4.1f%%, starved %d, luxuries from ships per person and month %.3f", places, people, ships, millisPerMonth, tradeMillis,
                100 * tradeMillis / millisPerMonth, longestDay, microsPerPerson, 100 * unemployment, starved, luxuriesPerPerson);
    }
}
