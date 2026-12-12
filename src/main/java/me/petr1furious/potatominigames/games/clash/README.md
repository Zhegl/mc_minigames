# Clash Royale

Real-time card-strategy tower-defense duels built in a disposable Royal Arena. Pick **Clash Royale** in the lobby menu or join with `/play clash [1v1|2v2]`. Use `/clash test` for solo practice against the Royal Bot.

## Modes

| Mode | Players | Teams | Rules |
| --- | ---: | --- | --- |
| `1v1` | 2 | Blue vs Red (1v1) | Standard duel; each player manages their own Elixir and 8-card deck. |
| `2v2` | 4 | Blue vs Red (2v2) | Teammates share their 3 Crown Towers while keeping independent Elixir bars and 4-card hands. |
| Solo test | 1 | Blue vs Royal Bot | Unscored practice match against an AI opponent that reacts to lane threats and builds pushes. |

## Match flow and rules

- **Deck Selection (15 s):** Commanders hover above their side of the arena with the Deck Builder open (right-click the Nether Star to reopen it). Pick one of four balanced presets or toggle any 8 of the 20 cards to assemble a custom deck, then click **Confirm** to start early.
- **Elixir & Hand Cycle:** Every player starts at **5 Elixir** (cap **10**, shown live on the XP level and bar) and holds a 4-card hand plus 1 visible Next Card backed by a strict FIFO 4-card draw queue.
  - **Regular Time (0:00–2:00):** 1× Elixir (`1 / 2.8 s`).
  - **Double Elixir (2:00–3:00):** 2× Elixir (`1 / 1.4 s`).
  - **Sudden Death Overtime (3:00–4:00):** First Crown Tower destroyed wins immediately (shifts to 3× Elixir `1 / 0.93 s` in the final minute of overtime).
  - **Tiebreaker (4:00+):** All remaining towers lose 250 HP/s until the lowest-HP tower falls.
- **Towers & Pockets:** Each side has two Princess Towers (2,400 HP) and one King Tower (4,000 HP). The King Tower stays dormant until a friendly Princess Tower falls or the King Tower takes direct damage. Destroying an enemy Princess Tower unlocks that lane's forward deploy pocket; destroying the King Tower ends the match immediately with a 3-Crown victory.
- **Scoring:** Winners earn **+3** standings points in scored matches. Practice games award no points.

## Controls

Commanders fly in Adventure mode above their own half of the arena with a live floor aiming ring (green when legal and affordable, red when blocked or short on Elixir).

| Hotbar Slot | Action |
| --- | --- |
| Slots `1–4` | Your 4-card hand (stack count = Elixir cost, glint = affordable). Aim at the arena floor and **right-click** to deploy. |
| Slot `5` | Preview of your **Next Card**. |
| Slot `7` | **Battle Deck** summary book showing all 8 cards and average Elixir cost. |
| Slot `9` | **Quick Emotes** (*Good Luck!*, *Well Played!*, *Thanks!*, *Oops!*, *Good Game!*). **Right-click** to broadcast, **left-click** to cycle. |

## Card pool (20 cards)

### Troops (12)

| Card | Cost | Count | HP | Damage | Targets | Special |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| Knight | 3 | 1 | 1,452 | 167 | Ground | Durable mini-tank |
| Archers | 3 | 2 | 252 | 89 | Air & Ground | Long range |
| Giant | 5 | 1 | 3,340 | 211 | Buildings Only | Heavy frontline tank |
| Mini P.E.K.K.A | 4 | 1 | 1,129 | 598 | Ground | High single-target burst |
| Musketeer | 4 | 1 | 598 | 181 | Air & Ground | 12-block range sharpshooter |
| Valkyrie | 4 | 1 | 1,654 | 221 | Ground | 360° splash cleave |
| Skeleton Army | 3 | 8 | 67 | 67 | Ground | Fast swarm |
| Hog Rider | 4 | 1 | 1,408 | 264 | Buildings Only | Jumps the river |
| Baby Dragon | 4 | 1 | 957 | 133 | Air & Ground | Flying splash |
| Minions | 3 | 3 | 190 | 84 | Air & Ground | Flying trio |
| Wizard | 5 | 1 | 598 | 234 | Air & Ground | Ranged splash |
| Prince | 5 | 1 | 1,615 | 325 | Ground | 2× charge hit & 1.5× speed after 3 s run |

### Buildings (3)

| Card | Cost | HP | Damage | Lifetime | Special |
| --- | ---: | ---: | ---: | ---: | --- |
| Cannon | 3 | 742 | 175 | 30 s | Ground turret; pulls Giants and Hog Riders |
| Inferno Tower | 5 | 1,452 | 30 → 90 → 260 DPS | 30 s | Air & Ground ramping beam (reset by Zap) |
| Tombstone | 3 | 440 | — | 30 s | Spawns 1 skeleton every 3.5 s and 3 on death |

### Spells (5)

Spells can be cast anywhere on the arena; damaging spells deal 30% damage to Crown Towers.

| Card | Cost | Damage | Radius | Effect |
| --- | ---: | ---: | ---: | --- |
| Zap | 2 | 160 | 2.5 tiles | Instant 0.5 s stun; resets Prince charge and Inferno ramp |
| Arrows | 3 | 280 | 4.0 tiles | Wide anti-swarm volley (0.6 s travel) |
| Fireball | 4 | 572 | 2.5 tiles | High splash damage + knockback (0.7 s travel) |
| Freeze | 4 | 95 | 3.0 tiles | Freezes troops, buildings and towers for 3.5 s |
| Goblin Barrel | 3 | — | 1.5 tiles | Launches 3 Goblins anywhere on the arena (1.1 s flight) |

## Preset decks

| Preset | Avg Elixir | Cards |
| --- | ---: | --- |
| **Classic Beatdown** | 3.9 | Giant, Prince, Musketeer, Baby Dragon, Skeleton Army, Tombstone, Fireball, Zap |
| **Hog Cycle** | 3.4 | Hog Rider, Knight, Archers, Mini P.E.K.K.A, Cannon, Minions, Fireball, Zap |
| **Spell Bait** | 3.6 | Goblin Barrel, Knight, Valkyrie, Skeleton Army, Inferno Tower, Archers, Arrows, Freeze |
| **Air Siege** | 4.0 | Baby Dragon, Minions, Giant, Wizard, Valkyrie, Tombstone, Arrows, Freeze |

## Configuration and checks

The Royal Arena is generated fresh in a disposable void world with no external map download required. Settings live in `games/clash.yml` and apply to the next match (`/clash config`):

| Setting | Default | Purpose |
| --- | ---: | --- |
| `regularSeconds` | `120` | Duration of 1× Elixir regular time |
| `doubleElixirSeconds` | `60` | Duration of 2× Elixir before overtime |
| `overtimeSeconds` | `60` | Duration of Sudden Death overtime before Tiebreaker |
| `deckPickSeconds` | `15` | Pre-match Deck Builder window |
| `startingElixir` | `5` | Starting Elixir at battle kickoff |

Run the automated JVM checks and localization check with:

```sh
sh ./gradlew checkClash checkI18n
```
