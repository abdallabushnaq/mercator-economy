package de.bushnaq.abdalla.economy;

/**
 * What the economy looked like at the end of a month.
 *
 * @param employment     share of households with a job
 * @param consumption    goods per household
 * @param unmet          share of planned purchases that shops could not deliver or households not afford
 * @param price          average price paid per unit
 * @param realWage       goods an average wage buys
 * @param householdMoney share of all money held by households, after wages and profits
 * @param gini           inequality of household money, 0 is equal
 * @param poorest        consumption of the poorest 5% relative to the average
 * @param emptyFirms     firms without workers
 * @param largestFirm    share of all households working for the largest firm
 */
public record MonthStats(int month, double employment, double consumption, double unmet, double price, double realWage, double householdMoney, double gini, double poorest, int emptyFirms,
                         double largestFirm) {
}
