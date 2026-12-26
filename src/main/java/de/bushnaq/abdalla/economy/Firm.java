package de.bushnaq.abdalla.economy;

import java.util.ArrayList;
import java.util.List;

public final class Firm {
    public final Account         account;
    /** goods customers asked for this month, delivered or not */
    long                         demand;
    /** somebody has to leave at the start of next month */
    boolean                      firing;
    public final int             id;
    /** months in a row without an unfilled job */
    int                          monthsFullyStaffed;
    /** money per unit of goods */
    double                       price;
    boolean                      vacancy;
    /** money per worker and month, in micro units */
    long                         wage;
    final List<Household>        workers = new ArrayList<>();

    Firm(int id, Account account) {
        this.id      = id;
        this.account = account;
    }

    public double price() {
        return price;
    }

    public int size() {
        return workers.size();
    }
}
