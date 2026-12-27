# Design: everybody decides at once (many threads or a GPU)

Status: proposal, nothing is built. Numbers are estimates, unless they are marked as measured.

## Why

The target is 1 million people over 1000 years in one hour, at the real size and for every change. That leaves **0.3 seconds per month**.

| Measured on 16 threads, 400 places, 1 million people at the start | One month |
|---|---|
| Year 6 | 0.33 s |
| Year 30, 1.4 million people | 0.96 and 1.24 s |

So we need to be about 3 to 4 times faster in year 30, and probably more later, because the number of shareholdings still grows.
Today places run at the same time, but inside a place people act one after another, and every one sees what the one before left over. A GPU
needs thousands of equal, independent tasks, so this order has to go.

## The main idea: decide, queue, settle

Every market works in three steps. Each step is the same small calculation for all people at once.

1. **Decide.** All families look at the same prices and stocks and write down an order: who, from whom, how much, at most for how much money.
2. **Queue.** Each order draws a random number. Orders are sorted by seller, then by priority, then by this number. Adding them up along the queue
   shows who still gets something.
3. **Settle.** Goods and money move for all orders that were served. Who got nothing may try another seller in the next round, up to 3 rounds.

**Why a queue and not equal shares for everybody:** if bread is short and everybody gets 80%, a whole place goes hungry together and may die
together. With a queue some get everything and some nothing, as today. Food aid and hunger were tuned for that.

**What really changes:** within a round nobody reacts to what others just did. Real shops are like this too: you see the shelf when you arrive.
The danger is that everybody runs to the same cheap shop. That is why customers keep choosing between a few random shops.

## The steps of a month

| Step | Today | At once | Difficulty |
|---|---|---|---|
| Plans, wages, production, eating | one by one, but independent | directly | easy |
| Shopping for food | hungry farm workers first, then random order | queue, farm workers have priority; everybody buys for this month before anybody fills the pantry | medium |
| Comforts, luxuries | a few random workshops | queue; only one or two rounds needed | medium |
| Jobs | seekers in random order take the best of 10 offers | each seeker applies to the best offer, the business takes from the queue until it is full | medium |
| Shares | buyers in random order, best of 3 offers | queue for every offer, then merge the changes into the table of shareholdings | hard |
| Loans, new businesses, bankruptcies | rare, long chains of decisions | stay on the CPU at first | hard |
| Birth, death | one by one | mark, then remove and add all at once | medium |
| Marriage, inheritance | search through lists | stay on the CPU at first; they are rare | hard |
| Ships | one by one, distant ports at the same time | all ships that arrive on a day decide on the prices of that morning, then queue at the sellers | hard |

"Stay on the CPU" has a price: data has to travel between both. Only the few people concerned should travel, never whole tables.

## Data

- **Tables of numbers instead of objects.** People, families, businesses and ships become rows. A person knows the row of its family, not the object.
- **Shareholdings are one table:** business, family, number of shares, sorted by business. Today they are separate lists in every business and family.
  This is the slowest step now, so **this part helps the CPU too**, with or without a GPU.
- **Money, goods and shares stay whole numbers.** Every coin is still counted. Whole numbers also add up to the same sum in any order, others do not.
- **Rounding:** the last customer in a queue gets the remainder, so nothing is lost or created.
- **Chance:** a random number is calculated from seed, month, step and the number of the person. So nobody has to wait for a shared
  generator, and the same seed gives the same history.
- **Memory:** about 0.1 GB for people, 0.1 GB for families, 0.3 GB for shareholdings as they are in year 50. With room for sorting less than
  1 GB. How many shareholdings there are after 1000 years is unknown.

## The GPU

- **Ours:** RTX 2080 Ti with 11 GB. When we looked, 8.6 GB were in use by other programs (measured), so about 2.7 GB were free. That should be enough.
- **It is shared** with chatterbox and stable diffusion. Every test on it is announced first, and speed can only be measured while the others are quiet.
- **It is slow with precise fractions** (double), about 32 times slower than with simple ones (float). Prices and wages must work with simple ones.
- **OpenCL through LWJGL** is the suggestion: it can be used from Java, also runs on AMD cards, and mercator already has LWJGL.
  The simulation today needs no library at all, so this becomes a separate optional module.
- **Small batches are its weakness.** Every place has its own day of the month, so only about 13 of 400 places run on a day, roughly 47,000 people. With 30 days,
  60 steps and up to 3 rounds that is about 5,000 starts per month, which leaves 60 microseconds for each. If that is too tight, places
  share 10 pay days instead of 30.
- **One set of rules, not two.** The version for the CPU and the one for the GPU must give the same history, and a test checks it. Otherwise we
  would tune one economy and ship another. Calculations that differ between devices, such as powers, come from a table.
- **A game cannot rely on a GPU,** because it is busy drawing. So the CPU version must always stay complete.

## Dangers

| Danger | How we notice | Answer |
|---|---|---|
| Everybody reacts to the same price, and prices or jobs swing | change of prices and wages per month, unemployment | more rounds with fewer customers each |
| Famines become different, because aid and food are given out at once | starved, hungry, in the hard world | priority for the hungry, a separate round for aid |
| Seekers apply for the same job, and jobs stay empty | empty jobs, unemployment | more rounds |
| It is a new economy, and old results no longer count | all comparisons | repeat the comparison of everything in CORNERSTONES.md |
| Months of work, and moving data eats the gain | the benchmark in step 2 | stop there |
| The code gets harder to read and to change | every later step takes longer | rules stay in one place, the tables hide behind small methods |

The last one matters most to me: machines, medicine and the player still have to be built on top of this.

## Steps

Each step is one ticket and useful alone. After each we can stop.

1. **Shareholdings as one table, on the CPU.** Same rules, same history. Then measure year 30 at the real size again.
2. **A benchmark, not a simulation:** only shopping for food, 1.4 million people, with tables and queues. On one thread, on 16 threads, and on the GPU.
   This tells us the real gain before we rebuild anything. **Needs the GPU for a few minutes, after asking.**
3. **Shopping at once, on the CPU,** with a switch between both rules. Compare the economy.
4. **Jobs, then shares, then ships,** one at a time in the same way.
5. **People and families as tables.** Until then every step still copies from objects.
6. **The GPU module,** only if step 2 showed that it is worth it and the CPU does not reach the target alone.

## When is it a success?

**Step 2 decides about the GPU:** it must be at least 5 times faster than 16 threads for shopping, including moving the data. If it is less,
we stay on the CPU, because the steps that remain there would eat up the rest.

**Steps 3 and 4,** compared with today's rules, 24 mild and 24 hard worlds over 80 years, and at least one world of 1 million people:

- Not more people starve than chance explains, and no place dies out.
- Unemployment is at most 1 point higher on average and 3 points higher in the worst year.
- Prices and wages do not change more per month than chance explains.
- The same seed gives the same history with any number of threads.

**In the end:** 1 million people over 1000 years in one hour, measured in a full run and not calculated from a few months.

## To decide

1. **May the economy change for this?** With queues it stays close, but not the same. I suggest yes, if the limits above hold.
2. **CPU first or GPU first?** I suggest the CPU. Steps 1 to 5 are needed for a GPU anyway, and they may be enough: the target is a factor of
   3 to 4 away in year 30, not 100.
3. **Is it fine if only the tests use the GPU, and a game the CPU?** I suggest yes.
