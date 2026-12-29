package de.bushnaq.abdalla.economy.people;

import de.bushnaq.abdalla.economy.Ledger;

/** The ship of a trading business. The cargo is the stock of the business, the money stays in the ledger of its home. */
final class Trader {
    final Business      business;
    final PeopleEconomy home;
    /** where the ship is, or where it was last */
    PeopleEconomy       at;
    PeopleEconomy       to;
    int                 daysLeft;
    /** nothing to do before the markets change next month */
    boolean             idle;
    /** the owner gives up as soon as the ship is in a port */
    boolean             quits;
    static final int    FOOD = 0, COMFORT = 1, LUXURY = 2;
    /** kind of cargo: food, comforts, or LUXURY + the number of the place that makes it */
    int                 good;
    /** while loading: money that can still be spent on cargo */
    double              cashLeft;
    /** what the cargo cost */
    double              paid;
    /** months in which nobody wanted the whole cargo */
    int                 waiting;

    Trader(Business business, PeopleEconomy home) {
        this.business = business;
        this.home     = home;
        at            = to = home;
    }

    /** what it wants to buy where it is going, 0 if it has cargo or has arrived */
    long                wants;
    int                 wantsGood;

    /** units it can load */
    double capacity() {
        return home.p.cargoPerCrew * Math.min(business.labour(), business.buildings);
    }

    double cargo() {
        return business.account.goods() / (double) Ledger.UNIT;
    }

    /** money it needs to fill the ship with food and to pay the crew until it is sold */
    double workingCapital() {
        return home.p.cargoPerCrew * home.p.shipCrew * home.foodPrice + wages();
    }

    /** for this month and the longest trip to a seller and a buyer */
    private double wages() {
        return (1 + 2 * home.world.reach(at) / (double) World.DAYS) * business.wage * business.labour();
    }

    /** money for cargo, the crew and the bank must still be paid on the way */
    double cash() {
        return Math.max(0, business.account.money() / (double) Ledger.UNIT - wages() - home.finance.reserved(business));
    }
}
