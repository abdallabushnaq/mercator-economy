# Findings

What we learned while looking for a stable and realistic economy for mercator. State: December 2026.
Why each rule exists and what breaks without it is in [CORNERSTONES.md](CORNERSTONES.md).

## 1. What we want

- Several goods. Food comes first and must be cheap. Rich people spend on other things, so money keeps moving.
- People can starve, but the economy must make that very rare.
- No stabilizers that do not exist in real life. Banks, risk, rich and poor.
- **The economy must be alive.** If nobody can starve, stability is easy: do nothing. So we count what moves, not only who survives.
- **One clock for travel, hunger and the game:** it must be possible to ship food to a world and save its people.
  Now: a trip takes at most 10 days, people go hungry about 9 months after a failed harvest. Check this after every change of time.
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
| Few families owned everything | one family could run any number of businesses | every further business took attention, removed again later: shares spread wealth much more |
| Everybody died out when food got expensive | parents used a fixed number to decide what they can afford | parents compare themselves with other families |
| Few workshops took all customers | families were loyal to one single workshop | several workshops, today three random ones every month |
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

### Shares

Businesses that cannot borrow enough, people who need money and owners with most of their wealth in one business sell shares.
Families put 5% of their spare money into shares each month if the profit beats the interest. Profits are split by shares,
and the enterprising family with the most shares runs the business.

| 16 economies, 150 years | Without shares | With shares |
|---|---|---|
| Richest 1% own | 33% | 18% |
| People who need food aid | 2.6% | 0.9% |
| Starved if there is no food aid, after year 50 | 538 | 175 |

(The 538 is from the version just before shares.)

- The wealth tax (removed since) falls to about zero by itself, nobody has to sell a factory.
- 18% is slightly less than in most real countries. Families that put less into shares (2%) lead to 23%.
- In a separate test, retired households with neither savings nor shares fell from 86% to 36%.
- About 95% of the money for shares goes to other families, not to businesses. Shares spread wealth, they hardly pay for growth.
- Nobody has taken over a business by buying the majority yet, but it is possible, also for a player.

### Banks and large loans

Large workshops with large loans could sink a bank. A bank now lends one business at most half of its own funds, and banks
share larger loans. Without sharing, the economy sometimes had too little credit to rebuild after half of all businesses closed.
Found by the test that counts purchases, not by the ones that count people.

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

### Traders and famine (in progress, class `World`)

Six places, each with its own soil, harvest, banks and state. One or three places lose half a harvest, 12 worlds each:

| Starved in all places within 3 years | Without traders | With traders, before luxuries |
|---|---|---|
| One of six harvests fails | 5.1 | 0.5 |
| Three of six fail at once | 18.3 | 4.7 |

- **Travel time decides.** Stores are empty about 6 months after a failed harvest and people go hungry after about 9. Ships that needed
  2 to 6 months for a trip hardly helped. Ships that need at most 10 days do, without any special emergency price.
- An extra emergency price on top (100% or 900%) made things much worse, even in normal years: farms raised their own price with
  every purchase, so prices ran away. That is a fault of the rule we tried. It does not show that food cannot or should not get
  much more expensive in a famine. There is no upper limit for the food price.
- Food alone does not feed the traders: about 5 ships, which on average earn nothing after paying their crews.
- **One luxury per place, made nowhere else, makes trade pay** (8 worlds, years 15 to 45):

  | | No luxuries | Ships empty the cheapest workshop | Ships buy from many workshops |
  |---|---|---|---|
  | Ships | 5 | 31 | 25 |
  | Unemployment | 6.2% | 11.3% | 6.3% |
  | Price of luxuries, in monthly wages | - | 2.36 | 1.23 |

- **How ships buy matters.** When each ship emptied the cheapest workshop, the others sold nothing, thought demand was gone and dismissed
  people. Nobody competed and the price stayed twice the cost. It is the same lesson as with families and their regular workshops:
  steady customers make steady jobs. Now ships buy a bit from everybody, more from the cheaper ones.
- **With 24 ships, famine is gone:** nobody starved in 12 worlds, even when three of six harvests failed. Without traders 20 did.
  The fleet that lives on luxuries is also there when food is needed.
- Do not decide after one result. With 6 worlds traders looked like a success, with 18 worlds the same version hardly helped.

