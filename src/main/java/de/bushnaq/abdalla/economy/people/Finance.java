package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;
import de.bushnaq.abdalla.economy.people.Bank.Loan;

import java.util.ArrayList;
import java.util.List;

/**
 * Buildings, banks and the trade with whole businesses. Enterprising families save until they can pay a part of a business
 * themselves and borrow the rest. A loan creates money, paying it back removes it again.
 */
final class Finance {
    private static final double UNIT = Ledger.UNIT;

    final List<Bank>            banks   = new ArrayList<>();
    private final PeopleEconomy e;
    /** price of the comforts that buildings are made of */
    double                      material = 1.2;
    private final PeopleParams  p;
    boolean                     lending = true;
    /** yearly interest on all loans, follows how much of the possible lending is used */
    double                      interest;
    private double              forSavers;
    /** land of closed farms that nobody owns, in the workers it has room for */
    double                      freeFields;
    /** since the start */
    double                      fieldsSold;

    private int checks;

    // counted during one month
    int bankruptcies, built, closed, rescues, sold, takeovers;
    /** money for shares, and the part of it that went to businesses */
    double sharesSold, raised;

    Finance(PeopleEconomy economy) {
        e = economy;
        p = economy.p;
        interest = p.lowestInterest;
        for (int i = 0; i < p.banks; i++) {
            Bank b = new Bank(e.ledger.open("bank " + i, Math.round(p.bankFunds * UNIT), 0));
            b.owner = e.enterprisingFamily();
            banks.add(b);
        }
    }

    void startMonth() {
        bankruptcies = built = closed = rescues = sold = takeovers = 0;
        sharesSold   = raised = 0;
        double sum = 0, n = 0;
        for (Business b : e.businesses)
            if (b.workshop()) {
                sum += b.price * b.staff.size();
                n += b.staff.size();
            }
        if (n > 0)
            material = sum / n;
        double used = Math.clamp(e.ledger.credit() / (double) mostLoans(), 0, 1);
        interest += 0.1 * (p.lowestInterest + p.scarcityInterest * used * used - interest);
    }

    /** the original money must cover the reserves for all money */
    private long mostLoans() {
        return (long) ((e.ledger.money() - e.ledger.credit()) * (1 / p.reserves - 1));
    }

    // ---------------------------------------------------------------- one month of a business

    /** repairs and new buildings, bought from the workshops */
    void maintain(List<Business> workshops) {
        // fields that nobody works on go wild
        freeFields *= 1 - p.wear;
        for (Business b : List.copyOf(e.businesses)) {
            if (b.buildings >= 1)
                b.busy += 0.08 * (Math.min(1, b.labour() / b.buildings) - b.busy);
            double lost = b.buildings * p.wear;
            b.buildings -= lost;
            // repairs only if the work is worth it
            if (b.profit > 0 || b.months < 24)
                b.ordered += Math.min(lost, Math.max(0, b.labour() * 1.1 - b.buildings));
            expand(b);
            if (b.ordered <= 1e-6)
                continue;
            long before = b.account.money();
            long budget = b.buildings < 1 ? before : Math.max(0, before - Math.round(b.wage * b.labour() * UNIT / 2));
            long got    = e.buy(b.material, b.account, workshops, Math.round(Math.min(b.ordered, Math.max(p.slowestBuilding, p.buildingPace * (b.ordered + b.buildings))) * p.buildingCost * UNIT), budget, 5, false);
            e.ledger.consume(b.material, got);
            double jobs = got / UNIT / p.buildingCost;
            b.buildings += jobs;
            b.ordered = Math.max(0, b.ordered - jobs);
            b.repairs += (before - b.account.money()) / UNIT;
        }
    }

    /** yearly profit of one more job, compared to what it costs */
    double returnOn(Business b) {
        double job = p.buildingCost * material;
        double out = b.price * (b.farm ? p.farmOutput : e.marginalOutput(b, Math.max(1, b.labour())));
        return 12 * (0.9 * out - b.wage) / job - 12 * p.wear;
    }

