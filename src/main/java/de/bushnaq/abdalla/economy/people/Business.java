package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.List;

/** A farm or a workshop, owned by a family. The goods in its account are its stock. */
final class Business {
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
    double             lastDemand;
    /** demand of this month that could not be delivered, the next field is the same for last month */
    double             missed;
    double             undelivered;
    int                monthsWithoutVacancy;
    Family             owner;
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
        long sum = 0;
        for (Bank.Loan l : loans)
            sum += l.open;
        return sum;
    }

    String name() {
        return (farm ? "farm " : "workshop ") + id;
    }

    double labour() {
        double sum = 0;
        for (Person p : staff)
            sum += p.skill;
        return sum;
    }
}
