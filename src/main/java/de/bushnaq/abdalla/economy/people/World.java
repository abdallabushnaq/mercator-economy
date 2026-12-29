package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Several places with their own people, banks, state and harvest. Only traders connect them: they buy where a good is
 * cheap, travel, and sell where it is expensive.
 */
public final class World {
    static final int            DAYS = 30;
    private static final double UNIT = Ledger.UNIT;

    private final long              baseMoney;
    private final int[][]           distance;
    /** places that people in a place know, itself included, in ascending order */
    private final int[][]           known;
    /** days between the two places farthest from each other that a place knows */
    private final int[]             reach;
    /** true: no ship can sail or trade */
    boolean                         blockade;
    private int                     month;
    private final PeopleParams      p;
    final List<PeopleEconomy>       places  = new ArrayList<>();
    private final Random            random;
    /** expected yearly profit of a new ship, compared to its price, average of the last year */
    private final double[]          shipYield;
    /** average prices of the last two years in every place */
    private final double[]          usualFood, usualComfort;
    /** money that families want to spend on every luxury in every place, and what they spent on it this month */
    private final double[][]        wished, soldFor;
    /** by place and kind of good, null if not made yet this month */
    private final List<Business>[][] sellers;
    /** what the businesses of a place sell to and buy from ships, best price first; null after something was traded */
    private final Offer[][][]       supplies, demands;
    private final List<Trader>      traders = new ArrayList<>();
    /** cargo of the ships that are in a place or on their way to it: food, comforts and every luxury; the first is negative if it must be counted again */
    private final long[][]          coming;
    /** the same ships by the place they are in or sail to */
    private final List<List<Trader>> bound  = new ArrayList<>();
    /** the same ships by their home, and those that were founded today */
    private final List<List<Trader>> fleet = new ArrayList<>(), newShips = new ArrayList<>();
    /** ships that are in port today and can trade */
    private final List<List<Trader>> arrivals = new ArrayList<>();
    /** all places in the order of their turns, and for every place those it has to wait for and those that wait for it */
    private final List<PeopleEconomy> inTurn;
    private final int[][]            before, after;
    /** what was sold in every place today: food, comforts, luxuries */
    private final double[][]         moved;
    /** every place has its own chance, so it does not matter which one trades first */
    private final Random[]           portRandom;
    /** null if everything runs on one thread */
    private final ForkJoinPool       pool;

    // counted during one month
    /** units delivered */
    double foodMoved, comfortsMoved, luxuriesMoved;
    int    gaveUp;
    /** day of the month, the next one to calculate */
    private int day;
    /** the last month of every place */
    private final PeopleStats[] latest;
    /** computing time of all trade so far, only for {@link SpeedWatch} */
    long   tradeNanos;

    /** @param setup is applied to the settings of every place */
    public World(Consumer<PeopleParams> setup, long seed) {
        p = new PeopleParams();
        setup.accept(p);
        random = new Random(seed);
        pool   = p.threads > 1 ? new ForkJoinPool(p.threads) : null;
        double[][] position = new double[p.places][2];
        double     sum      = 0;
        double[]   soil     = new double[p.places];
        for (int i = 0; i < p.places; i++) {
            position[i] = new double[]{random.nextDouble(), random.nextDouble()};
            // evenly spread from poor to rich
            soil[i] = p.places == 1 ? 1 : 1 + p.soilSpread * (2.0 * i / (p.places - 1) - 1);
        }
        distance = distances(position, p.longestTravel);
        known    = neighbourhoods(position, p.neighbours);
        reach    = new int[p.places];
        for (int i = 0; i < p.places; i++)
            for (int a : known[i])
                for (int b : known[i])
                    reach[i] = Math.max(reach[i], distance[a][b]);
        for (int i = 0; i < p.places; i++) {
            PeopleParams local = new PeopleParams();
            setup.accept(local);
            // nobody saves for a luxury from a place that nobody here knows
            local.luxuryKinds = p.luxuries && p.places > 1 ? known[i].length : 0;
            local.ownLuxury   = slot(i, i);
            local.farmOutput *= soil[i];
            PeopleEconomy e = new PeopleEconomy(local, seed * 1000 + i);
            e.world = this;
            e.place = i;
            places.add(e);
            bound.add(new ArrayList<>());
            arrivals.add(new ArrayList<>());
            fleet.add(new ArrayList<>());
            newShips.add(new ArrayList<>());
        }
        // places that can trade at the same time follow each other, so there is always enough to do
        List<Integer> turns = distantGroups(known).stream().flatMap(List::stream).toList();
        inTurn       = turns.stream().map(places::get).toList();
        before       = earlier(known, turns);
        after        = IntStream.range(0, p.places).mapToObj(i -> turns.stream().mapToInt(k -> k).filter(k -> IntStream.of(before[k]).anyMatch(b -> b == i)).toArray()).toArray(int[][]::new);
        moved        = new double[p.places][Trader.LUXURY + 1];
        portRandom   = IntStream.range(0, p.places).mapToObj(i -> new Random(seed * 1_000_003 + i)).toArray(Random[]::new);
        shipYield    = new double[p.places];
        wished       = new double[p.places][];
        soldFor      = new double[p.places][];
        coming       = new long[p.places][];
        for (int i = 0; i < p.places; i++) {
            wished[i]  = new double[known[i].length];
            soldFor[i] = new double[known[i].length];
            coming[i]  = new long[Trader.LUXURY + known[i].length];
            coming[i][0] = -1;
        }
        sellers      = newLists(p.places);
        supplies     = new Offer[p.places][Trader.LUXURY + 1][];
        demands      = new Offer[p.places][Trader.LUXURY + 1][];
        usualFood    = places.stream().mapToDouble(e -> e.foodPrice).toArray();
        usualComfort = places.stream().mapToDouble(e -> e.finance == null ? 1 : e.finance.material).toArray();
        latest    = new PeopleStats[p.places];
        baseMoney = baseMoney();
    }

