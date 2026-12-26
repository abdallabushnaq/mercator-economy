package de.bushnaq.abdalla.economy.people;

/**
 * One month.
 *
 * @param unemployment share of people of working age without a job
 * @param hungry       people who missed food this month
 * @param starved      deaths from hunger this month
 * @param foodPrice    average price paid
 * @param foodShare    share of all spending that went to food
 * @param aided        share of people who needed food aid
 * @param gini         inequality of wealth between families, per adult: money, businesses and banks
 * @param richest      share of the wealth of all families owned by the richest 1%
 * @param money        all money, also what banks created by lending
 * @param wealthTax    yearly tax on great wealth, set by the government
 * @param revolts      since the start
 * @param purchases    how often somebody bought something, an economy where nothing moves is dead and not stable
 * @param spent        money paid for all goods
 * @param hired        people who got a new job
 * @param bankFailures how often the customers of a bank lost money
 */
public record PeopleStats(int people, double unemployment, int hungry, int starved, int births, int deaths, double foodPrice, double wage, double foodShare, double comforts, double aided, double tax,
                          double gini, double richest, int idleBusinesses, int businesses, double loans, double money, int built, int sold, int bankruptcies, int closed, int bankFailures, double wealthTax, int revolts, int purchases, double spent, int hired) {
    /** how often all money changes hands for goods in a year */
    public double velocity() {
        return 12 * spent / money;
    }
}
