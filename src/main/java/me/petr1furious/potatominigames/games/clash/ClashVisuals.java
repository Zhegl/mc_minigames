package me.petr1furious.potatominigames.games.clash;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Evoker;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Piglin;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Vindicator;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Live Bukkit entity renderer for {@link ClashSimulation}. Spawns AI-disabled mobs, 3D BlockDisplay
 * buildings, floating TextDisplay HP/status bars, attack &amp; projectile trails, spell flight
 * arcs, and freeze zone rings with guaranteed zero-leak {@link #clear()} cleanup.
 */
final class ClashVisuals implements ClashSimulation.Events {
    private static final int HP_BAR_SEGMENTS = 8;
    private static final Color GOBLIN_GREEN = Color.fromRGB(0x22C55E);
    private static final Color ICE_BLUE = Color.fromRGB(0x7DD3FC);
    private static final Color ZAP_CYAN = Color.fromRGB(0x38BDF8);
    private static final Color BARREL_WOOD = Color.fromRGB(0x92400E);

    private record LabelKey(
            int hp,
            int maxHp,
            boolean deploying,
            boolean frozen,
            boolean stunned,
            boolean charged,
            int infernoStage) {}

    private static final class UnitVisual {
        final int unitId;
        final Mob mob;
        final List<BlockDisplay> buildingParts;
        final BlockDisplay turretPart;
        final TextDisplay hpBar;
        final double labelHeight;
        LabelKey lastLabel;

        UnitVisual(
                int unitId,
                Mob mob,
                List<BlockDisplay> buildingParts,
                BlockDisplay turretPart,
                TextDisplay hpBar,
                double labelHeight) {
            this.unitId = unitId;
            this.mob = mob;
            this.buildingParts = buildingParts;
            this.turretPart = turretPart;
            this.hpBar = hpBar;
            this.labelHeight = labelHeight;
        }
    }

    private static final class SpellFlightVisual {
        final int spellId;
        final ClashCard card;
        final double targetX;
        final double targetZ;
        final BlockDisplay display;

        SpellFlightVisual(
                int spellId, ClashCard card, double targetX, double targetZ, BlockDisplay display) {
            this.spellId = spellId;
            this.card = card;
            this.targetX = targetX;
            this.targetZ = targetZ;
            this.display = display;
        }
    }

    private final World world;
    private final Map<Integer, UnitVisual> visuals = new HashMap<>();
    private final Map<Integer, SpellFlightVisual> spellFlights = new HashMap<>();
    private final Set<Entity> trackedEntities = new HashSet<>();

    ClashVisuals(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    int trackedEntityCount() {
        return trackedEntities.size();
    }

    /**
     * Refreshes all active unit HP bars, status effects, and prunes visuals for removed units or
     * spells. Safe to call once per simulation tick after {@link ClashSimulation#step}.
     */
    void syncAll(ClashSimulation simulation) {
        if (simulation == null) {
            return;
        }
        Set<Integer> aliveIds = new HashSet<>();
        for (ClashUnit unit : simulation.units()) {
            if (!unit.isAlive()) {
                continue;
            }
            aliveIds.add(unit.id());
            UnitVisual visual = visuals.get(unit.id());
            if (visual == null) {
                onUnitSpawned(unit);
                visual = visuals.get(unit.id());
            }
            if (visual != null) {
                updateHpBar(visual, unit);
                if (unit.isFrozen()) {
                    world.spawnParticle(
                            Particle.SNOWFLAKE,
                            unit.x(),
                            unit.y() + 1.0,
                            unit.z(),
                            2,
                            0.3,
                            0.4,
                            0.3,
                            0.01);
                } else if (unit.isStunned()) {
                    world.spawnParticle(
                            Particle.ELECTRIC_SPARK,
                            unit.x(),
                            unit.y() + 1.2,
                            unit.z(),
                            3,
                            0.25,
                            0.3,
                            0.25,
                            0.02);
                } else if (unit.isCharged()) {
                    world.spawnParticle(
                            Particle.FLAME,
                            unit.x(),
                            unit.y() + 0.4,
                            unit.z(),
                            2,
                            0.2,
                            0.1,
                            0.2,
                            0.02);
                } else if (unit.isBuilding() && unit.card() == ClashCard.TOMBSTONE) {
                    world.spawnParticle(
                            Particle.SOUL,
                            unit.x(),
                            unit.y() + 1.1,
                            unit.z(),
                            1,
                            0.25,
                            0.2,
                            0.25,
                            0.01);
                }
            }
        }

        Iterator<Map.Entry<Integer, UnitVisual>> it = visuals.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, UnitVisual> entry = it.next();
            if (!aliveIds.contains(entry.getKey())) {
                despawnVisual(entry.getValue());
                it.remove();
            }
        }

        Set<Integer> activeSpellIds = new HashSet<>();
        for (ClashSimulation.PendingSpell spell : simulation.pendingSpells()) {
            activeSpellIds.add(spell.id());
        }
        Iterator<Map.Entry<Integer, SpellFlightVisual>> spellIt =
                spellFlights.entrySet().iterator();
        while (spellIt.hasNext()) {
            Map.Entry<Integer, SpellFlightVisual> entry = spellIt.next();
            if (!activeSpellIds.contains(entry.getKey())) {
                despawnEntity(entry.getValue().display);
                spellIt.remove();
            }
        }
    }

    @Override
    public void onUnitSpawned(ClashUnit unit) {
        if (unit == null || visuals.containsKey(unit.id())) {
            return;
        }
        UnitVisual visual = unit.isBuilding() ? spawnBuildingVisual(unit) : spawnTroopVisual(unit);
        visuals.put(unit.id(), visual);
        updateHpBar(visual, unit);

        Particle.DustOptions dust = new Particle.DustOptions(unit.team().bukkitColor(), 1.1f);
        world.spawnParticle(
                Particle.DUST, unit.x(), unit.y() + 0.6, unit.z(), 8, 0.35, 0.35, 0.35, dust);
    }

    @Override
    public void onUnitMoved(ClashUnit unit) {
        if (unit == null) {
            return;
        }
        UnitVisual visual = visuals.get(unit.id());
        if (visual == null) {
            onUnitSpawned(unit);
            visual = visuals.get(unit.id());
        }
        if (visual == null) {
            return;
        }

        if (visual.mob != null && visual.mob.isValid()) {
            Location loc = new Location(world, unit.x(), unit.y(), unit.z(), unit.yaw(), 0.0f);
            visual.mob.teleport(loc);
            visual.mob.setRotation(unit.yaw(), 0.0f);
        }
        if (visual.hpBar != null && visual.hpBar.isValid()) {
            visual.hpBar.teleport(
                    new Location(world, unit.x(), unit.y() + visual.labelHeight, unit.z()));
        }
        if (unit.isCharged()) {
            world.spawnParticle(
                    Particle.CRIT, unit.x(), unit.y() + 0.3, unit.z(), 2, 0.15, 0.1, 0.15, 0.02);
        }
    }

    @Override
    public void onUnitAttacked(
            ClashUnit attacker,
            double targetX,
            double targetY,
            double targetZ,
            boolean ranged,
            boolean charged,
            int infernoStage) {
        if (attacker == null) {
            return;
        }
        UnitVisual visual = visuals.get(attacker.id());
        if (visual != null) {
            if (visual.mob != null && visual.mob.isValid()) {
                visual.mob.setRotation(attacker.yaw(), 0.0f);
                if (!ranged) {
                    visual.mob.swingMainHand();
                }
            }
            if (visual.turretPart != null && visual.turretPart.isValid()) {
                Location turretLoc = visual.turretPart.getLocation();
                turretLoc.setYaw(attacker.yaw());
                visual.turretPart.teleport(turretLoc);
            }
            updateHpBar(visual, attacker);
        }

        double fromX = attacker.x();
        double fromY =
                attacker.y() + (attacker.isBuilding() ? 1.6 : (attacker.isFlying() ? 0.5 : 1.3));
        double fromZ = attacker.z();

        if (!ranged) {
            if (attacker.card() == ClashCard.VALKYRIE) {
                world.spawnParticle(
                        Particle.SWEEP_ATTACK,
                        attacker.x(),
                        attacker.y() + 1.0,
                        attacker.z(),
                        4,
                        0.9,
                        0.15,
                        0.9,
                        0.0);
                spawnRing(
                        attacker.x(),
                        attacker.y() + 0.8,
                        attacker.z(),
                        attacker.stats().splashRadius(),
                        14,
                        new Particle.DustOptions(attacker.team().bukkitColor(), 1.0f));
                world.playSound(
                        new Location(world, attacker.x(), attacker.y(), attacker.z()),
                        Sound.ENTITY_PLAYER_ATTACK_SWEEP,
                        0.55f,
                        1.15f);
            } else if (charged) {
                world.spawnParticle(
                        Particle.CRIT, targetX, targetY, targetZ, 16, 0.4, 0.4, 0.4, 0.15);
                world.spawnParticle(
                        Particle.FLAME, targetX, targetY, targetZ, 10, 0.35, 0.35, 0.35, 0.06);
                world.playSound(
                        new Location(world, targetX, targetY, targetZ),
                        Sound.ENTITY_PLAYER_ATTACK_CRIT,
                        0.85f,
                        0.9f);
            } else {
                world.spawnParticle(
                        Particle.CRIT, targetX, targetY, targetZ, 4, 0.2, 0.2, 0.2, 0.05);
            }
            return;
        }

        if (attacker.card() == ClashCard.INFERNO_TOWER) {
            Color beamColor =
                    switch (infernoStage) {
                        case 3 -> Color.fromRGB(0xEF4444);
                        case 2 -> Color.fromRGB(0xF97316);
                        default -> Color.fromRGB(0xFACC15);
                    };
            float size = infernoStage == 3 ? 1.8f : (infernoStage == 2 ? 1.3f : 0.9f);
            drawBeam(
                    fromX,
                    fromY + 0.5,
                    fromZ,
                    targetX,
                    targetY,
                    targetZ,
                    12,
                    new Particle.DustOptions(beamColor, size));
            if (infernoStage >= 2) {
                world.spawnParticle(
                        Particle.FLAME,
                        targetX,
                        targetY,
                        targetZ,
                        infernoStage * 3,
                        0.2,
                        0.2,
                        0.2,
                        0.03);
            }
            return;
        }

        if (attacker.card() == ClashCard.WIZARD || attacker.card() == ClashCard.BABY_DRAGON) {
            drawParticleLine(fromX, fromY, fromZ, targetX, targetY, targetZ, 8, Particle.FLAME);
            world.spawnParticle(Particle.FLAME, targetX, targetY, targetZ, 10, 0.5, 0.3, 0.5, 0.04);
            world.spawnParticle(
                    Particle.SMOKE, targetX, targetY, targetZ, 5, 0.35, 0.2, 0.35, 0.02);
            world.playSound(
                    new Location(world, fromX, fromY, fromZ),
                    Sound.ENTITY_BLAZE_SHOOT,
                    0.35f,
                    1.3f);
            return;
        }

        if (attacker.card() == ClashCard.CANNON) {
            drawParticleLine(fromX, fromY, fromZ, targetX, targetY, targetZ, 8, Particle.SMOKE);
            world.spawnParticle(
                    Particle.CRIT, targetX, targetY, targetZ, 6, 0.25, 0.25, 0.25, 0.05);
            world.playSound(
                    new Location(world, fromX, fromY, fromZ),
                    Sound.ENTITY_GENERIC_EXPLODE,
                    0.3f,
                    1.6f);
            return;
        }

        drawBeam(
                fromX,
                fromY,
                fromZ,
                targetX,
                targetY,
                targetZ,
                7,
                new Particle.DustOptions(attacker.team().bukkitColor(), 0.75f));
        world.spawnParticle(Particle.CRIT, targetX, targetY, targetZ, 3, 0.15, 0.15, 0.15, 0.03);
    }

    @Override
    public void onUnitDamaged(ClashUnit unit, double damage) {
        if (unit == null) {
            return;
        }
        UnitVisual visual = visuals.get(unit.id());
        if (visual != null) {
            updateHpBar(visual, unit);
        }
    }

    @Override
    public void onUnitDied(ClashUnit unit) {
        if (unit == null) {
            return;
        }
        UnitVisual visual = visuals.remove(unit.id());
        if (visual != null) {
            despawnVisual(visual);
        }
        world.spawnParticle(
                Particle.CLOUD,
                unit.x(),
                unit.y() + 0.7,
                unit.z(),
                unit.isBuilding() ? 14 : 6,
                0.35,
                0.35,
                0.35,
                0.03);
    }

    @Override
    public void onSpellCast(ClashSimulation.PendingSpell spell) {
        if (spell == null) {
            return;
        }
        Location origin =
                new Location(world, spell.originX(), ClashArena.FLOOR_Y + 7.5, spell.originZ());
        switch (spell.card()) {
            case FIREBALL -> world.playSound(origin, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.85f);
            case ARROWS -> world.playSound(origin, Sound.ENTITY_ARROW_SHOOT, 0.9f, 1.0f);
            case GOBLIN_BARREL -> {
                world.playSound(origin, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.85f, 1.15f);
                BlockDisplay barrel = spawnFlyingBarrel(origin);
                spellFlights.put(
                        spell.id(),
                        new SpellFlightVisual(
                                spell.id(),
                                spell.card(),
                                spell.targetX(),
                                spell.targetZ(),
                                barrel));
            }
            default -> {}
        }
    }

    @Override
    public void onSpellTravel(ClashSimulation.PendingSpell spell, double progress) {
        if (spell == null) {
            return;
        }
        double x = lerp(spell.originX(), spell.targetX(), progress);
        double z = lerp(spell.originZ(), spell.targetZ(), progress);
        double peak =
                switch (spell.card()) {
                    case GOBLIN_BARREL -> 13.5;
                    case ARROWS -> 10.5;
                    default -> 8.5;
                };
        double baseY = lerp(ClashArena.FLOOR_Y + 7.5, ClashArena.FLOOR_Y + 1.5, progress);
        double y = baseY + 4.0 * peak * progress * (1.0 - progress);

        switch (spell.card()) {
            case FIREBALL -> {
                world.spawnParticle(Particle.FLAME, x, y, z, 12, 0.35, 0.35, 0.35, 0.03);
                world.spawnParticle(Particle.LAVA, x, y, z, 4, 0.25, 0.25, 0.25, 0.02);
                world.spawnParticle(
                        Particle.CAMPFIRE_COSY_SMOKE, x, y, z, 3, 0.25, 0.25, 0.25, 0.01);
            }
            case ARROWS -> {
                Particle.DustOptions volleyDust =
                        new Particle.DustOptions(spell.team().bukkitColor(), 0.9f);
                for (int i = -2; i <= 2; i++) {
                    double ox = i * 0.7;
                    double oz = (i % 2) * 0.5;
                    world.spawnParticle(
                            Particle.CRIT, x + ox, y, z + oz, 2, 0.15, 0.15, 0.15, 0.02);
                    world.spawnParticle(Particle.DUST, x + ox, y, z + oz, 1, 0, 0, 0, volleyDust);
                }
            }
            case GOBLIN_BARREL -> {
                SpellFlightVisual flight = spellFlights.get(spell.id());
                if (flight != null && flight.display != null && flight.display.isValid()) {
                    float spinYaw = (float) (progress * 720.0);
                    flight.display.teleport(new Location(world, x, y, z, spinYaw, 0.0f));
                }
                world.spawnParticle(
                        Particle.DUST,
                        x,
                        y,
                        z,
                        4,
                        0.2,
                        0.2,
                        0.2,
                        new Particle.DustOptions(BARREL_WOOD, 1.1f));
                world.spawnParticle(Particle.CLOUD, x, y, z, 2, 0.15, 0.15, 0.15, 0.01);
            }
            default -> {}
        }
    }

    @Override
    public void onSpellImpact(ClashTeam team, ClashCard card, double x, double z, double radius) {
        if (card == null) {
            return;
        }
        removeSpellFlightAt(card, x, z);
        double y = ClashArena.FLOOR_Y + 1.3;
        Location loc = new Location(world, x, y, z);

        switch (card) {
            case ZAP -> {
                for (double h = 0.0; h <= 9.0; h += 0.9) {
                    world.spawnParticle(
                            Particle.ELECTRIC_SPARK, x, y + h, z, 5, 0.25, 0.2, 0.25, 0.04);
                }
                spawnRing(x, y, z, radius, 24, new Particle.DustOptions(ZAP_CYAN, 1.4f));
                world.spawnParticle(
                        Particle.ELECTRIC_SPARK,
                        x,
                        y + 0.5,
                        z,
                        24,
                        radius * 0.4,
                        0.4,
                        radius * 0.4,
                        0.08);
                world.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.85f, 1.35f);
            }
            case ARROWS -> {
                spawnRing(x, y, z, radius, 30, new Particle.DustOptions(team.bukkitColor(), 1.1f));
                world.spawnParticle(
                        Particle.CRIT, x, y + 1.0, z, 36, radius * 0.45, 0.6, radius * 0.45, 0.12);
                world.playSound(loc, Sound.ENTITY_ARROW_HIT, 1.0f, 0.95f);
            }
            case FIREBALL -> {
                world.spawnParticle(Particle.EXPLOSION, x, y + 0.6, z, 5, 0.9, 0.6, 0.9, 0.02);
                world.spawnParticle(
                        Particle.FLAME, x, y + 0.4, z, 36, radius * 0.4, 0.5, radius * 0.4, 0.12);
                world.spawnParticle(
                        Particle.LAVA, x, y + 0.4, z, 14, radius * 0.35, 0.4, radius * 0.35, 0.05);
                spawnRing(x, y, z, radius, 26, new Particle.DustOptions(Color.ORANGE, 1.5f));
                world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.05f, 1.0f);
            }
            case FREEZE -> {
                spawnRing(x, y, z, radius, 28, new Particle.DustOptions(ICE_BLUE, 1.5f));
                world.spawnParticle(
                        Particle.SNOWFLAKE,
                        x,
                        y + 0.5,
                        z,
                        35,
                        radius * 0.45,
                        0.5,
                        radius * 0.45,
                        0.04);
                world.playSound(loc, Sound.BLOCK_GLASS_BREAK, 0.95f, 1.3f);
            }
            case GOBLIN_BARREL -> {
                world.spawnParticle(
                        Particle.CAMPFIRE_COSY_SMOKE, x, y + 0.3, z, 14, 0.7, 0.3, 0.7, 0.03);
                world.spawnParticle(
                        Particle.DUST,
                        x,
                        y + 0.4,
                        z,
                        16,
                        0.7,
                        0.3,
                        0.7,
                        new Particle.DustOptions(GOBLIN_GREEN, 1.3f));
                world.playSound(loc, Sound.BLOCK_WOOD_BREAK, 1.0f, 0.9f);
            }
            default -> {}
        }
    }

    @Override
    public void onFreezeZoneTick(ClashSimulation.FreezeZone zone) {
        if (zone == null || zone.ticksRemaining() % 2 != 0) {
            return;
        }
        double y = ClashArena.FLOOR_Y + 1.25;
        spawnRing(
                zone.x(), y, zone.z(), zone.radius(), 20, new Particle.DustOptions(ICE_BLUE, 1.1f));
        world.spawnParticle(
                Particle.SNOWFLAKE,
                zone.x(),
                y + 0.4,
                zone.z(),
                6,
                zone.radius() * 0.4,
                0.25,
                zone.radius() * 0.4,
                0.01);
    }

    /** Despawns every tracked mob, building display, spell display, and floating TextDisplay. */
    void clear() {
        for (Entity entity : List.copyOf(trackedEntities)) {
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        trackedEntities.clear();
        visuals.clear();
        spellFlights.clear();
    }

    private UnitVisual spawnTroopVisual(ClashUnit unit) {
        Location loc = new Location(world, unit.x(), unit.y(), unit.z(), unit.yaw(), 0.0f);
        Mob mob = spawnCardMob(unit, loc);
        double labelHeight = labelHeightFor(unit);
        TextDisplay hpBar = spawnHpBar(unit.x(), unit.y() + labelHeight, unit.z());
        return new UnitVisual(unit.id(), mob, List.of(), null, hpBar, labelHeight);
    }

    private Mob spawnCardMob(ClashUnit unit, Location loc) {
        Color teamColor = unit.team().bukkitColor();
        if (unit.isGoblin()) {
            return spawnMob(
                    loc,
                    Zombie.class,
                    unit.isFlying(),
                    mob -> {
                        mob.setBaby();
                        mob.setShouldBurnInDay(false);
                        equip(
                                mob,
                                dyedArmor(Material.LEATHER_HELMET, GOBLIN_GREEN),
                                dyedArmor(Material.LEATHER_CHESTPLATE, teamColor),
                                null,
                                null,
                                new ItemStack(Material.STONE_SWORD));
                    });
        }

        return switch (unit.card()) {
            case KNIGHT ->
                    spawnMob(
                            loc,
                            Zombie.class,
                            false,
                            mob -> {
                                mob.setAdult();
                                mob.setShouldBurnInDay(false);
                                equip(
                                        mob,
                                        dyedArmor(Material.LEATHER_HELMET, teamColor),
                                        new ItemStack(Material.IRON_CHESTPLATE),
                                        new ItemStack(Material.IRON_LEGGINGS),
                                        new ItemStack(Material.IRON_BOOTS),
                                        new ItemStack(Material.IRON_SWORD));
                            });
            case ARCHERS ->
                    spawnMob(
                            loc,
                            Skeleton.class,
                            false,
                            mob -> {
                                mob.setShouldBurnInDay(false);
                                equip(
                                        mob,
                                        dyedArmor(Material.LEATHER_HELMET, teamColor),
                                        dyedArmor(Material.LEATHER_CHESTPLATE, teamColor),
                                        null,
                                        null,
                                        new ItemStack(Material.BOW));
                            });
            case GIANT -> spawnMob(loc, IronGolem.class, false, mob -> {});
            case MINI_PEKKA ->
                    spawnMob(
                            loc,
                            WitherSkeleton.class,
                            false,
                            mob ->
                                    equip(
                                            mob,
                                            dyedArmor(Material.LEATHER_HELMET, teamColor),
                                            new ItemStack(Material.IRON_CHESTPLATE),
                                            new ItemStack(Material.IRON_LEGGINGS),
                                            new ItemStack(Material.IRON_BOOTS),
                                            new ItemStack(Material.DIAMOND_SWORD)));
            case MUSKETEER ->
                    spawnMob(
                            loc,
                            Pillager.class,
                            false,
                            mob ->
                                    equip(
                                            mob,
                                            dyedArmor(Material.LEATHER_HELMET, teamColor),
                                            null,
                                            null,
                                            null,
                                            new ItemStack(Material.CROSSBOW)));
            case VALKYRIE ->
                    spawnMob(
                            loc,
                            Vindicator.class,
                            false,
                            mob ->
                                    equip(
                                            mob,
                                            null,
                                            dyedArmor(Material.LEATHER_CHESTPLATE, teamColor),
                                            null,
                                            null,
                                            new ItemStack(Material.IRON_AXE)));
            case SKELETON_ARMY ->
                    spawnMob(
                            loc,
                            Skeleton.class,
                            false,
                            mob -> {
                                mob.setShouldBurnInDay(false);
                                equip(
                                        mob,
                                        dyedArmor(Material.LEATHER_HELMET, teamColor),
                                        null,
                                        null,
                                        null,
                                        new ItemStack(Material.STONE_SWORD));
                            });
            case HOG_RIDER ->
                    spawnMob(
                            loc,
                            Piglin.class,
                            false,
                            mob -> {
                                mob.setAdult();
                                mob.setImmuneToZombification(true);
                                equip(
                                        mob,
                                        null,
                                        dyedArmor(Material.LEATHER_CHESTPLATE, teamColor),
                                        null,
                                        null,
                                        new ItemStack(Material.GOLDEN_AXE));
                            });
            case BABY_DRAGON -> spawnMob(loc, Blaze.class, true, mob -> {});
            case MINIONS -> spawnMob(loc, Vex.class, true, mob -> mob.setCharging(false));
            case WIZARD ->
                    spawnMob(
                            loc,
                            Evoker.class,
                            false,
                            mob ->
                                    equip(
                                            mob,
                                            dyedArmor(Material.LEATHER_HELMET, teamColor),
                                            null,
                                            null,
                                            null,
                                            new ItemStack(Material.BLAZE_ROD)));
            case PRINCE ->
                    spawnMob(
                            loc,
                            Zombie.class,
                            false,
                            mob -> {
                                mob.setAdult();
                                mob.setShouldBurnInDay(false);
                                equip(
                                        mob,
                                        new ItemStack(Material.GOLDEN_HELMET),
                                        new ItemStack(Material.GOLDEN_CHESTPLATE),
                                        new ItemStack(Material.GOLDEN_LEGGINGS),
                                        new ItemStack(Material.GOLDEN_BOOTS),
                                        new ItemStack(Material.TRIDENT));
                            });
            default ->
                    spawnMob(
                            loc,
                            Zombie.class,
                            unit.isFlying(),
                            mob -> {
                                mob.setAdult();
                                mob.setShouldBurnInDay(false);
                            });
        };
    }

    private <T extends Mob> T spawnMob(
            Location loc,
            Class<T> type,
            boolean flying,
            java.util.function.Consumer<T> customizer) {
        T mob =
                world.spawn(
                        loc,
                        type,
                        entity -> {
                            entity.setAI(false);
                            entity.setAware(false);
                            entity.setInvulnerable(true);
                            entity.setSilent(true);
                            entity.setPersistent(false);
                            entity.setRemoveWhenFarAway(false);
                            entity.setCanPickupItems(false);
                            entity.setCollidable(false);
                            entity.setLootTable(null);
                            if (flying) {
                                entity.setGravity(false);
                            }
                            customizer.accept(entity);
                        });
        trackedEntities.add(mob);
        return mob;
    }

    private UnitVisual spawnBuildingVisual(ClashUnit unit) {
        List<BlockDisplay> parts = new ArrayList<>(4);
        BlockDisplay turret = null;
        Material teamBlock =
                unit.team() == ClashTeam.BLUE ? Material.BLUE_CONCRETE : Material.RED_CONCRETE;
        Material teamAccent =
                unit.team() == ClashTeam.BLUE ? Material.BLUE_WOOL : Material.RED_WOOL;
        Location base = new Location(world, unit.x(), unit.y(), unit.z(), unit.yaw(), 0.0f);

        switch (unit.card()) {
            case CANNON -> {
                parts.add(spawnBlockPart(base, teamBlock, -0.8f, 0.0f, -0.8f, 1.6f, 0.45f, 1.6f));
                parts.add(
                        spawnBlockPart(
                                base,
                                Material.SPRUCE_PLANKS,
                                -0.55f,
                                0.45f,
                                -0.55f,
                                1.1f,
                                0.55f,
                                1.1f));
                turret =
                        spawnBlockPart(
                                base,
                                Material.POLISHED_BLACKSTONE,
                                -0.3f,
                                0.85f,
                                -0.35f,
                                0.6f,
                                0.6f,
                                1.45f);
                parts.add(turret);
            }
            case INFERNO_TOWER -> {
                parts.add(spawnBlockPart(base, teamBlock, -0.85f, 0.0f, -0.85f, 1.7f, 0.5f, 1.7f));
                parts.add(
                        spawnBlockPart(
                                base,
                                Material.DEEPSLATE_BRICKS,
                                -0.45f,
                                0.5f,
                                -0.45f,
                                0.9f,
                                1.65f,
                                0.9f));
                turret =
                        spawnBlockPart(
                                base, Material.MAGMA_BLOCK, -0.4f, 2.15f, -0.4f, 0.8f, 0.8f, 0.8f);
                parts.add(turret);
            }
            case TOMBSTONE -> {
                parts.add(
                        spawnBlockPart(base, teamAccent, -0.75f, 0.0f, -0.75f, 1.5f, 0.35f, 1.5f));
                parts.add(
                        spawnBlockPart(
                                base,
                                Material.STONE_BRICKS,
                                -0.5f,
                                0.35f,
                                -0.2f,
                                1.0f,
                                1.5f,
                                0.4f));
                parts.add(
                        spawnBlockPart(
                                base, Material.BONE_BLOCK, -0.3f, 1.85f, -0.2f, 0.6f, 0.3f, 0.4f));
            }
            default ->
                    parts.add(
                            spawnBlockPart(base, teamBlock, -0.7f, 0.0f, -0.7f, 1.4f, 1.4f, 1.4f));
        }

        double labelHeight = unit.card() == ClashCard.INFERNO_TOWER ? 3.5 : 2.7;
        TextDisplay hpBar = spawnHpBar(unit.x(), unit.y() + labelHeight, unit.z());
        return new UnitVisual(unit.id(), null, parts, turret, hpBar, labelHeight);
    }

    private BlockDisplay spawnBlockPart(
            Location base,
            Material material,
            float tx,
            float ty,
            float tz,
            float sx,
            float sy,
            float sz) {
        BlockDisplay display =
                world.spawn(
                        base,
                        BlockDisplay.class,
                        entity -> {
                            entity.setBlock(material.createBlockData());
                            entity.setPersistent(false);
                            entity.setInvulnerable(true);
                            entity.setGravity(false);
                            entity.setTeleportDuration(2);
                            entity.setTransformation(
                                    new Transformation(
                                            new Vector3f(tx, ty, tz),
                                            new Quaternionf(),
                                            new Vector3f(sx, sy, sz),
                                            new Quaternionf()));
                        });
        trackedEntities.add(display);
        return display;
    }

    private BlockDisplay spawnFlyingBarrel(Location origin) {
        BlockDisplay display =
                world.spawn(
                        origin,
                        BlockDisplay.class,
                        entity -> {
                            entity.setBlock(Material.BARREL.createBlockData());
                            entity.setPersistent(false);
                            entity.setInvulnerable(true);
                            entity.setGravity(false);
                            entity.setTeleportDuration(2);
                            entity.setTransformation(
                                    new Transformation(
                                            new Vector3f(-0.45f, -0.45f, -0.45f),
                                            new Quaternionf(),
                                            new Vector3f(0.9f, 0.9f, 0.9f),
                                            new Quaternionf()));
                        });
        trackedEntities.add(display);
        return display;
    }

    private TextDisplay spawnHpBar(double x, double y, double z) {
        TextDisplay display =
                world.spawn(
                        new Location(world, x, y, z),
                        TextDisplay.class,
                        entity -> {
                            entity.setBillboard(Display.Billboard.CENTER);
                            entity.setShadowed(true);
                            entity.setSeeThrough(false);
                            entity.setPersistent(false);
                            entity.setInvulnerable(true);
                            entity.setGravity(false);
                            entity.setTeleportDuration(2);
                            entity.setBackgroundColor(Color.fromARGB(135, 0, 0, 0));
                            entity.text(Component.empty());
                        });
        trackedEntities.add(display);
        return display;
    }

    private void updateHpBar(UnitVisual visual, ClashUnit unit) {
        if (visual.hpBar == null || !visual.hpBar.isValid()) {
            return;
        }
        int hp = (int) Math.ceil(Math.max(0.0, unit.hp()));
        int maxHp = (int) Math.ceil(Math.max(1.0, unit.maxHp()));
        int infernoStage = unit.card() == ClashCard.INFERNO_TOWER ? unit.infernoStage() : 0;
        LabelKey key =
                new LabelKey(
                        hp,
                        maxHp,
                        unit.isDeploying(),
                        unit.isFrozen(),
                        unit.isStunned(),
                        unit.isCharged(),
                        infernoStage);
        if (key.equals(visual.lastLabel)) {
            return;
        }
        visual.lastLabel = key;
        visual.hpBar.text(buildHpBarText(unit, hp, maxHp));
    }

    private static Component buildHpBarText(ClashUnit unit, int hp, int maxHp) {
        double ratio = maxHp > 0 ? Math.clamp((double) hp / maxHp, 0.0, 1.0) : 0.0;
        int filled = (int) Math.round(ratio * HP_BAR_SEGMENTS);
        if (hp > 0 && filled == 0) {
            filled = 1;
        }
        String filledBar = "■".repeat(filled);
        String emptyBar = "□".repeat(HP_BAR_SEGMENTS - filled);
        NamedTextColor barColor =
                unit.isFrozen()
                        ? NamedTextColor.AQUA
                        : (unit.team() == ClashTeam.BLUE
                                ? NamedTextColor.BLUE
                                : NamedTextColor.RED);

        Component text =
                Component.text(filledBar, barColor)
                        .append(Component.text(emptyBar, NamedTextColor.DARK_GRAY))
                        .append(Component.text(" " + hp, NamedTextColor.WHITE));

        if (unit.isDeploying()) {
            text = text.append(Component.text(" …", NamedTextColor.GRAY));
        } else if (unit.isFrozen()) {
            text = text.append(Component.text(" ❄", NamedTextColor.AQUA));
        } else if (unit.isStunned()) {
            text = text.append(Component.text(" ⚡", NamedTextColor.YELLOW));
        } else if (unit.isCharged()) {
            text = text.append(Component.text(" »", NamedTextColor.GOLD));
        } else if (unit.card() == ClashCard.INFERNO_TOWER && unit.infernoStage() >= 2) {
            text =
                    text.append(
                            Component.text(
                                    unit.infernoStage() == 3 ? " ▲▲" : " ▲",
                                    unit.infernoStage() == 3
                                            ? NamedTextColor.RED
                                            : NamedTextColor.GOLD));
        }
        return text;
    }

    private void despawnVisual(UnitVisual visual) {
        despawnEntity(visual.mob);
        despawnEntity(visual.hpBar);
        for (BlockDisplay part : visual.buildingParts) {
            despawnEntity(part);
        }
    }

    private void despawnEntity(Entity entity) {
        if (entity == null) {
            return;
        }
        trackedEntities.remove(entity);
        if (entity.isValid()) {
            entity.remove();
        }
    }

    private void removeSpellFlightAt(ClashCard card, double x, double z) {
        Iterator<Map.Entry<Integer, SpellFlightVisual>> it = spellFlights.entrySet().iterator();
        while (it.hasNext()) {
            SpellFlightVisual flight = it.next().getValue();
            if (flight.card == card && Math.hypot(flight.targetX - x, flight.targetZ - z) < 0.25) {
                despawnEntity(flight.display);
                it.remove();
                return;
            }
        }
    }

    private void drawBeam(
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2,
            int steps,
            Particle.DustOptions dust) {
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            world.spawnParticle(
                    Particle.DUST,
                    lerp(x1, x2, t),
                    lerp(y1, y2, t),
                    lerp(z1, z2, t),
                    1,
                    0,
                    0,
                    0,
                    dust);
        }
    }

    private void drawParticleLine(
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2,
            int steps,
            Particle particle) {
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            world.spawnParticle(
                    particle,
                    lerp(x1, x2, t),
                    lerp(y1, y2, t),
                    lerp(z1, z2, t),
                    1,
                    0.05,
                    0.05,
                    0.05,
                    0.01);
        }
    }

    private void spawnRing(
            double cx, double y, double cz, double radius, int points, Particle.DustOptions dust) {
        for (int i = 0; i < points; i++) {
            double angle = (2.0 * Math.PI * i) / points;
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            world.spawnParticle(Particle.DUST, px, y, pz, 1, 0, 0, 0, dust);
        }
    }

    private static void equip(
            Mob mob,
            ItemStack helmet,
            ItemStack chestplate,
            ItemStack leggings,
            ItemStack boots,
            ItemStack mainHand) {
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) {
            return;
        }
        eq.setHelmet(helmet);
        eq.setChestplate(chestplate);
        eq.setLeggings(leggings);
        eq.setBoots(boots);
        eq.setItemInMainHand(mainHand);
        eq.setHelmetDropChance(0.0f);
        eq.setChestplateDropChance(0.0f);
        eq.setLeggingsDropChance(0.0f);
        eq.setBootsDropChance(0.0f);
        eq.setItemInMainHandDropChance(0.0f);
    }

    private static ItemStack dyedArmor(Material material, Color color) {
        ItemStack item = new ItemStack(material);
        item.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(color));
        return item;
    }

    private static double labelHeightFor(ClashUnit unit) {
        if (unit.isGoblin()) {
            return 1.5;
        }
        return switch (unit.card()) {
            case GIANT -> 3.2;
            case MINIONS -> 1.3;
            case BABY_DRAGON -> 2.1;
            default -> 2.35;
        };
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
