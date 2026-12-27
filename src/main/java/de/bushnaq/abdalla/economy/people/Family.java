package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** People who share money and food. The goods in its account are the food at home. */
final class Family {
    final Account        account;
    final List<Business> businesses = new ArrayList<>();
    /** businesses run by others of which it holds shares */
    final Set<Business>  holdings   = new LinkedHashSet<>();
    /** where it usually buys food, null if it has none */
    Business             farm;
    /** food for one month, valid if the version is the one of the economy */
    double               need;
    int                  needVersion = -1;
    /** last check of all shares that saw this family */
    int                  checked;
    /** money the family wants to spend on every luxury */
    double[]             wishes     = new double[0];
    /** average monthly income after tax */
    double               income;
    double               incomeThisMonth;
    /** only for statistics: money and businesses at the end of the month */
    double               wealth;
    /** money for food from the state this month */
    long                 aid;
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
