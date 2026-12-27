package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Report;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/**
 * Usage:
 * <pre>
 * PeopleMain [seeds] [years]                         all experiments
 * PeopleMain trace [seed] [years]                    prints one economy every 5 years
 * PeopleMain debug [seed] [years] [experiment]       alarms with their history, and a report with charts
 * PeopleMain follow [seed] [business] [year] [years] one business month by month
 * </pre>
 */
public final class PeopleMain {
    static final int EVENT_YEAR = 100;

    record Experiment(String name, Consumer<PeopleParams> setup, Consumer<PeopleEconomy> event, Consumer<PeopleEconomy> eventEnd) {
        Experiment(String name, Consumer<PeopleParams> setup) {
            this(name, setup, e -> {}, e -> {});
        }
    }

    /** the first 50 years are only checked for survival, starvation is counted from the start */
    record Run(int people, int fewest, int most, double unemployment, double worstYear, int starvedEarly, int starvedLater, int hungryMonths, double foodShare, double gini, double richest, double aided, double businesses, double loans, double built, double sold, double bankrupt, double bankFailures, double purchases, double quietestYear, double velocity, double hired) {
    }

    static final List<Experiment> EXPERIMENTS = List.of(//
            new Experiment("normal", p -> {}), //
            new Experiment("start prices x4", p -> p.startPriceFactor = 4), //
            new Experiment("start prices /4", p -> p.startPriceFactor = 0.25), //
            new Experiment("prices, wages x4", p -> p.startPriceFactor = p.startWageFactor = 4), //
            new Experiment("no food aid", p -> p.foodAid = false), //
            new Experiment("half jobs+stock lost", p -> {}, e -> e.disaster(0.5), e -> {}), //
            new Experiment("no factories, banks", p -> p.factories = false), //
            new Experiment("farms produce -30%", p -> p.farmOutput *= 0.7), //
            new Experiment("crowded land +40%", p -> p.crowding *= 1.4), //
            new Experiment("parents never adapt", p -> p.adaptingParents = false), //
            new Experiment("no variety, loyalty", p -> p.variety = p.regularFarms = false), //
            new Experiment("no shares", p -> p.shares = false), //
            new Experiment("half businesses gone", p -> {}, e -> e.crash(0.5), e -> {}), //
            new Experiment("no loans for 1 year", p -> {}, e -> e.setLending(false), e -> e.setLending(true)), //
            new Experiment("half harvest, 1 year", p -> {}, e -> e.setHarvest(0.5), e -> e.setHarvest(1)));

    static Run run(Experiment x, int seed, int years) {
        PeopleParams p = new PeopleParams();
        x.setup.accept(p);
        PeopleEconomy e       = new PeopleEconomy(p, seed);
        double        jobless = 0, worst = 0, year = 0, food = 0, gini = 0, rich = 0, aided = 0, count = 0, loans = 0, built = 0, sold = 0, bankrupt = 0, failures = 0, purchases = 0, bought = 0, quietest = Double.MAX_VALUE, velocity = 0, hired = 0;
        int           early   = 0, later = 0, hungry = 0, few = Integer.MAX_VALUE, most = 0, n = 0;
        PeopleStats   s       = null;
        for (int m = 0; m < years * 12; m++) {
            if (m == EVENT_YEAR * 12)
                x.event.accept(e);
            if (m == EVENT_YEAR * 12 + 12)
                x.eventEnd.accept(e);
            s    = e.advanceMonth();
            few  = Math.min(few, s.people());
            most = Math.max(most, s.people());
            if (m < 600)
                early += s.starved();
            else {
                n++;
                later += s.starved();
                hungry += s.hungry();
                jobless += s.unemployment();
                food += s.foodShare();
                gini += s.gini();
                rich += s.richest();
                aided += s.aided();
                count += s.businesses();
                loans += s.loans() / s.money();
                built += s.built();
                sold += s.sold();
                bankrupt += s.bankruptcies() + s.closed();
                failures += s.bankFailures();
                purchases += (double) s.purchases() / s.people();
                bought += (double) s.purchases() / s.people();
                velocity += s.velocity();
                hired += (double) s.hired() / s.people();
                year += s.unemployment();
                if (m % 12 == 11) {
                    worst    = Math.max(worst, year / 12);
                    quietest = Math.min(quietest, bought / 12);
                    bought   = 0;
                    year  = 0;
                }
            }
            if (s.people() < 50)
                break;
        }
        return new Run(s.people(), few, most, jobless / n, worst, early, later, hungry, food / n, gini / n, rich / n, aided / n, count / n, loans / n, 12 * built / n, 12 * sold / n, 12 * bankrupt / n, failures, purchases / n, quietest, velocity / n, 12 * hired / n);
    }

