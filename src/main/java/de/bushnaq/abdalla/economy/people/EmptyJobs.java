package de.bushnaq.abdalla.economy.people;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Debug tool: follows all workshops for some time and tells where jobs without a worker come from. Call add once a month for every place. */
final class EmptyJobs {
    private static final double[] FULL = {0.25, 0.5, 0.75, 0.9, 10};

    /** what we know of a workshop: most workers it ever had, jobs last month, whether it was still being built */
    private static final class Known {
        double  most, jobs;
        boolean started;
    }

    private final Map<PeopleEconomy, Map<Business, Known>> places = new IdentityHashMap<>();
    /** sums of all months, in average workers */
    double                                                 jobs, workers, empty, neverFilled, lost;
    double                                                 unprofitable, noDemand, noMoney, searching;
    /** jobs, empty jobs and workshops by how full a workshop is */
    private final double[]                                 jobsBy = new double[FULL.length], emptyBy = new double[FULL.length], shopsBy = new double[FULL.length];
    /** jobs that appeared and disappeared, in total */
    double                                                 founded, grown, worn, closed, closedEmpty;
    int                                                    months;

    /** @param luxury workshops that make the luxury of the place, or the others */
    void add(PeopleEconomy e, boolean luxury) {
        Map<Business, Known> known = places.computeIfAbsent(e, x -> new IdentityHashMap<>());
        Set<Business>        gone  = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        gone.addAll(known.keySet());
        boolean first = known.isEmpty();
        months++;
        for (Business b : e.businesses) {
            if (b.farm || b.trader != null || b.luxury != luxury)
                continue;
            gone.remove(b);
            Known k = known.get(b);
            if (k == null) {
                known.put(b, k = new Known());
                // workshops that were there before we looked are not new
                k.started = first;
                k.jobs    = first ? b.buildings : 0;
            }
            k.most = Math.max(k.most, b.labour());
            double wear = k.jobs * e.p.wear, more = b.buildings - (k.jobs - wear);
            worn += wear;
            if (k.started)
                grown += more;
            else
                founded += more;
            k.started |= b.ordered < 1e-6;
            k.jobs = b.buildings;

            double free  = Math.max(0, b.buildings - b.labour());
            double never = Math.clamp(b.buildings - k.most, 0, free);
            jobs += b.buildings;
            workers += Math.min(b.labour(), b.buildings);
            empty += free;
            neverFilled += never;
            lost += free - never;
            double looking = Math.clamp(b.targetLabour - b.labour(), 0, free);
            searching += looking;
            if (b.why.contains("no money"))
                noMoney += free - looking;
            else if (b.why.startsWith("shrinks"))
                unprofitable += free - looking;
            else
                noDemand += free - looking;
            int i = 0;
            while (i < FULL.length - 1 && b.labour() >= FULL[i] * b.buildings)
                i++;
            jobsBy[i] += b.buildings;
            emptyBy[i] += free;
            shopsBy[i]++;
        }
        for (Business b : gone) {
            Known k = known.remove(b);
            closed += k.jobs;
            closedEmpty += Math.max(0, k.jobs - b.labour());
        }
    }

    @Override
    public String toString() {
        double        n    = Math.max(1, months), all = Math.max(1e-9, empty), years = n / 12;
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "average place: %.0f jobs, %.1f%% of them empty%n", jobs / n, 100 * empty / Math.max(1e-9, jobs)));
        text.append(String.format(Locale.ROOT, "  history:  %3.0f%% never had a worker, %3.0f%% had one before%n", 100 * neverFilled / all, 100 * lost / all));
        text.append(String.format(Locale.ROOT, "  now:      %3.0f%% no demand, %3.0f%% a worker costs more than they earn, %3.0f%% no money for wages, %3.0f%% look for a worker%n", 100 * noDemand / all, 100 * unprofitable / all, 100 * noMoney / all, 100 * searching / all));
        for (int i = 0; i < FULL.length; i++)
            text.append(String.format(Locale.ROOT, "  %-22s %5.1f workshops, %3.0f%% of all jobs, %3.0f%% of all empty jobs%n", i == FULL.length - 1 ? "over 90% full" : String.format(Locale.ROOT, "%.0f to %.0f%% full", i == 0 ? 0 : 100 * FULL[i - 1], 100 * FULL[i]), shopsBy[i] / n, 100 * jobsBy[i] / Math.max(1e-9, jobs), 100 * emptyBy[i] / all));
        text.append(String.format(Locale.ROOT, "  per year: %.1f jobs in new workshops, %.1f built and repaired in old ones, %.1f wear out, %.1f close (%.1f of them empty)%n", founded / years, grown / years, worn / years, closed / years, closedEmpty / years));
        return text.toString();
    }
}
