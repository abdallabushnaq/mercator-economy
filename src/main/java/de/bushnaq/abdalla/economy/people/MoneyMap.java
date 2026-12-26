package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Debug tool: who holds the money. Money that piles up somewhere is missing everywhere else and costs jobs. */
final class MoneyMap {
    enum Holder {
        FOOD_RESERVE("families, reserve for food"),
        LUXURY_SAVINGS("families, waiting for luxuries"),
        FREE_ENTERPRISING("families saving for a business"),
        FREE_OTHERS("other families, free to spend"),
        FARMS("farms"),
        WORKSHOPS("workshops"),
        LUXURY_WORKSHOPS("luxury workshops"),
        TRADERS("traders"),
        BANKS("banks"),
        STATE("states");

        final String text;

        Holder(String text) {
            this.text = text;
        }
    }

    final Map<Holder, Long>    count = new EnumMap<>(Holder.class);
    final Map<Holder, Long>    money = new EnumMap<>(Holder.class);
    /** monthly wages of the businesses */
    final Map<Holder, Double>  wages = new EnumMap<>(Holder.class);
    /** all money according to the ledgers */
    long                       total;

    MoneyMap(Collection<PeopleEconomy> places) {
        for (Holder h : Holder.values()) {
            money.put(h, 0L);
            count.put(h, 0L);
            wages.put(h, 0.0);
        }
        for (PeopleEconomy e : places) {
            total += e.ledger.money();
            for (Family f : e.families) {
                long all    = f.account.money();
                long free   = Math.clamp(e.free(f), 0, all);
                long wishes = 0;
                for (double wish : f.wishes)
                    wishes += (long) (wish * Ledger.UNIT);
                wishes = Math.min(wishes, free);
                add(Holder.FOOD_RESERVE, all - free);
                add(Holder.LUXURY_SAVINGS, wishes);
                add(f.enterprising() ? Holder.FREE_ENTERPRISING : Holder.FREE_OTHERS, free - wishes);
            }
            for (Business b : e.businesses) {
                Holder h = b.trader != null ? Holder.TRADERS : b.farm ? Holder.FARMS : b.luxury ? Holder.LUXURY_WORKSHOPS : Holder.WORKSHOPS;
                add(h, b.account.money() + b.material.money());
                wages.merge(h, b.wage * b.labour(), Double::sum);
            }
            if (e.finance != null)
                for (Bank b : e.finance.banks)
                    add(Holder.BANKS, b.account.money());
            add(Holder.STATE, e.state.money());
        }
    }

    static MoneyMap of(PeopleEconomy e) {
        return new MoneyMap(List.of(e));
    }

    static MoneyMap of(World w) {
        return new MoneyMap(w.places);
    }

    private void add(Holder h, long amount) {
        money.merge(h, amount, Long::sum);
        count.merge(h, 1L, Long::sum);
    }

    double share(Holder h) {
        return total == 0 ? 0 : (double) money.get(h) / total;
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, "all money: %.0f%n", total / (double) Ledger.UNIT));
        for (Holder h : Holder.values()) {
            text.append(String.format(Locale.ROOT, "  %-32s %5.1f%%  %6d with %8.1f each", h.text, 100 * share(h), count.get(h), money.get(h) / (double) Ledger.UNIT / Math.max(1, count.get(h))));
            if (wages.get(h) > 0)
                text.append(String.format(Locale.ROOT, ", enough for %.1f months of wages", money.get(h) / (double) Ledger.UNIT / wages.get(h)));
            text.append(System.lineSeparator());
        }
        return text.toString();
    }
}
