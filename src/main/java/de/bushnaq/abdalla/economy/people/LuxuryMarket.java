package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;
import de.bushnaq.abdalla.economy.Ledger;

import java.util.List;
import java.util.Random;

/**
 * Where the families of one place buy luxuries from ships. There are millions of these small purchases in a month, so everything they need lies in
 * rows instead of being looked up in every family. While the market is open it holds the money that families can spend, and gives back
 * the rest when it closes. Until then the account and the wishes of a family are out of date.
 */
final class LuxuryMarket {
    private static final double UNIT = Ledger.UNIT;
    /** the money families brought along, everything here belongs to them */
    private final Account       account;
    private final PeopleEconomy e;
    private List<Family>        families;
    private final int           kinds;
    private long[]              money, reserve, brought;
    private boolean             open;
    private int[]               order;
    private int                 size;
    /** one row of all kinds for every family */
    private double[]            wishes;

    LuxuryMarket(PeopleEconomy e, int kinds) {
        this.e     = e;
        this.kinds = kinds;
        account    = e.ledger.open("luxury market", 0, 0);
        resize(1024);
    }

    private void resize(int n) {
        money   = new long[n];
        reserve = new long[n];
        brought = new long[n];
        order   = new int[n];
        wishes  = new double[n * kinds];
    }

    private void open() {
        if (open)
            return;
        open     = true;
        families = e.families;
        size     = families.size();
        if (size > money.length)
            resize(size * 5 / 4);
        for (int i = 0; i < size; i++) {
            Family f    = families.get(i);
            long   free = e.free(f);
            money[i]   = f.account.money();
            reserve[i] = money[i] - free;
            brought[i] = f.wishes.length == 0 ? 0 : Math.max(0, free);
            for (int k = 0; k < kinds; k++)
                wishes[i * kinds + k] = f.wishes.length == 0 ? 0 : f.wishes[k];
            e.ledger.pay(f.account, account, brought[i]);
        }
    }

    /** everybody gets back what is left; must happen before anything else looks at the families */
    void close() {
        if (!open)
            return;
        open = false;
        for (int i = 0; i < size; i++) {
            Family f = families.get(i);
            e.ledger.pay(account, f.account, brought[i] == 0 ? 0 : money[i] - reserve[i]);
            if (f.wishes.length > 0)
                System.arraycopy(wishes, i * kinds, f.wishes, 0, kinds);
        }
        if (account.money() != 0)
            throw new IllegalStateException("the luxury market of place " + e.place + " still has " + account.money());
    }

    /** money that families want to spend on every kind */
    void count(double[] sum) {
        open();
        for (int i = 0; i < size; i++) {
            double free = Math.max(0, (money[i] - reserve[i]) / UNIT);
            for (int k = 0; k < kinds; k++)
                sum[k] += Math.min(wishes[i * kinds + k], free);
        }
    }

    /**
     * Families in random order buy from a ship.
     * @param wished see {@link #count}, stays up to date
     * @param sold the amount sold in this place today is added here
     * @return the money the ship earned
     */
    double sell(Trader t, int kind, double price, double[] wished, Random random, double[] sold) {
        open();
        for (int i = 0; i < size; i++)
            order[i] = i;
        Account ship     = t.business.account;
        long    left     = ship.goods(), paid = 0;
        double  earned   = 0, amount = sold[Trader.LUXURY];
        // nobody is asked any more if nobody has money for it
        for (int n = 0; n < size && left > 0 && wished[kind] > 1e-6; n++) {
            // anybody who was not asked yet, most ships are empty long before everybody was
            int k = n + random.nextInt(size - n), i = order[k];
            order[k] = order[n];
            int    row  = i * kinds;
            double wish = wishes[row + kind];
            if (wish <= 0)
                continue;
            long free  = money[i] - reserve[i];
            long pays  = Math.min((long) (wish * UNIT), Math.max(0, free));
            long goods = Math.min(left, (long) (pays / price));
            if (goods <= 0)
                continue;
            pays = Math.min(pays, (long) (goods * price));
            left -= goods;
            paid += pays;
            money[i] -= pays;
            e.soldByShip(pays);
            wishes[row + kind] = Math.max(0, wish - pays / UNIT);
            // only what this customer still wants has changed, the monthly count removes rounding errors
            double freeBefore = Math.max(0, free / UNIT), freeNow = Math.max(0, (money[i] - reserve[i]) / UNIT);
            for (int j = 0; j < kinds; j++)
                wished[j] = Math.max(0, wished[j] + Math.min(wishes[row + j], freeNow) - Math.min(j == kind ? wish : wishes[row + j], freeBefore));
            earned += pays / UNIT;
            amount += goods / UNIT;
        }
        long goods = ship.goods() - left;
        if (t.home == e)
            e.ledger.trade(ship, account, goods, paid);
        else
            t.home.ledger.export(ship, e.ledger, account, goods, paid);
        // families enjoy it at once
        e.ledger.consume(account, goods);
        sold[Trader.LUXURY] = amount;
        return earned;
    }
}
