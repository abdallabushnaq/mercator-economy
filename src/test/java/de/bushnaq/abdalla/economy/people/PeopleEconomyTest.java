package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** nobody gets more productive and only loans create money; every month is also audited by the ledger */
class PeopleEconomyTest {
    private static final int SEEDS = 6;

    private static PeopleMain.Run[] run(String experiment, int years) {
        PeopleMain.Experiment x = PeopleMain.EXPERIMENTS.stream().filter(e -> e.name().equals(experiment)).findFirst().orElseThrow();
        return IntStream.rangeClosed(1, SEEDS).parallel().mapToObj(seed -> PeopleMain.run(x, seed, years)).toArray(PeopleMain.Run[]::new);
    }

    private static void assertHealthy(PeopleMain.Run r) {
        assertTrue(r.people() > 700, r.toString());
        assertTrue(r.starvedLater() <= 5, r.toString());// in 100 years or more
        assertTrue(r.unemployment() < 0.15, r.toString());
        // doing nothing is not stability: people buy, money moves and jobs change, even in the quietest year
        assertTrue(r.purchases() > 0.7 && r.quietestYear() > 0.6 * r.purchases(), r.toString());
        assertTrue(r.velocity() > 0.5 && r.hired() > 0.05, r.toString());
    }

    @Test
    void nobodyStarvesInNormalTimes() {
        for (PeopleMain.Run r : run("normal", 200)) {
            assertHealthy(r);
            assertTrue(r.starvedEarly() <= 5, r.toString());
            assertTrue(r.richest() < 0.5, r.toString());
            assertTrue(r.built() > 0 && r.sold() > 0 && r.bankrupt() > 0, r.toString());
        }
    }

    @Test
    void recoversFromWrongStartPrices() {
        for (String name : new String[]{"start prices x4", "start prices /4", "prices, wages x4"})
            for (PeopleMain.Run r : run(name, 120)) {
                assertHealthy(r);
                assertTrue(r.starvedEarly() < 350, name + " " + r);
            }
    }

    @Test
    void recoversFromLosingHalfOfAllJobsAndStocks() {
        for (PeopleMain.Run r : run("half jobs+stock lost", 150))
            assertHealthy(r);
    }

    @Test
    void recoversFromLosingHalfOfAllBusinesses() {
        for (PeopleMain.Run r : run("half businesses gone", 150))
            assertHealthy(r);
    }

    @Test
    void recoversFromAYearWithoutLoans() {
        for (PeopleMain.Run r : run("no loans for 1 year", 150))
            assertHealthy(r);
    }

    @Test
    void isStableWithoutFactoriesAndBanks() {
        for (PeopleMain.Run r : run("no factories, banks", 150)) {
            assertHealthy(r);
            assertEquals(0, r.starvedEarly() + r.starvedLater(), r.toString());
        }
    }

    /** parents get used to a harder life, otherwise too few children are born and everybody dies out */
    @Test
    void populationAdaptsToExpensiveFood() {
        for (String name : new String[]{"farms produce -30%", "crowded land +40%"})
            for (PeopleMain.Run r : run(name, 200)) {
                assertTrue(r.people() > 350, name + " " + r);
                assertTrue(r.starvedLater() <= 5, name + " " + r);
            }
    }

    @Test
    void aFailedHarvestIsHardButNotTheEnd() {
        for (PeopleMain.Run r : run("half harvest, 1 year", 150)) {
            assertTrue(r.people() > 700, r.toString());
            assertTrue(r.starvedLater() < 0.03 * r.people(), r.toString());
        }
    }

    @Test
    void sameSeedGivesTheSameHistory() {
        PeopleEconomy a = new PeopleEconomy(new PeopleParams(), 7);
        PeopleEconomy b = new PeopleEconomy(new PeopleParams(), 7);
        for (int m = 0; m < 240; m++)
            assertEquals(a.advanceMonth(), b.advanceMonth());
    }

    /** the government does not know the right tax, it only reacts to the result */
    @Test
    void wealthTaxFollowsTheShareOfTheRichest() {
        PeopleParams p     = new PeopleParams();
        Government   g     = new Government(p);
        int          month = 0;
        for (; month < 120; month++)
            g.watch(month, 1000, p.tooRich + 0.1, 0);
        double high = g.wealthTax();
        assertEquals(10 * p.wealthTaxStep, high, 1e-9);
        for (; month < 180; month++)
            g.watch(month, 1000, (p.tooRich + p.richEnough) / 2, 0);
        assertEquals(high, g.wealthTax(), 1e-9);
        for (; month < 600; month++)
            g.watch(month, 1000, p.richEnough - 0.1, 0);
        assertEquals(0, g.wealthTax(), 1e-9);
        assertEquals(0, g.revolts());
        for (; month < 612; month++)
            g.watch(month, 1000, p.richEnough - 0.1, 2);
        assertEquals(1, g.revolts());
        assertEquals(p.revoltTaxStep, g.wealthTax(), 1e-9);
    }

    @Test
    void firstPeopleHaveFamilies() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        int old = 0, withChildren = 0;
        for (Person x : e.people) {
            assertTrue(x.parents.isEmpty() || x.parents.size() == 2);
            for (Person parent : x.parents) {
                assertTrue(parent.children.contains(x));
                assertTrue(parent.age() - x.age() >= 17, parent.age() + " and " + x.age());
                assertNotSame(x, parent);
            }
            // nobody is married to a brother or sister
            if (x.age() >= 18 && !x.parents.isEmpty())
                for (Person other : x.family.members)
                    assertTrue(other == x || other.age() < 18 || java.util.Collections.disjoint(other.parents, x.parents));
            if (x.woman)
                assertTrue(x.children.size() <= Math.max(2, x.wantedChildren));
            if (x.age() >= 65) {
                old++;
                withChildren += x.children.isEmpty() ? 0 : 1;
            }
        }
        assertTrue(withChildren > 0.7 * old, withChildren + " of " + old);
    }

    /** once, a farm that closed took its fields with it, and hundreds of people had to work on the land of a few farms */
    @Test
    void fieldsOfClosedFarmsAreUsedAgain() {
        double[] land = new double[2];
        for (int i = 0; i < 2; i++) {
            boolean       stay = i == 1;
            PeopleParams  p    = new PeopleParams();
            p.fieldsStay = stay;
            PeopleEconomy e = new PeopleEconomy(p, 1);
            for (int m = 0; m < 240; m++)
                e.advanceMonth();
            double before = land(e), lost = 0;
            for (Business b : e.businesses.stream().filter(b -> b.farm).limit(9).toList()) {
                lost += b.buildings;
                e.finance.close(b, "test");
            }
            assertEquals(before - lost, land(e), 1e-9);
            assertEquals(stay ? lost : 0, e.finance.freeFields, stay ? 0.1 * lost : 0);
            for (int m = 0; m < 12; m++)
                e.advanceMonth();
            land[i] = land(e) / before;
        }
        assertTrue(land[0] < 0.6 && land[1] > 0.8, land[0] + " and " + land[1] + " of the land is used after a year");
    }

    private static double land(PeopleEconomy e) {
        return e.businesses.stream().filter(b -> b.farm).mapToDouble(b -> b.buildings).sum();
    }
}