### Large worlds: people and traders know their neighbourhood

Every ship compared all places and all goods, and families saved for the luxuries of all places. Now a place knows its 5 nearest places and those
that know it. One world of each size, year 9, places as far apart as usual:

| Places | People | Month before | Month now | Unemployment before | Unemployment now |
|---|---|---|---|---|---|
| 6 | 7,100 | 32 ms | 39 ms | 5.0% | 5.0% |
| 24 | 28,700 | 686 ms | 140 ms | **36.6%** | 4.7% |
| 48 | 57,500 | over 100 s for 9 years | 310 ms | ? | 4.6% |
| 220 | 265,000 | not tried | 1,210 ms | ? | 5.5% |

- Times vary with what else the computer does. With six places the results are exactly the same as before, so 32 and 39 ms are the same speed.
- We expected only a gain in speed. The unemployment is probably from money that families kept for luxuries that hardly ever came.
- Trade still takes about half of the time.
- **A whole neighbourhood can lose its harvest at once**, and its traders know few others. 24 places, 3 worlds, 6 to 11 neighbours hit: with 40% of
  a harvest nobody starves, without trade 226 to 495 do. With 20% of a harvest 934 to 2330 starve, 11 to 21% of the people there, even with trade.
- Tools: `PeopleMain speed 24 8 1` and `PeopleMain region 24 1 40`, a 0 as last number after `region 24 1 40` switches trade off.

### Empty jobs

About 29% of the jobs in ordinary workshops and 18% in luxury workshops have no worker (6 worlds, years 20 to 50). We thought that businesses
build too much. They do not:

- 83 to 88% of the empty jobs had a worker before. The workshop lost customers to a better one.
- Among ordinary workshops, those that are less than half full have 54 to 59% of all empty jobs.
- About 80% are empty because there is no demand, 16% because the business is looking for a worker.
- It probably does not cause unemployment, because these jobs lack customers, not workers. It does not lock up money either: whoever built the
  workshop paid it to others long ago.
- Buildings disappear only by wear, 6% a year. That is slow, so the past stays visible for years.

This is competition at work, so we change nothing. Real factories also use only about 80% of what they could on average. Possible later:
workshops sell unused buildings to those that are full.

### A bad harvest must raise the price at once

In 1 of 40 normal worlds 611 of 1,080 people starved in one place (seed 9, place 4, year 3). With half a harvest food costs twice as much to
produce, but farms sold at the old price until their money was gone. Then nobody worked on the farms, in the middle of a famine.

**Fix:** the harvest of the year is known from the start, and farms do not sell below what food really costs them. This also calls ships in early.

| Starved per world | Before | Price rises at once |
|---|---|---|
| Seed 9 | 611 | 0 |
| Half a harvest in 3 of 6 places (12 worlds) | 1.3 | 0 |
| 40% of a harvest everywhere (12 worlds) | 590 | 128 |
| Hard round, 24 worlds over 80 years | 94 | 37 (could be chance) |

In normal times a wage buys about 3% less food and unemployment is 0.2 points higher. What did not work:

- *Raise the price only when customers leave empty-handed:* five months too late.
- *Charge what the food of the last worker costs:* on crowded land far too much, 23 of 24 hard worlds got a famine. The average of all workers counts.
- *Dismiss workers instead of raising the price:* 1,601 instead of 590 starved. Both together is also worse than the price alone.
- *Owners help while customers leave empty-handed:* ends too early, the farms stop a little later.

### Famines in the hard world: lost farmland

In the hard round farms produce 30% less, and in the middle year every business closes with a chance of 50%. 26 worlds over 80 years:
**all 12 famines began within 5 years after that disaster**, 9 of them within a year, none at another time.

By chance some places keep only a few of their 12 farms:

| Farms left | Places | With a famine | Starved per place |
|---|---|---|---|
| 0 to 2 | 6 | 4 | 56 |
| 3 to 4 | 28 | 5 | 33 |
| 5 to 6 | 63 | 1 | 0.5 |
| 7 or more | 59 | 0 | 0 |

What happens there: a farm that closes takes its fields with it. Over 400 people then work on land for 30, and each of them grows very little.
Families have money for years of food, but new fields come slowly: a year later the average place has no more land than right after the disaster.

