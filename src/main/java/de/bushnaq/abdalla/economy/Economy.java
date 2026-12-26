package de.bushnaq.abdalla.economy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import static de.bushnaq.abdalla.economy.Ledger.UNIT;
import static de.bushnaq.abdalla.economy.Params.DAYS_PER_MONTH;

/**
 * Closed economy of households and firms after M. Lengnick, "Agent-based macroeconomics: A baseline model",
 * Journal of Economic Behavior and Organization 86 (2013). Written from the text of the paper.
 * Points the paper leaves open are marked with "Assumption".
 */
public final class Economy {
    private static final double UNITS_PER_WORKER_DAY = UNIT;

    private final Account          dividends;
    public final  List<Firm>       firms      = new ArrayList<>();
    public final  List<Household>  households = new ArrayList<>();
    public final  Ledger           ledger     = new Ledger();
    private       int              month;
    private final Household[]      order;
    private final Params           p;
    private final SplittableRandom random;
    private       long             soldGoods;
    private       long             soldMoney;
    private final int[]            visit;

    public Economy(Params params, long seed) {
        this.p      = params;
        this.random = new SplittableRandom(seed);
        this.visit  = new int[p.shops];
        for (int i = 0; i < p.shops; i++)
            visit[i] = i;
        dividends = ledger.open("dividends", 0, 0);
        // Assumption: start close to balance, everybody employed. Prices around 1 fit 100 money per household.
        double unitsPerWorker = p.productivity * DAYS_PER_MONTH;
        double startPrice     = p.startPriceFactor * p.moneyPerHousehold / Math.pow(unitsPerWorker, 1 / p.consumptionExponent);
        for (int i = 0; i < p.firms; i++) {
            long stock = (long) (0.5 * unitsPerWorker * p.households / p.firms * UNIT);
            Firm f     = new Firm(i, ledger.open("firm " + i, 0, stock));
            f.price  = startPrice * random.nextDouble(0.95, 1.05);
            f.wage   = (long) (startPrice * unitsPerWorker / 1.09 * random.nextDouble(0.95, 1.05) * UNIT);
            f.demand = 2 * stock;
            firms.add(f);
        }
        for (int i = 0; i < p.households; i++) {
            Household h = new Household(i, ledger.open("household " + i, (long) (p.moneyPerHousehold * UNIT), 0), p.shops);
            for (int s = 0; s < p.shops; s++)
                h.shops[s] = newShop(h, false);
            hire(h, firms.get(i % p.firms));
            h.reservationWage = h.employer.wage;
            households.add(h);
        }
        order = households.toArray(new Household[0]);
    }

    /** simulates one month and proves that no money or goods were lost */
    public MonthStats advanceMonth() {
        soldGoods = 0;
        soldMoney = 0;
        for (Firm f : firms)
            decide(f);
        shuffle();
        for (Household h : order) {
            searchShops(h);
            searchJob(h);
            plan(h);
        }
        for (int day = 0; day < DAYS_PER_MONTH; day++) {
            shuffle();
            for (Household h : order)
                shop(h);
            for (Firm f : firms)
                ledger.produce(f.account, (long) (p.productivity * UNITS_PER_WORKER_DAY) * f.size());
        }
        payWagesAndProfits();
        ledger.audit();
        month++;
        return stats();
    }

