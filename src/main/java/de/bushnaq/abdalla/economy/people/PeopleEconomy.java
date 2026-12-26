package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Account;
import de.bushnaq.abdalla.economy.Ledger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * People live in families, work, eat, marry, have children and die. Farms sell food, workshops sell comforts.
 * The amount of money never changes and nobody gets more productive.
 */
public final class PeopleEconomy {
    private static final double UNIT = Ledger.UNIT;

    private final List<Business> businesses = new ArrayList<>();
    private final List<Family>   families   = new ArrayList<>();
    private final Ledger         ledger     = new Ledger();
    private final PeopleParams   p;
    private final List<Person>   people     = new ArrayList<>();
    private final Random         random;
    private final Account        state;

    private double aidPerMonth;
    private double foodPrice;
    /** 1 in normal times, less if the harvest fails */
    private double harvest = 1;
    private double taxRate;
    private double taxedPerMonth;

    // counted during one month
    private int    aided, births, deaths, hungry, starved;
    private double aidPaid, comfortsBought, spentOnComforts, spentOnFood, foodBought, taxed;

    public PeopleEconomy(PeopleParams params, long seed) {
        p      = params;
        random = new Random(seed);
        state  = ledger.open("state", 0, 0);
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
            boolean farm  = i < p.farms;
            double  sales = farm ? food : 0.4 * p.startPeople / p.workshops;
            double  stock = sales * (farm ? p.stockMonthsFood : p.stockMonthsComfort);
            double  jobs  = farm ? food / p.farmOutput : sales;
            Business b = new Business(ledger.open((farm ? "farm " : "workshop ") + i, Math.round(jobs * p.cashMonths * UNIT), Math.round(stock * UNIT)), farm);
            b.wage          = wage;
            b.price         = farm ? foodPrice : 1.2 * p.startPriceFactor;
            b.expectedSales = sales;
            b.owner         = families.get(random.nextInt(families.size()));
            b.owner.businesses.add(b);
            businesses.add(b);
        }
    }

    public PeopleStats advanceMonth() {
        aided   = births = deaths = hungry = starved = 0;
        aidPaid = comfortsBought = spentOnComforts = spentOnFood = foodBought = taxed = 0;
        for (Family f : families)
            f.incomeThisMonth = 0;
        if (people.isEmpty())
            return stats();
        plan();
        labourMarket();
        payWages();
        produce();
        shop();
        eat();
        payOwners();
        setTax();
        liveAndDie();
        ledger.audit();
        return stats();
    }

    /** part of all jobs and stocks is lost at once */
    public void disaster(double share) {
        for (Business b : businesses) {
            ledger.consume(b.account, Math.round(b.account.goods() * share));
            for (Person w : List.copyOf(b.staff))
                if (random.nextDouble() < share)
                    dismiss(w);
        }
    }

    /** @param factor what every farm worker now produces, compared to normal */
    public void setHarvest(double factor) {
        harvest = factor;
    }

    // ---------------------------------------------------------------- businesses

    private void plan() {
        for (Business b : businesses) {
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
            double worth = b.price * marginal;
            if (worth < b.wage)
                wanted = Math.min(wanted, labour * (worth < 0.8 * b.wage ? 0.9 : 0.97));
            // good profits attract more production, which then has to find buyers
            else if (worth > p.growthMargin * b.wage && stock < 2 * target)
                wanted = Math.max(wanted, labour * (1 + p.growth) + 0.5 * random.nextDouble());
            b.targetLabour = Math.max(wanted, 1);
            if (b.account.money() < b.targetLabour * b.wage * UNIT)
                takeOver(b, Math.round(b.targetLabour * b.wage * UNIT) - b.account.money());
            b.targetLabour = Math.min(b.targetLabour, b.account.money() / UNIT / b.wage);
            // a business that does not pay for its workers must lower wages
            if (worth < b.wage)
                b.wage *= 1 - p.maxWageStep * random.nextDouble();
        }
    }

    /** the owner puts money into a business that cannot pay wages, or somebody else gets it for doing so */
    private void takeOver(Business b, long missing) {
        if (free(b.owner) < missing) {
            Family best = b.owner;
            for (int i = 0; i < 20; i++) {
                Family f = families.get(random.nextInt(families.size()));
                if (free(f) > free(best))
                    best = f;
            }
            if (free(best) > free(b.owner) && b.account.money() < b.wage * UNIT)
                setOwner(b, best);
        }
        ledger.pay(b.owner.account, b.account, Math.clamp(missing, 0, Math.max(0, free(b.owner))));
    }

    /** money a family does not need for food in the next months */
    private long free(Family f) {
        return f.account.money() - Math.round(p.reserveMonths * need(f) * foodPrice * UNIT);
    }

    private void setOwner(Business b, Family f) {
        b.owner.businesses.remove(b);
        b.owner = f;
        f.businesses.add(b);
    }

    private double output(Business b, double labour) {
        if (!b.farm)
            return labour;
        double crowded = labour > p.landPerFarm ? Math.pow(p.landPerFarm / labour, p.crowding) : 1;
        return p.farmOutput * labour * crowded;
    }

    private double marginalOutput(Business b, double labour) {
        return output(b, labour + 0.5) - output(b, labour - 0.5);
    }

    private double labourFor(Business b, double output) {
        if (!b.farm)
            return output;
        double labour = output / p.farmOutput;
        return labour <= p.landPerFarm ? labour : p.landPerFarm * Math.pow(labour / p.landPerFarm, 1 / (1 - p.crowding));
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
        double[] open = new double[businesses.size()];
        for (int i = 0; i < open.length; i++)
            open[i] = businesses.get(i).targetLabour - businesses.get(i).labour();
        for (Person w : seekers) {
            if (goesFarming(w)) {
                int k = random.nextInt(p.farms);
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
                double worth = b.price * marginalOutput(b, Math.max(1, b.labour()));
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
    }

    private void dismiss(Person w) {
        if (w.employer != null) {
            w.wantedWage = w.employer.wage;
            w.employer.staff.remove(w);
            w.employer = null;
        }
    }

    private void payWages() {
        for (Business b : businesses)
            for (Person w : List.copyOf(b.staff)) {
                long wage = Math.round(b.wage * w.skill * UNIT);
                if (b.account.money() < wage)
                    dismiss(w);// nobody works without pay
                else
                    payIncome(b.account, w.family, wage);
            }
    }

    private void payIncome(Account from, Family to, long money) {
        long tax = (long) (money * taxRate);
        ledger.pay(from, state, tax);
        ledger.pay(from, to.account, money - tax);
        taxed += money / UNIT;
        to.incomeThisMonth += (money - tax) / UNIT;
    }

    private void produce() {
        for (Business b : businesses)
            ledger.produce(b.account, Math.round(output(b, b.labour()) * (b.farm ? harvest : 1) * UNIT));
    }

    private void payOwners() {
        for (Business b : businesses) {
            b.expectedSales += 0.2 * (b.demand - b.expectedSales);
            b.undelivered = b.missed;
            b.lastDemand  = b.demand;
            b.missed      = b.demand = 0;
            long extra = b.account.money() - Math.round(p.cashMonths * Math.max(b.targetLabour, 1) * b.wage * UNIT);
            if (extra > 0)
                payIncome(b.account, b.owner, extra / 3);
        }
        for (Family f : families)
            f.income += 0.1 * (f.incomeThisMonth - f.income);
    }

    // ---------------------------------------------------------------- shopping

    private double appetite(Person x) {
        return x.age() < p.adultAge ? p.childAppetite : 1;
    }

    private double need(Family f) {
        double sum = 0;
        for (Person m : f.members)
            sum += appetite(m);
        return sum;
    }

    private void shop() {
        List<Business> farms     = new ArrayList<>(businesses.subList(0, p.farms));
        List<Business> workshops = new ArrayList<>(businesses.subList(p.farms, businesses.size()));
        List<Family>   queue     = new ArrayList<>(families);
        Collections.shuffle(queue, random);
        // farm workers get their food first
        queue.sort(Comparator.comparing(f -> f.members.stream().noneMatch(m -> m.employer != null && m.employer.farm)));
        // everybody gets the chance to buy food for this month before anybody fills the pantry
        for (Family f : queue)
            buyFoodForThisMonth(f, farms);
        for (Family f : queue) {
            long wanted = Math.round((1 + p.pantryMonths) * need(f) * UNIT) - f.account.goods();
            if (wanted > 0 && f.income > 0)
                buy(f, farms, wanted, f.account.money() / 2, 3, true);
        }
        for (Family f : queue) {
            long budget = (long) (p.spendRate * free(f));
            if (budget > 0) {
                long before = f.account.money();
                long got    = buy(f, workshops, Long.MAX_VALUE, budget, 3, true);
                ledger.consume(f.account, got);
                comfortsBought += got / UNIT;
                spentOnComforts += (before - f.account.money()) / UNIT;
            }
        }
        if (foodBought > 0)
            foodPrice = spentOnFood / foodBought;
    }

    private void buyFoodForThisMonth(Family f, List<Business> farms) {
        long    need  = Math.round(need(f) * UNIT);
        boolean aid   = false;
        for (int attempt = 0; attempt < 3 && f.account.goods() < need; attempt++) {
            long missing = need - f.account.goods();
            // first the usual few farms, then all of them
            buy(f, farms, missing, f.account.money(), attempt == 0 ? 3 : farms.size(), attempt == 0);
            missing = need - f.account.goods();
            long price = cheapest(farms, missing);
            if (missing <= 0 || price <= f.account.money())
                continue;
            long short_ = price - f.account.money();
            short_ -= helpFromRelatives(f, short_);
            if (short_ > 0 && p.foodAid) {
                long paid = Math.min(short_, state.money());
                ledger.pay(state, f.account, paid);
                aidPaid += paid / UNIT;
                aid |= paid > 0;
            }
        }
        if (aid) {
            f.wellFed = 0;
            aided += f.members.size();
        }
    }

    /** what the missing food costs at the cheapest farms that have some */
    private long cheapest(List<Business> farms, long missing) {
        List<Business> sorted = new ArrayList<>(farms);
        sorted.sort(Comparator.comparingDouble(b -> b.price));
        double cost = 0;
        for (Business b : sorted) {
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
        for (int i = 0; i < visits; i++)
            Collections.swap(sellers, i, i + random.nextInt(sellers.size() - i));
        List<Business> visited = new ArrayList<>(sellers.subList(0, visits));
        visited.sort(Comparator.comparingDouble(b -> b.price));
        long got = 0;
        for (Business b : visited) {
            long sold  = Math.min(Math.min(wanted - got, (long) (budget / b.price)), b.account.goods());
            long money = Math.min(budget, Math.round(sold * b.price));
            ledger.trade(b.account, f.account, sold, money);
            budget -= money;
            got += sold;
            b.demand += sold / UNIT;
            if (b.farm) {
                spentOnFood += money / UNIT;
                foodBought += sold / UNIT;
            }
        }
        // only customers who leave without what they could pay for are missed sales
        double missed = Math.min(wanted - got, budget / visited.getLast().price) / UNIT / visits;
        if (first && missed > 0.001)
            for (Business b : visited) {
                b.demand += missed;
                b.missed += missed;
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
        for (Family f : List.copyOf(families))
            if (f.members.size() > 1 && wantsChild(f))
                birth(f, f.members.get(0), f.members.get(1));
    }

    private boolean wantsChild(Family f) {
        Person a = f.members.get(0), b = f.members.get(1);
        if (a.age() < p.adultAge || b.age() < p.adultAge)
            return false;
        Person wife = a.woman ? a : b;
        return wife.age() <= p.lastBirthAge && wife.children.size() < wife.wantedChildren && f.wellFed >= 12 && free(f) > 0
               && (need(f) + p.childAppetite) * foodPrice < p.affordableFoodShare * f.income && random.nextDouble() < p.birthChance;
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
        Person x = new Person(woman, months, skill, wants);
        people.add(x);
        return x;
    }

    private Family newFamily(double income) {
        Family f = new Family(ledger.open("family", 0, 0));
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
        for (int i = 0; i < heirs.size(); i++) {
            Account heir = heirs.get(i).account;
            ledger.trade(f.account, heir, f.account.goods() / (heirs.size() - i), 0);
            ledger.pay(f.account, heir, f.account.money() / (heirs.size() - i));
        }
        ledger.consume(f.account, f.account.goods());
        ledger.pay(f.account, state, f.account.money());
        families.remove(f);
        for (Business b : List.copyOf(f.businesses)) {
            List<Family> next = heirs.isEmpty() ? families : heirs;
            if (!next.isEmpty())
                setOwner(b, next.get(random.nextInt(next.size())));
        }
        ledger.close(f.account);
    }

    // ---------------------------------------------------------------- statistics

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
        double[] money = families.stream().mapToDouble(f -> f.account.money() / UNIT / Math.max(1, f.members.stream().filter(m -> m.age() >= p.adultAge).count())).toArray();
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
                sum == 0 ? 0 : 2 * ranked / (n * sum) - (n + 1.0) / n, sum == 0 ? 0 : top / sum, idle);
    }
}