What the disaster destroys was changed to find the cause:

| Disaster | Starved per world | Worlds with a famine |
|---|---|---|
| As it is | 50 | 7 of 26 |
| Only workshops close | 0 | 0 of 26 |
| Farms lose all workers and all food in store, but the fields stay | **0** | **0 of 26** |
| Farms close, but their food in store is kept | 30 | 6 of 26 |
| Exactly 6 of 12 farms close, no bad luck | 7 | 4 of 26 |

- **The cause is the lost land.** In real life fields do not vanish when a farm goes bankrupt, a neighbour or a new farmer takes them.
- Families at the start are not the reason: 7 of 26 worlds with them and 4 of 26 without is within chance.
- **Fixed:** fields now stay when a farm closes, and others can buy them. Two months after the disaster 129 of 140 fields are in use, before 69.
  In 24 hard worlds nobody starves, 16% more people live there and fewer need food aid (3.8% instead of 5.1%). In mild worlds nothing changes.
- Over 300 years (20 worlds) nothing gets worse in the mild world. In the hard world 2 people starve instead of 25, but few of these worlds had a famine
  before, so this run alone does not prove it. The worst year has more unemployment, 27% instead of 23%. Probably because people without work had to
  crowd onto the few farms before, which counted as jobs; not tested.
- **Famines are still possible**, in 8 worlds each: with 40% of a harvest everywhere 109 people starve per world (before 88, no real difference), and
  if half of all businesses close at the same time 207 (before 1,273).
- Tool: `PeopleMain famines 26 80 "fields that stay"` shows every famine and its place from 24 months before to 12 months after the first death.

### More workshops make food dearer

Without regular workshops fewer people live in a world. The other two rules that we removed make almost no difference to that.
8 worlds, average of years 150 to 200, all differences larger than chance unless noted:

| | With regular workshops | Without |
|---|---|---|
| People per place | 2,909 | 2,723 |
| Businesses per place | 107 | 177 |
| New jobs per person and year | 0.33 | 0.36 |
| Farm wage, compared to the average wage | 1.03 | 1.10 |
| Food price in wages | 0.277 | 0.284 (just below the limit for chance) |
| Births per place and year | 33 | 30 |

- Farms do not take a higher profit: the price compared to the cost of the last worker is the same (1.18 and 1.19).
- Farms get the workers they want in both versions, but have to pay more for them. Also true for places with the same number of people.
- Above a price of 0.26 wages the population grows or shrinks equally fast in both versions at the same price. So the price of food decides.
- Both versions stop growing: after 200 years at about 17,600 and 16,100 people per world. Nobody starves.

Likely reason, not tested by an experiment: without regular customers a new small workshop finds buyers at once, so many more survive, and
they compete with the farms for workers. Tool: `ChildMap` shows why women have no further child.

### Who needs food aid

Three worlds over 120 years, share of all people who get food aid, by decade:

| Years | 0-9 | 10-19 | 20-29 | 30-39 | 40-49 | 50-59 | 60-119 |
|---|---|---|---|---|---|---|---|
| Aided | 11% | 15% | 15% | 8% | 3% | 1.3% | about 1% |

- **It comes from the artificial start.** 99% of them are retired, and at first none has grown up children. The first adults are created
  without parents or children, so nobody helps them when they are old. Later generations have children who do.
- In the long run about 1% need aid. The state pays about 94% of their food, on average they had it for 12 years so far.
- It is the same in a single place alone, so harvests, traders and luxuries are not the reason.
- **Consequence:** tests that start to count in year 20 still contain these people until about year 50. In particular the
  number of starved without food aid is too high.
- **Fixed:** the first people now have parents, brothers and sisters among each other if the ages fit, and nobody has more children than
  wanted. Food aid by decade is now 0.4%, 0.7%, 2.1%, 2.3%, 1.6%, 1.1% and about 1% after that. It is a little higher in years 20 to 40
  than later. `startFamilies = false` gives the old start and exactly the old results.

## 5. Let the economy find its own values

Searching for the perfect number is the wrong goal. Real governments do not know it either, they watch and react. Already working like this:

- **Food aid tax:** follows how much help is needed.
- **Interest:** rises when banks reach their limit.
- **Children:** what parents accept to pay for food moves over 20 years towards 1.3 times what families with children really pay.
  This needs one fixed limit, half of the income. Without it the value drifts: strict parents die out, tolerant ones end at any limit we set.

A wealth tax that rose and fell with the share of the richest, and revolts of starving people, worked the same way. Both are removed, because they
had no benefit any more, see CORNERSTONES.md.

In the worst setup of an earlier version (any number of businesses per family, and more children), 8 economies over 250 years:

| | Richest 1% own | Starved per economy | |
|---|---|---|---|
| with reacting government | 34% | 0 | all survived |
| without | 58% | 381 | at least one died out |

Limit: only cash is taxed. Who owns factories but little cash pays little.

## 6. How stable it is now

Normal: 100 economies x 500 years, all survive. 18 people starved in 50,000 simulated years. 5.0% unemployment on average,
23% in the worst year. The richest 1% own 18%.

Stress tests, 16 economies x 150 years each, all 304 survived:

| Test | Starved on average |
|---|---|
| Start prices 4 times too high | 182, all in the first 50 years |
| Start prices 4 times too low | under 1 |
| Farms produce 30% less, forever | under 1 (before parents adapted: all died out) |
| Land gets crowded 40% faster | under 1 (before parents adapted: some died out) |
| Half of all jobs and stocks lost | under 1 |
| Half of all businesses closed | under 1, but up to 46% unemployment in the worst year |
| No loans for a year | under 1 |
| Half a harvest for a year | 8, at most 18 |
| No food aid | 556 |

**It is alive** (same tests):

- 2.0 purchases per person and month, 1.0 if families do not split their money between several workshops.
- All money changes hands for goods about once a year.
- 0.31 new jobs per person and year. This was 0.7 before customers were loyal: people now keep their jobs twice as long.
- Bank customers lost money about once in 100 years.

77 settings, each 30% lower and 40% higher (4 economies x 150 years each): 152 of 154 changes survive. The two others:

- Parents accept less than what children cost today. Families then have too few children and the population slowly dies out.
- Nonsense input: jobless people who ask for more pay every month.

Whole worlds with six places and traders, 6 worlds x 100 years each, all survived. Six normal worlds also survived 300 years without starvation.

| Test, in all places at once | Starved per world after year 20 | Worst year for unemployment |
|---|---|---|
| Normal | 0 | 15% |
| Farms produce 30% less, forever | 0 | 18% |
| No trade for 5 years | 0 | 35% |
| Half of all businesses closed | 0 | 39% |
| No loans for a year | 0 | 15% |
| Half a harvest for a year | 66, ships cannot help if nobody has food to spare | 24% |
| No food aid | 950 | 18% |

Start prices 4 times too high cost 1425 lives per world in the first 20 years, 4 times too low 152. After that nobody starves.

## 7. How to find problems

    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain debug 1 200 "half harvest, 1 year"
    java -cp target/classes de.bushnaq.abdalla.economy.people.PeopleMain follow 1 20 3 2

- `debug` prints every alarm with what happened in the year before, and writes a page with charts to `reports/`.
  Alarms: hunger, starvation, unemployment, food price, wealth, bank failure, few businesses, shrinking population, standstill.
- `follow` shows one business month by month (here: seed 1, business 20, from year 3, for 2 years) and why it hires or dismisses.
- `world 3 40` runs several places with traders (seed 3, 40 years) and shows every ten years how each place is doing, plus:
  - **who holds the money** (`MoneyMap`). A test checks that every coin is found.
  - **where the jobs are** (`JobMap`): built, wanted and filled jobs, prices compared to wages, and why businesses do not hire.
- `market 3 2 luxury 30 1` follows one good (food, comfort or luxury) in one place month by month: price, stock, who buys, jobs
  (here: seed 3, place 2, from year 30, for 1 year). This is how the problem with the luxury price was found.
- `worlds 6 100` runs stress tests on whole worlds, `without 6 80` switches off one rule at a time, `withouthard` does so in a hard world.
- `compare 24 80 "shares"` runs the same worlds with and without one rule and marks differences that are more than chance.
- `empty 6 20 30` tells where jobs without a worker come from (6 worlds, from year 20, for 30 years).
- `aid 3 120` shows which families need food aid, how much, for how long and in which decade, also for a single place alone.
- An error names the seed, month, step and the last events. The same seed always gives the same history, so it can be repeated.
- `PeopleParams.auditEveryStep` shows in which step money or goods got lost.