    double requiredYield() {
        return interest + p.riskPremium;
    }

    private void expand(Business b) {
        if (b.trader != null || b.farm && b.buildings > 0.95 * p.landPerFarm || b.ordered > 0.05 * b.buildings || b.buildings < 1 || Math.min(b.busy, b.labour() / b.buildings) < 0.9 || b.profit <= 0 || returnOn(b) < requiredYield())
            return;
        double jobs = Math.max(1, 0.1 * b.buildings);
        if (b.farm) {
            jobs = Math.min(jobs, p.landPerFarm - b.buildings);
            if (freeFields > 0) {
                buyFields(b, jobs);
                return;
            }
        }
        long   cost = Math.round(jobs * p.buildingCost * material * UNIT);
        long   own  = Math.max(0, b.account.money() - Math.round(b.wage * b.labour() * UNIT));
        if (own < cost) {
            borrow(b, Math.min(cost - own, credit(b, value(b) + cost / UNIT)));
            b.wantsMoney = Math.max(0, cost - Math.max(0, b.account.money() - Math.round(b.wage * b.labour() * UNIT)));
        }
        if (own + 1 >= cost || b.account.money() - Math.round(b.wage * b.labour() * UNIT) >= cost * 0.9)
            b.ordered += jobs;
    }

    private double fieldPrice() {
        return p.fieldPrice * p.buildingCost * material;
    }

    /** fields without a farmer belong to the state, the farm pays with money it does not need for wages */
    private void buyFields(Business b, double most) {
        double cash   = b.account.money() / UNIT - b.wage * b.labour();
        double fields = Math.min(Math.min(most, freeFields), cash / fieldPrice());
        if (fields <= 0)
            return;
        e.ledger.pay(b.account, e.state, Math.round(fields * fieldPrice() * UNIT));
        b.buildings += fields;
        freeFields -= fields;
        fieldsSold += fields;
    }

    /** what a business can still borrow if it is worth this much */
    private long credit(Business b, double value) {
        double byValue  = p.maxLoanShare * value - b.debt() / UNIT;
        // profit must cover interest and repayment
        double byProfit = Math.max(0, b.profit / 1.25 - payment(b.debt() / UNIT)) / payment(1);
        return Math.round(Math.max(0, Math.min(byValue, byProfit)) * UNIT);
    }

    private double payment(double loan) {
        return loan * (1.0 / p.loanMonths + interest / 12);
    }

    /** what this bank can still lend to the business */
    private long room(Bank bank, Business b) {
        double all = bank.account.money() / p.bankFundsShare - bank.lent();
        double one = p.largestLoan * bank.account.money() - bank.lentTo(b);
        return (long) Math.max(0, Math.min(all, one));
    }

    /** one bank lends everything if it can, otherwise several share the loan. @return false if they cannot lend this much */
    boolean borrow(Business b, long amount) {
        if (!lending || amount < UNIT / 100 || e.ledger.credit() + amount > mostLoans())
            return false;
        int  first = e.random.nextInt(banks.size());
        long all   = 0;
        for (int i = 0; i < banks.size(); i++) {
            Bank bank = banks.get((first + i) % banks.size());
            long room = room(bank, b);
            if (room >= amount) {
                lend(bank, b, amount);
                return true;
            }
            all += room;
        }
        if (all < amount || !p.sharedLoans)
            return false;
        long left = amount;
        for (int i = 0; i < banks.size(); i++) {
            Bank bank = banks.get((first + i) % banks.size());
            long part = Math.min(left, room(bank, b));
            if (part > 0)
                lend(bank, b, part);
            left -= part;
        }
        return true;
    }

    private void lend(Bank bank, Business b, long amount) {
        Loan loan = new Loan(bank, amount, p.loanMonths);
        e.ledger.lend(b.account, amount);
        bank.loans.add(loan);
        b.loans.add(loan);
        b.debt = -1;
    }

    /** money that must stay in the business */
    double reserved(Business b) {
        return b.ordered * p.buildingCost * material + 3 * payment(b.debt() / UNIT);
    }

