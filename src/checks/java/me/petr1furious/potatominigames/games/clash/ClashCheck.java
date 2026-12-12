package me.petr1furious.potatominigames.games.clash;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Deterministic JVM check suite verifying Clash Royale cards, decks, match state, arena geometry,
 * combat simulation, practice AI, localization, and plugin/config integration.
 */
public final class ClashCheck {
    private static final double EPS = 1e-6;
    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private static int checks;

    public static void main(String[] args) throws Exception {
        I18n.register();
        try {
            cardsAndLocalization();
            deckAndElixir();
            matchStateAndPhases();
            arenaRaycastAndRouting();
            simulationCombat();
            botDecisions();
            gameAndConfigIntegration();
            System.out.println("ClashCheck: " + checks + " checks passed");
        } finally {
            I18n.unregister();
        }
    }

    private static void cardsAndLocalization() {
        ClashCard[] cards = ClashCard.values();
        check(cards.length == 20, "expected exactly 20 Clash cards, got " + cards.length);

        int troops = 0;
        int buildings = 0;
        int spells = 0;
        Set<String> ids = new HashSet<>();

        for (ClashCard card : cards) {
            check(card.id() != null && !card.id().isBlank(), "card id must be non-blank: " + card);
            check(ids.add(card.id()), "duplicate card id: " + card.id());
            check(
                    card.cost() >= 2 && card.cost() <= 5,
                    "card cost must be in 2..5: " + card + " (" + card.cost() + ")");
            check(card.category() != null, "card category must be non-null: " + card);
            check(card.targetRule() != null, "card target rule must be non-null: " + card);
            check(card.icon() != null && card.icon() != Material.AIR, "card icon valid: " + card);
            check(card.unitStats() != null, "card unitStats must be non-null: " + card);

            check(ClashCard.fromId(card.id()) == card, "fromId roundtrip: " + card);
            check(
                    ClashCard.fromId(card.id().toUpperCase(Locale.ROOT).replace('_', '-')) == card,
                    "fromId normalizes case and hyphens: " + card);

            assertLocalized(card.titleKey());
            assertLocalized(card.descriptionKey());

            if (card.isTroop()) {
                troops++;
                check(card.count() >= 1, "troop count >= 1: " + card);
                check(card.hp() > 0.0, "troop HP > 0: " + card);
                check(card.damage() > 0.0, "troop damage > 0: " + card);
                check(card.moveSpeed() > 0.0, "troop moveSpeed > 0: " + card);
                check(card.range() > 0.0, "troop range > 0: " + card);
                check(card.hitIntervalTicks() > 0, "troop hitInterval > 0: " + card);
            } else if (card.isBuilding()) {
                buildings++;
                check(card.count() == 1, "building count == 1: " + card);
                check(card.hp() > 0.0, "building HP > 0: " + card);
                check(card.lifetimeSeconds() > 0, "building lifetime > 0: " + card);
                check(card.moveSpeed() == 0.0, "building moveSpeed == 0: " + card);
            } else if (card.isSpell()) {
                spells++;
                check(card.spellRadius() > 0.0, "spell radius > 0: " + card);
                if (card.isDamagingSpell()) {
                    close(
                            card.crownTowerDamageScale(),
                            0.3,
                            "damaging spell crown tower scale is 0.3: " + card);
                    close(
                            card.crownTowerDamage(),
                            card.damage() * 0.3,
                            "damaging spell crown tower damage: " + card);
                }
            }
        }

        check(
                troops == 12 && buildings == 3 && spells == 5,
                "expected 12 troops, 3 buildings, 5 spells");
        check(
                ClashCard.fromId(null) == null && ClashCard.fromId("unknown_card") == null,
                "fromId rejects null/unknown");
        check(
                ClashCard.HOG_RIDER.jumpsRiver() && ClashCard.HOG_RIDER.crossesRiverDirectly(),
                "Hog Rider jumps river");
        check(
                ClashCard.BABY_DRAGON.flying() && ClashCard.BABY_DRAGON.crossesRiverDirectly(),
                "Baby Dragon flies");
        check(ClashCard.MINIONS.flying() && ClashCard.MINIONS.count() == 3, "Minions fly in trio");
        check(ClashCard.SKELETON_ARMY.count() == 8, "Skeleton Army spawns 8 skeletons");
        check(ClashCard.GOBLIN_BARREL.count() == 3, "Goblin Barrel spawns 3 goblins");

        for (ClashTeam team : ClashTeam.values()) {
            assertLocalized(team.i18nKey());
            check(team.opposite().opposite() == team, "team opposite involutive: " + team);
        }
        check(
                ClashTeam.BLUE.sign() == -1 && ClashTeam.RED.sign() == 1,
                "team Z signs BLUE=-1, RED=+1");
    }

