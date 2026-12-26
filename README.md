# mercator-economy

A closed economy simulation in plain Java, without graphics. It is meant to become the economy of
[mercator](https://github.com/kunterbunt2/mercator), but only once it is stable.

Start with [FINDINGS.md](FINDINGS.md): what we learned, how stable the economy is and what is still weak.

## People, factories and banks (package `people`)

The current model. 1000 to 3000 people live in families, work, eat, marry, have children and die. Nobody gets more productive.

- Food comes first; only money that is not needed for food is spent on comforts.
- Missed food makes people weak. After more than a month without food they can starve, but they recover if they eat again.
- A family has a child if it wants one, is well fed, has savings and can afford the food. What counts as affordable follows what other families do.
- Families buy at one regular farm and leave it if others are clearly cheaper. They visit three random workshops a month.
- Hungry people take any work on a farm, and farm workers get their food first.
- Prices follow stock and customers who left empty-handed. Profitable businesses grow, which pushes prices down again.
- Enterprising families save, then buy or build a business with at least 30% own money. Buildings are made of comforts and wear out.
- Businesses can sell shares. Profits are split by shares, and the enterprising family with the most shares runs the business.
- Banks share large loans, and none lends one business more than half of its own funds.
- Banks create money by lending and remove it when loans are paid back. Their own funds and reserves limit them.
- Who cannot pay wages or loans goes bankrupt. The business is auctioned or closed, and banks carry the loss.
- The state pays food aid from taxes, and changes the wealth tax when the richest own too much or too little.

Run it:

    mvn compile
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain 16 150      # all stress tests: economies, years
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain debug 1 200 # one economy with alarms and charts
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain follow 1 20 # one business month by month

## First model (package `economy`)

Written from the text of M. Lengnick, [Agent-based macroeconomics: A baseline model](https://doi.org/10.1016/j.jebo.2012.12.021),
Journal of Economic Behavior & Organization 86 (2013). 1000 households work for 100 firms and buy one good from them.

- Firms adjust wages when jobs stay open, and staff and prices when their stock is too high or too low.
- Prices stay close to labour cost.
- Households look for cheaper shops and better paid jobs, and spend most of what they own.
- Firms pay out their profit to the households, so money keeps circulating.
- The amount of money never changes.

## Debugging

- Every transfer goes through `Ledger`. Each month it proves that no money or goods appeared or vanished.
- The same seed always gives the same history.
- `Main` runs many seeds and writes a report with charts of the worst one to `reports/`.

## Run

    mvn test
    mvn compile
    java -cp target/classes de.bushnaq.abdalla.economy.Main 20 100

The arguments are the number of seeds and the number of years.

## Where this differs from the paper

- Start: everybody has a job, and prices, wages and stocks are close to balance. The paper does not specify this.
- A job offer is withdrawn once the stock of the firm has recovered.
- A household that finds empty shelves picks its replacement shop at random, not by size.

## Known weaknesses

- **Deflation trap:** if prices and wages start at twice the level that fits the amount of money, the economy falls into a
  depression and does not recover within 100 years. Starting too low is harmless.
- Some firms temporarily lose all their workers, up to 18 of 100 in the worst month seen.
- Households are almost equally rich, own no firms directly, never die and are never born.
