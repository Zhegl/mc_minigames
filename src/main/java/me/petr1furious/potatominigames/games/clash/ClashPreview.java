package me.petr1furious.potatominigames.games.clash;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Lightweight 4-tick player-only ground-aim preview for commanders holding a card in hotbar slots
 * 0..3. Renders a green/red crosshair and radius ring on the arena floor plus subtle boundary
 * sparks along the active deploy line and unlocked enemy pockets.
 */
final class ClashPreview {
    private static final long PERIOD_TICKS = 4L;
    private static final double PREVIEW_Y = ClashArena.FLOOR_Y + 1.15;

    private static final Particle.DustOptions VALID_DUST =
            new Particle.DustOptions(Color.fromRGB(60, 235, 95), 1.15f);
    private static final Particle.DustOptions INVALID_DUST =
            new Particle.DustOptions(Color.fromRGB(235, 55, 55), 1.15f);
    private static final Particle.DustOptions BLUE_BOUNDARY_DUST =
            new Particle.DustOptions(Color.fromRGB(90, 175, 255), 0.75f);
    private static final Particle.DustOptions RED_BOUNDARY_DUST =
            new Particle.DustOptions(Color.fromRGB(255, 100, 100), 0.75f);
    private static final Particle.DustOptions POCKET_BOUNDARY_DUST =
            new Particle.DustOptions(Color.fromRGB(255, 215, 70), 0.8f);

    private final World world;
    private final Map<UUID, BukkitTask> watchers = new HashMap<>();

