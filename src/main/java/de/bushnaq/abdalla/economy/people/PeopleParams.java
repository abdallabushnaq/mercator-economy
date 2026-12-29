package de.bushnaq.abdalla.economy.people;

/** All numbers of the model. One tick is one month, one unit of food feeds one adult for one month. */
public final class PeopleParams {
    /** slower, but shows in which step money or goods got lost */
    public boolean auditEveryStep     = false;

    /** true: ships only plan trips with goods they are willing to load, false: many find nothing cheap enough in the store and sail empty */
    public boolean onlyWithCargo      = false;
    /** true: traders know how much others who are already on their way want to buy, false: many empty ships sail to the same goods */
    public boolean knowBuyers         = false;
    /** ships in different ports decide at the same time and only hear the next day what the others did; faster with many threads */
    public boolean shipsAtOnce        = false;
    /** on how many days of the month places are paid and go shopping; with fewer days more places can be calculated at the same time */
    public int     payDays            = 30;
    /** threads for one world, the results are always the same; 1 is best for many worlds at once */
    public int     threads            = 1;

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
    public double affordableFoodShare = 0.4;
    /** true: the share above is only the start, parents compare themselves with other families */
    public boolean adaptingParents    = true;
    /** a child may cost a family this much more than what is usual for families with children */
    public double toleratedFoodShare  = 1.3;
    /** nobody has a child if food would cost more than this share of the income */
    public double highestFoodShare    = 0.5;
    /** years in which people get used to a new standard of living */
    public double yearsToAdapt        = 20;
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

    /** families buy food at their regular farm, unless it is sold out or too expensive */
    public boolean regularFarms       = true;
    /** nobody leaves the regular farm if another one is cheaper by less than this */
    public double switchGain          = 0.1;
    /** beyond that the chance to leave grows with the difference, and at this one everybody leaves */
    public double switchSurely        = 0.3;
    /** true: families like variety and split their money for comforts between the workshops they visit */
    public boolean variety            = true;
    /** a family visits this many random workshops every month */
    public int    workshopVisits      = 3;
    /** how strongly they prefer the cheaper ones, 0 is not at all */
    public double priceSense          = 5;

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
    /** true: in a year with a bad harvest farms do not sell below what food really costs them */
    public boolean harvestInPrice     = true;

    // factories and banks
    /** false: the businesses of the start exist forever and there are no banks */
    public boolean factories             = true;
    /** share of people who want to own a business, they save more */
    public double  enterprisingShare     = 0.2;
    public double  enterprisingSpendRate = 0.03;
    /** monthly chance that an enterprising family with savings looks for a business */
    public double  investChance          = 0.1;
    /** comforts needed to build one job */
    public double  buildingCost          = 12;
    /** jobs that can be built in a month, for small and as part of large orders */
    public double  slowestBuilding       = 0.5;
    public double  buildingPace          = 0.1;
    /** true: the fields of a farm that closes stay and can be bought, false: they disappear */
    public boolean fieldsStay            = true;
    /** price of fields without a farmer, compared to new ones */
    public double  fieldPrice            = 0.25;
    /** part of the buildings that wears out each month */
    public double  wear                  = 0.005;
    /** workers one owner can manage well, and how much output per worker falls beyond that */
    public double  manageable            = 40;
    public double  mismanagement         = 0.15;
    public double  smallestStart         = 5;
    public double  largestStart          = 30;
    /** yearly profit that an investment must bring on top of the interest */
    public double  riskPremium           = 0.05;
    public int     banks                 = 3;
    public double  bankFunds             = 100;
    /** own funds a bank needs for every loan */
    public double  bankFundsShare        = 0.1;
    /** a bank lends one business at most this share of its own funds */
    public double  largestLoan           = 0.5;
    /** true: several banks can give a loan together that is too large for one of them */
    public boolean sharedLoans           = true;
    /** yearly interest if banks have plenty of money to lend, and what is added when they reach their limit */
    public double  lowestInterest        = 0.03;
    public double  scarcityInterest      = 0.09;
    /** part of the interest that banks pay on to people with savings */
    public double  saversShare           = 0.6;
    /** share of all money that banks must hold as money not created by loans */
    public double  reserves              = 0.05;
    /** a workshop is only built if existing ones use this share of their jobs */
    public double  busyShare             = 0.85;
    /** jobs an enterprising family wants to save for, richer families spend like everybody else */
    public double  savingGoal            = 15;
    public int     loanMonths            = 120;
    /** banks lend only this share of what a business is worth */
    public double  maxLoanShare          = 0.7;

