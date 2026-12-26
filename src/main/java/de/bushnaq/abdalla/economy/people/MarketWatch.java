package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

import java.util.List;
import java.util.Locale;

/** Debug tool: one good in one place in one month, to see what moves its price. */
record MarketWatch(int sellers, double cheapest, double average, double dearest, double wage, double stock, double usualStock, double soldHere, double soldToShips, double lost, double workers, double wanted, double jobs) {

    /** @param good a number from {@link Trader}, for a luxury only LUXURY because every place makes just its own */
    static MarketWatch of(PeopleEconomy e, int good) {
        List<Business> list = e.businesses.stream().filter(b -> good == Trader.FOOD ? b.farm : good == Trader.COMFORT ? b.workshop() : b.luxury).toList();
        double cheapest = Double.MAX_VALUE, dearest = 0, price = 0, wage = 0, stock = 0, usual = 0, all = 0, ships = 0, lost = 0, workers = 0, wanted = 0, jobs = 0;
        for (Business b : list) {
            cheapest = Math.min(cheapest, b.price);
            dearest  = Math.max(dearest, b.price);
            price += b.price * b.labour();
            wage += b.wage * b.labour();
            stock += b.account.goods() / (double) Ledger.UNIT;
            usual += b.expectedSales * (b.farm ? e.p.stockMonthsFood : e.p.stockMonthsComfort);
            all += b.lastDemand;
            ships += b.lastShipDemand;
            lost += b.undelivered;
            workers += b.labour();
            wanted += b.targetLabour;
            jobs += b.buildings;
        }
        return new MarketWatch(list.size(), list.isEmpty() ? 0 : cheapest, price / Math.max(1e-9, workers), dearest, wage / Math.max(1e-9, workers), stock, usual, all - ships - lost, ships, lost, workers, wanted, jobs);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%3d sellers, price %.2f (%.2f to %.2f) = %.2f wages | stock %5.0f of %5.0f usual | sold here %5.0f, to ships %5.0f, lost %5.0f | %4.0f workers, %4.0f wanted, %4.0f jobs", sellers, average, cheapest, dearest,
                average / Math.max(1e-9, wage), stock, usualStock, soldHere, soldToShips, lost, workers, wanted, jobs);
    }
}