    private static double length(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** days between all places */
    private static int[][] distances(double[][] position, int longest) {
        int[][] days = new int[position.length][position.length];
        double  far  = 1e-9;
        for (double[] a : position)
            for (double[] b : position)
                far = Math.max(far, length(a, b));
        for (int i = 0; i < days.length; i++)
            for (int k = 0; k < days.length; k++)
                days[i][k] = i == k ? 0 : Math.max(1, (int) Math.ceil(longest * length(position[i], position[k]) / far));
        return days;
    }

    /** the nearest places of every place; who is known by a place knows it too, so goods can flow both ways */
    static int[][] neighbourhoods(double[][] position, int neighbours) {
        int         n    = position.length;
        boolean[][] knows = new boolean[n][n];
        for (int i = 0; i < n; i++) {
            double[] here = position[i];
            int      self = i;
            knows[i][i] = true;
            IntStream.range(0, n).filter(k -> k != self).boxed().sorted(Comparator.comparingDouble(k -> length(here, position[k]))).limit(neighbours)
                    .forEach(k -> knows[self][k] = knows[k][self] = true);
        }
        return IntStream.range(0, n).mapToObj(i -> IntStream.range(0, n).filter(k -> knows[i][k]).toArray()).toArray(int[][]::new);
    }

    /** position of the luxury made in one place in the lists of another, negative if it is not known there */
    private int slot(int place, int maker) {
        return Arrays.binarySearch(known[place], maker);
    }

    /** days of the longest trip in the neighbourhood of a place */
    int reach(PeopleEconomy e) {
        return reach[e.place];
    }

    int[] known(PeopleEconomy e) {
        return known[e.place];
    }

    @SuppressWarnings("unchecked")
    private static List<Business>[][] newLists(int places) {
        List<Business>[][] all = new List[places][];
        for (int i = 0; i < places; i++)
            all[i] = newLists();
        return all;
    }

    @SuppressWarnings("unchecked")
    private static List<Business>[] newLists() {
        return new List[Trader.LUXURY + 1];
    }

    private long baseMoney() {
        long sum = 0;
        for (PeopleEconomy e : places)
            sum += e.ledger.money() - e.ledger.credit();
        return sum;
    }

    /** the rest of the month, or a whole one if it has just begun. @return the numbers of every place */
    public List<PeopleStats> advanceMonth() {
        do
            advanceDay();
        while (day > 0);
        return List.of(latest);
    }

    /** ships sail every day, and some places have their day of the month: wages, shopping, births and everything else that is not trade */
    public void advanceDay() {
        if (day == 0) {
            if (month % 12 == 0 && p.harvestSpread > 0)
                for (PeopleEconomy e : places)
                    e.setHarvest(Math.clamp(1 + p.harvestSpread * random.nextGaussian(), p.worstHarvest, p.bestHarvest));
            month++;
        }
        List<PeopleEconomy> today = places.stream().filter(e -> monthDay(e) == day).toList();
        if (pool == null || today.size() < 2)
            today.forEach(this::advanceMonth);
        else
            pool.submit(() -> today.parallelStream().forEach(this::advanceMonth)).join();
        // always in the same order, no matter which place was ready first
        for (PeopleEconomy e : today) {
            traders.addAll(newShips.get(e.place));
            newShips.get(e.place).clear();
        }
        long start = System.nanoTime();
        if (day == 0) {
            for (PeopleEconomy e : places)
                e.importedFood = 0;
            foodMoved = comfortsMoved = luxuriesMoved = 0;
            gaveUp    = 0;
        }
        if (p.trade && p.factories) {
            for (PeopleEconomy e : places)
                if (monthDay(e) == day)
                    openMarket(e.place);
            if (!blockade)
                trade();
            // the last day before the next month of a place
            int next = (day + 1) % DAYS;
            if (!blockade)
                for (PeopleEconomy e : places)
                    if (monthDay(e) == next)
                        luxuryPrices(e);
            forDistantPlaces(e -> monthDay(e) == next, this::watchPrices);
        }
        tradeNanos += System.nanoTime() - start;
        day = (day + 1) % DAYS;
        if (day == 0 && baseMoney() != baseMoney)
            throw new IllegalStateException("month " + month + ": money got lost between the places");
    }

    /** several places can do this at the same time, so it must not change anything outside of this place */
    private void advanceMonth(PeopleEconomy e) {
        latest[e.place] = e.advanceMonth();
    }

    /** day of the month on which people of a place are paid and go shopping; spread evenly, so no day has much more to calculate */
    private int monthDay(PeopleEconomy e) {
        return p.ownDays ? e.place * DAYS / places.size() : 0;
    }

    /** everything known about sellers and customers of this place is a month old */
    private void openMarket(int place) {
        Arrays.fill(wished[place], Double.NaN);
        Arrays.fill(soldFor[place], 0);
        sellers[place] = newLists();
        Arrays.fill(supplies[place], null);
        Arrays.fill(demands[place], null);
    }

    int ships() {
        return traders.size();
    }

    int distance(PeopleEconomy a, PeopleEconomy b) {
        return distance[a.place][b.place];
    }

    // ---------------------------------------------------------------- traders

    /** one day of all ships */
    private void trade() {
        for (Trader t : List.copyOf(traders))
            if (t.business.closed || t.home.families.isEmpty())
                remove(t);
        for (Trader t : traders) {
            // the market in this port has changed
            if (monthDay(t.at) == day)
                t.idle = false;
            Business b = t.business;
            // who does not earn enough with a ship looks for other work, and so does the crew
            if (monthDay(t.home) == day)
                t.quits |= b.months > p.patience && b.profit <= 0 && random.nextDouble() < p.giveUpChance;
        }
        Collections.shuffle(traders, random);
        for (Trader t : List.copyOf(traders))
            if (t.daysLeft > 0 && --t.daysLeft > 0 || t.idle)
                continue;
            else if (t.quits)
                // this changes its home, which can be far away
                quit(t);
            else
                arrivals.get(t.to.place).add(t);
        forDistantPlaces(e -> !arrivals.get(e.place).isEmpty(), e -> {
            for (Trader t : arrivals.get(e.place))
                inPort(t);
            arrivals.get(e.place).clear();
        });
        for (int i = 0; i < moved.length; i++) {
            foodMoved += moved[i][Trader.FOOD];
            comfortsMoved += moved[i][Trader.COMFORT];
            luxuriesMoved += moved[i][Trader.LUXURY];
            Arrays.fill(moved[i], 0);
        }
        for (Trader t : traders)
            if (monthDay(t.at) == (day + 1) % DAYS)
                t.waiting = t.idle && t.cargo() > 0 ? t.waiting + 1 : 0;
    }

    /**
     * Places that know no common place can trade at the same time, because a ship only changes places that are known in its port.
     * The others take turns, always in the same order, so the results do not depend on the number of threads. A place starts as soon as
     * those before it are done, nobody waits for the whole world.
     */
    private void forDistantPlaces(Predicate<PeopleEconomy> which, Consumer<PeopleEconomy> action) {
        List<PeopleEconomy> busy = inTurn.stream().filter(which).toList();
        if (pool == null || busy.size() < 2) {
            busy.forEach(action);
            return;
        }
        boolean[] takesPart = new boolean[places.size()];
        for (PeopleEconomy e : busy)
            takesPart[e.place] = true;
        AtomicIntegerArray          waitsFor = new AtomicIntegerArray(places.size());
        List<PeopleEconomy>         first    = new ArrayList<>();
        CountDownLatch              open     = new CountDownLatch(busy.size());
        AtomicReference<Throwable>  error    = new AtomicReference<>();
        for (PeopleEconomy e : busy) {
            int n = 0;
            for (int k : before[e.place])
                if (takesPart[k])
                    n++;
            waitsFor.set(e.place, n);
            if (n == 0)
                first.add(e);
        }
        for (PeopleEconomy e : first)
            pool.execute(() -> takeTurn(e, action, takesPart, waitsFor, open, error));
        try {
            open.await();
        } catch (InterruptedException x) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(x);
        }
        if (error.get() != null)
            throw new IllegalStateException(error.get().getMessage(), error.get());
    }

