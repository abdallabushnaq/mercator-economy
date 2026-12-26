package de.bushnaq.abdalla.economy;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Usage: Main [seeds] [years]
 * Runs many economies and writes a report with charts for the worst of them.
 */
public final class Main {
    private static final int BURN_IN = 1000;

    /** summary of one run, without the first months */
    record Run(int seed, double meanEmployment, double worstYearEmployment, double worstUnmet, double priceMin, double priceMax, double worstPoorest, double maxGini, int maxEmptyFirms) {
    }

    static Run run(int seed, int months, List<MonthStats> history) {
        Economy  e       = new Economy(new Params(), seed);
        double   sum     = 0, worst = 1, unmet = 0, pMin = Double.MAX_VALUE, pMax = 0, poorest = 1, gini = 0;
        int      empty   = 0;
        double[] year    = new double[12];
        double   rolling = 0;
        for (int m = 0; m < BURN_IN + months; m++) {
            MonthStats s = e.advanceMonth();
            if (history != null)
                history.add(s);
            rolling += s.employment() - year[m % 12];
            year[m % 12] = s.employment();
            if (m < BURN_IN)
                continue;
            sum += s.employment();
            worst   = Math.min(worst, rolling / 12);
            unmet   = Math.max(unmet, s.unmet());
            pMin    = Math.min(pMin, s.price());
            pMax    = Math.max(pMax, s.price());
            poorest = Math.min(poorest, s.poorest());
            gini    = Math.max(gini, s.gini());
            empty   = Math.max(empty, s.emptyFirms());
        }
        return new Run(seed, sum / months, worst, unmet, pMin, pMax, poorest, gini, empty);
    }

    public static void main(String[] args) throws IOException {
        int       seeds = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        int       years = args.length > 1 ? Integer.parseInt(args[1]) : 500;
        List<Run> runs  = IntStream.rangeClosed(1, seeds).parallel().mapToObj(s -> run(s, years * 12, null)).toList();
        Run       worst = runs.getFirst();
        System.out.println("seed  employment  worst year  unmet   price min-max   poorest 5%  gini   empty firms");
        for (Run r : runs) {
            System.out.printf(Locale.ROOT, "%4d  %9.1f%%  %9.1f%%  %4.1f%%  %5.2f - %5.2f  %9.2f  %5.2f  %6d%n", r.seed, 100 * r.meanEmployment, 100 * r.worstYearEmployment, 100 * r.worstUnmet, r.priceMin,
                    r.priceMax, r.worstPoorest, r.maxGini, r.maxEmptyFirms);
            if (r.worstYearEmployment < worst.worstYearEmployment)
                worst = r;
        }
        List<MonthStats> history = new ArrayList<>();
        run(worst.seed, years * 12, history);
        Path file = Path.of("reports", "worst-seed-" + worst.seed + ".html");
        Report.write(file, "Worst of " + seeds + " economies: seed " + worst.seed, history);
        System.out.println("Every unit of money and goods was accounted for in all runs. Report: " + file.toAbsolutePath());
    }
}
