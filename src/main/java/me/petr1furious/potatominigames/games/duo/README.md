# Bridges and Arcade team games

Select **Bridges** directly in the main menu. For the other four games open **Arcade** from the lobby compass or use `/play duo`. Clicking a game joins its single queue and opens the team picker. Choose a wool colour to switch, or use Auto to run the assignment again. The number on occupied wool is the team size. You can also use `/play team`. The old `_4` command aliases lead to the same queues.

- In **Cut Off** and **Hot Line**, new players get separate teams by default. Players may group up without a team size limit. Team numbers distinguish teams beyond the 16 wool colours.
- In **Bridges**, vote for Casual, Persistent or Classic before choosing a team. Casual wins ties that include it and is the default without votes. Players automatically join the smaller of two sides. Either side can take any number of players. Competitive matches need at least two occupied teams.
- In **Kitchen** and **Mechanic and Dispatcher**, Auto joins an available partner before opening another pair. One full pair can play cooperatively. Multiple full pairs race in independent arenas. Players without a partner spectate when the match starts.

During team races teammates can chat privately. All arenas use temporary worlds and require no map downloads.

## Competitive games

- **Cut Off / Подрезка** — `/play duo cut`. Leave your color and return to claim the trail and newly enclosed space on a board starting at 35×35 that grows with the roster. Cross a rival’s open trail to send them home and erase that trail. Your own trail is safe. A simultaneous cut or collision on neutral ground sends both runners home. Each controlled tile is worth one point. Three gold sites per team and a central site add 15 points apiece while held. Teammates share territory and can cross friendly trails safely. Each base has a protected core. Highest score after 120 seconds wins.
- **Bridges / Мосты** — `/play duo bridges`. Jump into the glowing pit under the opposite arch five times. Hits push without damage, sprinting increases knockback. Build between the islands up to four blocks above the bridge. Shears can cut either color of placed wool. A fall restores your position and 24 wool. After each goal both teams return to base with 24 wool and play resumes after two seconds. Casual clears builds and switches maps. Its original command remains `/play duo bridges classic`. Persistent keeps the same map and all remaining wool across rounds. Players can still cut earlier builds. Use `/play duo bridges persistent` to join and vote in one step. Simultaneous goals give neither player a point. The leader wins at five minutes.
  Classic uses a single straight bridge one block wide and ten blocks high. Its top is level with both bases. Red and blue wool meet at a white wool stripe. Shears can cut any block of the bridge, including the white stripe. Both bases are protected. You can place wool along the entire height to recover from a fall. All builds and gaps persist between rounds. A new match starts with an intact bridge. [Ranked Duels](../duels/README.md) always uses Classic with one player per side. Vote with `/play duo bridges straight`.
  Classic keeps the same mirrored bases for the entire match. The server shuffles the seven platforms and uses each once before reshuffling, avoiding repeats across cycles. Plaza has an open approach. Bastion splits attacks between two gates. Ring splits into two arcs around a six-block gap, with the pit on the far platform. Atoll has a gap before the goal and detached landing pads. Vault has a lower goal with a tunnel below spawn and steps back up on both sides. Lighthouse shifts the pit to one side of a striped tower. Glacier offers a fast blue ice lane and two lower flanks.
  Each Classic base has a matching landmark and a tapered underside. Look for the cherry blossom pagoda on Plaza, twin watchtowers on Bastion, a golden sun dial on Ring, a pirate ship on Atoll, an amethyst suspended between spires on Vault, an airship above Lighthouse and a horned skull against the ice peaks on Glacier. Both teams see the same scenery rotated half a turn, with their own colours. Only the bridge and player builds can be cut.
  Casual and Persistent draw from seven maps. Strait, Fork and Weave are joined by Caldera (a ring around a central void), Viaduct (a raised bridge over a crossing), Mosaic (islands with alternating side paths) and Crossroads (one straight bridge and two diagonals meeting at a central junction).