    private void takeTurn(PeopleEconomy e, Consumer<PeopleEconomy> action, boolean[] takesPart, AtomicIntegerArray waitsFor, CountDownLatch open, AtomicReference<Throwable> error) {
        try {
            // after an error the others only finish waiting
            if (error.get() == null)
                action.accept(e);
        } catch (Throwable x) {
            error.compareAndSet(null, x);
        }
        for (int k : after[e.place])
            if (takesPart[k] && waitsFor.decrementAndGet(k) == 0)
                pool.execute(() -> takeTurn(places.get(k), action, takesPart, waitsFor, open, error));
        open.countDown();
    }

    /** for every place those that know a common place and have their turn earlier */
    static int[][] earlier(int[][] known, List<Integer> inTurn) {
        int[][] earlier = new int[known.length][];
        for (int i = 0; i < inTurn.size(); i++) {
            boolean[] mine = new boolean[known.length];
            for (int k : known[inTurn.get(i)])
                mine[k] = true;
            earlier[inTurn.get(i)] = inTurn.subList(0, i).stream().mapToInt(k -> k).filter(k -> overlaps(mine, known[k])).toArray();
        }
        return earlier;
    }

    /** groups of places that have no neighbour in common */
    static List<List<Integer>> distantGroups(int[][] known) {
        List<List<Integer>> groups = new ArrayList<>();
        List<boolean[]>     taken  = new ArrayList<>();
        for (int i = 0; i < known.length; i++) {
            int g = 0;
            while (g < groups.size() && overlaps(taken.get(g), known[i]))
                g++;
            if (g == groups.size()) {
                groups.add(new ArrayList<>());
                taken.add(new boolean[known.length]);
            }
            groups.get(g).add(i);
            for (int k : known[i])
                taken.get(g)[k] = true;
        }
        return groups;
    }

