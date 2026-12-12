package me.petr1furious.potatominigames.games.clash;

import org.bukkit.Material;

import java.util.Locale;

/**
 * Twenty Clash Royale cards scaled to the 36x64-block arena (1 Clash tile = 2.0 Minecraft blocks).
 * Hit intervals and spell travel/effect durations are measured in 10 Hz simulation ticks (0.1s).
 */
enum ClashCard {
    // Troops (12)
    KNIGHT(
            3,
            Category.TROOP,
            TargetRule.GROUND,
            false,
            false,
            1,
            1452,
            167,
            3.2,
            1.8,
            12,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.IRON_SWORD),
    ARCHERS(
            3,
            Category.TROOP,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            2,
            252,
            89,
            3.2,
            10.0,
            10,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.BOW),
    GIANT(
            5,
            Category.TROOP,
            TargetRule.BUILDINGS_ONLY,
            false,
            false,
            1,
            3340,
            211,
            2.2,
            2.0,
            15,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.IRON_CHESTPLATE),
    MINI_PEKKA(
            4,
            Category.TROOP,
            TargetRule.GROUND,
            false,
            false,
            1,
            1129,
            598,
            4.2,
            1.8,
            18,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.DIAMOND_SWORD),
    MUSKETEER(
            4,
            Category.TROOP,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            1,
            598,
            181,
            3.2,
            12.0,
            11,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.CROSSBOW),
    VALKYRIE(
            4,
            Category.TROOP,
            TargetRule.GROUND,
            false,
            false,
            1,
            1654,
            221,
            3.2,
            2.0,
            15,
            3.2,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.IRON_AXE),
    SKELETON_ARMY(
            3,
            Category.TROOP,
            TargetRule.GROUND,
            false,
            false,
            8,
            67,
            67,
            4.2,
            1.6,
            10,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.BONE),
    HOG_RIDER(
            4,
            Category.TROOP,
            TargetRule.BUILDINGS_ONLY,
            false,
            true,
            1,
            1408,
            264,
            5.2,
            2.0,
            16,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.GOLDEN_AXE),
    BABY_DRAGON(
            4,
            Category.TROOP,
            TargetRule.AIR_AND_GROUND,
            true,
            false,
            1,
            957,
            133,
            4.2,
            7.0,
            15,
            2.8,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.DRAGON_HEAD),
    MINIONS(
            3,
            Category.TROOP,
            TargetRule.AIR_AND_GROUND,
            true,
            false,
            3,
            190,
            84,
            4.2,
            4.0,
            10,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.PHANTOM_MEMBRANE),
    WIZARD(
            5,
            Category.TROOP,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            1,
            598,
            234,
            3.2,
            11.0,
            14,
            3.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.BLAZE_ROD),
    PRINCE(
            5,
            Category.TROOP,
            TargetRule.GROUND,
            false,
            false,
            1,
            1615,
            325,
            3.2,
            2.4,
            14,
            0.0,
            0,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.TRIDENT),

    // Buildings (3)
    CANNON(
            3,
            Category.BUILDING,
            TargetRule.GROUND,
            false,
            false,
            1,
            742,
            175,
            0.0,
            11.0,
            9,
            0.0,
            30,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.DISPENSER),
    INFERNO_TOWER(
            5,
            Category.BUILDING,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            1,
            1452,
            30,
            0.0,
            12.0,
            4,
            0.0,
            30,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.MAGMA_BLOCK),
    TOMBSTONE(
            3,
            Category.BUILDING,
            TargetRule.NONE,
            false,
            false,
            1,
            440,
            0,
            0.0,
            0.0,
            0,
            0.0,
            30,
            0.0,
            1.0,
            0,
            0,
            0,
            false,
            Material.SKELETON_SKULL),

    // Spells (5)
    ZAP(
            2,
            Category.SPELL,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            0,
            0,
            160,
            0.0,
            0.0,
            0,
            0.0,
            0,
            5.0,
            0.3,
            0,
            5,
            0,
            false,
            Material.LIGHTNING_ROD),
    ARROWS(
            3,
            Category.SPELL,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            0,
            0,
            280,
            0.0,
            0.0,
            0,
            0.0,
            0,
            8.0,
            0.3,
            6,
            0,
            0,
            false,
            Material.ARROW),
    FIREBALL(
            4,
            Category.SPELL,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            0,
            0,
            572,
            0.0,
            0.0,
            0,
            0.0,
            0,
            5.0,
            0.3,
            7,
            0,
            0,
            true,
            Material.FIRE_CHARGE),
    FREEZE(
            4,
            Category.SPELL,
            TargetRule.AIR_AND_GROUND,
            false,
            false,
            0,
            0,
            95,
            0.0,
            0.0,
            0,
            0.0,
            0,
            6.0,
            0.3,
            0,
            0,
            35,
            false,
            Material.PACKED_ICE),
    GOBLIN_BARREL(
            3,
            Category.SPELL,
            TargetRule.NONE,
            false,
            false,
            3,
            0,
            0,
            0.0,
            0.0,
            0,
            0.0,
            0,
            3.0,
            0.0,
            11,
            0,
            0,
            false,
            Material.BARREL);

    enum Category {
        TROOP,
        BUILDING,
        SPELL
    }

    enum TargetRule {
        GROUND,
        AIR_AND_GROUND,
        BUILDINGS_ONLY,
        NONE
    }