    void payLoans() {
        for (Business b : List.copyOf(e.businesses)) {
            boolean late = false;
            for (Loan l : List.copyOf(b.loans)) {
                long due = Math.min(b.account.money(), (long) (l.open * interest / 12));
                e.ledger.pay(b.account, l.bank.account, due);
                forSavers += due * p.saversShare;
                b.costs += due / UNIT;
                long part = Math.min(l.open, l.part);
                late |= b.account.money() < part;
                part = Math.min(part, b.account.money());
                e.ledger.repay(b.account, part);
                l.open -= part;
                b.debt = -1;
                if (l.open == 0) {
                    l.bank.loans.remove(l);
                    b.loans.remove(l);
                }
            }
            b.late   = late ? b.late + 1 : 0;
            b.empty  = b.staff.isEmpty() ? b.empty + 1 : 0;
            b.profit += 0.1 * (b.income - b.costs - b.buildings * p.wear * p.buildingCost * material - b.profit);
            b.income = b.costs = b.repairs = 0;
            b.months++;
            if (b.late > 0 && b.profit > 0) {
                // an owner who believes in the business helps out
                long help = Math.clamp(Math.round(3 * payment(b.debt() / UNIT) * UNIT), 0, Math.max(0, e.free(b.owner)));
                e.ownerHelps(b, help);
                b.wantsMoney = Math.max(b.wantsMoney, Math.round(3 * payment(b.debt() / UNIT) * UNIT) - help);
            }
            if (b.late >= 6)
                bankrupt(b);
            else if (b.empty >= 12)
                close(b, "no staff for a year");
        }
    }

    // ---------------------------------------------------------------- the end of a business

    /** the creditors sell the business to the highest bidder, the owner gets what is left after the loans */
    void bankrupt(Business b) {
        bankruptcies++;
        e.journal.add("%s is bankrupt: debt %.0f, cash %.0f, profit %.2f, %d workers, %s", b.name(), b.debt() / UNIT, b.account.money() / UNIT, b.profit, b.staff.size(), b.why);
        Family best = null;
        long   bid  = 0;
        long   top  = Math.round(0.8 * buildingValue(b) * UNIT);
        for (int i = 0; i < 20; i++) {
            Family f     = e.families.get(e.random.nextInt(e.families.size()));
            long   offer = Math.min(top, e.free(f) - Math.round(2 * b.wage * UNIT));
            if (f != b.owner && f.enterprising() && offer > bid) {
                best = f;
                bid  = offer;
            }
        }
        if (best == null || bid < top / 4) {
            close(b, "bankrupt and nobody wants it");
            return;
        }
        e.ledger.pay(best.account, b.account, bid);
        settle(b);
        e.payHolders(b, b.account.money());
        b.cancelShares();
        e.setOwner(b, best);
        e.journal.add("%s is auctioned for %.0f", b.name(), bid / UNIT);
        e.ledger.pay(best.account, b.account, Math.clamp(Math.round(b.wage * b.labour() * UNIT), 0, Math.max(0, e.free(best))));
        b.late   = b.empty = b.months = 0;
        b.profit = 0;
    }

    void close(Business b, String reason) {
        closed++;
        e.journal.add("%s closes: %s", b.name(), reason);
        for (Person w : List.copyOf(b.staff))
            e.dismiss(w);
        // the stock is sold cheaply to a competitor
        Business buyer = null;
        for (Business o : e.businesses)
            if (o != b && b.trader == null && o.trader == null && o.farm == b.farm && o.luxury == b.luxury && (buyer == null || o.account.money() > buyer.account.money()))
                buyer = o;
        if (buyer != null) {
            long amount = Math.min(b.account.goods(), (long) (buyer.account.money() / 4 / (0.5 * buyer.price)));
            e.ledger.trade(b.account, buyer.account, amount, (long) (amount * 0.5 * buyer.price));
        }
        e.ledger.consume(b.account, b.account.goods());
        settle(b);
        e.payHolders(b, b.account.money());
        b.cancelShares();
        b.owner.businesses.remove(b);
        e.businesses.remove(b);
        if (b.farm && p.fieldsStay)
            freeFields += b.buildings;
        b.closed = true;
        e.ledger.close(b.account);
        e.ledger.close(b.material);
    }

