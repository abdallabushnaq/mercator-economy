# How fast could this computer be?

State: 29 December 2026, branch `fast-core`. Ryzen 9 3950X, 16 cores, 32 threads. World with 400 places in year 30, 1.4 million people.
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

## What follows

| | One month | 1000 years |
|---|---|---|
| Now (measured month) | 0.30 s | 1 hour |
| Everything as good as shopping in experiment 1 (extrapolated, not shown) | about 0.09 s | about 20 minutes |

The second line needs both: **flat arrays for all steps, and ports that do not wait for each other**, so all ships of a day decide on the prices of that morning.
That is the design in [gpu.md](gpu.md), and it changes the economy a little. Trade may gain less than shopping, because it was not tried yet.

For a GPU, flat arrays are the first half. The second half is that people inside a place do not wait for each other either: here only the 400 places run at the
same time, a GPU needs many thousands of independent tasks.

## Steps

1. The same experiment with trade in the ports, all ships at once. It is half of a month and the largest unknown.
2. If it works: people, families and businesses as flat arrays in the program, step by step, always compared with the old one to the last coin.
3. Then ports at once, with a switch, and a comparison of the economy.
4. Then queues inside a place, first on the CPU. After that a GPU is only a translation.
