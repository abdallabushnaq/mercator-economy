package de.bushnaq.abdalla.economy;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** every month of every run is also audited, see {@link Ledger#audit()} */
class EconomyTest {
    /** average of the next 5 years */
    private static double employment(Economy e) {
        return IntStream.range(0, 60).mapToDouble(m -> e.advanceMonth().employment()).average().orElseThrow();
    }

    private static MonthStats run(Economy e, int months) {
        MonthStats s = null;
        for (int m = 0; m < months; m++)
            s = e.advanceMonth();
        return s;
    }

    @Test
    void recoversAfterHalfOfAllFirmsAreDestroyed() {
        IntStream.rangeClosed(1, 6).parallel().forEach(seed -> {
            Economy e = new Economy(new Params(), seed);
            run(e, 360);
            e.disaster(0.5);
            double hit = e.advanceMonth().employment();
            assertTrue(hit < 0.8, "seed " + seed + " the disaster should hurt, employment " + hit);
            run(e, 240);
            double after = employment(e);
            assertTrue(after > 0.95, "seed " + seed + " employment 20 years later " + after);
        });
    }

    @Test
    void sameSeedGivesTheSameHistory() {
        Economy a = new Economy(new Params(), 7);
        Economy b = new Economy(new Params(), 7);
        for (int m = 0; m < 60; m++)
            assertEquals(a.advanceMonth(), b.advanceMonth());
    }

    @Test
    void staysHealthyForACentury() {
        IntStream.rangeClosed(1, 8).parallel().forEach(seed -> {
            Economy e = new Economy(new Params(), seed);
            run(e, 240);
            for (int m = 0; m < 1200; m++) {
                MonthStats s = e.advanceMonth();
                assertTrue(s.employment() > 0.9, "seed " + seed + " " + s);
                assertTrue(s.poorest() > 0.3, "seed " + seed + " " + s);
            }
        });
    }

    /** more money for everybody only makes everything more expensive */
    @Test
    void doubleMoneyDoublesPrices() {
        Params rich = new Params();
        rich.moneyPerHousehold *= 2;
        rich.startPriceFactor = 0.5;// prices do not know yet that there is more money
        MonthStats normal = run(new Economy(new Params(), 3), 1200);
        MonthStats more   = run(new Economy(rich, 3), 1200);
        assertEquals(2, more.price() / normal.price(), 0.1);
        assertEquals(normal.consumption(), more.consumption(), 0.03 * normal.consumption());
    }
}
