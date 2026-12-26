package de.bushnaq.abdalla.economy.people;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Stress tests for whole worlds. A disaster happens after half of the time in every place at once. */
final class WorldStress {
    record Experiment(String name, Consumer<PeopleParams> setup, Consumer<World> event, int months, Consumer<World> end) {
        Experiment(String name, Consumer<PeopleParams> setup) {
            this(name, setup, w -> {}, 0, w -> {});
        }
    }

    /** people of the smallest place, sums and averages of all places; "after" are the ten years after the disaster */
    record Run(int people, int smallest, double unemployment, double worstYear, int starvedEarly, int starved, int starvedAfter, int hungry, double richest, double ships, double fewestShips, double quietest) {}

    static final List<Experiment> EXPERIMENTS = List.of(//
            new Experiment("normal", p -> {}), //
            new Experiment("start prices x4", p -> p.startPriceFactor = 4), //
            new Experiment("start prices /4", p -> p.startPriceFactor = 0.25), //
            new Experiment("farms produce -30%", p -> p.farmOutput *= 0.7), //
            new Experiment("no food aid", p -> p.foodAid = false), //
            new Experiment("no trade for 5 years", p -> {}, w -> w.blockade = true, 60, w -> w.blockade = false), //
            new Experiment("half harvest everywhere", p -> {}, all(e -> e.setHarvest(0.5)), 1, w -> {}), //
            new Experiment("half businesses gone", p -> {}, all(e -> e.crash(0.5)), 1, w -> {}), //
            new Experiment("no loans for 1 year", p -> {}, all(e -> e.setLending(false)), 12, all(e -> e.setLending(true))));

    /** One rule less each time, to see which ones we really need. Half of the places lose half of a harvest after half of the time. */
    static final List<Experiment> WITHOUT = List.of(//
            without("nothing, all rules on", p -> {}), //
            without("food aid", p -> p.foodAid = false), //
            without("affordable children", p -> {
                p.adaptingParents  = false;
                p.affordableFoodShare = p.highestFoodShare = 100;
            }), //
            without("adapting parents", p -> p.adaptingParents = false), //
            without("factories, banks, trade", p -> p.factories = false), //
            without("bank reserves", p -> p.reserves = 0.05), //
            without("limit for one borrower", p -> p.largestLoan = 1000), //
            without("building time", p -> p.slowestBuilding = 1000), //
            without("small first farms", p -> p.smallestStart = 14), //
            without("careful prices", p -> p.maxPriceStep = p.scarcityPriceStep = 1), //
            without("slow wage cuts", p -> {
                p.maxWageCut          = 0.03;
                p.monthsBeforeWageCut = 1;
            }), //
            without("limited attention", p -> p.limitedAttention = false), //
            without("shares", p -> p.shares = false), //
            without("reacting government", p -> p.government = false), //
            without("spending on variety", p -> p.variety = false), //
            without("regular farm", p -> p.regularFarms = false), //
            without("regular workshops", p -> p.regularWorkshops = 0), //
            without("more than one of them", p -> p.regularWorkshops = 1), //
            without("trade", p -> p.trade = false), //
            without("luxuries", p -> p.luxuries = false), //
            without("ships with many sellers", p -> p.manySuppliers = false), //
            without("fast ships (100 days)", p -> p.longestTravel = 100), //
            without("different skills", p -> p.skillSpread = 0));

    private static Experiment without(String rule, Consumer<PeopleParams> setup) {
        return new Experiment(rule, setup, w -> {
            for (int i = 0; i < w.places.size(); i += 2)
                w.places.get(i).setHarvest(0.5);
        }, 1, w -> {});
    }

    /** the same in a hard world: farms always produce 30% less, and half of all businesses close after half of the time */
    static List<Experiment> hard(List<Experiment> experiments) {
        return experiments.stream().map(x -> new Experiment(x.name, x.setup.andThen(p -> p.farmOutput *= 0.7), all(e -> e.crash(0.5)), 1, w -> {})).toList();
    }