- **Hot Line / Горячая линия** — `/play duo hotline`. The arena starts at 50×50 playable blocks and grows with the roster. Steer from ground level with the camera. The line follows any horizontal angle every tick, including during a dash. Right-click with the feather in hotbar slot 1 to double your speed briefly, up to 16 blocks per second. Each heat starts with two charges. One charge returns every 12 seconds until full. Spending the second charge keeps the current timer running. The feather count and action bar show the remaining charges. A grey dye marks the empty slot until a charge returns. Colored glass panes follow the actual path and form a one-block-high wall. Avoid the rim, mirrored obstacles and all trails. Turning back into your own trail crashes the line. Speed starts at 3.75 blocks per second, rises to 5.875 after 10 seconds and reaches 8 after 20 seconds. The last team with a surviving rider scores. If all remaining teams crash on the same tick, the heat is replayed. First to three wins or highest score after 150 seconds.

## Co-op

Use chat or voice to exchange information. The game never forwards codes, recipes or selected answers to your teammate.

### Kitchen / Кухня

Use `/play duo kitchen`. Serve ten dishes in four minutes. Each chef sees **only the other chef’s recipe**. Call out the ticket color, ingredients in order and whether to chop each one. Vegetables and mushrooms are on one side, meat and fish on the other.

- Each barrel shows the ingredient name on its front and an icon above the lid. Right-click a barrel for a whole item. To chop it, right-click the cutting board under the shears between the two stoves. Taking a new item replaces your current one.
- Right-click the matching central stove to add the ingredient. Before cooking, sneak and right-click with an empty hand to undo your last addition.
- When both portions are full, the batch cooks for four seconds. The stove accepts ingredients without checking individual steps. An incorrect batch loses the entire ticket.
- Either chef can collect the meal within twelve seconds. Right-click the counter under the matching bell to serve before the ticket expires.

The second stove opens after the first delivery or 25 seconds. After three and six deliveries, new tickets grow from two ingredients to three and then four. Chopped ingredients appear after six. Deadlines drop from 60 to 55 to 50 seconds. A failed order breaks the streak.

In a race each pair gets its own kitchen and the same recipe sequence. Difficulty increases at tickets 5 and 8. First to ten wins. At timeout compare deliveries, then fewer lost tickets. Equal results draw.

### Mechanic and Dispatcher / Механик и диспетчер

Use `/play duo mechanic`. Complete eight different panels in six minutes. The mechanic sees the instruments and operates the console. The dispatcher has the private manual. The two players switch roles after each success. Right-click to edit, use ↶ to undo or × to clear, then submit the entire panel with ✓. A wrong submission clears the input and locks the same panel for five seconds. The game gives no feedback on individual choices.

In a race the pairs solve identical panels independently. First to eight wins. At timeout compare solved panels, then fewer errors. Equal results draw.

Each stage draws two distinct panels from its three options. Layouts, parameters and target patterns change each match.

| Stage | Panels |
| --- | --- |
| 1 | **Priority** orders the six available letters by a longer list. **Mirror** reflects a bitmap along the specified direction. **Frequencies** tunes three decimal dials relative to a reference. |
| 2 | **Patch bay** joins two halves of a wiring diagram. **Load bank** matches both module count and total power. **Two masks** lights only the cells where the private grids differ. |
| 3 | **Maze** combines endpoints with a separate 5×5 map in up to twelve moves. **Conveyor** rotates overlapping triples of letters. **Pulses** records four values from a cycling clock. |
| 4 | **Matrix** uses letter rows and successive columns. **Relays** toggles a light and its horizontal and vertical neighbors. **Gears** moves coupled six-position dials. |

## Operations

`/duo start <mode> <players>` starts a match and `/duo stop` ends it. To start Persistent directly, use `/duo start bridges @a persistent`. Set the pre-game reading time with `/duo config countdownSeconds` (3–15, default 6). Queue settings live under `queues.duo.<mode>` in `config.yml`. The first startup upgrades the old two-player caps to unlimited (`maxPlayers: 0`) and marks the migration with `queues.duo.teamQueues`. Each winner gets three points. Draws, failed challenges, interrupted matches and tests give none. Leaving or disconnecting ends the match. Use `/duo points` for the shared standings.

Run `./gradlew checkDuo checkCut checkBridges checkHotline checkKitchen checkMechanic checkI18n` for focused checks.
