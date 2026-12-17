package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles all 12 Airborne ({@code AIR_*}) cards, all 12 Physics/Terrain ({@code PHY_*}) cards, and
 * Paper attribute synchronization for ROUNDS.
 */
final class RoundsAirbornePhysics {
    static final NamespacedKey KEY_MULTISHOT_SIDE =
            new NamespacedKey("potatominigames", "multishot_side");
    static final NamespacedKey KEY_RICOCHET_LEFT =
            new NamespacedKey("potatominigames", "ricochet_left");
    static final NamespacedKey KEY_BOUNCES = new NamespacedKey("potatominigames", "bounces");
    static final NamespacedKey KEY_WOOL_PIERCED =
            new NamespacedKey("potatominigames", "rounds_wool_pierced");
    static final NamespacedKey KEY_PROJ_WEAPON =
            new NamespacedKey("potatominigames", "rounds_proj_weapon");
    static final NamespacedKey KEY_PROJ_ORIGIN =
            new NamespacedKey("potatominigames", "rounds_proj_origin");
    static final NamespacedKey KEY_ARROW_FORCE =
            new NamespacedKey("potatominigames", "rounds_arrow_force");
    static final NamespacedKey KEY_ENDER_SHOT =
            new NamespacedKey("potatominigames", "rounds_ender_shot");
    static final NamespacedKey KEY_DERIVED_PROJ =
            new NamespacedKey("potatominigames", "rounds_derived_proj");
    static final NamespacedKey KEY_WEAPON_PROJ_TAG =
            new NamespacedKey("potatominigames", "rounds_proj");

    private static final NamespacedKey KEY_MAX_HEALTH = attrKey("max_health");
    private static final NamespacedKey KEY_SCALE = attrKey("scale");
    private static final NamespacedKey KEY_SPEED = attrKey("speed");
    private static final NamespacedKey KEY_GRAVITY = attrKey("gravity");
    private static final NamespacedKey KEY_JUMP = attrKey("jump");
    private static final NamespacedKey KEY_SAFE_FALL = attrKey("safe_fall");
    private static final NamespacedKey KEY_REACH = attrKey("reach");
    private static final NamespacedKey KEY_KB_RESIST = attrKey("kb_resist");

    private static final double WALL_DIAG = 1.0 / Math.sqrt(2.0);
    private static final double[][] WALL_DIRECTIONS = {
        {1.0, 0.0},
        {-1.0, 0.0},
        {0.0, 1.0},
        {0.0, -1.0},
        {WALL_DIAG, WALL_DIAG},
        {WALL_DIAG, -WALL_DIAG},
        {-WALL_DIAG, WALL_DIAG},
        {-WALL_DIAG, -WALL_DIAG}
    };
    private static final Particle.DustOptions MINE_SPARK =
            new Particle.DustOptions(Color.RED, 0.8f);

    static final double SIDE_SHOT_DAMAGE_FACTOR = 0.65;

    private static final int FLAME_TRAIL_MAX_SPOTS = 4;
    private static final long FLAME_TRAIL_LIFETIME_MS = 3_000L;
    private static final long FLAME_TRAIL_TICK_MS = 250L;
    private static final long FLAME_TRAIL_DMG_CD_MS = 1_000L;
    private static final double FLAME_TRAIL_RADIUS_SQ = 1.2 * 1.2;

    private record FlameSpot(Location loc, long expiresAtMs) {}

    private final RoundsCombatContext ctx;
    private final Map<UUID, Long> lastLavaRegenMs = new HashMap<>();
    private final Map<UUID, Long> lastAirJumpMs = new HashMap<>();
    private final Map<UUID, Double> peakFall = new HashMap<>();
    private final Map<UUID, Double> peakAirY = new HashMap<>();
    private final Map<UUID, Deque<FlameSpot>> flameTrails = new HashMap<>();
    private final Map<UUID, Long> lastFlameTickMs = new HashMap<>();
    private final Map<UUID, Long> lastFlameDmgMs = new HashMap<>();
    private final Map<UUID, UUID> thunderSpikeReadyTarget = new HashMap<>();
    private final Map<UUID, Long> seenAttackModAtMs = new HashMap<>();
    private long lastMineParticleMs;

    RoundsAirbornePhysics(RoundsCombatContext ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
    }

    private static NamespacedKey attrKey(String suffix) {
        return new NamespacedKey("potatominigames", "rounds_attr_" + suffix);
    }

    /** Recomputes and applies all ROUNDS card and mutator attributes on {@code player}. */
    void refreshAttributes(Player player) {
        if (player == null) return;
        refreshAttributes(player, player.isSneaking());
    }

    private void refreshAttributes(Player player, boolean sneaking) {
        clearAttributeModifiers(player);

        UUID id = player.getUniqueId();
        RoundsDraftEngine.PlayerDeck deck = ctx.deck(id);
        RoundsFighterState state = ctx.state(id);
        RoundsMutator mutator = ctx.activeMutator();

        double bonusHp = 0.0;
        if (ctx.hasCard(id, RoundsCard.PHY_GOLIATH)) bonusHp += 10.0;
        if (ctx.hasCard(id, RoundsCard.PHY_TINY_BUG)) bonusHp -= 2.0;
        if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) bonusHp += 10.0;
        if (ctx.hasCard(id, RoundsCard.META_ADAPTIVE_ARMOR)) bonusHp += 4.0;
        if (ctx.hasCard(id, RoundsCard.BLD_MARTYR_BOMB)) bonusHp += 2.0;
        if (ctx.hasPlagiarismFallback(id)) bonusHp += 2.0;
        if (ctx.hasCard(id, RoundsCard.META_CURSE_COLLECTOR) && deck != null) {
            int cursed = deck.cursedCount();
            if (state != null && state.mirroredCard != null && state.mirroredCard.isCursed()) {
                cursed++;
            }
            if (state != null
                    && state.plagiarizedCard != null
                    && state.plagiarizedCard.isCursed()) {
                cursed++;
            }
            bonusHp += cursed * 3.0;
        }
        if (ctx.hasCard(id, RoundsCard.META_PACK_RAT) && deck != null) {
            bonusHp += deck.totalCardCount() / 3;
        }
        if (mutator == RoundsMutator.GIANT_BRAWL) bonusHp += 4.0;

