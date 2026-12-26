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
| A quarter of a unit of money vanished | a bank was inherited by the family that had just died out | fixed; found only because all money is counted every month |

Things that sounded right but made it worse: notice periods for workers, fast price rises whenever stock is low, fast wage rises.

## 4. Rich and poor

- In Stuart's model everybody ends up equally rich (Gini about 0.1), because people spend a third of their spare money every month and can own nothing.
- Better chances alone did not change that. Spending less alone caused unemployment and starvation, because the savings lie idle.
- Wealth needs something to buy. With factories that can be bought, built and lost, the richest 1% own about 24%.
  In real countries it is typically 20 to 35%.
- Factories and banks also lowered unemployment, from 11.3% to 8.1%.

## 5. Let the economy find its own values

Searching for the perfect number is the wrong goal. Real governments do not know it either, they watch and react. Already working like this:

- **Food aid tax:** follows how much help is needed.
- **Interest:** rises when banks reach their limit.
- **Wealth tax:** rises if the richest 1% own more than 30%, falls below 22%. The money goes to everybody in equal parts.
- **Revolt:** if more than 1% starve in a year, the tax jumps by 3 points. No revolt happened in the runs with government that we counted them in.

In the worst setup (any number of businesses per family, and more children), 8 economies over 250 years:

| | Richest 1% own | Starved per economy | |
|---|---|---|---|
| with reacting government | 34% | 0 | all survived |
| without | 58% | 381 | at least one died out |

Limit: only cash is taxed. Who owns factories but little cash pays little.

## 6. How stable it is now

Normal: 100 economies x 500 years, all survive. 20 people starved in 50,000 simulated years. 8.1% unemployment, 21.5% in the worst year.

Stress tests, 16 economies x 150 years each, all 208 survived:

| Test | Starved on average |
|---|---|
| Start prices 4 times too high | 189, all in the first 50 years |
| Start prices 4 times too low | 0 |
| Half of all jobs and stocks lost | under 1 |
| Half of all businesses closed | under 1, but up to 44.5% unemployment in the worst year |
| No loans for a year | under 1 |
| Half a harvest for a year | 2 |
| No food aid | 879, nearly all of them old people when we last checked their age |

**It is alive** (4 economies x 150 years per test):

- 1.1 purchases per person and month. One purchase is often a whole month of food for a family. The quietest year of any test had 0.76.
- All money changes hands for goods about once a year.
- 0.7 new jobs per person and year. About one business is founded, one sold and one fails each year.

65 settings, each 30% lower and 40% higher (4 economies x 150 years each): 126 of 130 changes survive. The four others:

- Three make food much more expensive or parents much stricter. Families then have too few children and the population slowly dies out.
- One is nonsense input: jobless people who ask for more pay every month.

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
2. **Customers have no regular shop.** They buy from the cheapest of three random shops, so a workshop can sell 21 units one month and none the next,
   and hires and dismisses all the time.
3. **Parents do not adapt.** What counts as affordable is a fixed number, so expensive food can end the population.
4. **Nobody saves for old age**, so old people depend on food aid.
5. **Only cash is taxed** by the wealth tax.

## 9. Next steps

1. Regular shops, and parents who compare themselves with others instead of a fixed number.
2. Real luxuries and machines.
3. Several planets with traders, then nations, weapons and war.
4. The player.
