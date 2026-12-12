package me.petr1furious.potatominigames.games.clash;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.EulerAngle;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Manages live visuals for the 6 Clash Royale castle towers: floating TextDisplay HP bars, armored
 * Archer/King defenders atop intact towers, tower shot tracers, King activation effects, and tower
 * destruction rubble/fireworks.
 */
final class ClashTowerVisuals {
    private static final int BAR_SEGMENTS = 10;
    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET,
        EquipmentSlot.HAND,
        EquipmentSlot.OFF_HAND
    };

    private record LabelKey(int hp, int maxHp, boolean active, boolean frozen) {}

    private final World world;
    private final Map<ClashMatchState.TowerSlot, TextDisplay> labels =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final Map<ClashMatchState.TowerSlot, ArmorStand> defenders =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final Map<ClashMatchState.TowerSlot, LabelKey> shownLabels =
            new EnumMap<>(ClashMatchState.TowerSlot.class);
    private final Set<ClashMatchState.TowerSlot> collapsed = new HashSet<>();

    ClashTowerVisuals(World world) {
        this.world = Objects.requireNonNull(world, "world");
    }

    /** Spawns initial floating HP bars and tower defenders for all alive towers in the match. */
    void spawnAll(ClashMatchState state) {
        clear();
        for (ClashMatchState.TowerState tower : state.towers()) {
            if (tower.destroyed()) continue;
            spawnTowerVisual(tower);
        }
    }

    /** Synchronizes all 6 towers (HP bars, King active status, and destroyed cleanup). */
    void sync(ClashMatchState state) {
        sync(state, Set.of());
    }

    /** Synchronizes all 6 towers, including optional freeze indicators. */
    void sync(ClashMatchState state, Set<ClashMatchState.TowerSlot> frozenTowers) {
        for (ClashMatchState.TowerState tower : state.towers()) {
            boolean frozen = frozenTowers != null && frozenTowers.contains(tower.slot());
            updateTower(tower, frozen);
        }
    }

    /** Updates a single tower's floating HP bar and defender state. */
    void updateTower(ClashMatchState.TowerState tower, boolean frozen) {
        ClashMatchState.TowerSlot slot = tower.slot();
        if (tower.destroyed()) {
            removeTowerEntities(slot);
            return;
        }
        TextDisplay label = labels.get(slot);
        if (label == null || !label.isValid()) {
            spawnTowerVisual(tower);
            label = labels.get(slot);
        }
        int current = (int) Math.ceil(Math.max(0.0, tower.hp()));
        int maximum = (int) Math.ceil(Math.max(1.0, tower.maxHp()));
        LabelKey key = new LabelKey(current, maximum, tower.active(), frozen);
        if (!key.equals(shownLabels.get(slot))) {
            shownLabels.put(slot, key);
            if (label != null && label.isValid()) {
                label.text(formatLabel(tower, current, maximum, frozen));
            }
        }
        if (slot.isKing() && tower.active()) {
            equipActiveKing(defenders.get(slot));
        }
    }

    /** Renders a tower projectile tracer beam from the tower turret to the target point. */
    void onTowerShot(
            ClashMatchState.TowerSlot slot, double targetX, double targetY, double targetZ) {
        onTowerShot(slot, new Location(world, targetX, targetY, targetZ));
    }

    /** Renders a tower projectile tracer beam from the tower turret to the target location. */
    void onTowerShot(ClashMatchState.TowerSlot slot, Location target) {
        if (target == null || collapsed.contains(slot)) return;
        Location origin = ClashArena.towerShotOrigin(world, slot);
        faceDefender(slot, target.getX(), target.getZ());

        double dx = target.getX() - origin.getX();
        double dy = target.getY() - origin.getY();
        double dz = target.getZ() - origin.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.clamp((int) Math.ceil(distance * 2.2), 6, 36);
        Particle.DustOptions teamDust =
                new Particle.DustOptions(slot.team().bukkitColor(), slot.isKing() ? 1.15f : 0.85f);

        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double arcY = Math.sin(t * Math.PI) * (slot.isKing() ? 1.1 : 0.65);
            double px = origin.getX() + dx * t;
            double py = origin.getY() + dy * t + arcY;
            double pz = origin.getZ() + dz * t;
            world.spawnParticle(Particle.DUST, px, py, pz, 1, 0, 0, 0, 0, teamDust, true);
            if (i % 3 == 0) {
                world.spawnParticle(
                        slot.isKing() ? Particle.FLAME : Particle.CRIT,
                        px,
                        py,
                        pz,
                        1,
                        0.02,
                        0.02,
                        0.02,
                        0.0,
                        null,
                        true);
            }
        }
        world.playSound(origin, Sound.ENTITY_ARROW_SHOOT, 0.75f, slot.isKing() ? 0.75f : 1.25f);
    }

    /** Celebrates King Tower awakening: arms the King figure with a weapon and golden burst. */
    void onKingActivated(ClashTeam team) {
        ClashMatchState.TowerSlot slot = ClashMatchState.TowerSlot.kingOf(team);
        if (collapsed.contains(slot)) return;
        ArmorStand king = defenders.get(slot);
        equipActiveKing(king);

        Location burst = ClashArena.towerTop(world, slot).add(0.0, 1.5, 0.0);
        world.spawnParticle(Particle.END_ROD, burst, 28, 1.0, 0.9, 1.0, 0.06, null, true);
        world.spawnParticle(Particle.FLAME, burst, 18, 0.8, 0.6, 0.8, 0.04, null, true);
        world.playSound(burst, Sound.BLOCK_BELL_USE, 1.2f, 0.85f);
        world.playSound(burst, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.9f, 1.2f);
    }

    /** Removes tower visuals, collapses the tower structure to rubble, and launches fireworks. */
    void onTowerDestroyed(ClashMatchState.TowerSlot slot) {
        removeTowerEntities(slot);
        if (collapsed.add(slot)) {
            ClashArena.collapseTower(world, slot);
        }
        // Detonate celebratory firework high above the ruins so nearby troops are untouched.
        Location fireworkLoc =
                new Location(
                        world,
                        slot.x(),
                        ClashArena.FLOOR_Y + (slot.isKing() ? 12.5 : 10.5),
                        slot.z());
        Color scorerColor = slot.team().opposite().bukkitColor();
        Firework firework =
                world.spawn(
                        fireworkLoc,
                        Firework.class,
                        fw -> {
                            fw.setPersistent(false);
                            FireworkMeta meta = fw.getFireworkMeta();
                            meta.setPower(0);
                            meta.addEffect(
                                    FireworkEffect.builder()
                                            .with(
                                                    slot.isKing()
                                                            ? FireworkEffect.Type.STAR
                                                            : FireworkEffect.Type.BALL_LARGE)
                                            .withColor(scorerColor, Color.YELLOW)
                                            .withFade(Color.WHITE)
                                            .flicker(true)
                                            .trail(false)
                                            .build());
                            fw.setFireworkMeta(meta);
                        });
        firework.detonate();
        world.spawnParticle(
                Particle.END_ROD,
                fireworkLoc,
                slot.isKing() ? 40 : 24,
                1.6,
                1.2,
                1.6,
                0.08,
                null,
                true);
    }

    /** Removes every spawned TextDisplay and ArmorStand cleanly so zero entities leak. */
    void clear() {
        for (TextDisplay label : labels.values()) {
            removeIfValid(label);
        }
        labels.clear();
        for (ArmorStand stand : defenders.values()) {
            removeIfValid(stand);
        }
        defenders.clear();
        shownLabels.clear();
        collapsed.clear();
    }

    private void spawnTowerVisual(ClashMatchState.TowerState tower) {
        ClashMatchState.TowerSlot slot = tower.slot();
        removeTowerEntities(slot);

        Location labelLoc = ClashArena.towerLabelLocation(world, slot);
        int current = (int) Math.ceil(Math.max(0.0, tower.hp()));
        int maximum = (int) Math.ceil(Math.max(1.0, tower.maxHp()));
        TextDisplay label =
                world.spawn(
                        labelLoc,
                        TextDisplay.class,
                        display -> {
                            display.setBillboard(Display.Billboard.CENTER);
                            display.setShadowed(true);
                            display.setSeeThrough(false);
                            display.setPersistent(false);
                            display.setInvulnerable(true);
                            display.setGravity(false);
                            display.setSilent(true);
                            display.setViewRange(4.0f);
                            display.text(formatLabel(tower, current, maximum, false));
                        });
        labels.put(slot, label);
        shownLabels.put(slot, new LabelKey(current, maximum, tower.active(), false));

        Location topLoc = ClashArena.towerTop(world, slot);
        ArmorStand stand =
                world.spawn(
                        topLoc,
                        ArmorStand.class,
                        as -> {
                            as.setMarker(true);
                            as.setSmall(!slot.isKing());
                            as.setGravity(false);
                            as.setInvulnerable(true);
                            as.setSilent(true);
                            as.setPersistent(false);
                            as.setArms(true);
                            as.setBasePlate(false);
                            as.setCanPickupItems(false);
                            for (EquipmentSlot eqSlot : ARMOR_STAND_SLOTS) {
                                as.addEquipmentLock(
                                        eqSlot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                            }
                            equipDefender(as, slot, tower.active());
                        });
        defenders.put(slot, stand);
    }

    private void equipDefender(
            ArmorStand stand, ClashMatchState.TowerSlot slot, boolean activeKing) {
        var eq = stand.getEquipment();
        if (eq == null) return;
        Color color = slot.team().bukkitColor();
        if (slot.isKing()) {
            eq.setHelmet(new ItemStack(Material.GOLDEN_HELMET));
            eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, color));
            eq.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, color));
            eq.setBoots(new ItemStack(Material.GOLDEN_BOOTS));
            if (activeKing) {
                eq.setItemInMainHand(new ItemStack(Material.BOW));
                stand.setRightArmPose(new EulerAngle(-1.45, 0.0, 0.0));
                stand.setLeftArmPose(new EulerAngle(-1.35, 0.35, 0.0));
            } else {
                eq.setItemInMainHand(null);
                stand.setRightArmPose(new EulerAngle(-0.2, 0.0, 0.15));
                stand.setLeftArmPose(new EulerAngle(-0.2, 0.0, -0.15));
            }
        } else {
            eq.setHelmet(dyedLeather(Material.LEATHER_HELMET, color));
            eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, color));
            eq.setLeggings(new ItemStack(Material.GOLDEN_LEGGINGS));
            eq.setBoots(dyedLeather(Material.LEATHER_BOOTS, color));
            eq.setItemInMainHand(new ItemStack(Material.BOW));
            stand.setRightArmPose(new EulerAngle(-1.45, 0.0, 0.0));
            stand.setLeftArmPose(new EulerAngle(-1.35, 0.35, 0.0));
        }
    }

    private void equipActiveKing(ArmorStand stand) {
        if (stand == null || !stand.isValid()) return;
        var eq = stand.getEquipment();
        if (eq == null) return;
        if (eq.getItemInMainHand().getType() != Material.BOW) {
            eq.setItemInMainHand(new ItemStack(Material.BOW));
            stand.setRightArmPose(new EulerAngle(-1.45, 0.0, 0.0));
            stand.setLeftArmPose(new EulerAngle(-1.35, 0.35, 0.0));
        }
    }

    private void faceDefender(ClashMatchState.TowerSlot slot, double targetX, double targetZ) {
        ArmorStand stand = defenders.get(slot);
        if (stand == null || !stand.isValid()) return;
        Location loc = stand.getLocation();
        float yaw =
                (float) Math.toDegrees(Math.atan2(-(targetX - loc.getX()), targetZ - loc.getZ()));
        loc.setYaw(yaw);
        stand.teleport(loc);
    }

    private void removeTowerEntities(ClashMatchState.TowerSlot slot) {
        removeIfValid(labels.remove(slot));
        removeIfValid(defenders.remove(slot));
        shownLabels.remove(slot);
    }

    private static Component formatLabel(
            ClashMatchState.TowerState tower, int current, int maximum, boolean frozen) {
        NamedTextColor teamColor = tower.team().color();
        double ratio = Math.clamp((double) current / Math.max(1, maximum), 0.0, 1.0);
        NamedTextColor hpColor =
                ratio > 0.6
                        ? NamedTextColor.GREEN
                        : ratio > 0.3 ? NamedTextColor.YELLOW : NamedTextColor.RED;

        int filled = (int) Math.round(ratio * BAR_SEGMENTS);
        String barFilled = "█".repeat(filled);
        String barEmpty = "░".repeat(BAR_SEGMENTS - filled);

        Component header;
        if (tower.isKing()) {
            Component stateIcon =
                    tower.active()
                            ? Component.text("⚔", NamedTextColor.GOLD)
                            : Component.text("☾", NamedTextColor.GRAY);
            header = Component.text("♛ ", teamColor).append(stateIcon);
        } else {
            header = Component.text("♜", teamColor);
        }
        if (frozen) {
            header = header.append(Component.text(" ❄", NamedTextColor.AQUA));
        }

        Component bar =
                Component.text(barFilled, hpColor)
                        .append(Component.text(barEmpty, NamedTextColor.DARK_GRAY))
                        .append(
                                Component.text(
                                        " " + current + "/" + maximum, NamedTextColor.WHITE));
        return header.append(Component.newline()).append(bar);
    }

    private static ItemStack dyedLeather(Material material, Color color) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(color));
        return stack;
    }

    private static void removeIfValid(Entity entity) {
        if (entity != null && entity.isValid()) {
            entity.remove();
        }
    }
}