    private static Experiment find(String name) {
        return EXPERIMENTS.stream().filter(x -> x.name.equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown experiment, use one of " + EXPERIMENTS.stream().map(Experiment::name).toList()));
    }

    /** runs one economy exactly like {@link #run} and shows every month to the observer */
    static PeopleEconomy watch(Experiment x, int seed, int years, BiConsumer<PeopleEconomy, PeopleStats> observer) {
        PeopleParams p = new PeopleParams();
        x.setup.accept(p);
        PeopleEconomy e = new PeopleEconomy(p, seed);
        for (int m = 0; m < years * 12; m++) {
            if (m == EVENT_YEAR * 12)
                x.event.accept(e);
            if (m == EVENT_YEAR * 12 + 12)
                x.eventEnd.accept(e);
            PeopleStats s = e.advanceMonth();
            observer.accept(e, s);
            if (s.people() < 50)
                break;
        }
        return e;
    }

    static void debug(Experiment x, int seed, int years, Path folder) throws IOException {
        List<PeopleStats>   h      = new ArrayList<>();
        PeopleEconomy       e      = watch(x, seed, years, (o, s) -> h.add(s));
        List<Journal.Event> events = e.journal().events();
        List<Journal.Event> alarms = events.stream().filter(Journal.Event::alarm).toList();
        System.out.println(x.name + ", seed " + seed + ", " + h.size() / 12 + " years: " + events.size() + " events, " + alarms.size() + " alarms");
        for (Journal.Event a : alarms) {
            System.out.println("\n" + a);
            List<Journal.Event> before = e.journal().before(a, 12);
            if (before.size() > 10)
                System.out.println("    ... " + (before.size() - 10) + " earlier events in this year");
            for (Journal.Event b : before.subList(Math.max(0, before.size() - 10), before.size()))
                System.out.println("    " + b);
        }
        String name = x.name.replaceAll("[^a-zA-Z0-9]+", "-") + "-seed-" + seed;
        Path   file = folder.resolve(name + ".html");
        Report.write(file, "Economy '" + x.name + "', seed " + seed, List.of(//
                Report.Series.of("People", "", h, PeopleStats::people), //
                Report.Series.of("People who missed food", "", h, PeopleStats::hungry), //
                Report.Series.of("Unemployment", "%", h, s -> 100 * s.unemployment()), //
                Report.Series.of("Food price", "", h, PeopleStats::foodPrice), //
                Report.Series.of("Months of food a monthly wage buys", "", h, s -> s.wage() / s.foodPrice()), //
                Report.Series.of("Purchases per person and month", "", h, s -> (double) s.purchases() / s.people()), //
                Report.Series.of("How often money changes hands per year", "", h, PeopleStats::velocity), //
                Report.Series.of("Comforts per person and month", "", h, s -> s.comforts() / s.people()), //
                Report.Series.of("Wealth of the richest 1%", "%", h, s -> 100 * s.richest()), //
                Report.Series.of("People who need food aid", "%", h, s -> 100 * s.aided()), //
                Report.Series.of("Businesses", "", h, PeopleStats::businesses), //
                Report.Series.of("Loans compared to all money", "%", h, s -> 100 * s.loans() / s.money()), //
                Report.Series.of("Businesses closed or bankrupt per month", "", h, s -> s.closed() + s.bankruptcies())), //
                events.stream().map(v -> new Report.Mark(v.month(), v.alarm(), v.text())).toList());
        System.out.println("\nReport: " + file.toAbsolutePath());
    }

    private static void follow(int seed, int business, int from, int years) {
        watch(EXPERIMENTS.getFirst(), seed, from + years, (e, s) -> {
            int    month = e.journal().month() - 1;
            String line  = month < from * 12 ? null : e.describe(business);
            if (line != null)
                System.out.printf("y%d m%-2d %s%n", month / 12, month % 12 + 1, line);
        }).journal().events().stream().filter(v -> v.text().matches("(farm|workshop) " + business + " .*")).forEach(System.out::println);
    }

    private static int number(String[] args, int i, int otherwise) {
        return args.length > i ? Integer.parseInt(args[i]) : otherwise;
    }

    /** one good (food, comfort or luxury) in one place, month by month */
    private static void market(int seed, int place, String good, int from, int years) {
        World w    = new World(p -> {}, seed);
        int   kind = List.of("food", "comfort", "luxury").indexOf(good);
        if (kind < 0)
            throw new IllegalArgumentException("unknown good, use food, comfort or luxury");
        for (int m = 0; m < (from + years) * 12; m++) {
            w.advanceMonth();
            if (m >= from * 12)
                System.out.printf("y%d m%-2d %s%n", m / 12, m % 12 + 1, MarketWatch.of(w.places.get(place), kind));
        }
    }

    /** several places with traders: every ten years the state of every place, who holds the money and where the jobs are */
    private static void world(int seed, int years) {
        World w = new World(p -> {}, seed);
        for (int m = 1; m <= years * 12; m++) {
            List<PeopleStats> stats = w.advanceMonth();
            if (m % 120 != 0)
                continue;
            System.out.printf(Locale.ROOT, "%n===== year %d, %d people, %d ships%n", m / 12, stats.stream().mapToInt(PeopleStats::people).sum(), w.ships());
            for (int i = 0; i < stats.size(); i++) {
                PeopleStats s = stats.get(i);
                System.out.printf(Locale.ROOT, "place %d: %5d people, %4.1f%% unemployed, %3d hungry, harvest %3.0f%%, food %.3f, wage %.2f, money %.0f, %d businesses%n", i, s.people(), 100 * s.unemployment(), s.hungry(),
                        100 * w.places.get(i).harvest(), s.foodPrice(), s.wage(), s.money(), s.businesses());
            }
            System.out.print(MoneyMap.of(w));
            System.out.print(JobMap.of(w));
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("debug")) {
            debug(args.length > 3 ? find(args[3]) : EXPERIMENTS.getFirst(), number(args, 1, 1), number(args, 2, 200), Path.of("reports"));
            return;
        }
        if (args.length > 0 && args[0].equals("follow")) {
            follow(number(args, 1, 1), number(args, 2, 20), number(args, 3, 0), number(args, 4, 5));
            return;
        }
        if (args.length > 0 && args[0].equals("world")) {
            world(number(args, 1, 1), number(args, 2, 50));
            return;
        }
        if (args.length > 0 && args[0].equals("worlds")) {
            WorldStress.main(number(args, 1, 8), number(args, 2, 100), args.length > 3 ? args[3] : "");
            return;
        }
        if (args.length > 0 && args[0].equals("aid")) {
            int seeds = number(args, 1, 6), years = number(args, 2, 80);
            IntStream.rangeClosed(1, seeds).parallel().mapToObj(seed -> {
                AidMap map = new AidMap(), alone = new AidMap();
                World  w   = new World(p -> {}, seed);
                // for comparison a single place without harvests, traders and luxuries
                PeopleEconomy e = new PeopleEconomy(new PeopleParams(), seed);
                for (int m = 0; m < 12 * years; m++) {
                    w.advanceMonth();
                    e.advanceMonth();
                    for (PeopleEconomy x : w.places)
                        map.add(x, m / 12);
                    alone.add(e, m / 12);
                }
                return "world " + seed + ", years 0 to " + years + ": " + map + "a single place alone: " + alone;
            }).forEachOrdered(System.out::println);
            return;
        }
        if (args.length > 0 && args[0].equals("empty")) {
            int seeds = number(args, 1, 6), from = number(args, 2, 20), years = number(args, 3, 30);
            List<EmptyJobs[]> found = IntStream.rangeClosed(1, seeds).parallel().mapToObj(seed -> {
                EmptyJobs[] jobs = {new EmptyJobs(), new EmptyJobs()};
                World       w    = new World(p -> {}, seed);
                for (int m = 0; m < 12 * (from + years); m++) {
                    w.advanceMonth();
                    if (m >= 12 * from)
                        for (PeopleEconomy e : w.places)
                            for (int i = 0; i < 2; i++)
                                jobs[i].add(e, i == 1);
                }
                return jobs;
            }).toList();
            for (int i = 0; i < 2 * seeds; i++)
                System.out.printf("world %d, %s, years %d to %d, %s", i / 2 + 1, i % 2 == 0 ? "comforts" : "luxury", from, from + years, found.get(i / 2)[i % 2]);
            return;
        }
        // worlds, years, name of a rule to switch off
        if (args.length > 0 && args[0].equals("famines")) {
            List<FamineWatch> all = WorldStress.famines(number(args, 1, 4), number(args, 2, 80), args.length > 3 ? WorldStress.without(args[3]) : p -> {}, true);
            if (all.stream().flatMap(w -> w.famines.stream()).noneMatch(f -> f.dead > 10))
                System.out.println("no famine with more than 10 dead in " + all.size() + " hard worlds");
            for (int i = 0; i < all.size(); i++)
                for (FamineWatch.Famine f : all.get(i).famines)
                    if (f.dead > 10) {
                        System.out.printf(Locale.ROOT, "%nworld %d place %d: %d starved from year %.1f to %.1f%n", i + 1, f.place, f.dead, f.start / 12.0, f.last / 12.0);
                        for (int m : new int[]{-24, -18, -12, -9, -6, -4, -2, -1, 0, 1, 2, 4, 8, 12})
                            System.out.println("  " + f.at(m));
                    }
            return;
        }
        if (args.length > 0 && args[0].equals("compare")) {
            WorldStress.compare(number(args, 1, 24), number(args, 2, 80), args[3], args.length > 4 ? args[4] : "");
            return;
        }
        if (args.length > 0 && args[0].equals("withouthard")) {
            WorldStress.main(WorldStress.hard(WorldStress.WITHOUT), number(args, 1, 6), number(args, 2, 80), args.length > 3 ? args[3] : "");
            return;
        }
        if (args.length > 0 && args[0].equals("without")) {
            WorldStress.main(WorldStress.WITHOUT, number(args, 1, 6), number(args, 2, 80), args.length > 3 ? args[3] : "");
            return;
        }
        // number of places, years before measuring, years to measure, people per place at the start, threads
        if (args.length > 0 && args[0].equals("speed")) {
            SpeedWatch w = SpeedWatch.of(number(args, 1, 24), 1, number(args, 2, 10), number(args, 3, 2), SpeedWatch.size(number(args, 1, 24), number(args, 4, 1000)).andThen(p -> p.threads = number(args, 5, 1)));
            System.out.println(w + "\n" + w.details());
            return;
        }
        // file, worlds, years, mild or hard: saves the results of this version of the program
        if (args.length > 0 && args[0].equals("measure")) {
            java.nio.file.Files.write(Path.of(args[1]), WorldStress.measure(number(args, 2, 24), number(args, 3, 80), args.length > 4 && args[4].equals("hard")));
            return;
        }
        // two files of "measure", before and after a change of the program
        if (args.length > 0 && args[0].equals("versions")) {
            WorldStress.compareFiles(java.nio.file.Files.readAllLines(Path.of(args[1])), java.nio.file.Files.readAllLines(Path.of(args[2]))).forEach(System.out::println);
            return;
        }
        // number of places, seed, harvest in percent, known neighbours (0: no trade)
        if (args.length > 0 && args[0].equals("region")) {
            int neighbours = number(args, 4, 5);
            System.out.println(RegionalFamine.of(number(args, 1, 24), number(args, 2, 1), 12, number(args, 3, 50) / 100.0, p -> {
                p.trade      = neighbours > 0;
                p.neighbours = neighbours > 0 ? neighbours : p.neighbours;
            }));
            return;
        }
        if (args.length > 0 && args[0].equals("market")) {
            market(number(args, 1, 1), number(args, 2, 0), args.length > 3 ? args[3] : "luxury", number(args, 4, 20), number(args, 5, 2));
            return;
        }
        if (args.length > 0 && args[0].equals("trace")) {
            PeopleEconomy e = new PeopleEconomy(new PeopleParams(), args.length > 1 ? Integer.parseInt(args[1]) : 1);
            int           years = args.length > 2 ? Integer.parseInt(args[2]) : 200;
            for (int m = 0; m < years * 12; m++) {
                PeopleStats s = e.advanceMonth();
                if (m % 60 == 0 || m < 24)
                    System.out.printf(Locale.ROOT, "y%5.1f people %5d jobless %4.1f%% hungry %3d starved %2d births %2d deaths %2d food %.3f wage %.2f foodshare %.2f comforts %.0f aided %.2f tax %.2f gini %.2f top1 %.2f idle %d | businesses %d loans %.0f money %.0f built %d sold %d bankrupt %d closed %d%n", m / 12.0,
                            s.people(), 100 * s.unemployment(), s.hungry(), s.starved(), s.births(), s.deaths(), s.foodPrice(), s.wage(), s.foodShare(), s.comforts(), s.aided(), s.tax(), s.gini(), s.richest(), s.idleBusinesses(),
                            s.businesses(), s.loans(), s.money(), s.built(), s.sold(), s.bankruptcies(), s.closed());
            }
            return;
        }
        int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        int years = args.length > 1 ? Integer.parseInt(args[1]) : 200;
        System.out.println(seeds + " economies each, " + years + " years. Averages and worst cases of all runs, from year 50 unless noted.");
        System.out.println("experiment            survived  people min-max   jobless  worst year  starved before/after y50 (worst)  hungry   food%  gini  top1%  aided | businesses  loans/money  per year: built  sold  failed | bank failures in total | purchases/person/month: average  quietest year  money turnover/year  new jobs/person/year");
        for (Experiment x : EXPERIMENTS) {
            List<Run> r = IntStream.rangeClosed(1, seeds).parallel().mapToObj(i -> run(x, i, years)).toList();
            System.out.printf(Locale.ROOT, "%-21s %4d/%-4d %6d-%-6d %7.1f%% %9.1f%% %10.1f / %-8.1f (%d) %12.1f %6.0f%% %6.2f %5.0f%% %5.1f%% | %10.0f %11.0f%% %15.1f %5.1f %7.1f %14.1f | %32.2f %14.2f %20.1f %21.2f%n", x.name, r.stream().filter(a -> a.people >= 250).count(), seeds,
                    r.stream().mapToInt(Run::fewest).min().orElse(0), r.stream().mapToInt(Run::most).max().orElse(0), 100 * r.stream().mapToDouble(Run::unemployment).average().orElse(0),
                    100 * r.stream().mapToDouble(Run::worstYear).max().orElse(0), r.stream().mapToInt(Run::starvedEarly).average().orElse(0), r.stream().mapToInt(Run::starvedLater).average().orElse(0),
                    r.stream().mapToInt(a -> a.starvedEarly + a.starvedLater).max().orElse(0), r.stream().mapToInt(Run::hungryMonths).average().orElse(0), 100 * r.stream().mapToDouble(Run::foodShare).average().orElse(0),
                    r.stream().mapToDouble(Run::gini).average().orElse(0), 100 * r.stream().mapToDouble(Run::richest).average().orElse(0), 100 * r.stream().mapToDouble(Run::aided).average().orElse(0),
                    r.stream().mapToDouble(Run::businesses).average().orElse(0), 100 * r.stream().mapToDouble(Run::loans).average().orElse(0), r.stream().mapToDouble(Run::built).average().orElse(0),
                    r.stream().mapToDouble(Run::sold).average().orElse(0), r.stream().mapToDouble(Run::bankrupt).average().orElse(0), r.stream().mapToDouble(Run::bankFailures).average().orElse(0),
                    r.stream().mapToDouble(Run::purchases).average().orElse(0), r.stream().mapToDouble(Run::quietestYear).min().orElse(0), r.stream().mapToDouble(Run::velocity).average().orElse(0),
                    r.stream().mapToDouble(Run::hired).average().orElse(0));
        }
    }
}
