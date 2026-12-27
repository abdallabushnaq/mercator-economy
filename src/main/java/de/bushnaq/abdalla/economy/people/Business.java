package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.List;

/** A farm or a workshop, owned by a family. The goods in its account are its stock. */
final class Business {
    private static final long MOST_SHARES = 1_000_000_000_000L;
    final Account      account;
    /** jobs the buildings have room for */
    double             buildings;
    /** average share of the jobs that was filled in the last year */
    double             busy = 0.8;
    double             costs;
    boolean            closed;
    /** months without staff */
    int                empty;
    /** sales of this month */
    double             income;
    /** months in a row in which loans were not fully paid */
    int                late;
    final List<Bank.Loan> loans = new ArrayList<>();
    /** building material just bought */
    final Account      material;
    int                months;
    /** jobs under construction */
    double             ordered;
    /** average monthly profit after wear and interest */
    double             profit;
    double             repairs;
    double             demand;
    double             expectedSales;
    final boolean      farm;
    /** makes the luxury of this place */
    boolean            luxury;
    /** null for farms and workshops */
    Trader             trader;
    double             lastDemand;
    /** part of the demand that came from traders, this month and last month */
    double             shipDemand, lastShipDemand;
    /** demand of this month that could not be delivered, the next field is the same for last month */
    double             missed;
    double             undelivered;
    int                monthsWithoutVacancy;
    /** the family that runs it, all shares that nobody else holds belong to it */
    Family             owner;
    /** shares of other families */
    final Shareholders holders   = new Shareholders();
    long               shares = 1_000_000;
    double             labour       = -1;
    /** all open loans; must be set to -1 whenever one of them changes */
    long               debt         = -1;
    /** money it could not borrow for new buildings or late loans */
    long               wantsMoney;
    double             price;
    final List<Person> staff = new ArrayList<>();
    /** in average workers */
    double             targetLabour;
    /** for a worker of average skill */
    double             wage;

    final int          id;
    /** reason for the last decision about staff */
    String             why = "new";

    Business(Account account, Account material, boolean farm, int id) {
        this.id       = id;
        this.account  = account;
        this.material = material;
        this.farm     = farm;
    }

    long debt() {
        if (debt < 0) {
            debt = 0;
            for (Bank.Loan l : loans)
                debt += l.open;
        }
        return debt;
    }

    /** shares of the family, also if it is the owner */
    long sharesOf(Family f) {
        return f == owner ? shares - holders.total() : holders.of(f);
    }

    /** part of the business that belongs to the family */
    double stake(Family f) {
        return (double) sharesOf(f) / shares;
    }

    /** moves shares, a new owner of all shares of the old one is set by {@link PeopleEconomy#setOwner} */
    void give(Family from, Family to, long n) {
        if (n < 0 || n > sharesOf(from))
            throw new IllegalStateException(name() + ": " + n + " shares wanted, there are " + sharesOf(from));
        if (from != owner)
            take(from, n);
        if (to != owner)
            add(to, n);
    }

    /** new shares, the part of everybody else shrinks */
    void issue(Family to, long n) {
        shares += n;
        if (to != owner)
            add(to, n);
        // rescues of worthless businesses create huge numbers of shares, then a million old ones become one new one
        if (shares > MOST_SHARES) {
            for (int i = holders.size() - 1; i >= 0; i--)
                take(holders.family(i), holders.amount(i) - holders.amount(i) / 1_000_000);
            shares /= 1_000_000;
        }
    }

    private void add(Family f, long n) {
        if (n > 0 && holders.add(f, n))
            f.holdings.add(this);
    }

    private void take(Family f, long n) {
        if (holders.of(f) > n)
            holders.add(f, -n);
        else if (holders.remove(f))
            f.holdings.remove(this);
    }

    /** the shares of all others become worthless */
    void cancelShares() {
        for (int i = 0; i < holders.size(); i++)
            holders.family(i).holdings.remove(this);
        holders.clear();
    }

    String name() {
        return (farm ? "farm " : trader != null ? "trader " : luxury ? "luxury workshop " : "workshop ") + id;
    }

    /** makes comforts */
    boolean workshop() {
        return !farm && trader == null && !luxury;
    }

    private double attraction, attractionPrice = -1;

    /** how much customers like the price */
    double attraction(double priceSense) {
        if (attractionPrice != price) {
            attractionPrice = price;
            attraction      = Math.pow(price, -priceSense);
        }
        return attraction;
    }

    double labour() {
        if (labour >= 0)
            return labour;
        double sum = 0;
        for (Person p : staff)
            sum += p.skill;
        return labour = sum;
    }
}
