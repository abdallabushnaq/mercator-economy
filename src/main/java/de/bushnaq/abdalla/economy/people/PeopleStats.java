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
 * @param gini         inequality of money between families, per adult
 * @param richest      share of the money of all families owned by the richest 1%
 */
public record PeopleStats(int people, double unemployment, int hungry, int starved, int births, int deaths, double foodPrice, double wage, double foodShare, double comforts, double aided, double tax,
                          double gini, double richest, int idleBusinesses) {
}
