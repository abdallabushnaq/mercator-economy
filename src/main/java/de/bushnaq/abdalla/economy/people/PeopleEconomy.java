package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;
import de.bushnaq.abdalla.economy.Ledger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * People live in families, work, eat, marry, have children and die. Farms sell food, workshops sell comforts.
 * The amount of money never changes and nobody gets more productive.
 */
public final class PeopleEconomy {
    private static final double UNIT = Ledger.UNIT;

    final         List<Business> businesses = new ArrayList<>();
    final         List<Family>   families   = new ArrayList<>();
    final         Ledger         ledger     = new Ledger();
    final         PeopleParams   p;
    final List<Person>           people     = new ArrayList<>();
    final         Random         random;
    final         Account        state;
    /** income of owners on its way to the families, always empty at the end of a step */
    private final Account        dividends;
    private       int            familyPlaces;
    private final List<Integer>  freePlaces = new ArrayList<>();

    /** share of the income that food may cost a family with one more child */
    private double affordable;
    private double aidPerMonth;
    double         foodPrice;
    private int    month;
    final Journal  journal = new Journal();
    /** what the simulation is doing, for error reports */
    private String step    = "start";
    /** computing time of every step so far, only for {@link SpeedWatch} */
    final Map<String, Long> stepNanos = new LinkedHashMap<>();
    private final long seed;
    private int    nextBusiness;
    /** null if businesses cannot be built or bought */
    final Finance finance;
    /** 1 in normal times, less if the harvest fails */
    private double harvest = 1;
    /** true while people are born, marry and die */
    private boolean familiesChange = true;
    private int    needVersion;
    private static final Comparator<Business> BY_PRICE = Comparator.comparingDouble(b -> b.price);
    /** all farms, the cheapest first; prices do not change while people shop */
    private Business[] farmsByPrice = new Business[0];
    /** the farms before this one are sold out until next month */
    private int        firstFarm;
    private Business[] visited      = new Business[8];
    private List<Business> luxuryShops = List.of();
    /** null if this is the only place */
    World          world;
    /** number of this place in the world */
    int            place;
    /** what foreign luxuries cost here */
    double[]       luxuryPrice;
    double         spentOnLuxuries;
    private int    shipPurchases;
    private double shipSales;
    /** food that traders brought this month */
    double         importedFood;
    private double taxRate;
    private double taxedPerMonth;

    // counted during one month
    private int    aided, births, deaths, hired, hungry, purchases, starved;
    private double spent;
    private double aidPaid, comfortsBought, spentOnComforts, spentOnFood, foodBought, taxed;

    public PeopleEconomy(PeopleParams params, long seed) {
        p      = params;
        affordable = p.affordableFoodShare;
        this.seed = seed;
        random = new Random(seed);
        state  = ledger.open("state", 0, 0);
        dividends = ledger.open("dividends", 0, 0);
        double wage = p.startWageFactor;
        foodPrice = 1.2 / p.farmOutput * p.startPriceFactor;
        while (people.size() < p.startPeople) {
            Family f    = newFamily(0);
            int    age  = p.adultAge + random.nextInt(55);
            Person man  = newPerson(false, age * 12 + random.nextInt(12));
            Person wife = newPerson(true, age * 12 + random.nextInt(12));
            join(man, f);
            join(wife, f);
            for (int i = 0; i < Math.min(2, wife.wantedChildren); i++) {
                int childAge = age - 25 - 3 * i;
                if (childAge >= 0 && childAge < p.adultAge)
                    birth(f, man, wife).months = childAge * 12;
            }
        }
        births = 0;
        if (p.startFamilies)
            findParents(new Random(seed + 7));
        for (Family f : families) {
            Account old = ledger.open("start", Math.round(f.members.size() * p.moneyPerPerson * UNIT), Math.round(need(f) * UNIT));
            ledger.trade(old, f.account, old.goods(), 0);
            ledger.pay(old, f.account, old.money());
            ledger.close(old);
            f.income  = 1.5 * wage;
            f.wellFed = 12;
        }
        double food = people.stream().mapToDouble(this::appetite).sum() / p.farms;
        for (int i = 0; i < p.farms + p.workshops; i++) {
            boolean  farm  = i < p.farms;
            double   sales = farm ? food : 0.4 * p.startPeople / p.workshops;
            double   stock = sales * (farm ? p.stockMonthsFood : p.stockMonthsComfort);
            double   jobs  = farm ? food / p.farmOutput : sales;
            Business b     = newBusiness(farm, Math.round(jobs * p.cashMonths * UNIT), Math.round(stock * UNIT));
            b.wage          = wage;
            b.price         = farm ? foodPrice : 1.2 * p.startPriceFactor;
            b.expectedSales = sales;
            b.buildings     = farm ? p.landPerFarm : 1.4 * jobs;
            b.months        = 24;
            b.luxury        = p.luxuryKinds > 0 && i >= p.farms + p.workshops - p.luxuryWorkshops;
            b.owner         = enterprisingFamily();
            b.owner.businesses.add(b);
            businesses.add(b);
        }
        luxuryPrice = new double[p.luxuryKinds];
        Arrays.fill(luxuryPrice, 2);
        finance    = p.factories ? new Finance(this) : null;
    }

    Business newBusiness(boolean farm, long money, long goods) {
        String name = farm ? "farm" : "workshop";
        return new Business(ledger.open(name, money, goods), ledger.open(name + " material", 0, 0), farm, nextBusiness++);
    }

    Family enterprisingFamily() {
        Family f = families.get(random.nextInt(families.size()));
        for (int i = 0; p.factories && i < 100 && !f.enterprising(); i++)
            f = families.get(random.nextInt(families.size()));
        return f;
    }

    double averageWage() {
        double sum = 0, n = 0;
        for (Business b : businesses) {
            sum += b.wage * b.staff.size();
            n += b.staff.size();
        }
        return n == 0 ? 1 : sum / n;
    }