    /** Unit stat profile shared by cards and spawned sub-units (Skeleton, Goblin). */
    record UnitStats(
            String id,
            double hp,
            double damage,
            double moveSpeed,
            double range,
            int hitIntervalTicks,
            double splashRadius,
            TargetRule targetRule,
            boolean flying,
            boolean jumpsRiver) {}

    static final UnitStats SKELETON_STATS =
            new UnitStats("skeleton", 67, 67, 4.2, 1.6, 10, 0.0, TargetRule.GROUND, false, false);

    static final UnitStats GOBLIN_STATS =
            new UnitStats("goblin", 167, 99, 5.2, 1.6, 11, 0.0, TargetRule.GROUND, false, false);

    static final int PRINCE_CHARGE_TICKS = 30;
    static final double PRINCE_CHARGE_DAMAGE_MULTIPLIER = 2.0;
    static final double PRINCE_CHARGE_SPEED_MULTIPLIER = 1.5;

    static final double INFERNO_STAGE1_DPS = 30.0;
    static final double INFERNO_STAGE2_DPS = 90.0;
    static final double INFERNO_STAGE3_DPS = 260.0;

    static final int TOMBSTONE_SPAWN_INTERVAL_TICKS = 35;
    static final int TOMBSTONE_DEATH_SPAWN_COUNT = 3;

    private final int cost;
    private final Category category;
    private final TargetRule targetRule;
    private final boolean flying;
    private final boolean jumpsRiver;
    private final int count;
    private final double hp;
    private final double damage;
    private final double moveSpeed;
    private final double range;
    private final int hitIntervalTicks;
    private final double splashRadius;
    private final int lifetimeSeconds;
    private final double spellRadius;
    private final double crownTowerDamageScale;
    private final int travelTicks;
    private final int stunTicks;
    private final int freezeTicks;
    private final boolean knockback;
    private final Material icon;
    private final UnitStats unitStats;

    ClashCard(
            int cost,
            Category category,
            TargetRule targetRule,
            boolean flying,
            boolean jumpsRiver,
            int count,
            double hp,
            double damage,
            double moveSpeed,
            double range,
            int hitIntervalTicks,
            double splashRadius,
            int lifetimeSeconds,
            double spellRadius,
            double crownTowerDamageScale,
            int travelTicks,
            int stunTicks,
            int freezeTicks,
            boolean knockback,
            Material icon) {
        this.cost = cost;
        this.category = category;
        this.targetRule = targetRule;
        this.flying = flying;
        this.jumpsRiver = jumpsRiver;
        this.count = count;
        this.hp = hp;
        this.damage = damage;
        this.moveSpeed = moveSpeed;
        this.range = range;
        this.hitIntervalTicks = hitIntervalTicks;
        this.splashRadius = splashRadius;
        this.lifetimeSeconds = lifetimeSeconds;
        this.spellRadius = spellRadius;
        this.crownTowerDamageScale = crownTowerDamageScale;
        this.travelTicks = travelTicks;
        this.stunTicks = stunTicks;
        this.freezeTicks = freezeTicks;
        this.knockback = knockback;
        this.icon = icon;
        this.unitStats =
                new UnitStats(
                        name().toLowerCase(Locale.ROOT),
                        hp,
                        damage,
                        moveSpeed,
                        range,
                        hitIntervalTicks,
                        splashRadius,
                        targetRule,
                        flying,
                        jumpsRiver);
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    int cost() {
        return cost;
    }

    Category category() {
        return category;
    }

    TargetRule targetRule() {
        return targetRule;
    }

    boolean flying() {
        return flying;
    }

    boolean jumpsRiver() {
        return jumpsRiver;
    }

    int count() {
        return count;
    }

    double hp() {
        return hp;
    }

    double damage() {
        return damage;
    }

    double moveSpeed() {
        return moveSpeed;
    }

    double range() {
        return range;
    }

    int hitIntervalTicks() {
        return hitIntervalTicks;
    }

    double splashRadius() {
        return splashRadius;
    }

    int lifetimeSeconds() {
        return lifetimeSeconds;
    }

    double spellRadius() {
        return spellRadius;
    }

    double crownTowerDamageScale() {
        return crownTowerDamageScale;
    }

    int travelTicks() {
        return travelTicks;
    }

    int stunTicks() {
        return stunTicks;
    }

    int freezeTicks() {
        return freezeTicks;
    }

    boolean knockback() {
        return knockback;
    }

    Material icon() {
        return icon;
    }

    boolean isTroop() {
        return category == Category.TROOP;
    }

    boolean isBuilding() {
        return category == Category.BUILDING;
    }

    boolean isSpell() {
        return category == Category.SPELL;
    }

    boolean crossesRiverDirectly() {
        return flying || jumpsRiver;
    }

    boolean isDamagingSpell() {
        return category == Category.SPELL && damage > 0.0;
    }

    double crownTowerDamage() {
        return damage * crownTowerDamageScale;
    }

    UnitStats unitStats() {
        return this == GOBLIN_BARREL ? GOBLIN_STATS : unitStats;
    }

    String titleKey() {
        return "clash.card." + id() + ".title";
    }

    String descriptionKey() {
        return "clash.card." + id() + ".desc";
    }

    static ClashCard fromId(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        for (ClashCard card : values()) {
            if (card.id().equals(normalized)) {
                return card;
            }
        }
        return null;
    }
}