    /** pays back as much as possible, the rest is a loss of the banks */
    private void settle(Business b) {
        b.debt = -1;
        for (Loan l : List.copyOf(b.loans)) {
            long paid = Math.min(l.open, b.account.money());
            e.ledger.repay(b.account, paid);
            long loss = l.open - paid;
            long own  = Math.min(loss, l.bank.account.money());
            e.ledger.writeOff(l.bank.account, own);
            if (loss > own)
                customersPay(loss - own);
            l.bank.loans.remove(l);
        }
        b.loans.clear();
        b.debt = -1;
    }

    /** a failed bank cannot return all deposits, so every family loses the same share of its money */
    private void customersPay(long loss) {
        rescues++;
        e.journal.add("a bank fails, its customers lose %.0f", loss / UNIT);
        long all = 0;
        for (Family f : e.families)
            all += f.account.money();
        double share = Math.min(1, (double) loss / all);
        for (Family f : e.families) {
            long part = Math.min(loss, (long) Math.ceil(f.account.money() * share));
            part = Math.min(part, f.account.money());
            e.ledger.writeOff(f.account, part);
            loss -= part;
        }
        if (loss > 0)
            throw new IllegalStateException("bank losses are larger than all deposits");
    }

    // ---------------------------------------------------------------- buying and building

    /** what the buildings would cost today */
    double buildingValue(Business b) {
        return b.buildings * p.buildingCost * material;
    }

    /** without cash and loans */
    double value(Business b) {
        double earns = 12 * b.profit / requiredYield();
        return Math.clamp(earns, 0.3 * buildingValue(b), 2 * buildingValue(b) + 1e-6);
    }

    /** part of the business that belongs to the owner */
    double equity(Business b) {
        return Math.max(0, value(b) + (b.account.money() - b.debt()) / UNIT);
    }

    void banksPayOwners() {
        paySavers();
        for (Bank b : banks) {
            long extra = b.account.money() - Math.max(Math.round(p.bankFunds * UNIT), Math.round(1.5 * p.bankFundsShare * b.lent()));
            if (extra > 0)
                e.payIncome(b.account, b.owner, extra / 12);
            if (b.account.money() < p.bankFunds * UNIT / 4) {
                // somebody rich gets the bank for new funds
                Family best = b.owner;
                for (int i = 0; i < 20; i++) {
                    Family f = e.families.get(e.random.nextInt(e.families.size()));
                    if (e.free(f) > e.free(best))
                        best = f;
                }
                long funds = e.free(best) / 4;
                if (funds > 0) {
                    e.ledger.pay(best.account, b.account, funds);
                    b.owner = best;
                    e.journal.add("a bank is saved by a rich family with %.0f", funds / UNIT);
                }
            }
        }
    }

    /** everybody gets interest in proportion to the savings */
    private void paySavers() {
        long all = 0;
        for (Family f : e.families)
            all += Math.max(0, e.free(f));
        for (Bank b : banks) {
            long pot = (long) Math.min(forSavers / banks.size(), b.account.money() / 10);
            if (all > 0)
                for (Family f : e.families)
                    e.payIncome(b.account, f, (long) (pot * (Math.max(0, e.free(f)) / (double) (all + 1))));
        }
        forSavers = 0;
    }

    /** own money needed for a business of the size a family dreams of */
    double savingGoal() {
        return p.savingGoal * jobCost() * (1 - p.maxLoanShare);
    }

