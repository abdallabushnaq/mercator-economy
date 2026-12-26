package de.bushnaq.abdalla.economy;

public final class Household {
    public final Account account;
    /** goods used up this month */
    long                 consumed;
    /** null if unemployed */
    Firm                 employer;
    public final int     id;
    long                 plannedPerDay;
    /** lowest wage this household is happy with */
    double               reservationWage;
    /** what each shop could not deliver this month */
    final long[]         shortage;
    final Firm[]         shops;

    Household(int id, Account account, int shops) {
        this.id       = id;
        this.account  = account;
        this.shops    = new Firm[shops];
        this.shortage = new long[shops];
    }

    boolean knows(Firm firm) {
        for (Firm shop : shops)
            if (shop == firm)
                return true;
        return false;
    }
}