    // shares
    /** true: businesses can sell shares */
    public boolean shares                = true;
    /** workers a business needs before strangers buy its shares */
    public double  publicFrom            = 10;
    /** an owner with most of the wealth in one business sells this part of it every month, but keeps the smallest stake */
    public double  spreadRisk            = 0.02;
    public double  smallestStake         = 0.34;
    /** share of the money above the reserve that a family puts into shares each month */
    public double  shareSaving           = 0.05;

    // places and traders, only used by World
    public int     places                = 6;
    public boolean trade                 = true;
    /** how much better or worse than average the soil of a place can be, forever */
    public double  soilSpread            = 0.2;
    /** typical difference of a harvest from the average, every place has its own every year */
    public double  harvestSpread         = 0.15;
    public double  worstHarvest          = 0.4;
    public double  bestHarvest           = 1.4;
    /** days to the farthest place; ships move every day, everything else happens once a month */
    public int     longestTravel         = 10;
    /** true: every place has its own day of the month for wages and shopping, false: all on the first */
    public boolean ownDays               = true;
    /** traders and customers only know this many of the nearest places, and those that know them */
    public int     neighbours            = 5;
    /** true: every place makes one luxury that no other place can make */
    public boolean luxuries              = true;
    /** number of different luxuries and the one made here, set by World; 0 if there are none */
    public int     luxuryKinds           = 0;
    public int     ownLuxury             = 0;
    /** a family that spends this much per person and month beyond food spends half of it on luxuries, richer ones more */
    public double  luxuryTaste           = 0.3;
    /** months for which people keep money for a luxury they cannot get */
    public int     luxuryPatience        = 6;
    public double  luxuryPriceStep       = 0.05;
    /** the price rises if more than this share of the money for a luxury could not be spent, and falls otherwise */
    public double  luxuryUnmet           = 0.2;
    /** workshops that make luxuries at the start */
    public int     luxuryWorkshops       = 6;
    /** true: ships buy from many suppliers, false: they empty the cheapest one */
    public boolean manySuppliers         = true;
    /** one ship, one crew */
    public double  shipCrew              = 5;
    public double  cargoPerCrew          = 100;
    /** months a new trader tries, and the monthly chance to give up after that if there is no profit */
    public int     patience              = 24;
    public double  giveUpChance          = 0.1;
    /** local farms and workshops resell what they buy from traders for this much more */
    public double  resellMargin          = 0.1;
    /** a farm or workshop with empty stores pays traders this much more than usual, and passes it on to its customers */
    public double  urgency               = 0;
    /** how much more expensive traders expect food to get when stores run empty after a failed harvest */
    public double  foresight             = 1;
    /** months a trader waits for a price that covers the cost of the cargo */
    public int     traderPatience        = 3;
    /** a trip must earn at least this share of the wages of the crew */
    public double  worthwhileTrip        = 0.5;

    // state
    public boolean foodAid            = true;
    public double  maxTax             = 0.4;
    /** the state wants to have money for this many months of food aid */
    public double  treasuryMonths     = 12;

    // start
    public int    startPeople         = 1000;
    /** true: the first people have parents, brothers and sisters among each other */
    public boolean startFamilies      = true;
    public double moneyPerPerson      = 5;
    public double startPriceFactor    = 1;
    public double startWageFactor     = 1;
}