    void invest() {
        // who needs money for food, or has nobody to follow, sells
        List<Business> offers = new ArrayList<>();
        for (Business b : e.businesses) {
            boolean old = b.owner.members.stream().noneMatch(m -> m.age() < p.retirementAge && m.age() >= p.adultAge);
            if (b.profit > 0 && equity(b) > 0 && (e.free(b.owner) < 0 || old && e.random.nextInt(60) == 0))
                offers.add(b);
        }
        double jobs = 0, busy = 0, planned = 0, shopYield = 0, farmYield = 0;
        int    farms = 0, ships = 0, luxuryShops = 0;
        double luxuryJobs = 0, luxuryBusy = 0, luxuryPlanned = 0, luxuryYield = 0;
        for (Business b : e.businesses)
            if (b.farm) {
                farms++;
                farmYield += returnOn(b);
            } else if (b.trader != null)
                ships++;
            else if (b.luxury) {
                luxuryShops++;
                luxuryJobs += b.buildings;
                luxuryBusy += b.labour();
                luxuryPlanned += b.ordered;
                luxuryYield += returnOn(b) * b.staff.size() / Math.max(1, b.buildings);
            } else {
                jobs += b.buildings;
                busy += b.labour();
                planned += b.ordered;
                shopYield += returnOn(b) * b.staff.size() / Math.max(1, b.buildings);
            }
        int workshops = e.businesses.size() - farms - ships - luxuryShops;
        luxuryYield   = luxuryShops == 0 ? 1 : luxuryYield / luxuryShops;
        shopYield     = workshops == 0 ? 1 : shopYield / workshops;
        farmYield = farms == 0 ? 1 : farmYield / farms;
        for (Family f : List.copyOf(e.families)) {
            if (!f.enterprising() || e.free(f) <= 0 || e.random.nextDouble() > p.investChance)
                continue;
            if (!offers.isEmpty()) {
                Business b = offers.get(e.random.nextInt(offers.size()));
                if (buyBusiness(f, b)) {
                    offers.remove(b);
                    continue;
                }
            }
            if (e.world != null && e.world.wantsShip(e)) {
                e.world.build(e, f);
                continue;
            }
            double affordable = 0.8 * e.free(f) / UNIT / (1 - p.maxLoanShare) / jobCost();
            if (farms < p.farms && farmYield > requiredYield()) {
                // fields that are already there are cheaper than new ones
                double cheap = Math.min(Math.min(p.landPerFarm, freeFields), 0.8 * e.free(f) / UNIT / (1 - p.maxLoanShare) / (fieldPrice() + 2 * e.averageWage()));
                if (cheap >= p.smallestStart ? build(f, true, cheap, true) : affordable >= p.smallestStart && build(f, true, Math.min(p.landPerFarm, affordable), false))
                    farms++;
            } else {
                boolean shop   = shopYield > requiredYield() && planned < 0.05 * jobs + 5 && busy > p.busyShare * jobs;
                boolean luxury = p.luxuryKinds > 0 && luxuryYield > requiredYield() && luxuryPlanned < 0.05 * luxuryJobs + 5 && luxuryBusy >= p.busyShare * luxuryJobs;
                double  size   = Math.min(p.largestStart, affordable);
                if ((shop || luxury) && size >= p.smallestStart && build(f, false, size, false)) {
                    // whatever earns more
                    if (luxury && (!shop || luxuryYield > shopYield)) {
                        e.businesses.getLast().luxury = true;
                        luxuryPlanned += size;
                    } else
                        planned += size;
                }
            }
        }
    }

    /** new shares for this money at the current price */
    long sharesFor(Business b, long money) {
        double worth = Math.max(equity(b), money / UNIT / 4);
        return Math.max(1, Math.round(money / UNIT / worth * b.shares));
    }

    /** shares for sale, new ones if there is no seller */
    private static final class Offer {
        final Business business;
        /** money the seller wants */
        double         left;
        final Family   seller;

        Offer(Business business, Family seller, double left) {
            this.business = business;
            this.seller   = seller;
            this.left     = left;
        }
    }

