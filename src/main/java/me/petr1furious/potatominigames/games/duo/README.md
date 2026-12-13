# For Two / На двоих

Use the lobby compass → **For Two** → **Duels** or **Co-op**, or run `/play duo` to open the same menu. This category runs independently of Party. Each mode starts with exactly two players. Overflow players spectate. All five arenas are generated in disposable worlds and require no map downloads.

## Duels

- **Cut Off / Подрезка** — `/play duo cut`. Leave your color and return to claim the trail and newly enclosed space on a 35×35 board. Cross a rival’s open trail to send them home and erase that trail. Your own trail is safe. A simultaneous cut or collision on neutral ground sends both runners home. Each controlled tile is worth one point. Seven gold sites add 15 points apiece while held. Their locations are mirrored and vary between matches. Each base has a protected 3×3 center. Highest score after 120 seconds wins.
- **Bridges / Мосты** — `/play duo bridges`. Jump into the glowing pit under the opposite arch five times. Hits push without damage, sprinting increases knockback. Build between the islands up to four blocks above the bridge. Shears can cut either color of placed wool. A fall restores your position and 24 wool. Goals reset both players and clear the span, rotating between three layouts with a two-second pause. Simultaneous goals give neither player a point. The leader wins at five minutes.
- **Hot Line / Горячая линия** — `/play duo hotline`. Look down at the board. Your line starts at the bottom of your view and advances automatically. Tap movement keys to turn relative to your screen. Reversals are ignored. Tap sneak for a two-cell dash twice per heat. Both cells must be free. Avoid the rim, mirrored obstacles and both trails. Movement speeds up at 10 and 20 seconds. A double crash replays the heat. First to three wins or highest score after 150 seconds.

## Co-op

- **Kitchen / Кухня** — `/play duo kitchen`. Serve ten orders in 180 seconds. One cook supplies vegetables and the other supplies meat or fish. Right-click a pictured pantry to take or replace an ingredient. Right-click the matching blue or orange stove to add it. Each cook sees their own shopping list. After three seconds either cook can take the meal and deliver it to the matching end counter. The second stove opens after one delivery or 20 seconds. Orders get larger after three and six deliveries. Deadlines shrink from 40 to 32 to 25 seconds. Meals burn after ten seconds on the stove. A miss breaks your streak. Keep playing after ten dishes for the best total and streak.
- **Mechanic and Dispatcher / Механик и диспетчер** — `/play duo mechanic`. Activate six panels in four minutes. The mechanic sees a letter code. The dispatcher sees a three-row table. For each successive letter, read that row in the highlighted column and tell the mechanic which numbered pad to right-click. For example, ABC uses row A in the first column, B in the second and C in the third. The final two panels reverse the column order. A mistake resets only this panel and locks input for two seconds. Roles swap after each panel. To play without voice or chat, the mechanic right-clicks the note block below the keypad to send the code and the dispatcher right-clicks a number to relay it.

## Operations

`/duo start <mode> <players>` needs a pair, including in practice. `/duo stop` ends a match. The pre-game reading time is `/duo config countdownSeconds` (3–15, default 6). Queue settings live under `queues.duo.<mode>` in `config.yml`. Keep both player limits at 2. A duel win gives three points, a successful cooperative match gives three to each player. Draws, failed challenges, interrupted matches and tests give none. Leaving or disconnecting ends the match. Use `/duo points` for the shared standings.

Run `./gradlew checkDuo checkCut checkBridges checkHotline checkKitchen checkMechanic checkI18n` for focused checks.