    private static boolean overlaps(boolean[] taken, int[] places) {
        for (int k : places)
            if (taken[k])
                return true;
        return false;
    }

    private void quit(Trader t) {
        t.at = t.to;
        coming[t.at.place][0] = -1;
        // the cargo is sold at any price
        t.waiting = p.traderPatience + 1;
        if (t.cargo() > 0)
            sell(t);
        t.home.finance.close(t.business, "trade does not pay any more");
        gaveUp++;
        remove(t);
    }

    private void inPort(Trader t) {
        t.at = t.to;
        coming[t.at.place][0] = -1;
        // a ship without enough crew stays in port
        if (t.business.labour() < p.shipCrew / 2) {
            t.idle = true;
            return;
        }
        if (t.cargo() > 0)
            sell(t);
        if (t.cargo() > 0) {
            PeopleEconomy better = betterMarket(t);
            if (better != null)
                sail(t, better);
            else
                t.idle = true;
            return;
        }
        Route best = bestRoute(t.at, t.capacity(), t.cash(), t.business.wage * t.business.labour());
        if (best == null) {
            t.idle = true;
            return;
        }
        if (best.from == t.at)
            load(t, best);
        sail(t, best.from == t.at ? best.to : best.from);
    }

    private void remove(Trader t) {
        traders.remove(t);
        fleet.get(t.home.place).remove(t);
        bound.get(t.to.place).remove(t);
        coming[t.to.place][0] = -1;
    }

    private void sail(Trader t, PeopleEconomy to) {
        bound.get(t.to.place).remove(t);
        bound.get(to.place).add(t);
        coming[t.to.place][0] = coming[to.place][0] = -1;
        t.to       = to;
        t.daysLeft = distance(t.at, to);
    }