    /** no new loans until this is switched on again */
    public void setLending(boolean on) {
        journal.add(on ? "banks lend again" : "banks stop lending");
        if (finance != null)
            finance.lending = on;
    }

    /** part of all businesses closes at once, their loans are not paid back */
    public void crash(double share) {
        journal.add("disaster: %.0f%% of all businesses close", 100 * share);
        if (finance != null)
            for (Business b : List.copyOf(businesses))
                if (random.nextDouble() < share)
                    finance.close(b, "disaster");
    }

    /** @throws IllegalStateException with everything needed to repeat and understand the problem */
    public PeopleStats advanceMonth() {
        try {
            return month();
        } catch (RuntimeException x) {
            throw new IllegalStateException(
                    "seed " + seed + ", month " + month + " (year " + month / 12 + "), step '" + step + "': " + x.getMessage() + "\nlast events:" + journal.latest(15), x);
        }
    }

    private PeopleStats month() {
        aided   = births = deaths = hired = hungry = starved = 0;
        // ships sold after the statistics of last month were made
        purchases       = shipPurchases;
        spent           = spentOnLuxuries = shipSales;
        shipPurchases   = 0;
        shipSales       = 0;
        aidPaid = comfortsBought = spentOnComforts = spentOnFood = foodBought = taxed = 0;
        for (Family f : families)
            f.incomeThisMonth = 0;
        if (people.isEmpty())
            return stats();
        if (finance != null)
            finance.startMonth();
        step("plan", this::plan);
        step("labour market", this::labourMarket);
        step("wages", this::payWages);
        step("production", this::produce);
        step("shopping", this::shop);
        step("eating", this::eat);
        if (finance != null) {
            step("loans", finance::payLoans);
            step("banks", finance::banksPayOwners);
        }
        step("owners", this::payOwners);
        if (finance != null)
            step("investing", finance::invest);
        if (finance != null && p.shares)
            step("shares", finance::tradeShares);
        step("tax", this::setTax);
        familiesChange = true;
        step("life and death", this::liveAndDie);
        familiesChange = false;
        needVersion++;
        step("audit", ledger::audit);
        // looking at every share takes long, an error is still there at the end of the year
        if (finance != null && (p.auditEveryStep || month % 12 == 11))
            finance.auditShares();
        month++;
        PeopleStats s = stats();
        journal.endMonth(s);
        return s;
    }

    /** with {@link PeopleParams#auditEveryStep} an error is found in the step that made it and not at the end of the month */
    private void step(String name, Runnable action) {
        step = name;
        long start = System.nanoTime();
        action.run();
        stepNanos.merge(name, System.nanoTime() - start, Long::sum);
        if (p.auditEveryStep)
            ledger.audit();
    }

    public Journal journal() {
        return journal;
    }

    /** one line about a business, or null if it does not exist */
    public String describe(int id) {
        for (Business b : businesses)
            if (b.id == id)
                return String.format(java.util.Locale.ROOT,
                        "%-12s staff %5.1f of %5.1f wanted, %5.1f jobs built (+%.1f) | wage %.2f price %.3f | stock %6.1f sales %6.1f lost %5.1f | cash %7.1f debt %7.1f profit %6.2f late %d | owner has %3.0f%%, %d others | %s", b.name(),
                        b.labour(), b.targetLabour, b.buildings, b.ordered, b.wage, b.price, b.account.goods() / UNIT, b.lastDemand - b.undelivered, b.undelivered, b.account.money() / UNIT, b.debt() / UNIT,
                        b.profit, b.late, 100 * b.stake(b.owner), b.holders.size(), b.why);
        return null;
    }

    /** part of all jobs and stocks is lost at once */
    public void disaster(double share) {
        journal.add("disaster: %.0f%% of all jobs and stocks are lost", 100 * share);
        for (Business b : businesses) {
            ledger.consume(b.account, Math.round(b.account.goods() * share));
            for (Person w : List.copyOf(b.staff))
                if (random.nextDouble() < share)
                    dismiss(w);
        }
    }

    double harvest() {
        return harvest;
    }

    /** @param factor what every farm worker now produces, compared to normal */
    public void setHarvest(double factor) {
        journal.add("harvest is now %.0f%% of normal", 100 * factor);
        harvest = factor;
    }

    // ---------------------------------------------------------------- businesses

    private void plan() {
        for (Business b : businesses) {
            if (b.trader != null) {
                b.why          = "sails";
                b.targetLabour = Math.min(p.shipCrew, b.buildings + 0.5);
                payable(b);
                continue;
            }
            double stock  = b.account.goods() / UNIT;
            double target = b.expectedSales * (b.farm ? p.stockMonthsFood : p.stockMonthsComfort);
            double gap    = target < 1e-9 ? 0 : (target - stock) / target;
            // scarce goods get more expensive, unsold goods cheaper, even below cost
            if (Math.abs(gap) > 0.1)
                b.price *= 1 + p.maxPriceStep * random.nextDouble() * Math.clamp(2 * gap, -1, 1);
            if (b.lastDemand > 0)
                b.price *= 1 + p.scarcityPriceStep * random.nextDouble() * Math.min(1, b.undelivered / b.lastDemand);
            double labour = b.labour();
            double wanted = labourFor(b, Math.max(0, b.expectedSales + (target - stock) / 3));
            // another worker must earn more than the wage
            double marginal = marginalOutput(b, Math.max(1, labour));
            // nobody sells below cost while customers are sent away
            if (b.undelivered > 0.1 * b.lastDemand)
                b.price = Math.max(b.price, b.wage / marginal);
            // the harvest is known from the first month of the year, nobody waits until the stores are empty
            if (b.farm && harvest < 1 && p.harvestInPrice)
                // all wages must be paid from all food, crowded land makes the last worker more expensive than the average
                b.price = Math.max(b.price, b.wage * labour / Math.max(1e-9, output(b, labour) * harvest));
            double worth = b.price * marginal;
            b.why = "follows demand";
            if (worth < b.wage) {
                b.why  = "shrinks, a worker costs more than they earn";
                wanted = Math.min(wanted, labour * (worth < 0.8 * b.wage ? 0.9 : 0.97));
            }
            // good profits attract more production, which then has to find buyers
            else if (worth > p.growthMargin * b.wage && stock < 2 * target) {
                b.why  = "grows, good profits";
                wanted = Math.max(wanted, labour * (1 + p.growth) + 0.5 * random.nextDouble());
            }
            b.targetLabour = Math.max(wanted, 1);
            if (finance != null && !b.farm && b.targetLabour > b.buildings) {
                b.why += ", buildings are full";
                b.targetLabour = b.buildings;
            }
            payable(b);
            // a business that does not pay for its workers must lower wages
            if (worth < b.wage)
                b.wage *= 1 - p.maxWageStep * random.nextDouble();
        }
    }

