# Ranked Duels

Open **Duels** in the main menu, use `/duels` or `/play duels`, or queue directly with `/play duels <mode>`. Each card shows your rating, wins, draws and losses in that mode.

| Mode | Rules |
| --- | --- |
| `pillars` | [Pillars Chaos](../pillars/README.md) with random pillar positions and fast item drops. Requires an imported Pillars arena. |
| `sumo` | [Sumo](../party/README.md) until one player wins two rounds. |
| `pvp` | [PvP](../party/README.md) until one player wins two rounds, swapping kits after the first round. |
| `bridges` | [Bridges](../duo/README.md) in Classic on a straight, destructible 1×10 wool bridge. One player is assigned to each side. Platforms, builds and gaps persist between rounds. For variant voting and team selection, open **Bridges** directly in the main menu. |
| `rounds` | [Rounds](../rounds/README.md) in Duel mode. First to three points wins. A round win earns one point and a draw earns none. Players draft between rounds. |

Once two players are waiting, matchmaking takes up to three seconds. The longest-waiting player faces the closest available rating in this mode. Ties use arrival order. Other pairs can play concurrently. Each match uses the corresponding game's rules and settings.

## Elo

Ratings start at 1200 per mode and are stored by player UUID in `data/duels.yml`. The server records one result per match. Normal games use their existing scoring. A win scores 1, a draw 0.5 and a loss 0. For rating R against opponent rating O the expected score is `1 / (1 + 10^((O - R) / 400))`. Apply `round(32 × (score - expected))` to one player and the opposite change to the other.

Leaving the queue is free. Leaving an active match with `/play leave`, `/duels leave`, `/lobby` or a disconnect forfeits it. Failed starts, shutdowns and administrative stops leave Elo unchanged.

## Administration

Enable individual queues with `queues.duels.<mode>.enabled` in `config.yml`. Matches always require exactly two queued players. The administrator command `/duels stop <player>` cancels that participant's match. Use `/duels stop` when only one duel is running.