    /** what a local business pays traders, up to twice the usual price here if its stores are empty */
    private double offers(PeopleEconomy e, Business b) {
        double target = b.expectedSales * (b.farm ? p.stockMonthsFood : p.stockMonthsComfort);
        // half of the normal stock is no emergency yet
        double empty  = target <= 0 ? 0 : Math.clamp(1 - 2 * b.account.goods() / UNIT / target, 0, 1);
        double usual  = (b.farm ? usualFood : usualComfort)[e.place];
        return (1 - p.resellMargin) * (b.farm ? Math.max(b.price, usual * (1 + p.urgency * empty)) : b.price);
    }

    /** what a local business still wants to buy from traders, in units */
    private double wants(PeopleEconomy e, Business b) {
        double price  = offers(e, b);
        double target = b.expectedSales * (b.farm ? p.stockMonthsFood : p.stockMonthsComfort);
        double cash   = b.account.money() / UNIT - 0.5 * b.wage * b.labour();
        return Math.max(0, Math.min(target - b.account.goods() / UNIT, cash / price));
    }

    /** what a local business sells to traders, it keeps half of the stock it normally wants */
    private double spare(Business b) {
        double target = b.expectedSales * (b.farm ? p.stockMonthsFood : p.stockMonthsComfort);
        return Math.max(0, b.account.goods() / UNIT - 0.5 * target);
    }

    /** only traders come and go while ships trade, so every list is made once a month */
    private List<Business> sellers(PeopleEconomy e, int good) {
        if (good >= Trader.LUXURY && e.place != good - Trader.LUXURY)
            return List.of();
        int kind = Math.min(good, Trader.LUXURY);
        if (sellers[e.place][kind] == null)
            sellers[e.place][kind] = e.businesses.stream().filter(b -> kind == Trader.FOOD ? b.farm : kind == Trader.COMFORT ? b.workshop() : b.luxury).toList();
        return sellers[e.place][kind];
    }

    private void sell(Trader t) {
        coming[t.at.place][0] = -1;
        if (t.good >= Trader.LUXURY) {
            sellLuxury(t);
            return;
        }
        Business       own    = t.business;
        List<Business> buyers = new ArrayList<>(sellers(t.at, t.good));
        buyers.sort(Comparator.comparingDouble(b -> -offers(t.at, b)));
        // later any price is better than nothing
        double least = t.waiting > p.traderPatience ? 0 : t.paid / t.cargo();
        for (Business b : buyers) {
            double price = offers(t.at, b);
            if (price < least || own.account.goods() == 0)
                break;
            long goods = Math.min(own.account.goods(), (long) (wants(t.at, b) * UNIT));
            long money = Math.min((long) (goods * price), b.account.money());
            if (goods <= 0)
                continue;
            double cost  = t.paid * goods / own.account.goods();
            double stock = b.account.goods();
            move(t.home, own, t.at, b, goods, money);
            changed(t.at, t.good);
            t.paid -= cost;
            own.income += money / UNIT - cost;
            b.costs += money / UNIT;
            // customers pay for expensive imports, mixed with what was already in store
            b.price = Math.max(b.price, (stock * b.price + goods * price / (1 - p.resellMargin)) / (stock + goods));
            if (t.good == Trader.FOOD) {
                moved[t.at.place][Trader.FOOD] += goods / UNIT;
                t.at.importedFood += goods / UNIT;
            } else
                moved[t.at.place][Trader.COMFORT] += goods / UNIT;
        }
        // a rest that is not worth the time
        if (t.cargo() > 0 && t.cargo() < 0.02 * p.cargoPerCrew * p.shipCrew) {
            own.costs += t.paid;
            t.paid = 0;
            t.home.ledger.consume(own.account, own.account.goods());
        }
    }