    private void payable(Business b) {
        if (b.account.money() < b.targetLabour * b.wage * UNIT)
            takeOver(b, Math.round(b.targetLabour * b.wage * UNIT) - b.account.money());
        if (b.account.money() / UNIT / b.wage < b.targetLabour) {
            b.why += ", no money for more wages";
            b.targetLabour = b.account.money() / UNIT / b.wage;
        }
    }

    /** the owner puts money into a business that cannot pay wages, or somebody else gets it for doing so */
    private void takeOver(Business b, long missing) {
        if (finance == null && free(b.owner) < missing) {
            Family best = b.owner;
            for (int i = 0; i < 20; i++) {
                Family f = families.get(random.nextInt(families.size()));
                if (free(f) > free(best))
                    best = f;
            }
            if (free(best) > free(b.owner) && b.account.money() < b.wage * UNIT)
                setOwner(b, best);
        }
        // nobody throws good money after bad
        if (finance == null || b.profit > 0 || b.months < 24)
            ownerHelps(b, Math.clamp(missing, 0, Math.max(0, free(b.owner))));
    }

    /** money a family does not need for food in the next months */
    long free(Family f) {
        return f.account.money() - Math.round(p.reserveMonths * need(f) * foodPrice * UNIT);
    }

    void setOwner(Business b, Family f) {
        b.owner.businesses.remove(b);
        // the shares that nobody else holds always belong to the owner
        if (b.holders.remove(f))
            f.holdings.remove(b);
        b.owner = f;
        f.businesses.add(b);
    }

    /** money from the owner, who gets new shares for it if there are others */
    void ownerHelps(Business b, long money) {
        if (money <= 0)
            return;
        if (finance != null && !b.holders.isEmpty())
            b.issue(b.owner, finance.sharesFor(b, money));
        ledger.pay(b.owner.account, b.account, money);
    }

    /** pays everybody who holds shares */
    void payHolders(Business b, long money) {
        long left = money;
        for (int i = 0; i < b.holders.size(); i++) {
            long part = part(money, b, i);
            left -= part;
            ledger.pay(b.account, b.holders.family(i).account, part);
        }
        ledger.pay(b.account, b.owner.account, left);
    }

    private static long part(long money, Business b, int row) {
        return (long) ((double) money * b.holders.amount(row) / b.shares);
    }

    /** like {@link #payHolders} with income tax, but the money is collected first and every family gets it in one payment */
    private void payDividends(Business b, long money, long[] due, double[] income) {
        long left = money, taxes = 0, net = 0;
        for (int i = 0; i < b.holders.size(); i++) {
            long part = part(money, b, i), tax = (long) (part * taxRate);
            int  f    = b.holders.place(i);
            left -= part;
            taxes += tax;
            net += part - tax;
            taxed += part / UNIT;
            due[f] += part - tax;
            income[f] += (part - tax) / UNIT;
        }
        long tax = (long) (left * taxRate);
        taxed += left / UNIT;
        due[b.owner.place] += left - tax;
        income[b.owner.place] += (left - tax) / UNIT;
        ledger.pay(b.account, state, taxes + tax);
        ledger.pay(b.account, dividends, net + left - tax);
    }

    /** every {@link Family#place} is below this */
    int familyPlaces() {
        return familyPlaces;
    }

    double output(Business b, double labour) {
        if (!b.farm)
            return finance == null || labour <= p.manageable ? labour : labour * Math.pow(p.manageable / labour, p.mismanagement);
        double land    = land(b);
        double crowded = labour > land ? Math.pow(land / labour, p.crowding) : 1;
        return p.farmOutput * labour * crowded;
    }

    double marginalOutput(Business b, double labour) {
        return output(b, labour + 0.5) - output(b, labour - 0.5);
    }

    private double labourFor(Business b, double output) {
        if (!b.farm)
            return finance == null || output <= p.manageable ? output : p.manageable * Math.pow(output / p.manageable, 1 / (1 - p.mismanagement));
        double labour = output / p.farmOutput;
        double land   = land(b);
        return labour <= land ? labour : land * Math.pow(labour / land, 1 / (1 - p.crowding));
    }

    /** workers a farm can use well, which also needs barns and tools */
    private double land(Business b) {
        return finance == null ? p.landPerFarm : Math.clamp(b.buildings, 0.5, p.landPerFarm);
    }

