package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DebugToolsTest {
    private static World world(int years) {
        World w = new World(p -> {}, 1);
        for (int m = 0; m < 12 * years; m++)
            w.advanceMonth();
        return w;
    }

    /** if a new kind of business or account is forgotten, its money is missing here */
    @Test
    void moneyMapFindsEveryCoin() {
        World w = world(6);
        for (int m = 0; m < 24; m++) {
            w.advanceMonth();
            MoneyMap map = MoneyMap.of(w);
            assertEquals(map.total, map.money.values().stream().mapToLong(Long::longValue).sum());
        }
        MoneyMap map = MoneyMap.of(w);
        for (MoneyMap.Holder h : MoneyMap.Holder.values())
            assertTrue(map.count.get(h) > 0, h + " is empty\n" + map);
    }

    @Test
    void jobMapFindsEveryWorker() {
        World  w       = world(6);
        JobMap map     = JobMap.of(w);
        int    workers = w.places.stream().mapToInt(e -> e.businesses.stream().mapToInt(b -> b.staff.size()).sum()).sum();
        assertEquals(workers, map.employed);
        assertEquals(w.places.stream().mapToInt(e -> e.businesses.size()).sum(), map.kinds.values().stream().mapToInt(k -> k.businesses).sum());
    }

    /** ships sell after the places finished their month, this must still be counted */
    @Test
    void shipSalesAreCounted() {
        World  w     = world(10);
        double spent = 0, luxuries = 0;
        for (int m = 0; m < 12; m++) {
            for (PeopleStats s : w.advanceMonth())
                spent += s.spent();
            for (PeopleEconomy e : w.places)
                luxuries += e.spentOnLuxuries;
        }
        assertTrue(w.ships() > 0 && luxuries > 0 && luxuries < spent, luxuries + " of " + spent);
    }

    /** every empty job has one history and one reason, and what is built minus what is lost explains the jobs of today */
    @Test
    void emptyJobsAreAllExplained() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        EmptyJobs     j = new EmptyJobs();
        for (int m = 0; m < 60; m++)
            e.advanceMonth();
        double before = 0, after = 0;
        for (int m = 0; m < 120; m++) {
            e.advanceMonth();
            j.add(e, false);
            double jobs = e.businesses.stream().filter(Business::workshop).mapToDouble(b -> b.buildings).sum();
            if (m == 0)
                before = jobs;
            after = jobs;
        }
        assertTrue(j.empty > 0);
        assertEquals(j.empty, j.jobs - j.workers, 1e-6 * j.jobs);
        assertEquals(j.empty, j.neverFilled + j.lost, 1e-6 * j.jobs);
        assertEquals(j.empty, j.noDemand + j.unprofitable + j.noMoney + j.searching, 1e-6 * j.jobs);
        assertEquals(after - before, j.founded + j.grown - j.worn - j.closed, 1e-6 * j.jobs);
    }

    /** the tool must find the same people as the statistics, and every family has one kind */
    @Test
    void aidMapFindsEverybodyWithAid() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        AidMap        a = new AidMap();
        double        aided = 0, people = 0;
        for (int m = 0; m < 120; m++) {
            PeopleStats s = e.advanceMonth();
            a.add(e, m / 12);
            aided += s.aided() * s.people();
            people += s.people();
        }
        assertTrue(aided > 0);
        assertEquals(aided, a.aided, 0.001 * people);
        assertEquals(people, a.people, 1e-6);
        assertEquals(a.aided, a.kinds.values().stream().mapToDouble(k -> k.aided).sum(), 1e-6);
    }

    /** only a woman for whom the tool finds no obstacle gets a child, and every woman has one reason */
    @Test
    void childMapKnowsWhoCanHaveAChild() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        ChildMap      c = new ChildMap();
        for (int m = 0; m < 60; m++)
            c.add(e, e.advanceMonth());
        assertEquals(c.women, c.why.values().stream().mapToInt(x -> x).sum());
        // every woman without obstacle has a child with the chance of the settings
        double expected = c.why.get("can have a child") * e.p.birthChance;
        assertTrue(c.births > 0.7 * expected && c.births < 1.3 * expected, c.births + " births, expected " + expected);
    }

    /** the tool finds every death by hunger and knows the time before it */
    @Test
    void famineWatchFindsEveryFamine() {
        World       w     = new World(p -> p.harvestInPrice = false, 105);
        FamineWatch watch = new FamineWatch(w.places.size());
        int         dead  = 0;
        for (int m = 0; m < 168; m++) {
            List<PeopleStats> stats = w.advanceMonth();
            dead += stats.stream().mapToInt(PeopleStats::starved).sum();
            watch.add(w, stats, w.places.stream().mapToDouble(e -> e.importedFood).toArray());
            if (m == 120)
                w.places.forEach(e -> e.setHarvest(0.4));
        }
        assertTrue(dead > 100, dead + " starved");
        assertEquals(dead, watch.famines.stream().mapToInt(f -> f.dead).sum());
        for (FamineWatch.Famine f : watch.famines) {
            assertTrue(f.at(0).starved() > 0);
            assertEquals(0, f.at(-1).starved());
            assertEquals(f.start - FamineWatch.BEFORE, f.at(-FamineWatch.BEFORE).month());
        }
    }
}