    /** families buy directly from the ship */
    private void sellLuxury(Trader t) {
        int      kind = slot(t.at.place, t.good - Trader.LUXURY);
        Business own  = t.business;
        if (kind < 0 || t.at.place == t.good - Trader.LUXURY)
            return;
        double price = t.at.luxuryPrice[kind];
        if (t.waiting <= p.traderPatience && price < t.paid / t.cargo())
            return;
        double before = own.account.goods();
        double earned = 0;
        List<Family> customers = new ArrayList<>(t.at.families);
        wished(t.at, kind);
        double[] all    = wished[t.at.place];
        Random   random = portRandom[t.at.place];
        // nobody is asked any more if nobody has money for it
        for (int i = 0; i < customers.size() && own.account.goods() > 0 && all[kind] > 1e-6; i++) {
            // anybody who was not asked yet, most ships are empty long before everybody was
            Collections.swap(customers, i, i + random.nextInt(customers.size() - i));
            Family f = customers.get(i);
            if (f.wishes.length == 0 || f.wishes[kind] <= 0)
                continue;
            double freeBefore = Math.max(0, t.at.free(f) / UNIT), wish = f.wishes[kind];
            long money = Math.min((long) (f.wishes[kind] * UNIT), Math.max(0, t.at.free(f)));
            long goods = Math.min(own.account.goods(), (long) (money / price));
            if (goods <= 0)
                continue;
            money = Math.min(money, (long) (goods * price));
            if (t.home == t.at)
                t.home.ledger.trade(own.account, f.account, goods, money);
            else
                t.home.ledger.export(own.account, t.at.ledger, f.account, goods, money);
            t.at.luxuryBought(f, goods, money);
            f.wishes[kind] = Math.max(0, f.wishes[kind] - money / UNIT);
            // only what this customer still wants has changed, the monthly count removes rounding errors
            double free = Math.max(0, t.at.free(f) / UNIT);
            for (int k = 0; k < all.length; k++)
                all[k] = Math.max(0, all[k] + Math.min(f.wishes[k], free) - Math.min(k == kind ? wish : f.wishes[k], freeBefore));
            earned += money / UNIT;
            moved[t.at.place][Trader.LUXURY] += goods / UNIT;
        }
        soldFor[t.at.place][kind] += earned;
        double cost = before == 0 ? 0 : t.paid * (before - own.account.goods()) / before;
        t.paid -= cost;
        own.income += earned - cost;
        if (own.account.goods() == 0)
            t.paid = 0;
    }

    /** money that families want to spend on this luxury */
    private double wished(PeopleEconomy e, int kind) {
        int place = e.place;
        // counting again is only needed after a sale
        if (Double.isNaN(wished[place][kind]))
            countWishes(e, wished[place]);
        return wished[place][kind];
    }

    /** all luxuries at once, because looking at every family takes the time */
    private static void countWishes(PeopleEconomy e, double[] sum) {
        Arrays.fill(sum, 0);
        for (Family f : e.families)
            if (f.wishes.length > 0) {
                double free = Math.max(0, e.free(f) / UNIT);
                for (int k = 0; k < sum.length; k++)
                    sum[k] += Math.min(f.wishes[k], free);
            }
    }

    /** luxuries get dearer where ships leave customers behind, and cheaper where cargo stays unsold */
    private void luxuryPrices(PeopleEconomy e) {
        for (int k = 0; k < e.luxuryPrice.length; k++) {
            int maker = known[e.place][k];
            if (e.place == maker)
                continue;
            boolean unsold = false;
            for (Trader t : bound.get(e.place))
                unsold |= t.idle && t.at == e && t.good == Trader.LUXURY + maker && t.cargo() > 0;
            double left   = wished(e, k);
            double all    = left + soldFor[e.place][k];
            // only customers with money count
            double change = unsold || all < 1e-6 ? -1 : Math.clamp(2 * (left / all - p.luxuryUnmet), -1, 1);
            e.luxuryPrice[k] = Math.clamp(e.luxuryPrice[k] * (1 + p.luxuryPriceStep * change), 0.1, 50);
        }
    }

    private void changed(PeopleEconomy e, int good) {
        supplies[e.place][Math.min(good, Trader.LUXURY)] = null;
        demands[e.place][Math.min(good, Trader.LUXURY)]  = null;
    }

    private static void move(PeopleEconomy from, Business seller, PeopleEconomy to, Business buyer, long goods, long money) {
        if (from == to)
            from.ledger.trade(seller.account, buyer.account, goods, money);
        else
            from.ledger.export(seller.account, to.ledger, buyer.account, goods, money);
    }

    private void load(Trader t, Route r) {
        List<Business> sellers = new ArrayList<>(sellers(t.at, r.good));
        sellers.sort(Comparator.comparingDouble(b -> b.price));
        double left = r.amount;
        t.cashLeft = t.cash();
        t.good = r.good;
        // the last ones are too expensive to earn something
        sellers.removeIf(b -> b.price > 0.95 * r.sellPrice || spare(b) <= 0);
        if (p.manySuppliers) {
            // a bit from everybody, more from the cheaper ones
            double sum = 0;
            for (Business b : sellers)
                sum += spare(b) * Math.pow(b.price, -p.priceSense);
            double amount = left;
            for (Business b : sellers)
                left -= load(t, b, Math.min(left, amount * spare(b) * Math.pow(b.price, -p.priceSense) / sum));
        }
        // the rest from the cheapest
        for (Business b : sellers)
            left -= load(t, b, left);
    }

