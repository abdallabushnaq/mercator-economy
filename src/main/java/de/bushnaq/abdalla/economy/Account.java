package de.bushnaq.abdalla.economy;

/**
 * Money and goods owned by one agent. Only the {@link Ledger} can change them.
 */
public final class Account {
    boolean      closed;
    long         goods;
    long         money;
    final String owner;

    Account(String owner) {
        this.owner = owner;
    }

    public long goods() {
        return goods;
    }

    public long money() {
        return money;
    }
}
