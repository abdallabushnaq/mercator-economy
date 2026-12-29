# Cornerstones

Why is this simulation as complex as it is, and not simpler? Every rule below answers three questions: what it does, what it
copies from real life, and what goes wrong without it. A rule that cannot answer the last question should go.
State: December 2026. The history behind it is in [FINDINGS.md](FINDINGS.md).

All numbers here were measured with the old start, where the first people had no relatives. The comparison of everything uses the new one.

## The goals that force complexity

A stable economy is easy if nobody can starve: do nothing. The complexity comes from wanting all of these at once:

1. People **can** starve, but it is very rare.
2. The economy is **alive**: goods, jobs and money keep moving.
3. **No stabilizers that do not exist in real life.** Every rule needs a counterpart in the real world.
4. There are rich and poor, and businesses to own, so that a player can use economic strategies under the same rules as every sim.
5. A ship can bring food to a starving world in time to save its people.

## How we tested

We switched off one rule at a time in worlds of six places, 6 worlds and 80 years each:

- **Mild round:** half of the places lose half of a harvest in year 40. Command: `PeopleMain without 6 80`
- **Hard round:** farms always produce 30% less, and half of all businesses close in year 40. Command: `PeopleMain withouthard 6 80`

"Starved" is per world after year 20. "Survived" means that all six places still have at least 250 people at the end.
**Six worlds are few.** In the hard round one single bad world can decide the average: even with all rules, 69 people starved in one
world and almost nobody in the others. So we only call a rule needed if the difference is large or shows in many worlds.

| Switched off | Mild: starved | Mild: unemployment | Hard: survived | Hard: starved | Hard: unemployment |
|---|---|---|---|---|---|
| **nothing** | 0 | 6.6% | 6 of 6 | 12 | 7.7% |
| food aid | **688** | 6.5% | 6 of 6 | **924** | 7.6% |
| slow wage cuts | **641** | 7.4% | **a place died out** | - | - |
| careful price changes | **455** | **12.5%** | **2 of 6** | **2647** | **13.6%** |
| trade | **22** | 8.6% | **1 of 6** | **217** | 9.9% |
| factories, banks and trade | **17** | 7.0% | 4 of 6 | 67 | 7.5% |
| luxuries | 0 | 6.9% | 5 of 6 | 212 | 8.7% |
| ships buy from many sellers | 0 | **11.9%** | 6 of 6 | 83 | 10.1% |
| fast ships (100 days instead of 10) | 4 | 8.1% | 6 of 6 | 40 | 10.1% |
| regular farm | 0 | 8.0% | 5 of 6 | 131 | **10.8%** |
| only children a family can afford | 0 | 7.3% | 6 of 6 | 147 | 10.1% |
| parents adapt | 0 | 6.7% | 5 of 6 | 44 | 7.7% |
| several regular workshops, not one (removed since) | 0 | 6.3% | 5 of 6 | 215 | 8.3% |
| regular workshops at all (removed since) | 1 | 6.1% | 6 of 6 | 3 | 7.6% |
| shares | 0 | 6.6% | 6 of 6 | 4 | 7.2% |
| spending on variety | 0 | 6.7% | 6 of 6 | 5 | 7.5% |
| reacting government (removed since) | 0 | 6.7% | 6 of 6 | 65 | 7.7% |
| bank reserves (5% instead of 50%) | 1 | 6.6% | 6 of 6 | 46 | 7.8% |
| limit for one borrower | 0 | 6.7% | 6 of 6 | 0 | 6.8% |
| building takes time | 0 | 6.8% | 6 of 6 | 0 | 8.2% |
| small first businesses | 1 | 6.4% | 6 of 6 | 19 | 7.2% |
| limited attention of owners (removed since) | 0 | 6.7% | 6 of 6 | 2 | 7.7% |
| different skills | 1 | 6.9% | 6 of 6 | 10 | 8.3% |

## 1. Needed: the economy breaks without them

