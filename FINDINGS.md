# Findings

What we learned while looking for a stable and realistic economy for mercator. State: December 2026.

## 1. What we want

- Several goods. Food comes first and must be cheap. Rich people spend on other things, so money keeps moving.
- People can starve, but the economy must make that very rare.
- No stabilizers that do not exist in real life. Banks, risk, rich and poor.
- **The economy must be alive.** If nobody can starve, stability is easy: do nothing. So we count what moves, not only who survives.
- Later: a player who follows the same rules, for example buys a weapons factory and sells to both sides of a war.

## 2. Existing simulations

We found no ready-made simulation that meets the list.

| Model | What we saw | Problem for us |
|---|---|---|
| Lengnick baseline (rebuilt, package `economy`) | about 99.75% employment | one good, nobody starves, never recovers from start prices that are too high |
| Jamel (run) | 8 of 12 economies survived | one good, 12 to 18% unemployment, 4 runs crashed |
| BeforeIT.jl (run) | steady output for 200 years | banks bankrupt after about 20 years, government debt grows without end |
| K+S, Dosi et al. (paper only) | luxury goods, machines, 10 banks | depends on benefits and bailouts; the paper reports up to 54.9% unemployment; our rebuild attempt collapsed |
| Stuart, closed economy, CoMSES (run) | 20 of 20 survived 250 years, has births and starvation | collapses without built-in growth, one firm per industry, no banks or owners |
| ModEco, CoMSES (author's report) | births and starvation | the author found only a "knife edge" balance with controlled prices and widespread poverty |

Research models mostly answer narrower questions, for example what a bank rule does to unemployment. Few need to survive for centuries.

A bug in Stuart's model: missing food for one month marks a person for life. With that fixed, it survives start prices 4 times too high.

## 3. What made our economy collapse, and what fixed it

| What went wrong | Why | Fix, as in real life |
|---|---|---|
| Everybody starved while having a job | farms paid slightly less than workshops, so nobody went farming | hungry people take any farm work |
| Food price rose forever | profitable farms did not grow, so nobody undercut them | good profits attract more production |
| Prices or wages exploded | they rose fast and fell slowly | change both at similar speed; only customers who leave empty-handed count as shortage |
| Credit bubbles, loans up to 13 times the original money | banks kept all interest and needed no reserves | reserves, interest for savers, loans get expensive when scarce |
| Workshops far above cost with empty jobs | a builder ordered a year of material in one month, which looked like a shortage | building takes time |
| No new farms although they earned 50% a year | only full-size farms could be founded | start small and grow |
| Few families owned everything | one family could run any number of businesses | every further business takes attention |
| Everybody died out when food got expensive | parents used a fixed number to decide what they can afford | parents compare themselves with other families |
| Few workshops took all customers | families were loyal to one single workshop | several regular workshops, and customers leave if prices are too high |
| A quarter of a unit of money vanished | a bank was inherited by the family that had just died out | fixed; found only because all money is counted every month |

Things that sounded right but made it worse: notice periods for workers, fast price rises whenever stock is low, fast wage rises.

## 4. Rich and poor

- In Stuart's model everybody ends up equally rich (Gini about 0.1), because people spend a third of their spare money every month and can own nothing.
- Better chances alone did not change that. Spending less alone caused unemployment and starvation, because the savings lie idle.
- Wealth needs something to buy. With factories that can be bought, built and lost, the richest 1% own about 24%.
  In real countries it is typically 20 to 35%.
- With regular workshops this rose to 34%. The rich do not own more businesses, but good workshops with loyal customers
  grow to more than 30 workers, and each belongs to one family. Prices of comforts still fell, so it is not a monopoly.
- Curiosity about new workshops did not help: even if 30% of the families tried a new one every month, it stayed at 36%.
- We do not tax factories. That would force owners to sell, and governments avoid it.
- **Corrected:** we first wrote that factories and banks lower unemployment. That is no longer true: without them it is 2.4%, with them 5.8%.

### Loyal customers

Loyalty means that it takes more to make a customer leave, not that customers always stay. Each month a family looks at two
other sellers. It never leaves for less than 10% cheaper, always for 30% cheaper, and in between the chance grows. If the regular
seller is sold out, it leaves at once.

| 6 to 8 economies, 200 years | Unemployment | New jobs per person and year | Richest 1% own |
|---|---|---|---|
| No loyalty to farms | 9.2% | 0.71 | 25% |
| Loyal to one farm | 6.4% | 0.48 | 26% |
| Also loyal to one workshop | 9.1% | 0.34 | 62% |
| Also loyal to three workshops | 5.6% | 0.33 | 34% |

Food did not get more expensive: a monthly wage buys 4.15 months of food, 4.14 without loyalty.

## 5. Let the economy find its own values

Searching for the perfect number is the wrong goal. Real governments do not know it either, they watch and react. Already working like this:

- **Food aid tax:** follows how much help is needed.
- **Interest:** rises when banks reach their limit.
- **Wealth tax:** rises if the richest 1% own more than 30%, falls below 22%. The money goes to everybody in equal parts.
- **Children:** what parents accept to pay for food moves over 20 years towards 1.3 times what families with children really pay.
  This needs one fixed limit, half of the income. Without it the value drifts: strict parents die out, tolerant ones end at any limit we set.
- **Revolt:** if more than 1% starve in a year, the tax jumps by 3 points. No revolt happened in the runs with government that we counted them in.

In the worst setup of an earlier version (any number of businesses per family, and more children), 8 economies over 250 years:

| | Richest 1% own | Starved per economy | |
|---|---|---|---|
| with reacting government | 34% | 0 | all survived |
| without | 58% | 381 | at least one died out |

Limit: only cash is taxed. Who owns factories but little cash pays little.

Normal: 100 economies x 500 years, all survive. 11 people starved in 50,000 simulated years. 5.3% unemployment on average,
but 26% in the worst year (21.5% before loyal customers and adapting parents). The richest 1% own 35%.

Stress tests, 16 economies x 150 years each, all 288 survived:

| Test | Starved on average |
|---|---|
| Start prices 4 times too high | 221, all in the first 50 years |
| Start prices 4 times too low | under 1 |
| Farms produce 30% less, forever | under 1 (before: all died out) |
| Land gets crowded 40% faster | under 1 (before: some died out) |
| Half of all jobs and stocks lost | under 1 |
| Half of all businesses closed | under 1, but up to 47% unemployment in the worst year |
| No loans for a year | under 1 |
| Half a harvest for a year | 13, about 0.5% of the people |
| No food aid | 948 |

**It is alive** (same tests):

- 1.9 purchases per person and month, 1.0 if families do not split their money between several workshops.
- All money changes hands for goods about once a year.
- 0.33 new jobs per person and year. This was 0.7 before customers were loyal: people now keep their jobs twice as long.
- Bank customers lost money about 1.4 times in 100 years, mostly in the first 50.

72 settings, each 30% lower and 40% higher (4 economies x 150 years each): 142 of 144 changes survive. The two others:

- Parents accept less than what children cost today. Families then have too few children and the population slowly dies out.
- Nonsense input: jobless people who ask for more pay every month.

## 7. How to find problems

    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain debug 1 200 "half harvest, 1 year"
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain follow 1 20 3 2

- `debug` prints every alarm with what happened in the year before, and writes a page with charts to `reports/`.
  Alarms: hunger, starvation, unemployment, food price, wealth, bank failure, few businesses, shrinking population, standstill.
- `follow` shows one business month by month (here: seed 1, business 20, from year 3, for 2 years) and why it hires or dismisses.
- An error names the seed, month, step and the last events. The same seed always gives the same history, so it can be repeated.
- `PeopleParams.auditEveryStep` shows in which step money or goods got lost.

Lessons about debugging:

- Count all money and goods every month. The program stops at the first missing coin.
- Averages hide problems. The first use of the alarms showed a hungry month that our tables had left out.
- Test long and with many seeds. The lost money only showed up in runs of up to 500 years and with changed settings.
- Change one thing, then run all tests. Many "obvious" improvements broke something else.

## 8. Known weaknesses

1. **Hunger around year 8 to 10**, in all 16 economies we checked, for one or two months. The first building boom draws workers away from farms.
   It comes from the artificial start and was not seen again up to year 100.
2. **Few competitors in hard times.** If farms produce 30% less, only about 30 businesses are left and there is a little hunger again.
3. **One fixed limit for parents**, see section 5. More people now live close to it, so a failed harvest hurts more.
4. **Nobody saves for old age**, so old people depend on food aid.
5. **Only cash is taxed** by the wealth tax.

## 9. Next steps

1. Shares, so that a big workshop can belong to many families.
2. Real luxuries and machines.
3. Several planets with traders, then nations, weapons and war.
4. The player.
