package me.petr1furious.potatominigames.games.clash;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Practice AI commander for solo Clash Royale matches. Owns a real {@link ClashDeck}, regenerates
 * Elixir according to match phase, reacts to lane threats, casts spells, builds pushes, and only
 * plays legal cards within its Elixir budget and deploy zones.
 */
final class ClashBot {
    private static final double DEFENSIVE_COOLDOWN_SECONDS = 0.8;
    private static final double PROACTIVE_COOLDOWN_SECONDS = 1.6;
    private static final double TANK_HP_THRESHOLD = 1100.0;
    private static final int SWARM_COUNT_THRESHOLD = 3;

    /** Lightweight snapshot of an active unit or building on the field. */
    record Threat(
            ClashTeam team,
            ClashCard card,
            double x,
            double z,
            double hp,
            boolean flying,
            boolean building) {}

    /** A legal card play already charged against the bot's {@link ClashDeck}. */
    record Decision(int slot, ClashCard card, double x, double z) {}

    private final ClashTeam team;
    private final ClashDeck deck;
    private final Random random;
    private double thinkCooldownSeconds = 1.0;

    ClashBot(ClashTeam team, ClashDeck deck, Random random) {
        this.team = Objects.requireNonNull(team, "team");
        this.deck = Objects.requireNonNull(deck, "deck");
        this.random = Objects.requireNonNull(random, "random");
    }

    ClashBot(ClashTeam team, ClashDeck.Preset preset, double startingElixir, Random random) {
        this(
                team,
                new ClashDeck(
                        Objects.requireNonNull(preset, "preset"),
                        startingElixir,
                        Objects.requireNonNull(random, "random")),
                random);
    }

    ClashTeam team() {
        return team;
    }

    ClashDeck deck() {
        return deck;
    }

    /**
     * Advances the bot's Elixir and returns a legal {@link Decision} (already played from {@link
     * #deck()}) if the bot chooses to act this step, or {@code null} otherwise.
     */
    Decision tick(ClashMatchState state, List<Threat> fieldUnits, double deltaSeconds) {
        Objects.requireNonNull(state, "state");
        List<Threat> units = fieldUnits == null ? List.of() : fieldUnits;
        if (deltaSeconds > 0.0) {
            deck.regenerate(deltaSeconds, state.elixirMultiplier());
        }
        if (state.isFinished() || state.phase() == ClashMatchState.Phase.TIEBREAKER) {
            return null;
        }
        thinkCooldownSeconds = Math.max(0.0, thinkCooldownSeconds - Math.max(0.0, deltaSeconds));
        if (thinkCooldownSeconds > 1e-9) {
            return null;
        }

        // 1. Check for a spell finish on a low-HP enemy tower.
        Decision spellFinish = trySpellFinish(state);
        if (spellFinish != null) {
            thinkCooldownSeconds = DEFENSIVE_COOLDOWN_SECONDS;
            return spellFinish;
        }

        // 2. Analyze incoming enemy threats in left and right lanes.
        List<Threat> leftEnemies = new ArrayList<>();
        List<Threat> rightEnemies = new ArrayList<>();
        List<Threat> friendlyTanks = new ArrayList<>();
        for (Threat unit : units) {
            if (unit == null) {
                continue;
            }
            if (unit.team() == team) {
                if (!unit.building() && isPushTank(unit.card())) {
                    friendlyTanks.add(unit);
                }
                continue;
            }
            if (isThreateningOwnSide(unit)) {
                if (unit.x() < 0.0) {
                    leftEnemies.add(unit);
                } else {
                    rightEnemies.add(unit);
                }
            }
        }

        List<Threat> priorityLane =
                laneDangerScore(leftEnemies) >= laneDangerScore(rightEnemies)
                        ? leftEnemies
                        : rightEnemies;
        if (!priorityLane.isEmpty()) {
            Decision defense = reactToLaneThreats(state, priorityLane);
            if (defense != null) {
                thinkCooldownSeconds = DEFENSIVE_COOLDOWN_SECONDS;
                return defense;
            }
        }

        // 3. Support an advancing friendly tank near or across the river.
        if (!friendlyTanks.isEmpty() && deck.elixir() >= 4.0) {
            Threat leadTank = friendlyTanks.get(0);
            Decision support = supportPush(state, leadTank, units);
            if (support != null) {
                thinkCooldownSeconds = PROACTIVE_COOLDOWN_SECONDS;
                return support;
            }
        }

        // 4. Proactive attack or prevent Elixir leak near 10.
        double proactiveThreshold = state.elixirMultiplier() >= 2 ? 6.0 : 7.5;
        if (deck.elixir() >= proactiveThreshold) {
            Decision push = startPush(state);
            if (push != null) {
                thinkCooldownSeconds = PROACTIVE_COOLDOWN_SECONDS;
                return push;
            }
        }

        return null;
    }

