# Next steps

This is the only list of what we could do next. Nothing here is decided until its status says so. What we choose becomes a GitHub ticket.
State: 27 December 2026.

**How we work:** one change at a time. Limits for success are set before the test, every new rule has a switch, and a rule without a proven
benefit is removed again. A question that comes up twice gets a tool with a test.

## Candidates

| | Step | What it brings | Needs first | Size | Status |
|---|---|---|---|---|---|
| A | [Machines](design/machines.md) | businesses invest, workers produce more, a good to trade with | - | large | designed |
| B | [Illness and medicine](design/medicine.md) | child death, longer lives, a new reason to rescue a place by ship | - | medium | designed |
| C | Luxuries with a character | the rich want something that others do not | - | medium | idea |
| D | Raw materials | places differ in more than soil, so trade is needed and not only nice | A | medium | idea |
| E | Nations, weapons and war | conflicts, and customers for a player who sells weapons to both sides | D | large | idea |
| F | The player | acts by the same rules as every sim: buy, sell, found, own shares, trade | - | large | idea |
| G | A library, then used by mercator | the game gets a stable economy | F | large | idea |
| H | Speed for a million people | see below | - | large | idea |

**Suggested order:** B, A, D, then F. Illness is smaller than machines and changes no business that exists, so it is the safer start. Machines
and raw materials prepare weapons. The player should come before war, so that war is built for a player.

## C: Luxuries with a character

Today every place makes one luxury, but the luxuries differ only in their name. They are used up at once, and everybody wants all of them the
same. A poor family buys them too, only less. That was enough to give traders a living.

A luxury with a character would be:

- **Durable:** jewellery, art or a fine house stays in the family, can be inherited, and can be sold in bad times.
- **For status:** the rich want it because others do not have it. It may cost far more than the work in it.
- **A matter of taste:** families prefer different ones, and fashion changes.

It matters because the rich would have a real reason to spend, and because a player could speculate with it. The risk: money hides in things that
nobody sells, and buyers disappear all at once in a crisis.

## D: Raw materials

Ore, wood or herbs exist only in some places. Machines, weapons and medicine need them. A place without ore must trade, and whoever
controls the ore has power. The risk: a place with nothing to offer dies out.

## E: Nations, weapons and war

Several places form a nation with common taxes. A nation buys weapons, can block trade, and can attack. Weapons wear out and are a good like
any other. Open: what does a nation want, and how does a war end?

## F: The player

- How does a player act? By the same rules as every sim.
- What can a player see? Probably only the neighbourhood, like the traders.

## G: A library for game developers

Once the simulation is reasonably stable, it becomes a library that a developer can base a game on. This means rethinking the whole code base,
not just packaging it. Questions to answer then:

- What does a game see and what may it change? Today nearly everything is package-private and made for our own experiments.
- How does a game define its own goods, places and professions? Today farm, workshop, luxury and trader are built into the code.
- How is a running economy saved and loaded?
- Settling in: let a world run before the game starts. Unemployment is 20 to 30% in the first ten years and about level after that,
  so 20 to 30 years are enough for that. Either calculated for every new game, or shipped as saved worlds.
  The events of these years are the history of the world, which a game can tell.
- Our experiments, debug tools and old models should be separate from the library.

## H: Speed for a million people

The goal is 1 million sims, if computing time allows, while the game graphics need CPU too. mercator has at least 220 planets, so about 4500
sims each. In mercator a year now lasts 10 seconds, a month 0.8 seconds. Today 220 places with 265,000 people take about 1 second per month on one
thread, so a million would need about 4 seconds.

- **One place is still calculated at once on its day.** That takes a few milliseconds with 1000 people, and would be too long for a very large
  place.
- **Trade** takes more than half of the time with 220 places.
- **Several threads:** today one world uses one thread. Places are independent on their day, so each can have its own thread, and ships trade
  afterwards on one. Results must stay identical. To fix first: new ships are added to a shared list.
- **Compact lists** of numbers instead of objects scattered in memory come first, then threads, then vector instructions. Those suit ageing, hunger
  and wages, but not shopping or looking for work, where each decision depends on the one before.
- **The GPU** is an idea for much later. It wants thousands of sims to decide at the same moment, but ours act one after another, because the last
  bread can only be sold once. It would need different markets, and the game graphics already use the GPU.

## Done

- December 2026: several places with traders whose number adapts, neighbourhoods, steps of a day.
