package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Debug tool: which families need food aid, how much and for how long. Call add once a month for every place. */
final class AidMap {
    static final class Kind {
        /** summed over all months; food is what all food of the aided families costs */
        double people, aided, money, food, months, families, children, owners;
    }

    final Map<String, Kind>                   kinds   = new TreeMap<>();
    /** the same by decade and by place */
    private final Map<Integer, double[]>      decades = new TreeMap<>(), places = new TreeMap<>();
    /** months in a row with aid */
    private final Map<Family, Integer>        since   = new IdentityHashMap<>();
    double                                    people, aided;
    int                                       months;

    static String kind(PeopleEconomy e, Family f) {
        boolean able = false, works = false, child = false;
        for (Person m : f.members) {
            able |= m.age() >= e.p.adultAge && m.age() < e.p.retirementAge;
            works |= m.employer != null;
            child |= m.age() < e.p.adultAge;
        }
        return !able ? "retired" : !works ? "nobody has a job" : child ? "works, with children" : "works, no children";
    }

    void add(PeopleEconomy e, int year) {
        months++;
        double[] decade = decades.computeIfAbsent(year / 10 * 10, x -> new double[2]), place = places.computeIfAbsent(e.place, x -> new double[2]);
        for (Family f : e.families) {
            Kind k = kinds.computeIfAbsent(kind(e, f), x -> new Kind());
            int  n = f.members.size();
            k.people += n;
            people += n;
            decade[0] += n;
            place[0] += n;
            if (f.aid <= 0) {
                since.remove(f);
                continue;
            }
            k.aided += n;
            aided += n;
            decade[1] += n;
            place[1] += n;
            k.families++;
            k.money += f.aid / (double) Ledger.UNIT;
            k.food += e.need(f) * e.foodPrice;
            k.months += since.merge(f, 1, Integer::sum);
            k.children += f.members.stream().anyMatch(m -> m.children.stream().anyMatch(c -> c.family != f && c.age() >= e.p.adultAge)) ? 1 : 0;
            k.owners += f.businesses.isEmpty() && f.holdings.isEmpty() ? 0 : 1;
        }
    }

    @Override
    public String toString() {
        double        all  = Math.max(1e-9, aided), n = Math.max(1, months);
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%.1f%% of all people get food aid%n", 100 * aided / Math.max(1, people)));
        kinds.forEach((name, k) -> text.append(String.format(Locale.ROOT, "  %-21s %4.0f people per place, %5.1f%% get aid = %3.0f%% of all with aid | the state pays %3.0f%% of their food, for %4.1f months so far | %3.0f%% have grown up children elsewhere, %2.0f%% own a business or shares%n",
                name, k.people / n, 100 * k.aided / Math.max(1, k.people), 100 * k.aided / all, 100 * k.money / Math.max(1e-9, k.food), k.months / Math.max(1, k.families), 100 * k.children / Math.max(1, k.families), 100 * k.owners / Math.max(1, k.families))));
        text.append("  by decade:");
        decades.forEach((y, d) -> text.append(String.format(Locale.ROOT, "  %d: %.1f%%", y, 100 * d[1] / Math.max(1, d[0]))));
        text.append(String.format("%n  by place: "));
        places.forEach((p, d) -> text.append(String.format(Locale.ROOT, "  %d: %.1f%%", p, 100 * d[1] / Math.max(1, d[0]))));
        return text.append(System.lineSeparator()).toString();
    }
}
