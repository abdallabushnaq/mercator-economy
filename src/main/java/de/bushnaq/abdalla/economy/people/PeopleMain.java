package de.bushnaq.abdalla.economy.people;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Usage: PeopleMain [seeds] [years], or PeopleMain trace [seed] [years] to print one economy every 5 years */
public final class PeopleMain {
    static final int EVENT_YEAR = 100;

    record Experiment(String name, Consumer<PeopleParams> setup, Consumer<PeopleEconomy> event, Consumer<PeopleEconomy> eventEnd) {
        Experiment(String name, Consumer<PeopleParams> setup) {
            this(name, setup, e -> {}, e -> {});
        }
    }

    /** the first 50 years are only checked for survival, starvation is counted from the start */
    record Run(int people, int fewest, int most, double unemployment, double worstYear, int starvedEarly, int starvedLater, int hungryMonths, double foodShare, double gini, double richest, double aided) {
    }

    static final List<Experiment> EXPERIMENTS = List.of(//
            new Experiment("normal", p -> {}), //
            new Experiment("start prices x4", p -> p.startPriceFactor = 4), //
            new Experiment("start prices /4", p -> p.startPriceFactor = 0.25), //
            new Experiment("prices, wages x4", p -> p.startPriceFactor = p.startWageFactor = 4), //
            new Experiment("no food aid", p -> p.foodAid = false), //
            new Experiment("half jobs+stock lost", p -> {}, e -> e.disaster(0.5), e -> {}), //
            new Experiment("half harvest, 1 year", p -> {}, e -> e.setHarvest(0.5), e -> e.setHarvest(1)));

    static Run run(Experiment x, int seed, int years) {
        PeopleParams p = new PeopleParams();
        x.setup.accept(p);
        PeopleEconomy e       = new PeopleEconomy(p, seed);
        double        jobless = 0, worst = 0, year = 0, food = 0, gini = 0, rich = 0, aided = 0;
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
                year += s.unemployment();
                if (m % 12 == 11) {
                    worst = Math.max(worst, year / 12);
                    year  = 0;
                }
            }
            if (s.people() < 50)
                break;
        }
        return new Run(s.people(), few, most, jobless / n, worst, early, later, hungry, food / n, gini / n, rich / n, aided / n);
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("trace")) {
            PeopleEconomy e = new PeopleEconomy(new PeopleParams(), args.length > 1 ? Integer.parseInt(args[1]) : 1);
            int           years = args.length > 2 ? Integer.parseInt(args[2]) : 200;
            for (int m = 0; m < years * 12; m++) {
                PeopleStats s = e.advanceMonth();
                if (m % 60 == 0 || m < 24)
                    System.out.printf(Locale.ROOT, "y%5.1f people %5d jobless %4.1f%% hungry %3d starved %2d births %2d deaths %2d food %.3f wage %.2f foodshare %.2f comforts %.0f aided %.2f tax %.2f gini %.2f idle %d%n", m / 12.0,
                            s.people(), 100 * s.unemployment(), s.hungry(), s.starved(), s.births(), s.deaths(), s.foodPrice(), s.wage(), s.foodShare(), s.comforts(), s.aided(), s.tax(), s.gini(), s.idleBusinesses());
            }
            return;
        }
        int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        int years = args.length > 1 ? Integer.parseInt(args[1]) : 200;
        System.out.println(seeds + " economies each, " + years + " years. Averages and worst cases of all runs, from year 50 unless noted.");
        System.out.println("experiment            survived  people min-max   jobless  worst year  starved before/after y50 (worst)  hungry   food%  gini  top1%  aided");
        for (Experiment x : EXPERIMENTS) {
            List<Run> r = IntStream.rangeClosed(1, seeds).parallel().mapToObj(i -> run(x, i, years)).toList();
            System.out.printf(Locale.ROOT, "%-21s %4d/%-4d %6d-%-6d %7.1f%% %9.1f%% %10.1f / %-8.1f (%d) %12.1f %6.0f%% %6.2f %5.0f%% %5.1f%%%n", x.name, r.stream().filter(a -> a.people >= 250).count(), seeds,
                    r.stream().mapToInt(Run::fewest).min().orElse(0), r.stream().mapToInt(Run::most).max().orElse(0), 100 * r.stream().mapToDouble(Run::unemployment).average().orElse(0),
                    100 * r.stream().mapToDouble(Run::worstYear).max().orElse(0), r.stream().mapToInt(Run::starvedEarly).average().orElse(0), r.stream().mapToInt(Run::starvedLater).average().orElse(0),
                    r.stream().mapToInt(a -> a.starvedEarly + a.starvedLater).max().orElse(0), r.stream().mapToInt(Run::hungryMonths).average().orElse(0), 100 * r.stream().mapToDouble(Run::foodShare).average().orElse(0),
                    r.stream().mapToDouble(Run::gini).average().orElse(0), 100 * r.stream().mapToDouble(Run::richest).average().orElse(0), 100 * r.stream().mapToDouble(Run::aided).average().orElse(0));
        }
    }
}
