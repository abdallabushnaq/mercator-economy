package de.bushnaq.abdalla.economy.people;

/** All numbers of the model. One tick is one month, one unit of food feeds one adult for one month. */
public final class PeopleParams {
    // people
    public int    adultAge            = 18;
    public int    retirementAge       = 65;
    public int    lastBirthAge        = 42;
    public double childAppetite       = 0.6;
    /** wanted children per couple are 0 to 5 with this average, but a family only has a child it can afford */
    public double wantedChildren      = 2.6;
    /** monthly chance that a couple that wants and can afford a child gets one */
    public double birthChance         = 0.04;
    /** a family can afford a child if food for all, including the child, costs less than this share of its income */
    public double affordableFoodShare = 0.35;
    public double marriageChance      = 0.03;
    /** spread of skills, a skilled worker produces and earns more */
    public double skillSpread         = 0.3;
    /** months of missed food after which people can starve */
    public double hungerLimit         = 1;
    /** monthly risk of death for every missed month beyond the limit */
    public double starvationRisk      = 0.2;

    // families
    /** families want to have food at home for this many extra months */
    public double pantryMonths        = 1;
    /** money for this many months of food is not spent on comforts */
    public double reserveMonths       = 6;
    /** share of the money above the reserve that is spent on comforts each month */
    public double spendRate           = 0.15;

    // firms
    public int    farms               = 12;
    public int    workshops           = 30;
    /** food per average worker and month */
    public double farmOutput          = 10;
    /** workers a farm can employ before its land gets crowded */
    public double landPerFarm         = 14;
    /** how much output per worker falls on crowded land */
    public double crowding            = 0.4;
    public double stockMonthsFood     = 2;
    public double stockMonthsComfort  = 1;
    public double maxPriceStep        = 0.05;
    /** extra price step if all customers had to be sent away, less if only some were */
    public double scarcityPriceStep   = 0.3;
    /** a business grows if another worker earns this many times the wage */
    public double growthMargin        = 1.2;
    /** highest monthly growth beyond what current customers need */
    public double growth              = 0.05;
    public double maxWageStep         = 0.03;
    /** highest monthly wage cut if a business had all the workers it wanted for some time */
    public double maxWageCut          = 0.01;
    public int    monthsBeforeWageCut = 12;
    /** what the unemployed still ask for after every month without a job */
    public double wantedWageDecay     = 0.93;
    /** firms keep money for this many months of wages, the rest goes to the owner */
    public double cashMonths          = 2;

    // state
    public boolean foodAid            = true;
    public double  maxTax             = 0.4;
    /** the state wants to have money for this many months of food aid */
    public double  treasuryMonths     = 12;

    // start
    public int    startPeople         = 1000;
    public double moneyPerPerson      = 5;
    public double startPriceFactor    = 1;
    public double startWageFactor     = 1;
}
