package de.bushnaq.abdalla.economy.people;

import java.util.ArrayList;
import java.util.List;

final class Person {
    boolean            alive    = true;
    final List<Person> children = new ArrayList<>();
    Business           employer;
    Family             family;
    /** months of food missed and not yet recovered from */
    double             hunger;
    final double       skill;
    int                months;
    final List<Person> parents  = new ArrayList<>();
    /** lowest wage for average skill this person accepts */
    double             wantedWage;
    final int          wantedChildren;
    final boolean      woman;

    Person(boolean woman, int months, double skill, int wantedChildren) {
        this.woman          = woman;
        this.months         = months;
        this.skill          = skill;
        this.wantedChildren = wantedChildren;
    }

    int age() {
        return months / 12;
    }
}
