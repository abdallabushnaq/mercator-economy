# mercator-economy

A simulated economy in plain Java, without graphics. JUnit is only needed for the tests. People work, eat, trade, get rich or go hungry, and
nobody controls the prices. It is meant as a base for games, first for [mercator](https://github.com/abdallabushnaq/mercator).

**This is an experiment, not a finished library.** The model still changes, and there is no stable interface for games yet.

- [CORNERSTONES.md](CORNERSTONES.md): why every rule exists, and which ones we removed again
- [FINDINGS.md](FINDINGS.md): what we learned, what does not work, and what is still weak
- [NEXT-STEPS.md](NEXT-STEPS.md): what we could do next, with designs

## What it can do

A world has six places, at first with 1000 people each. Only ships connect them, and a journey takes days. A world grows to about 15,000 people.

- **People** live in families, work, marry, have children, grow old and die. A family has a child if it wants one and can afford the food.
- **Food comes first.** Who misses it for more than a month can starve. The state pays food aid from taxes.
- **Farms and workshops** set their own prices and wages. If a harvest is poor, food gets expensive at once.
- **Owners** are families who save, then buy or build a business. They can sell shares, and they can go bankrupt.
- **Banks** create money by lending, at most 10 times their own funds, and never too much to one business.
- **Traders** live on luxuries that other places cannot make, and bring food in a famine. Who earns too little gives up the ship.

No money and no goods appear or vanish: a ledger checks every transfer and is audited every month. The same seed always gives the same history.

## How stable is it?

Averages per world over 300 years, without the first 20:

| | Normal world, some bad harvests | Hard world |
|---|---|---|
| Worlds | 20 | 20 |
| Unemployment | 6.6% | 6.2% |
| People who starved | 0 | 2 |
| Worlds where more than 10 people starved | 0 | 1 |
| Share of all wealth owned by the richest 1% | 19% | 19% |

In the normal world half of the places lose half a harvest in the middle year. In the hard world farms always produce 30% less, and in the
middle year about half of all businesses close at once.

## Try it

You need Java 21 and Maven.

    mvn compile
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain debug 1 200
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain follow 1 20
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain world 1 100
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain famines 4 80 "fields that stay"
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain compare 6 40 "food aid" mild
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain 6 100

| Command | Shows |
|---|---|
| `debug` seed years | one place with alarms, and a report with charts in `reports/` |
| `follow` seed years | one business month by month, and why it hires or dismisses |
| `world` seed years | a whole world with its trade |
| `famines` worlds years rule | every famine in hard worlds without this rule, and what its place looked like before. Leave the rule out to see the worlds with all rules |
| `speed` places from years people threads | how long a month takes in a world of this size, measured after the first "from" years. People are per place at the start, threads never change the history |
| `region` places seed harvest | a whole neighbourhood keeps only this percentage of its harvest: who starves, and how much food arrives |
| `compare` worlds years rule | the same worlds with and without a rule, and which differences are more than chance |
| `measure` file worlds years mild/hard | writes the results of these worlds to a file |
| `versions` before after | compares two such files, to check a new version of the program that uses chance differently |
| worlds years | stress tests for a single place: wrong prices, disasters, no loans and more |

All tests, which take several minutes:

    mvn test

## Known weaknesses

- **Falling wages:** if wages may fall fast, prices and wages collapse and thousands starve. Wages therefore fall slowly.
- **Speed:** a world that starts with a million people needs about 0.3 seconds per month in year 30, on 16 threads. 1000 years would take about
  an hour, but nobody has run them yet.
- There are only food, comforts and luxuries. Nations, war and the player do not exist yet.

More in [FINDINGS.md](FINDINGS.md).

## What comes next

Machines, illness and medicine, nations and war, the player, and a library that a game can use. The list with designs is in
[NEXT-STEPS.md](NEXT-STEPS.md), nothing is decided yet.

## The first model

The package `economy` contains an earlier and simpler model with one good, written from the text of M. Lengnick,
[Agent-based macroeconomics: A baseline model](https://doi.org/10.1016/j.jebo.2012.12.021), Journal of Economic Behavior & Organization 86
(2013). It never recovers if prices and wages start twice too high. Differences from the paper: everybody has a job at the start, a job offer
is withdrawn once the stock has recovered, and households pick a new shop at random and not by size.

    java -cp target/classes de.bushnaq.abdalla.economy.Main 20 100

## License

See [LICENSE](LICENSE).