    /** @return the amount bought */
    private double load(Trader t, Business b, double wanted) {
        long goods = (long) (Math.min(Math.min(wanted, spare(b)), t.cashLeft / b.price) * UNIT);
        if (goods <= 0)
            return 0;
        long money = (long) (goods * b.price);
        move(t.at, b, t.home, t.business, goods, money);
        changed(t.at, t.good);
        b.demand += goods / UNIT;
        b.shipDemand += goods / UNIT;
        b.income += money / UNIT;
        t.paid += money / UNIT;
        t.cashLeft -= money / UNIT;
        return goods / UNIT;
    }

    // ---------------------------------------------------------------- what traders know

    private record Route(PeopleEconomy from, PeopleEconomy to, int good, double amount, double sellPrice, double gain, double profitPerMonth) {}

    /** in a port traders hear the prices of the places known there, and which ships already bring something */
    private Route bestRoute(PeopleEconomy at, double capacity, double cash, double wages) {
        Route best = null;
        int[] near = known[at.place];
        for (int g = 0; g < Trader.LUXURY + (p.luxuries && p.places > 1 ? near.length : 0); g++) {
            int     good   = g < Trader.LUXURY ? g : Trader.LUXURY + near[g - Trader.LUXURY];
            Offer[] supply = new Offer[near.length], demand = new Offer[near.length];
            for (int i = 0; i < near.length; i++) {
                PeopleEconomy e = places.get(near[i]);
                supply[i] = supply(e, good, capacity);
                demand[i] = good == Trader.FOOD ? expected(at, e, capacity) : demand(e, good, capacity);
            }
            for (int i = 0; i < near.length; i++)
                for (int k = 0; k < near.length; k++) {
                    if (i == k || supply[i].amount <= 0 || demand[k].amount <= 0)
                        continue;
                    double amount = Math.min(Math.min(supply[i].amount, demand[k].amount), Math.min(capacity, cash / supply[i].price));
                    double gain   = amount * (demand[k].price - supply[i].price);
                    double profit = gain * DAYS / (distance[at.place][near[i]] + distance[near[i]][near[k]]);
                    if (gain > 0 && profit > p.worthwhileTrip * wages && (best == null || profit > best.profitPerMonth))
                        best = new Route(places.get(near[i]), places.get(near[k]), good, amount, demand[k].price, gain, profit);
                }
        }
        return best;
    }

    private record Offer(double amount, double price) {}

    /** average price of a full ship, from the cheapest sellers */
    private Offer supply(PeopleEconomy e, int good, double capacity) {
        if (good >= Trader.LUXURY && e.place != good - Trader.LUXURY)
            return new Offer(0, 0);
        int kind = Math.min(good, Trader.LUXURY);
        if (supplies[e.place][kind] == null) {
            List<Business> list = new ArrayList<>(sellers(e, good));
            list.sort(Comparator.comparingDouble(b -> b.price));
            supplies[e.place][kind] = list.stream().map(b -> new Offer(spare(b), b.price)).toArray(Offer[]::new);
        }
        double amount = 0, money = 0;
        for (Offer o : supplies[e.place][kind]) {
            double part = Math.min(o.amount, capacity - amount);
            amount += part;
            money += part * o.price;
        }
        return new Offer(amount, amount == 0 ? 0 : money / amount);
    }

    /** cargo of all ships that are in this place or on their way to it, in units */
    private double coming(PeopleEconomy e, int good) {
        int i = good < Trader.LUXURY ? good : Trader.LUXURY + slot(e.place, good - Trader.LUXURY);
        // a luxury that nobody knows here
        if (i < 0 || good >= Trader.LUXURY && i < Trader.LUXURY)
            return 0;
        long[] cargo = coming[e.place];
        // counting again is only needed after one of these ships came, left, loaded or sold something
        if (cargo[0] < 0) {
            Arrays.fill(cargo, 0);
            for (Trader t : bound.get(e.place)) {
                int k = t.good < Trader.LUXURY ? t.good : Trader.LUXURY + Math.max(0, slot(e.place, t.good - Trader.LUXURY));
                // whole numbers, so the order of the ships does not matter
                cargo[k] += t.business.account.goods();
            }
        }
        return cargo[i] / (double) UNIT;
    }

