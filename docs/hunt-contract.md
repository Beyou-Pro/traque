# Hunts, parties, hunter rank and appearances

What the hunters get. `hunt/rules` and `beast/rules` (`Appearing`, `Territory`) hold every number, `Order` those of the contracts. The
rarities and the special worlds of the specification do not exist yet.

## Hunter rank

- Personal, without a ceiling. It gives neither health nor strength, and changes neither what appears nor what can be attacked.
- Points for this rank: `50 x (rank - 1) + 10 x (rank - 1)²`. So 60 points for rank 2, 140 for 3, 240 for 4, 360 for 5.
- Shown above the inventory and in the hunter's menu.
- Only a completed hunt gives points: data map `entity_type/hunter_points.json`, `{"first": 100, "again": 80}` for the Corvalith. `first` counts
  once for each hunter and species. Without an entry, a hunt gives nothing.

## Parties

- 1 to 8 hunters. Somebody without a party hunts as a party of one. The leader invites, dismisses and names the next leader.
- An invitation waits for 2 minutes. When the leader leaves, the next member leads. A party of one is dissolved. Saved, also for those who are away.
- `/hunt invite|accept|decline|leave|dismiss|promote|contract|claim|abandon`, for everybody. The screens of the contracts and of the party send the same commands.

## A free beast, then a reserved one

- A free beast fights everybody. The first party to take **5 % of its whole health** (25 for a Corvalith) reserves it. Only what was really taken
  off counts, also with arrows and pets. Neither the blows of two parties nor lava add up.
- A party whose members change starts its count again. The counts are forgotten after one minute without a blow, when the beast hunts nobody.
- Its health does not change when it is reserved. One blow can reserve and kill it: it is a completed hunt.
- The hunters are those of the party at that moment. Joining the party later does not give a part of the hunt, leaving the party does not take it away;
  only giving up the hunt does. A hunter takes part in one hunt at a time, and so does a party. It may still fight a free beast.
- From then on nobody else can hurt the beast, and it neither targets nor hurts anybody else. Lava, a fall or poison can hurt it but leave it
  1 health. Commands still kill it.
- It ends when the beast dies, after **25 minutes**, or after **2 minutes with no hunter on the territory**, connected and alive. Saved with the world: it goes on
  after a restart.
- **Rewarded**: whoever struck it once, or was on its territory for 20 seconds. They get the points, and are the only ones who may carve the body and the
  tail. The loot of a broken part goes to the hunters who had hurt it.
- **Given up**: no points. The beast goes home with all its health, and nobody can reserve it for 30 seconds. What is broken stays broken.
- A beast that dies free gives no points, and everybody may carve it.

## Contracts

- The **Hunting Board** (4 planks and 1 paper, anywhere in a crafting grid) opens the contracts. So do the key H and the hunter's menu (key G). They are
  folded by difficulty, in stars: only the easiest level is open at first. Nothing has to be hunted first.
- One contract for each file `data/<namespace>/wyverncraft/contract/<name>.json`, sent to the clients: `species` (a `Quarry` with a habitat), `stars`, `ticks` (30000), `faints` (2),
  `reward` (a loot table). Texts: `contract.<namespace>.<name>` and the same with `.reward`. Its points are those of the species.
- The leader takes it for the whole party, whose hunters do not change any more. Refused during a fight, in peaceful, or when one of them already has a hunt or a contract.
- **Its site** is in the habitat of the species, on land and nearly flat: the search starts 160 to 400 blocks away and ends at 1600, 128 blocks from the world spawn, 96 from the beds and
  from any other great beast. It only reads what the world will be made of: nothing is loaded. An arrow and a distance lead to it. The hour and the weather change nothing.
- The beast appears when a hunter is within **112 blocks** of the site, at a good place 48 blocks around it at most and 48 from any player. It is reserved at once, and the time starts then.
  No other great beast appears by itself within 256 blocks of a site that waits.
- No good place for 20 seconds with a hunter within 64 blocks: another site is chosen, and they are told. Nobody comes for one hour: the contract is lost, without any penalty.
- **Health** of the beast for 1 to 8 hunters: x1, 1.55, 2, 2.4, 2.75, 3.1, 3.4, 3.7. Its blows stay the same. It does not change afterwards.
- It ends like any hunt, but with **5 minutes** without anybody instead of 2, and after **more than 2 faints**, all hunters together. A lost contract takes its beast away, and nothing is given.
- **Reward**: each rewarded hunter rolls the table once, on top of the points and of what they carve. It is written in the hunting book first, and given when 3 slots are free: at once, when they
  come back to life, when they connect, or with "Claim".

## Territory

- Its home is where it was on its first tick. It strolls within 64 blocks, and never fights further than **96 blocks** (flat distances).
- When its target or itself goes further, it drops the chase and walks home, up to 24 blocks from the middle. Nobody draws its attention on the way, but a blow
  from the territory does.
- Nothing hurts it from outside its territory. Stuck for 90 seconds with nobody within 64 blocks, it is put back home.

## Appearances

- Every 30 seconds, each region of 256 x 256 blocks with a good place 48 to 128 blocks from a player has one chance. Nothing is loaded for it.
- `entity_type/habitat.json` gives, for each species, a tag of biomes and its chances out of 100 at each try. For the Corvalith, in `#wyverncraft:spawns_corvalith` (open
  land and forests): **10 on a clear day, 4 on a clear night, 3 in the rain, 1 in a storm**. Several species share the same draw.
- A good place: 7 x 7 columns, dry, nearly flat, under the open sky; 128 blocks from the world spawn, 96 from the bed of a connected player, 96 from any other great beast, and no
  other one in its region. Seen in a normal world, over 100 tries: a place in 80 to 96 of them in plains, savanna and forest, about 30 in birch forests and windswept hills. So about one
  beast every 5 minutes by day in the good biomes, computed and not timed.
- A region whose beast died or left stays empty for 10 minutes.
- A natural one that nobody wounded leaves after 5 minutes with nobody within 96 blocks. Those from an egg or a command stay. A change of the hour or of the weather
  only counts for the next ones.
- It calls when it appears, then every 2 minutes while it is calm, heard from about 130 blocks.
- Off with `/gamerule doBeastSpawning false`, `doMobSpawning false`, or in peaceful.
