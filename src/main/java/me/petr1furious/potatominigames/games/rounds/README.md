# Rounds

Join from the lobby compass or with `/play rounds [mode]`. Draft stackable weapons and synergy cards between fast arena rounds to build combos and outscore opponents.

## Modes

| Mode | Players | Rounds | Draft picks (starter + per round) | Rules |
| --- | --- | ---: | --- | --- |
| `group` | 2–16 | 3 | 1 weapon (of 4) + 1/round (of 4) | Standard Group PvP; 3 cards total, 30s per draft. |
| `endurance` | 2–16 | 5 | 1 weapon (of 4) + 1/round (of 4) | Longer 5-round progression; 5 cards total, 30s per draft. |
| `duel` | 2 | First to 3 points | 1 weapon (of 4) + 1/round (of 4) | Each round win gives one point. Draws give neither player a point. Draft again after each round until someone reaches three. |
| `chaos` | 2–16 | 5 | 1 weapon (of 4) + 1/round (of 4) | 5 cards total, boosted high-rarity odds and round-level arena mutators. |

## Draft, scoring and anti-snowball

- **Draft flow & 4 structured slots:** Every draft offers **4 choices** for 1 pick (30s timer). The starter draft offers 4 equal-weight starter weapons guaranteeing at least 1 `MELEE` and 1 `RANGED` item across distinct slots. Between rounds, cards roll across 4 structured slots:
  1. **Slot 1 (Synergy):** weapon/build synergy and explicit combo pairs.
  2. **Slot 2 (Progression):** perk progression or universal card (avoiding repeating Slot 1's primary category when alternatives exist).
  3. **Slot 3 (Counterpick, 60%):** targeted counterpick driven by a pre-draft threat snapshot of opponents' decks (fire, ranged spam, heavy burst, traps/control, healing/sustain, buffs/absorption, physical shields), displaying factual hints without revealing player names.
  4. **Slot 4 (Free roll):** open roll across eligible perks plus an optional 2nd weapon (the only slot where a 2nd weapon can appear, `MAX_WEAPONS = 2`).
- **Rarities & filters:** Cards use a **tier-first rarity roll** among available slot candidates with `(base / underdog / chaos)` weights: **Common** (`42/32/28`), **Rare** (`32/33/30`), **Epic** (`15/18/22`), **Legendary** (`6/8/12`) and **Cursed** (`5/5/8`), then pick inside that tier (`1.6×` / `AFFINITY_BIAS` synergy boost once per concrete link). Capability flags (`requiresProjectile`, `supportsMultishot`, `supportsRicochet`, `supportsLongshot`, `supportsRecoilFlight`, `hasStatusSource`, `hasMobilityOrInvis`, `hasAccelerableCd`) prevent dead combinations. Mutual exclusions apply in both directions, with **max 1 Cursed** card, **max 1 cheat-death** card (`BLD_LAST_BREATH` or `META_TIME_ANCHOR`), and **max 2 active perk gadgets** (`PHY_BOUNCE_PAD`, `PHY_QUANTUM_SWAP`, `META_TIME_ANCHOR`, `PERK_BLOOD_OFFERING`). Each draft begins with 1 reroll (preserving the threat snapshot and excluding the previous 4 choices where possible); timeout auto-picks avoid Cursed cards whenever a non-cursed option is offered.
- **Underdog catch-up:** Players below the match median (or tied at the bottom below the leader) receive **+1 extra reroll** and underdog rarity weights.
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

- **Hit, crit & burst caps:** Combined damage multiplier clamps to **`[0.4, 1.65]`** and perk flat bonus to **`[-base, +4.5]`** (weapon bonuses such as Mace smash, Rail Crossbow range bonus, and Katana 3rd-hit bonus are added separately before burst capping). Melee jump crits (`isCritical()`) are normalized from vanilla `1.5×` to **`1.25×`** against starting `13` armor / `0` toughness. Per-target burst is capped at **`12.0`** damage per **`500 ms`** rolling window.
- **Sustain, Anti-Heal & HP:** Combined combat sustain (`SATIATED` natural regen + card healing + card absorption) is capped at **`6.0 HP`** per **`5,000 ms`**, with **`SATIATED <= 3.0 HP / 5,000 ms`** inside that window. Kill heal (**`+2.0 HP`**) and Leader Bounty heal (**`+4.0 HP`**) are exempt from the combat sustain window and do not overflow into `BLD_SANGUINE_SHIELD`. Unified Anti-Heal reduces healing by **`-40%`** for **`3 s`**. Max HP clamps to **`[10.0, 34.0]`** (base `20.0`), hard-capped at **`12.0`** with `BLD_GLASS_CANNON` and **`80%`** (`16/20`) with `BLD_BLOOD_PACT`.
- **Stats & cooldowns:** Scale clamps to **`[0.75, 1.40]`**, speed modifier to **`[-0.25, +0.45]`**, passive DR to **`[0.0, 0.35]`**, and knockback to **`[0.25, 1.80]`**. Cooldown reduction caps at **`35%`**; protected cooldowns (`POS_SHIFT_PARRY`, `META_TIME_ANCHOR`, `PHY_QUANTUM_SWAP`, `PERK_BLOOD_OFFERING`) ignore CDR and cooldown-reduction procs. `POS_SHIFT_PARRY` (`×0.35`) and `META_ADAPTIVE_ARMOR` (`×0.70`) apply to full post-flat damage.
- **Immunities & caps:** Control immunity lasts **`4 s`**, darkness immunity **`6 s`**, shield stamina is **`12.0`** (`4 s` shatter, `+2/s` after `1 s`), Mace smash bonus caps at **`+5.0`** (`>= 1.5` block fall; 2 Wind Charges max, `+1/7 s`), and Meteor Slam deals **`3.0–5.5`** (`>= 3.5` block fall; no double-hit on Mace smash targets).

## Card pool (63 active cards; 45 deprecated retained for ID compatibility)

Active cards span **13 starter weapons** and **50 perks** (rarity split: **13 Common / 18 Rare / 11 Epic / 5 Legendary / 3 Cursed**) across **7 multi-categories** (1 primary + up to 2 secondary categories per card):

| Category | Role & Focus |
| --- | --- |
| `MELEE` | Swords, axes, scythe, mace, harpoon melee and close-combat perks (`W_KATANA`, `W_BLOOD_AXE`, `PERK_AFTERIMAGE`, `PERK_THUNDER_SPIKE`, `PERK_BOARDING_MARK`). |
| `RANGED` | Bows, crossbows, harpoon throw, frost orbs, TNT satchel and projectile modifiers (`POS_LONGSHOT`, `PHY_MULTISHOT`, `PHY_RICOCHET`, `PERK_WOOL_PIERCE`, `PERK_HYBRID_PULL`). |
| `MOBILITY` | Grapples, blink, wind charges, dashes, wall jumps, escapes and teleport shots (`AIR_DOUBLE_JUMP`, `AIR_GLIDE_DASH`, `PERK_WALL_JUMP`, `PERK_FLAME_DASH`, `PERK_ENDER_SHOT`, `PERK_WOOL_RETURN`). |
| `HELPER` | Control & Traps: cobweb cocoon, mine wool, bounce pads, quantum swap, gravity well and cover breakers (`W_SPIDER_COCOON`, `PHY_MINE_WOOL`, `PHY_BREAKER`, `POS_PERSONAL_SPACE`). |
| `BUFF` | Damage, cooldown acceleration, risk-reward pacts and curses (`PERK_BLOOD_OFFERING`, `BLD_ADRENALINE`, `BLD_BERSERK_TEMPO`, `BLD_GLASS_CANNON`, `BLD_BLOOD_PACT`). |
| `DEFENSE` | Defense & Sustain: shield, parries, adaptive armor, vengeance, lifesteal and cheat-death (`W_AEGIS_SHIELD`, `POS_SHIFT_PARRY`, `META_ADAPTIVE_ARMOR`, `BLD_REVENGE`, `BLD_LAST_BREATH`, `META_TIME_ANCHOR`). |
| `EFFECT` | Fire, frost slow, anti-heal, lightning, sticky bombs, spellsteal and catalyst combos (`W_FLAME_BOW`, `W_FROST_ORBS`, `W_SOUL_SCYTHE`, `EL_CATALYST`, `EL_VENOM_TIPS`, `PERK_STICKY_BOMB`, `META_DISPELLER`). |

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