    /** average price for a full ship, after everything that is already on its way was sold */
    private Offer demand(PeopleEconomy e, int good, double capacity) {
        double coming = coming(e, good);
        if (good >= Trader.LUXURY) {
            int kind = slot(e.place, good - Trader.LUXURY);
            if (kind < 0 || e.place == good - Trader.LUXURY)
                return new Offer(0, 0);
            double price = e.luxuryPrice[kind];
            return new Offer(Math.clamp(wished(e, kind) / price - coming, 0, capacity), price);
        }
        if (demands[e.place][good] == null) {
            List<Business> list = new ArrayList<>(sellers(e, good));
            list.sort(Comparator.comparingDouble(b -> -offers(e, b)));
            demands[e.place][good] = list.stream().map(b -> new Offer(wants(e, b), offers(e, b))).toArray(Offer[]::new);
        }
        double amount = 0, money = 0;
        for (Offer o : demands[e.place][good]) {
            double part    = o.amount;
            double covered = Math.min(part, coming);
            coming -= covered;
            part = Math.min(part - covered, capacity - amount);
            amount += part;
            money += part * o.price;
        }
        return new Offer(amount, amount == 0 ? 0 : money / amount);
    }

    /** traders hear about failed harvests and expect food to get scarce and expensive before it happens */
    private Offer expected(PeopleEconomy at, PeopleEconomy e, double capacity) {
        Offer  now  = demand(e, Trader.FOOD, capacity);
        double lost = 1 - e.harvest();
        if (p.foresight == 0 || lost <= p.harvestSpread)
            return now;
        double stock = 0, sales = 0, price = 0, coming = coming(e, Trader.FOOD);
        for (Business b : sellers(e, Trader.FOOD))
            if (b.farm) {
                stock += b.account.goods() / UNIT;
                sales += b.expectedSales;
                price += b.price * b.expectedSales;
            }
        if (sales <= 0)
            return now;
        double months  = distance(at, e) / (double) DAYS + 1;
        double normal  = p.stockMonthsFood * sales;
        double left    = stock + coming - lost * sales * months;
        double scarce  = Math.clamp(1 - left / normal, 0, 1);
        double missing = Math.min(capacity, Math.max(0, normal - left));
        double expects = (1 - p.resellMargin) * price / sales * (1 + p.foresight * scarce);
        return missing > now.amount || expects > now.price ? new Offer(Math.max(now.amount, missing), Math.max(now.price, expects)) : now;
    }

    private PeopleEconomy betterMarket(Trader t) {
        PeopleEconomy best  = null;
        double        price = t.paid / t.cargo();
        for (int i : known[t.at.place]) {
            PeopleEconomy e = places.get(i);
            if (e != t.at) {
                Offer o = demand(e, t.good, t.cargo());
                if (o.amount > 0.5 * t.cargo() && o.price > price) {
                    best  = e;
                    price = o.price;
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- new ships

    private double shipPrice(PeopleEconomy e) {
        return p.shipCrew * e.finance.jobCost() + p.shipCrew * p.cargoPerCrew * e.foodPrice + 2.0 * reach(e) / DAYS * p.shipCrew * e.averageWage();
    }

    private void watchPrices(PeopleEconomy e) {
        int           i     = e.place;
        usualFood[i] += (e.foodPrice - usualFood[i]) / 24;
        usualComfort[i] += (e.finance.material - usualComfort[i]) / 24;
        Route         r     = bestRoute(e, p.shipCrew * p.cargoPerCrew, p.shipCrew * p.cargoPerCrew * e.foodPrice, 0);
        double        costs = p.shipCrew * (e.averageWage() + p.wear * p.buildingCost * e.finance.material);
        shipYield[i] += (12 * ((r == null ? 0 : r.gain) - costs) / shipPrice(e) - shipYield[i]) / 12;
    }

    /** a new ship is worth it if prices promise a profit and the ships of this place earn one */
    boolean wantsShip(PeopleEconomy e) {
        if (!p.trade || blockade || shipYield[e.place] < e.finance.requiredYield())
            return false;
        double profit = 0;
        int    n      = 0;
        for (Trader t : fleet.get(e.place))
            if (!t.business.closed) {
                // one at a time
                if (t.business.buildings < p.shipCrew / 2)
                    return false;
                profit += t.business.profit;
                n++;
            }
        return n == 0 || 12 * profit / n / shipPrice(e) > e.finance.requiredYield();
    }

    /** a family founds a trading business */
    void build(PeopleEconomy e, Family f) {
        Business b = e.finance.foundTrader(f, shipPrice(e));
        if (b != null) {
            newShips.get(e.place).add(b.trader = new Trader(b, e));
            fleet.get(e.place).add(b.trader);
            bound.get(e.place).add(b.trader);
        }
    }
}
