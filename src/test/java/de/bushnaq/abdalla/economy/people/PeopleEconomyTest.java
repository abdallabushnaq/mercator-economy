package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** nobody gets more productive and the amount of money is constant; every month is also audited by the ledger */
class PeopleEconomyTest {
    private static final int SEEDS = 6;

    private static PeopleMain.Run[] run(String experiment, int years) {
        PeopleMain.Experiment x = PeopleMain.EXPERIMENTS.stream().filter(e -> e.name().equals(experiment)).findFirst().orElseThrow();
        return IntStream.rangeClosed(1, SEEDS).parallel().mapToObj(seed -> PeopleMain.run(x, seed, years)).toArray(PeopleMain.Run[]::new);
    }

    private static void assertHealthy(PeopleMain.Run r) {
        assertTrue(r.people() > 700, r.toString());
        assertEquals(0, r.starvedLater(), r.toString());
        assertTrue(r.unemployment() < 0.15, r.toString());
    }

    @Test
    void nobodyStarvesInNormalTimes() {
        for (PeopleMain.Run r : run("normal", 200)) {
            assertHealthy(r);
            assertEquals(0, r.starvedEarly(), r.toString());
        }
    }

    @Test
    void recoversFromWrongStartPrices() {
        for (String name : new String[]{"start prices x4", "start prices /4", "prices, wages x4"})
            for (PeopleMain.Run r : run(name, 120)) {
                assertHealthy(r);
                assertTrue(r.starvedEarly() < 100, name + " " + r);
            }
    }

    @Test
    void recoversFromLosingHalfOfAllJobsAndStocks() {
        for (PeopleMain.Run r : run("half jobs+stock lost", 150))
            assertHealthy(r);
    }

    @Test
    void aFailedHarvestIsHardButNotTheEnd() {
        for (PeopleMain.Run r : run("half harvest, 1 year", 150)) {
            assertTrue(r.people() > 700, r.toString());
            assertTrue(r.starvedLater() < 50, r.toString());
        }
    }

    @Test
    void sameSeedGivesTheSameHistory() {
        PeopleEconomy a = new PeopleEconomy(new PeopleParams(), 7);
        PeopleEconomy b = new PeopleEconomy(new PeopleParams(), 7);
        for (int m = 0; m < 240; m++)
            assertEquals(a.advanceMonth(), b.advanceMonth());
    }
}
