package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.List;

/** A farm or a workshop, owned by a family. The goods in its account are its stock. */
final class Business {
    final Account      account;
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

    Business(Account account, boolean farm) {
        this.account = account;
        this.farm    = farm;
    }

    double labour() {
        double sum = 0;
        for (Person p : staff)
            sum += p.skill;
        return sum;
    }
}
