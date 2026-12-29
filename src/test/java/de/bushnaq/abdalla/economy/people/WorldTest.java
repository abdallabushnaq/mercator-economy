package de.bushnaq.abdalla.economy.people;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** six places with ships between them; every month the world also checks that no money got lost on the way */
class WorldTest {
    private static final int SEEDS = 4;

    /** averages of years 15 to 40, starved and hungry are sums of all places; a failed harvest starts in year 40 */
    private record Result(double unemployment, double ships, double profit, double luxuryPrice, int hungry, int starvedInFamine) {}

    private static List<Result> run(Consumer<PeopleParams> setup) {
        return IntStream.rangeClosed(1, SEEDS).parallel().mapToObj(seed -> {
            World  w = new World(setup, seed);
            double unemployment = 0, ships = 0, profit = 0, price = 0;
            int    hungry = 0, starved = 0, n = 12 * 25;
            for (int m = 0; m < 12 * 43; m++) {
                List<PeopleStats> stats = w.advanceMonth();
                if (m == 12 * 40)
                    for (int i = 0; i < 6; i += 2)
                        w.places.get(i).setHarvest(0.5);
                if (m >= 12 * 40)
                    starved += stats.stream().mapToInt(PeopleStats::starved).sum();
                else if (m >= 12 * 15) {
                    unemployment += stats.stream().mapToDouble(PeopleStats::unemployment).average().orElseThrow() / n;
                    hungry += stats.stream().mapToInt(PeopleStats::hungry).sum();
                    ships += (double) w.ships() / n;
                    for (PeopleEconomy e : w.places) {
                        MarketWatch luxury = MarketWatch.of(e, Trader.LUXURY);
                        price += luxury.average() / Math.max(1e-9, luxury.wage()) / 6 / n;
                        for (Business b : e.businesses)
                            if (b.trader != null)
                                profit += b.profit / n;
                    }
                }
            }
            return new Result(unemployment, ships, profit, price, hungry, starved);
        }).toList();
    }

    @Test
    void tradersLiveOnLuxuriesAndPreventFamine() {
        List<Result> all = run(p -> {});
        // a very bad harvest can leave some people hungry for a month, that happened in 1 of 192 worlds
        assertTrue(all.stream().filter(r -> r.hungry >= 100).count() <= 1, all.toString());
        for (Result r : all) {
            assertTrue(r.ships > 10 && r.profit > 0, r.toString());
            // luxuries must not cost jobs, competition keeps their price near the cost
            assertTrue(r.unemployment < 0.09, r.toString());
            assertTrue(r.luxuryPrice < 1.6, r.toString());
            assertTrue(r.hungry < 1000, r.toString());
            // half of all places lose half of their harvest
            assertTrue(r.starvedInFamine <= 5, r.toString());
        }
    }

    /** the test above is only worth something if people do starve without ships */
    @Test
    void peopleStarveWithoutTraders() {
        assertTrue(run(p -> p.trade = false).stream().mapToInt(Result::starvedInFamine).sum() > 10);
    }

