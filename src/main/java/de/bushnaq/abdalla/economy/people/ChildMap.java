package de.bushnaq.abdalla.economy.people;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Debug tool: why women who could have another child do not have one. Call add once a month for every place. */
final class ChildMap {
    /** women of the right age by reason, summed over all months */
    final Map<String, Integer> why = new TreeMap<>();
    int                        women, months;
    double                     people, births, deaths, affordable, foodShare, income, free;
    private int                couples;

    static String reason(PeopleEconomy e, Person w) {
        Family f = w.family;
        if (w.children.size() >= w.wantedChildren)
            return "has all she wanted";
        if (f.members.size() < 2 || f.members.get(0).age() < e.p.adultAge || f.members.get(1).age() < e.p.adultAge)
            return "no partner";
        if (f.wellFed < 12)
            return "needed help with food";
        if (e.free(f) <= 0)
            return "no savings";
        if ((e.need(f) + e.p.childAppetite) * e.foodPrice >= e.affordable() * f.income)
            return "food too expensive";
        return "can have a child";
    }

    void add(PeopleEconomy e, PeopleStats s) {
        months++;
        people += s.people();
        births += s.births();
        deaths += s.deaths();
        affordable += e.affordable();
        for (Person w : e.people)
            if (w.woman && w.age() >= e.p.adultAge && w.age() <= e.p.lastBirthAge) {
                women++;
                why.merge(reason(e, w), 1, Integer::sum);
                Family f = w.family;
                if (f.members.size() > 1 && f.income > 0) {
                    couples++;
                    foodShare += Math.min(2, e.need(f) * e.foodPrice / f.income);
                    income += f.income / s.wage();
                    free += e.free(f) / (double) de.bushnaq.abdalla.economy.Ledger.UNIT / s.wage();
                }
            }
    }

    @Override
    public String toString() {
        double        n    = Math.max(1, months), c = Math.max(1, couples);
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "%5.0f people per place, per year and 1000: %.1f births, %.1f deaths | couples: income %.2f wages, food takes %.1f%%, accepted %.1f%%, savings %.1f wages | women:", people / n, 12000 * births / people, 12000 * deaths / people, income / c, 100 * foodShare / c, 100 * affordable / n, free / c));
        why.forEach((reason, k) -> text.append(String.format(Locale.ROOT, " %s %.1f%%,", reason, 100.0 * k / Math.max(1, women))));
        return text.substring(0, text.length() - 1);
    }
}