    private static void deckAndElixir() {
        ClashDeck.Preset[] presets = ClashDeck.Preset.values();
        check(presets.length == 4, "expected 4 preset decks");
        for (ClashDeck.Preset preset : presets) {
            check(preset.icon() != null, "preset icon non-null: " + preset);
            check(ClashDeck.isValidDeck(preset.cards()), "preset deck must be valid: " + preset);
            check(
                    EnumSet.copyOf(preset.cards()).size() == ClashDeck.DECK_SIZE,
                    "preset must have 8 distinct cards: " + preset);
            check(
                    preset.averageCost() >= 2.0 && preset.averageCost() <= 5.0,
                    "preset avg cost bounded: " + preset);
            assertLocalized(preset.titleKey());
            assertLocalized(preset.descriptionKey());
        }

        // Custom deck validation
        check(!ClashDeck.isValidDeck(null), "null deck rejected");
        check(!ClashDeck.isValidDeck(List.of()), "empty deck rejected");
        List<ClashCard> seven = ClashDeck.Preset.CLASSIC_BEATDOWN.cards().subList(0, 7);
        check(!ClashDeck.isValidDeck(seven), "7-card deck rejected");
        List<ClashCard> nine = new ArrayList<>(ClashDeck.Preset.CLASSIC_BEATDOWN.cards());
        nine.add(ClashCard.KNIGHT);
        check(!ClashDeck.isValidDeck(nine), "9-card deck rejected");
        List<ClashCard> dupes = new ArrayList<>(seven);
        dupes.add(seven.getFirst());
        check(!ClashDeck.isValidDeck(dupes), "duplicate-card deck rejected");
        List<ClashCard> withNull = new ArrayList<>(seven);
        withNull.add(null);
        check(!ClashDeck.isValidDeck(withNull), "null-element deck rejected");

        expectThrows(
                IllegalArgumentException.class,
                () -> ClashDeck.validateDeck(dupes),
                "validateDeck throws on dupes");

        List<ClashCard> custom =
                List.of(
                        ClashCard.KNIGHT,
                        ClashCard.ARCHERS,
                        ClashCard.GIANT,
                        ClashCard.MINI_PEKKA,
                        ClashCard.MUSKETEER,
                        ClashCard.VALKYRIE,
                        ClashCard.ZAP,
                        ClashCard.FIREBALL);
        check(ClashDeck.isValidDeck(custom), "valid 8-card custom deck accepted");

        // Hand, Next card, and strict FIFO cycle order (unshuffled constructor)
        ClashDeck deck = new ClashDeck(custom, 10.0);
        check(deck.hand().equals(custom.subList(0, 4)), "initial hand is first 4 cards");
        check(deck.nextCard() == custom.get(4), "initial next card is 5th card");
        check(deck.drawQueue().equals(custom.subList(4, 8)), "initial draw queue is last 4 cards");

        // Play slot 0 (KNIGHT, cost 3): MUSKETEER enters slot 0, KNIGHT goes to back of queue
        ClashCard played0 = deck.playSlot(0);
        check(played0 == ClashCard.KNIGHT, "playSlot(0) plays KNIGHT");
        close(deck.elixir(), 7.0, "playing cost-3 card reduces elixir from 10 to 7");
        check(deck.handCard(0) == ClashCard.MUSKETEER, "next card entered played slot 0");
        check(deck.nextCard() == ClashCard.VALKYRIE, "queue head advanced to VALKYRIE");
        check(
                deck.drawQueue().getLast() == ClashCard.KNIGHT,
                "played card appended to back of FIFO queue");

        // Refill elixir and play slots 1, 2, 3 -> KNIGHT should now be at head (nextCard)
        deck.addElixir(10.0);
        check(deck.playSlot(1) == ClashCard.ARCHERS, "playSlot(1) plays ARCHERS");
        deck.addElixir(10.0);
        check(deck.playSlot(2) == ClashCard.GIANT, "playSlot(2) plays GIANT");
        deck.addElixir(10.0);
        check(deck.playSlot(3) == ClashCard.MINI_PEKKA, "playSlot(3) plays MINI_PEKKA");
        check(deck.nextCard() == ClashCard.KNIGHT, "after 4 plays, first played card is nextCard");

        // 5th play draws KNIGHT back into hand
        deck.addElixir(10.0);
        check(deck.playSlot(0) == ClashCard.MUSKETEER, "5th play plays MUSKETEER");
        check(deck.handCard(0) == ClashCard.KNIGHT, "KNIGHT cycled back into hand on 5th play");

        // Unaffordable play leaves deck untouched
        ClashDeck poor = new ClashDeck(custom, 2.0);
        check(
                !poor.canAffordSlot(0) && poor.playSlot(0) == null,
                "cannot play cost-3 Knight with 2 Elixir");
        check(
                poor.handCard(0) == ClashCard.KNIGHT && poor.nextCard() == ClashCard.MUSKETEER,
                "failed play preserves hand/queue");
        close(poor.elixir(), 2.0, "failed play preserves elixir");

        // Elixir regeneration rates (1x, 2x, 3x) and cap at 10.0
        ClashDeck r1 = new ClashDeck(custom, 0.0);
        r1.regenerate(2.8, 1);
        close(r1.elixir(), 1.0, "1x elixir regenerates 1 per 2.8s");

        ClashDeck r2 = new ClashDeck(custom, 0.0);
        r2.regenerate(1.4, 2);
        close(r2.elixir(), 1.0, "2x elixir regenerates 1 per 1.4s");

        ClashDeck r3 = new ClashDeck(custom, 0.0);
        r3.regenerate(0.93, 3);
        close(r3.elixir(), 1.0, "3x elixir regenerates 1 per 0.93s");

        r3.regenerate(100.0, 3);
        close(r3.elixir(), 10.0, "elixir caps at 10.0");
        check(
                r3.wholeElixir() == 10 && r3.elixirProgress() == 0.0f,
                "wholeElixir=10 and progress=0.0 at cap");

        ClashDeck mid = new ClashDeck(custom, 4.75);
        check(
                mid.wholeElixir() == 4 && Math.abs(mid.elixirProgress() - 0.75f) < 1e-4f,
                "fractional elixir progress accurate");
    }