**Food aid, paid by taxes.** The poorest get food, workers and owners pay for it. In real life: welfare. Without it 688 people starve
per world even in the mild round, and about 1850 more in the first 20 years. The economy itself survives, but starving is no longer rare.
**Repeated with the new start**, where old people have families (24 worlds, years 20 to 80): 831 starve per world without it instead of 1 in the mild
round, 1,307 instead of 94 in the hard one. So it is needed.

**Prices move in small steps.** At most 5% a month, or up to 30% if customers leave empty-handed. In real life: shops do not double
prices overnight, customers would leave. Without it prices overshoot, unemployment doubles and most hard worlds collapse.

**A bad harvest raises the price at once.** Farms do not sell below what food really costs them this year. In real life: food gets expensive as
soon as a bad harvest is known. Without it farms run out of money and stop working during a famine, see FINDINGS.md, "A bad harvest must
raise the price at once". Tested with 40% of a harvest everywhere: 128 instead of 590 starve per world.

**Fields stay when a farm closes.** They belong to the state until a new farmer or a neighbour buys them, for a quarter of what new fields
cost. Fields that nobody buys slowly go wild. In real life land does not vanish with a bankrupt farmer. Without it, people starve on the land of
the few farms that are left, see FINDINGS.md, "Famines in the hard world". 24 hard worlds over 80 years: nobody starves, before 60 per world and a
famine in 7 of 24. The price hardly matters: a tenth or half of the cost gives the same result.

**Wages fall slowly.** A business cuts wages by at most 1% a month, and only after a year with enough workers. In real life: wages
hardly ever fall. Without it workers can buy less, businesses sell less and cut wages again. Places shrink to 40% of their size.

**Trade between places.** Each place has its own soil and harvests. In real life: trade evens out bad harvests. Without it people starve in
every famine and only 1 of 6 hard worlds survives.

**Goods worth trading.** Every place makes one luxury that nobody else makes. In real life: specialties. Food alone feeds about 5 ships,
luxuries feed 26. This fleet is there when a famine comes, and traders earn a living in normal years.

**People and traders know their neighbourhood.** A place knows its 5 nearest places, and those that know it. Traders hear prices only from there,
and families only save for luxuries from there. In real life: nobody waits for goods they never heard of. Without it a world of 24 places has
37% unemployment instead of 5% in year 9, and trade takes most of the computing time, see FINDINGS.md, "Large worlds". With six places
everybody knows everybody, so nothing changes there.

**Every place has its own day of the month** for wages, shopping and accounts, and ships sail and trade every day. In real life: not everybody is
paid on the same day. It is not needed for stability, but a game would stutter if all places were calculated at once: with 220 places the longest
day takes 35 ms instead of 461. 24 worlds each, 80 years: starvation and the number of people do not change by more than chance, and unemployment
is 6.5% instead of 6.3% in the mild round and the same in the hard round. The richest 1% own 1.2 points less in the mild round, we do not know why.

**Ships are fast compared to hunger.** A trip takes at most 10 days, people go hungry about 9 months after a failed harvest. With trips of
up to 100 days, 148 people per world starve in the first 20 years, and four times as many ships are needed.

**Traders do not sail for nothing.** They only plan a trip if they would really load the goods, and they know how much others who are already on their way want
to buy. In real life: nobody sends a ship for goods that are too expensive or already promised to others. Without it 71% of the ships that wanted to load left empty, and in a world
of 400 places about 100 empty ships chased the same goods together. 72 worlds each, years 20 to 80:

| Per world | Mild, with | Mild, without | Hard, with | Hard, without |
|---|---|---|---|---|
| Starved | 0 | 0 | **0** | 11.5 |
| Worlds where more than 10 people starved | 0 | 0 | **0 of 72** | 7 of 72 |
| Unemployment | **6.2%** | 6.4% | 7.1% | 7.0% |
| Ships | 24.2 | 26.9 | 22.2 | 25.5 |
| Bankrupt businesses | 270 | **239** | 121 | **110** |

The price is about 10% more bankruptcies.

**Steady customers for farms and workshops of luxuries.** Families have a regular farm and leave it if another one is clearly cheaper. Ships
buy a bit from many workshops instead of emptying the cheapest. In real life: habits and long-standing suppliers. Without it sales jump up
and down, and businesses keep hiring and dismissing people: unemployment is up to twice as high.