    private Decision trySpellFinish(ClashMatchState state) {
        for (ClashMatchState.TowerState enemyTower : state.aliveTowers(team.opposite())) {
            int bestSlot = -1;
            int bestCost = Integer.MAX_VALUE;
            for (int slot = 0; slot < ClashDeck.HAND_SIZE; slot++) {
                ClashCard card = deck.handCard(slot);
                if (card.isDamagingSpell()
                        && deck.canAffordSlot(slot)
                        && card.crownTowerDamage() + 1e-9 >= enemyTower.hp()
                        && card.cost() < bestCost) {
                    bestSlot = slot;
                    bestCost = card.cost();
                }
            }
            if (bestSlot >= 0) {
                return commitPlay(state, bestSlot, enemyTower.x(), enemyTower.z());
            }
        }
        return null;
    }

    private Decision reactToLaneThreats(ClashMatchState state, List<Threat> threats) {
        double avgX = 0.0;
        double avgZ = 0.0;
        boolean hasAir = false;
        boolean hasTank = false;
        boolean hasSwarmCard = false;
        double maxHp = 0.0;

        for (Threat threat : threats) {
            avgX += threat.x();
            avgZ += threat.z();
            if (threat.flying()) {
                hasAir = true;
            }
            if (threat.hp() >= TANK_HP_THRESHOLD
                    || threat.card() == ClashCard.GIANT
                    || threat.card() == ClashCard.HOG_RIDER
                    || threat.card() == ClashCard.PRINCE) {
                hasTank = true;
            }
            if (threat.card() == ClashCard.SKELETON_ARMY
                    || threat.card() == ClashCard.MINIONS
                    || threat.card() == ClashCard.GOBLIN_BARREL) {
                hasSwarmCard = true;
            }
            maxHp = Math.max(maxHp, threat.hp());
        }
        avgX /= threats.size();
        avgZ /= threats.size();

        boolean isSwarm = threats.size() >= SWARM_COUNT_THRESHOLD || hasSwarmCard;
        double laneX = avgX < 0.0 ? -9.5 : 9.5;
        int sign = team.sign();

        // Counter swarms with splash or cheap spells.
        if (isSwarm) {
            int spellSlot =
                    findBestAffordableSlot(ClashCard.ARROWS, ClashCard.ZAP, ClashCard.FIREBALL);
            if (spellSlot >= 0) {
                return commitPlay(state, spellSlot, avgX, avgZ);
            }
            int splashSlot =
                    findBestAffordableSlot(
                            hasAir ? ClashCard.WIZARD : ClashCard.VALKYRIE,
                            ClashCard.BABY_DRAGON,
                            ClashCard.WIZARD,
                            ClashCard.ARCHERS);
            if (splashSlot >= 0) {
                double defendZ = defensiveTroopZ(avgZ, sign);
                return commitPlay(state, splashSlot, laneX, defendZ);
            }
        }

        // Counter flying threats with air-targeting cards.
        if (hasAir) {
            int airCounter =
                    findBestAffordableSlot(
                            ClashCard.MUSKETEER,
                            ClashCard.WIZARD,
                            ClashCard.ARCHERS,
                            ClashCard.BABY_DRAGON,
                            ClashCard.MINIONS,
                            ClashCard.INFERNO_TOWER,
                            ClashCard.ARROWS);
            if (airCounter >= 0) {
                ClashCard chosen = deck.handCard(airCounter);
                if (chosen.isSpell()) {
                    return commitPlay(state, airCounter, avgX, avgZ);
                }
                double deployX = chosen.isBuilding() ? 0.0 : laneX;
                double deployZ = chosen.isBuilding() ? sign * 11.5 : sign * 16.0;
                return commitPlay(state, airCounter, deployX, deployZ);
            }
        }

        // Counter tanks / building-targeters with defensive buildings or high-DPS tank killers.
        if (hasTank || maxHp >= TANK_HP_THRESHOLD) {
            int buildingSlot =
                    findBestAffordableSlot(
                            ClashCard.INFERNO_TOWER, ClashCard.CANNON, ClashCard.TOMBSTONE);
            if (buildingSlot >= 0) {
                double pullX = avgX < 0.0 ? -2.0 : 2.0;
                return commitPlay(state, buildingSlot, pullX, sign * 11.0);
            }
            int killerSlot =
                    findBestAffordableSlot(
                            ClashCard.MINI_PEKKA,
                            ClashCard.SKELETON_ARMY,
                            ClashCard.PRINCE,
                            ClashCard.MINIONS,
                            ClashCard.KNIGHT,
                            ClashCard.VALKYRIE);
            if (killerSlot >= 0) {
                return commitPlay(state, killerSlot, laneX, defensiveTroopZ(avgZ, sign));
            }
        }

        // General defense with cheapest non-spell troop/building.
        int fallback = findCheapestDefenderSlot(hasAir);
        if (fallback >= 0) {
            ClashCard card = deck.handCard(fallback);
            double x = card.isBuilding() ? 0.0 : laneX;
            double z = card.isBuilding() ? sign * 11.5 : defensiveTroopZ(avgZ, sign);
            return commitPlay(state, fallback, x, z);
        }
        return null;
    }