    private static Consumer<World> all(Consumer<PeopleEconomy> action) {
        return w -> w.places.forEach(action);
    }

    static Run run(Experiment x, int seed, int years) {
        World  w            = new World(x.setup, seed);
        int    middle       = years / 2 * 12;
        int    starvedEarly = 0, starved = 0, after = 0, hungry = 0, people = 0, smallest = 0;
        double unemployment = 0, worst = 0, year = 0, richest = 0, ships = 0, fewest = Double.MAX_VALUE, bought = 0, quietest = Double.MAX_VALUE;
        int    n            = 0;
        for (int m = 0; m < years * 12; m++) {
            List<PeopleStats> stats = w.advanceMonth();
            // after the harvest of the new year is known
            if (m == middle)
                x.event.accept(w);
            if (m == middle + x.months)
                x.end.accept(w);
            people   = stats.stream().mapToInt(PeopleStats::people).sum();
            smallest = stats.stream().mapToInt(PeopleStats::people).min().orElse(0);
            int dead = stats.stream().mapToInt(PeopleStats::starved).sum();
            if (m < 240) {
                starvedEarly += dead;
                continue;
            }
            n++;
            starved += dead;
            if (m >= middle && m < middle + 120)
                after += dead;
            hungry += stats.stream().mapToInt(PeopleStats::hungry).sum();
            double jobless = stats.stream().mapToDouble(PeopleStats::unemployment).average().orElse(0);
            unemployment += jobless;
            year += jobless / 12;
            richest += stats.stream().mapToDouble(PeopleStats::richest).average().orElse(0);
            ships += w.ships();
            fewest = Math.min(fewest, w.ships());
            bought += stats.stream().mapToInt(PeopleStats::purchases).sum() / 12.0 / Math.max(1, people);
            if (m % 12 == 11) {
                worst    = Math.max(worst, year);
                quietest = Math.min(quietest, bought);
                year     = bought = 0;
            }
        }
        return new Run(people, smallest, unemployment / n, worst, starvedEarly, starved, after, hungry, richest / n, ships / n, fewest, quietest);
    }

    static void main(int seeds, int years, String only) {
        main(EXPERIMENTS, seeds, years, only);
    }

    static void main(List<Experiment> experiments, int seeds, int years, String only) {
        System.out.println(seeds + " worlds each, " + years + " years, from year 20 unless noted. A disaster starts in year " + years / 2 + ".");
        System.out.println("experiment                survived  people/place at the end (smallest) | jobless  worst year | starved before y20 / after, in the 10 years after the disaster (per world) | hungry  top1% | ships (fewest) | purchases/person/month in the quietest year");
        for (Experiment x : experiments) {
            if (!x.name.contains(only))
                continue;
            List<Run> r = IntStream.rangeClosed(1, seeds).parallel().mapToObj(i -> run(x, i, years)).toList();
            System.out.printf(Locale.ROOT, "%-25s %4d/%-4d %10.0f (%d) %20s %6.1f%% %9.1f%%  | %6.1f / %.1f, %.1f (%s) | %8.0f %5.0f%% | %5.1f (%.0f) | %.2f%n", x.name, r.stream().filter(a -> a.smallest >= 250).count(), seeds,
                    avg(r, a -> a.people / 6.0), r.stream().mapToInt(Run::smallest).min().orElse(0), "|", 100 * avg(r, Run::unemployment), 100 * r.stream().mapToDouble(Run::worstYear).max().orElse(0), avg(r, Run::starvedEarly), avg(r, Run::starved), avg(r, Run::starvedAfter),
                    r.stream().map(a -> "" + a.starvedAfter).collect(Collectors.joining(",")), avg(r, Run::hungry), 100 * avg(r, Run::richest), avg(r, Run::ships), r.stream().mapToDouble(Run::fewestShips).min().orElse(0), r.stream().mapToDouble(Run::quietest).min().orElse(0));
        }
    }

    private static double avg(List<Run> r, java.util.function.ToDoubleFunction<Run> value) {
        return r.stream().mapToDouble(value).average().orElse(0);
    }
}
