package de.bushnaq.abdalla.economy.people;

/**
 * Does not know the right tax. Once a year it looks at the result and reacts: more tax on great wealth if the richest own too
 * much, less if they do not, and a sudden change if people starve and revolt.
 */
final class Government {
    private final PeopleParams p;
    private double             richest;
    private int                revolts;
    private int                starved;
    /** yearly tax on the part of the wealth that is far above average */
    private double             wealthTax;

    Government(PeopleParams params) {
        p = params;
    }

    /** @param richestNow share of all wealth owned by the richest 1% */
    void watch(int month, int people, double richestNow, int starvedNow) {
        richest += richestNow / 12;
        starved += starvedNow;
        if (month % 12 != 11)
            return;
        if (starved > p.revoltShare * people) {
            revolts++;
            wealthTax += p.revoltTaxStep;
        } else if (richest > p.tooRich)
            wealthTax += p.wealthTaxStep;
        else if (richest < p.richEnough)
            wealthTax -= p.wealthTaxStep / 2;
        wealthTax = Math.clamp(wealthTax, 0, p.maxWealthTax);
        richest   = 0;
        starved   = 0;
    }

    int revolts() {
        return revolts;
    }

    double wealthTax() {
        return wealthTax;
    }
}
