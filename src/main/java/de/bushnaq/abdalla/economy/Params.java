package de.bushnaq.abdalla.economy;

/**
 * Calibration, table 1 of Lengnick (2013). Symbols of the paper are in brackets.
 */
public final class Params {
    public static final int DAYS_PER_MONTH = 21;

    /** [alpha] below 1, so the rich save a larger share */
    public double consumptionExponent   = 0.9;
    public int    firms                 = 100;
    public int    households            = 1000;
    /** [phi] hire if the stock is below this share of last month's demand */
    public double inventoryLow          = 0.25;
    /** [phi] fire if the stock is above this share of last month's demand */
    public double inventoryHigh         = 1.0;
    /** [beta] firms an unemployed household visits per month */
    public int    jobSearches           = 5;
    /** [pi] chance that a satisfied employee looks for a better job */
    public double jobSearchWhenSatisfied = 0.1;
    /** starting money per household. Not in the paper, any value only scales prices */
    public double moneyPerHousehold     = 100;
    /** starting prices and wages compared to a balanced start, to test how the economy finds back. Not in the paper */
    public double startPriceFactor      = 1;
    /** [vartheta] largest price change per month */
    public double priceChangeMax        = 0.02;
    /** [theta] chance that a firm really changes its price */
    public double priceChangeChance     = 0.75;
    /** [xi] a shop has to be this much cheaper to switch to it */
    public double priceAdvantage        = 0.01;
    /** [varphi] lowest and highest price relative to labour cost per unit */
    public double priceFloor            = 1.025;
    public double priceCeiling          = 1.15;
    /** [lambda] goods one worker produces per day */
    public double productivity          = 3;
    /** [chi] share of the wage bill a firm keeps for bad times */
    public double reserve               = 0.1;
    /** monthly cut of the reservation wage while unemployed */
    public double reservationWageCut    = 0.1;
    /** [psi] chance per month to look for a cheaper, or a better stocked, shop */
    public double shopSearchPrice       = 0.25;
    public double shopSearchStock       = 0.25;
    /** [n] shops a household knows */
    public int    shops                 = 7;
    /** [delta] largest wage change per month */
    public double wageChangeMax         = 0.019;
    /** [gamma] months without an unfilled job before a firm lowers its wage */
    public int    wageCutAfter          = 24;
}