    private void labourMarket() {
        for (Business b : businesses) {
            double labour = b.labour();
            while (labour > b.targetLabour + 1 && !b.staff.isEmpty()) {
                Person w = b.staff.get(random.nextInt(b.staff.size()));
                labour -= w.skill;
                dismiss(w);
            }
        }
        List<Person> seekers = new ArrayList<>();
        for (Person w : people)
            if (canWork(w) && (w.employer == null || random.nextDouble() < 0.05 || goesFarming(w)))
                seekers.add(w);
        Collections.shuffle(seekers, random);
        double[]      open  = new double[businesses.size()];
        List<Integer> farms = new ArrayList<>();
        for (int i = 0; i < open.length; i++) {
            open[i] = businesses.get(i).targetLabour - businesses.get(i).labour();
            if (businesses.get(i).farm)
                farms.add(i);
        }
        if (open.length == 0)
            return;
        for (Person w : seekers) {
            if (goesFarming(w) && !farms.isEmpty()) {
                int k = farms.get(random.nextInt(farms.size()));
                if (open[k] > 0.5) {
                    dismiss(w);
                    hire(w, businesses.get(k));
                    open[k] -= w.skill;
                    continue;
                }
            }
            int best = -1;
            for (int i = 0; i < (w.employer == null ? 10 : 3); i++) {
                int k = random.nextInt(open.length);
                if (open[k] > 0.5 && (best < 0 || businesses.get(k).wage > businesses.get(best).wage))
                    best = k;
            }
            double accepted = w.employer == null ? w.wantedWage : 1.02 * w.employer.wage;
            if (best >= 0 && businesses.get(best).wage >= accepted) {
                dismiss(w);
                hire(w, businesses.get(best));
                open[best] -= w.skill;
            } else if (w.employer == null)
                w.wantedWage *= p.wantedWageDecay;// the longer without a job, the less people ask for
        }
        for (int i = 0; i < open.length; i++) {
            Business b = businesses.get(i);
            if (open[i] > 1) {
                b.monthsWithoutVacancy = 0;
                // no wage above what a worker earns
                double worth = b.trader != null ? b.wage + Math.max(0, b.profit) / p.shipCrew : b.price * marginalOutput(b, Math.max(1, b.labour()));
                if (worth > b.wage)
                    b.wage = Math.min(worth, b.wage * (1 + p.maxWageStep * random.nextDouble()));
            } else if (++b.monthsWithoutVacancy > p.monthsBeforeWageCut)
                b.wage *= 1 - p.maxWageCut * random.nextDouble();
        }
    }

    /** hungry people take any work on a farm, because that is where the food is */
    private boolean goesFarming(Person w) {
        return w.hunger > 0 && (w.employer == null || !w.employer.farm);
    }

    private boolean canWork(Person w) {
        return w.age() >= p.adultAge && w.age() < p.retirementAge;
    }

    private void hire(Person w, Business b) {
        w.employer   = b;
        w.wantedWage = b.wage;
        b.staff.add(w);
        b.labour = -1;
        hired++;
    }

    void dismiss(Person w) {
        if (w.employer != null) {
            w.wantedWage = w.employer.wage;
            w.employer.staff.remove(w);
            w.employer.labour = -1;
            w.employer = null;
        }
    }

    private void payWages() {
        for (Business b : businesses)
            for (Person w : List.copyOf(b.staff)) {
                long wage = Math.round(b.wage * w.skill * UNIT);
                if (b.account.money() < wage)
                    dismiss(w);// nobody works without pay
                else {
                    payIncome(b.account, w.family, wage);
                    b.costs += wage / UNIT;
                }
            }
    }

    void payIncome(Account from, Family to, long money) {
        long tax = (long) (money * taxRate);
        ledger.pay(from, state, tax);
        ledger.pay(from, to.account, money - tax);
        taxed += money / UNIT;
        to.incomeThisMonth += (money - tax) / UNIT;
    }

    private void produce() {
        for (Business b : businesses)
            if (b.trader == null)
                ledger.produce(b.account, Math.round(output(b, b.labour()) * (b.farm ? harvest : 1) * UNIT));
    }

    private void payOwners() {
        long[]   due    = new long[familyPlaces];
        double[] income = new double[familyPlaces];
        for (Family f : families)
            income[f.place] = f.incomeThisMonth;
        for (Business b : businesses) {
            b.expectedSales += 0.2 * (b.demand - b.expectedSales);
            b.undelivered = b.missed;
            b.lastDemand  = b.demand;
            b.lastShipDemand = b.shipDemand;
            b.shipDemand  = 0;
            b.missed      = b.demand = 0;
            long extra = b.account.money() - Math.round(p.cashMonths * Math.max(b.targetLabour, 1) * b.wage * UNIT) - (finance == null ? 0 : Math.round(finance.reserved(b) * UNIT));
            if (b.trader != null)
                extra -= Math.round(b.trader.workingCapital() * UNIT);
            if (extra > 0)
                payDividends(b, extra / 3, due, income);
        }
        for (Family f : families) {
            ledger.pay(dividends, f.account, due[f.place]);
            f.incomeThisMonth = income[f.place];
            f.income += 0.1 * (f.incomeThisMonth - f.income);
        }
    }

    // ---------------------------------------------------------------- shopping

    private double appetite(Person x) {
        return x.age() < p.adultAge ? p.childAppetite : 1;
    }

    double need(Family f) {
        // families only change while people are born, marry and die
        if (!familiesChange && f.needVersion == needVersion)
            return f.need;
        double sum = 0;
        for (Person m : f.members)
            sum += appetite(m);
        f.need        = sum;
        f.needVersion = needVersion;
        return sum;
    }

    private void shop() {
        List<Business> farms     = new ArrayList<>(businesses.stream().filter(b -> b.farm).toList());
        List<Business> workshops = new ArrayList<>(businesses.stream().filter(Business::workshop).toList());
        List<Family>   queue     = new ArrayList<>(families);
        Collections.shuffle(queue, random);
        luxuryShops = new ArrayList<>(businesses.stream().filter(b -> b.luxury).toList());
        // farm workers get their food first
        queue = farmersFirst(queue);
        farmsByPrice = farms.toArray(new Business[0]);
        firstFarm    = 0;
        Arrays.sort(farmsByPrice, BY_PRICE);
        // everybody gets the chance to buy food for this month before anybody fills the pantry
        for (Family f : queue)
            buyFoodForThisMonth(f, farms);
        for (Family f : queue) {
            long wanted = Math.round((1 + p.pantryMonths) * need(f) * UNIT) - f.account.goods();
            if (wanted > 0 && f.income > 0)
                buy(f, farms, wanted, f.account.money() / 2, 3, true);
        }
        for (Family f : queue) {
            // enterprising people save until they can buy a business
            double spare  = free(f);
            double saving = finance != null && f.enterprising() ? Math.clamp(spare, 0, finance.savingGoal() * UNIT) : 0;
            long   budget = (long) (p.enterprisingSpendRate * saving + p.spendRate * (spare - saving));
            if (p.luxuryKinds > 0)
                // a luxury bought just now can leave less money than was planned for comforts
                budget = Math.min(budget - saveForLuxuries(f, Math.max(0, budget)), f.account.money());
            if (budget > 0) {
                long before = f.account.money();
                long got    = p.variety ? buyVariety(f, workshops, budget) : buy(f, workshops, Long.MAX_VALUE, budget, 3, true);
                ledger.consume(f.account, got);
                comfortsBought += got / UNIT;
                spentOnComforts += (before - f.account.money()) / UNIT;
            }
        }
        if (finance != null)
            finance.maintain(workshops);
        if (foodBought > 0)
            foodPrice = spentOnFood / foodBought;
    }

