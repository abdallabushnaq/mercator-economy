package de.bushnaq.abdalla.economy;

import java.util.ArrayList;
import java.util.List;

/**
 * The only place where money and goods can move. Both are whole numbers (micro units), so nothing is lost by rounding.
 * Money can never be created after the start; goods only by producing and only disappear by consuming or destroying them.
 */
public final class Ledger {
    /** one unit of money or goods */
    public static final long          UNIT     = 1_000_000L;
    private final       List<Account> accounts = new ArrayList<>();
    private             long          goodsExpected;
    private             long          moneyExpected;

    /** @throws IllegalStateException if any money or goods appeared or vanished */
    public void audit() {
        long money = 0;
        long goods = 0;
        accounts.removeIf(a -> a.closed);
        for (Account a : accounts) {
            if (a.money < 0 || a.goods < 0)
                throw new IllegalStateException(a.owner + " has a negative balance");
            money += a.money;
            goods += a.goods;
        }
        if (money != moneyExpected)
            throw new IllegalStateException("money: expected " + moneyExpected + " but found " + money);
        if (goods != goodsExpected)
            throw new IllegalStateException("goods: expected " + goodsExpected + " but found " + goods);
    }

    private static void check(boolean ok, String message) {
        if (!ok)
            throw new IllegalStateException(message);
    }

    /** only an empty account can be closed, so nothing vanishes with it */
    public void close(Account a) {
        check(a.money == 0 && a.goods == 0, a.owner + " still owns something");
        a.closed = true;
    }

    /** goods leave the economy, because they are used up or destroyed */
    public void consume(Account from, long goods) {
        check(goods >= 0 && from.goods >= goods, from.owner + " cannot consume " + goods);
        from.goods -= goods;
        goodsExpected -= goods;
    }

    public long money() {
        return moneyExpected;
    }

    /** opens an account, this is the only way to bring money into the economy */
    public Account open(String owner, long money, long goods) {
        check(money >= 0 && goods >= 0, owner + " cannot start with a negative balance");
        Account a = new Account(owner);
        a.money = money;
        a.goods = goods;
        moneyExpected += money;
        goodsExpected += goods;
        accounts.add(a);
        return a;
    }

    public void pay(Account from, Account to, long money) {
        check(money >= 0 && from.money >= money, from.owner + " cannot pay " + money);
        from.money -= money;
        to.money += money;
    }

    public void produce(Account to, long goods) {
        check(goods >= 0, to.owner + " cannot produce " + goods);
        to.goods += goods;
        goodsExpected += goods;
    }

    /** goods and money change hands together or not at all */
    public void trade(Account seller, Account buyer, long goods, long money) {
        check(goods >= 0 && seller.goods >= goods, seller.owner + " cannot deliver " + goods);
        pay(buyer, seller, money);
        seller.goods -= goods;
        buyer.goods += goods;
    }
}
