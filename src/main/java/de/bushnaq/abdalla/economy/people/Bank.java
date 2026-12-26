package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;

import java.util.ArrayList;
import java.util.List;

/** A bank owned by a family. The money in its account are its own funds, which limit how much it can lend. */
final class Bank {
    final Account    account;
    final List<Loan> loans = new ArrayList<>();
    Family           owner;

    Bank(Account account) {
        this.account = account;
    }

    long lent() {
        long sum = 0;
        for (Loan l : loans)
            sum += l.open;
        return sum;
    }

    long lentTo(Business b) {
        long sum = 0;
        for (Loan l : b.loans)
            if (l.bank == this)
                sum += l.open;
        return sum;
    }

    /** a loan to a business, paid back in equal parts */
    static final class Loan {
        final Bank bank;
        long       open;
        final long part;

        Loan(Bank bank, long amount, int months) {
            this.bank = bank;
            this.open = amount;
            this.part = amount / months + 1;
        }
    }
}
