package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** every month the economy also checks that each share exists exactly once */
class SharesTest {

    private static PeopleEconomy economy(int years) {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        for (int m = 0; m < 12 * years; m++)
            e.advanceMonth();
        return e;
    }

    private static Business biggest(PeopleEconomy e) {
        return e.businesses.stream().filter(b -> b.holders.isEmpty() && b.profit > 0).max(Comparator.comparingDouble(Business::labour)).orElseThrow();
    }

    private static List<Family> others(PeopleEconomy e, Business b) {
        List<Family> list = new ArrayList<>(e.families);
        list.remove(b.owner);
        return list;
    }

    @Test
    void profitIsSplitByShares() {
        PeopleEconomy e = economy(1);
        Business      b = biggest(e);
        Family        f = others(e, b).getFirst();
        b.give(b.owner, f, b.shares / 4);
        long money = b.account.money(), owner = b.owner.account.money(), other = f.account.money();
        e.payHolders(b, money, false);
        assertEquals(money / 4, f.account.money() - other, 1);
        assertEquals(money, f.account.money() - other + b.owner.account.money() - owner);
    }

    @Test
    void newSharesShrinkThePartOfTheOthers() {
        PeopleEconomy e = economy(1);
        Business      b = biggest(e);
        Family        f = others(e, b).getFirst();
        b.issue(f, b.shares);
        assertEquals(0.5, b.stake(f), 1e-9);
        assertEquals(0.5, b.stake(b.owner), 1e-9);
    }

    @Test
    void nobodyCanGiveSharesHeDoesNotHave() {
        PeopleEconomy e = economy(1);
        Business      b = biggest(e);
        List<Family>  o = others(e, b);
        assertThrows(IllegalStateException.class, () -> b.give(o.get(0), o.get(1), 1));
    }

    /** an owner who rescues a worthless business again and again must not overflow the number of shares */
    @Test
    void manyRescuesKeepTheStakes() {
        PeopleEconomy e = economy(1);
        Business      b = biggest(e);
        Family        f = others(e, b).getFirst();
        for (int i = 0; i < 200; i++) {
            b.issue(f, b.shares);
            b.issue(b.owner, b.shares);
        }
        // each step halves the old stakes, so whoever gets the last new shares ends at two thirds
        assertEquals(2 / 3.0, b.stake(b.owner), 0.001);
        assertEquals(1 / 3.0, b.stake(f), 0.001);
    }

    @Test
    void whoBuysTheMajorityRunsTheBusiness() {
        PeopleEconomy e     = economy(1);
        Business      b     = biggest(e);
        Family        old   = b.owner;
        Family        buyer = others(e, b).stream().filter(Family::enterprising).findFirst().orElseThrow();
        b.give(old, buyer, b.shares * 6 / 10);
        e.finance.changeControl(b);
        assertSame(buyer, b.owner);
        assertEquals(0.6, b.stake(buyer), 1e-9);
        assertEquals(0.4, b.stake(old), 1e-9);
        e.finance.auditShares();
        e.advanceMonth();
    }

    /** a loan too large for one bank is shared, and no bank risks more than the limit */
    @Test
    void banksShareLargeLoans() {
        PeopleEconomy e      = economy(1);
        Business      b      = biggest(e);
        double        limit  = e.p.largestLoan * e.finance.banks.stream().mapToLong(x -> x.account.money()).min().orElseThrow();
        long          before = b.debt(), amount = Math.round(1.5 * limit) - before;
        assertTrue(e.finance.borrow(b, amount));
        assertEquals(before + amount, b.debt());
        for (Bank bank : e.finance.banks)
            assertTrue(bank.lentTo(b) <= e.p.largestLoan * bank.account.money() + 1);
        assertFalse(e.finance.borrow(b, Math.round(3 * limit)));
    }

    @Test
    void sharesSpreadWealth() {
        PeopleMain.Experiment with = experiment("normal"), without = experiment("no shares");
        double[] top = IntStream.rangeClosed(1, 6).parallel().mapToObj(s -> new double[]{PeopleMain.run(with, s, 150).richest(), PeopleMain.run(without, s, 150).richest()})
                .reduce(new double[2], (a, b) -> new double[]{a[0] + b[0], a[1] + b[1]});
        assertTrue(top[0] < 0.8 * top[1], "with shares " + top[0] / 6 + ", without " + top[1] / 6);
    }

    private static PeopleMain.Experiment experiment(String name) {
        return PeopleMain.EXPERIMENTS.stream().filter(x -> x.name().equals(name)).findFirst().orElseThrow();
    }
}
