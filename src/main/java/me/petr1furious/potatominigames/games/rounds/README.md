# Rounds

Join from the lobby compass or with `/play rounds [mode]`. Draft stackable weapons and synergy cards between fast arena rounds to build combos and outscore opponents.

## Modes

| Mode | Players | Rounds | Draft picks (starter + per round) | Rules |
| --- | --- | ---: | --- | --- |
| `group` | 2–16 | 3 | 1 weapon (of 3) + 1/round (shared `N + 1`) | Standard Group PvP; 3 cards total, 3-card starter draft & sequential death-order draft (12s/turn, no rerolls). |
| `endurance` | 2–16 | 5 | 1 weapon (of 3) + 1/round (shared `N + 1`) | Longer 5-round progression; 5 cards total, 3-card starter draft & sequential death-order draft (12s/turn, no rerolls). |
| `duel` | 2 | First to 3 points | 1 weapon (of 3) + 1/round (shared `N + 1`) | Each round win gives one point. Draws give neither player a point. Draft sequentially from the shared pool after each round until someone reaches three. |
| `chaos` | 2–16 | 5 | 1 weapon (of 3) + 1/round (shared `N + 1`) | 5 cards total, boosted high-rarity odds, shared death-order draft and round-level arena mutators. |

## Draft, scoring and anti-snowball

- **3-card starter & sequential shared-pool draft (no rerolls):** Every match begins with a **3-card starter weapon draft** (`1` pick, guaranteeing at least 1 `MELEE` and 1 `RANGED` option). Between rounds, all `N` players draft sequentially from a single **shared pool of `N + 1` cards** (`12 s` per turn, **no rerolls**), picking in **death order** (first eliminated picks first; round survivors pick last). Claimed cards remain visible in the shared board with the drafter's name and current pick queue.
- **Rarities & filters:** Cards use a **tier-first rarity roll** among available pool candidates with `(base / underdog / chaos)` weights: **Common** (`42/36/28`), **Rare** (`32/33/30`), **Epic** (`15/18/22`), **Legendary** (`6/8/12`) and **Cursed** (`5/5/8`), then pick inside that tier (`1.6×` / `AFFINITY_BIAS` synergy boost once per concrete link). Capability flags (`requiresProjectile`, `supportsMultishot`, `supportsRicochet`, `supportsLongshot`, `supportsRecoilFlight`, `hasStatusSource`, `hasMobilityOrInvis`, `hasAccelerableCd`) prevent dead combinations. Mutual exclusions apply in both directions, with **max 2 weapons** (`MAX_WEAPONS = 2`), **max 1 Cursed** card, **max 1 cheat-death** card (`BLD_LAST_BREATH` or `META_TIME_ANCHOR`), and **max 2 active perk gadgets** (`PHY_BOUNCE_PAD`, `PHY_QUANTUM_SWAP`, `META_TIME_ANCHOR`, `PERK_BLOOD_OFFERING`). Timeout auto-picks avoid Cursed cards whenever a non-cursed option is offered.
- **Underdog catch-up:** Death-order turn priority grants earlier picks to eliminated players, and players below the match median (or tied at the bottom below the leader) receive underdog rarity odds.
- **Scoring & Leader Bounty:** FFA rounds award **3 / 2 / 1 / 0** placement points, plus **+1 point** per 2 kills in a round (capped at **+2** kill points/round; disabled in `duel`). From Round 2 onward in non-Duel modes, the leader (>0 pts) carries a **Leader Bounty**: killing them awards **+1 point** and **+4 HP** (base kill heal is **+2 HP**, non-stacking).
- **Starter kit, cover & anti-camp:** Fighters start each round with a permanent Backup Sword (overflows to main inventory only if hotbar slots fill; arrows stay in main inventory), **16 steaks**, shears, and 12 wool (placed wool decays after **12 s**), with `food = 20`, `saturation = 5.0`, and natural health regeneration enabled. Avoiding combat for **22 s** applies Glowing. Overtime clears placed blocks and shrinks the border.

## Procedural arenas and mutators

Each round generates one of five **49×49** arenas (`MAX_BUILD_Y = FLOOR + 5`) with jump pads and outer barriers:

| Arena | Layout |
| --- | --- |
| `sky_citadel` | Stone/quartz lanes, mid arches, low cover and shallow corner bounce-pits. |
| `frost_coliseum` | Ice rings, raised snow/quartz center platform and perimeter pillars. |
| `obsidian_foundry` | Blackstone/deepslate platforms over a glowing magma-glass trench with recovery pads. |
| `bamboo_gardens` | Mossy paths, bamboo cover walls, shallow ponds and corner pads. |
| `void_islands` | End-stone and purpur islands linked by narrow quartz bridges and jump pads. |

`chaos` (and finale mutator rolls) draw from seven **mutators**: `low_gravity`, `slippery_floor`, `super_jump_pads`, `overclocked_arena`, `supply_drops`, `storm_strikes` and `giant_brawl`.

## Engine balance guardrails

All combat math is bounded in `RoundsBalance`:

- **Hit, crit & burst caps:** Combined damage multiplier clamps to **`[0.4, 2.5]`** and perk flat bonus to **`[-base, +9.0]`** (weapon bonuses such as Mace smash, Rail Crossbow range bonus, and Katana 3rd-hit bonus are added separately before burst capping). Melee jump crits (`isCritical()`) are normalized from vanilla `1.5×` to **`1.25×`** against starting `13` armor / `0` toughness. Per-target burst is capped at **`18.0`** damage per **`500 ms`** rolling window.
- **Sustain, Anti-Heal & HP:** Combined combat sustain (`SATIATED` natural regen + card healing + card absorption) is capped at **`8.0 HP`** per **`5,000 ms`**, with **`SATIATED <= 3.5 HP / 5,000 ms`** inside that window. Kill heal (**`+2.0 HP`**) and Leader Bounty heal (**`+4.0 HP`**) are exempt from the combat sustain window and do not overflow into `BLD_SANGUINE_SHIELD`. Unified Anti-Heal reduces healing (default `-40%` for `3 s`; `EL_VENOM_TIPS` applies `-60%` for `4 s`). Max HP clamps to **`[10.0, 44.0]`** (base `20.0`), hard-capped at **`12.0`** with `BLD_GLASS_CANNON` and **`75%`** (`15/20`) with `BLD_BLOOD_PACT`.
- **Stats & cooldowns:** Scale clamps to **`[0.75, 1.40]`**, speed modifier to **`[-0.25, +0.45]`**, passive DR to **`[0.0, 0.35]`**, and knockback to **`[0.25, 1.80]`**. Cooldown reduction caps at **`55%`**; protected cooldowns (`POS_SHIFT_PARRY`, `META_TIME_ANCHOR`, `PHY_QUANTUM_SWAP`, `PERK_BLOOD_OFFERING`) ignore CDR and cooldown-reduction procs. `POS_SHIFT_PARRY` (`×0.25`) and `META_ADAPTIVE_ARMOR` (`×0.55`) apply to full post-flat damage.
- **Immunities & caps:** Control immunity lasts **`4 s`**, darkness immunity **`6 s`**, shield stamina is **`14.0`** (`+2.5/s`, `4 s` shatter), Mace smash bonus caps at **`+5.0`** (`>= 1.5` block fall; 2 Wind Charges max, `+1/7 s`), and Meteor Slam deals **`5.0–8.5`** (`>= 2.5` block fall, `4.5b` radius).

## Card pool (74 active cards; v4 overhaul)

Active cards span **20 weapons** (including brand-new `W_SHOTGUN_CROSSBOW` and `W_FANG_STAFF`, plus reactivated/rebalanced arsenal) and **54 high-impact perks** across **7 multi-categories** (1 primary + up to 2 secondary categories per card), with legacy deprecated IDs retained for backwards compatibility:

| Category | Role & Focus |
| --- | --- |
| `MELEE` | Swords, axes, scythe, mace, harpoon melee, charge spear, blink dagger and close-combat perks (`W_KATANA`, `W_BLOOD_AXE`, `W_CHARGE_SPEAR`, `PERK_AFTERIMAGE`, `PERK_THUNDER_SPIKE`, `PERK_BOARDING_MARK`). |
| `RANGED` | Bows, rail/shotgun crossbows, harpoon throw, frost orbs, TNT satchel and projectile modifiers (`W_SHOTGUN_CROSSBOW`, `W_RAIL_CROSSBOW`, `POS_LONGSHOT`, `PHY_MULTISHOT`, `PHY_RICOCHET`, `PERK_WOOL_PIERCE`, `PERK_HYBRID_PULL`). |
| `MOBILITY` | Grapples, blink, void pearls, wind charges, dashes, wall jumps, escapes and teleport shots (`W_GRAPPLE_HOOK`, `W_VOID_PEARLS`, `AIR_DOUBLE_JUMP`, `AIR_GLIDE_DASH`, `PERK_WALL_JUMP`, `PERK_FLAME_DASH`, `PERK_ENDER_SHOT`, `PERK_WOOL_RETURN`). |
| `HELPER` | Control & Traps: fang staff, cobweb cocoon, gravity staff, mine wool, bounce pads, quantum swap, gravity well and cover breakers (`W_FANG_STAFF`, `W_SPIDER_COCOON`, `W_GRAVITY_STAFF`, `PHY_MINE_WOOL`, `PHY_BREAKER`, `POS_PERSONAL_SPACE`). |
| `BUFF` | Damage, cooldown acceleration, chaos die, risk-reward pacts and curses (`W_CHAOS_DIE`, `PERK_BLOOD_OFFERING`, `BLD_ADRENALINE`, `BLD_BERSERK_TEMPO`, `BLD_GLASS_CANNON`, `BLD_BLOOD_PACT`). |
| `DEFENSE` | Defense & Sustain: shield, parries, adaptive armor, vengeance, lifesteal and cheat-death (`W_AEGIS_SHIELD`, `POS_SHIFT_PARRY`, `META_ADAPTIVE_ARMOR`, `BLD_REVENGE`, `BLD_LAST_BREATH`, `META_TIME_ANCHOR`). |
| `EFFECT` | Fire, frost slow, anti-heal, lightning rod, sticky bombs, spellsteal and catalyst combos (`W_FLAME_BOW`, `W_FROST_ORBS`, `W_LIGHTNING_ROD`, `W_SOUL_SCYTHE`, `EL_CATALYST`, `EL_VENOM_TIPS`, `PERK_STICKY_BOMB`, `META_DISPELLER`). |

## Configuration, commands and checks

Timing settings live in `games/rounds.yml` (defaults and valid ranges):

| Key | Default | Range |
| --- | ---: | --- |
| `roundSeconds` | `75` | `25–180` |
| `overtimeStartSeconds` | `45` | `10–150` |
| `starterDraftSeconds` | `30` | `10–90` |
| `betweenDraftSeconds` | `30` | `12–90` |
| `countdownSeconds` | `4` | `1–10` |
| `intermissionSeconds` | `6` | `2–15` |

Player and admin commands use `/rounds start|test|stop|config|points|cards|build`. Run the pure JVM suite with:

```sh
sh ./gradlew checkRounds
```
