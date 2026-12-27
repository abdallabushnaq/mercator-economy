package de.bushnaq.abdalla.economy.people;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** A place and everybody it knows lose half of a harvest at once: does food still arrive from farther away? Starved and imported food are sums of three years, in this region only. */
record RegionalFamine(int region, int people, int starved, double imported, int starvedElsewhere) {
    static RegionalFamine of(int places, int seed, int year, double harvest, Consumer<PeopleParams> setup) {
        World  w        = new World(SpeedWatch.size(places).andThen(setup), seed);
        int[]  region   = w.known(w.places.getFirst());
        int    starved  = 0, all = 0, people = 0;
        double imported = 0;
        for (int m = 0; m < (year + 3) * 12; m++) {
            List<PeopleStats> stats = w.advanceMonth();
            if (m < year * 12)
                continue;
            all += stats.stream().mapToInt(PeopleStats::starved).sum();
            for (int i : region) {
                if (m == year * 12) {
                    w.places.get(i).setHarvest(harvest);
                    people += stats.get(i).people();
                }
                starved += stats.get(i).starved();
                imported += w.places.get(i).importedFood;
            }
        }
        return new RegionalFamine(region.length, people, starved, imported, all - starved);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%d places with %d people lose their harvest: %d starved there, %d elsewhere, %.0f food arrived by ship", region, people, starved, starvedElsewhere, imported);
    }
}