    private static List<Family> farmersFirst(List<Family> families) {
        List<Family> sorted = new ArrayList<>(families.size()), others = new ArrayList<>(families.size());
        for (Family f : families) {
            boolean farmer = false;
            for (Person m : f.members)
                farmer |= m.employer != null && m.employer.farm;
            (farmer ? sorted : others).add(f);
        }
        sorted.addAll(others);
        return sorted;
    }

    /** the richer a family, the more it wants luxuries. @return money that is not spent on comforts */
    private long saveForLuxuries(Family f, long budget) {
        double kept    = 0;
        double perHead = budget / UNIT / f.members.size();
        double part    = budget / UNIT * perHead / (perHead + p.luxuryTaste) / p.luxuryKinds;
        if (f.wishes.length == 0)
            f.wishes = new double[p.luxuryKinds];
        for (int k = 0; k < f.wishes.length; k++) {
            // who waited long enough spends the money on something else
            double wish = Math.min(f.wishes[k] + part, Math.max(f.wishes[k] * 0.9, p.luxuryPatience * part));
            kept += Math.max(0, wish - f.wishes[k]);
            f.wishes[k] = wish;
        }
        // the local one is for sale all the time, the others when a ship arrives
        long           before = f.account.money();
        long           money  = Math.min((long) (f.wishes[p.ownLuxury] * UNIT), Math.max(0, free(f)));
        if (money > 0 && !luxuryShops.isEmpty())
            ledger.consume(f.account, buy(f.account, f.account, luxuryShops, null, Long.MAX_VALUE, money, 3, true));
        double paid = (before - f.account.money()) / UNIT;
        f.wishes[p.ownLuxury] = Math.max(0, f.wishes[p.ownLuxury] - paid);
        spentOnLuxuries += paid;
        return Math.min(budget, Math.round(kept * UNIT));
    }

    /** a family bought a luxury from a ship and enjoys it */
    void luxuryBought(Family f, long goods, long money) {
        ledger.consume(f.account, goods);
        shipPurchases++;
        shipSales += money / UNIT;
    }

    private void buyFoodForThisMonth(Family f, List<Business> farms) {
        long    need  = Math.round(need(f) * UNIT);
        boolean aid   = false;
        f.aid = 0;
        for (int attempt = 0; attempt < 3 && f.account.goods() < need; attempt++) {
            long missing = need - f.account.goods();
            // first the usual few farms, then all of them
            if (attempt == 0)
                buy(f, farms, missing, f.account.money(), 3, true);
            else
                buy(f.account, f.account, farmsByPrice, soldOut(), farmsByPrice.length, missing, f.account.money(), false);
            missing = need - f.account.goods();
            long price = cheapest(missing);
            if (missing <= 0 || price <= f.account.money())
                continue;
            long short_ = price - f.account.money();
            short_ -= helpFromRelatives(f, short_);
            if (short_ > 0 && p.foodAid) {
                long paid = Math.min(short_, state.money());
                ledger.pay(state, f.account, paid);
                aidPaid += paid / UNIT;
                f.aid += paid;
                aid |= paid > 0;
            }
        }
        if (aid) {
            f.wellFed = 0;
            aided += f.members.size();
        }
    }

    /** @return the first farm that still has food */
    private int soldOut() {
        while (firstFarm < farmsByPrice.length && farmsByPrice[firstFarm].account.goods() == 0)
            firstFarm++;
        return firstFarm;
    }

    /** what the missing food costs at the cheapest farms that have some */
    private long cheapest(long missing) {
        double cost = 0;
        for (int i = soldOut(); i < farmsByPrice.length; i++) {
            Business b = farmsByPrice[i];
            long amount = Math.min(missing, b.account.goods());
            cost += amount * b.price;
            missing -= amount;
            if (missing <= 0)
                break;
        }
        return (long) Math.ceil(cost) + 100;
    }

    private long helpFromRelatives(Family f, long wanted) {
        long got = 0;
        for (Person m : f.members)
            for (List<Person> relatives : List.of(m.children, m.parents))
                for (Person r : relatives)
                    if (got < wanted && r.alive && r.family != f) {
                        long gift = Math.clamp(wanted - got, 0, Math.max(0, free(r.family)));
                        ledger.pay(r.family.account, f.account, gift);
                        got += gift;
                    }
        return got;
    }

    /** @return the amount bought, from the cheapest of a few random sellers first */
    private long buy(Family f, List<Business> sellers, long wanted, long budget, int visits, boolean first) {
        if (!first || sellers.isEmpty() || !sellers.getFirst().farm || !p.regularFarms)
            return buy(f.account, f.account, sellers, null, wanted, budget, visits, first);
        Business regular = f.farm;
        if (regular == null || regular.closed)
            regular = sellers.get(random.nextInt(sellers.size()));
        // look at a few others
        Business other = regular;
        for (int i = 1; i < visits; i++) {
            Business b = sellers.get(random.nextInt(sellers.size()));
            if (b.account.goods() > 0 && b.price < other.price)
                other = b;
        }
        if (leaves(regular, other))
            regular = other.account.goods() > 0 ? other : sellers.get(random.nextInt(sellers.size()));
        f.farm = regular;
        return buy(f.account, f.account, sellers, regular, wanted, budget, visits, true);
    }

