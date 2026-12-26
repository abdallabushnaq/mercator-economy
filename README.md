# mercator-economy

A closed economy simulation in plain Java, without graphics. It is meant to become the economy of
[mercator](https://github.com/kunterbunt2/mercator), but only once it is stable.

## People and food (package `people`)

The current model. About 1000 people live in families, work, eat, marry, have children and die. 12 farms sell food,
30 workshops sell comforts, and each business belongs to a family. The amount of money is constant and nobody gets more productive.

- Food comes first; only money that is not needed for food is spent on comforts.
- A family has a child if it wants one, is well fed, has savings and can afford the food. This keeps the population stable.
- Missed food makes people weak. After more than a month without food they can starve, but they recover if they eat again.
- Hungry people take any work on a farm, and farm workers get their food first.
- Prices follow stock and customers who left empty-handed. Profitable businesses grow, which pushes prices down again.
- Who cannot pay for food is helped by relatives, then by the state. The state only spends taxes, it cannot borrow or create money.

Run all stress tests (economies, years) or follow a single economy (seed, years):

    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain 24 200
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain trace 1 200

Results:

- 100 economies x 500 years: all survive, nobody starves, 1000 to 1788 people, 10.5% unemployment.
- Start prices 4 times too high or low, or half of all jobs and stocks lost: 24 of 24 recover.
- Half a harvest for a year: 24 of 24 recover, 2 deaths on average, 7 at worst.
- 35 parameters, each 30% lower and 40% higher, 6 economies x 150 years: 67 of 70 changes are harmless. The others:
  - Farms produce 30% less: food costs too much to raise children, and 5 of 6 populations slowly die out.
  - Retirement at 45 instead of 65: all survive, but 138 people starve on average.
  - Jobless people ask for *more* pay every month: all collapse, but that is nonsense input.

Known weaknesses:

- Unemployment is too high.
- Without food aid the economy survives, but old people starve: nobody saves for old age.
- Businesses change owners, but cannot be bought, built or closed. There are no banks.

Lesson: prices or wages that rise fast but fall slowly ruin the economy, and so do farms that do not compete.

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

## Next steps

1. Factories people can buy, build and lose, together with bank loans.
2. Luxuries and machines.
3. Government beyond food aid, growing population, mild inflation.
4. Several planets with traders, nations and war.
5. The player.