Lessons about debugging:

- Count all money and goods every month. The program stops at the first missing coin.
- Averages hide problems. The first use of the alarms showed a hungry month that our tables had left out.
- Test long and with many seeds. The lost money only showed up in runs of up to 500 years and with changed settings.
- A question that comes up twice deserves a tool with a test, not a throwaway script.
- Measure what a rule was made for. The limit for large loans seemed useless until we counted bank customers who lost money.
- Check the measurement too. Money seemed to stand still, but sales from ships were just not counted.
- Change one thing, then run all tests. Many "obvious" improvements broke something else.

### How we made it faster (December 2026)

Found with Java Flight Recorder. Measured with 400 places, 1 million people at the start (1.4 million in year 30), on a Ryzen 9 3950X with 16 cores. The hours are calculated from the
month in year 30, no full run was made yet.

| Year 30 | One month | 1000 years |
|---|---|---|
| Original version, 1 thread (one run of over an hour, other programs not watched) | 21.6 s | 3 days |
| Shareholders in small tables, 1 thread | 3.1 s | 10 hours |
| The same, 16 threads | 0.38 to 0.39 s | 1.3 hours |
| Ports do not wait for whole groups, 16 threads | 0.30 to 0.31 s | 1.0 hour |
| The same, 24 and 32 threads | 0.29 s | 1.0 hour |

- **Places far enough apart trade at the same time.** A ship only changes places known in its port, so ports without a common neighbour cannot
  disturb each other. The history is the same with any number of threads, a test checks it.
- **Do not calculate from small or young worlds.** We first estimated 12 to 21 hours for the original, it was 3 days: it needed 7.9 µs per person and month with
  25 places and 15.4 with 400. Year 6 promised 66 minutes when year 30 needed more than twice as much.
- **Measure when the computer is quiet, and watch it.** Nearly the same version gave 0.48 to 1.24 s while other programs ran, and 0.38 to 0.39 s without them.
- **A gain at 100 places can be a loss at 400.** Ships that only ask families who may still buy were 25% faster with 100 places and 4% slower with 400. They also
  brought 1.3 more ships per mild world (72 worlds, more than chance). Thrown away.
- **Do not wait for the slowest.** Ports traded in 13 groups, one after the other, and 16 threads did the work of 6. Now a port starts as soon as the
  neighbours before it are done.
- **Shares were the slowest part of an old world.** Now trade is, with half of a month. One family has 15 shareholdings in year 10 and 29 in year 50
  (6 places), and it still grows.
- **Is it the same economy?** 72 mild and 72 hard worlds over 80 years, original and current rules. Ships: 26.4 and 26.9 mild, 24.9 and 25.5 hard, no more than chance. Starved
  in hard worlds: 3.5 and 11.5, and 4 and 7 of 72 worlds with more than 10. Between the versions with and without ports on threads it is 2.6 and 11.5, +-6.4,
  so an effect is not ruled out. A few big famines decide the average.
- **One test had only passed by luck.** Reused fields were tested with one seed, and 46 of 60 other seeds failed even in the old version.
  It uses the average of 8 now.
- **Small tables instead of maps:** every business keeps its shareholders in three short arrays (`Shareholders`), and sums per family are made in arrays
  too. Same history, and 1.3 instead of 3.0 GB of memory.
- The check of all shares runs once a year, or in every month with `auditEveryStep`. Money and goods are still checked every month.

## 8. Known weaknesses

1. **Hunger around year 8 to 10**, in all 16 economies we checked, for one or two months. The first building boom draws workers away from farms.
   It comes from the artificial start and was not seen again up to year 100.
2. **Few competitors in hard times.** If farms produce 30% less, only about 30 businesses are left and there is a little hunger.
   After half of all businesses close, the quietest year has only about 60% of the usual purchases.
3. **One fixed limit for parents**, see section 5. More people now live close to it, so a failed harvest hurts more.
4. **Old people** without savings or shares, about a third of the retired households, still depend on food aid.

## 9. Next steps

They have their own document: [NEXT-STEPS.md](NEXT-STEPS.md).
