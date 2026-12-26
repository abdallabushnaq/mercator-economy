package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.List;

/** People who share money and food. The goods in its account are the food at home. */
final class Family {
    final Account        account;
    final List<Business> businesses = new ArrayList<>();
    /** where it usually buys food, null if it has none */
    Business             farm;
    /** regular workshops */
    final List<Business> workshops  = new ArrayList<>();
    /** average monthly income after tax */
    double               income;
    double               incomeThisMonth;
    final List<Person>   members    = new ArrayList<>();
    /** months in a row in which everybody had enough food without aid */
    int                  wellFed;

    Family(Account account) {
        this.account = account;
    }

    boolean enterprising() {
        for (Person m : members)
            if (m.enterprising && m.age() >= 18 && m.age() < 65)
                return true;
        return false;
    }
}