    /** families with savings buy shares from businesses that need money, from people who need money and from owners who do not want all eggs in one basket */
    void tradeShares() {
        List<Offer> offers = new ArrayList<>();
        // no money moves before all offers are made
        long[] freeMoney = new long[e.familyPlaces()];
        for (Family f : e.families)
            freeMoney[f.place] = e.free(f);
        for (Business b : e.businesses) {
            double equity = equity(b);
            boolean sound = b.profit > 0 && equity > 0 && (b.staff.size() >= p.publicFrom || !b.holders.isEmpty());
            if (sound) {
                if (b.wantsMoney > 0)
                    offers.add(new Offer(b, null, Math.min(b.wantsMoney / UNIT, equity / 4)));
                double stake = b.stake(b.owner);
                double most  = equity * (stake - p.smallestStake);
                if (most > 0 && equity * stake > e.wealth(b.owner) / 2)
                    offers.add(new Offer(b, b.owner, Math.min(most, p.spreadRisk * equity)));
                for (int i = 0; i < b.holders.size(); i++) {
                    long free = freeMoney[b.holders.place(i)];
                    if (free < 0)
                        offers.add(new Offer(b, b.holders.family(i), Math.min(equity * ((double) b.holders.amount(i) / b.shares), -free / UNIT)));
                }
            }
            b.wantsMoney = 0;
        }
        List<Family> buyers = new ArrayList<>(e.families);
        java.util.Collections.shuffle(buyers, e.random);
        for (Family f : buyers) {
            if (offers.isEmpty())
                break;
            // who still saves for a business of its own does not buy shares
            double free = e.free(f) / UNIT;
            if (f.enterprising() && f.businesses.isEmpty())
                free -= savingGoal();
            double budget = p.shareSaving * free;
            if (budget < 0.1)
                continue;
            Offer best = null;
            for (int i = 0; i < 3; i++) {
                Offer o = offers.get(e.random.nextInt(offers.size()));
                if (o.seller != f && (best == null || shareYield(o) > shareYield(best)))
                    best = o;
            }
            if (best == null || shareYield(best) < interest)
                continue;
            buyShares(f, best, Math.min(budget, best.left));
            if (best.left < 0.1)
                offers.remove(best);
        }
        for (Business b : e.businesses)
            changeControl(b);
    }

    /** yearly profit for the price of a share */
    private double shareYield(Offer o) {
        return 12 * o.business.profit / Math.max(1e-6, equity(o.business));
    }

    private void buyShares(Family f, Offer o, double price) {
        Business b     = o.business;
        long     money = Math.round(price * UNIT);
        if (o.seller == null) {
            b.issue(f, sharesFor(b, money));
            e.ledger.pay(f.account, b.account, money);
            raised += price;
        } else {
            long n = Math.min(b.sharesOf(o.seller), (long) (price / equity(b) * b.shares));
            b.give(o.seller, f, n);
            e.ledger.pay(f.account, o.seller.account, money);
        }
        sharesSold += price;
        o.left -= price;
    }

    /** the enterprising family with the most shares runs the business */
    void changeControl(Business b) {
        Family old = b.owner, best = old;
        long most = b.sharesOf(old);
        for (int i = 0; i < b.holders.size(); i++)
            if (b.holders.amount(i) > most && b.holders.family(i).enterprising()) {
                best = b.holders.family(i);
                most = b.holders.amount(i);
            }
        if (best == old)
            return;
        long n = b.sharesOf(old);
        e.setOwner(b, best);
        b.give(best, old, n);
        takeovers++;
        e.journal.add("%s is taken over by its largest shareholder", b.name());
    }