**Children cost money.** Couples only have children they can afford. In real life: families plan. Without it the population grows until food
is short: 2.8 times as many people in the hard round, more hunger and more unemployment.

**A limit for one borrower, and banks share larger loans.** A bank lends one business at most half of its own funds. If a business needs more,
several banks lend together. In real life: rules for large loans, and loans given by several banks. Tested with 24 worlds, years 20 to 80:

| Per world | Both rules | No limit | Limit, but no sharing |
|---|---|---|---|
| Bank customers lost money, mild / hard | 1.4 / 1.6 times | **21 / 52 times** | 0.6 / 0.2 times |
| Worlds where more than 10 people starved, hard | 2 of 24 | 0 of 24 | **15 of 24** |
| Worlds with a place under 250 people, hard | 0 of 24 | 0 of 24 | **6 of 24** |
| Unemployment, hard | 7.8% | 6.8% | 8.7% |

Without the limit, loans are easier to get and the hard world does a bit better, but savers pay for it. With the limit alone, large
workshops get too little credit after a crash. Sharing gives most of the credit back and keeps the banks safe.

**New businesses may start small.** A farm or workshop can start with 5 jobs and grow, instead of 14, a full-size farm. In real life: most
businesses start small. We added it because nobody could afford a full-size farm. 24 worlds, years 20 to 80:

| Per place | Mild, with | Mild, without | Hard, with | Hard, without |
|---|---|---|---|---|
| Farms | 12.0 | 12.0 | 10.4 | **8.4** |
| New farms in 10 years | 0.06 | 0.08 | 1.2 | **0.2** |
| Families that own a business | 9.2% | **5.6%** | 6.0% | **4.6%** |

After a crash hardly any farm comes back without it, a wage buys less food and 9% fewer people live there at the end. In good times it is not
needed for food, but it lets more families own something. The price is risk: 475 instead of 41 businesses per world go bankrupt in 60 years,
and bank customers lose money 1.4 times instead of almost never. That is what small businesses are like, so we keep it.

**Parents adapt.** What counts as affordable follows what other families pay. In real life: standards of living differ between times.
Without it nothing happens in good times, but in the hard round places shrink by more than a third, one down to 117 people.

## 2. Needed for the game, not for stability

**Businesses with owners, banks and loans.** A simpler economy without them has no more unemployment. But then nobody can get rich, found, lose
or inherit anything, and a player has nothing to do. We could not test this alone, because traders need owners and loans too.

**Shares.** They spread wealth: without them the richest 1% own 27% instead of 18%, in the hard round 36% instead of 25% (24 worlds). They
also help a little in hard times: without them 14% fewer people live there at the end. A player can use them to take over a business.

**Spending on variety.** Families split their money between several workshops. Without it there are a third fewer purchases. This is what
makes the economy lively, not what keeps it alive.

**Building takes time.** A business gets at most about a tenth of its size built per month. We added it because large orders looked like a
shortage and made comforts far too expensive while many jobs stayed empty. Compared in 24 worlds, that no longer happens without it:

| Years 20 to 80, mild round | With | Without |
|---|---|---|
| Price of comforts, in monthly wages | 1.30 | 1.32 |
| Change of the price per month | 0.96% | 1.03% |
| Empty jobs in workshops | 27.7% | 28.5% |
| Unemployment | 6.6% | 6.7% |

In the hard round, no difference in these years is more than chance. So stability does not need it. It stays because a factory that appears
overnight is not realistic, a player should have to plan ahead, and it costs only one line and two settings.

**Different skills.** Some people produce and earn more than others. We expected that this makes people richer or poorer, but it does not: the
Gini coefficient of wealth is 0.69 with and without it (24 worlds, mild round). Wealth depends on owning businesses, not on skill.
What it does change is the number of people: 16% more live there if all are equally good, probably because then more families can afford children.
Stability does not need it. It stays because people are different, and because education needs something to improve later.

## 3. Needed, but not tested: there is no switch