    ClashPreview(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    /** Starts a 4-tick preview watcher for a commander with a fixed deck reference. */
    void watch(
            Player player,
            Plugin plugin,
            ClashTeam team,
            ClashMatchState state,
            ClashDeck deck,
            BooleanSupplier active) {
        watch(player, plugin, team, state, () -> deck, active);
    }

    /** Starts a 4-tick preview watcher for a commander whose deck is supplied dynamically. */
    void watch(
            Player player,
            Plugin plugin,
            ClashTeam team,
            ClashMatchState state,
            Supplier<ClashDeck> deckSupplier,
            BooleanSupplier active) {
        UUID id = player.getUniqueId();
        remove(id);
        watchers.put(
                id,
                Bukkit.getScheduler()
                        .runTaskTimer(
                                plugin,
                                () -> {
                                    if (!active.getAsBoolean()
                                            || !player.isOnline()
                                            || !world.equals(player.getWorld())) {
                                        remove(id);
                                        return;
                                    }
                                    renderOnce(player, team, state, deckSupplier.get());
                                },
                                1L,
                                PERIOD_TICKS));
    }

    /** Cancels and removes a single player's preview watcher. */
    void remove(UUID playerId) {
        BukkitTask task = watchers.remove(playerId);
        if (task != null) {
            task.cancel();
        }
    }

    /** Cancels all active preview watchers cleanly. */
    void clear() {
        Set<UUID> ids = new HashSet<>(watchers.keySet());
        for (UUID id : ids) {
            remove(id);
        }
    }

    private void renderOnce(Player player, ClashTeam team, ClashMatchState state, ClashDeck deck) {
        if (deck == null || state == null || state.isFinished()) return;
        int slot = player.getInventory().getHeldItemSlot();
        if (slot < 0 || slot >= ClashDeck.HAND_SIZE) return;
        ClashCard card = deck.handCard(slot);
        if (card == null) return;

        Location aim = ClashArena.raycastArenaFloor(player.getEyeLocation());
        if (aim == null) return;

        boolean zoneValid = state.canDeploy(team, card, aim.getX(), aim.getZ());
        boolean affordable = deck.canAfford(card);
        boolean ok = zoneValid && affordable;
        Particle.DustOptions dust = ok ? VALID_DUST : INVALID_DUST;

        drawCrosshair(player, aim.getX(), aim.getZ(), dust, ok);

        if (card.isSpell()) {
            double radius = Math.max(1.5, card.spellRadius());
            int points = Math.clamp((int) Math.round(radius * 5.0), 18, 36);
            drawRing(player, aim.getX(), aim.getZ(), radius, points, dust);
        } else if (card.isBuilding()) {
            drawSquare(player, aim.getX(), aim.getZ(), 1.5, dust);
            if (ok && card.range() > 0.0) {
                Particle.DustOptions rangeDust =
                        team == ClashTeam.BLUE ? BLUE_BOUNDARY_DUST : RED_BOUNDARY_DUST;
                drawRing(player, aim.getX(), aim.getZ(), card.range(), 20, rangeDust);
            }
            drawDeployBoundaries(player, team, state);
        } else {
            double radius = card.count() >= 5 ? 2.1 : 1.3;
            int points = card.count() >= 5 ? 16 : 12;
            drawRing(player, aim.getX(), aim.getZ(), radius, points, dust);
            drawDeployBoundaries(player, team, state);
        }
    }

    private static void drawCrosshair(
            Player player, double cx, double cz, Particle.DustOptions dust, boolean ok) {
        for (double d = -0.7; d <= 0.71; d += 0.35) {
            spawnDust(player, cx + d, PREVIEW_Y, cz, dust);
            spawnDust(player, cx, PREVIEW_Y, cz + d, dust);
        }
        player.spawnParticle(
                ok ? Particle.END_ROD : Particle.SMOKE,
                cx,
                PREVIEW_Y + 0.25,
                cz,
                1,
                0.02,
                0.08,
                0.02,
                0.0,
                null,
                true);
    }

    private static void drawRing(
            Player player,
            double cx,
            double cz,
            double radius,
            int points,
            Particle.DustOptions dust) {
        double step = (Math.PI * 2.0) / points;
        for (int i = 0; i < points; i++) {
            double angle = i * step;
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            if (ClashArena.isInArena(px, pz)) {
                spawnDust(player, px, PREVIEW_Y, pz, dust);
            }
        }
    }

    private static void drawSquare(
            Player player, double cx, double cz, double half, Particle.DustOptions dust) {
        int steps = 4;
        for (int i = 0; i <= steps; i++) {
            double t = -half + (2.0 * half * i) / steps;
            spawnDust(player, cx + t, PREVIEW_Y, cz - half, dust);
            spawnDust(player, cx + t, PREVIEW_Y, cz + half, dust);
            spawnDust(player, cx - half, PREVIEW_Y, cz + t, dust);
            spawnDust(player, cx + half, PREVIEW_Y, cz + t, dust);
        }
    }

    private static void drawDeployBoundaries(Player player, ClashTeam team, ClashMatchState state) {
        Particle.DustOptions lineDust =
                team == ClashTeam.BLUE ? BLUE_BOUNDARY_DUST : RED_BOUNDARY_DUST;
        double riverLineZ = team.sign() * ClashArena.RIVER_HALF_Z;

        // Subtle sparks along the commander's riverbank deploy line.
        for (double x = -ClashArena.HALF_X + 1.0; x <= ClashArena.HALF_X - 1.0; x += 3.0) {
            spawnDust(player, x, PREVIEW_Y, riverLineZ, lineDust);
        }

        // Subtle golden sparks outlining any unlocked enemy pocket.
        boolean leftUnlocked = state.isLeftPocketUnlocked(team);
        boolean rightUnlocked = state.isRightPocketUnlocked(team);
        if (!leftUnlocked && !rightUnlocked) return;

        double enemyRiverZ = -team.sign() * ClashArena.RIVER_HALF_Z;
        double pocketFarZ = -team.sign() * ClashMatchState.POCKET_MAX_Z;
        if (leftUnlocked) {
            for (double x = -ClashArena.HALF_X + 1.0; x <= -1.0; x += 3.0) {
                spawnDust(player, x, PREVIEW_Y, pocketFarZ, POCKET_BOUNDARY_DUST);
            }
        }
        if (rightUnlocked) {
            for (double x = 1.0; x <= ClashArena.HALF_X - 1.0; x += 3.0) {
                spawnDust(player, x, PREVIEW_Y, pocketFarZ, POCKET_BOUNDARY_DUST);
            }
        }
        // Center lane divider when only one pocket is unlocked.
        if (leftUnlocked ^ rightUnlocked) {
            double minZ = Math.min(enemyRiverZ, pocketFarZ);
            double maxZ = Math.max(enemyRiverZ, pocketFarZ);
            for (double z = minZ + 1.0; z <= maxZ - 1.0; z += 2.5) {
                spawnDust(player, 0.0, PREVIEW_Y, z, POCKET_BOUNDARY_DUST);
            }
        }
    }

    private static void spawnDust(
            Player player, double x, double y, double z, Particle.DustOptions dust) {
        player.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, dust, true);
    }
}
