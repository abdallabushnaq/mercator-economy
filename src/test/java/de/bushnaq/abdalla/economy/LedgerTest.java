package de.bushnaq.abdalla.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    private final Ledger  ledger = new Ledger();
    private final Account buyer  = ledger.open("buyer", 100, 0);
    private final Account seller = ledger.open("seller", 0, 10);

    @Test
    void auditFindsMoneyAndGoodsFromNowhere() {
        buyer.money++;
        assertThrows(IllegalStateException.class, ledger::audit);
        buyer.money--;
        ledger.audit();
        seller.goods--;
        assertThrows(IllegalStateException.class, ledger::audit);
    }

    @Test
    void nobodyCanSellOrPayMoreThanTheyOwn() {
        assertThrows(IllegalStateException.class, () -> ledger.trade(seller, buyer, 11, 1));
        assertThrows(IllegalStateException.class, () -> ledger.trade(seller, buyer, 1, 101));
        assertEquals(100, buyer.money());
        assertEquals(10, seller.goods());
        ledger.audit();
    }

    @Test
    void tradeMovesBothSides() {
        ledger.trade(seller, buyer, 4, 30);
        assertEquals(70, buyer.money());
        assertEquals(30, seller.money());
        assertEquals(4, buyer.goods());
        assertEquals(6, seller.goods());
        ledger.audit();
    }

    @Test
    void loansCreateMoneyAndRepayingRemovesIt() {
        Ledger  ledger = new Ledger();
        Account a      = ledger.open("a", 10, 0);
        ledger.lend(a, 5);
        ledger.audit();
        assertEquals(15, ledger.money());
        ledger.repay(a, 5);
        ledger.audit();
        assertEquals(10, ledger.money());
        assertEquals(0, ledger.credit());
        assertThrows(IllegalStateException.class, () -> ledger.repay(a, 1));
    }
}