These are built in so deeply that they cannot be switched off. The reasons come from earlier versions that collapsed (FINDINGS.md, section 3).

- **Every coin and every good is counted**, every month. New money only comes from loans. This is how we found money that vanished.
- **Hungry people take any farm work.** Before, everybody starved while having a job.
- **Good profits attract more production.** Before, food prices rose forever.
- **Only customers who leave empty-handed and have money count as a shortage.** Before, prices exploded.
- **Interest rises when loans get scarce.** Before, loans grew to 13 times the original money.

## 4. Rules that had to prove themselves

After the first round (6 worlds) eight rules seemed to make no difference. We compared each of them again with 24 worlds, or 13 worlds over 300
years, and counted what the rule was made for: `PeopleMain compare 24 80 "shares"` marks every difference that is more than chance.

| Rule | Result |
|---|---|
| Limit for one borrower, banks share large loans | needed, see section 1 |
| New businesses may start small | needed, see section 1 |
| Building takes time | kept for the game, see section 2 |
| Different skills | kept for the game, see section 2 |
| Wealth tax and revolts | removed |
| Limited attention of owners | removed |
| Regular workshops | removed |
| High bank reserves | removed, 5% instead of 50% |

**The last step is a comparison of everything:** the full set of rules against a version without all the rules we decided to remove, over
300 years. Rules that are harmless to remove one by one may not be harmless together.

### Comparison of everything: three rules removed

20 worlds over 300 years, with all rules and without limited attention, regular workshops and high bank reserves:

| Per world, years 20 to 300 | Mild, all rules | Mild, without the three | Hard, all rules | Hard, without the three |
|---|---|---|---|---|
| Starved | 0.6 | 0 | 73 | 82 |
| Worlds where more than 10 people starved | 0 of 20 | 0 of 20 | 7 of 20 | 4 of 20 |
| Unemployment | 6.6% | 6.6% | 7.6% | **6.3%** |
| People at the end | **16,494** | 15,004 | 7,090 | 7,126 |
| Richest 1% own | 17% | 19% | 19% | 20% |
| Businesses of the biggest owner in a place | 3.2 | 8.8 | 2.8 | 6.0 |
| Bankrupt businesses | 2,568 | **973** | 913 | **712** |
| Bank customers lost money, times | 10.8 | **1.4** | 6.9 | **2.9** |

- The simpler version is as safe as the old one, so the three rules left the code.
- An earlier run, before farms raised the price after a bad harvest, had 161 and 16 starved in the hard world. That was mostly chance: a few
  big famines decide the average.
- 9% fewer people live in the mild world, because of regular workshops, see FINDINGS.md, "More workshops make food dearer".
- **Warning:** if wages fall fast (`maxWageCut` 3% without waiting), about 2,100 to 2,600 starve per world in 75 years without the three rules
  and 1,100 with them (12 worlds). Slow wage cuts protect us from that. Look at this again when a player or a government can push wages down.

### Removed: wealth tax and revolts

The tax rose if the richest 1% owned more than 30%, or if people starved and revolted. Everybody got an equal part of it.
Before the test we decided what counts as a benefit: more than chance in starvation, jobs or number of people, or at least 5 points less for
the richest. 40 hard and 20 mild worlds over 300 years, with fields that stay:

| Per world, years 20 to 300 | Mild, with | Mild, without | Hard, with | Hard, without |
|---|---|---|---|---|
| People at the end | 14,772 | 14,768 | 7,112 | 6,999 |
| Worlds where more than 10 people starved | 0 of 20 | 0 of 20 | 1 of 40 | 1 of 40 |
| Unemployment | 6.6% | 6.6% | 6.2% | 6.3% |
| Richest 1% own | 19.5% | 19.4% | **19.5%** | 20.0% |
| Highest share in any place at any time | 35% | 34% | **40%** | 43% |

Bold: more than chance.

- It hardly did what it was made for: the richest own almost the same without it. Perhaps because it only took cash, not businesses. Shares spread
  wealth well enough.
