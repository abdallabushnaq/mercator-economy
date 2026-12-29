# How fast could this computer be?

State: 29 December 2026. Ryzen 9 3950X, 16 cores, 32 threads. World with 400 places in year 30, 1.4 million people.
The code of the experiments is in `design/experiments`, unpolished and not part of the program. The two patches show where it was plugged in.

## What the computer can do (measured)

| | |
|---|---|
| Reading memory in a row, all cores | about 40 GB/s |
| Jumping to random places in memory, 16 threads | 144 million times per second |

A month reads far less than that if the data lies in a row: everything shopping needs is 73 bytes per person, 104 MB for the whole world. One place needs 261 KB,
which fits into the fast memory of a single core. **So memory is only a limit because our objects are scattered.**

## Experiment 1: shopping on flat arrays (measured)

Same rules, same random numbers, real data of all 400 places. Money, goods, wishes and sales are the same **to the last coin** in every place.

| Shopping of one month | Computing time of all threads | Time until everybody is done |
|---|---|---|
| Real program | 457 ms | not measured separately |
| Flat arrays, 1 thread | 229 ms | 229 ms |
| Flat arrays, 16 threads | 241 ms | 16.8 ms |
| Flat arrays, 32 threads | 328 ms | 11.6 ms |

- Half of the computing time is gone, only because of the layout.
- All cores can work at once, and the second thread of every core finally helps: 32 threads are 20 times as fast as one.
- What is left is real calculation, about 600 cycles per person. Divisions, rounding and unpredictable decisions are next.
- All places shop at the same time here. In the simulation they have different days of the month.

## Experiment 2: places only wait for their neighbours (calculated from measured tasks)

We recorded how long every task of a year took and calculated the best order.

| Who waits for whom | 16 threads | 32 threads | as many as we want |
|---|---|---|---|
| Today: everybody, several times a day | 303 ms | 290 ms | 290 ms |
| Everybody, once a day | 264 ms | 262 ms | 262 ms |
| Everybody, once a month | 231 ms | 226 ms | 226 ms |

**This alone brings at most a quarter.** Neighbours still wait for each other, and these chains run through the whole world. More cores do not help.
It would also need a new rule: ships only trade near their home, because a ship is changed by its home and by the port where it is.

## Experiment 3: all ships of a day decide at once (built, with switches)

`shipsAtOnce`: first all ships sell, then every place publishes prices and stocks, then all ships decide and load. Ships in other ports only hear about it the
next day. `payDays`: on how many days of the month places are paid and go shopping.

| 1 million people at the start, year 30, 32 threads | One month | 1000 years |
|---|---|---|
| Today | 0.30 s | 60 minutes |
| Ships at once | 0.31 to 0.33 s | 62 to 65 minutes |
| Ships at once, 5 pay days instead of 30 | 0.24 to 0.25 s | 47 to 49 minutes |
| Ships at once, 2 pay days (stability not tested) | 0.22 s | 45 minutes |

Nearly all of the gain comes from fewer pay days, because more places can be calculated on the same day.

**Stable?** 72 mild and 72 hard worlds over 80 years with ships at once and 5 pay days: no place dies out, nobody starves in the mild round, starvation in the hard one
does not change by more than chance, unemployment and the worst year stay within the limits set in gpu.md. There are 7% more ships. Money is compared every month, and
not a coin was missing in any world.

**What did not help at full size,** although the profile promised it: a luxury market in flat rows (`LuxuryMarket`, same history, half the computing time for selling),
and ports that remember prices. The time is lost in one overcrowded port, everybody waits for it.

## Two flaws in the rules of trade

Found because the busiest port took so long. **Both are fixed now, the switches `onlyWithCargo` and `knowBuyers` are on.** "Today" below means before that.

1. **Ships sail without cargo.** They plan a trip if the margin is above zero, but refuse to load below 5%. 71% of the ships that wanted to load left empty (6 places,
   years 20 to 25), 80% with 100 places. Switch `onlyWithCargo`: they only plan trips they would load for, and none leaves empty. 72 worlds: unemployment
   6.0 instead of 6.4% in the mild round, 8% more ships there, nothing gets worse by more than small amounts.
2. **Ships travel in herds.** Around 100 empty ships hear of the same cheap goods and all go there. A few get something, the others go on together. The
   simulation counted cargo that is on its way, but not empty ships on their way to buy. It only showed with 400 places, not with 100. Switch `knowBuyers`: a ship
   that sails off to buy tells what and how much, and others subtract that from the goods on offer.

**With both fixed,** 72 worlds each over 80 years, today's ships or ships at once with 5 pay days:

| | Mild: today | Fixed | Fixed, at once | Hard: today | Fixed | Fixed, at once |
|---|---|---|---|---|---|---|
| Starved per world | 0 | 0 | 0 | 11.5 | **0** | 9.1 |
| Worlds with more than 10 starved | 0 | 0 | 0 | 7 | **0** | 6 |
| Unemployment | 6.4% | 6.2% | 6.2% | 7.0% | 7.1% | 7.2% |
| Unemployment, worst year | 13.6% | 13.9% | 13.9% | 24.1% | 25.3% | 25.8% |
| Ships | 26.9 | 24.2 | 24.9 | 25.5 | 22.2 | 23.2 |
| Bankrupt businesses | 239 | 270 | 267 | 110 | 121 | 117 |

- Fewer ships do the same work, and with today's ships nobody starves any more in 72 hard worlds. That is more than chance.
- With ships at once and 5 pay days that advantage is lost, starvation is as rare as today. We do not know which of the two is the reason.
- About 10% more businesses go bankrupt.
- 400 places, first 32 years: nobody starved with either, before 22 and 26. That is one world each.
- **Speed:** deciding takes 28 ms a month, before 74 to 110 in similar measurements. But the whole month did not get faster in the speed test: 0.25 s with ships at once,
  0.31 s with today's ships. The rest of trade is selling (34 ms), publishing prices (24 ms), closing markets (10 ms) and what one thread does alone.

## What follows

| | One month | 1000 years |
|---|---|---|
| Now (measured month) | 0.30 s | 1 hour |
| Ships at once and 5 pay days (measured month) | 0.25 s | 49 minutes |
| Everything as good as shopping in experiment 1 (extrapolated, not shown) | about 0.09 s | about 20 minutes |

The second line needs both: **flat arrays for all steps, and ports that do not wait for each other**, so all ships of a day decide on the prices of that morning.
That is the design in [gpu.md](gpu.md), and it changes the economy a little. Trade may gain less than shopping, because it was not tried yet.

For a GPU, flat arrays are the first half. The second half is that people inside a place do not wait for each other either: here only the 400 places run at the
same time, a GPU needs many thousands of independent tasks.

## Steps

1. Done: the two rules of trade are on. Ships at once and fewer pay days stay switches that are off.
2. **Next:** people, families and businesses as flat arrays in the program, step by step, always compared with the old one to the last coin. Shopping showed half the computing time.
3. Then queues inside a place, first on the CPU. After that a GPU is only a translation.
