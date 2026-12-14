# Arcade for 2 or 4

Open **Arcade** from the lobby compass or use `/play duo`. Select a game, then **2 players** for a duel or cooperative challenge, or **4 players** for a 2v2 match. The command IDs below start two-player queues. Append `_4` to a mode ID for 2v2, for example `/play duo kitchen_4`. Pick a team or let the server balance the pairs. During 2v2 only your teammate receives your in-game chat. The arenas use temporary worlds and require no map downloads.

In 2v2, Cut Off teammates share territory and may cross each other’s trails safely. Each runner can be cut independently. Bridges teammates share goals and cannot knock each other back. In Hot Line each rider has their own line and boosts. All trails are obstacles. A pair stays in the heat while either rider survives.

## Duels

- **Cut Off / Подрезка** — `/play duo cut`. Leave your color and return to claim the trail and newly enclosed space on a 35×35 board. Cross a rival’s open trail to send them home and erase that trail. Your own trail is safe. A simultaneous cut or collision on neutral ground sends both runners home. Each controlled tile is worth one point. Seven gold sites add 15 points apiece while held. Their locations are mirrored and vary between matches. Each base has a protected 3×3 center. Highest score after 120 seconds wins.
- **Bridges / Мосты** — `/play duo bridges`. Jump into the glowing pit under the opposite arch five times. Hits push without damage, sprinting increases knockback. Build between the islands up to four blocks above the bridge. Shears can cut either color of placed wool. A fall restores your position and 24 wool. Goals reset all players and clear the span, rotating between three layouts with a two-second pause. Simultaneous goals give neither player a point. The leader wins at five minutes.
- **Hot Line / Горячая линия** — `/play duo hotline`. Ride your line at ground level. Look toward the next direction to turn automatically at the next grid cell. Reversals are ignored. Look down at least 65° to dash two cells, then return to 40° or less to rearm. Each rider gets two dashes per heat. Your trail forms a two-block-high wall of colored glass panes. Both cells must be free. Avoid the rim, mirrored obstacles and both trails. Movement speeds up at 10 and 20 seconds. Losing both sides in the same step replays the heat. First to three wins or highest score after 150 seconds.

## Co-op

Use chat or voice to exchange information. The game never forwards codes, recipes or selected answers to your teammate.

### Kitchen / Кухня

Use `/play duo kitchen`. Serve ten dishes in four minutes. Each chef sees **only the other chef’s recipe**. Call out the ticket color, ingredients in order and whether to chop each one. Vegetables and mushrooms are on one side, meat and fish on the other.

- Each barrel shows the ingredient name on its front and an icon above the lid. Right-click a barrel for a whole item. To chop it, right-click the cutting board under the shears between the two stoves. Taking a new item replaces your current one.
- Right-click the matching central stove to add the ingredient. Before cooking, sneak and right-click with an empty hand to undo your last addition.
- When both portions are full, the batch cooks for four seconds. The stove accepts ingredients without checking individual steps. An incorrect batch loses the entire ticket.
- Either chef can collect the meal within twelve seconds. Right-click the counter under the matching bell to serve before the ticket expires.

The second stove opens after the first delivery or 25 seconds. After three and six deliveries, new tickets grow from two ingredients to three and then four. Chopped ingredients appear after six. Deadlines drop from 60 to 55 to 50 seconds. A failed order breaks the streak.

In 2v2 each pair gets its own kitchen and the same recipe sequence. Difficulty increases at tickets 5 and 8. First to ten wins. At timeout compare deliveries, then fewer lost tickets. Equal results draw.

### Mechanic and Dispatcher / Механик и диспетчер

Use `/play duo mechanic`. Complete eight different panels in six minutes. The mechanic sees the instruments and operates the console. The dispatcher has the private manual. The two players switch roles after each success. Right-click to edit, use ↶ to undo or × to clear, then submit the entire panel with ✓. A wrong submission clears the input and locks the same panel for five seconds. The game gives no feedback on individual choices.

In 2v2 the pairs solve identical panels independently. First to eight wins. At timeout compare solved panels, then fewer errors. Equal results draw.

Each stage draws two distinct panels from its three options. Layouts, parameters and target patterns change each match.

| Stage | Panels |
| --- | --- |
| 1 | **Priority** orders the six available letters by a longer list. **Mirror** reflects a bitmap along the specified direction. **Frequencies** tunes three decimal dials relative to a reference. |
| 2 | **Patch bay** joins two halves of a wiring diagram. **Load bank** matches both module count and total power. **Two masks** lights only the cells where the private grids differ. |
| 3 | **Maze** combines endpoints with a separate 5×5 map in up to twelve moves. **Conveyor** rotates overlapping triples of letters. **Pulses** records four values from a cycling clock. |
| 4 | **Matrix** uses letter rows and successive columns. **Relays** toggles a light and its horizontal and vertical neighbors. **Gears** moves coupled six-position dials. |

## Operations

`/duo start <mode> <players>` needs exactly two players or four for a `_4` mode. `/duo stop` ends a match. The pre-game reading time is `/duo config countdownSeconds` (3–15, default 6). Queue settings live under `queues.duo.<mode>` in `config.yml`. Keep both limits at 2 or both at 4 for `_4` modes. Both members of a winning pair receive three points each. A duel win gives three points, a successful cooperative match gives three to each player. Draws, failed challenges, interrupted matches and tests give none. Leaving or disconnecting ends the match. Use `/duo points` for the shared standings.

Run `./gradlew checkDuo checkCut checkBridges checkHotline checkKitchen checkMechanic checkI18n` for focused checks.