    /** the chance to leave a regular shop for another one grows with the difference in price */
    private boolean leaves(Business regular, Business other) {
        if (regular.account.goods() == 0)
            return true;
        return random.nextDouble() < (1 - other.price / regular.price - p.switchGain) / (p.switchSurely - p.switchGain);
    }

    /** a bit from each of a few workshops, more from the cheaper ones; what one cannot deliver is bought from the others */
    private long buyVariety(Family f, List<Business> workshops, long budget) {
        int n = Math.min(p.workshopVisits, workshops.size());
        if (n == 0)
            return 0;
        for (int i = 0; i < n; i++)
            Collections.swap(workshops, i, i + random.nextInt(workshops.size() - i));
        double sum = 0;
        for (int i = 0; i < n; i++)
            sum += workshops.get(i).attraction(p.priceSense);
        long before = f.account.money(), got = 0;
        for (int i = 0; i < n; i++) {
            Business b    = workshops.get(i);
            long     part = (long) (budget * b.attraction(p.priceSense) / sum);
            if (part <= 0)
                continue;
            Business[] one = visited(1);
            one[0] = b;
            got += buy(f.account, f.account, one, 0, 1, Long.MAX_VALUE, part, false);
        }
        long left = budget - (before - f.account.money());
        if (left <= 0)
            return got;
        Business[] visited = visited(n);
        for (int i = 0; i < n; i++)
            visited[i] = workshops.get(i);
        sortByPrice(visited, n);
        return got + buy(f.account, f.account, visited, 0, n, Long.MAX_VALUE, left, true);
    }

    /** @param into gets the goods, @param payer pays for them */
    long buy(Account into, Account payer, List<Business> sellers, long wanted, long budget, int visits, boolean first) {
        return buy(into, payer, sellers, null, wanted, budget, visits, first);
    }

    private long buy(Account into, Account payer, List<Business> sellers, Business regular, long wanted, long budget, int visits, boolean first) {
        visits = Math.min(visits, sellers.size());
        if (visits == 0 || budget <= 0)
            return 0;
        for (int i = 0; i < visits; i++)
            Collections.swap(sellers, i, i + random.nextInt(sellers.size() - i));
        Business[] visited = visited(visits);
        for (int i = 0; i < visits; i++)
            visited[i] = sellers.get(i);
        sortByPrice(visited, visits);
        if (regular != null) {
            // instead of the most expensive one, if it is not among them
            int at = 0;
            while (at < visits - 1 && visited[at] != regular)
                at++;
            System.arraycopy(visited, 0, visited, 1, at);
            visited[0] = regular;
        }
        return buy(into, payer, visited, 0, visits, wanted, budget, first);
    }

    /** room for the sellers a customer visits, always the same because nobody shops at the same time */
    private Business[] visited(int n) {
        if (visited.length < n)
            visited = new Business[2 * n];
        return visited;
    }

    private static void sortByPrice(Business[] b, int n) {
        if (n > 8) {
            Arrays.sort(b, 0, n, BY_PRICE);
            return;
        }
        for (int i = 1; i < n; i++) {
            Business x = b[i];
            int      k = i;
            for (; k > 0 && b[k - 1].price > x.price; k--)
                b[k] = b[k - 1];
            b[k] = x;
        }
    }

    /** from these sellers, in this order */
    private long buy(Account into, Account payer, Business[] visited, int from, int to, long wanted, long budget, boolean first) {
        long got = 0;
        for (int i = from; i < to && got < wanted && budget > 0; i++) {
            Business b = visited[i];
            long sold  = Math.min(Math.min(wanted - got, (long) (budget / b.price)), b.account.goods());
            long money = Math.min(budget, Math.round(sold * b.price));
            ledger.trade(b.account, into, sold, 0);
            ledger.pay(payer, b.account, money);
            b.income += money / UNIT;
            spent += money / UNIT;
            if (sold > 0)
                purchases++;
            budget -= money;
            got += sold;
            b.demand += sold / UNIT;
            if (b.farm) {
                spentOnFood += money / UNIT;
                foodBought += sold / UNIT;
            }
        }
        // only customers who leave without what they could pay for are missed sales
        double missed = first ? Math.min(wanted - got, budget / visited[to - 1].price) / UNIT / (to - from) : 0;
        if (missed > 0.001)
            for (int i = from; i < to; i++) {
                visited[i].demand += missed;
                visited[i].missed += missed;
            }
        return got;
    }

    // ---------------------------------------------------------------- state

    /** the only task of the state is food aid, taxes pay for it */
    private void setTax() {
        aidPerMonth += 0.1 * (aidPaid - aidPerMonth);
        taxedPerMonth += 0.1 * (taxed - taxedPerMonth);
        double oneInTwenty = 0.05 * people.size() * foodPrice;
        double target      = p.treasuryMonths * Math.max(aidPerMonth, oneInTwenty);
        double wanted      = aidPerMonth + (target - state.money() / UNIT) / 12;
        taxRate = p.foodAid && taxedPerMonth > 0 ? Math.clamp(wanted / taxedPerMonth, 0, p.maxTax) : 0;
    }

    // ---------------------------------------------------------------- life

    private void eat() {
        for (Family f : families) {
            double need  = need(f);
            long   eaten = Math.min(Math.round(need * UNIT), f.account.goods());
            ledger.consume(f.account, eaten);
            double missed = need == 0 ? 0 : Math.max(0, 1 - eaten / UNIT / need);
            if (missed < 0.001)
                missed = 0;
            f.wellFed = missed > 0 ? 0 : f.wellFed + 1;
            for (Person m : f.members) {
                m.hunger = missed > 0 ? m.hunger + missed : Math.max(0, m.hunger - 0.5);
                if (missed > 0)
                    hungry++;
            }
        }
    }