    /** every share exists once, and both sides know about it */
    void auditShares() {
        checks++;
        int shareholders = 0;
        for (Family f : e.families)
            f.checked = checks;
        for (Business b : e.businesses) {
            if (b.sharesOf(b.owner) < 0 || b.holders.of(b.owner) != 0 || !b.owner.businesses.contains(b))
                throw new IllegalStateException(b.name() + " has wrong shares of the owner");
            shareholders += b.holders.size();
            long sum = 0;
            for (int i = 0; i < b.holders.size(); i++) {
                Family f = b.holders.family(i);
                sum += b.holders.amount(i);
                if (f.checked != checks || f.place != b.holders.place(i) || !f.holdings.contains(b))
                    throw new IllegalStateException(b.name() + " has a shareholder who does not exist or does not know it");
            }
            if (sum != b.holders.total())
                throw new IllegalStateException(b.name() + " has " + sum + " shares with others, but expects " + b.holders.total());
        }
        // every shareholder knows its shares, so families know too many if they know more than there are
        for (Family f : e.families)
            shareholders -= f.holdings.size();
        if (shareholders != 0)
            throw new IllegalStateException("families have shares that do not exist");
    }

    double jobCost() {
        return 1.1 * p.buildingCost * material + 2 * e.averageWage();
    }

    private boolean buyBusiness(Family f, Business b) {
        if (f == b.owner)
            return false;
        // only the shares of the owner change hands, the others keep theirs
        long price = Math.round(equity(b) * b.stake(b.owner) * UNIT);
        long own   = Math.min(price, e.free(f) * 8 / 10);
        long loan  = price - own;
        // a loan would also burden the other shareholders
        if (loan > 0 && !b.holders.isEmpty() || loan > credit(b, value(b)) || loan > 0 && !borrow(b, loan))
            return false;
        // the loan stays with the business that was bought
        e.ledger.pay(b.account, b.owner.account, loan);
        e.ledger.pay(f.account, b.owner.account, own);
        e.setOwner(b, f);
        sold++;
        e.journal.add("%s is sold for %.0f, %.0f of it borrowed", b.name(), price / UNIT, loan / UNIT);
        return true;
    }

    /** @return null if the family cannot pay for it, even with a loan */
    Business foundTrader(Family f, double price) {
        long cost = Math.round(price * UNIT);
        long own  = Math.min(cost, e.free(f) * 8 / 10);
        long loan = cost - own;
        if (loan > p.maxLoanShare * cost + 10)
            return null;
        Business b = e.newBusiness(false, 0, 0);
        b.owner = f;
        if (loan > 0 && !borrow(b, loan)) {
            e.ledger.close(b.account);
            e.ledger.close(b.material);
            return null;
        }
        e.ledger.pay(f.account, b.account, own);
        f.businesses.add(b);
        e.businesses.add(b);
        b.wage    = e.averageWage();
        b.price   = 1;
        b.ordered = p.shipCrew;
        built++;
        e.journal.add("trader %d is founded for %.0f, %.0f of it borrowed", b.id, price, loan / UNIT);
        return b;
    }

    /** @param fields true: takes over fields without a farmer, false: everything must be built */
    private boolean build(Family f, boolean farm, double jobs, boolean fields) {
        long     cost = Math.round(jobs * (fields ? fieldPrice() + 2 * e.averageWage() : jobCost()) * UNIT);
        long     own  = Math.min(cost, e.free(f) * 8 / 10);
        long     loan = cost - own;
        if (loan > p.maxLoanShare * cost + 10)
            return false;
        Business b = e.newBusiness(farm, 0, 0);
        b.owner = f;
        if (loan > 0 && !borrow(b, loan)) {
            e.ledger.close(b.account);
            e.ledger.close(b.material);
            return false;
        }
        e.ledger.pay(f.account, b.account, own);
        f.businesses.add(b);
        e.businesses.add(b);
        b.wage          = e.averageWage();
        b.price         = farm ? e.foodPrice : material;
        b.expectedSales = farm ? jobs * p.farmOutput * 0.8 : jobs * 0.8;
        if (fields) {
            e.ledger.pay(b.account, e.state, Math.round(jobs * fieldPrice() * UNIT));
            b.buildings = jobs;
            freeFields -= jobs;
            fieldsSold += jobs;
        } else
            b.ordered = jobs;
        built++;
        e.journal.add("%s is founded with %.0f jobs%s for %.0f, %.0f of it borrowed", b.name(), jobs, fields ? " on old fields" : "", cost / UNIT, loan / UNIT);
        return true;
    }
}