        double effectiveMaxHp =
                RoundsBalance.computeEffectiveMaxHp(
                        bonusHp,
                        ctx.hasCard(id, RoundsCard.BLD_GLASS_CANNON),
                        ctx.hasCard(id, RoundsCard.BLD_BLOOD_PACT));
        AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHpAttr != null) {
            double delta = effectiveMaxHp - maxHpAttr.getBaseValue();
            if (Math.abs(delta) > 1e-6) {
                addModifier(
                        player, Attribute.MAX_HEALTH, KEY_MAX_HEALTH, delta, Operation.ADD_NUMBER);
            }
            double newMax = maxHpAttr.getValue();
            if (!player.isDead() && player.getHealth() > newMax) {
                player.setHealth(Math.max(1.0, newMax));
            }
        }

        double scale = 1.0;
        if (ctx.hasCard(id, RoundsCard.PHY_TINY_BUG)) scale -= 0.32;
        if (ctx.hasCard(id, RoundsCard.PHY_GOLIATH)) scale += 0.35;
        if (state != null && state.vampFeastStacks > 0) scale += state.vampFeastStacks * 0.10;
        if (mutator == RoundsMutator.GIANT_BRAWL) scale += 0.20;
        scale = RoundsBalance.clampScale(scale);
        AttributeInstance scaleAttr = player.getAttribute(Attribute.SCALE);
        if (scaleAttr != null) {
            double delta = scale - scaleAttr.getBaseValue();
            if (Math.abs(delta) > 1e-6) {
                addModifier(player, Attribute.SCALE, KEY_SCALE, delta, Operation.ADD_NUMBER);
            }
        }

        double speedMod = 0.0;
        if (ctx.hasCard(id, RoundsCard.PHY_TINY_BUG)) speedMod += 0.30;
        if (ctx.hasCard(id, RoundsCard.PHY_GOLIATH)) speedMod -= 0.08;
        if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) speedMod -= 0.18;
        if (ctx.hasCard(id, RoundsCard.EL_FROST_CURSE)) speedMod -= 0.20;
        if (ctx.hasCard(id, RoundsCard.BLD_BLOOD_PACT)) speedMod += 0.25;
        if (ctx.hasCard(id, RoundsCard.AIR_DOUBLE_JUMP)) speedMod += 0.15;
        if (ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)) speedMod += 0.20;
        if (ctx.hasCard(id, RoundsCard.PERK_FLAME_DASH)) speedMod += 0.15;
        if (ctx.hasCard(id, RoundsCard.META_OVERCLOCK)) speedMod += 0.10;
        speedMod = RoundsBalance.clampSpeedMod(speedMod);
        if (Math.abs(speedMod) > 1e-6) {
            addModifier(
                    player, Attribute.MOVEMENT_SPEED, KEY_SPEED, speedMod, Operation.ADD_SCALAR);
        }

        double gravMod = 0.0;
        if (ctx.hasCard(id, RoundsCard.AIR_LOW_GRAV)) gravMod -= 0.30;
        if (mutator == RoundsMutator.LOW_GRAVITY) gravMod -= 0.25;
        gravMod = Math.max(-0.50, gravMod);
        if (Math.abs(gravMod) > 1e-6) {
            addModifier(player, Attribute.GRAVITY, KEY_GRAVITY, gravMod, Operation.ADD_SCALAR);
        }

        double jumpMod = 0.0;
        if (ctx.hasCard(id, RoundsCard.AIR_LOW_GRAV)) jumpMod += 0.25;
        if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) jumpMod -= 0.18;
        if (Math.abs(jumpMod) > 1e-6) {
            addModifier(player, Attribute.JUMP_STRENGTH, KEY_JUMP, jumpMod, Operation.ADD_SCALAR);
        }

        double safeFall = 0.0;
        if (ctx.hasCard(id, RoundsCard.AIR_LOW_GRAV)) safeFall += 6.0;
        if (Math.abs(safeFall) > 1e-6) {
            addModifier(
                    player,
                    Attribute.SAFE_FALL_DISTANCE,
                    KEY_SAFE_FALL,
                    safeFall,
                    Operation.ADD_NUMBER);
        }

        double reach = 0.0;
        if (ctx.hasCard(id, RoundsCard.PHY_GOLIATH)) reach += 0.60;
        if (Math.abs(reach) > 1e-6) {
            addModifier(
                    player,
                    Attribute.ENTITY_INTERACTION_RANGE,
                    KEY_REACH,
                    reach,
                    Operation.ADD_NUMBER);
        }

        double kbResist = 0.0;
        if (ctx.hasCard(id, RoundsCard.PHY_GOLIATH)) kbResist += 0.45;
        if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) kbResist += 0.80;
        if (ctx.hasCard(id, RoundsCard.POS_CRAB_STANCE) && sneaking) kbResist += 0.50;
        kbResist = Math.min(0.85, kbResist);
        if (Math.abs(kbResist) > 1e-6) {
            addModifier(
                    player,
                    Attribute.KNOCKBACK_RESISTANCE,
                    KEY_KB_RESIST,
                    kbResist,
                    Operation.ADD_NUMBER);
        }
    }

    /** Removes all ROUNDS attribute modifiers and resets air-jump flight permission. */
    void clearAttributes(Player player) {
        if (player == null) return;
        clearAttributeModifiers(player);
        AttributeInstance maxHpAttr = player.getAttribute(Attribute.MAX_HEALTH);
        if (maxHpAttr != null && !player.isDead()) {
            double maxHp = maxHpAttr.getValue();
            if (player.getHealth() > maxHp) {
                player.setHealth(Math.max(1.0, maxHp));
            }
        }
        if (player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR) {
            if (player.isFlying()) player.setFlying(false);
            if (player.getAllowFlight()) player.setAllowFlight(false);
        }
        lastLavaRegenMs.remove(player.getUniqueId());
        lastAirJumpMs.remove(player.getUniqueId());
        peakFall.remove(player.getUniqueId());
        peakAirY.remove(player.getUniqueId());
        flameTrails.remove(player.getUniqueId());
        lastFlameTickMs.remove(player.getUniqueId());
        lastFlameDmgMs.remove(player.getUniqueId());
        thunderSpikeReadyTarget.remove(player.getUniqueId());
        seenAttackModAtMs.remove(player.getUniqueId());
    }

    /** Clears per-round airborne and physics state. */
    void clearRound() {
        lastLavaRegenMs.clear();
        lastAirJumpMs.clear();
        peakFall.clear();
        peakAirY.clear();
        flameTrails.clear();
        lastFlameTickMs.clear();
        lastFlameDmgMs.clear();
        thunderSpikeReadyTarget.clear();
        seenAttackModAtMs.clear();
        lastMineParticleMs = 0L;
    }

    /**
     * Runs every 2 ticks (100ms) per active fighter for airborne, lava, wall slam, mines, and
     * breaker.
     */
    void tickPlayer(Player p, long nowMs) {
        if (p == null || !ctx.isFighting(p)) return;
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (state == null) return;

        RoundsArena arena = ctx.arena();
        double height = arena.heightAboveGround(p.getLocation());
        boolean grounded = height < 0.25;
        boolean airborne = ctx.isAirborne(p);

        if (height >= 0.4) {
            double peak = peakFall.getOrDefault(id, 0.0);
            peakFall.put(id, Math.max(peak, p.getFallDistance()));
            double currentY = p.getLocation().getY();
            Double prevPeakY = peakAirY.get(id);
            peakAirY.put(id, prevPeakY == null ? currentY : Math.max(prevPeakY, currentY));
        } else if (grounded) {
            Double peak = peakFall.remove(id);
            Double maxAirY = peakAirY.remove(id);
            double fall = peak != null ? peak : 0.0;
            if (maxAirY != null) {
                fall = Math.max(fall, maxAirY - p.getLocation().getY());
            }
            if ((peak != null || maxAirY != null)
                    && fall >= 2.5
                    && ctx.hasCard(id, RoundsCard.AIR_METEOR)) {
                triggerMeteorSlam(p, fall, nowMs);
            }
            if (nowMs - lastAirJumpMs.getOrDefault(id, 0L) > 200L) {
                state.airJumpsUsed = 0;
                state.wallJumpUsed = false;
                state.hangTicks = 0;
            }
        }

        if (p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
            boolean heavyCurse = ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE);
            int maxAirJumps = ctx.effectiveStacks(id, RoundsCard.AIR_DOUBLE_JUMP) * 2;
            boolean hasDoubleJump = maxAirJumps > 0 && state.airJumpsUsed < maxAirJumps;
            boolean hasSecondWind = nowMs <= state.secondWindJumpUntilMs;
            boolean hasWallJump =
                    ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)
                            && state.isReady(RoundsCard.PERK_WALL_JUMP, nowMs)
                            && height > 0.35;
            boolean canAirJump = !heavyCurse && (hasDoubleJump || hasSecondWind || hasWallJump);
            if (p.getAllowFlight() != canAirJump) {
                p.setAllowFlight(canAirJump);
            }
            if (!canAirJump && p.isFlying()) {
                p.setFlying(false);
            }
        }

        if (ctx.hasCard(id, RoundsCard.POS_CRAB_STANCE) && p.isSneaking() != state.wasSneaking) {
            refreshAttributes(p);
        }

        if (airborne && ctx.hasCard(id, RoundsCard.AIR_HANG_TIME)) {
            state.hangTicks += 2;
            if (state.hangTicks >= 24) {
                state.hangTicks -= 24;
                if (state.skyCharges < 3) {
                    state.skyCharges++;
                    Location fx = p.getLocation().add(0.0, 1.0, 0.0);
                    p.getWorld()
                            .spawnParticle(
                                    Particle.ITEM,
                                    fx,
                                    5,
                                    0.25,
                                    0.2,
                                    0.25,
                                    0.04,
                                    new ItemStack(Material.FEATHER));
                    p.getWorld().playSound(fx, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
                }
            }
        }

        tickFloorIsLava(p, id, state, airborne, nowMs);
        tickFlameTrail(p, id, state, nowMs);
        tickWallSlam(p, state, nowMs);
        tickCoverBreaker(p, id, state, arena, nowMs);
        tickMineWool(p, id, state, arena, nowMs);
    }

    /**
     * Handles sneak-toggle responsiveness for {@code AIR_GLIDE_DASH} and {@code POS_CRAB_STANCE}.
     */
    void onToggleSneak(Player p, boolean sneaking) {
        if (p == null || !ctx.isFighting(p)) return;
        UUID id = p.getUniqueId();
        if (ctx.hasCard(id, RoundsCard.POS_CRAB_STANCE)) {
            refreshAttributes(p, sneaking);
        }
        if (!sneaking) return;
        onSneakInAir(p);
    }

    /** Handles mid-air sneak press for {@code AIR_GLIDE_DASH}. */
    void onSneakInAir(Player p) {
        if (p == null || !ctx.isFighting(p)) return;
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        long nowMs = ctx.nowMs();
        if (state != null
                && ctx.arena().heightAboveGround(p.getLocation()) > 0.35
                && ctx.hasCard(id, RoundsCard.AIR_GLIDE_DASH)
                && !ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)
                && state.isReady(RoundsCard.AIR_GLIDE_DASH, nowMs)) {
            triggerGlideDash(p, id, state, nowMs);
        }
    }

    /**
     * Attempts {@code PERK_WALL_JUMP} mid-air adjacent to a solid wall before spending {@code
     * AIR_DOUBLE_JUMP}.
     */
    boolean tryWallJump(Player player) {
        if (player == null || !ctx.isFighting(player)) return false;
        if (player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        UUID id = player.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        long nowMs = ctx.nowMs();
        if (state == null || !state.isReady(RoundsCard.PERK_WALL_JUMP, nowMs)) return false;
        if (!ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)
                || ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            return false;
        }
        Location loc = player.getLocation();
        if (ctx.arena().heightAboveGround(loc) <= 0.35) return false;
        Vector away = wallJumpAwayVector(loc);
        if (away == null) return false;

        player.setFlying(false);
        state.setCooldown(RoundsCard.PERK_WALL_JUMP, nowMs, 800L, ctx.playerCdr(id), false);
        state.wallJumpBuffUntilMs = nowMs + 2_500L;
        lastAirJumpMs.put(id, nowMs);

        Vector push = away.normalize().multiply(0.45).setY(0.62);
        player.setVelocity(push);
        player.setFallDistance(0.0f);
        peakFall.remove(id);
        peakAirY.remove(id);

        Location fx = loc.clone().add(0.0, 0.2, 0.0);
        player.getWorld().spawnParticle(Particle.CLOUD, fx, 10, 0.25, 0.15, 0.25, 0.04);
        player.getWorld().playSound(fx, Sound.ENTITY_BREEZE_JUMP, 0.85f, 1.3f);

        ctx.onMobilityTrigger(player);
        ctx.onConditionalProc(player, RoundsCard.PERK_WALL_JUMP);
        ctx.sendProcToast(player, I18n.tr("rounds.proc.wall_jump").color(NamedTextColor.AQUA));
        return true;
    }

    /** Handles {@code PERK_WALL_JUMP}, {@code BLD_ADRENALINE}, and {@code AIR_DOUBLE_JUMP}. */
    boolean onToggleFlight(Player p) {
        if (p == null || !ctx.isFighting(p)) return false;
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (state == null || ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            p.setFlying(false);
            p.setAllowFlight(false);
            return false;
        }

        if (tryWallJump(p)) {
            return true;
        }

        long nowMs = ctx.nowMs();
        int maxAirJumps = ctx.effectiveStacks(id, RoundsCard.AIR_DOUBLE_JUMP) * 2;
        if (nowMs <= state.secondWindJumpUntilMs) {
            p.setFlying(false);
            state.secondWindJumpUntilMs = 0L;
            lastAirJumpMs.put(id, nowMs);
            launchAirJump(p, id);
            boolean keepFlight =
                    (maxAirJumps > 0 && state.airJumpsUsed < maxAirJumps)
                            || (ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)
                                    && state.isReady(RoundsCard.PERK_WALL_JUMP, nowMs)
                                    && ctx.arena().heightAboveGround(p.getLocation()) > 0.35);
            if (!keepFlight) {
                p.setAllowFlight(false);
            }
            ctx.onMobilityTrigger(p);
            ctx.onConditionalProc(p, RoundsCard.BLD_ADRENALINE);
            ctx.sendProcToast(p, I18n.tr("rounds.proc.second_wind").color(NamedTextColor.WHITE));
            return true;
        }

        if (maxAirJumps <= 0 || state.airJumpsUsed >= maxAirJumps) {
            p.setFlying(false);
            boolean canWall =
                    ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)
                            && state.isReady(RoundsCard.PERK_WALL_JUMP, nowMs)
                            && ctx.arena().heightAboveGround(p.getLocation()) > 0.35;
            if (!canWall) {
                p.setAllowFlight(false);
            }
            return false;
        }

        p.setFlying(false);
        state.airJumpsUsed++;
        if (state.airJumpsUsed >= maxAirJumps) {
            boolean canWall =
                    ctx.hasCard(id, RoundsCard.PERK_WALL_JUMP)
                            && state.isReady(RoundsCard.PERK_WALL_JUMP, nowMs)
                            && ctx.arena().heightAboveGround(p.getLocation()) > 0.35;
            if (!canWall) {
                p.setAllowFlight(false);
            }
        }
        lastAirJumpMs.put(id, nowMs);
        launchAirJump(p, id);

        ctx.onMobilityTrigger(p);
        ctx.onConditionalProc(p, RoundsCard.AIR_DOUBLE_JUMP);
        ctx.sendProcToast(p, I18n.tr("rounds.proc.double_jump").color(NamedTextColor.AQUA));
        return true;
    }

    private void launchAirJump(Player p, UUID id) {
        Vector vel = p.getVelocity();
        Vector horiz = new Vector(vel.getX(), 0.0, vel.getZ());
        if (horiz.lengthSquared() < 0.04) {
            Vector look = p.getLocation().getDirection().setY(0.0);
            if (look.lengthSquared() > 1e-6) {
                horiz.add(look.normalize().multiply(0.18));
            }
        }
        p.setVelocity(new Vector(horiz.getX(), 0.62, horiz.getZ()));
        p.setFallDistance(0.0f);
        peakFall.remove(id);
        peakAirY.remove(id);

        Location fx = p.getLocation().add(0.0, 0.1, 0.0);
        p.getWorld().spawnParticle(Particle.CLOUD, fx, 10, 0.25, 0.1, 0.25, 0.04);
        p.getWorld().playSound(fx, Sound.ENTITY_PHANTOM_FLAP, 0.8f, 1.3f);
    }

    void onFallDamage(Player p) {
        UUID id = p.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.AIR_METEOR)) return;

        double fall = Math.max(p.getFallDistance(), peakFall.getOrDefault(id, 0.0));
        Double maxAirY = peakAirY.remove(id);
        if (maxAirY != null) {
            fall = Math.max(fall, maxAirY - p.getLocation().getY());
        }
        peakFall.remove(id);
        if (fall >= 2.5) {
            triggerMeteorSlam(p, fall, ctx.nowMs());
        }
    }

    private void triggerMeteorSlam(Player p, double fallDistance, long nowMs) {
        UUID id = p.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (fallDistance < 2.5 || state == null || !state.isReady(RoundsCard.AIR_METEOR, nowMs)) {
            return;
        }
        state.setCooldown(RoundsCard.AIR_METEOR, nowMs, 3_000L, ctx.playerCdr(id), false);
        double dmg = RoundsBalance.meteorDamage(fallDistance);
        Location center = p.getLocation();
        World world = p.getWorld();
        world.spawnParticle(Particle.EXPLOSION, center, 3, 1.0, 0.3, 1.0, 0.0);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.8f);

        for (Player enemy : ctx.aliveFighters()) {
            if (enemy.equals(p) || !enemy.getWorld().equals(world)) continue;
            if (nowMs - state.maceLandSmashAtMs <= 400L
                    && enemy.getUniqueId().equals(state.maceLandSmashTarget)) {
                continue;
            }
            if (enemy.getLocation().distanceSquared(center) > 4.5 * 4.5) continue;
            ctx.dealAbilityDamage(p, enemy, dmg, "explosion", false);
            if (ctx.isFighting(enemy)) {
                Vector push = enemy.getLocation().toVector().subtract(center.toVector()).setY(0.0);
                if (push.lengthSquared() > 1e-6) {
                    push.normalize().multiply(0.45);
                }
                push.setY(0.55);
                enemy.setVelocity(push);
                ctx.tagKnockback(enemy, p, 0.45);
            }
        }
        ctx.onConditionalProc(p, RoundsCard.AIR_METEOR);
        ctx.sendProcToast(p, I18n.tr("rounds.proc.meteor").color(NamedTextColor.GOLD));
    }

    /**
     * Applies {@code AIR_ACE}, {@code AIR_RECOIL_FLIGHT}, {@code PHY_MULTISHOT}, and {@code
     * PHY_RICOCHET}.
     */
    void onProjectileShoot(Player shooter, Projectile proj, float bowForce, boolean isSideShot) {
        if (shooter == null || proj == null || !ctx.isFighting(shooter)) return;
        if (isDerivedProjectile(proj)) return;
        UUID id = shooter.getUniqueId();
        RoundsFighterState state = ctx.state(id);
        if (state == null) return;

        boolean sideShot = isSideShot || isSideShot(proj);
        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(id);
        RoundsCard firedWeapon = resolveFiredWeapon(shooter, proj);

        if (!sideShot) {
            var pdc = proj.getPersistentDataContainer();
            if (firedWeapon != null && !pdc.has(KEY_PROJ_WEAPON, PersistentDataType.STRING)) {
                pdc.set(KEY_PROJ_WEAPON, PersistentDataType.STRING, firedWeapon.id());
            }
            if (!pdc.has(KEY_ARROW_FORCE, PersistentDataType.FLOAT)) {
                pdc.set(KEY_ARROW_FORCE, PersistentDataType.FLOAT, bowForce);
            }
            if (!pdc.has(KEY_PROJ_ORIGIN, PersistentDataType.STRING)) {
                Location origin = shooter.getLocation();
                pdc.set(
                        KEY_PROJ_ORIGIN,
                        PersistentDataType.STRING,
                        origin.getX() + "," + origin.getY() + "," + origin.getZ());
            }
        }

        if (ctx.hasCard(id, RoundsCard.AIR_ACE) && ctx.isAirborne(shooter)) {
            proj.setVelocity(proj.getVelocity().multiply(1.20));
        }

        if (!sideShot
                && bowForce >= RoundsBalance.MIN_BOW_FORCE
                && ctx.hasCard(id, RoundsCard.PHY_MULTISHOT)
                && state.isReady(RoundsCard.PHY_MULTISHOT, nowMs)
                && firedWeapon != null
                && firedWeapon.supportsMultishot()
                && !(proj instanceof Trident)) {
            state.setCooldown(RoundsCard.PHY_MULTISHOT, nowMs, 1_000L, cdr, false);
            spawnSideShot(shooter, proj, Math.toRadians(10.0));
            spawnSideShot(shooter, proj, Math.toRadians(-10.0));
            ctx.onConditionalProc(shooter, RoundsCard.PHY_MULTISHOT);
        }

        if (!sideShot
                && bowForce >= RoundsBalance.MIN_BOW_FORCE
                && firedWeapon != null
                && firedWeapon.supportsRicochet()
                && !(proj instanceof Trident)
                && ctx.hasCard(id, RoundsCard.PHY_RICOCHET)) {
            proj.getPersistentDataContainer().set(KEY_RICOCHET_LEFT, PersistentDataType.INTEGER, 3);
        }

        if (!sideShot
                && !shooter.isSneaking()
                && bowForce >= RoundsBalance.MIN_BOW_FORCE
                && firedWeapon != null
                && firedWeapon.supportsRecoilFlight()
                && !(proj instanceof Trident)
                && ctx.hasCard(id, RoundsCard.AIR_RECOIL_FLIGHT)
                && !ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            Vector recoil = shooter.getLocation().getDirection().normalize().multiply(-0.75);
            if (!ctx.isAirborne(shooter) && recoil.getY() < 0.14) {
                recoil.setY(0.14);
            }
            shooter.setVelocity(recoil);
            shooter.getWorld()
                    .spawnParticle(
                            Particle.CLOUD,
                            shooter.getLocation().add(0.0, 0.5, 0.0),
                            6,
                            0.2,
                            0.2,
                            0.2,
                            0.03);
            if (ctx.isAirborne(shooter)) {
                ctx.onMobilityTrigger(shooter);
            }
            ctx.onConditionalProc(shooter, RoundsCard.AIR_RECOIL_FLIGHT);
        }
    }

    /**
     * Handles {@code PERK_WOOL_PIERCE} (priority) and {@code PHY_RICOCHET} wall bounces; returns
     * {@code true} if the projectile pierced wool or bounced (so {@code PERK_ENDER_SHOT} waits
     * until final landing).
     */
    boolean onProjectileHit(ProjectileHitEvent event) {
        if (event == null || event.getHitBlock() == null) {
            return false;
        }
        Projectile proj = event.getEntity();
        if (isSideShot(proj)) {
            return false;
        }
        if (!(proj.getShooter() instanceof Player shooter) || !ctx.isFighting(shooter)) {
            return false;
        }
        UUID shooterId = shooter.getUniqueId();
        RoundsFighterState shooterState = ctx.state(shooterId);
        if (shooterState == null) return false;

        RoundsCard weapon = resolveFiredWeapon(shooter, proj);
        Block hitBlock = event.getHitBlock();
        long nowMs = ctx.nowMs();

        // Priority before PHY_RICOCHET: PERK_WOOL_PIERCE smashes 1 temporary wool block.
        if (proj instanceof AbstractArrow srcArrow
                && !(proj instanceof Trident)
                && weapon != null
                && weapon.supportsWoolPierce()
                && ctx.hasCard(shooterId, RoundsCard.PERK_WOOL_PIERCE)
                && shooterState.isReady(RoundsCard.PERK_WOOL_PIERCE, nowMs)) {
            RoundsArena.PlacedWool wool = ctx.arena().placedWool(hitBlock);
            if (wool != null) {
                Vector vel = proj.getVelocity();
                if (vel.lengthSquared() >= 1e-6) {
                    shooterState.setCooldown(
                            RoundsCard.PERK_WOOL_PIERCE,
                            nowMs,
                            2_500L,
                            ctx.playerCdr(shooterId),
                            false);
                    ctx.arena().removeWool(wool.pos());
                    Vector dir = vel.clone().normalize();
                    Location spawnLoc = proj.getLocation().clone().add(dir.multiply(0.35));
                    Projectile continuing =
                            cloneProjectile(
                                    proj,
                                    spawnLoc,
                                    vel,
                                    shooter,
                                    child -> {
                                        var dstPdc = child.getPersistentDataContainer();
                                        proj.getPersistentDataContainer().copyTo(dstPdc, true);
                                        dstPdc.set(
                                                KEY_DERIVED_PROJ,
                                                PersistentDataType.BYTE,
                                                (byte) 1);
                                        dstPdc.set(
                                                KEY_WOOL_PIERCED,
                                                PersistentDataType.BYTE,
                                                (byte) 1);
                                    });
                    if (continuing != null) {
                        if (continuing instanceof AbstractArrow contArrow) {
                            contArrow.setDamage(srcArrow.getDamage());
                        }
                        ctx.onProjectileCloned(proj, continuing, true);
                        proj.getPersistentDataContainer().remove(KEY_ENDER_SHOT);
                        ctx.trackEntity(continuing);
                    }
                    Location fxLoc = hitBlock.getLocation().add(0.5, 0.5, 0.5);
                    hitBlock.getWorld().playSound(fxLoc, Sound.BLOCK_WOOL_BREAK, 0.9f, 1.3f);
                    hitBlock.getWorld()
                            .spawnParticle(Particle.CRIT, fxLoc, 8, 0.25, 0.25, 0.25, 0.05);
                    proj.remove();
                    ctx.onConditionalProc(shooter, RoundsCard.PERK_WOOL_PIERCE);
                    return true;
                }
            }
        }

        if (event.getHitBlockFace() == null) {
            return false;
        }
        if (weapon != null && !weapon.supportsRicochet()) {
            return false;
        }
        if (proj instanceof Trident) {
            return false;
        }
        Integer left =
                proj.getPersistentDataContainer()
                        .get(KEY_RICOCHET_LEFT, PersistentDataType.INTEGER);
        if (left == null || left <= 0) return false;

        Vector v = proj.getVelocity();
        if (v.lengthSquared() < 1e-6) return false;

        BlockFace face = event.getHitBlockFace();
        Vector normal = new Vector(face.getModX(), face.getModY(), face.getModZ());
        if (normal.lengthSquared() < 1e-6) return false;
        normal.normalize();

        double dot = v.dot(normal);
        Vector reflected = v.clone().subtract(normal.clone().multiply(2.0 * dot));
        Location spawnLoc = proj.getLocation().clone().add(normal.clone().multiply(0.15));

        int prevBounces =
                proj.getPersistentDataContainer()
                        .getOrDefault(KEY_BOUNCES, PersistentDataType.INTEGER, 0);
        Projectile bounced =
                cloneProjectile(
                        proj,
                        spawnLoc,
                        reflected,
                        shooter,
                        child -> {
                            var dstPdc = child.getPersistentDataContainer();
                            proj.getPersistentDataContainer().copyTo(dstPdc, true);
                            dstPdc.set(KEY_DERIVED_PROJ, PersistentDataType.BYTE, (byte) 1);
                            dstPdc.set(KEY_RICOCHET_LEFT, PersistentDataType.INTEGER, left - 1);
                            dstPdc.set(KEY_BOUNCES, PersistentDataType.INTEGER, prevBounces + 1);
                        });
        if (bounced == null) return false;

        ctx.onProjectileCloned(proj, bounced, true);
        proj.getPersistentDataContainer().remove(KEY_ENDER_SHOT);
        ctx.trackEntity(bounced);

        spawnLoc.getWorld().spawnParticle(Particle.CRIT, spawnLoc, 6, 0.1, 0.1, 0.1, 0.05);
        spawnLoc.getWorld().playSound(spawnLoc, Sound.BLOCK_SLIME_BLOCK_HIT, 0.7f, 1.4f);
        proj.remove();
        ctx.onConditionalProc(shooter, RoundsCard.PHY_RICOCHET);
        return true;
    }

    /** Legacy alias kept compatible with existing {@code RoundsSession} call sites. */
    boolean onProjectileBounce(ProjectileHitEvent event) {
        return onProjectileHit(event);
    }

    /** Applies airborne and physics hit modifiers to {@code hit}. */
    void onAttackModifiers(RoundsCombatContext.HitCalculation hit, Projectile projectile) {
        if (hit == null || hit.attacker == null || hit.victim == null) return;
        UUID attackerId = hit.attacker.getUniqueId();
        UUID victimId = hit.victim.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        RoundsFighterState victimState = ctx.state(victimId);
        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(attackerId);
        boolean sideShot = projectile != null && isSideShot(projectile);
        RoundsCard firedWeapon = projectile != null ? resolveWeapon(projectile) : null;

        seenAttackModAtMs.put(attackerId, nowMs);
        if (hit.melee
                && !sideShot
                && ctx.hasCard(attackerId, RoundsCard.PERK_THUNDER_SPIKE)
                && victimState != null
                && attackerId.equals(victimState.kbTagAttacker)
                && nowMs - victimState.kbTagStartedMs <= 1_200L
                && ctx.arena().heightAboveGround(hit.victim.getLocation()) > 0.4) {
            thunderSpikeReadyTarget.put(attackerId, victimId);
        } else {
            thunderSpikeReadyTarget.remove(attackerId);
        }

        int aceStacks = ctx.effectiveStacks(attackerId, RoundsCard.AIR_ACE);
        if (aceStacks > 0 && !sideShot && ctx.isAirborne(hit.attacker)) {
            hit.multiplier += (aceStacks == 1 ? 0.15 : 0.25);
            ctx.onConditionalProc(hit.attacker, RoundsCard.AIR_ACE);
        }

        if (!sideShot
                && ctx.hasCard(attackerId, RoundsCard.AIR_FLOOR_IS_LAVA)
                && ctx.isAirborne(hit.attacker)) {
            hit.multiplier += 0.20;
            ctx.onConditionalProc(hit.attacker, RoundsCard.AIR_FLOOR_IS_LAVA);
        }

        if (!sideShot
                && ctx.hasCard(attackerId, RoundsCard.AIR_RECOIL_FLIGHT)
                && hit.projectile
                && (firedWeapon == null || firedWeapon.supportsRecoilFlight())
                && ctx.isAirborne(hit.attacker)) {
            hit.multiplier += 0.25;
        }

        if (!sideShot && attackerState != null && nowMs <= attackerState.glideDashBuffUntilMs) {
            hit.flatBonus += 4.0;
            attackerState.glideDashBuffUntilMs = 0L;
        }

        if (!sideShot && attackerState != null && nowMs <= attackerState.wallJumpBuffUntilMs) {
            hit.flatBonus += 3.0;
            attackerState.wallJumpBuffUntilMs = 0L;
        }

        if (ctx.hasCard(attackerId, RoundsCard.AIR_FLAK)
                && ctx.isAirborne(hit.victim)
                && attackerState != null
                && attackerState.isReady(RoundsCard.AIR_FLAK, nowMs)) {
            hit.flatBonus += 3.5;
            attackerState.setCooldown(RoundsCard.AIR_FLAK, nowMs, 3_000L, cdr, false);
            Player victim = hit.victim;
            if (ctx.plugin() != null) {
                BukkitTask task =
                        Bukkit.getScheduler()
                                .runTask(
                                        ctx.plugin(),
                                        () -> {
                                            if (ctx.isFighting(victim) && !victim.isDead()) {
                                                Vector vel = victim.getVelocity();
                                                victim.setVelocity(
                                                        new Vector(
                                                                vel.getX(),
                                                                Math.max(vel.getY(), 0.38),
                                                                vel.getZ()));
                                            }
                                        });
                ctx.trackTask(task);
            }
            victim.getWorld()
                    .spawnParticle(
                            Particle.ELECTRIC_SPARK,
                            victim.getLocation().add(0.0, 1.0, 0.0),
                            14,
                            0.35,
                            0.5,
                            0.35,
                            0.08);
            victim.getWorld()
                    .playSound(
                            victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 1.5f);
            ctx.onConditionalProc(hit.attacker, RoundsCard.AIR_FLAK);
            ctx.sendProcToast(
                    hit.attacker,
                    I18n.tr("rounds.proc.generic", RoundsCard.AIR_FLAK.title())
                            .color(NamedTextColor.AQUA));
        }

        if (ctx.hasCard(attackerId, RoundsCard.AIR_DIVE_BOMB)
                && hit.melee
                && hit.attacker.getVelocity().getY() < -0.25
                && attackerState != null
                && attackerState.isReady(RoundsCard.AIR_DIVE_BOMB, nowMs)) {
            hit.flatBonus += 3.5;
            hit.knockbackMultiplier += 0.35;
            attackerState.setCooldown(RoundsCard.AIR_DIVE_BOMB, nowMs, 3_000L, cdr, false);
            hit.victim
                    .getWorld()
                    .spawnParticle(
                            Particle.CLOUD,
                            hit.victim.getLocation().add(0.0, 0.3, 0.0),
                            10,
                            0.4,
                            0.1,
                            0.4,
                            0.05);
            hit.victim
                    .getWorld()
                    .playSound(
                            hit.victim.getLocation(),
                            Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK,
                            0.9f,
                            0.8f);
            ctx.onConditionalProc(hit.attacker, RoundsCard.AIR_DIVE_BOMB);
            ctx.sendProcToast(
                    hit.attacker,
                    I18n.tr("rounds.proc.generic", RoundsCard.AIR_DIVE_BOMB.title())
                            .color(NamedTextColor.AQUA));
        }

        if (ctx.hasCard(attackerId, RoundsCard.AIR_HANG_TIME)
                && attackerState != null
                && attackerState.skyCharges > 0) {
            hit.flatBonus += attackerState.skyCharges * 2.0;
            hit.victim.addPotionEffect(
                    new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, true));
            attackerState.skyCharges = 0;
            hit.victim
                    .getWorld()
                    .spawnParticle(
                            Particle.END_ROD,
                            hit.victim.getLocation().add(0.0, 1.0, 0.0),
                            10,
                            0.3,
                            0.4,
                            0.3,
                            0.05);
            ctx.onConditionalProc(hit.attacker, RoundsCard.AIR_HANG_TIME);
            ctx.sendProcToast(
                    hit.attacker,
                    I18n.tr("rounds.proc.generic", RoundsCard.AIR_HANG_TIME.title())
                            .color(NamedTextColor.AQUA));
        }

        if (!sideShot && ctx.hasCard(attackerId, RoundsCard.PHY_PIERCE_SHOT)) {
            hit.armorIgnoreFraction = Math.max(hit.armorIgnoreFraction, 0.50);
        }

        if (!sideShot && ctx.hasCard(attackerId, RoundsCard.PHY_WALL_SLAM)) {
            hit.knockbackMultiplier += 0.35;
        }

        if (!sideShot && ctx.hasCard(attackerId, RoundsCard.PHY_HEAVY_CURSE)) {
            hit.knockbackMultiplier *= 1.60;
            if (hit.melee) {
                hit.multiplier += 0.25;
            }
        }

        if (!sideShot && ctx.hasCard(victimId, RoundsCard.PHY_TINY_BUG)) {
            hit.knockbackMultiplier *= 1.15;
        }

        if (projectile != null) {
            if (isWoolPierced(projectile)) {
                hit.flatBonus += 2.5;
            }
            int bounces =
                    projectile
                            .getPersistentDataContainer()
                            .getOrDefault(KEY_BOUNCES, PersistentDataType.INTEGER, 0);
            if (bounces > 0) {
                hit.multiplier += bounces * 0.25;
            }
        }
    }

    /** Handles {@code AIR_UPPERCUT} and {@code PHY_MAGNET_PULL} after a hit lands. */
    void onPostHit(
            Player attacker, Player victim, boolean melee, boolean isCrit, boolean isExplosion) {
        onPostHit(attacker, victim, melee, isCrit, isExplosion, false);
    }

    void onPostHit(
            Player attacker,
            Player victim,
            boolean melee,
            boolean isCrit,
            boolean isExplosion,
            boolean sideShot) {
        if (sideShot) return;
        if (attacker == null
                || victim == null
                || !ctx.isFighting(attacker)
                || !ctx.isFighting(victim)) {
            return;
        }
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        if (attackerState == null) return;

        long nowMs = ctx.nowMs();
        double cdr = ctx.playerCdr(attackerId);

        if (melee
                && !ctx.inProcDamage()
                && ctx.hasCard(attackerId, RoundsCard.PERK_THUNDER_SPIKE)
                && attackerState.isReady(RoundsCard.PERK_THUNDER_SPIKE, nowMs)) {
            RoundsFighterState victimState = ctx.state(victim.getUniqueId());
            UUID readyTarget = thunderSpikeReadyTarget.remove(attackerId);
            boolean hadModPass = nowMs - seenAttackModAtMs.getOrDefault(attackerId, 0L) <= 200L;
            boolean kbEligible =
                    hadModPass
                            ? victim.getUniqueId().equals(readyTarget)
                            : (victimState != null
                                    && attackerId.equals(victimState.kbTagAttacker)
                                    && nowMs - victimState.kbTagStartedMs <= 1_200L);
            if (kbEligible && ctx.arena().heightAboveGround(victim.getLocation()) > 0.4) {
                triggerThunderSpike(attacker, attackerState, victim, nowMs, cdr);
            }
        } else {
            thunderSpikeReadyTarget.remove(attackerId);
        }

        int uppercutStacks = ctx.effectiveStacks(attackerId, RoundsCard.AIR_UPPERCUT);
        if (melee && uppercutStacks > 0 && attackerState.isReady(RoundsCard.AIR_UPPERCUT, nowMs)) {
            long icd = uppercutStacks >= 2 ? 2_000L : 2_500L;
            attackerState.setCooldown(RoundsCard.AIR_UPPERCUT, nowMs, icd, cdr, false);
            double up = uppercutStacks >= 2 ? 0.42 : 0.32;
            if (ctx.isAirborne(attacker)) {
                up *= 1.5;
            }
            victim.setVelocity(victim.getVelocity().add(new Vector(0.0, up, 0.0)));
            victim.getWorld()
                    .spawnParticle(
                            Particle.CLOUD,
                            victim.getLocation().add(0.0, 0.5, 0.0),
                            6,
                            0.2,
                            0.1,
                            0.2,
                            0.04);
            ctx.onConditionalProc(attacker, RoundsCard.AIR_UPPERCUT);
        }

        if (((isCrit && melee) || isExplosion)
                && ctx.hasCard(attackerId, RoundsCard.PHY_MAGNET_PULL)
                && attackerState.isReady(RoundsCard.PHY_MAGNET_PULL, nowMs)) {
            scheduleMagnetPull(attacker, attackerState, victim.getLocation(), nowMs, cdr);
        }

        if (melee
                && !sideShot
                && !ctx.inProcDamage()
                && ctx.hasCard(attackerId, RoundsCard.PHY_MULTISHOT)
                && attackerState.isReady(RoundsCard.PHY_MULTISHOT, nowMs)) {
            fireMultishotSparkFan(attacker, attackerState, nowMs, cdr);
        }
    }

    /** Handles {@code PHY_MAGNET_PULL} around explosion centers (e.g., TNT Satchel / Swap TNT). */
    void onExplosionPull(Player attacker, Location center) {
        if (attacker == null
                || center == null
                || center.getWorld() == null
                || !ctx.isFighting(attacker)) {
            return;
        }
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        if (attackerState == null || !ctx.hasCard(attackerId, RoundsCard.PHY_MAGNET_PULL)) {
            return;
        }
        long nowMs = ctx.nowMs();
        if (!attackerState.isReady(RoundsCard.PHY_MAGNET_PULL, nowMs)) {
            return;
        }
        scheduleMagnetPull(attacker, attackerState, center, nowMs, ctx.playerCdr(attackerId));
    }

    private void scheduleMagnetPull(
            Player attacker,
            RoundsFighterState attackerState,
            Location center,
            long nowMs,
            double cdr) {
        if (center == null || center.getWorld() == null) return;
        Location vortexCenter = center.clone();
        World world = vortexCenter.getWorld();
        attackerState.setCooldown(RoundsCard.PHY_MAGNET_PULL, nowMs, 3_500L, cdr, false);
        spawnTelegraphCircle(world, vortexCenter, 5.5);
        world.playSound(vortexCenter, Sound.BLOCK_BEACON_AMBIENT, 0.8f, 1.6f);

        if (ctx.plugin() == null) return;
        BukkitTask midTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                ctx.plugin(),
                                () -> {
                                    if (ctx.isFighting(attacker)) {
                                        spawnTelegraphCircle(world, vortexCenter, 2.2);
                                    }
                                },
                                4L);
        ctx.trackTask(midTask);

        BukkitTask pullTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(attacker)) return;
                                    long pullNow = ctx.nowMs();
                                    boolean pulled =
                                            pullEnemiesToward(
                                                    attacker, vortexCenter, world, pullNow);
                                    world.spawnParticle(
                                            Particle.PORTAL,
                                            vortexCenter.clone().add(0.0, 1.0, 0.0),
                                            16,
                                            0.8,
                                            0.5,
                                            0.8,
                                            0.1);
                                    world.playSound(
                                            vortexCenter,
                                            Sound.BLOCK_BEACON_DEACTIVATE,
                                            0.8f,
                                            1.5f);
                                    if (pulled) {
                                        ctx.onConditionalProc(attacker, RoundsCard.PHY_MAGNET_PULL);
                                        ctx.sendProcToast(
                                                attacker,
                                                I18n.tr(
                                                                "rounds.proc.generic",
                                                                RoundsCard.PHY_MAGNET_PULL.title())
                                                        .color(NamedTextColor.LIGHT_PURPLE));
                                    }
                                },
                                8L);
        ctx.trackTask(pullTask);
    }

    private boolean pullEnemiesToward(Player attacker, Location center, World world, long nowMs) {
        if (world == null) return false;
        boolean pulled = false;
        Location centerEye = center.clone().add(0.0, 0.9, 0.0);
        for (Player other : ctx.aliveFighters()) {
            if (other.equals(attacker)) continue;
            if (!other.getWorld().equals(world)) continue;
            double distSq = other.getLocation().distanceSquared(center);
            if (distSq > 5.5 * 5.5) continue;

            if (!hasLineOfSight(world, centerEye, other.getEyeLocation())) continue;

            ctx.dealAbilityDamage(attacker, other, 3.5, "magic", false);
            RoundsFighterState enemyState = ctx.state(other.getUniqueId());
            if (ctx.isFighting(other) && (enemyState == null || enemyState.canControl(nowMs))) {
                if (enemyState != null) {
                    enemyState.markControlled(nowMs);
                }
                Vector pull = center.toVector().subtract(other.getLocation().toVector()).setY(0.0);
                if (distSq >= 0.25 && pull.lengthSquared() > 1e-6) {
                    pull.normalize().multiply(0.75);
                } else {
                    pull.zero();
                }
                pull.setY(0.28);
                other.setVelocity(pull);
            }
            pulled = true;
        }
        return pulled;
    }

    private static void spawnTelegraphCircle(World world, Location center, double radius) {
        if (world == null) return;
        int points = 16;
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2.0 * i) / points;
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            world.spawnParticle(Particle.PORTAL, x, center.getY() + 0.3, z, 1, 0.0, 0.0, 0.0, 0.02);
        }
    }

    private static boolean hasLineOfSight(World world, Location from, Location to) {
        if (world == null || !world.equals(to.getWorld())) return false;
        Vector dir = to.toVector().subtract(from.toVector());
        double dist = dir.length();
        if (dist < 1e-4) return true;
        return world.rayTraceBlocks(from, dir.normalize(), dist, FluidCollisionMode.NEVER, true)
                == null;
    }

    private void fireMultishotSparkFan(
            Player attacker, RoundsFighterState attackerState, long nowMs, double cdr) {
        attackerState.setCooldown(RoundsCard.PHY_MULTISHOT, nowMs, 2_500L, cdr, false);
        Location eye = attacker.getEyeLocation();
        World world = eye.getWorld();
        if (world == null) return;
        Vector baseDir = eye.getDirection().normalize();
        double[] anglesDeg = {-15.0, 0.0, 15.0};
        for (double deg : anglesDeg) {
            Vector dir = baseDir.clone().rotateAroundY(Math.toRadians(deg)).normalize();
            double maxDist = 7.0;
            RayTraceResult blockHit =
                    world.rayTraceBlocks(eye, dir, maxDist, FluidCollisionMode.NEVER, true);
            if (blockHit != null) {
                maxDist = Math.min(maxDist, blockHit.getHitPosition().distance(eye.toVector()));
            }
            RayTraceResult entityHit =
                    world.rayTraceEntities(
                            eye,
                            dir,
                            maxDist,
                            0.45,
                            e -> e instanceof Player p && !p.equals(attacker) && ctx.isFighting(p));
            double travelDist = maxDist;
            if (entityHit != null && entityHit.getHitEntity() instanceof Player target) {
                travelDist = Math.min(maxDist, entityHit.getHitPosition().distance(eye.toVector()));
                ctx.dealAbilityDamage(attacker, target, 2.5, "magic", false);
            }
            for (double d = 0.7; d <= travelDist; d += 0.65) {
                Location pt = eye.clone().add(dir.clone().multiply(d));
                world.spawnParticle(Particle.ELECTRIC_SPARK, pt, 1, 0.03, 0.03, 0.03, 0.0);
                world.spawnParticle(Particle.CRIT, pt, 1, 0.02, 0.02, 0.02, 0.0);
            }
        }
        world.playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 1.6f);
        ctx.onConditionalProc(attacker, RoundsCard.PHY_MULTISHOT);
        ctx.sendProcToast(
                attacker,
                I18n.tr("rounds.proc.generic", RoundsCard.PHY_MULTISHOT.title())
                        .color(NamedTextColor.AQUA));
    }

    private void triggerThunderSpike(
            Player attacker,
            RoundsFighterState attackerState,
            Player victim,
            long nowMs,
            double cdr) {
        attackerState.setCooldown(RoundsCard.PERK_THUNDER_SPIKE, nowMs, 3_000L, cdr, false);
        Vector vel = victim.getVelocity();
        vel.setY(-1.25);
        victim.setVelocity(vel);

        if (ctx.plugin() == null) return;
        final int[] ticks = {0};
        final BukkitTask[] handle = new BukkitTask[1];
        handle[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    ticks[0] += 2;
                                    if (!ctx.isFighting(attacker) || !ctx.isFighting(victim)) {
                                        if (handle[0] != null) handle[0].cancel();
                                        return;
                                    }
                                    boolean landed =
                                            ctx.arena().heightAboveGround(victim.getLocation())
                                                    <= 0.35;
                                    if (!landed && ticks[0] < 6) {
                                        return;
                                    }
                                    if (handle[0] != null) handle[0].cancel();

                                    Location impact = victim.getLocation().clone();
                                    World world = impact.getWorld();
                                    if (world == null) return;
                                    world.spawnParticle(
                                            Particle.CLOUD,
                                            impact.clone().add(0.0, 0.2, 0.0),
                                            16,
                                            1.0,
                                            0.15,
                                            1.0,
                                            0.06);
                                    world.spawnParticle(
                                            Particle.ELECTRIC_SPARK,
                                            impact.clone().add(0.0, 0.5, 0.0),
                                            18,
                                            1.0,
                                            0.4,
                                            1.0,
                                            0.08);
                                    world.playSound(
                                            impact,
                                            Sound.ENTITY_LIGHTNING_BOLT_THUNDER,
                                            0.8f,
                                            1.4f);

                                    for (Player enemy : ctx.aliveFighters()) {
                                        if (enemy.equals(attacker)
                                                || !enemy.getWorld().equals(world)) {
                                            continue;
                                        }
                                        if (enemy.getLocation().distanceSquared(impact)
                                                <= 3.5 * 3.5) {
                                            ctx.dealAbilityDamage(
                                                    attacker, enemy, 5.5, "lightning", false);
                                        }
                                    }
                                    ctx.onConditionalProc(attacker, RoundsCard.PERK_THUNDER_SPIKE);
                                    ctx.sendProcToast(
                                            attacker,
                                            I18n.tr("rounds.proc.thunder_spike")
                                                    .color(NamedTextColor.YELLOW));
                                },
                                2L,
                                2L);
        ctx.trackTask(handle[0]);
    }

    /** Handles {@code AIR_UPDRAFT} when an airborne victim takes damage. */
    void onDamaged(Player victim, Player attacker) {
        if (victim == null || !ctx.isFighting(victim)) return;
        UUID victimId = victim.getUniqueId();
        RoundsFighterState state = ctx.state(victimId);
        if (state == null) return;

        long nowMs = ctx.nowMs();
        if (ctx.hasCard(victimId, RoundsCard.AIR_UPDRAFT)
                && !ctx.hasCard(victimId, RoundsCard.PHY_HEAVY_CURSE)
                && ctx.isAirborne(victim)
                && state.isReady(RoundsCard.AIR_UPDRAFT, nowMs)) {
            state.setCooldown(
                    RoundsCard.AIR_UPDRAFT, nowMs, 5_000L, ctx.playerCdr(victimId), false);
            Vector vel = victim.getVelocity();
            victim.setVelocity(new Vector(vel.getX(), Math.max(vel.getY(), 0.55), vel.getZ()));
            victim.setFallDistance(0.0f);
            peakFall.remove(victimId);
            peakAirY.remove(victimId);
            victim.addPotionEffect(
                    new PotionEffect(PotionEffectType.SLOW_FALLING, 30, 0, false, true));
            ctx.grantAbsorption(victim, 2.0, 60);

            Location loc = victim.getLocation();
            victim.getWorld().spawnParticle(Particle.CLOUD, loc, 10, 0.3, 0.2, 0.3, 0.05);
            victim.getWorld().playSound(loc, Sound.ENTITY_BREEZE_JUMP, 0.9f, 1.2f);
            ctx.onConditionalProc(victim, RoundsCard.AIR_UPDRAFT);
            ctx.sendProcToast(
                    victim,
                    I18n.tr("rounds.proc.generic", RoundsCard.AIR_UPDRAFT.title())
                            .color(NamedTextColor.AQUA));
        }
    }

    private void tickFloorIsLava(
            Player p, UUID id, RoundsFighterState state, boolean airborne, long nowMs) {
        if (!ctx.hasCard(id, RoundsCard.AIR_FLOOR_IS_LAVA)) return;

        if (!airborne) {
            state.groundHeat += 0.1;
            if (state.groundHeat >= 2.5 && state.isReady(RoundsCard.AIR_FLOOR_IS_LAVA, nowMs)) {
                state.setCooldown(RoundsCard.AIR_FLOOR_IS_LAVA, nowMs, 1_000L, 0.0, true);
                ctx.dealAbilityDamage(null, p, 1.0, "magic", true);
                Location loc = p.getLocation();
                World world = p.getWorld();
                world.spawnParticle(
                        Particle.FLAME, loc.clone().add(0.0, 0.25, 0.0), 6, 0.25, 0.15, 0.25, 0.02);
                world.spawnParticle(
                        Particle.LAVA, loc.clone().add(0.0, 0.2, 0.0), 2, 0.2, 0.1, 0.2, 0.0);
            }
        } else {
            state.groundHeat = Math.max(0.0, state.groundHeat - 0.18);
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 0, false, false, true));
            long lastRegen = lastLavaRegenMs.getOrDefault(id, 0L);
            if (nowMs - lastRegen >= 1_000L || nowMs < lastRegen) {
                lastLavaRegenMs.put(id, nowMs);
                ctx.grantHeal(p, 0.5);
            }
        }
    }

    private void triggerGlideDash(Player p, UUID id, RoundsFighterState state, long nowMs) {
        state.setCooldown(RoundsCard.AIR_GLIDE_DASH, nowMs, 2_500L, ctx.playerCdr(id), false);
        state.glideDashBuffUntilMs = nowMs + 2_000L;
        Vector dash = p.getLocation().getDirection().normalize().multiply(1.25).setY(0.22);
        p.setVelocity(dash);
        p.setFallDistance(0.0f);
        peakFall.remove(id);
        peakAirY.remove(id);

        Location fx = p.getLocation().add(0.0, 0.8, 0.0);
        p.getWorld().spawnParticle(Particle.CLOUD, fx, 10, 0.3, 0.3, 0.3, 0.05);
        p.getWorld().playSound(fx, Sound.ENTITY_BREEZE_WIND_BURST, 0.8f, 1.2f);
        ctx.onMobilityTrigger(p);
        ctx.onConditionalProc(p, RoundsCard.AIR_GLIDE_DASH);
        ctx.sendProcToast(p, I18n.tr("rounds.proc.glide_dash").color(NamedTextColor.AQUA));
    }

    private void tickWallSlam(Player victim, RoundsFighterState victimState, long nowMs) {
        if (nowMs > victimState.kbTagUntilMs || victimState.kbTagAttacker == null) return;
        boolean movedOrElapsed =
                (nowMs - victimState.kbTagStartedMs >= 120L)
                        || (victimState.kbTagStartLoc != null
                                && victimState.kbTagStartLoc.getWorld() != null
                                && victimState.kbTagStartLoc.getWorld().equals(victim.getWorld())
                                && victim.getLocation().distanceSquared(victimState.kbTagStartLoc)
                                        >= 0.49);
        if (!movedOrElapsed) return;
        if (!isTouchingSolidWall(victim.getLocation())) return;

        Player attacker = ctx.player(victimState.kbTagAttacker);
        if (attacker == null || attacker.equals(victim) || !ctx.isFighting(attacker)) {
            return;
        }
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        if (attackerState == null) return;

        boolean wallSlamReady =
                ctx.hasCard(attackerId, RoundsCard.PHY_WALL_SLAM)
                        && attackerState.isReady(RoundsCard.PHY_WALL_SLAM, nowMs);
        boolean ricochetReady =
                ctx.hasCard(attackerId, RoundsCard.PHY_RICOCHET)
                        && attackerState.isReady(RoundsCard.PHY_RICOCHET, nowMs);
        if (!wallSlamReady && !ricochetReady) {
            return;
        }

        double cdr = ctx.playerCdr(attackerId);
        Location startLoc = victimState.kbTagStartLoc;
        victimState.kbTagUntilMs = 0L;
        victimState.kbTagStartedMs = 0L;
        victimState.kbTagAttacker = null;
        victimState.kbTagStartLoc = null;

        Location loc = victim.getLocation();
        if (wallSlamReady) {
            attackerState.setCooldown(RoundsCard.PHY_WALL_SLAM, nowMs, 2_500L, cdr, false);
            ctx.dealAbilityDamage(attacker, victim, 6.5, "physical", false);
            if (ctx.isFighting(victim)) {
                ctx.applyControl(
                        victim, new PotionEffect(PotionEffectType.SLOWNESS, 40, 2, false, true));
            }
            victim.getWorld().playSound(loc, Sound.BLOCK_ANVIL_LAND, 0.9f, 1.0f);
            victim.getWorld()
                    .spawnParticle(
                            Particle.CRIT, loc.clone().add(0.0, 1.0, 0.0), 12, 0.3, 0.4, 0.3, 0.1);
            ctx.onConditionalProc(attacker, RoundsCard.PHY_WALL_SLAM);
            ctx.sendProcToast(
                    attacker, I18n.tr("rounds.proc.wall_slam").color(NamedTextColor.GOLD));
        }

        if (ricochetReady && ctx.isFighting(victim)) {
            attackerState.setCooldown(RoundsCard.PHY_RICOCHET, nowMs, 2_500L, cdr, false);
            ctx.dealAbilityDamage(attacker, victim, 5.0, "physical", false);
            if (ctx.isFighting(victim)) {
                Vector away = wallBounceAwayVector(loc, startLoc, attacker.getLocation());
                victim.setVelocity(away.multiply(0.75).setY(0.32));
            }
            victim.getWorld().playSound(loc, Sound.BLOCK_SLIME_BLOCK_HIT, 0.9f, 1.2f);
            victim.getWorld()
                    .spawnParticle(
                            Particle.CRIT, loc.clone().add(0.0, 1.0, 0.0), 10, 0.3, 0.4, 0.3, 0.08);
            ctx.onConditionalProc(attacker, RoundsCard.PHY_RICOCHET);
            ctx.sendProcToast(
                    attacker,
                    I18n.tr("rounds.proc.generic", RoundsCard.PHY_RICOCHET.title())
                            .color(NamedTextColor.AQUA));
        }
    }

    private static Vector wallBounceAwayVector(
            Location victimLoc, Location startLoc, Location attackerLoc) {
        World world = victimLoc.getWorld();
        Vector away = new Vector();
        if (world != null) {
            int yLow = Location.locToBlock(victimLoc.getY() + 0.4);
            int yHigh = Location.locToBlock(victimLoc.getY() + 1.25);
            for (double[] dir : WALL_DIRECTIONS) {
                int bx = Location.locToBlock(victimLoc.getX() + dir[0] * 0.58);
                int bz = Location.locToBlock(victimLoc.getZ() + dir[1] * 0.58);
                if (world.getBlockAt(bx, yLow, bz).isSolid()
                        || world.getBlockAt(bx, yHigh, bz).isSolid()) {
                    away.add(new Vector(-dir[0], 0.0, -dir[1]));
                }
            }
        }
        if (away.lengthSquared() < 1e-6
                && startLoc != null
                && world != null
                && world.equals(startLoc.getWorld())) {
            away = startLoc.toVector().subtract(victimLoc.toVector()).setY(0.0);
        }
        if (away.lengthSquared() < 1e-6
                && attackerLoc != null
                && world != null
                && world.equals(attackerLoc.getWorld())) {
            away = attackerLoc.toVector().subtract(victimLoc.toVector()).setY(0.0);
        }
        if (away.lengthSquared() < 1e-6) {
            return new Vector(1.0, 0.0, 0.0);
        }
        return away.normalize();
    }

    private void tickMineWool(
            Player p, UUID id, RoundsFighterState state, RoundsArena arena, long nowMs) {
        boolean emitSpark = nowMs - lastMineParticleMs >= 400L || nowMs < lastMineParticleMs;
        if (emitSpark) {
            lastMineParticleMs = nowMs;
        }

        World world = p.getWorld();
        Location feet = p.getLocation();
        Location waist = feet.clone().add(0.0, 0.5, 0.0);

        for (RoundsArena.PlacedWool wool : arena.allPlacedWool()) {
            if (!wool.armedMine() || nowMs - wool.placedAtMs() < 1_200L) continue;
            Location center =
                    new Location(
                            world,
                            wool.pos().x() + 0.5,
                            wool.pos().y() + 0.5,
                            wool.pos().z() + 0.5);

            if (emitSpark) {
                world.spawnParticle(
                        Particle.DUST,
                        center.clone().add(0.0, 0.65, 0.0),
                        2,
                        0.15,
                        0.05,
                        0.15,
                        0.0,
                        MINE_SPARK);
            }

            if (wool.owner() == null || wool.owner().equals(id)) continue;
            if (nowMs - state.lastMineHitMs < 1_000L) continue;
            double minDistSq =
                    Math.min(feet.distanceSquared(center), waist.distanceSquared(center));
            if (minDistSq > 1.8 * 1.8) continue;

            arena.removeWool(wool.pos());
            world.spawnParticle(Particle.EXPLOSION, center, 1, 0.1, 0.1, 0.1, 0.0);
            world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);

            Player owner = ctx.player(wool.owner());
            Player validAttacker = owner != null && ctx.isFighting(owner) ? owner : null;
            ctx.dealAbilityDamage(validAttacker, p, 5.5, "explosion", false);
            state.lastMineHitMs = nowMs;

            if (ctx.isFighting(p)) {
                Vector vel = p.getVelocity();
                p.setVelocity(new Vector(vel.getX(), Math.max(vel.getY(), 0.78), vel.getZ()));
                if (validAttacker != null) {
                    ctx.tagKnockback(p, validAttacker, 0.65);
                }
            }
        }
    }

    private void tickCoverBreaker(
            Player p, UUID id, RoundsFighterState state, RoundsArena arena, long nowMs) {
        if (!ctx.hasCard(id, RoundsCard.PHY_BREAKER)) return;

        if (p.hasPotionEffect(PotionEffectType.SLOWNESS)) {
            p.removePotionEffect(PotionEffectType.SLOWNESS);
        }

        boolean broke = false;
        Location base = p.getLocation();
        World world = base.getWorld();
        if (world == null) return;

        // Defuse enemy armed mines on contact / before they explode.
        Location waist = base.clone().add(0.0, 0.5, 0.0);
        for (RoundsArena.PlacedWool wool : arena.allPlacedWool()) {
            if (!wool.armedMine() || wool.owner() == null || wool.owner().equals(id)) continue;
            Location center =
                    new Location(
                            world,
                            wool.pos().x() + 0.5,
                            wool.pos().y() + 0.5,
                            wool.pos().z() + 0.5);
            double minDistSq =
                    Math.min(base.distanceSquared(center), waist.distanceSquared(center));
            if (minDistSq <= 2.1 * 2.1) {
                arena.removeWool(wool.pos());
                world.playSound(center, Sound.BLOCK_WOOL_BREAK, 0.8f, 1.1f);
                world.playSound(center, Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 1.4f);
                world.spawnParticle(Particle.SMOKE, center, 6, 0.2, 0.2, 0.2, 0.02);
                broke = true;
            }
        }

        // Break enemy placed wool and cobwebs intersecting player's feet/body even when not
        // sprinting.
        double[] bodyOffsets = {-0.4, 0.0, 0.4};
        double[] heights = {0.1, 0.9, 1.5};
        for (double ox : bodyOffsets) {
            for (double oz : bodyOffsets) {
                for (double dy : heights) {
                    Block block = base.clone().add(ox, dy, oz).getBlock();
                    if (tryBreakCoverBlock(id, arena, block)) {
                        broke = true;
                    }
                }
            }
        }

        Vector flatDir = base.getDirection().setY(0.0);
        if (flatDir.lengthSquared() >= 1e-6) {
            flatDir.normalize();
            double[] forwardSteps = {0.75, 1.2};
            for (double step : forwardSteps) {
                for (double dy : new double[] {0.2, 1.2}) {
                    Block block =
                            base.clone()
                                    .add(flatDir.getX() * step, dy, flatDir.getZ() * step)
                                    .getBlock();
                    if (tryBreakCoverBlock(id, arena, block)) {
                        broke = true;
                    }
                }
            }
        }

        if (broke && state.isReady(RoundsCard.PHY_BREAKER, nowMs)) {
            state.setCooldown(RoundsCard.PHY_BREAKER, nowMs, 2_000L, ctx.playerCdr(id), false);
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 1, false, true));
            ctx.grantAbsorption(p, 3.0, 80);
            ctx.onConditionalProc(p, RoundsCard.PHY_BREAKER);
            ctx.sendProcToast(
                    p,
                    I18n.tr("rounds.proc.generic", RoundsCard.PHY_BREAKER.title())
                            .color(NamedTextColor.YELLOW));
        }
    }

    private static boolean tryBreakCoverBlock(UUID playerId, RoundsArena arena, Block block) {
        RoundsArena.PlacedWool wool = arena.placedWool(block);
        boolean enemyWool = wool != null && wool.owner() != null && !wool.owner().equals(playerId);
        if (enemyWool) {
            arena.removeWool(wool.pos());
            block.getWorld()
                    .playSound(
                            block.getLocation().add(0.5, 0.5, 0.5),
                            Sound.BLOCK_WOOL_BREAK,
                            0.8f,
                            1.1f);
            return true;
        }
        if (block.getType() == Material.COBWEB) {
            block.setType(Material.AIR, false);
            block.getWorld()
                    .playSound(
                            block.getLocation().add(0.5, 0.5, 0.5),
                            Sound.BLOCK_WOOL_BREAK,
                            0.8f,
                            0.9f);
            return true;
        }
        return false;
    }

    /** Records active {@code PERK_FLAME_DASH} spots on non-ground mobility triggers. */
    void onMobilityTrigger(Player player) {
        if (player == null || !ctx.isFighting(player)) return;
        UUID id = player.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.PERK_FLAME_DASH)) return;
        recordFlameSpot(id, player.getLocation(), ctx.nowMs());
    }

    /** Records start and end {@code PERK_FLAME_DASH} spots for blink/teleport mobility. */
    void onMobilityTrigger(Player player, Location from, Location to) {
        if (player == null || !ctx.isFighting(player)) return;
        UUID id = player.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.PERK_FLAME_DASH)) return;
        long nowMs = ctx.nowMs();
        if (from != null) recordFlameSpot(id, from, nowMs);
        if (to != null) recordFlameSpot(id, to, nowMs);
    }

    private void recordFlameSpot(UUID ownerId, Location loc, long nowMs) {
        if (loc == null || loc.getWorld() == null) return;
        Deque<FlameSpot> spots = flameTrails.computeIfAbsent(ownerId, unused -> new ArrayDeque<>());
        while (!spots.isEmpty() && nowMs >= spots.peekFirst().expiresAtMs()) {
            spots.removeFirst();
        }
        FlameSpot last = spots.peekLast();
        if (last != null
                && last.loc().getWorld() != null
                && last.loc().getWorld().equals(loc.getWorld())
                && last.loc().distanceSquared(loc) < 0.09
                && (last.expiresAtMs() - nowMs) > FLAME_TRAIL_LIFETIME_MS - 100L) {
            return;
        }
        while (spots.size() >= FLAME_TRAIL_MAX_SPOTS) {
            spots.removeFirst();
        }
        spots.addLast(new FlameSpot(loc.clone(), nowMs + FLAME_TRAIL_LIFETIME_MS));
    }

    private void tickFlameTrail(Player owner, UUID ownerId, RoundsFighterState state, long nowMs) {
        Deque<FlameSpot> spots = flameTrails.get(ownerId);
        if (spots == null || spots.isEmpty()) return;
        while (!spots.isEmpty() && nowMs >= spots.peekFirst().expiresAtMs()) {
            spots.removeFirst();
        }
        if (spots.isEmpty()) {
            flameTrails.remove(ownerId);
            return;
        }
        long prevTick = lastFlameTickMs.getOrDefault(ownerId, 0L);
        if (nowMs - prevTick < FLAME_TRAIL_TICK_MS && nowMs >= prevTick) {
            return;
        }
        lastFlameTickMs.put(ownerId, nowMs);

        for (FlameSpot spot : spots) {
            Location at = spot.loc();
            World w = at.getWorld();
            if (w == null) continue;
            w.spawnParticle(
                    Particle.FLAME, at.clone().add(0.0, 0.25, 0.0), 4, 0.25, 0.1, 0.25, 0.01);
            for (Player enemy : ctx.aliveFighters()) {
                if (enemy.equals(owner) || !enemy.getWorld().equals(w)) continue;
                Location eFeet = enemy.getLocation();
                Location eMid = eFeet.clone().add(0.0, 0.5, 0.0);
                double distSq = Math.min(eFeet.distanceSquared(at), eMid.distanceSquared(at));
                if (distSq > FLAME_TRAIL_RADIUS_SQ) continue;

                UUID enemyId = enemy.getUniqueId();
                long lastHit = lastFlameDmgMs.getOrDefault(enemyId, 0L);
                if (nowMs - lastHit < FLAME_TRAIL_DMG_CD_MS && nowMs >= lastHit) continue;
                lastFlameDmgMs.put(enemyId, nowMs);

                int burnTicks = RoundsElementalStance.adjustBurnTicks(ctx, enemy, 40, nowMs);
                if (burnTicks > 0) {
                    enemy.setFireTicks(Math.max(enemy.getFireTicks(), burnTicks));
                }
                ctx.dealAbilityDamage(owner, enemy, 2.0, "fire", false);
                ctx.onConditionalProc(owner, RoundsCard.PERK_FLAME_DASH);
            }
        }
    }

    private static Vector wallJumpAwayVector(Location loc) {
        World world = loc.getWorld();
        if (world == null) return null;
        double[][] cardinal = {{1.0, 0.0}, {-1.0, 0.0}, {0.0, 1.0}, {0.0, -1.0}};
        double[] dists = {0.45, 0.72, 0.90};
        double[] heights = {0.2, 1.1};
        Vector away = new Vector();
        boolean found = false;
        for (double[] dir : cardinal) {
            boolean hit = false;
            for (double d : dists) {
                int bx = Location.locToBlock(loc.getX() + dir[0] * d);
                int bz = Location.locToBlock(loc.getZ() + dir[1] * d);
                for (double dy : heights) {
                    int by = Location.locToBlock(loc.getY() + dy);
                    if (world.getBlockAt(bx, by, bz).isSolid()) {
                        hit = true;
                        break;
                    }
                }
                if (hit) break;
            }
            if (hit) {
                found = true;
                away.add(new Vector(-dir[0], 0.0, -dir[1]));
            }
        }
        if (!found) return null;
        if (away.lengthSquared() < 1e-6) {
            Vector back = loc.getDirection().setY(0.0).multiply(-1.0);
            return back.lengthSquared() >= 1e-6 ? back : new Vector(1.0, 0.0, 0.0);
        }
        return away;
    }

    static boolean isSideShot(Projectile proj) {
        return proj != null
                && proj.getPersistentDataContainer()
                        .has(KEY_MULTISHOT_SIDE, PersistentDataType.BYTE);
    }

    static boolean isWoolPierced(Projectile proj) {
        return proj != null
                && proj.getPersistentDataContainer().has(KEY_WOOL_PIERCED, PersistentDataType.BYTE);
    }

    static boolean isEnderShot(Projectile proj) {
        return proj != null
                && proj.getPersistentDataContainer().has(KEY_ENDER_SHOT, PersistentDataType.BYTE);
    }

    static boolean isDerivedProjectile(Projectile proj) {
        return proj != null
                && proj.getPersistentDataContainer().has(KEY_DERIVED_PROJ, PersistentDataType.BYTE);
    }

    static RoundsCard resolveWeapon(Projectile proj) {
        if (proj == null) return null;
        var pdc = proj.getPersistentDataContainer();
        String cardId = pdc.get(KEY_PROJ_WEAPON, PersistentDataType.STRING);
        if (cardId != null) {
            RoundsCard card = RoundsCard.byId(cardId);
            if (card != null) return card;
        }
        String tag = pdc.get(KEY_WEAPON_PROJ_TAG, PersistentDataType.STRING);
        if (tag != null) {
            return switch (tag) {
                case "flame_arrow" -> RoundsCard.W_FLAME_BOW;
                case "rail_arrow" -> RoundsCard.W_RAIL_CROSSBOW;
                case "cryo_orb" -> RoundsCard.W_FROST_ORBS;
                case "harpoon" -> RoundsCard.W_HARPOON;
                case "web_cocoon" -> RoundsCard.W_SPIDER_COCOON;
                case "void_pearl" -> RoundsCard.W_VOID_PEARLS;
                default -> null;
            };
        }
        if (proj instanceof Trident) {
            return RoundsCard.W_HARPOON;
        }
        return null;
    }

    static Location resolveOrigin(Projectile proj) {
        if (proj == null || proj.getWorld() == null) return null;
        String raw =
                proj.getPersistentDataContainer().get(KEY_PROJ_ORIGIN, PersistentDataType.STRING);
        if (raw == null) return null;
        String[] parts = raw.split(",");
        if (parts.length < 3) return null;
        try {
            return new Location(
                    proj.getWorld(),
                    Double.parseDouble(parts[0]),
                    Double.parseDouble(parts[1]),
                    Double.parseDouble(parts[2]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static float resolveForce(Projectile proj, float fallback) {
        if (proj == null) return fallback;
        Float recorded =
                proj.getPersistentDataContainer().get(KEY_ARROW_FORCE, PersistentDataType.FLOAT);
        return recorded != null ? recorded : fallback;
    }

    private static RoundsCard resolveFiredWeapon(Player shooter, Projectile proj) {
        RoundsCard resolved = resolveWeapon(proj);
        if (resolved != null) return resolved;
        if (shooter == null || proj instanceof Trident) return null;
        if (proj instanceof AbstractArrow) {
            RoundsCard main = cardFromItem(shooter.getInventory().getItemInMainHand());
            if (main == RoundsCard.W_RAIL_CROSSBOW || main == RoundsCard.W_FLAME_BOW) {
                return main;
            }
            RoundsCard off = cardFromItem(shooter.getInventory().getItemInOffHand());
            if (off == RoundsCard.W_RAIL_CROSSBOW || off == RoundsCard.W_FLAME_BOW) {
                return off;
            }
        }
        return null;
    }

    private static RoundsCard cardFromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id =
                item.getItemMeta()
                        .getPersistentDataContainer()
                        .get(RoundsWeaponPack.CARD_KEY, PersistentDataType.STRING);
        return RoundsCard.byId(id);
    }

    private static boolean isTouchingSolidWall(Location loc) {
        World world = loc.getWorld();
        if (world == null) return false;
        int yLow = Location.locToBlock(loc.getY() + 0.4);
        int yHigh = Location.locToBlock(loc.getY() + 1.25);
        for (double[] dir : WALL_DIRECTIONS) {
            int bx = Location.locToBlock(loc.getX() + dir[0] * 0.58);
            int bz = Location.locToBlock(loc.getZ() + dir[1] * 0.58);
            if (world.getBlockAt(bx, yLow, bz).isSolid()
                    || world.getBlockAt(bx, yHigh, bz).isSolid()) {
                return true;
            }
        }
        return false;
    }

    private void spawnSideShot(Player shooter, Projectile original, double yawRadians) {
        Vector rotated = original.getVelocity().clone().rotateAroundY(yawRadians);
        Projectile side =
                cloneProjectile(
                        original,
                        original.getLocation(),
                        rotated,
                        shooter,
                        child -> {
                            var dstPdc = child.getPersistentDataContainer();
                            original.getPersistentDataContainer().copyTo(dstPdc, true);
                            dstPdc.remove(KEY_RICOCHET_LEFT);
                            dstPdc.remove(KEY_BOUNCES);
                            dstPdc.remove(KEY_ENDER_SHOT);
                            dstPdc.remove(KEY_WOOL_PIERCED);
                            dstPdc.set(KEY_DERIVED_PROJ, PersistentDataType.BYTE, (byte) 1);
                            dstPdc.set(KEY_MULTISHOT_SIDE, PersistentDataType.BYTE, (byte) 1);
                        });
        if (side == null) return;
        ctx.onProjectileCloned(original, side, false);
        ctx.trackEntity(side);
    }

    private static Projectile cloneProjectile(
            Projectile source,
            Location loc,
            Vector velocity,
            Player shooter,
            java.util.function.Consumer<Projectile> preAddCustomizer) {
        World world = loc.getWorld();
        if (world == null) return null;

        Projectile spawned;
        if (source instanceof SpectralArrow srcArrow) {
            spawned =
                    world.spawn(
                            loc,
                            SpectralArrow.class,
                            a -> {
                                copyArrowProps(srcArrow, a, velocity, shooter);
                                if (preAddCustomizer != null) preAddCustomizer.accept(a);
                            });
        } else if (source instanceof Trident srcTrident) {
            spawned =
                    world.spawn(
                            loc,
                            Trident.class,
                            a -> {
                                copyArrowProps(srcTrident, a, velocity, shooter);
                                if (preAddCustomizer != null) preAddCustomizer.accept(a);
                            });
        } else if (source instanceof Arrow srcArrow) {
            spawned =
                    world.spawn(
                            loc,
                            Arrow.class,
                            a -> {
                                copyArrowProps(srcArrow, a, velocity, shooter);
                                if (preAddCustomizer != null) preAddCustomizer.accept(a);
                            });
        } else if (source instanceof Snowball srcSnowball) {
            spawned =
                    world.spawn(
                            loc,
                            Snowball.class,
                            s -> {
                                s.setShooter(shooter);
                                s.setVelocity(velocity);
                                s.setFireTicks(srcSnowball.getFireTicks());
                                s.setItem(srcSnowball.getItem());
                                s.setPersistent(false);
                                if (preAddCustomizer != null) preAddCustomizer.accept(s);
                            });
        } else {
            return null;
        }
        return spawned.isValid() ? spawned : null;
    }

    private static void copyArrowProps(
            AbstractArrow src, AbstractArrow dst, Vector velocity, Player shooter) {
        dst.setShooter(shooter);
        dst.setVelocity(velocity);
        dst.setDamage(src.getDamage());
        dst.setCritical(src.isCritical());
        dst.setFireTicks(src.getFireTicks());
        dst.setGravity(src.hasGravity());
        dst.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        dst.setPersistent(false);
    }

    private static void addModifier(
            Player player,
            Attribute attribute,
            NamespacedKey key,
            double amount,
            Operation operation) {
        AttributeInstance attr = player.getAttribute(attribute);
        if (attr == null) return;
        if (attr.getModifier(key) != null) {
            attr.removeModifier(key);
        }
        attr.addTransientModifier(new AttributeModifier(key, amount, operation));
    }

    private static void removeModifier(Player player, Attribute attribute, NamespacedKey key) {
        AttributeInstance attr = player.getAttribute(attribute);
        if (attr != null && attr.getModifier(key) != null) {
            attr.removeModifier(key);
        }
    }

    private static void clearAttributeModifiers(Player player) {
        removeModifier(player, Attribute.MAX_HEALTH, KEY_MAX_HEALTH);
        removeModifier(player, Attribute.SCALE, KEY_SCALE);
        removeModifier(player, Attribute.MOVEMENT_SPEED, KEY_SPEED);
        removeModifier(player, Attribute.GRAVITY, KEY_GRAVITY);
        removeModifier(player, Attribute.JUMP_STRENGTH, KEY_JUMP);
        removeModifier(player, Attribute.SAFE_FALL_DISTANCE, KEY_SAFE_FALL);
        removeModifier(player, Attribute.ENTITY_INTERACTION_RANGE, KEY_REACH);
        removeModifier(player, Attribute.KNOCKBACK_RESISTANCE, KEY_KB_RESIST);
    }
}