    private Decision supportPush(ClashMatchState state, Threat leadTank, List<Threat> allUnits) {
        int sign = team.sign();
        double laneX = leadTank.x() < 0.0 ? -9.5 : 9.5;

        // If enemy defenders are clustered near our tank on the enemy side, Fireball or Freeze
        // them.
        if (leadTank.z() * sign < 0.0) {
            int nearbyEnemies = 0;
            double enemyX = 0.0;
            double enemyZ = 0.0;
            for (Threat unit : allUnits) {
                if (unit != null
                        && unit.team() != team
                        && Math.hypot(unit.x() - leadTank.x(), unit.z() - leadTank.z()) <= 6.5) {
                    nearbyEnemies++;
                    enemyX += unit.x();
                    enemyZ += unit.z();
                }
            }
            if (nearbyEnemies >= 2) {
                int spellSlot =
                        findBestAffordableSlot(
                                ClashCard.FIREBALL,
                                ClashCard.FREEZE,
                                ClashCard.ARROWS,
                                ClashCard.ZAP);
                if (spellSlot >= 0) {
                    return commitPlay(
                            state, spellSlot, enemyX / nearbyEnemies, enemyZ / nearbyEnemies);
                }
            }
        }

        int supportSlot =
                findBestAffordableSlot(
                        ClashCard.MUSKETEER,
                        ClashCard.WIZARD,
                        ClashCard.BABY_DRAGON,
                        ClashCard.ARCHERS,
                        ClashCard.MINIONS,
                        ClashCard.VALKYRIE);
        if (supportSlot >= 0) {
            double supportZ = sign * 7.0;
            return commitPlay(state, supportSlot, laneX, supportZ);
        }
        return null;
    }

    private Decision startPush(ClashMatchState state) {
        ClashMatchState.TowerState targetTower = chooseTargetEnemyTower(state);
        double laneX = targetTower.isKing() ? (random.nextBoolean() ? -9.5 : 9.5) : targetTower.x();
        int sign = team.sign();

        // Slow beatdown tank in the back.
        int tankSlot =
                findBestAffordableSlot(ClashCard.GIANT, ClashCard.KNIGHT, ClashCard.VALKYRIE);
        if (tankSlot >= 0 && deck.elixir() >= 6.5) {
            ClashCard tank = deck.handCard(tankSlot);
            double deployZ = tank == ClashCard.GIANT ? sign * 23.0 : sign * 14.0;
            return commitPlay(state, tankSlot, laneX, deployZ);
        }

        // Fast bridge pressure or Goblin Barrel.
        int pressureSlot =
                findBestAffordableSlot(
                        ClashCard.HOG_RIDER,
                        ClashCard.GOBLIN_BARREL,
                        ClashCard.PRINCE,
                        ClashCard.BABY_DRAGON,
                        ClashCard.MINIONS);
        if (pressureSlot >= 0) {
            ClashCard card = deck.handCard(pressureSlot);
            if (card == ClashCard.GOBLIN_BARREL) {
                return commitPlay(state, pressureSlot, targetTower.x(), targetTower.z());
            }
            return commitPlay(state, pressureSlot, laneX, sign * 4.5);
        }

        // Defensive building or cheapest troop to avoid leaking at 10 Elixir.
        if (deck.elixir() >= 9.0) {
            int buildingSlot =
                    findBestAffordableSlot(
                            ClashCard.TOMBSTONE, ClashCard.CANNON, ClashCard.INFERNO_TOWER);
            if (buildingSlot >= 0) {
                return commitPlay(state, buildingSlot, 0.0, sign * 12.0);
            }
            for (int slot = 0; slot < ClashDeck.HAND_SIZE; slot++) {
                ClashCard card = deck.handCard(slot);
                if (!deck.canAffordSlot(slot)) {
                    continue;
                }
                if (card.isSpell()) {
                    return commitPlay(state, slot, targetTower.x(), targetTower.z());
                }
                return commitPlay(state, slot, laneX, sign * 14.0);
            }
        }
        return null;
    }