- Before fields stayed, 4% more people lived in hard worlds with it. That probably came from the famines, which are gone now.
- A player who governs a place may want such a tax. It is in the history of the code before this change.

### Removed: limited attention of owners

The more businesses a family runs, the less often it looks for another one. We added it because few families owned everything.
24 worlds, years 20 to 80, mild round:

| | With | Without | Without shares | Without both |
|---|---|---|---|---|
| Richest 1% own | 18% | 21% | 27% | 30% |
| Businesses of the biggest owner in a place | 3.3 | 5.8 | 3.3 | 5.9 |
| People who work for the biggest owner | 7.5% | 10.4% | 7.7% | 10.6% |
| Families that own a business | 9.2% | 7.4% | 9.2% | 7.6% |

- It does what it was made for, but the effect is moderate. Shares spread wealth much more.
- Stability does not need it. In the hard round unemployment is even lower without it (7.0% instead of 7.8%).
- Without it, the share of the richest is closer to real countries, where it is typically 20 to 35%.
- It would not fit a player: either it slows down only the sims, or the game has to stop players from looking for business.
- Without the wealth tax as well, the richest own 22%, about the same as with it.

**Over 300 years** (13 worlds) wealth does not pile up without it: the richest 1% own 20% on average and still 20% in the last 50 years, in
the hard round 21% and 18%. The biggest owner grows slowly, from 6.2 businesses on average to 6.8 in the last 50 years. Nothing became less stable.

### Removed: regular workshops

Families have three regular workshops and only leave them for a clearly cheaper one. We added it because it worked well for farms. Without it
they visit three random workshops every month and still spend more at the cheaper ones. 24 worlds, years 20 to 80:

| | Mild, with | Mild, without | Hard, with | Hard, without |
|---|---|---|---|---|
| Unemployment | 6.6% | 6.1% | 7.8% | 7.4% |
| New jobs per person and year | 0.33 | 0.36 | 0.38 | 0.38 |
| Bankrupt businesses per world | 475 | 221 | 148 | 97 |
| Bank customers lost money, times | 1.4 | 0.4 | 1.6 | 0.5 |
| Richest 1% own | 18% | 17% | 25% | 23% |
| Price of comforts, in monthly wages | 1.30 | 1.35 | 1.67 | 1.83 |

- It was meant to make jobs steadier. It hardly does: spreading the money over three workshops is enough.
- Without it new workshops find customers at once, so fewer go bankrupt.
- The price: comforts cost 4 to 10% more, because good workshops do not grow as large.
- The regular **farm** is different and stays: without it unemployment rises (section 1).

### Removed: high bank reserves

Banks must hold half of all money as money that was not created by loans. We added it because loans once grew to 13 times the original
money. 24 worlds, years 20 to 80, compared with a reserve of only 5%:

| | Mild, with | Mild, without | Hard, with | Hard, without |
|---|---|---|---|---|
| Loans compared to the original money | 0.15 | 0.15 | 0.07 | 0.07 |
| Highest in any place at any time | 0.39 | 0.39 | 0.28 | 0.27 |
| Interest per year | 3.2% | 3.0% | 3.1% | 3.0% |
| Unemployment | 6.6% | 6.6% | 7.8% | 7.7% |

- The rule allows loans up to 1.0 times the original money. They never came close, so it never has to stop anybody.
- Today other limits hold loans back: what a business is worth, what it earns, and the own funds of the banks.
- Interest hardly ever rises above its lowest value, so "interest rises when loans get scarce" (section 3) does little today either.
- A player who borrows a lot could change this. Then we have to look again.
- **The main limit is now the same as in real life:** a bank lends at most 10 times its own money, and one business gets at most half of the
  bank's own money (5% of all it may lend). Real banks are stricter with one borrower, usually a quarter. Banks share larger loans.
- The remaining 5% reserve is only a safety net, at 19 times the original money.

## Rules for new rules

1. It has a counterpart in real life.
2. It gets a switch, and an entry in `WorldStress.WITHOUT`.
3. We write down here what goes wrong without it.
4. We measure what the rule was made for, not only whether people survive.
5. One change at a time, and no decision after a single result.
