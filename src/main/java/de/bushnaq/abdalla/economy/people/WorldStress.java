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
    record Run(int people, int smallest, double unemployment, double worstYear, int starvedEarly, int starved, int starvedAfter, int hungry, double richest, double ships, double fewestShips, double quietest, int bankFailures, int bankruptcies, Prices early, Prices comforts, Owners owners, double richestAtEnd, Owners ownersAtEnd, Farms farms, double newJobs, double highestShare, Credit credit, double gini, double aided) {}

    /** comforts, prices in monthly wages: average, highest in any place, typical change in a month, and the share of jobs in workshops without a worker */
    record Prices(double average, double highest, double jump, double emptyJobs) {}

    /** averages of all places: businesses of the family that runs most of them, share of all workers who work for the largest employer, share of families that run a business */
    record Owners(double most, double largest, double families) {
        static Owners of(PeopleEconomy e) {
            int    most    = 0, owners = 0;
            double largest = 0, all = 0;
            for (Family f : e.families) {
                double workers = f.businesses.stream().mapToInt(b -> b.staff.size()).sum();
                most    = Math.max(most, f.businesses.size());
                largest = Math.max(largest, workers);
                all += workers;
                owners += f.businesses.isEmpty() ? 0 : 1;
            }
            return new Owners(most, largest / Math.max(1, all), owners / (double) Math.max(1, e.families.size()));
        }

        Owners plus(Owners o, double part) {
            return new Owners(most + o.most * part, largest + o.largest * part, families + o.families * part);
        }
    }

    /** averages of all places: number of farms, fewest in any place at any time, new farms per place and 10 years, yearly profit of one more job, months of food that a wage buys */
    record Farms(double number, double fewest, double founded, double yield, double foodPerWage) {}

    /** loans compared to the money that was not created by loans: average and highest in any place; largest fall of loans within a year; change of food price and wage per month */
    record Credit(double average, double highest, double crash, double interest, double foodJump, double wageJump) {}

    /** collects what happens to loans month by month */
    static final class CreditWatch {
        /** loans of every place in the last 12 months */
        private final double[][] loans;
        private final double[]   food, wage;
        private double           sum, highest, crash, interest, foodJumps, wageJumps;
        private int              n, months, changes;

        CreditWatch(int places) {
            loans = new double[places][12];
            food  = new double[places];
            wage  = new double[places];
        }

        /** once a month for all places */
        void add(List<PeopleStats> stats, List<Double> interests) {
            for (int i = 0; i < stats.size(); i++) {
                PeopleStats s     = stats.get(i);
                double      ratio = s.loans() / Math.max(1e-9, s.money() - s.loans());
                sum += ratio;
                highest = Math.max(highest, ratio);
                interest += interests.get(i);
                if (months >= 12 && loans[i][months % 12] > 0)
                    crash = Math.max(crash, 1 - s.loans() / loans[i][months % 12]);
                loans[i][months % 12] = s.loans();
                if (months > 0 && food[i] > 0 && wage[i] > 0) {
                    foodJumps += Math.abs(s.foodPrice() / food[i] - 1);
                    wageJumps += Math.abs(s.wage() / wage[i] - 1);
                    changes++;
                }
                food[i] = s.foodPrice();
                wage[i] = s.wage();
                n++;
            }
            months++;
        }

        Credit result() {
            return new Credit(sum / Math.max(1, n), highest, crash, interest / Math.max(1, n), foodJumps / Math.max(1, changes), wageJumps / Math.max(1, changes));
        }
    }

    /** collects what happens to farms month by month */
    static final class FarmWatch {
        /** newest business of every place that was already counted */
        private final int[] newest;
        private double      number, fewest = Double.MAX_VALUE, founded, yield, food;
        private int         n;

        FarmWatch(int places) {
            newest = new int[places];
            java.util.Arrays.fill(newest, -1);
        }

        void add(PeopleEconomy e) {
            int    farms = 0, last = newest[e.place];
            double sum   = 0;
            for (Business b : e.businesses) {
                newest[e.place] = Math.max(newest[e.place], b.id);
                if (!b.farm)
                    continue;
                farms++;
                sum += e.finance == null ? 0 : e.finance.returnOn(b);
                founded += last >= 0 && b.id > last ? 1 : 0;
            }
            n++;
            number += farms;
            fewest = Math.min(fewest, farms);
            yield += sum / Math.max(1, farms);
            food += e.averageWage() / Math.max(1e-9, e.foodPrice);
        }

        Farms result() {
            return new Farms(number / Math.max(1, n), fewest, founded * 120 / Math.max(1, n), yield / Math.max(1, n), food / Math.max(1, n));
        }
    }

    /** collects the prices of comforts month by month */
    static final class PriceWatch {
        private final double[] last;
        private double         sum, highest, jumps, empty;
        private int            n, changes;

        PriceWatch(int places) {
            last = new double[places];
        }

        void add(int place, MarketWatch m) {
            if (m.workers() < 1 || m.wage() <= 0)
                return;
            double price = m.average() / m.wage();
            sum += price;
            highest = Math.max(highest, price);
            empty += Math.max(0, 1 - m.workers() / Math.max(1e-9, m.jobs()));
            n++;
            if (last[place] > 0) {
                jumps += Math.abs(m.average() / last[place] - 1);
                changes++;
            }
            last[place] = m.average();
        }

        Prices result() {
            return new Prices(sum / Math.max(1, n), highest, jumps / Math.max(1, changes), empty / Math.max(1, n));
        }
    }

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
            without("limit for one borrower", p -> p.largestLoan = 1000), //
            without("shared loans", p -> p.sharedLoans = false), //
            without("both rules for large loans", p -> {
                p.largestLoan = 1000;
                p.sharedLoans = false;
            }), //
            without("building time", p -> p.slowestBuilding = 1000), //
            without("small first businesses", p -> p.smallestStart = 14), //
            without("careful prices", p -> p.maxPriceStep = p.scarcityPriceStep = 1), //
            without("slow wage cuts", p -> {
                p.maxWageCut          = 0.03;
                p.monthsBeforeWageCut = 1;
            }), //
            without("shares", p -> p.shares = false), //
            without("spending on variety", p -> p.variety = false), //
            without("regular farm", p -> p.regularFarms = false), //
            without("trade", p -> p.trade = false), //
            without("luxuries", p -> p.luxuries = false), //
            without("ships with many sellers", p -> p.manySuppliers = false), //
            without("trips only with cargo", p -> p.onlyWithCargo = false), //
            without("counting other buyers", p -> p.knowBuyers = false), //
            without("both rules against empty trips", p -> p.onlyWithCargo = p.knowBuyers = false), //
            without("fast ships (100 days)", p -> p.longestTravel = 100), //
            without("own days", p -> p.ownDays = false), //
            without("different skills", p -> p.skillSpread = 0), //
            without("fields that stay", p -> p.fieldsStay = false), //
            without("harvest in the price", p -> p.harvestInPrice = false), //
            without("families at the start", p -> p.startFamilies = false), //
            without("families, food aid", p -> p.startFamilies = p.foodAid = false));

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

    /** one number to compare, and whether more of it is bad */
    private record Measure(String name, java.util.function.ToDoubleFunction<Run> value) {}

    private static final List<Measure> MEASURES = List.of(//
            new Measure("places too small or dead", r -> r.smallest < 250 ? 1 : 0), //
            new Measure("worlds with over 10 starved", r -> r.starved > 10 ? 1 : 0), //
            new Measure("starved", Run::starved), //
            new Measure("people at the end", Run::people), //
            new Measure("unemployment %", r -> 100 * r.unemployment), //
            new Measure("worst year %", r -> 100 * r.worstYear), //
            new Measure("new jobs/person and year", Run::newJobs), //
            new Measure("richest 1% own %", r -> 100 * r.richest), //
            new Measure("  in the last 50 years %", r -> 100 * r.richestAtEnd), //
            new Measure("  highest in one place %", r -> 100 * r.highestShare), //
            new Measure("gini of wealth", Run::gini), //
            new Measure("need food aid %", r -> 100 * r.aided), //
            new Measure("ships", Run::ships), //
            new Measure("purchases, quietest year", Run::quietest), //
            new Measure("bank customers lost money", Run::bankFailures), //
            new Measure("bankrupt businesses", Run::bankruptcies), //
            new Measure("loans per original money", r -> r.credit.average), //
            new Measure("  highest in one place", r -> r.credit.highest), //
            new Measure("  largest fall in a year %", r -> 100 * r.credit.crash), //
            new Measure("  interest per year %", r -> 100 * r.credit.interest), //
            new Measure("  food price, change/month %", r -> 100 * r.credit.foodJump), //
            new Measure("  wage, change per month %", r -> 100 * r.credit.wageJump), //
            new Measure("businesses, biggest owner", r -> r.owners.most), //
            new Measure("  in the last 50 years", r -> r.ownersAtEnd.most), //
            new Measure("  works for biggest, %", r -> 100 * r.owners.largest), //
            new Measure("  families that own one, %", r -> 100 * r.owners.families), //
            new Measure("farms", r -> r.farms.number), //
            new Measure("  fewest in one place", r -> r.farms.fewest), //
            new Measure("  founded in 10 years", r -> r.farms.founded), //
            new Measure("  profit of a new job, %/year", r -> 100 * r.farms.yield), //
            new Measure("  a wage buys food, months", r -> r.farms.foodPerWage), //
            new Measure("comforts: price in wages", r -> r.comforts.average), //
            new Measure("  highest price", r -> r.comforts.highest), //
            new Measure("  change per month %", r -> 100 * r.comforts.jump), //
            new Measure("  empty jobs %", r -> 100 * r.comforts.emptyJobs), //
            new Measure("before y20: starved", Run::starvedEarly), //
            new Measure("  price in wages", r -> r.early.average), //
            new Measure("  highest price", r -> r.early.highest), //
            new Measure("  change per month %", r -> 100 * r.early.jump), //
            new Measure("  empty jobs %", r -> 100 * r.early.emptyJobs));

    /** the same worlds with and without a rule, in the mild and in the hard round; a difference counts if it is more than twice its error */
    static void compare(int seeds, int years, String rule, String round) {
        for (boolean hard : new boolean[]{false, true}) {
            if (!round.isEmpty() && hard != round.equals("hard"))
                continue;
            List<Experiment> list = hard ? hard(WITHOUT) : WITHOUT;
            Experiment       off  = list.stream().filter(x -> x.name.equals(rule)).findFirst().orElseThrow(() -> new IllegalArgumentException("unknown rule " + rule));
            List<List<Run>>  runs = IntStream.range(0, 2 * seeds).parallel().mapToObj(i -> run(i % 2 == 0 ? list.getFirst() : off, 1 + i / 2, years)).collect(Collectors.collectingAndThen(Collectors.toList(),
                    all -> List.of(IntStream.range(0, seeds).mapToObj(i -> all.get(2 * i)).toList(), IntStream.range(0, seeds).mapToObj(i -> all.get(2 * i + 1)).toList())));
            System.out.printf("%n%s round, %d worlds x %d years, per world      with    without: %s%n", hard ? "hard" : "mild", seeds, years, rule);
            for (Measure m : MEASURES) {
                double[] a     = runs.get(0).stream().mapToDouble(m.value).toArray(), b = runs.get(1).stream().mapToDouble(m.value).toArray();
                double   error = Math.sqrt((variance(a) + variance(b)) / seeds), diff = mean(b) - mean(a);
                System.out.printf(Locale.ROOT, "  %-28s %18.2f %10.2f   difference %8.2f +- %.2f %s%n", m.name, mean(a), mean(b), diff, error, Math.abs(diff) > 2 * error ? "<-- more than chance" : "");
            }
        }
    }

    /** all measures of these worlds, one line each, to compare two versions of the program with {@link #compareFiles} */
    static List<String> measure(int seeds, int years, boolean hard) {
        Experiment normal = (hard ? hard(WITHOUT) : WITHOUT).getFirst();
        double[][] all    = IntStream.rangeClosed(1, seeds).parallel().mapToObj(seed -> {
            Run r = run(normal, seed, years);
            return MEASURES.stream().mapToDouble(m -> m.value.applyAsDouble(r)).toArray();
        }).toArray(double[][]::new);
        return IntStream.range(0, MEASURES.size()).mapToObj(i -> MEASURES.get(i).name + ";" + java.util.Arrays.stream(all).map(a -> "" + a[i]).collect(Collectors.joining(";"))).toList();
    }

    /** differences between two results of {@link #measure}, a difference counts if it is more than twice its error */
    static List<String> compareFiles(List<String> before, List<String> after) {
        return IntStream.range(0, before.size()).mapToObj(i -> {
            double[] a     = numbers(before.get(i)), b = numbers(after.get(i));
            double   error = Math.sqrt(variance(a) / a.length + variance(b) / b.length), diff = mean(b) - mean(a);
            return String.format(Locale.ROOT, "  %-28s %10.2f %10.2f   difference %8.2f +- %.2f %s", before.get(i).split(";")[0], mean(a), mean(b), diff, error, Math.abs(diff) > 2 * error ? "<-- more than chance" : "");
        }).toList();
    }

    private static double[] numbers(String line) {
        return java.util.Arrays.stream(line.split(";")).skip(1).mapToDouble(Double::parseDouble).toArray();
    }

    /** @return what switches this rule off */
    static java.util.function.Consumer<PeopleParams> without(String rule) {
        return WITHOUT.stream().filter(x -> x.name.equals(rule)).findFirst().orElseThrow(() -> new IllegalArgumentException("unknown rule " + rule)).setup;
    }

    /** every famine with more than 10 dead in the hard round and what its place looked like, from 24 months before to 12 months after the first death */
    static List<FamineWatch> famines(int seeds, int years, java.util.function.Consumer<PeopleParams> setup, boolean hard) {
        return IntStream.rangeClosed(1, seeds).parallel().mapToObj(seed -> {
            World       w     = new World(p -> {
                if (hard)
                    p.farmOutput *= 0.7;
                setup.accept(p);
            }, seed);
            FamineWatch watch = new FamineWatch(w.places.size());
            for (int m = 0; m < years * 12; m++) {
                List<PeopleStats> stats = w.advanceMonth();
                watch.add(w, stats, w.places.stream().mapToDouble(e -> e.importedFood).toArray());
                if (hard && m == years / 2 * 12)
                    w.places.forEach(e -> e.crash(0.5));
            }
            return watch;
        }).toList();
    }

    static double mean(double[] x) {
        return java.util.Arrays.stream(x).average().orElse(0);
    }

    static double variance(double[] x) {
        double mean = mean(x);
        return java.util.Arrays.stream(x).map(v -> (v - mean) * (v - mean)).sum() / Math.max(1, x.length - 1);
    }

    static Run run(Experiment x, int seed, int years) {
        World  w            = new World(x.setup, seed);
        int    middle       = years / 2 * 12;
        int    starvedEarly = 0, starved = 0, after = 0, hungry = 0, people = 0, smallest = 0;
        double unemployment = 0, worst = 0, year = 0, richest = 0, ships = 0, fewest = Double.MAX_VALUE, bought = 0, quietest = Double.MAX_VALUE;
        int    n            = 0, failures = 0, bankrupt = 0;
        PriceWatch early = new PriceWatch(w.places.size()), later = new PriceWatch(w.places.size());
        FarmWatch farms = new FarmWatch(w.places.size());
        CreditWatch credit = new CreditWatch(w.places.size());
        double newJobs = 0, highest = 0, gini = 0, aided = 0;
        Owners owners = new Owners(0, 0, 0), atEnd = owners;
        double richestAtEnd = 0;
        int    last = Math.min(600, years * 12 - 240);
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
            for (PeopleEconomy e : w.places)
                (m < 240 ? early : later).add(e.place, MarketWatch.of(e, Trader.COMFORT));
            if (m < 240) {
                starvedEarly += dead;
                continue;
            }
            n++;
            w.places.forEach(farms::add);
            for (PeopleEconomy e : w.places)
                owners = owners.plus(Owners.of(e), 1.0 / w.places.size() / Math.max(1, years * 12 - 240));
            if (m >= years * 12 - last) {
                for (PeopleEconomy e : w.places)
                    atEnd = atEnd.plus(Owners.of(e), 1.0 / w.places.size() / last);
                richestAtEnd += stats.stream().mapToDouble(PeopleStats::richest).average().orElse(0) / last;
            }
            credit.add(stats, w.places.stream().map(e -> e.finance == null ? 0.0 : e.finance.interest).toList());
            for (PeopleStats s : stats) {
                double part = 1.0 / stats.size() / (years * 12 - 240);
                highest = Math.max(highest, s.richest());
                gini += s.gini() * part;
                aided += s.aided() * part;
            }
            newJobs += 12.0 * stats.stream().mapToInt(PeopleStats::hired).sum() / Math.max(1, people);
            failures += stats.stream().mapToInt(PeopleStats::bankFailures).sum();
            bankrupt += stats.stream().mapToInt(PeopleStats::bankruptcies).sum();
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
        return new Run(people, smallest, unemployment / n, worst, starvedEarly, starved, after, hungry, richest / n, ships / n, fewest, quietest, failures, bankrupt, early.result(), later.result(), owners, richestAtEnd, atEnd, farms.result(), newJobs / n, highest, credit.result(), gini, aided);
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