    /** firm decisions at the start of a month: wage, staff and price */
    private void decide(Firm f) {
        if (f.firing && !f.workers.isEmpty())
            leave(f.workers.get(random.nextInt(f.workers.size())));
        f.firing = false;
        if (f.vacancy) {
            // still open, so nobody wanted the job for this wage
            f.wage               = Math.max(1, (long) (f.wage * (1 + random.nextDouble() * p.wageChangeMax)));
            f.monthsFullyStaffed = 0;
        } else if (++f.monthsFullyStaffed > p.wageCutAfter) {
            f.wage = Math.max(1, (long) (f.wage * (1 - random.nextDouble() * p.wageChangeMax)));
        }
        double stock       = f.account.goods;
        double costPerUnit = f.wage / (p.productivity * DAYS_PER_MONTH * UNIT);
        boolean low        = stock < p.inventoryLow * f.demand;
        boolean high       = stock > p.inventoryHigh * f.demand;
        // Assumption: a job offer is withdrawn once the stock has recovered
        f.vacancy = low;
        f.firing  = high;
        if (low && f.price < p.priceCeiling * costPerUnit && random.nextDouble() < p.priceChangeChance)
            f.price *= 1 + random.nextDouble() * p.priceChangeMax;
        else if (high && f.price > p.priceFloor * costPerUnit && random.nextDouble() < p.priceChangeChance)
            f.price *= 1 - random.nextDouble() * p.priceChangeMax;
        f.demand = 0;
    }

    /** for experiments: a disaster hits a share of all firms, their stock is destroyed and all their workers lose their job */
    public void disaster(double share) {
        for (Firm f : firms) {
            if (random.nextDouble() < share) {
                ledger.consume(f.account, f.account.goods);
                while (!f.workers.isEmpty())
                    leave(f.workers.getLast());
            }
        }
    }

    private static double gini(double[] sorted) {
        double sum      = 0;
        double weighted = 0;
        for (int i = 0; i < sorted.length; i++) {
            sum += sorted[i];
            weighted += (i + 1) * sorted[i];
        }
        return sum == 0 ? 0 : 2 * weighted / (sorted.length * sum) - (sorted.length + 1.0) / sorted.length;
    }

    private void hire(Household h, Firm f) {
        if (h.employer != null)
            leave(h);
        h.employer = f;
        f.workers.add(h);
    }

    private void leave(Household h) {
        h.employer.workers.remove(h);
        h.employer = null;
    }

    public int month() {
        return month;
    }

    /** a random firm the household does not buy from yet, large firms are easier to find if bySize */
    private Firm newShop(Household h, boolean bySize) {
        while (true) {
            Firm f = bySize ? households.get(random.nextInt(households.size())).employer : firms.get(random.nextInt(firms.size()));
            if (f != null && !h.knows(f))
                return f;
            if (random.nextInt(1000) == 0)
                bySize = false;// hardly any firm has workers
        }
    }

    private void payWagesAndProfits() {
        for (Firm f : firms) {
            if (f.size() > 0) {
                // a firm that cannot afford its wages has to lower them
                f.wage = Math.max(1, Math.min(f.wage, f.account.money / f.size()));
                long wage = Math.min(f.wage, f.account.money / f.size());
                for (Household h : f.workers)
                    ledger.pay(f.account, h.account, wage);
            }
            long profit = f.account.money - (long) (p.reserve * f.wage * f.size());
            if (profit > 0)
                ledger.pay(f.account, dividends, profit);
        }
        // the wealthy own more of the firms, so they get more of the profit
        double pot   = dividends.money;
        double total = 0;
        for (Household h : households)
            total += h.account.money;
        for (Household h : households) {
            double share = total > 0 ? h.account.money / total : 1.0 / households.size();
            ledger.pay(dividends, h.account, Math.min(dividends.money, (long) (pot * share)));
        }
        ledger.pay(dividends, households.get(random.nextInt(households.size())).account, dividends.money);// rounding
        for (Household h : households) {
            if (h.employer == null)
                h.reservationWage *= 1 - p.reservationWageCut;
            else
                h.reservationWage = Math.max(h.reservationWage, h.employer.wage);
        }
    }

    private void plan(Household h) {
        double price = 0;
        for (Firm f : h.shops)
            price += f.price;
        price /= h.shops.length;
        double affordable = h.account.money / price / UNIT;
        h.plannedPerDay = (long) (Math.min(Math.pow(affordable, p.consumptionExponent), affordable) / DAYS_PER_MONTH * UNIT);
        h.consumed      = 0;
    }

