package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Debug tool: finds every famine and remembers what its place looked like before, during and after it. Call add once a month. */
final class FamineWatch {
    /** months before the first death that are remembered */
    static final int BEFORE = 24;
    /** a famine is over after this many months without a death */
    static final int QUIET  = 24;

    /** food in months of what the place needs, money in monthly wages, imported in share of the need */
    record State(int month, int people, double harvest, double price, int farms, int owners, double land, double farmers, double wanted, double stock, double farmCash, double ownerCash, double familyCash, double stateCash,
                 double grown, double imported, double jobless, int starved, String why) {
        static State of(World w, PeopleEconomy e, PeopleStats s, double imported, int month) {
            double               wage = Math.max(1e-9, s.wage()), need = 0, land = 0, farmers = 0, wanted = 0, stock = 0, cash = 0, owned = 0, grown = 0, money = 0;
            int                  n    = 0;
            java.util.Set<Family>          owners = new java.util.HashSet<>();
            java.util.Map<String, Integer> why    = new java.util.TreeMap<>();
            for (Family f : e.families) {
                need += e.need(f);
                money += f.account.money();
            }
            for (Business b : e.businesses)
                if (b.farm) {
                    n++;
                    land += Math.min(b.buildings, e.p.landPerFarm);
                    farmers += b.labour();
                    wanted += b.targetLabour;
                    stock += b.account.goods() / (double) Ledger.UNIT;
                    cash += b.account.money();
                    grown += e.output(b, b.labour()) * e.harvest();
                    if (owners.add(b.owner))
                        owned += Math.max(0, e.free(b.owner));
                    why.merge(b.why, 1, Integer::sum);
                }
            double unit = Ledger.UNIT * wage;
            need = Math.max(1e-9, need);
            return new State(month, s.people(), e.harvest(), s.foodPrice() / wage, n, owners.size(), land, farmers, wanted, stock / need, cash / unit, owned / unit, money / unit, e.state.money() / unit, grown / need, imported / need, s.unemployment(), s.starved(), why.toString());
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "y%5.1f people %4d starved %3d | harvest %.2f grown %3.0f%% imported %3.0f%% of need, stock %.1f months, price %.2f wages | farms %2d of %2d owners, land %3.0f, workers %3.0f of %3.0f | cash in wages: farms %4.0f owners %5.0f families %5.0f state %4.0f | jobless %2.0f%% | %s",
                    month / 12.0, people, starved, harvest, 100 * grown, 100 * imported, stock, price, farms, owners, land, farmers, wanted, farmCash, ownerCash, familyCash, stateCash, 100 * jobless, why);
        }
    }

    static final class Famine {
        final int         place;
        final List<State> states;
        final int         start;
        int               last, dead;

        Famine(int place, int start, List<State> before) {
            this.place = place;
            this.start = start;
            states     = new ArrayList<>(before);
        }

        /** the state this many months after the first death, negative for before */
        State at(int months) {
            for (State s : states)
                if (s.month >= start + months)
                    return s;
            return states.getLast();
        }
    }

    final List<Famine>             famines = new ArrayList<>();
    private final Famine[]         open;
    private final List<Deque<State>> past  = new ArrayList<>();
    private int                    month;

    FamineWatch(int places) {
        open = new Famine[places];
        for (int i = 0; i < places; i++)
            past.add(new ArrayDeque<>());
    }

    /** @param imported food that ships sold in every place this month */
    void add(World w, List<PeopleStats> stats, double[] imported) {
        for (int i = 0; i < open.length; i++) {
            State s = State.of(w, w.places.get(i), stats.get(i), imported[i], month);
            if (s.starved > 0 && open[i] == null)
                famines.add(open[i] = new Famine(i, month, List.copyOf(past.get(i))));
            if (open[i] != null) {
                open[i].states.add(s);
                open[i].dead += s.starved;
                if (s.starved > 0)
                    open[i].last = month;
                if (month - open[i].last >= QUIET)
                    open[i] = null;
            }
            past.get(i).add(s);
            if (past.get(i).size() > BEFORE)
                past.get(i).removeFirst();
        }
        month++;
    }
}