    private void liveAndDie() {
        for (Person x : List.copyOf(people)) {
            if (!x.alive)
                continue;
            x.months++;
            boolean starves = random.nextDouble() < p.starvationRisk * (x.hunger - p.hungerLimit);
            // the risk doubles every 8 years, most people get between 65 and 90
            boolean old = random.nextDouble() < 0.0000022 * Math.pow(2, x.months / 96.0);
            if (starves || old) {
                deaths++;
                if (starves)
                    starved++;
                die(x);
            } else if (x.months == p.adultAge * 12)
                leaveHome(x);
            else if (x.months == p.retirementAge * 12)
                dismiss(x);
        }
        marry();
        if (p.adaptingParents)
            adaptParents();
        for (Family f : List.copyOf(families))
            if (f.members.size() > 1 && wantsChild(f))
                birth(f, f.members.get(0), f.members.get(1));
    }

    /** share of the income that food may cost a family that wants a child */
    double affordable() {
        return affordable;
    }

    /** what families with children spend on food becomes normal for everybody after some time */
    private void adaptParents() {
        double[] shares = new double[families.size()];
        int      n      = 0;
        for (Family f : families)
            if (f.income > 0 && f.members.stream().anyMatch(m -> m.age() < p.adultAge))
                shares[n++] = need(f) * foodPrice / f.income;
        if (n == 0)
            return;
        Arrays.sort(shares, 0, n);
        double usual = Math.min(p.highestFoodShare, p.toleratedFoodShare * shares[n / 2]);
        affordable += (usual - affordable) / (12 * p.yearsToAdapt);
    }

    private boolean wantsChild(Family f) {
        Person a = f.members.get(0), b = f.members.get(1);
        if (a.age() < p.adultAge || b.age() < p.adultAge)
            return false;
        Person wife = a.woman ? a : b;
        return wife.age() <= p.lastBirthAge && wife.children.size() < wife.wantedChildren && f.wellFed >= 12 && free(f) > 0
               && (need(f) + p.childAppetite) * foodPrice < affordable * f.income && random.nextDouble() < p.birthChance;
    }

    /** adults of the start become children of older couples, if one fits by age and wanted another child */
    private void findParents(Random chance) {
        List<Person> adults  = new ArrayList<>(people.stream().filter(x -> x.age() >= p.adultAge).toList());
        List<Person> mothers = adults.stream().filter(x -> x.woman).toList();
        Collections.shuffle(adults, chance);
        for (Person x : adults) {
            Person partner = x.family.members.get(x.woman ? 0 : 1);
            List<Person> fits = mothers.stream().filter(m -> m.months - x.months >= 20 * 12 && m.months - x.months <= 38 * 12 && m.children.size() < m.wantedChildren
                                                             && !partner.parents.contains(m)).toList();
            // nobody fits: the parents are dead
            if (fits.isEmpty())
                continue;
            Person mother = fits.get(chance.nextInt(fits.size()));
            for (Person parent : mother.family.members.subList(0, 2)) {
                x.parents.add(parent);
                parent.children.add(x);
            }
        }
    }

    private Person birth(Family f, Person father, Person mother) {
        Person child = newPerson(random.nextBoolean(), 0);
        for (Person parent : List.of(father, mother)) {
            child.parents.add(parent);
            parent.children.add(child);
        }
        join(child, f);
        births++;
        return child;
    }

    private Person newPerson(boolean woman, int months) {
        double skill = Math.exp(p.skillSpread * random.nextGaussian() - p.skillSpread * p.skillSpread / 2);
        int    wants = 0;
        for (int i = 0; i < 5; i++)
            if (random.nextDouble() < p.wantedChildren / 5)
                wants++;
        Person x = new Person(woman, months, skill, wants, p.factories && random.nextDouble() < p.enterprisingShare);
        people.add(x);
        return x;
    }

    private Family newFamily(double income) {
        Family f = new Family(ledger.open("family", 0, 0));
        f.place = freePlaces.isEmpty() ? familyPlaces++ : freePlaces.removeLast();
        f.income = income;
        families.add(f);
        return f;
    }

    private void join(Person x, Family f) {
        x.family = f;
        f.members.add(x);
    }

    /** an adult child gets its share of the food and up to half a share of the money */
    private void leaveHome(Person x) {
        Family home = x.family;
        Family own  = newFamily(0);
        int    n    = home.members.size();
        ledger.trade(home.account, own.account, home.account.goods() / n, 0);
        ledger.pay(home.account, own.account, home.account.money() / n / 2);
        home.members.remove(x);
        join(x, own);
        own.wellFed  = home.wellFed;
        x.wantedWage = businesses.get(random.nextInt(businesses.size())).wage;
    }

    private void marry() {
        List<Person> men = new ArrayList<>(), women = new ArrayList<>();
        for (Family f : families)
            if (f.members.stream().filter(m -> m.age() >= p.adultAge).count() == 1) {
                Person x = f.members.getFirst();
                if (x.age() >= p.adultAge && x.age() < 60)
                    (x.woman ? women : men).add(x);
            }
        Collections.shuffle(men, random);
        for (Person w : women) {
            if (random.nextDouble() > 4 * p.marriageChance)
                continue;
            for (Person m : men)
                if (m.family != w.family && Math.abs(m.months - w.months) < 8 * 12 && !w.parents.contains(m) && !m.parents.contains(w) && Collections.disjoint(m.parents, w.parents)) {
                    men.remove(m);
                    Family from = w.family, to = m.family;
                    to.members.add(1, w);
                    from.members.remove(w);
                    w.family = to;
                    for (Person child : List.copyOf(from.members)) {
                        from.members.remove(child);
                        join(child, to);
                    }
                    to.income += from.income;
                    to.wellFed = Math.min(to.wellFed, from.wellFed);
                    dissolve(from, List.of(to));
                    break;
                }
        }
    }