    private static void matchStateAndPhases() {
        ClashMatchState state = new ClashMatchState();
        check(state.towers().size() == 6, "match starts with 6 towers");
        for (ClashMatchState.TowerSlot slot : ClashMatchState.TowerSlot.values()) {
            ClashMatchState.TowerState t = state.tower(slot);
            check(t.alive() && !t.destroyed(), "tower starts alive: " + slot);
            if (slot.isKing()) {
                close(t.hp(), 4000.0, "King tower initial HP=4000: " + slot);
                check(!t.active(), "King tower starts dormant: " + slot);
            } else {
                close(t.hp(), 2400.0, "Princess tower initial HP=2400: " + slot);
                check(t.active(), "Princess tower starts active: " + slot);
            }
        }

        // Deploy zones & river exclusion
        check(
                state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, -10.0),
                "BLUE can deploy on own half");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, 0.0),
                "BLUE cannot deploy in river");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, -2.0),
                "river boundary excluded");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, 2.0),
                "opposite river boundary excluded");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, 6.0),
                "BLUE cannot deploy on locked enemy half");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, -19.5),
                "cannot deploy inside intact tower footprint");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, 25.0, -10.0),
                "cannot deploy outside arena");

        check(
                state.canDeploy(ClashTeam.RED, ClashCard.KNIGHT, 9.5, 10.0),
                "RED can deploy on own half");
        check(
                !state.canDeploy(ClashTeam.RED, ClashCard.KNIGHT, 9.5, -6.0),
                "RED cannot deploy on locked enemy half");

        // Spell global targeting
        check(
                state.canDeploy(ClashTeam.BLUE, ClashCard.FIREBALL, 0.0, 27.5),
                "spells can target enemy King Tower");
        check(state.canDeploy(ClashTeam.BLUE, ClashCard.ZAP, 0.0, 0.0), "spells can target river");
        check(
                state.canDeploy(ClashTeam.RED, ClashCard.GOBLIN_BARREL, -9.5, -19.5),
                "Goblin Barrel can target enemy Princess");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.FIREBALL, 0.0, 40.0),
                "spells still bounded to arena");

        // Pocket unlock & King activation on Princess loss
        check(
                !state.isLeftPocketUnlocked(ClashTeam.BLUE)
                        && !state.isRightPocketUnlocked(ClashTeam.BLUE),
                "pockets start locked");
        ClashMatchState.DamageResult leftFall =
                state.damageTower(ClashMatchState.TowerSlot.RED_LEFT, 2400.0);
        check(
                leftFall.towerDestroyed() && leftFall.kingActivated() && !leftFall.matchFinished(),
                "destroying RED_LEFT wakes RED_KING");
        check(state.crowns(ClashTeam.BLUE) == 1, "BLUE has 1 crown");
        check(state.isKingActive(ClashTeam.RED), "RED King is active after losing Princess tower");
        check(
                state.isLeftPocketUnlocked(ClashTeam.BLUE)
                        && !state.isRightPocketUnlocked(ClashTeam.BLUE),
                "left pocket unlocked, right still locked");
        check(
                state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -8.0, 8.0),
                "BLUE can deploy in unlocked left pocket");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, 8.0, 8.0),
                "BLUE cannot deploy in locked right pocket");
        check(
                !state.canDeploy(ClashTeam.BLUE, ClashCard.KNIGHT, -8.0, 15.0),
                "pocket depth capped at POCKET_MAX_Z");

        // King activation on direct damage (separate match)
        ClashMatchState directHit = new ClashMatchState();
        check(!directHit.isKingActive(ClashTeam.BLUE), "BLUE King starts dormant");
        ClashMatchState.DamageResult kingScratch =
                directHit.damageTower(ClashMatchState.TowerSlot.BLUE_KING, 50.0);
        check(
                kingScratch.kingActivated() && !kingScratch.towerDestroyed(),
                "direct hit activates dormant King");
        check(directHit.isKingActive(ClashTeam.BLUE), "BLUE King active after direct hit");

        // 3-crown instant win on King Tower destruction
        ClashMatchState.DamageResult kingFall =
                directHit.damageTower(ClashMatchState.TowerSlot.BLUE_KING, 5000.0);
        check(
                kingFall.towerDestroyed()
                        && kingFall.matchFinished()
                        && kingFall.winner() == ClashTeam.RED,
                "destroying BLUE_KING grants RED instant victory");
        check(
                directHit.crowns(ClashTeam.RED) == 3 && directHit.isFinished(),
                "King fall sets 3 crowns and finishes match");

        // Phase transitions: REGULAR -> DOUBLE_ELIXIR -> OVERTIME -> TRIPLE_OVERTIME -> sudden
        // death win
        ClashMatchState ot = new ClashMatchState(120, 60, 60);
        check(
                ot.phase() == ClashMatchState.Phase.REGULAR && ot.elixirMultiplier() == 1,
                "starts in REGULAR 1x");
        ClashMatchState.TickResult toDouble = ot.stepTime(120.0);
        check(
                toDouble.phaseChanged()
                        && ot.phase() == ClashMatchState.Phase.DOUBLE_ELIXIR
                        && ot.elixirMultiplier() == 2,
                "enters DOUBLE_ELIXIR 2x at 120s");
        ClashMatchState.TickResult toOvertime = ot.stepTime(60.0);
        check(
                toOvertime.phaseChanged()
                        && ot.phase() == ClashMatchState.Phase.OVERTIME
                        && ot.isSuddenDeath()
                        && ot.elixirMultiplier() == 2,
                "tied at 180s enters Sudden Death OVERTIME 2x");
        ClashMatchState.TickResult toTriple = ot.stepTime(30.0);
        check(
                toTriple.phaseChanged()
                        && ot.phase() == ClashMatchState.Phase.TRIPLE_OVERTIME
                        && ot.isSuddenDeath()
                        && ot.elixirMultiplier() == 3,
                "enters TRIPLE_OVERTIME 3x at 210s");
        ClashMatchState.DamageResult sdWin =
                ot.damageTower(ClashMatchState.TowerSlot.RED_RIGHT, 2400.0);
        check(
                sdWin.matchFinished() && sdWin.winner() == ClashTeam.BLUE && ot.isFinished(),
                "first crown in Sudden Death wins immediately");

        // Regulation win when leading crowns at 180s
        ClashMatchState regWin = new ClashMatchState(120, 60, 60);
        regWin.damageTower(ClashMatchState.TowerSlot.BLUE_LEFT, 2400.0);
        ClashMatchState.TickResult endReg = regWin.stepTime(180.0);
        check(
                endReg.matchFinished() && endReg.winner() == ClashTeam.RED && regWin.isFinished(),
                "crown leader wins at end of regulation without overtime");

        // Tiebreaker winner: RED_LEFT damaged to 1500 HP -> BLUE wins tiebreaker cleanly
        ClashMatchState tb = new ClashMatchState(120, 60, 60);
        tb.damageTower(ClashMatchState.TowerSlot.RED_LEFT, 900.0); // 1500 HP left
        tb.stepTime(240.0);
        check(
                tb.phase() == ClashMatchState.Phase.TIEBREAKER && tb.elixirMultiplier() == 0,
                "tied overtime enters TIEBREAKER");
        check(
                !tb.canDeploy(ClashTeam.BLUE, ClashCard.ZAP, 0.0, 0.0),
                "deployments blocked during TIEBREAKER");
        ClashMatchState.TickResult drainRes = tb.stepTime(10.0); // drains 2500 HP > 1500 HP
        check(
                drainRes.matchFinished()
                        && drainRes.winner() == ClashTeam.BLUE
                        && drainRes.tiebreakerDestroyed()
                                .contains(ClashMatchState.TowerSlot.RED_LEFT),
                "Tiebreaker drains lowest-HP tower first and awards BLUE victory");

        // Tiebreaker exact draw when all tower HPs are symmetric
        ClashMatchState drawTb = new ClashMatchState(120, 60, 60);
        drawTb.stepTime(240.0);
        ClashMatchState.TickResult drawRes = drawTb.stepTime(25.0);
        check(
                drawRes.matchFinished() && drawRes.winner() == null,
                "completely symmetric tiebreaker ends in draw");
    }

    private static void arenaRaycastAndRouting() {
        check(ClashArena.raycastArenaFloor(null) == null, "raycast(null) returns null");

        // Straight down from (3, 95, -12)
        Location down = new Location(null, 3.0, 95.0, -12.0, 0.0f, 90.0f);
        Location hitDown = ClashArena.raycastArenaFloor(down);
        check(hitDown != null, "looking straight down hits arena floor");
        close(hitDown.getX(), 3.0, "straight down X");
        close(hitDown.getY(), ClashArena.FLOOR_Y + 1.0, "straight down Y");
        close(hitDown.getZ(), -12.0, "straight down Z");

        // 45-degree pitch looking south (+Z, yaw=0) from (0, 91, -10): deltaY = -10 -> deltaZ = +10
        // -> z = 0
        Location angled = new Location(null, 0.0, ClashArena.FLOOR_Y + 11.0, -10.0, 0.0f, 45.0f);
        Location hitAngled = ClashArena.raycastArenaFloor(angled);
        check(hitAngled != null, "45-deg downward ray hits arena floor");
        close(hitAngled.getX(), 0.0, "45-deg X");
        close(hitAngled.getZ(), 0.0, "45-deg Z");

        // Extreme shallow downward ray clamps to arena boundary
        Location shallow = new Location(null, 0.0, ClashArena.FLOOR_Y + 11.0, -10.0, 0.0f, 1.0f);
        Location hitShallow = ClashArena.raycastArenaFloor(shallow);
        check(
                hitShallow != null
                        && ClashArena.isInArena(hitShallow.getX(), hitShallow.getZ())
                        && Math.abs(hitShallow.getZ() - ClashArena.HALF_Z) < 1e-6,
                "shallow ray clamps to arena edge");

        // Horizontal and upward rays return null
        check(
                ClashArena.raycastArenaFloor(new Location(null, 0.0, 95.0, 0.0, 0.0f, 0.0f))
                        == null,
                "horizontal ray returns null");
        check(
                ClashArena.raycastArenaFloor(new Location(null, 0.0, 95.0, 0.0, 0.0f, -30.0f))
                        == null,
                "upward ray returns null");

        // Bridge waypoint routing: ground troop crossing river funnels over nearest bridge
        ClashArena.Waypoint wpLeft = ClashArena.nextWaypoint(-4.0, -10.0, -9.5, 19.5, false);
        close(
                wpLeft.x(),
                ClashArena.LEFT_BRIDGE_X,
                "left-side ground troop routes to left bridge X");
        check(wpLeft.z() < 0.0, "ground troop aligns with bridge entrance on own bank first");

        ClashArena.Waypoint wpRight = ClashArena.nextWaypoint(5.0, -10.0, 9.5, 19.5, false);
        close(
                wpRight.x(),
                ClashArena.RIGHT_BRIDGE_X,
                "right-side ground troop routes to right bridge X");

        // Aligned with bridge mouth -> crosses straight across bridge
        ClashArena.Waypoint wpCross =
                ClashArena.nextWaypoint(ClashArena.LEFT_BRIDGE_X, -3.0, -9.5, 19.5, false);
        close(wpCross.x(), ClashArena.LEFT_BRIDGE_X, "aligned troop crosses straight along bridge");
        check(
                wpCross.z() > ClashArena.RIVER_HALF_Z,
                "aligned troop waypoint exits onto enemy bank");

        // Same-side ground troop walks straight to target
        ClashArena.Waypoint wpSame = ClashArena.nextWaypoint(-12.0, -15.0, 5.0, -8.0, false);
        close(wpSame.x(), 5.0, "same-side ground troop goes directly to target X");
        close(wpSame.z(), -8.0, "same-side ground troop goes directly to target Z");

        // Flying & Hog Rider cross river directly
        ClashArena.Waypoint wpAir = ClashArena.nextWaypoint(0.0, -10.0, 0.0, 19.5, true);
        close(wpAir.x(), 0.0, "flying/Hog Rider heads directly across river X");
        close(wpAir.z(), 19.5, "flying/Hog Rider heads directly across river Z");
    }

    private static void simulationCombat() {
        testDeployDelay();
        testBuildingsOnlyAndCannonPull();
        testGroundIgnoresFlying();
        testSplashDamage();
        testPrinceChargeAndZapReset();
        testInfernoRampAndZapReset();
        testTombstoneSpawnAndDeathSpawn();
        testFireballCrownTowerScaling();
        testFreezeStopsAttacks();
        testGoblinBarrel();
        testFullThreeCrownMatch();
    }

    private static void testDeployDelay() {
        ClashSimulation sim = new ClashSimulation(new ClashMatchState());
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, -10.0), "deploy Knight");
        ClashUnit knight = sim.units().getFirst();
        double startX = knight.x();
        double startZ = knight.z();
        check(
                knight.deployTicksRemaining() == 10 && knight.isDeploying(),
                "deploy starts with 10 ticks delay");
        for (int i = 0; i < 10; i++) {
            sim.step();
            close(knight.x(), startX, "Knight must not move X during deploy delay tick " + i);
            close(knight.z(), startZ, "Knight must not move Z during deploy delay tick " + i);
        }
        check(!knight.isDeploying(), "deploy delay finished after 10 ticks");
        sim.step();
        check(knight.z() > startZ, "Knight begins advancing on tick 11");
    }

    private static void testBuildingsOnlyAndCannonPull() {
        // Giant & Hog Rider ignore ground enemy troop and pull toward center Cannon
        for (ClashCard winCon : List.of(ClashCard.GIANT, ClashCard.HOG_RIDER)) {
            ClashSimulation sim = new ClashSimulation(new ClashMatchState());
            check(sim.deployCard(ClashTeam.BLUE, winCon, -9.5, -3.5), "deploy " + winCon);
            check(
                    sim.deployCard(ClashTeam.RED, ClashCard.KNIGHT, -9.5, 4.0),
                    "deploy defending Knight");
            check(
                    sim.deployCard(ClashTeam.RED, ClashCard.CANNON, -1.5, 8.0),
                    "deploy center Cannon");

            ClashUnit attacker = sim.units(ClashTeam.BLUE).getFirst();
            ClashUnit redKnight =
                    sim.units(ClashTeam.RED).stream()
                            .filter(u -> u.card() == ClashCard.KNIGHT)
                            .findFirst()
                            .orElseThrow();
            ClashUnit redCannon =
                    sim.units(ClashTeam.RED).stream()
                            .filter(u -> u.card() == ClashCard.CANNON)
                            .findFirst()
                            .orElseThrow();

            double knightStartHp = redKnight.hp();
            boolean pulledTowardCannon = false;
            boolean damagedCannon = false;
            double cannonStartHp = redCannon.hp();

            for (int tick = 0; tick < 80; tick++) {
                sim.step();
                if (attacker.x() > -6.0 && attacker.z() > 0.0) {
                    pulledTowardCannon = true;
                }
                if (redCannon.hp() < cannonStartHp - 100.0) {
                    // Beyond pure lifetime decay: attacker actually hit the Cannon
                    damagedCannon = true;
                }
            }

            close(redKnight.hp(), knightStartHp, winCon + " must never damage enemy ground troops");
            check(
                    pulledTowardCannon,
                    winCon
                            + " must be pulled toward center Cannon (pos="
                            + attacker.x()
                            + ","
                            + attacker.z()
                            + " hp="
                            + attacker.hp()
                            + " knight="
                            + redKnight.x()
                            + ","
                            + redKnight.z()
                            + " cannonHp="
                            + redCannon.hp()
                            + ")");
            check(damagedCannon, winCon + " must attack the pulling Cannon");
        }
    }

    private static void testGroundIgnoresFlying() {
        ClashSimulation sim = new ClashSimulation(new ClashMatchState());
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.KNIGHT, -9.5, -5.0), "deploy ground Knight");
        check(
                sim.deployCard(ClashTeam.RED, ClashCard.BABY_DRAGON, -9.5, 5.0),
                "deploy flying Baby Dragon");

        ClashUnit dragon = sim.units(ClashTeam.RED).getFirst();
        ClashUnit knight = sim.units(ClashTeam.BLUE).getFirst();
        double dragonStartHp = dragon.hp();

        for (int i = 0; i < 40; i++) {
            sim.step();
        }
        close(dragon.hp(), dragonStartHp, "ground-only Knight must not damage flying Baby Dragon");
        check(knight.hp() < knight.maxHp(), "flying Baby Dragon attacks ground Knight");

        // Verify ground-only melee also ignores Minions while Musketeer can hit Minions
        ClashSimulation airSim = new ClashSimulation(new ClashMatchState());
        check(
                airSim.deployCard(ClashTeam.BLUE, ClashCard.MUSKETEER, -9.5, -6.0),
                "deploy Musketeer");
        check(airSim.deployCard(ClashTeam.RED, ClashCard.MINIONS, -9.5, 4.0), "deploy Minions");
        for (int i = 0; i < 60; i++) {
            airSim.step();
        }
        check(
                airSim.units(ClashTeam.RED).size() < 3,
                "air-targeting Musketeer must kill flying Minions");
    }

    private static void testSplashDamage() {
        // Valkyrie 360 splash vs Skeleton Army
        ClashSimulation valkSim = new ClashSimulation(new ClashMatchState());
        check(
                valkSim.deployCard(ClashTeam.BLUE, ClashCard.VALKYRIE, -9.5, -4.0),
                "deploy Valkyrie");
        check(
                valkSim.deployCard(ClashTeam.RED, ClashCard.SKELETON_ARMY, -9.5, 4.0),
                "deploy Skeleton Army");
        for (int i = 0; i < 55; i++) {
            valkSim.step();
        }
        check(
                valkSim.units(ClashTeam.RED).size() <= 2,
                "Valkyrie 360 splash clears Skeleton Army swarm (remaining="
                        + valkSim.units(ClashTeam.RED).size()
                        + ")");

        // Wizard ranged splash vs Skeleton Army
        ClashSimulation wizSim = new ClashSimulation(new ClashMatchState());
        check(wizSim.deployCard(ClashTeam.BLUE, ClashCard.WIZARD, -9.5, -8.0), "deploy Wizard");
        check(
                wizSim.deployCard(ClashTeam.RED, ClashCard.SKELETON_ARMY, -9.5, 4.0),
                "deploy Skeleton Army");
        for (int i = 0; i < 50; i++) {
            wizSim.step();
        }
        check(
                wizSim.units(ClashTeam.RED).size() <= 2,
                "Wizard ranged splash clears Skeleton Army swarm (remaining="
                        + wizSim.units(ClashTeam.RED).size()
                        + ")");
    }

    private static void testPrinceChargeAndZapReset() {
        ClashSimulation sim = new ClashSimulation(new ClashMatchState());
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.PRINCE, -9.5, -24.0),
                "deploy Prince far back");
        ClashUnit prince = sim.units().getFirst();

        // Advance past 10-tick deploy + 30-tick run to reach full charge
        for (int i = 0; i < 42; i++) {
            sim.step();
        }
        check(prince.isCharged(), "Prince reaches charged state after 3.0s running");

        // Zap stuns Prince and resets charge to 0
        check(
                sim.deployCard(ClashTeam.RED, ClashCard.ZAP, prince.x(), prince.z()),
                "RED Zaps charged Prince");
        check(prince.isStunned(), "Zap stuns Prince");
        check(!prince.isCharged() && prince.chargeTicks() == 0, "Zap resets Prince charge");

        // Now verify Prince deals 2x damage on charged impact against enemy Giant
        ClashSimulation chargeSim = new ClashSimulation(new ClashMatchState());
        check(chargeSim.deployCard(ClashTeam.BLUE, ClashCard.PRINCE, -9.5, -25.0), "deploy Prince");
        ClashUnit p2 = chargeSim.units().getFirst();
        for (int i = 0; i < 42; i++) {
            chargeSim.step();
        }
        check(p2.isCharged(), "Prince charged before target spawns");

        // Spawn Giant ahead of Prince and track first charged attack event
        check(chargeSim.deployCard(ClashTeam.RED, ClashCard.GIANT, -9.5, 4.0), "deploy Giant");
        ClashUnit giant = chargeSim.units(ClashTeam.RED).getFirst();
        double[] firstHitDamage = {0.0};
        boolean[] sawChargedAttack = {false};
        ClashSimulation.Events observer =
                new ClashSimulation.Events() {
                    @Override
                    public void onUnitAttacked(
                            ClashUnit attacker,
                            double tx,
                            double ty,
                            double tz,
                            boolean ranged,
                            boolean charged,
                            int infernoStage) {
                        if (attacker.id() == p2.id() && charged) {
                            sawChargedAttack[0] = true;
                        }
                    }

                    @Override
                    public void onUnitDamaged(ClashUnit unit, double damage) {
                        if (unit.id() == giant.id() && firstHitDamage[0] == 0.0) {
                            firstHitDamage[0] = damage;
                        }
                    }
                };
        for (int i = 0; i < 80 && !sawChargedAttack[0]; i++) {
            chargeSim.step(observer);
        }
        check(sawChargedAttack[0], "Prince executes charged impact");
        close(
                firstHitDamage[0],
                ClashCard.PRINCE.damage() * ClashCard.PRINCE_CHARGE_DAMAGE_MULTIPLIER,
                "Prince charged impact deals 2x damage (650)");
        check(!p2.isCharged(), "Prince charge resets after impact");
    }

    private static void testInfernoRampAndZapReset() {
        ClashSimulation sim = new ClashSimulation(new ClashMatchState());
        check(
                sim.deployCard(ClashTeam.RED, ClashCard.INFERNO_TOWER, -9.5, 6.0),
                "deploy Inferno Tower");
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.GIANT, -9.5, -3.5), "deploy Giant in range");

        ClashUnit inferno = sim.units(ClashTeam.RED).getFirst();
        int maxStageSeen = 1;
        for (int i = 0; i < 65; i++) {
            sim.step();
            maxStageSeen = Math.max(maxStageSeen, inferno.infernoStage());
        }
        check(
                maxStageSeen == 3,
                "Inferno Tower ramps to stage 3 on Giant (maxStage=" + maxStageSeen + ")");
        check(inferno.infernoStage() >= 2, "Inferno Tower currently ramped before Zap");

        // BLUE Zaps RED Inferno Tower -> resets ramp to stage 1
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.ZAP, inferno.x(), inferno.z()),
                "BLUE Zaps Inferno Tower");
        check(inferno.isStunned(), "Zap stuns Inferno Tower");
        check(
                inferno.infernoRampTicks() == 0 && inferno.infernoStage() == 1,
                "Zap resets Inferno Tower ramp back to stage 1");
    }

    private static void testTombstoneSpawnAndDeathSpawn() {
        ClashSimulation sim = new ClashSimulation(new ClashMatchState());
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.TOMBSTONE, 0.0, -10.0), "deploy Tombstone");
        ClashUnit tomb = sim.units().getFirst();

        // 10 ticks deploy + 35 ticks spawn interval -> 1 skeleton spawned
        for (int i = 0; i < 46; i++) {
            sim.step();
        }
        long periodicSkeles =
                sim.units(ClashTeam.BLUE).stream()
                        .filter(u -> !u.isBuilding() && u.card() == ClashCard.SKELETON_ARMY)
                        .count();
        check(
                periodicSkeles >= 1,
                "Tombstone spawns skeleton after 3.5s (got " + periodicSkeles + ")");

        // Kill Tombstone with Fireball -> must death-spawn 3 fresh skeletons via onUnitSpawned
        int[] deathSpawns = {0};
        ClashSimulation.Events observer =
                new ClashSimulation.Events() {
                    @Override
                    public void onUnitSpawned(ClashUnit unit) {
                        if (unit.team() == ClashTeam.BLUE
                                && !unit.isBuilding()
                                && unit.card() == ClashCard.SKELETON_ARMY) {
                            deathSpawns[0]++;
                        }
                    }
                };
        check(
                sim.deployCard(ClashTeam.RED, ClashCard.FIREBALL, tomb.x(), tomb.z(), observer),
                "RED Fireballs Tombstone");
        for (int i = 0; i < ClashCard.FIREBALL.travelTicks() + 1; i++) {
            sim.step(observer);
        }
        check(!tomb.isAlive(), "Fireball destroys Tombstone");
        check(
                deathSpawns[0] == ClashCard.TOMBSTONE_DEATH_SPAWN_COUNT,
                "Tombstone death-spawns 3 skeletons on destruction (got " + deathSpawns[0] + ")");
    }

    private static void testFireballCrownTowerScaling() {
        ClashMatchState state = new ClashMatchState();
        ClashSimulation sim = new ClashSimulation(state);
        ClashMatchState.TowerSlot target = ClashMatchState.TowerSlot.RED_LEFT;
        double startHp = state.tower(target).hp();

        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.FIREBALL, target.x(), target.z()),
                "cast Fireball on RED_LEFT");
        check(sim.pendingSpells().size() == 1, "Fireball is in-flight for 7 ticks");
        for (int i = 0; i < ClashCard.FIREBALL.travelTicks() - 1; i++) {
            sim.step();
            close(
                    state.tower(target).hp(),
                    startHp,
                    "Fireball must not damage tower before impact tick");
        }
        sim.step();
        close(
                startHp - state.tower(target).hp(),
                ClashCard.FIREBALL.damage() * 0.3,
                "Fireball deals exactly 0.3x damage (171.6) to Crown Tower");
    }

    private static void testFreezeStopsAttacks() {
        ClashMatchState state = new ClashMatchState();
        ClashSimulation sim = new ClashSimulation(state);
        // Place RED Knight and BLUE Knight face-to-face across river after moving close
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.MUSKETEER, -9.5, -5.0),
                "deploy BLUE Musketeer");
        check(
                sim.deployCard(ClashTeam.RED, ClashCard.MUSKETEER, -9.5, 5.0),
                "deploy RED Musketeer");
        // Advance through deploy delay
        for (int i = 0; i < 10; i++) {
            sim.step();
        }
        ClashUnit blueMusk = sim.units(ClashTeam.BLUE).getFirst();
        ClashUnit redMusk = sim.units(ClashTeam.RED).getFirst();

        // Freeze RED Musketeer
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.FREEZE, redMusk.x(), redMusk.z()),
                "BLUE Freezes RED Musketeer");
        check(
                redMusk.isFrozen() && redMusk.freezeTicks() == 35,
                "RED Musketeer frozen for 35 ticks");
        double blueHpBefore = blueMusk.hp();
        double redXBefore = redMusk.x();
        double redZBefore = redMusk.z();

        // Step 20 ticks while frozen: RED Musketeer cannot move or damage BLUE Musketeer
        for (int i = 0; i < 20; i++) {
            sim.step();
        }
        close(blueMusk.hp(), blueHpBefore, "frozen enemy unit must not attack");
        close(redMusk.x(), redXBefore, "frozen enemy unit must not move X");
        close(redMusk.z(), redZBefore, "frozen enemy unit must not move Z");
        check(
                redMusk.hp() < redMusk.maxHp(),
                "unfrozen BLUE Musketeer continues damaging frozen enemy");

        // Verify Freeze also freezes enemy Princess Tower
        ClashMatchState.TowerSlot redLeft = ClashMatchState.TowerSlot.RED_LEFT;
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.FREEZE, redLeft.x(), redLeft.z()),
                "BLUE Freezes RED_LEFT tower");
        check(sim.isTowerFrozen(redLeft), "RED_LEFT tower is marked frozen");
    }

    private static void testGoblinBarrel() {
        ClashMatchState state = new ClashMatchState();
        ClashSimulation sim = new ClashSimulation(state);
        ClashMatchState.TowerSlot redRight = ClashMatchState.TowerSlot.RED_RIGHT;
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.GOBLIN_BARREL, redRight.x(), redRight.z()),
                "cast Goblin Barrel on RED_RIGHT");
        check(sim.units(ClashTeam.BLUE).isEmpty(), "goblins do not spawn until barrel lands");

        for (int i = 0; i < ClashCard.GOBLIN_BARREL.travelTicks(); i++) {
            sim.step();
        }
        List<ClashUnit> goblins = sim.units(ClashTeam.BLUE);
        check(goblins.size() == 3, "Goblin Barrel spawns 3 Goblins on impact");
        for (ClashUnit g : goblins) {
            check(g.isGoblin(), "spawned unit is marked as Goblin");
        }
        double hpBefore = state.tower(redRight).hp();
        for (int i = 0; i < 30; i++) {
            sim.step();
        }
        check(
                state.tower(redRight).hp() < hpBefore,
                "Barrel Goblins deal damage to enemy Princess Tower");
    }

    private static void testFullThreeCrownMatch() {
        ClashMatchState state = new ClashMatchState();
        ClashSimulation sim = new ClashSimulation(state);
        // Unopposed Blue beatdown push takes Princess then King Tower cleanly for 3 crowns
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.GIANT, -9.5, -6.0), "deploy Giant");
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.PRINCE, -9.5, -10.0), "deploy Prince");
        check(sim.deployCard(ClashTeam.BLUE, ClashCard.WIZARD, -9.5, -12.0), "deploy Wizard");
        check(
                sim.deployCard(ClashTeam.BLUE, ClashCard.MINI_PEKKA, -9.5, -8.0),
                "deploy Mini PEKKA");

        int ticks = 0;
        while (!state.isFinished() && ticks < 800) {
            if (ticks == 120) {
                sim.deployCard(ClashTeam.BLUE, ClashCard.GIANT, -9.5, -5.0);
                sim.deployCard(ClashTeam.BLUE, ClashCard.MUSKETEER, -9.5, -8.0);
            }
            sim.step();
            ticks++;
        }
        check(state.isFinished(), "full push simulation must finish cleanly (ticks=" + ticks + ")");
        check(state.winner() == ClashTeam.BLUE, "BLUE wins full push simulation");
        check(state.crowns(ClashTeam.BLUE) == 3, "BLUE achieves 3-crown victory");
        check(
                state.tower(ClashMatchState.TowerSlot.RED_KING).destroyed(),
                "RED King Tower destroyed");
    }

    private static void botDecisions() {
        ClashMatchState state = new ClashMatchState();
        ClashSimulation sim = new ClashSimulation(state);
        ClashBot redBot =
                new ClashBot(
                        ClashTeam.RED, ClashDeck.Preset.CLASSIC_BEATDOWN, 5.0, new Random(42L));
        ClashBot blueBot =
                new ClashBot(ClashTeam.BLUE, ClashDeck.Preset.HOG_CYCLE, 5.0, new Random(99L));

        int redPlays = 0;
        int bluePlays = 0;

        for (int tick = 0; tick < 600 && !state.isFinished(); tick++) {
            List<ClashBot.Threat> threats = sim.threats();
            ClashBot.Decision bDec = blueBot.tick(state, threats, ClashSimulation.TICK_SECONDS);
            if (bDec != null) {
                bluePlays++;
                check(
                        state.canDeploy(ClashTeam.BLUE, bDec.card(), bDec.x(), bDec.z()),
                        "blueBot decision must be in legal deploy zone: " + bDec);
                check(
                        blueBot.deck().elixir() >= -1e-9
                                && blueBot.deck().elixir() <= ClashDeck.MAX_ELIXIR + 1e-9,
                        "blueBot elixir stays in [0, 10]");
                check(
                        sim.deployCard(ClashTeam.BLUE, bDec.card(), bDec.x(), bDec.z()),
                        "blueBot decision deploys cleanly");
            }

            ClashBot.Decision rDec =
                    redBot.tick(state, sim.threats(), ClashSimulation.TICK_SECONDS);
            if (rDec != null) {
                redPlays++;
                check(
                        state.canDeploy(ClashTeam.RED, rDec.card(), rDec.x(), rDec.z()),
                        "redBot decision must be in legal deploy zone: " + rDec);
                check(
                        redBot.deck().elixir() >= -1e-9
                                && redBot.deck().elixir() <= ClashDeck.MAX_ELIXIR + 1e-9,
                        "redBot elixir stays in [0, 10]");
                check(
                        sim.deployCard(ClashTeam.RED, rDec.card(), rDec.x(), rDec.z()),
                        "redBot decision deploys cleanly");
            }
            sim.step();
        }

        check(
                bluePlays >= 5 && redPlays >= 5,
                "both bots actively play legal cards (blue="
                        + bluePlays
                        + ", red="
                        + redPlays
                        + ")");
    }

    @SuppressWarnings("unchecked")
    private static void gameAndConfigIntegration() throws Exception {
        // Verify games/clash.yml resource loads with expected defaults
        YamlConfiguration clashYml = loadResourceYaml("games/clash.yml");
        check(clashYml.getInt("regularSeconds") == 120, "games/clash.yml regularSeconds=120");
        check(
                clashYml.getInt("doubleElixirSeconds") == 60,
                "games/clash.yml doubleElixirSeconds=60");
        check(clashYml.getInt("overtimeSeconds") == 60, "games/clash.yml overtimeSeconds=60");
        check(clashYml.getInt("deckPickSeconds") == 15, "games/clash.yml deckPickSeconds=15");
        check(clashYml.getInt("startingElixir") == 5, "games/clash.yml startingElixir=5");

        // Bind ClashConfig & ClashGame via ConfigRegistry using the real clash.yml
        ConfigRegistry configs = new ConfigRegistry(null);
        Field filesField = ConfigRegistry.class.getDeclaredField("files");
        filesField.setAccessible(true);
        ((Map<String, YamlConfiguration>) filesField.get(configs)).put("games/clash.yml", clashYml);

        ClashGame game = new ClashGame(configs);
        check("clash".equals(game.id()), "ClashGame id is 'clash'");
        check(game.modes().equals(List.of("1v1", "2v2")), "ClashGame modes are [1v1, 2v2]");
        check(game.showModes(), "ClashGame showModes is true");
        check(game.minPlayers("1v1") == 2 && game.maxPlayers("1v1") == 2, "1v1 min/max=2/2");
        check(game.minPlayers("2v2") == 4 && game.maxPlayers("2v2") == 4, "2v2 min/max=4/4");
        check(game.usesTeams(), "ClashGame uses teams");
        check(
                game.teamColors("1v1").equals(List.of(TeamColor.BLUE, TeamColor.RED)),
                "ClashGame team colors are BLUE and RED");
        check(
                game.icon() != null && game.icon("1v1") != null && game.icon("2v2") != null,
                "ClashGame icons non-null");
        check(
                !I18n.plain(game.displayName(), Locale.US).isBlank(),
                "ClashGame displayName renders");
        check(
                !I18n.plain(game.modeTitle("1v1"), Locale.US).isBlank(),
                "ClashGame 1v1 title renders");
        check(
                !I18n.plain(game.modeTitle("2v2"), Locale.US).isBlank(),
                "ClashGame 2v2 title renders");
        check(!I18n.plain(game.description("1v1"), RU).isBlank(), "ClashGame 1v1 RU desc renders");
        check(!I18n.plain(game.description("2v2"), RU).isBlank(), "ClashGame 2v2 RU desc renders");

        // Verify config.yml queue entries
        YamlConfiguration mainConfig = loadResourceYaml("config.yml");
        ConfigurationSection q1v1 = mainConfig.getConfigurationSection("queues.clash.1v1");
        ConfigurationSection q2v2 = mainConfig.getConfigurationSection("queues.clash.2v2");
        check(
                q1v1 != null
                        && q1v1.getBoolean("enabled")
                        && q1v1.getInt("minPlayers") == 2
                        && q1v1.getInt("maxPlayers") == 2,
                "config.yml defines queues.clash.1v1 (2/2 enabled)");
        check(
                q2v2 != null
                        && q2v2.getBoolean("enabled")
                        && q2v2.getInt("minPlayers") == 4
                        && q2v2.getInt("maxPlayers") == 4,
                "config.yml defines queues.clash.2v2 (4/4 enabled)");

        // Verify PotatoMinigamesPlugin registers ClashGame
        Path pluginSource =
                Path.of("src/main/java/me/petr1furious/potatominigames/PotatoMinigamesPlugin.java");
        check(Files.isRegularFile(pluginSource), "PotatoMinigamesPlugin.java exists");
        String source = Files.readString(pluginSource, StandardCharsets.UTF_8);
        check(
                source.contains("sessions.registerGame(new ClashGame(configs))"),
                "PotatoMinigamesPlugin registers ClashGame");
    }

    private static YamlConfiguration loadResourceYaml(String path) throws IOException {
        try (InputStream in = ClashCheck.class.getClassLoader().getResourceAsStream(path)) {
            check(in != null, "resource missing on classpath: " + path);
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static void assertLocalized(String key) {
        check(I18n.has(key), "missing i18n key: " + key);
        String en = I18n.plain(I18n.tr(key), Locale.US);
        String ru = I18n.plain(I18n.tr(key), RU);
        check(!en.isBlank() && !en.contains(key), "EN translation invalid for " + key + ": " + en);
        check(!ru.isBlank() && !ru.contains(key), "RU translation invalid for " + key + ": " + ru);
        check(hasCyrillic(ru), "RU translation should contain Cyrillic for " + key + ": " + ru);
    }

    private static boolean hasCyrillic(String text) {
        return text.codePoints()
                .anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.CYRILLIC);
    }

    private static void expectThrows(
            Class<? extends Throwable> type, Runnable action, String label) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) {
                checks++;
                return;
            }
            throw new AssertionError(label + " (threw " + thrown + ")", thrown);
        }
        throw new AssertionError(label + " (did not throw " + type.getSimpleName() + ")");
    }

    private static void close(double actual, double expected, String label) {
        check(
                Math.abs(actual - expected) <= EPS,
                label + " (expected " + expected + ", got " + actual + ")");
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}