    @Test
    void neighboursKnowEachOther() {
        double[][] position = new java.util.Random(1).doubles(80).boxed().collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(),
                x -> IntStream.range(0, 40).mapToObj(i -> new double[]{x.get(2 * i), x.get(2 * i + 1)}).toArray(double[][]::new)));
        int[][]    known    = World.neighbourhoods(position, 5);
        for (int i = 0; i < 40; i++) {
            assertTrue(known[i].length >= 6 && known[i].length < 20, "place " + i + " knows " + known[i].length);
            assertTrue(java.util.Arrays.binarySearch(known[i], i) >= 0);
            for (int k : known[i])
                assertTrue(java.util.Arrays.binarySearch(known[k], i) >= 0, i + " knows " + k);
        }
        // in a small world everybody knows everybody
        for (int[] all : World.neighbourhoods(java.util.Arrays.copyOf(position, 6), 5))
            assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5}, all);
    }

    /** once, families saved for luxuries of all places, and a third of the people in a world of 24 places had no work */
    @Test
    void largeWorldsWorkLikeSmallOnes() {
        SpeedWatch w = SpeedWatch.of(24, 1, 8, 1, p -> {});
        assertTrue(w.unemployment() < 0.09 && w.luxuriesPerPerson() > 0.1 && w.ships() > 80, w.toString());
    }

    @Test
    void foodReachesARegionWithoutHarvest() {
        List<RegionalFamine> r = IntStream.range(0, 2).parallel().mapToObj(i -> RegionalFamine.of(18, 1, 12, 0.4, p -> p.trade = i == 0)).toList();
        assertTrue(r.get(0).imported() > 0 && r.get(0).starved() < r.get(1).starved() / 2, r.toString());
    }

    /** a game calculates days, our experiments months */
    @Test
    void thirtyDaysAreAMonth() {
        World days = new World(p -> {}, 1), months = new World(p -> {}, 1);
        for (int m = 0; m < 60; m++) {
            for (int d = 0; d < World.DAYS; d++)
                days.advanceDay();
            months.advanceMonth();
        }
        // the rest of a month that a game has begun
        for (int d = 0; d < 12; d++)
            days.advanceDay();
        assertEquals(months.advanceMonth(), days.advanceMonth());
    }

    /** the same seed must give the same history on every computer */
    @Test
    void threadsDoNotChangeTheHistory() {
        List<Integer> histories = IntStream.of(1, 4, 9).mapToObj(threads -> {
            World w    = new World(SpeedWatch.size(40).andThen(p -> p.threads = threads), 3);
            int   hash = 1;
            for (int m = 0; m < 60; m++)
                for (PeopleStats s : w.advanceMonth())
                    hash = 31 * hash + s.hashCode();
            return hash;
        }).toList();
        assertEquals(1, histories.stream().distinct().count(), histories.toString());
    }

    /** ships used to plan trips for goods that they then refused to load */
    @Test
    void shipsSailForAReason() {
        for (boolean rules : new boolean[]{true, false}) {
            World w = new World(p -> p.onlyWithCargo = p.knowBuyers = rules, 1);
            long  n = 0;
            for (int m = 0; m < 240; m++) {
                w.advanceMonth();
                n += w.shipsWithoutPurpose();
            }
            assertEquals(rules, n == 0, n + " ships without a purpose, rules " + rules);
        }
    }

    /** ships that decide at the same time must not lose or create money, and not depend on the number of threads */
    @Test
    void shipsAtOnceKeepTheMoney() {
        List<Integer> histories = IntStream.of(1, 5).mapToObj(threads -> {
            World w = new World(SpeedWatch.size(40).andThen(p -> {
                p.shipsAtOnce = true;
                p.payDays     = 5;
                p.threads     = threads;
            }), 3);
            long before = w.baseMoney();
            int  hash   = 1;
            for (int m = 0; m < 60; m++) {
                for (PeopleStats s : w.advanceMonth())
                    hash = 31 * hash + s.hashCode();
                assertEquals(before, w.baseMoney(), "month " + m);
                // the markets are closed, all money is where it belongs
                w.places.forEach(e -> e.ledger.audit());
            }
            assertTrue(w.ships() > 40, w.ships() + " ships");
            return hash;
        }).toList();
        assertEquals(histories.get(0), histories.get(1));
    }

    /** places that trade at the same time must not know a common place */
    @Test
    void distantPlacesShareNoNeighbour() {
        java.util.Random r        = new java.util.Random(2);
        double[][]       position = IntStream.range(0, 200).mapToObj(i -> new double[]{r.nextDouble(), r.nextDouble()}).toArray(double[][]::new);
        int[][]          known    = World.neighbourhoods(position, 5);
        int              all      = 0;
        for (List<Integer> group : World.distantGroups(known)) {
            boolean[] taken = new boolean[200];
            for (int i : group) {
                all++;
                for (int k : known[i]) {
                    assertFalse(taken[k], "place " + k + " is known by two places of a group");
                    taken[k] = true;
                }
            }
        }
        assertEquals(200, all);
        // who shares a neighbour with somebody takes turns, exactly one of both waits
        List<Integer> turns  = World.distantGroups(known).stream().flatMap(List::stream).toList();
        int[][]       before = World.earlier(known, turns);
        for (int a = 0; a < 200; a++)
            for (int b = 0; b < a; b++) {
                int     x      = a, y = b;
                boolean common = IntStream.of(known[a]).anyMatch(k -> IntStream.of(known[y]).anyMatch(m -> m == k));
                boolean waits  = IntStream.of(before[a]).anyMatch(k -> k == y), other = IntStream.of(before[b]).anyMatch(k -> k == x);
                assertEquals(common, waits ^ other, a + " and " + b);
                assertFalse(waits && other);
            }
    }

    @Test
    void versionsAreComparedByTheirError() {
        List<String> result = WorldStress.compareFiles(List.of("a;1;2;3", "b;1;1;1"), List.of("a;1;2;3", "b;2;2;2"));
        assertFalse(result.get(0).contains("more than chance"));
        assertTrue(result.get(1).contains("more than chance"));
    }

    @Test
    void placesTakeTurns() {
        World w     = new World(p -> {}, 1);
        int[] month = new int[6];
        for (int d = 0; d < 2 * World.DAYS; d++) {
            w.advanceDay();
            int busy = 0;
            for (PeopleEconomy e : w.places)
                if (e.journal().month() > month[e.place]) {
                    month[e.place]++;
                    busy++;
                }
            assertTrue(busy <= 1, busy + " places on day " + d);
        }
        assertArrayEquals(new int[]{2, 2, 2, 2, 2, 2}, month);
    }

    @Test
    void marketWatchFindsEverySeller() {
        World w = new World(p -> {}, 1);
        for (int m = 0; m < 60; m++)
            w.advanceMonth();
        for (PeopleEconomy e : w.places) {
            int sellers = 0;
            for (int good : new int[]{Trader.FOOD, Trader.COMFORT, Trader.LUXURY})
                sellers += MarketWatch.of(e, good).sellers();
            assertEquals(e.businesses.stream().filter(b -> b.trader == null).count(), sellers);
        }
    }

    /** once, a family spent its savings on a luxury and then the same money again on comforts */
    @Test
    void nobodySpendsMoneyTwice() {
        World w = new World(p -> {
            p.maxWageCut          = 0.03;
            p.monthsBeforeWageCut = 1;
        }, 3);
        for (int m = 0; m < 900; m++) {
            w.advanceMonth();
            if (m == 480)
                for (int i = 0; i < 6; i += 2)
                    w.places.get(i).setHarvest(0.5);
        }
    }

    /** the error of a comparison must be right, or chance looks like a result */
    @Test
    void comparisonKnowsItsError() {
        double[] x = {1, 2, 3, 4};
        assertEquals(2.5, WorldStress.mean(x), 1e-12);
        assertEquals(5 / 3.0, WorldStress.variance(x), 1e-12);
        assertEquals(WorldStress.WITHOUT.size(), WorldStress.WITHOUT.stream().map(WorldStress.Experiment::name).distinct().count());
    }

    @Test
    void priceWatchMeasuresLevelJumpsAndEmptyJobs() {
        WorldStress.PriceWatch w = new WorldStress.PriceWatch(1);
        w.add(0, new MarketWatch(1, 2, 2, 2, 1, 0, 0, 0, 0, 0, 10, 10, 10));
        w.add(0, new MarketWatch(1, 3, 3, 3, 1, 0, 0, 0, 0, 0, 5, 5, 10));
        assertEquals(new WorldStress.Prices(2.5, 3, 0.5, 0.25), w.result());
    }

    @Test
    void ownersCountsEveryBusinessOnce() {
        PeopleEconomy e = new PeopleEconomy(new PeopleParams(), 1);
        for (int m = 0; m < 120; m++)
            e.advanceMonth();
        assertEquals(e.businesses.size(), e.families.stream().mapToInt(f -> f.businesses.size()).sum());
        WorldStress.Owners o = WorldStress.Owners.of(e);
        assertEquals(e.families.stream().mapToInt(f -> f.businesses.size()).max().orElseThrow(), o.most());
        assertTrue(o.largest() > 0 && o.largest() < 1 && o.families() > 0 && o.families() < 1);
    }

    @Test
    void farmWatchCountsNewFarms() {
        PeopleEconomy         e = new PeopleEconomy(new PeopleParams(), 1);
        WorldStress.FarmWatch w = new WorldStress.FarmWatch(1);
        w.add(e);
        assertEquals(e.p.farms, w.result().number());
        assertEquals(0, w.result().founded());
        e.businesses.add(e.newBusiness(true, 0, 0));
        w.add(e);
        assertEquals(e.p.farms + 0.5, w.result().number());
        assertEquals(60, w.result().founded());
        assertEquals(e.p.farms, w.result().fewest());
    }

    @Test
    void creditWatchFindsTheCrash() {
        PeopleEconomy           e = new PeopleEconomy(new PeopleParams(), 1);
        WorldStress.CreditWatch w = new WorldStress.CreditWatch(1);
        PeopleStats             s = e.advanceMonth();
        for (int m = 0; m < 13; m++) {
            // half of the money is loans, a year later loans have fallen by 75%
            double loans = m < 12 ? 100 : 25;
            w.add(java.util.List.of(new PeopleStats(s.people(), 0, 0, 0, 0, 0, m < 12 ? 1 : 1.12, 1, 0, 0, 0, 0, 0, 0, 0, 0, loans, 100 + loans, 0, 0, 0, 0, 0, 0, 0, 0)), java.util.List.of(0.05));
        }
        WorldStress.Credit c = w.result();
        assertEquals(1, c.highest(), 1e-9);
        assertEquals(0.75, c.crash(), 1e-9);
        assertEquals(0.05, c.interest(), 1e-9);
        assertEquals(0.01, c.foodJump(), 1e-9);
        assertEquals(0, c.wageJump(), 1e-9);
    }

    /** once, farms sold below cost after a bad harvest until they had no money for wages, and many more people starved */
    @Test
    void farmsRaiseThePriceAfterABadHarvest() {
        int[] starved = new int[2];
        for (int i = 0; i < 2; i++) {
            boolean known = i == 1;
            World   w     = new World(p -> p.harvestInPrice = known, 105);
            for (int m = 0; m < 168; m++) {
                for (PeopleStats s : w.advanceMonth())
                    starved[i] += s.starved();
                if (m == 120)
                    for (PeopleEconomy e : w.places)
                        e.setHarvest(0.4);
            }
        }
        assertTrue(starved[0] > 200 && starved[1] < starved[0] / 2, starved[0] + " starved, with the real cost " + starved[1]);
    }

    /** once, the program stopped because a child without any family was the last one in its place */
    @Test
    void worldGoesOnWhenAPlaceDiesOut() {
        World w = new World(p -> {}, 1);
        for (int m = 0; m < 12; m++)
            w.advanceMonth();
        PeopleEconomy lost     = w.places.get(0);
        int           children = 0;
        for (Person x : lost.people)
            if (x.age() >= lost.p.adultAge)
                x.hunger = 1000;
            else
                children++;
        assertTrue(children > 0);
        w.advanceMonth();
        assertEquals(0, lost.people.size());
        assertEquals(0, lost.families.size());
        for (int m = 0; m < 60; m++)
            w.advanceMonth();
        assertTrue(w.places.get(1).people.size() > 500);
    }
}
