package de.bushnaq.abdalla.economy;

import java.util.ArrayList;
import java.util.List;

/**
 * The only place where money and goods can move. Both are whole numbers (micro units), so nothing is lost by rounding.
 * After the start money is only created by loans and disappears when they are paid back or written off; goods only by producing and only disappear by consuming or destroying them.
 */
public final class Ledger {
    /** one unit of money or goods */
    public static final long          UNIT     = 1_000_000L;
    private final       List<Account> accounts = new ArrayList<>();
    private             long          credit;
    private volatile    long          goodsExpected;
    private volatile    long          moneyExpected;

    private static final java.util.concurrent.atomic.AtomicLongFieldUpdater<Ledger> GOODS = java.util.concurrent.atomic.AtomicLongFieldUpdater.newUpdater(Ledger.class, "goodsExpected");
    private static final java.util.concurrent.atomic.AtomicLongFieldUpdater<Ledger> MONEY = java.util.concurrent.atomic.AtomicLongFieldUpdater.newUpdater(Ledger.class, "moneyExpected");

    /** ships of the same home can trade in several places at the same time */
    private void expectGoods(long change) {
        GOODS.addAndGet(this, change);
    }

    private void expectMoney(long change) {
        MONEY.addAndGet(this, change);
    }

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

    /** only an empty account can be closed, so nothing vanishes with it */
    public void close(Account a) {
        if (!(a.money == 0 && a.goods == 0))
            throw new IllegalStateException(a.owner + " still owns something");
        a.closed = true;
    }

    /** goods leave the economy, because they are used up or destroyed */
    public void consume(Account from, long goods) {
        if (!(goods >= 0 && from.goods >= goods))
            throw new IllegalStateException(from.owner + " cannot consume " + goods);
        from.goods -= goods;
        expectGoods(-goods);
    }

    /** a bank creates money by lending it */
    public void lend(Account to, long money) {
        if (!(money >= 0 && !to.closed))
            throw new IllegalStateException(to.owner + " cannot borrow " + money);
        to.money += money;
        moneyExpected += money;
        credit += money;
    }

    /** paying back a loan removes the money again */
    public void repay(Account from, long money) {
        if (!(money >= 0 && from.money >= money && credit >= money))
            throw new IllegalStateException(from.owner + " cannot repay " + money);
        from.money -= money;
        moneyExpected -= money;
        credit -= money;
    }

    /** somebody else than the debtor loses money for a loan that is never paid back */
    public void writeOff(Account loser, long money) {
        repay(loser, money);
    }

    /** all loans that are not paid back yet */
    public long credit() {
        return credit;
    }

    public long money() {
        return moneyExpected;
    }

    /** opens an account, this is the only way to bring money into the economy */
    public Account open(String owner, long money, long goods) {
        if (!(money >= 0 && goods >= 0))
            throw new IllegalStateException(owner + " cannot start with a negative balance");
        Account a = new Account(owner);
        a.money = money;
        a.goods = goods;
        moneyExpected += money;
        goodsExpected += goods;
        accounts.add(a);
        return a;
    }

    public void pay(Account from, Account to, long money) {
        if (!(money >= 0 && from.money >= money))
            throw new IllegalStateException(from.owner + " cannot pay " + money);
        if (!(!to.closed))
            throw new IllegalStateException(to.owner + " is closed");
        from.money -= money;
        to.money += money;
    }

    /** goods leave for a buyer in another place, whose money comes here; both ledgers stay complete */
    public void export(Account seller, Ledger other, Account buyer, long goods, long money) {
        if (!(goods >= 0 && seller.goods >= goods))
            throw new IllegalStateException(seller.owner + " cannot deliver " + goods);
        if (!(money >= 0 && buyer.money >= money))
            throw new IllegalStateException(buyer.owner + " cannot pay " + money);
        if (!(!seller.closed && !buyer.closed))
            throw new IllegalStateException("trade with a closed account");
        seller.goods -= goods;
        expectGoods(-goods);
        buyer.goods += goods;
        other.expectGoods(goods);
        buyer.money -= money;
        other.expectMoney(-money);
        seller.money += money;
        expectMoney(money);
    }

    public void produce(Account to, long goods) {
        if (!(goods >= 0))
            throw new IllegalStateException(to.owner + " cannot produce " + goods);
        to.goods += goods;
        goodsExpected += goods;
    }

    /** goods and money change hands together or not at all */
    public void trade(Account seller, Account buyer, long goods, long money) {
        if (!(goods >= 0 && seller.goods >= goods))
            throw new IllegalStateException(seller.owner + " cannot deliver " + goods);
        pay(buyer, seller, money);
        seller.goods -= goods;
        buyer.goods += goods;
    }
}
