package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Debug tool: where the jobs are, which businesses could employ more people and why they do not. */
final class JobMap {
    static final class Kind {
        int                        businesses;
        /** all in average workers */
        double                     jobs, wanted, workers;
        double                     wages, sales, prices, stock;
        /** workers behind every reason */
        final Map<String, Integer> why = new TreeMap<>();
    }

    int                     able, employed;
    final Map<String, Kind> kinds = new TreeMap<>();

    JobMap(Collection<PeopleEconomy> places) {
        for (PeopleEconomy e : places) {
            for (Family f : e.families)
                for (Person m : f.members)
                    if (m.age() >= e.p.adultAge && m.age() < e.p.retirementAge) {
                        able++;
                        employed += m.employer == null ? 0 : 1;
                    }
            for (Business b : e.businesses) {
                Kind k = kinds.computeIfAbsent(b.trader != null ? "traders" : b.farm ? "farms" : b.luxury ? "luxury workshops" : "workshops", x -> new Kind());
                k.businesses++;
                k.jobs += b.buildings;
                k.wanted += b.targetLabour;
                k.workers += b.labour();
                k.wages += b.wage * b.labour();
                k.sales += b.expectedSales;
                k.prices += b.price * b.labour();
                k.stock += b.account.goods() / (double) Ledger.UNIT;
                k.why.merge(b.why, 1, Integer::sum);
            }
        }
    }

    static JobMap of(World w) {
        return new JobMap(w.places);
    }

    static JobMap of(PeopleEconomy e) {
        return new JobMap(List.of(e));
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%d can work, %d have a job, %.1f%% are unemployed%n", able, employed, able == 0 ? 0 : 100.0 * (able - employed) / able));
        kinds.forEach((name, k) -> {
            double wage = k.wages / Math.max(1e-9, k.workers);
            text.append(String.format(Locale.ROOT, "  %-17s %4d businesses, %6.0f jobs built, %6.0f wanted, %6.0f filled | wage %.2f", name, k.businesses, k.jobs, k.wanted, k.workers, wage));
            if (!name.equals("traders"))
                text.append(String.format(Locale.ROOT, ", price %.2f wages, stock for %.1f months", k.prices / Math.max(1e-9, k.workers) / wage, k.stock / Math.max(1e-9, k.sales)));
            text.append(System.lineSeparator());
            k.why.entrySet().stream().sorted(Comparator.comparing(x -> -x.getValue())).limit(3).forEach(x -> text.append(String.format(Locale.ROOT, "      %4d: %s%n", x.getValue(), x.getKey())));
        });
        return text.toString();
    }
}