    private void searchJob(Household h) {
        if (h.employer == null) {
            for (int i = 0; i < p.jobSearches && h.employer == null; i++)
                tryJob(h, h.reservationWage);
        } else if (h.employer.wage < h.reservationWage || random.nextDouble() < p.jobSearchWhenSatisfied) {
            tryJob(h, h.employer.wage);
        }
    }

    private void searchShops(Household h) {
        if (random.nextDouble() < p.shopSearchPrice) {
            int  old  = random.nextInt(h.shops.length);
            Firm shop = newShop(h, true);
            if (shop.price <= h.shops[old].price * (1 - p.priceAdvantage)) {
                h.shops[old]    = shop;
                h.shortage[old] = 0;
            }
        }
        long total = 0;
        for (long s : h.shortage)
            total += s;
        if (total > 0 && random.nextDouble() < p.shopSearchStock) {
            long pick = random.nextLong(total);
            int  i    = 0;
            while ((pick -= h.shortage[i]) >= 0)
                i++;
            h.shops[i] = newShop(h, false);
        }
        Arrays.fill(h.shortage, 0);
    }

    /** one household goes shopping for one day */
    private void shop(Household h) {
        long wanted = h.plannedPerDay;
        for (int i = 0; i < visit.length && wanted > h.plannedPerDay * 0.05; i++) {
            int swap = i + random.nextInt(visit.length - i);
            int v    = visit[swap];
            visit[swap] = visit[i];
            visit[i]    = v;
            Firm f          = h.shops[v];
            long affordable = Math.min(wanted, (long) (h.account.money / f.price));
            f.demand += affordable;
            long amount = Math.min(affordable, f.account.goods);
            h.shortage[v] += affordable - amount;
            if (amount > 0) {
                long cost = Math.min(h.account.money, Math.round(amount * f.price));
                ledger.trade(f.account, h.account, amount, cost);
                ledger.consume(h.account, amount);
                h.consumed += amount;
                soldGoods += amount;
                soldMoney += cost;
                wanted -= amount;
            }
        }
    }

    private void shuffle() {
        for (int i = order.length - 1; i > 0; i--) {
            int       j = random.nextInt(i + 1);
            Household h = order[i];
            order[i] = order[j];
            order[j] = h;
        }
    }

    private MonthStats stats() {
        int      n        = households.size();
        double[] money    = new double[n];
        double[] consumed = new double[n];
        double   employed = 0, planned = 0, wages = 0, eaten = 0, moneySum = 0;
        for (int i = 0; i < n; i++) {
            Household h = households.get(i);
            money[i]    = h.account.money;
            consumed[i] = h.consumed;
            moneySum += money[i];
            eaten += h.consumed;
            planned += (double) h.plannedPerDay * DAYS_PER_MONTH;
            if (h.employer != null) {
                employed++;
                wages += h.employer.wage;
            }
        }
        Arrays.sort(money);
        Arrays.sort(consumed);
        double poorest = 0;
        for (int i = 0; i < n / 20; i++)
            poorest += consumed[i];
        int empty   = 0;
        int largest = 0;
        for (Firm f : firms) {
            if (f.size() == 0)
                empty++;
            largest = Math.max(largest, f.size());
        }
        double price = soldGoods == 0 ? Double.NaN : (double) soldMoney / soldGoods;
        return new MonthStats(month, employed / n, eaten / n / UNIT, planned == 0 ? 0 : 1 - eaten / planned, price, employed == 0 ? 0 : wages / employed / UNIT / price,
                moneySum / ledger.money(), gini(money), eaten == 0 ? 0 : poorest / (n / 20) / (eaten / n), empty, (double) largest / n);
    }

    private void tryJob(Household h, double minimumWage) {
        Firm f = firms.get(random.nextInt(firms.size()));
        // an unemployed household accepts its reservation wage, an employed one only a better offer
        if (f.vacancy && f != h.employer && (h.employer == null ? f.wage >= minimumWage : f.wage > minimumWage)) {
            hire(h, f);
            f.vacancy = false;
        }
    }
}