    private void die(Person x) {
        x.alive = false;
        dismiss(x);
        people.remove(x);
        Family f = x.family;
        f.members.remove(x);
        for (Person parent : x.parents)
            parent.children.remove(x);
        for (Person child : x.children)
            child.parents.remove(x);
        if (f.members.stream().anyMatch(m -> m.age() >= p.adultAge))
            return;
        // nobody is left in this place who could feed the children
        if (families.size() == 1)
            for (Person orphan : List.copyOf(f.members)) {
                orphan.alive = false;
                people.remove(orphan);
                f.members.remove(orphan);
                deaths++;
                starved++;
            }
        // the last adult died: grown up children inherit, orphans go to a relative or another family
        List<Family> heirs = new ArrayList<>();
        for (Person child : x.children)
            if (child.family != f && !heirs.contains(child.family))
                heirs.add(child.family);
        if (!f.members.isEmpty() && families.size() > 1) {
            Family home = heirs.isEmpty() ? f : heirs.getFirst();
            while (home == f)
                home = families.get(random.nextInt(families.size()));
            for (Person orphan : List.copyOf(f.members)) {
                f.members.remove(orphan);
                join(orphan, home);
            }
            if (!heirs.contains(home))
                heirs.add(home);
        }
        dissolve(f, heirs);
    }

    /** without heirs the state gets the money, and businesses go to a random family */
    private void dissolve(Family f, List<Family> heirs) {
        families.remove(f);
        for (int i = 0; i < heirs.size(); i++) {
            Account heir = heirs.get(i).account;
            ledger.trade(f.account, heir, f.account.goods() / (heirs.size() - i), 0);
            ledger.pay(f.account, heir, f.account.money() / (heirs.size() - i));
        }
        if (finance != null)
            for (Bank b : finance.banks)
                if (b.owner == f && !families.isEmpty())
                    b.owner = heirs.isEmpty() ? families.get(random.nextInt(families.size())) : heirs.getFirst();
        ledger.consume(f.account, f.account.goods());
        ledger.pay(f.account, state, f.account.money());
        for (Business b : List.copyOf(f.holdings)) {
            if (heirs.isEmpty())
                b.give(f, families.isEmpty() ? b.owner : families.get(random.nextInt(families.size())), b.sharesOf(f));
            for (int i = 0; i < heirs.size(); i++)
                b.give(f, heirs.get(i), b.sharesOf(f) / (heirs.size() - i));
        }
        for (Business b : List.copyOf(f.businesses)) {
            List<Family> next = heirs.isEmpty() ? families : heirs;
            if (!next.isEmpty()) {
                setOwner(b, next.get(random.nextInt(next.size())));
                journal.add("%s is %s", b.name(), heirs.isEmpty() ? "left without heirs and goes to another family" : "inherited");
            }
        }
        ledger.close(f.account);
        freePlaces.add(f.place);
    }

    // ---------------------------------------------------------------- statistics

    /** money and the value of businesses and banks */
    double wealth(Family f) {
        double sum = f.account.money() / UNIT;
        if (finance != null) {
            for (Business b : f.businesses)
                sum += finance.equity(b) * b.stake(f);
            for (Business b : f.holdings)
                sum += finance.equity(b) * b.stake(f);
            for (Bank b : finance.banks)
                if (b.owner == f)
                    sum += b.account.money() / UNIT;
        }
        return sum;
    }

    /** the same as {@link #wealth} for every family, but much faster because it looks at every business only once */
    private double[] wealthPerAdult() {
        double[] all = new double[familyPlaces];
        for (Family f : families)
            all[f.place] = f.account.money() / UNIT;
        if (finance != null) {
            for (Business b : businesses) {
                double equity = finance.equity(b);
                all[b.owner.place] += equity * b.stake(b.owner);
                for (int i = 0; i < b.holders.size(); i++)
                    all[b.holders.place(i)] += equity * b.holders.amount(i) / b.shares;
            }
            for (Bank b : finance.banks)
                all[b.owner.place] += b.account.money() / UNIT;
        }
        double[] wealth = new double[families.size()];
        for (int i = 0; i < wealth.length; i++) {
            int adults = 0;
            for (Person m : families.get(i).members)
                if (m.age() >= p.adultAge)
                    adults++;
            wealth[i] = all[families.get(i).place] / Math.max(1, adults);
        }
        return wealth;
    }

    private PeopleStats stats() {
        int    able    = 0, jobless = 0, idle = 0;
        double wages   = 0, workers = 0;
        for (Person x : people)
            if (canWork(x)) {
                able++;
                if (x.employer == null)
                    jobless++;
                else {
                    wages += x.employer.wage;
                    workers++;
                }
            }
        for (Business b : businesses)
            if (b.staff.isEmpty())
                idle++;
        double[] money = wealthPerAdult();
        Arrays.sort(money);
        double sum = 0, ranked = 0, top = 0;
        int    n   = money.length;
        for (int i = 0; i < n; i++) {
            sum += money[i];
            ranked += (i + 1) * money[i];
            if (i >= n * 0.99)
                top += money[i];
        }
        return new PeopleStats(people.size(), able == 0 ? 0 : (double) jobless / able, hungry, starved, births, deaths, foodPrice, workers == 0 ? 0 : wages / workers,
                spentOnFood / Math.max(1e-9, spentOnFood + spentOnComforts), comfortsBought, (double) aided / Math.max(1, people.size()), taxRate,
                sum == 0 ? 0 : 2 * ranked / (n * sum) - (n + 1.0) / n, sum == 0 ? 0 : top / sum, idle, businesses.size(), ledger.credit() / UNIT, ledger.money() / UNIT,
                finance == null ? 0 : finance.built, finance == null ? 0 : finance.sold, finance == null ? 0 : finance.bankruptcies, finance == null ? 0 : finance.closed, finance == null ? 0 : finance.rescues, purchases, spent, hired);
    }
}