    private ClashMatchState.TowerState chooseTargetEnemyTower(ClashMatchState state) {
        ClashMatchState.TowerState left =
                state.tower(ClashMatchState.TowerSlot.leftPrincessOf(team.opposite()));
        ClashMatchState.TowerState right =
                state.tower(ClashMatchState.TowerSlot.rightPrincessOf(team.opposite()));
        if (left.alive() && right.alive()) {
            if (Math.abs(left.hp() - right.hp()) > 100.0) {
                return left.hp() < right.hp() ? left : right;
            }
            return random.nextBoolean() ? left : right;
        }
        if (left.alive()) {
            return left;
        }
        if (right.alive()) {
            return right;
        }
        return state.tower(ClashMatchState.TowerSlot.kingOf(team.opposite()));
    }

    private int findBestAffordableSlot(ClashCard... priority) {
        for (ClashCard wanted : priority) {
            for (int slot = 0; slot < ClashDeck.HAND_SIZE; slot++) {
                if (deck.handCard(slot) == wanted && deck.canAffordSlot(slot)) {
                    return slot;
                }
            }
        }
        return -1;
    }

    private int findCheapestDefenderSlot(boolean requireAir) {
        int bestSlot = -1;
        int bestCost = Integer.MAX_VALUE;
        for (int slot = 0; slot < ClashDeck.HAND_SIZE; slot++) {
            ClashCard card = deck.handCard(slot);
            if (card.isSpell() || !deck.canAffordSlot(slot)) {
                continue;
            }
            if (card.targetRule() == ClashCard.TargetRule.BUILDINGS_ONLY) {
                continue;
            }
            if (requireAir && card.targetRule() != ClashCard.TargetRule.AIR_AND_GROUND) {
                continue;
            }
            if (card.cost() < bestCost) {
                bestSlot = slot;
                bestCost = card.cost();
            }
        }
        return bestSlot;
    }

    private boolean isThreateningOwnSide(Threat unit) {
        // Enemy unit is on bot's side or within 4 blocks of crossing the river.
        return unit.z() * team.sign() >= -4.0;
    }

    private double laneDangerScore(List<Threat> lane) {
        double score = 0.0;
        for (Threat threat : lane) {
            double proximity = Math.max(1.0, (threat.z() * team.sign() + 6.0) / 8.0);
            score += (threat.hp() * 0.01 + 2.0) * proximity;
        }
        return score;
    }

    private static boolean isPushTank(ClashCard card) {
        return card == ClashCard.GIANT
                || card == ClashCard.KNIGHT
                || card == ClashCard.VALKYRIE
                || card == ClashCard.PRINCE;
    }

    private static double defensiveTroopZ(double threatZ, int sign) {
        double target = threatZ + sign * 4.0;
        double minOwnZ = 4.0;
        double maxOwnZ = 16.0;
        double absZ = Math.max(minOwnZ, Math.min(maxOwnZ, Math.abs(target)));
        return sign * absZ;
    }

    private Decision commitPlay(ClashMatchState state, int slot, double desiredX, double desiredZ) {
        if (slot < 0 || slot >= ClashDeck.HAND_SIZE || !deck.canAffordSlot(slot)) {
            return null;
        }
        ClashCard card = deck.handCard(slot);
        double x = clamp(desiredX, -ClashMatchState.HALF_X + 1.0, ClashMatchState.HALF_X - 1.0);
        double z = clamp(desiredZ, -ClashMatchState.HALF_Z + 1.0, ClashMatchState.HALF_Z - 1.0);

        if (!card.isSpell()) {
            // Keep non-spell plays safely on the bot's own side unless already valid.
            if (!state.canDeploy(team, card, x, z)) {
                z = team.sign() * clamp(Math.abs(z), ClashMatchState.RIVER_HALF_Z + 2.0, 24.0);
            }
            if (!state.canDeploy(team, card, x, z)) {
                // Guaranteed safe fallback points away from river and towers.
                double[][] fallbacks = {
                    {x < 0.0 ? -9.5 : 9.5, team.sign() * 11.0},
                    {0.0, team.sign() * 13.0},
                    {x < 0.0 ? -4.0 : 4.0, team.sign() * 15.0}
                };
                boolean found = false;
                for (double[] point : fallbacks) {
                    if (state.canDeploy(team, card, point[0], point[1])) {
                        x = point[0];
                        z = point[1];
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    return null;
                }
            }
        } else if (!state.canDeploy(team, card, x, z)) {
            return null;
        }

        ClashCard played = deck.playSlot(slot);
        if (played == null) {
            return null;
        }
        return new Decision(slot, played, x, z);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
