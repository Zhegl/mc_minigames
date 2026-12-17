package me.petr1furious.potatominigames.games.rounds;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Implements all ROUNDS v4 weapons (including {@code W_SHOTGUN_CROSSBOW} and {@code W_FANG_STAFF})
 * and dedicated active perk gadgets/triggers ({@code PHY_QUANTUM_SWAP}, {@code META_TIME_ANCHOR},
 * {@code PHY_BOUNCE_PAD}, {@code PERK_BLOOD_OFFERING}, {@code PERK_ENDER_SHOT}, and {@code
 * PERK_WOOL_RETURN}).
 */
final class RoundsWeaponPack {
    static final NamespacedKey CARD_KEY = new NamespacedKey("potatominigames", "rounds_card");

    private static final NamespacedKey PROJECTILE_KEY = RoundsAirbornePhysics.KEY_WEAPON_PROJ_TAG;
    private static final NamespacedKey PROJ_WEAPON_KEY = RoundsAirbornePhysics.KEY_PROJ_WEAPON;
    private static final NamespacedKey PROJ_ENDER_KEY = RoundsAirbornePhysics.KEY_ENDER_SHOT;
    private static final NamespacedKey TNT_KEY = new NamespacedKey("potatominigames", "rounds_tnt");
    private static final NamespacedKey TNT_OWNER_KEY =
            new NamespacedKey("potatominigames", "rounds_tnt_owner");

    private static final NamespacedKey KATANA_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_katana_dmg");
    private static final NamespacedKey KATANA_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_katana_spd");
    private static final NamespacedKey MACE_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_mace_dmg");
    private static final NamespacedKey MACE_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_mace_spd");
    private static final NamespacedKey HARPOON_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_harpoon_dmg");
    private static final NamespacedKey HARPOON_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_harpoon_spd");
    private static final NamespacedKey DAGGER_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_dagger_dmg");
    private static final NamespacedKey DAGGER_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_dagger_spd");
    private static final NamespacedKey SCYTHE_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_scythe_dmg");
    private static final NamespacedKey SCYTHE_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_scythe_spd");
    private static final NamespacedKey SPEAR_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_spear_dmg");
    private static final NamespacedKey SPEAR_REACH_KEY =
            new NamespacedKey("potatominigames", "rounds_spear_reach");
    private static final NamespacedKey BLOOD_AXE_DMG_KEY =
            new NamespacedKey("potatominigames", "rounds_blood_axe_dmg");
    private static final NamespacedKey BLOOD_AXE_SPD_KEY =
            new NamespacedKey("potatominigames", "rounds_blood_axe_spd");

    private static final Material[] WOOL_PALETTE = {
        Material.RED_WOOL,
        Material.BLUE_WOOL,
        Material.LIME_WOOL,
        Material.YELLOW_WOOL,
        Material.CYAN_WOOL,
        Material.MAGENTA_WOOL,
        Material.ORANGE_WOOL,
        Material.PINK_WOOL
    };

    private static final long WIND_REFILL_MS = 7_000L;
    private static final long FROST_REFILL_MS = 2_000L;
    private static final long TNT_REFILL_MS = 3_500L;
    private static final long PEARL_REFILL_MS = 7_000L;
    private static final double AEGIS_MAX_STAMINA = 14.0;

    private final RoundsCombatContext ctx;
    private final Map<UUID, Long> bloodAxeBuffUntilMs = new HashMap<>();
    private final Map<UUID, Long> windRefillAtMs = new HashMap<>();
    private final Map<UUID, Long> frostRefillAtMs = new HashMap<>();
    private final Map<UUID, Long> tntRefillAtMs = new HashMap<>();
    private final Map<UUID, Long> pearlRefillAtMs = new HashMap<>();
    private final Map<UUID, Float> arrowForce = new HashMap<>();
    private final Map<UUID, Location> projOrigin = new HashMap<>();
    private final Map<UUID, UUID> activeEnderProjByPlayer = new HashMap<>();
    private int roundEpoch = 0;

    RoundsWeaponPack(RoundsCombatContext ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
    }

    /**
     * Equips hybrid starter armor, drafted weapons, backup sword, steaks, dedicated gadgets,
     * shears, and wool.
     */
    void equipLoadout(Player player) {
        if (player == null) return;
        UUID id = player.getUniqueId();
        RoundsDraftEngine.PlayerDeck deck = ctx.deck(id);
        RoundsFighterState state = ctx.state(id);
        PlayerInventory inv = player.getInventory();
        inv.clear();

        inv.setHelmet(unbreakable(Material.LEATHER_HELMET));
        inv.setChestplate(unbreakable(Material.IRON_CHESTPLATE));
        inv.setLeggings(unbreakable(Material.IRON_LEGGINGS));
        inv.setBoots(unbreakable(Material.LEATHER_BOOTS));

        if (ctx.hasCard(id, RoundsCard.W_CHAOS_DIE)) {
            state.nextChaosRoll = ctx.random().nextInt(5);
        }

        if (ctx.hasCard(id, RoundsCard.W_AEGIS_SHIELD)) {
            state.shieldStamina = AEGIS_MAX_STAMINA;
            inv.setItemInOffHand(buildCardItem(player, RoundsCard.W_AEGIS_SHIELD, state));
        } else {
            inv.setItemInOffHand(null);
        }

        boolean needsArrows = false;
        boolean hasWindMace = false;
        boolean hasMeleeWeapon = false;
        int weaponsPlaced = 0;

        for (RoundsCard weapon : deck.weapons()) {
            if (weapon == RoundsCard.W_AEGIS_SHIELD) {
                inv.setItemInOffHand(buildCardItem(player, weapon, state));
                continue;
            }
            if (weaponsPlaced < RoundsBalance.MAX_WEAPONS) {
                placeFirstFreeSlot(inv, 0, buildCardItem(player, weapon, state));
                weaponsPlaced++;
            }
            if (weapon.isMeleeWeapon()) {
                hasMeleeWeapon = true;
            }
            if (weapon == RoundsCard.W_RAIL_CROSSBOW
                    || weapon == RoundsCard.W_FLAME_BOW
                    || weapon == RoundsCard.W_SHOTGUN_CROSSBOW) {
                needsArrows = true;
            }
            if (weapon == RoundsCard.W_MACE_WIND) {
                hasWindMace = true;
            }
        }

        if (hasWindMace) {
            placeFirstFreeSlot(inv, 0, new ItemStack(Material.WIND_CHARGE, 2));
        }

        placeUtility(inv, 6, 5, new ItemStack(Material.COOKED_BEEF, 16));

        ItemStack shears = unbreakable(Material.SHEARS);
        shears.editMeta(
                meta ->
                        meta.displayName(
                                I18n.tr("rounds.item.shears").color(NamedTextColor.WHITE)));
        placeUtility(inv, 7, 5, I18n.item(shears, player));

        ItemStack wool = new ItemStack(woolMaterial(id), RoundsBalance.STARTING_WOOL);
        wool.editMeta(
                meta -> meta.displayName(I18n.tr("rounds.item.wool").color(NamedTextColor.WHITE)));
        placeUtility(inv, 8, 5, I18n.item(wool, player));

        ItemStack backup = unbreakable(Material.STONE_SWORD);
        backup.editMeta(
                meta ->
                        meta.displayName(
                                I18n.tr("rounds.item.backup_sword").color(NamedTextColor.GRAY)));
        ItemStack backupItem = I18n.item(backup, player);

        if (!hasMeleeWeapon) {
            // Keep backup sword in the hotbar when no primary melee weapon was drafted.
            placeFirstFreeSlot(inv, 0, backupItem);
        }

        for (RoundsCard gadgetCard :
                List.of(
                        RoundsCard.PHY_QUANTUM_SWAP,
                        RoundsCard.META_TIME_ANCHOR,
                        RoundsCard.PHY_BOUNCE_PAD,
                        RoundsCard.PERK_BLOOD_OFFERING)) {
            if (ctx.hasCard(id, gadgetCard)) {
                placeFirstFreeSlot(
                        inv, 0, buildGadgetItem(player, gadgetCard, gadgetNameKey(gadgetCard)));
            }
        }

        if (hasMeleeWeapon) {
            // Fits in hotbar when available; overflows cleanly to 9+ if hotbar is full.
            placeFirstFreeSlot(inv, 0, backupItem);
        }

        if (needsArrows) {
            placeFirstFreeSlot(inv, 9, new ItemStack(Material.ARROW, 64));
        }

        inv.setHeldItemSlot(0);
    }

    /**
     * Equips the dedicated right-click gadget item for {@code PHY_QUANTUM_SWAP}, {@code
     * META_TIME_ANCHOR}, {@code PHY_BOUNCE_PAD}, or {@code PERK_BLOOD_OFFERING} if the player does
     * not already hold it.
     */
    void ensureGadgetEquipped(Player player, RoundsCard card) {
        if (player == null || card == null || hasCardInInventory(player, card)) return;
        String nameKey = gadgetNameKey(card);
        if (nameKey == null) return;
        ItemStack gadget = buildGadgetItem(player, card, nameKey);
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack existing = inv.getItem(i);
            if (existing == null || existing.getType().isAir()) {
                inv.setItem(i, gadget);
                return;
            }
        }
        inv.addItem(gadget);
    }

    /** Returns the {@link RoundsCard} that launched {@code proj}, or {@code null}. */
    RoundsCard weaponOfProjectile(Projectile proj) {
        if (proj == null) return null;
        var pdc = proj.getPersistentDataContainer();
        String weaponId = pdc.get(PROJ_WEAPON_KEY, PersistentDataType.STRING);
        RoundsCard card = RoundsCard.byId(weaponId);
        if (card != null) return card;
        String tag = pdc.get(PROJECTILE_KEY, PersistentDataType.STRING);
        if (tag == null) return null;
        return switch (tag) {
            case "rail_arrow" -> RoundsCard.W_RAIL_CROSSBOW;
            case "shotgun_arrow", "shotgun_pellet" -> RoundsCard.W_SHOTGUN_CROSSBOW;
            case "flame_arrow" -> RoundsCard.W_FLAME_BOW;
            case "cryo_orb" -> RoundsCard.W_FROST_ORBS;
            case "web_cocoon" -> RoundsCard.W_SPIDER_COCOON;
            case "harpoon" -> RoundsCard.W_HARPOON;
            case "void_pearl" -> RoundsCard.W_VOID_PEARLS;
            default -> null;
        };
    }

    /** Returns the recorded launch origin of {@code proj} without removing it. */
    Location originOfProjectile(Projectile proj) {
        if (proj == null) return null;
        Location origin = projOrigin.get(proj.getUniqueId());
        return origin != null ? origin : RoundsAirbornePhysics.resolveOrigin(proj);
    }

    /** Returns the recorded draw force of {@code proj} without removing it. */
    float forceOfProjectile(Projectile proj) {
        if (proj == null) return 1.0f;
        Float recorded = arrowForce.get(proj.getUniqueId());
        if (recorded != null) return recorded;
        float pdcForce = RoundsAirbornePhysics.resolveForce(proj, -1.0f);
        if (pdcForce >= 0.0f) return pdcForce;
        if (weaponOfProjectile(proj) == RoundsCard.W_FLAME_BOW
                || (proj instanceof AbstractArrow && !(proj instanceof Trident))) {
            return (float) Math.clamp(proj.getVelocity().length() / 3.0, 0.1, 1.0);
        }
        return 1.0f;
    }

    /**
     * Stamps shared weapon, origin, and force metadata into both local maps and PDC keys read by
     * {@link RoundsAirbornePhysics}.
     */
    private void stampProjectileMetadata(
            Projectile proj, String projTag, RoundsCard weapon, Location origin, float force) {
        if (proj == null) return;
        var pdc = proj.getPersistentDataContainer();
        if (projTag != null) {
            pdc.set(PROJECTILE_KEY, PersistentDataType.STRING, projTag);
        }
        if (weapon != null) {
            pdc.set(PROJ_WEAPON_KEY, PersistentDataType.STRING, weapon.id());
        }
        if (origin != null) {
            projOrigin.put(proj.getUniqueId(), origin.clone());
            pdc.set(
                    RoundsAirbornePhysics.KEY_PROJ_ORIGIN,
                    PersistentDataType.STRING,
                    origin.getX() + "," + origin.getY() + "," + origin.getZ());
        }
        arrowForce.put(proj.getUniqueId(), force);
        pdc.set(RoundsAirbornePhysics.KEY_ARROW_FORCE, PersistentDataType.FLOAT, force);
    }

    /**
     * Computes hit distance from the projectile's launch origin without mutating {@code
     * projOrigin}.
     */
    double shotDistance(Projectile proj, Player attacker, Player victim, double fallback) {
        Location origin = originOfProjectile(proj);
        if (origin != null
                && victim != null
                && origin.getWorld() != null
                && origin.getWorld().equals(victim.getWorld())) {
            return origin.distance(victim.getLocation());
        }
        if (fallback > 0.0) return fallback;
        if (attacker != null && victim != null && attacker.getWorld().equals(victim.getWorld())) {
            return attacker.getLocation().distance(victim.getLocation());
        }
        return 0.0;
    }

    /** Returns {@code true} if {@code proj} is not a Multishot side projectile. */
    boolean isPrimaryProjectile(Projectile proj) {
        return proj != null
                && !proj.getPersistentDataContainer()
                        .has(RoundsAirbornePhysics.KEY_MULTISHOT_SIDE, PersistentDataType.BYTE);
    }

    /** Returns {@code true} if {@code proj} carries an armed {@code PERK_ENDER_SHOT} charge. */
    boolean isEnderShotProjectile(Projectile proj) {
        return proj != null
                && proj.getPersistentDataContainer().has(PROJ_ENDER_KEY, PersistentDataType.BYTE);
    }

    /**
     * Copies weapon metadata, origin, and bow force from {@code from} to {@code to}, optionally
     * transferring {@code PROJ_ENDER_KEY} exclusively to the continuing projectile.
     */
    void copyProjectileMetadata(Projectile from, Projectile to, boolean carryEnderShot) {
        if (from == null || to == null) return;
        var srcPdc = from.getPersistentDataContainer();
        var dstPdc = to.getPersistentDataContainer();

        String tag = srcPdc.get(PROJECTILE_KEY, PersistentDataType.STRING);
        if (tag != null) {
            dstPdc.set(PROJECTILE_KEY, PersistentDataType.STRING, tag);
        }
        String weaponId = srcPdc.get(PROJ_WEAPON_KEY, PersistentDataType.STRING);
        if (weaponId != null) {
            dstPdc.set(PROJ_WEAPON_KEY, PersistentDataType.STRING, weaponId);
        }

        Location origin = originOfProjectile(from);
        if (origin != null) {
            projOrigin.put(to.getUniqueId(), origin.clone());
            if (!dstPdc.has(RoundsAirbornePhysics.KEY_PROJ_ORIGIN, PersistentDataType.STRING)) {
                dstPdc.set(
                        RoundsAirbornePhysics.KEY_PROJ_ORIGIN,
                        PersistentDataType.STRING,
                        origin.getX() + "," + origin.getY() + "," + origin.getZ());
            }
        }
        Float force = arrowForce.get(from.getUniqueId());
        if (force == null) {
            float pdcForce = RoundsAirbornePhysics.resolveForce(from, -1.0f);
            if (pdcForce >= 0.0f) {
                force = pdcForce;
            }
        }
        if (force != null) {
            arrowForce.put(to.getUniqueId(), force);
            if (!dstPdc.has(RoundsAirbornePhysics.KEY_ARROW_FORCE, PersistentDataType.FLOAT)) {
                dstPdc.set(RoundsAirbornePhysics.KEY_ARROW_FORCE, PersistentDataType.FLOAT, force);
            }
        }

        if (carryEnderShot && isEnderShotProjectile(from)) {
            dstPdc.set(PROJ_ENDER_KEY, PersistentDataType.BYTE, (byte) 1);
            srcPdc.remove(PROJ_ENDER_KEY);
            if (from.getShooter() instanceof Player shooter) {
                activeEnderProjByPlayer.put(shooter.getUniqueId(), to.getUniqueId());
            }
        } else if (!carryEnderShot) {
            dstPdc.remove(PROJ_ENDER_KEY);
        }
    }

    /** Returns {@code true} if {@code attacker} executed a full melee swing. */
    static boolean isFullMeleeSwing(Player attacker) {
        return attacker != null && attacker.getAttackCooldown() >= 0.9f;
    }

    /** Returns {@code true} if {@code proj} is a Cryo Orb snowball. */
    static boolean isCryoOrb(Projectile proj) {
        return hasProjectileTag(proj, "cryo_orb");
    }

    /** Returns {@code true} if {@code proj} is a Spider Cocoon snowball. */
    static boolean isWebCocoon(Projectile proj) {
        return hasProjectileTag(proj, "web_cocoon");
    }

    /** Returns {@code true} if {@code proj} is an extra Shotgun Crossbow pellet. */
    static boolean isShotgunPellet(Projectile proj) {
        return hasProjectileTag(proj, "shotgun_pellet");
    }

    /** Returns {@code true} if {@code proj} is a Flame Bow arrow or burning arrow. */
    static boolean isFlameArrow(Projectile proj) {
        return hasProjectileTag(proj, "flame_arrow")
                || (proj instanceof AbstractArrow && proj.getFireTicks() > 0);
    }

    /**
     * Returns {@code true} if {@code card} is an active weapon or gadget with a trackable cooldown
     * for the ActionBar HUD.
     */
    static boolean isActiveCooldownCard(RoundsCard card) {
        if (card == null) return false;
        return switch (card) {
            case W_GRAPPLE_HOOK,
                    W_TNT_SATCHEL,
                    W_SPIDER_COCOON,
                    W_GRAVITY_STAFF,
                    W_CHARGE_SPEAR,
                    W_BLOOD_AXE,
                    W_CHAOS_DIE,
                    W_LIGHTNING_ROD,
                    W_BLINK_DAGGER,
                    W_HARPOON,
                    W_SOUL_SCYTHE,
                    W_FANG_STAFF,
                    PHY_QUANTUM_SWAP,
                    META_TIME_ANCHOR,
                    PHY_BOUNCE_PAD,
                    PERK_BLOOD_OFFERING,
                    PERK_ENDER_SHOT,
                    PERK_WOOL_RETURN ->
                    true;
            default -> false;
        };
    }

    private static boolean isActiveRightClickCard(RoundsCard card) {
        if (card == null) return false;
        return switch (card) {
            case W_FROST_ORBS,
                    W_GRAPPLE_HOOK,
                    W_TNT_SATCHEL,
                    W_SPIDER_COCOON,
                    W_GRAVITY_STAFF,
                    W_CHARGE_SPEAR,
                    W_BLOOD_AXE,
                    W_CHAOS_DIE,
                    W_LIGHTNING_ROD,
                    W_BLINK_DAGGER,
                    W_FANG_STAFF,
                    PHY_QUANTUM_SWAP,
                    META_TIME_ANCHOR,
                    PHY_BOUNCE_PAD,
                    PERK_BLOOD_OFFERING ->
                    true;
            default -> false;
        };
    }

    /** Returns the {@link RoundsCard} tagged onto an item via PDC, or {@code null}. */
    RoundsCard cardOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id =
                item.getItemMeta()
                        .getPersistentDataContainer()
                        .get(CARD_KEY, PersistentDataType.STRING);
        return RoundsCard.byId(id);
    }

    /** Handles active right-click weapon/gadget abilities and left-click Ender Shot arming. */
    boolean onInteract(Player player, PlayerInteractEvent event) {
        if (player == null || event == null || !ctx.isFighting(player)) return false;
        Action action = event.getAction();
        UUID id = player.getUniqueId();
        long now = ctx.nowMs();
        RoundsFighterState state = ctx.state(id);

        if (action == Action.LEFT_CLICK_AIR
                && event.getHand() == EquipmentSlot.HAND
                && ctx.hasCard(id, RoundsCard.PERK_ENDER_SHOT)
                && !ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            RoundsCard mainCard = cardOf(player.getInventory().getItemInMainHand());
            if (mainCard != null && mainCard.supportsEnderShot()) {
                return armEnderShot(player, state, now);
            }
        }

        if (event.getHand() == EquipmentSlot.OFF_HAND
                && cardOf(player.getInventory().getItemInMainHand()) != null) {
            return false;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return false;

        ItemStack item = event.getItem();
        if (action == Action.RIGHT_CLICK_AIR
                && item != null
                && item.getType() == Material.SHEARS
                && ctx.hasCard(id, RoundsCard.PERK_WOOL_RETURN)
                && !ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            return activateWoolReturn(player, state, now, event);
        }

        RoundsCard card = cardOf(item);
        if (card == null) return false;

        EquipmentSlot hand = event.getHand() != null ? event.getHand() : EquipmentSlot.HAND;

        return switch (card) {
            case W_TNT_SATCHEL -> activateTntSatchel(player, state, hand, item, now, event);
            case W_FROST_ORBS -> activateFrostOrb(player, state, hand, item, now, event);
            case W_SPIDER_COCOON -> activateSpiderCocoon(player, state, now, event);
            case W_GRAVITY_STAFF -> activateGravityStaff(player, state, now, event);
            case W_CHARGE_SPEAR -> activateChargeSpear(player, state, now, event);
            case W_BLOOD_AXE -> activateBloodAxe(player, state, now, event);
            case W_CHAOS_DIE -> activateChaosDie(player, state, hand, item, now, event);
            case W_LIGHTNING_ROD -> activateLightningRod(player, state, now, event);
            case W_BLINK_DAGGER -> activateBlinkDagger(player, state, now, event);
            case W_FANG_STAFF -> activateFangStaff(player, state, now, event);
            case PHY_QUANTUM_SWAP -> activateQuantumSwap(player, state, now, event);
            case META_TIME_ANCHOR -> activateTimeAnchor(player, state, now, event);
            case PHY_BOUNCE_PAD -> activateBouncePad(player, state, now, event);
            case PERK_BLOOD_OFFERING -> activateBloodOffering(player, state, now, event);
            default -> false;
        };
    }

    /** Handles {@code W_GRAPPLE_HOOK} terrain zipping and enemy yanking. */
    void onFish(PlayerFishEvent event) {
        if (event == null) return;
        Player player = event.getPlayer();
        if (!ctx.isFighting(player)) return;
        PlayerInventory inv = player.getInventory();
        if (cardOf(inv.getItemInMainHand()) != RoundsCard.W_GRAPPLE_HOOK
                && cardOf(inv.getItemInOffHand()) != RoundsCard.W_GRAPPLE_HOOK) {
            return;
        }

        UUID id = player.getUniqueId();
        long now = ctx.nowMs();
        RoundsFighterState state = ctx.state(id);
        PlayerFishEvent.State fishState = event.getState();

        if (fishState == PlayerFishEvent.State.FISHING) {
            if (!state.isReady(RoundsCard.W_GRAPPLE_HOOK, now)) {
                sendCooldown(player, state.remainingMs(RoundsCard.W_GRAPPLE_HOOK, now));
                event.setCancelled(true);
            }
            return;
        }

        FishHook hook = event.getHook();
        if (fishState == PlayerFishEvent.State.CAUGHT_ENTITY) {
            if (event.getCaught() instanceof Player target
                    && !target.equals(player)
                    && ctx.isFighting(target)) {
                yankTarget(player, target, state, now, hook, event);
            }
            return;
        }

        if (fishState == PlayerFishEvent.State.REEL_IN
                && hook.getHookedEntity() instanceof Player target
                && !target.equals(player)
                && ctx.isFighting(target)) {
            yankTarget(player, target, state, now, hook, event);
            return;
        }

        boolean anchored =
                fishState == PlayerFishEvent.State.IN_GROUND
                        || ((fishState == PlayerFishEvent.State.REEL_IN
                                        || fishState == PlayerFishEvent.State.FAILED_ATTEMPT)
                                && (hook.isOnGround() || isNearSolidBlock(hook.getLocation())));
        if (!anchored) return;

        if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            hook.remove();
            return;
        }
        if (!state.isReady(RoundsCard.W_GRAPPLE_HOOK, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_GRAPPLE_HOOK, now));
            event.setCancelled(true);
            hook.remove();
            return;
        }

        Vector zip = zipVelocity(player.getLocation().toVector(), hook.getLocation().toVector());
        player.setVelocity(zip);
        player.getWorld()
                .playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.0f, 1.3f);
        ctx.onMobilityTrigger(player);
        completeActiveUse(
                player, state, RoundsCard.W_GRAPPLE_HOOK, 3_000L, now, Material.FISHING_ROD);
        hook.remove();
    }

    private void yankTarget(
            Player player,
            Player target,
            RoundsFighterState state,
            long now,
            FishHook hook,
            PlayerFishEvent event) {
        if (!state.isReady(RoundsCard.W_GRAPPLE_HOOK, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_GRAPPLE_HOOK, now));
            event.setCancelled(true);
            hook.remove();
            return;
        }
        Vector yank =
                yankVelocity(target.getLocation().toVector(), player.getLocation().toVector());
        target.setVelocity(yank);
        ctx.tagKnockback(target, player, Math.hypot(yank.getX(), yank.getZ()));
        target.getWorld()
                .playSound(target.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1.0f, 0.8f);
        completeActiveUse(
                player, state, RoundsCard.W_GRAPPLE_HOOK, 4_000L, now, Material.FISHING_ROD);
        hook.remove();
    }

    /** Records exact bow force and weapon card when {@link EntityShootBowEvent} is forwarded. */
    void onShootBow(EntityShootBowEvent event) {
        if (event == null || event.getProjectile() == null) return;
        Entity projEntity = event.getProjectile();
        arrowForce.put(projEntity.getUniqueId(), event.getForce());
        if (projEntity instanceof Projectile proj && event.getBow() != null) {
            RoundsCard bowCard = cardOf(event.getBow());
            if (bowCard != null) {
                proj.getPersistentDataContainer()
                        .set(PROJ_WEAPON_KEY, PersistentDataType.STRING, bowCard.id());
            }
        }
    }

    /** Tracks launched Void Pearls, Harpoon cooldown/returns, Wind Charges, and special shots. */
    void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event == null) return;
        Projectile proj = event.getEntity();
        if (RoundsAirbornePhysics.isDerivedProjectile(proj)) {
            ctx.trackEntity(proj);
            return;
        }
        if (!(proj.getShooter() instanceof Player player) || !ctx.isFighting(player)) return;

        UUID id = player.getUniqueId();
        long now = ctx.nowMs();
        RoundsFighterState state = ctx.state(id);
        int epoch = this.roundEpoch;

        if (proj instanceof Trident trident && ctx.hasCard(id, RoundsCard.W_HARPOON)) {
            if (state != null && !state.isReady(RoundsCard.W_HARPOON, now)) {
                event.setCancelled(true);
                sendCooldown(player, state.remainingMs(RoundsCard.W_HARPOON, now));
                BukkitTask ensureInInv =
                        Bukkit.getScheduler()
                                .runTask(
                                        ctx.plugin(),
                                        () -> {
                                            if (epoch == this.roundEpoch
                                                    && ctx.isFighting(player)
                                                    && !hasCardInInventory(
                                                            player, RoundsCard.W_HARPOON)) {
                                                player.getInventory()
                                                        .addItem(
                                                                buildCardItem(
                                                                        player,
                                                                        RoundsCard.W_HARPOON,
                                                                        ctx.state(id)));
                                            }
                                        });
                ctx.trackTask(ensureInInv);
                return;
            }
            ctx.trackEntity(proj);
            if (state != null) {
                completeActiveUse(
                        player, state, RoundsCard.W_HARPOON, 2_000L, now, Material.TRIDENT);
            }
            stampProjectileMetadata(
                    trident, "harpoon", RoundsCard.W_HARPOON, player.getLocation(), 1.0f);
            BukkitTask safety =
                    Bukkit.getScheduler()
                            .runTaskLater(
                                    ctx.plugin(),
                                    () -> {
                                        if (trident.isValid()) {
                                            trident.remove();
                                        }
                                        if (epoch == this.roundEpoch
                                                && ctx.isFighting(player)
                                                && !hasCardInInventory(
                                                        player, RoundsCard.W_HARPOON)) {
                                            player.getInventory()
                                                    .addItem(
                                                            buildCardItem(
                                                                    player,
                                                                    RoundsCard.W_HARPOON,
                                                                    ctx.state(id)));
                                        }
                                    },
                                    24L);
            ctx.trackTask(safety);
            return;
        }

        if (proj instanceof WindCharge && ctx.hasCard(id, RoundsCard.W_MACE_WIND)) {
            if (ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
                event.setCancelled(true);
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                return;
            }
            ctx.trackEntity(proj);
            windRefillAtMs.putIfAbsent(id, now + WIND_REFILL_MS);
            ctx.onMobilityTrigger(player);
            return;
        }

        ctx.trackEntity(proj);

        if (proj instanceof EnderPearl && ctx.hasCard(id, RoundsCard.W_VOID_PEARLS)) {
            stampProjectileMetadata(
                    proj, "void_pearl", RoundsCard.W_VOID_PEARLS, player.getLocation(), 1.0f);
            pearlRefillAtMs.putIfAbsent(id, now + PEARL_REFILL_MS);
            ctx.onMobilityTrigger(player);
            return;
        }

        if (proj instanceof Snowball) {
            RoundsCard weapon = weaponOfProjectile(proj);
            if (weapon == RoundsCard.W_FROST_ORBS && isPrimaryProjectile(proj)) {
                tryArmEnderShotOnLaunch(player, state, proj, weapon, now);
            }
            return;
        }

        if (proj instanceof AbstractArrow) {
            RoundsCard weapon = weaponOfProjectile(proj);
            if (weapon == null) {
                RoundsCard main = cardOf(player.getInventory().getItemInMainHand());
                if (main == RoundsCard.W_RAIL_CROSSBOW
                        || main == RoundsCard.W_SHOTGUN_CROSSBOW
                        || main == RoundsCard.W_FLAME_BOW) {
                    weapon = main;
                } else {
                    RoundsCard off = cardOf(player.getInventory().getItemInOffHand());
                    if (off == RoundsCard.W_RAIL_CROSSBOW
                            || off == RoundsCard.W_SHOTGUN_CROSSBOW
                            || off == RoundsCard.W_FLAME_BOW) {
                        weapon = off;
                    }
                }
            }
            float force = forceOfProjectile(proj);
            if (weapon == RoundsCard.W_RAIL_CROSSBOW) {
                stampProjectileMetadata(
                        proj,
                        "rail_arrow",
                        RoundsCard.W_RAIL_CROSSBOW,
                        player.getLocation(),
                        force);
                proj.setVelocity(proj.getVelocity().multiply(1.35));
                if (isPrimaryProjectile(proj)) {
                    tryArmEnderShotOnLaunch(player, state, proj, RoundsCard.W_RAIL_CROSSBOW, now);
                }
            } else if (weapon == RoundsCard.W_SHOTGUN_CROSSBOW) {
                launchShotgunFan(player, state, proj, force, now);
            } else if (weapon == RoundsCard.W_FLAME_BOW) {
                stampProjectileMetadata(
                        proj, "flame_arrow", RoundsCard.W_FLAME_BOW, player.getLocation(), force);
                if (isPrimaryProjectile(proj)) {
                    tryArmEnderShotOnLaunch(player, state, proj, RoundsCard.W_FLAME_BOW, now);
                }
            }
        }
    }

    /** Handles Frost Orb hits, Spider Cocoon web traps, Void Pearls, and Ender Shot landings. */
    void onProjectileHit(ProjectileHitEvent event) {
        if (event == null) return;
        Projectile proj = event.getEntity();
        if (!(proj.getShooter() instanceof Player shooter) || !ctx.isFighting(shooter)) return;

        String tag =
                proj.getPersistentDataContainer().get(PROJECTILE_KEY, PersistentDataType.STRING);
        if (tag != null) {
            switch (tag) {
                case "cryo_orb" -> handleCryoOrbHit(shooter, proj, event);
                case "web_cocoon" -> handleWebCocoonHit(shooter, proj, event);
                case "void_pearl" -> handleVoidPearlHit(shooter, proj, event);
                case "shotgun_pellet" -> handleShotgunPelletHit(shooter, proj, event);
                default -> {}
            }
        }

        if (isEnderShotProjectile(proj)) {
            handleEnderShotLanding(shooter, proj, event);
        }
    }

    /** Cancels block destruction and applies custom Satchel / Swap TNT damage and knockback. */
    void onEntityExplode(EntityExplodeEvent event) {
        if (event == null) return;
        Entity entity = event.getEntity();
        String kind = entity.getPersistentDataContainer().get(TNT_KEY, PersistentDataType.STRING);
        if (kind == null) return;

        event.blockList().clear();
        String ownerRaw =
                entity.getPersistentDataContainer().get(TNT_OWNER_KEY, PersistentDataType.STRING);
        Player owner = null;
        if (ownerRaw != null) {
            try {
                owner = ctx.player(UUID.fromString(ownerRaw));
            } catch (IllegalArgumentException ignored) {
                owner = null;
            }
        }
        if (owner == null || !ctx.isFighting(owner)) return;

        boolean satchel = "satchel".equals(kind);
        double maxDmg = satchel ? 6.5 : 6.0;
        double radius = satchel ? 4.5 : 3.5;
        Location center = entity.getLocation();
        center.getWorld()
                .playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, satchel ? 1.0f : 1.3f);
        center.getWorld().spawnParticle(Particle.EXPLOSION, center, 2, 0.35, 0.35, 0.35, 0.0);

        for (Player target : ctx.aliveFighters()) {
            if (!target.getWorld().equals(center.getWorld())) continue;
            double dist = target.getLocation().distance(center);
            if (dist > radius) continue;

            if (target.equals(owner)) {
                if (satchel && !ctx.hasCard(owner.getUniqueId(), RoundsCard.PHY_HEAVY_CURSE)) {
                    Vector push = horizontalPush(center, target.getLocation(), 0.75, 0.55);
                    target.setVelocity(push);
                    ctx.onMobilityTrigger(owner);
                }
                continue;
            }

            if (!exposed(center, target)) continue;

            double scale = Math.clamp(1.0 - (dist / radius) * 0.65, 0.35, 1.0);
            double dmg = maxDmg * scale;
            ctx.dealAbilityDamage(owner, target, dmg, "explosion", false);

            if (ctx.isFighting(target)) {
                double horiz = satchel ? 0.85 : 0.65;
                Vector push = horizontalPush(center, target.getLocation(), horiz, 0.50);
                target.setVelocity(push);
                ctx.tagKnockback(target, owner, Math.hypot(push.getX(), push.getZ()));
            }
        }

        if (satchel) {
            breakNeighboringWool(center, radius);
        }
        ctx.notifyExplosionPull(owner, event.getLocation());
    }

    /**
     * Applies non-mutating weapon-specific damage modifiers for Mace, Katana, Crossbow, Bow,
     * Harpoon, Spear, and Blood Axe.
     */
    void onAttackModifiers(
            RoundsCombatContext.HitCalculation hit, EntityDamageByEntityEvent event) {
        if (hit == null || hit.attacker == null || hit.victim == null) return;
        UUID attackerId = hit.attacker.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        long now = ctx.nowMs();

        if (hit.melee) {
            RoundsCard mainCard = meleeWeaponOf(hit.attacker);
            if (mainCard == RoundsCard.W_MACE_WIND) {
                double smash = RoundsBalance.maceSmashBonus(hit.attacker.getFallDistance());
                if (smash > 0.0) {
                    hit.baseDamage = 6.0;
                    hit.weaponBonus += smash;
                    hit.isCrit = false;
                }
            } else if (mainCard == RoundsCard.W_KATANA) {
                if (attackerState != null
                        && attackerState.katanaHits == 2
                        && now <= attackerState.katanaWindowUntilMs
                        && isFullMeleeSwing(hit.attacker)) {
                    hit.weaponBonus += 2.0;
                }
            } else if (mainCard == RoundsCard.W_CHARGE_SPEAR) {
                if (hit.attacker.isSprinting()
                        || (attackerState != null && now < attackerState.dashBuffUntilMs)) {
                    hit.weaponBonus += 3.5;
                    hit.shieldBreak = true;
                }
            } else if (mainCard == RoundsCard.W_BLOOD_AXE
                    && now < bloodAxeBuffUntilMs.getOrDefault(attackerId, 0L)) {
                hit.multiplier += 0.10;
            }
        } else if (hit.projectile
                && event != null
                && event.getDamager() instanceof Projectile proj) {
            RoundsCard weapon = weaponOfProjectile(proj);
            if (weapon == RoundsCard.W_RAIL_CROSSBOW) {
                hit.baseDamage = 6.5;
                double dist = shotDistance(proj, hit.attacker, hit.victim, hit.distance);
                if (dist >= 10.0) {
                    hit.weaponBonus += 3.0;
                }
            } else if (weapon == RoundsCard.W_SHOTGUN_CROSSBOW
                    || hasProjectileTag(proj, "shotgun_arrow")
                    || hasProjectileTag(proj, "shotgun_pellet")) {
                hit.baseDamage = 3.5;
                hit.isCrit = false;
                hit.victim.setNoDamageTicks(0);
            } else if (weapon == RoundsCard.W_FLAME_BOW) {
                float force = Math.clamp(forceOfProjectile(proj), 0.1f, 1.0f);
                hit.baseDamage = 7.0 * force;
                hit.isCrit = false;
            } else if (weapon == RoundsCard.W_HARPOON
                    || (proj instanceof Trident && ctx.hasCard(attackerId, RoundsCard.W_HARPOON))) {
                hit.baseDamage = 7.5;
                double dist = shotDistance(proj, hit.attacker, hit.victim, hit.distance);
                if (dist >= 5.0) {
                    hit.weaponBonus += 1.5;
                    if (isPrimaryProjectile(proj)) {
                        hit.knockbackMultiplier = 0.0;
                    }
                }
            }
        }

        if (attackerState != null) {
            if (now < attackerState.voidPearlBuffUntilMs) {
                hit.flatBonus += 3.5;
            }
            if (now < attackerState.glideDashBuffUntilMs) {
                hit.flatBonus += 4.0;
            }
            if (now < attackerState.wallJumpBuffUntilMs) {
                hit.flatBonus += 3.0;
            }
            if (now < attackerState.enderTeleBuffUntilMs) {
                hit.flatBonus += 4.0;
            }
        }
    }

    /**
     * Applies weapon post-hit effects ONLY after shield block passes (Katana combo, Blood Axe heal,
     * Soul Scythe heal + anti-heal, Mace smash mark, Flame Bow ignite, Rail Glow, Harpoon yank).
     */
    void onPostHit(
            Player attacker,
            Player victim,
            RoundsCombatContext.HitCalculation hit,
            Projectile proj,
            boolean fullMeleeSwing,
            float bowForce) {
        if (attacker == null
                || victim == null
                || !ctx.isFighting(attacker)
                || !ctx.isFighting(victim)) {
            return;
        }
        UUID attackerId = attacker.getUniqueId();
        RoundsFighterState attackerState = ctx.state(attackerId);
        if (attackerState == null) return;

        long now = ctx.nowMs();
        boolean melee = hit != null ? hit.melee : proj == null;
        boolean projectile = hit != null ? hit.projectile : proj != null;
        double fallbackDist = hit != null ? hit.distance : 0.0;

        if (melee) {
            RoundsCard mainCard = meleeWeaponOf(attacker);
            if (mainCard == RoundsCard.W_MACE_WIND && hit != null && hit.weaponBonus > 0.0) {
                attackerState.maceLandSmashAtMs = now;
                attackerState.maceLandSmashTarget = victim.getUniqueId();
                victim.getWorld()
                        .spawnParticle(
                                Particle.GUST,
                                victim.getLocation().add(0, 1, 0),
                                4,
                                0.3,
                                0.3,
                                0.3,
                                0);
                victim.getWorld()
                        .playSound(victim.getLocation(), Sound.ITEM_MACE_SMASH_GROUND, 0.9f, 1.1f);
                ctx.onConditionalProc(attacker, RoundsCard.W_MACE_WIND);
                ctx.sendProcToast(
                        attacker,
                        I18n.tr("rounds.proc.generic", RoundsCard.W_MACE_WIND.title())
                                .color(NamedTextColor.AQUA));
            } else if (mainCard == RoundsCard.W_KATANA && fullMeleeSwing) {
                if (now > attackerState.katanaWindowUntilMs) {
                    attackerState.katanaHits = 0;
                }
                attackerState.katanaHits++;
                attackerState.katanaWindowUntilMs = now + 4_000L;
                if (attackerState.katanaHits >= 3) {
                    attackerState.katanaHits = 0;
                    attacker.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, 0));
                    victim.getWorld()
                            .spawnParticle(
                                    Particle.SWEEP_ATTACK,
                                    victim.getLocation().add(0, 1.0, 0),
                                    2,
                                    0.2,
                                    0.2,
                                    0.2,
                                    0);
                    victim.getWorld()
                            .playSound(
                                    victim.getLocation(),
                                    Sound.ENTITY_PLAYER_ATTACK_SWEEP,
                                    1.0f,
                                    1.3f);
                    ctx.onConditionalProc(attacker, RoundsCard.W_KATANA);
                    ctx.sendProcToast(
                            attacker,
                            I18n.tr("rounds.proc.generic", RoundsCard.W_KATANA.title())
                                    .color(NamedTextColor.GOLD));
                }
            } else if (mainCard == RoundsCard.W_BLOOD_AXE
                    && fullMeleeSwing
                    && now < bloodAxeBuffUntilMs.getOrDefault(attackerId, 0L)
                    && attackerState.bloodAxeHealsRemaining > 0) {
                attackerState.bloodAxeHealsRemaining--;
                ctx.grantHeal(attacker, 1.0);
                ctx.onConditionalProc(attacker, RoundsCard.W_BLOOD_AXE);
            } else if (mainCard == RoundsCard.W_SOUL_SCYTHE
                    && fullMeleeSwing
                    && attackerState.isReady(RoundsCard.W_SOUL_SCYTHE, now)) {
                attackerState.setCooldown(
                        RoundsCard.W_SOUL_SCYTHE, now, 5_000L, ctx.playerCdr(attackerId), false);
                ctx.grantHeal(attacker, 1.5);
                ctx.applyAntiHeal(victim);
                ctx.onConditionalProc(attacker, RoundsCard.W_SOUL_SCYTHE);
            } else if (mainCard == RoundsCard.W_CHARGE_SPEAR
                    && hit != null
                    && hit.weaponBonus > 0.0) {
                ctx.onConditionalProc(attacker, RoundsCard.W_CHARGE_SPEAR);
            }
        } else if (projectile && proj != null && isPrimaryProjectile(proj)) {
            RoundsCard weapon = weaponOfProjectile(proj);
            if (weapon == RoundsCard.W_FLAME_BOW) {
                float force = bowForce > 0.0f ? bowForce : forceOfProjectile(proj);
                if (force >= 0.90f
                        && now
                                >= attackerState.igniteCooldownByTarget.getOrDefault(
                                        victim.getUniqueId(), 0L)) {
                    attackerState.igniteCooldownByTarget.put(victim.getUniqueId(), now + 3_000L);
                    igniteTarget(victim, 40);
                    ctx.onConditionalProc(attacker, RoundsCard.W_FLAME_BOW);
                }
            } else if (weapon == RoundsCard.W_RAIL_CROSSBOW) {
                double dist = shotDistance(proj, attacker, victim, fallbackDist);
                if (dist >= 10.0) {
                    victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 80, 0));
                    ctx.onConditionalProc(attacker, RoundsCard.W_RAIL_CROSSBOW);
                }
            } else if (weapon == RoundsCard.W_HARPOON
                    || (proj instanceof Trident && ctx.hasCard(attackerId, RoundsCard.W_HARPOON))) {
                double dist = shotDistance(proj, attacker, victim, fallbackDist);
                if (dist >= 5.0) {
                    victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0));
                    victim.getWorld()
                            .spawnParticle(
                                    Particle.ELECTRIC_SPARK,
                                    victim.getLocation().add(0, 1.0, 0),
                                    16,
                                    0.35,
                                    0.5,
                                    0.35,
                                    0.08);
                    victim.getWorld()
                            .playSound(
                                    victim.getLocation(),
                                    Sound.ENTITY_LIGHTNING_BOLT_IMPACT,
                                    0.6f,
                                    1.5f);
                    Location attackerLoc = attacker.getLocation().clone();
                    int epoch = this.roundEpoch;
                    BukkitTask pullTask =
                            Bukkit.getScheduler()
                                    .runTaskLater(
                                            ctx.plugin(),
                                            () -> {
                                                if (epoch != this.roundEpoch
                                                        || !ctx.isFighting(victim)
                                                        || !victim.getWorld()
                                                                .equals(attackerLoc.getWorld())) {
                                                    return;
                                                }
                                                Vector pull =
                                                        attackerLoc
                                                                .toVector()
                                                                .subtract(
                                                                        victim.getLocation()
                                                                                .toVector());
                                                double horizDist =
                                                        Math.hypot(pull.getX(), pull.getZ());
                                                Vector flat = pull.clone().setY(0);
                                                Vector vel =
                                                        flat.lengthSquared() > 1.0e-6
                                                                ? flat.normalize()
                                                                        .multiply(
                                                                                Math.clamp(
                                                                                        horizDist
                                                                                                        * 0.10
                                                                                                + 0.30,
                                                                                        0.55,
                                                                                        1.35))
                                                                : new Vector();
                                                vel.setY(
                                                        Math.clamp(
                                                                pull.getY() * 0.18 + 0.22,
                                                                0.16,
                                                                0.45));
                                                victim.setVelocity(vel);
                                                ctx.tagKnockback(
                                                        victim,
                                                        attacker,
                                                        Math.hypot(vel.getX(), vel.getZ()));
                                            },
                                            1L);
                    ctx.trackTask(pullTask);
                    ctx.onConditionalProc(attacker, RoundsCard.W_HARPOON);
                }
            }
        }

        if (melee || (projectile && proj != null && isPrimaryProjectile(proj))) {
            if (now < attackerState.voidPearlBuffUntilMs) {
                attackerState.voidPearlBuffUntilMs = 0L;
            }
            if (now < attackerState.glideDashBuffUntilMs) {
                attackerState.glideDashBuffUntilMs = 0L;
            }
            if (now < attackerState.wallJumpBuffUntilMs) {
                attackerState.wallJumpBuffUntilMs = 0L;
            }
            if (now < attackerState.enderTeleBuffUntilMs) {
                attackerState.enderTeleBuffUntilMs = 0L;
            }
        }
    }

    /** Drains shield stamina on block, breaks shield on depletion, or triggers Aegis knockback. */
    void onShieldBlock(
            Player defender,
            Player attacker,
            double blockedDamage,
            boolean isAxe,
            boolean hasPierce) {
        if (defender == null || !ctx.isFighting(defender)) return;
        long now = ctx.nowMs();
        UUID defId = defender.getUniqueId();
        RoundsFighterState state = ctx.state(defId);
        state.shieldLastBlockMs = now;
        double drain = Math.max(0.0, blockedDamage) + (isAxe ? 5.0 : 0.0) + (hasPierce ? 2.5 : 0.0);
        state.shieldStamina = Math.max(0.0, state.shieldStamina - drain);

        if (state.shieldStamina <= 0.0) {
            state.shieldBrokenUntilMs = now + RoundsBalance.SHIELD_BREAK_MS;
            defender.setCooldown(Material.SHIELD, 80);
            defender.getWorld()
                    .playSound(defender.getLocation(), Sound.ITEM_SHIELD_BREAK, 1.0f, 0.9f);
            ctx.sendActionBar(
                    defender, I18n.tr("rounds.proc.shield_broken").color(NamedTextColor.RED));
            return;
        }

        boolean closeRange =
                attacker != null
                        && ctx.isFighting(attacker)
                        && attacker.getWorld().equals(defender.getWorld())
                        && attacker.getLocation().distanceSquared(defender.getLocation())
                                <= 4.5 * 4.5;
        if (closeRange
                && ctx.hasCard(defId, RoundsCard.W_AEGIS_SHIELD)
                && state.isReady(RoundsCard.W_AEGIS_SHIELD, now)) {
            state.setCooldown(RoundsCard.W_AEGIS_SHIELD, now, 2_500L, 0.0, true);
            defender.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 1));
            Vector push =
                    horizontalPush(defender.getLocation(), attacker.getLocation(), 0.75, 0.28);
            attacker.setVelocity(push);
            ctx.tagKnockback(attacker, defender, 0.75);
            defender.getWorld()
                    .playSound(defender.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.25f);
            ctx.onConditionalProc(defender, RoundsCard.W_AEGIS_SHIELD);
        }
    }

    /** Legacy hook retained for session compatibility (Soul Scythe kill heal removed in v3). */
    void onKill(Player killer, Player victim) {}

    /** Refills ammo/gadgets and regenerates shield stamina once per second. */
    void tickSecond(long nowMs) {
        for (Player player : ctx.aliveFighters()) {
            UUID id = player.getUniqueId();
            RoundsFighterState state = ctx.state(id);

            if (ctx.hasCard(id, RoundsCard.W_MACE_WIND)) {
                tickRefill(
                        player,
                        windRefillAtMs,
                        nowMs,
                        WIND_REFILL_MS,
                        2,
                        Material.WIND_CHARGE,
                        null);
            }
            if (ctx.hasCard(id, RoundsCard.W_FROST_ORBS)) {
                tickRefill(
                        player,
                        frostRefillAtMs,
                        nowMs,
                        FROST_REFILL_MS,
                        4,
                        Material.SNOWBALL,
                        () -> buildSingleCardItem(player, RoundsCard.W_FROST_ORBS, state));
            }
            if (ctx.hasCard(id, RoundsCard.W_TNT_SATCHEL)) {
                tickRefill(
                        player,
                        tntRefillAtMs,
                        nowMs,
                        TNT_REFILL_MS,
                        3,
                        Material.TNT,
                        () -> buildSingleCardItem(player, RoundsCard.W_TNT_SATCHEL, state));
            }
            if (ctx.hasCard(id, RoundsCard.W_VOID_PEARLS)) {
                tickRefill(
                        player,
                        pearlRefillAtMs,
                        nowMs,
                        PEARL_REFILL_MS,
                        2,
                        Material.ENDER_PEARL,
                        () -> buildSingleCardItem(player, RoundsCard.W_VOID_PEARLS, state));
            }

            if (ctx.hasCard(id, RoundsCard.W_RAIL_CROSSBOW)
                    || ctx.hasCard(id, RoundsCard.W_FLAME_BOW)
                    || ctx.hasCard(id, RoundsCard.W_SHOTGUN_CROSSBOW)) {
                replenishArrows(player);
            }

            boolean hasAegis = ctx.hasCard(id, RoundsCard.W_AEGIS_SHIELD);
            double maxStamina = hasAegis ? AEGIS_MAX_STAMINA : RoundsBalance.SHIELD_MAX_STAMINA;
            double shieldRegen = hasAegis ? 2.5 : 2.0;
            if (!player.isBlocking()
                    && !state.isShieldBroken(nowMs)
                    && nowMs - state.shieldLastBlockMs >= 1_000L) {
                state.shieldStamina = Math.min(maxStamina, state.shieldStamina + shieldRegen);
            }

            if (state.enderShotInFlight) {
                UUID enderProjId = activeEnderProjByPlayer.get(id);
                Entity tracked = enderProjId != null ? Bukkit.getEntity(enderProjId) : null;
                if (tracked == null || !tracked.isValid()) {
                    state.enderShotInFlight = false;
                    activeEnderProjByPlayer.remove(id);
                }
            }
        }
    }

    /** Clears per-round weapon state. */
    void clearRound() {
        roundEpoch++;
        bloodAxeBuffUntilMs.clear();
        windRefillAtMs.clear();
        frostRefillAtMs.clear();
        tntRefillAtMs.clear();
        pearlRefillAtMs.clear();
        arrowForce.clear();
        projOrigin.clear();
        activeEnderProjByPlayer.clear();
    }

    private boolean activateTntSatchel(
            Player player,
            RoundsFighterState state,
            EquipmentSlot hand,
            ItemStack item,
            long now,
            PlayerInteractEvent event) {
        event.setCancelled(true);
        if (item == null || item.getAmount() <= 0) return true;
        if (!state.isReady(RoundsCard.W_TNT_SATCHEL, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_TNT_SATCHEL, now));
            return true;
        }
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location spawnLoc = eye.clone().add(dir.clone().multiply(0.55));
        TNTPrimed tnt =
                player.getWorld()
                        .spawn(
                                spawnLoc,
                                TNTPrimed.class,
                                charge -> {
                                    charge.setSource(player);
                                    charge.setFuseTicks(28);
                                    charge.setYield(2.0f);
                                    charge.setIsIncendiary(false);
                                    charge.setPersistent(false);
                                    charge.setVelocity(
                                            dir.clone().multiply(1.05).add(new Vector(0, 0.14, 0)));
                                    charge.getPersistentDataContainer()
                                            .set(TNT_KEY, PersistentDataType.STRING, "satchel");
                                    charge.getPersistentDataContainer()
                                            .set(
                                                    TNT_OWNER_KEY,
                                                    PersistentDataType.STRING,
                                                    player.getUniqueId().toString());
                                });
        if (!tnt.isValid()) return true;
        ctx.trackEntity(tnt);
        consumeOne(player, hand, item);
        tntRefillAtMs.putIfAbsent(player.getUniqueId(), now + TNT_REFILL_MS);
        player.getWorld().playSound(spawnLoc, Sound.ENTITY_TNT_PRIMED, 0.9f, 1.1f);
        completeActiveUse(player, state, RoundsCard.W_TNT_SATCHEL, 3_500L, now, Material.TNT);
        return true;
    }

    private boolean activateFrostOrb(
            Player player,
            RoundsFighterState state,
            EquipmentSlot hand,
            ItemStack item,
            long now,
            PlayerInteractEvent event) {
        event.setCancelled(true);
        if (item == null || item.getAmount() <= 0) return true;
        if (!state.isReady(RoundsCard.W_FROST_ORBS, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_FROST_ORBS, now));
            return true;
        }
        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(1.65);
        Snowball ball =
                player.launchProjectile(
                        Snowball.class,
                        velocity,
                        b ->
                                stampProjectileMetadata(
                                        b,
                                        "cryo_orb",
                                        RoundsCard.W_FROST_ORBS,
                                        player.getLocation(),
                                        1.0f));
        ctx.trackEntity(ball);
        consumeOne(player, hand, item);
        frostRefillAtMs.putIfAbsent(player.getUniqueId(), now + FROST_REFILL_MS);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.9f, 1.2f);
        state.setCooldown(RoundsCard.W_FROST_ORBS, now, 650L, 0.0, true);
        ctx.onActiveGadgetUsed(player, RoundsCard.W_FROST_ORBS, 650L);
        player.setCooldown(Material.SNOWBALL, (int) Math.ceil(650.0 / 50.0));
        return true;
    }

    private boolean activateSpiderCocoon(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_SPIDER_COCOON, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_SPIDER_COCOON, now));
            return true;
        }
        Vector velocity = player.getEyeLocation().getDirection().normalize().multiply(1.50);
        Snowball ball =
                player.launchProjectile(
                        Snowball.class,
                        velocity,
                        b ->
                                stampProjectileMetadata(
                                        b,
                                        "web_cocoon",
                                        RoundsCard.W_SPIDER_COCOON,
                                        player.getLocation(),
                                        1.0f));
        ctx.trackEntity(ball);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 0.9f, 1.3f);
        completeActiveUse(player, state, RoundsCard.W_SPIDER_COCOON, 6_500L, now, Material.COBWEB);
        return true;
    }

    private boolean activateGravityStaff(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_GRAVITY_STAFF, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_GRAVITY_STAFF, now));
            return true;
        }
        Location eye = player.getEyeLocation();
        RayTraceResult hit =
                player.getWorld()
                        .rayTraceBlocks(
                                eye, eye.getDirection(), 18.0, FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null || !hit.getHitBlock().isSolid()) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }
        BlockFace face = hit.getHitBlockFace() != null ? hit.getHitBlockFace() : BlockFace.UP;
        Location center =
                hit.getHitPosition()
                        .toLocation(player.getWorld())
                        .add(face.getDirection().multiply(0.45));
        if (!player.getWorld().getWorldBorder().isInside(center) || !ctx.arena().contains(center)) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }

        center.getWorld().playSound(center, Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.65f);
        int[] elapsed = {0};
        BukkitTask[] holder = {null};
        holder[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(player)
                                            || !player.getWorld().equals(center.getWorld())) {
                                        if (holder[0] != null) holder[0].cancel();
                                        return;
                                    }
                                    elapsed[0] += 4;
                                    double ringRadius =
                                            5.5 * Math.max(0.2, 1.0 - elapsed[0] / 50.0);
                                    for (int i = 0; i < 16; i++) {
                                        double angle = i * Math.PI / 8.0 + elapsed[0] * 0.2;
                                        center.getWorld()
                                                .spawnParticle(
                                                        Particle.PORTAL,
                                                        center.getX()
                                                                + Math.cos(angle) * ringRadius,
                                                        center.getY() + 0.4,
                                                        center.getZ()
                                                                + Math.sin(angle) * ringRadius,
                                                        1,
                                                        0,
                                                        0,
                                                        0,
                                                        0);
                                    }
                                    if (elapsed[0] < 40) {
                                        for (Player enemy : ctx.aliveFighters()) {
                                            if (enemy.equals(player)
                                                    || !enemy.getWorld().equals(center.getWorld())
                                                    || enemy.getLocation().distanceSquared(center)
                                                            > 5.5 * 5.5
                                                    || !exposed(center, enemy)) {
                                                continue;
                                            }
                                            enemy.setVelocity(
                                                    vortexPull(
                                                            enemy.getLocation().toVector(),
                                                            center.toVector()));
                                        }
                                        return;
                                    }
                                    if (holder[0] != null) holder[0].cancel();
                                    center.getWorld()
                                            .playSound(
                                                    center,
                                                    Sound.ENTITY_SHULKER_BULLET_HIT,
                                                    1.0f,
                                                    0.55f);
                                    center.getWorld()
                                            .spawnParticle(
                                                    Particle.EXPLOSION,
                                                    center,
                                                    2,
                                                    0.4,
                                                    0.4,
                                                    0.4,
                                                    0);
                                    for (Player enemy : ctx.aliveFighters()) {
                                        if (!ctx.isFighting(player)) break;
                                        if (enemy.equals(player)
                                                || !enemy.getWorld().equals(center.getWorld())
                                                || enemy.getLocation().distanceSquared(center)
                                                        > 5.5 * 5.5
                                                || !exposed(center, enemy)) {
                                            continue;
                                        }
                                        ctx.dealAbilityDamage(player, enemy, 5.5, "gravity", true);
                                        if (ctx.isFighting(enemy)) {
                                            Vector v = enemy.getVelocity();
                                            enemy.setVelocity(
                                                    new Vector(
                                                            v.getX() * 0.4, 0.65, v.getZ() * 0.4));
                                            ctx.tagKnockback(
                                                    enemy,
                                                    player,
                                                    Math.hypot(v.getX() * 0.4, v.getZ() * 0.4));
                                        }
                                    }
                                },
                                1L,
                                4L);
        ctx.trackTask(holder[0]);
        completeActiveUse(
                player, state, RoundsCard.W_GRAVITY_STAFF, 7_500L, now, Material.ENDER_EYE);
        return true;
    }

    private boolean activateChargeSpear(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (ctx.hasCard(player.getUniqueId(), RoundsCard.PHY_HEAVY_CURSE)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return true;
        }
        if (!state.isReady(RoundsCard.W_CHARGE_SPEAR, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_CHARGE_SPEAR, now));
            return true;
        }
        Vector dash = player.getEyeLocation().getDirection().normalize().multiply(1.15);
        dash.setY(Math.clamp(dash.getY(), 0.22, 0.45));
        player.setVelocity(dash);
        state.dashBuffUntilMs = now + 1_500L;
        player.getWorld()
                .playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_2, 1.0f, 1.15f);
        player.getWorld()
                .spawnParticle(
                        Particle.CLOUD,
                        player.getLocation().add(0, 0.8, 0),
                        10,
                        0.25,
                        0.25,
                        0.25,
                        0.06);
        ctx.onMobilityTrigger(player);
        completeActiveUse(
                player, state, RoundsCard.W_CHARGE_SPEAR, 4_500L, now, Material.GOLDEN_SWORD);
        return true;
    }

    private boolean activateFangStaff(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_FANG_STAFF, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_FANG_STAFF, now));
            return true;
        }
        Location origin = player.getLocation().clone();
        Vector dir = origin.getDirection().setY(0.0);
        if (dir.lengthSquared() < 1.0e-6) {
            dir = new Vector(0, 0, 1);
        } else {
            dir.normalize();
        }
        int baseY = origin.getBlockY();
        int epoch = this.roundEpoch;
        Set<UUID> hitTargets = new HashSet<>();

        origin.getWorld().playSound(origin, Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.0f, 1.0f);
        completeActiveUse(player, state, RoundsCard.W_FANG_STAFF, 5_000L, now, Material.BLAZE_ROD);

        for (int step = 0; step < 6; step++) {
            double dist = (step + 1) * 2.0;
            long delay = step * 2L;
            Vector stepDir = dir.clone();
            BukkitTask task =
                    Bukkit.getScheduler()
                            .runTaskLater(
                                    ctx.plugin(),
                                    () -> {
                                        if (epoch != this.roundEpoch
                                                || !ctx.isFighting(player)
                                                || !player.getWorld().equals(origin.getWorld())) {
                                            return;
                                        }
                                        Location probe = origin.clone().add(stepDir.multiply(dist));
                                        Location fangLoc = findFangGround(probe, baseY);
                                        if (fangLoc == null) return;

                                        EvokerFangs fangs =
                                                fangLoc.getWorld()
                                                        .spawn(
                                                                fangLoc,
                                                                EvokerFangs.class,
                                                                f -> f.setOwner(player));
                                        if (fangs.isValid()) {
                                            ctx.trackEntity(fangs);
                                        }
                                        fangLoc.getWorld()
                                                .playSound(
                                                        fangLoc,
                                                        Sound.ENTITY_EVOKER_FANGS_ATTACK,
                                                        0.9f,
                                                        1.0f);

                                        for (Player enemy : ctx.aliveFighters()) {
                                            if (enemy.equals(player)
                                                    || !enemy.getWorld().equals(fangLoc.getWorld())
                                                    || hitTargets.contains(enemy.getUniqueId())
                                                    || enemy.getLocation().distanceSquared(fangLoc)
                                                            > 1.6 * 1.6) {
                                                continue;
                                            }
                                            hitTargets.add(enemy.getUniqueId());
                                            ctx.dealAbilityDamage(
                                                    player, enemy, 5.5, "magic", false);
                                            if (ctx.isFighting(enemy)) {
                                                Vector v = enemy.getVelocity();
                                                enemy.setVelocity(
                                                        new Vector(v.getX(), 0.50, v.getZ()));
                                                ctx.tagKnockback(
                                                        enemy,
                                                        player,
                                                        Math.hypot(v.getX(), v.getZ()));
                                            }
                                        }
                                    },
                                    delay);
            ctx.trackTask(task);
        }
        return true;
    }

    private boolean activateBloodAxe(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_BLOOD_AXE, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_BLOOD_AXE, now));
            return true;
        }
        bloodAxeBuffUntilMs.put(player.getUniqueId(), now + 4_000L);
        state.bloodAxeHealsRemaining = 3;
        player.getWorld()
                .playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 1.2f);
        player.getWorld()
                .spawnParticle(
                        Particle.DAMAGE_INDICATOR,
                        player.getLocation().add(0, 1.0, 0),
                        8,
                        0.3,
                        0.4,
                        0.3,
                        0.05);
        completeActiveUse(
                player, state, RoundsCard.W_BLOOD_AXE, 9_000L, now, RoundsCard.W_BLOOD_AXE.icon);
        ctx.sendProcToast(
                player,
                I18n.tr("rounds.proc.generic", RoundsCard.W_BLOOD_AXE.title())
                        .color(NamedTextColor.RED));
        return true;
    }

    private boolean activateChaosDie(
            Player player,
            RoundsFighterState state,
            EquipmentSlot hand,
            ItemStack item,
            long now,
            PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_CHAOS_DIE, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_CHAOS_DIE, now));
            return true;
        }

        int roll = Math.floorMod(state.nextChaosRoll, 5);
        switch (roll) {
            case 0 -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 2));
                player.getWorld()
                        .playSound(
                                player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.4f);
            }
            case 1 -> {
                ctx.grantAbsorption(player, 6.0, 120);
                player.getWorld()
                        .playSound(
                                player.getLocation(),
                                Sound.BLOCK_ENCHANTMENT_TABLE_USE,
                                1.0f,
                                1.2f);
            }
            case 2 -> {
                Location origin = player.getLocation();
                origin.getWorld().playSound(origin, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.3f);
                origin.getWorld()
                        .spawnParticle(
                                Particle.FLAME,
                                origin.clone().add(0, 1, 0),
                                22,
                                1.4,
                                0.4,
                                1.4,
                                0.05);
                for (Player enemy : ctx.aliveFighters()) {
                    if (enemy.equals(player)
                            || !enemy.getWorld().equals(origin.getWorld())
                            || enemy.getLocation().distanceSquared(origin) > 5.5 * 5.5
                            || !exposed(origin.clone().add(0, 0.8, 0), enemy)) {
                        continue;
                    }
                    ctx.dealAbilityDamage(player, enemy, 5.0, "chaos", false);
                    if (ctx.isFighting(enemy)) {
                        Vector push = horizontalPush(origin, enemy.getLocation(), 1.15, 0.45);
                        enemy.setVelocity(push);
                        ctx.tagKnockback(enemy, player, Math.hypot(push.getX(), push.getZ()));
                    }
                }
            }
            case 3 -> {
                fireHomingSparks(player);
            }
            default -> {
                Location from = player.getLocation().clone();
                Location blinkDest = forwardBlinkTarget(player, 9.0);
                from.getWorld()
                        .spawnParticle(
                                Particle.PORTAL, from.clone().add(0, 1, 0), 16, 0.3, 0.5, 0.3, 0.1);
                ctx.safeTeleport(player, blinkDest);
                ctx.maskEquipment(player, 40);
                ctx.onMobilityTrigger(player, from, player.getLocation());
                player.getWorld()
                        .playSound(
                                player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.3f);
            }
        }

        state.nextChaosRoll = ctx.random().nextInt(5);
        if (item != null) {
            item.editMeta(
                    meta ->
                            meta.displayName(
                                    I18n.tr(
                                                    "rounds.item.chaos_die",
                                                    I18n.tr(
                                                            "rounds.chaos.roll."
                                                                    + state.nextChaosRoll))
                                            .color(RoundsCard.W_CHAOS_DIE.rarity.color)));
            ItemStack updated = I18n.item(item, player);
            if (hand == EquipmentSlot.OFF_HAND) {
                player.getInventory().setItemInOffHand(updated);
            } else {
                player.getInventory().setItemInMainHand(updated);
            }
        }

        completeActiveUse(
                player, state, RoundsCard.W_CHAOS_DIE, 5_500L, now, Material.AMETHYST_SHARD);
        ctx.sendProcToast(
                player,
                I18n.tr("rounds.proc.chaos", I18n.tr("rounds.chaos.roll." + roll))
                        .color(NamedTextColor.LIGHT_PURPLE));
        return true;
    }

    private boolean activateLightningRod(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_LIGHTNING_ROD, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_LIGHTNING_ROD, now));
            return true;
        }
        Location eye = player.getEyeLocation();
        RayTraceResult hit =
                player.getWorld()
                        .rayTraceBlocks(
                                eye, eye.getDirection(), 22.0, FluidCollisionMode.NEVER, true);
        if (hit == null || hit.getHitBlock() == null) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }
        Location strike = hit.getHitBlock().getLocation().add(0.5, 1.05, 0.5);
        if (!player.getWorld().getWorldBorder().isInside(strike) || !ctx.arena().contains(strike)) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }

        strike.getWorld().playSound(strike, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.7f, 1.8f);
        Particle.DustOptions gold = new Particle.DustOptions(Color.fromRGB(0xFFD700), 1.3f);
        int[] ticks = {0};
        BukkitTask[] holder = {null};
        holder[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(player)
                                            || !player.getWorld().equals(strike.getWorld())) {
                                        if (holder[0] != null) holder[0].cancel();
                                        return;
                                    }
                                    if (ticks[0] < 10) {
                                        for (int i = 0; i < 18; i++) {
                                            double angle = i * Math.PI / 9.0;
                                            strike.getWorld()
                                                    .spawnParticle(
                                                            Particle.DUST,
                                                            strike.getX() + Math.cos(angle) * 3.0,
                                                            strike.getY() + 0.15,
                                                            strike.getZ() + Math.sin(angle) * 3.0,
                                                            1,
                                                            0,
                                                            0,
                                                            0,
                                                            0,
                                                            gold);
                                        }
                                        ticks[0] += 2;
                                        return;
                                    }
                                    if (holder[0] != null) holder[0].cancel();
                                    strike.getWorld().strikeLightningEffect(strike);
                                    for (Player enemy : ctx.aliveFighters()) {
                                        if (enemy.equals(player)
                                                || !enemy.getWorld().equals(strike.getWorld())
                                                || enemy.getLocation().distanceSquared(strike)
                                                        > 3.0 * 3.0
                                                || !exposed(strike, enemy)) {
                                            continue;
                                        }
                                        ctx.dealAbilityDamage(
                                                player, enemy, 6.5, "lightning", false);
                                        if (ctx.isFighting(enemy)) {
                                            enemy.addPotionEffect(
                                                    new PotionEffect(
                                                            PotionEffectType.GLOWING, 80, 0));
                                            Vector push =
                                                    horizontalPush(
                                                            strike,
                                                            enemy.getLocation(),
                                                            0.70,
                                                            0.35);
                                            enemy.setVelocity(push);
                                            ctx.tagKnockback(
                                                    enemy,
                                                    player,
                                                    Math.hypot(push.getX(), push.getZ()));
                                        }
                                    }
                                },
                                0L,
                                2L);
        ctx.trackTask(holder[0]);
        completeActiveUse(
                player, state, RoundsCard.W_LIGHTNING_ROD, 6_500L, now, Material.LIGHTNING_ROD);
        return true;
    }

    private boolean activateBlinkDagger(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.W_BLINK_DAGGER, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.W_BLINK_DAGGER, now));
            return true;
        }
        Location from = player.getLocation().clone();
        Location dest = forwardBlinkTarget(player, 6.5);
        from.getWorld()
                .spawnParticle(
                        Particle.LARGE_SMOKE,
                        from.clone().add(0, 0.2, 0),
                        10,
                        0.25,
                        0.2,
                        0.25,
                        0.02);
        ctx.safeTeleport(player, dest);
        ctx.maskEquipment(player, 24);
        ctx.onMobilityTrigger(player, from, player.getLocation());
        player.getWorld()
                .spawnParticle(
                        Particle.LARGE_SMOKE,
                        player.getLocation().add(0, 0.2, 0),
                        10,
                        0.25,
                        0.2,
                        0.25,
                        0.02);
        player.getWorld()
                .playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.5f);
        completeActiveUse(
                player,
                state,
                RoundsCard.W_BLINK_DAGGER,
                5_500L,
                now,
                RoundsCard.W_BLINK_DAGGER.icon);
        ctx.sendProcToast(
                player,
                I18n.tr("rounds.proc.generic", RoundsCard.W_BLINK_DAGGER.title())
                        .color(NamedTextColor.AQUA));
        return true;
    }

    private boolean activateQuantumSwap(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.PHY_QUANTUM_SWAP, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.PHY_QUANTUM_SWAP, now));
            return true;
        }
        Player target = selectAimedTarget(player, 22.0);
        if (target == null) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }
        if (!isGroundedInBorder(player) || !isGroundedInBorder(target)) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.swap_unsafe").color(NamedTextColor.YELLOW));
            return true;
        }

        ctx.sendActionBar(
                player, I18n.tr("rounds.proc.swap_telegraph").color(NamedTextColor.LIGHT_PURPLE));
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.6f);

        int[] ticks = {0};
        BukkitTask[] holder = {null};
        holder[0] =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                ctx.plugin(),
                                () -> {
                                    if (!ctx.isFighting(player) || !ctx.isFighting(target)) {
                                        if (holder[0] != null) holder[0].cancel();
                                        return;
                                    }
                                    if (ticks[0] < 8) {
                                        spawnBeam(
                                                player.getEyeLocation(),
                                                target.getEyeLocation(),
                                                Particle.WITCH);
                                        ticks[0] += 2;
                                        return;
                                    }
                                    if (holder[0] != null) holder[0].cancel();
                                    if (!isGroundedInBorder(player)
                                            || !isGroundedInBorder(target)) {
                                        state.perkIcdUntil.remove(RoundsCard.PHY_QUANTUM_SWAP);
                                        player.setCooldown(Material.CHORUS_FRUIT, 0);
                                        ctx.sendActionBar(
                                                player,
                                                I18n.tr("rounds.proc.swap_unsafe")
                                                        .color(NamedTextColor.YELLOW));
                                        return;
                                    }
                                    Location casterOld = player.getLocation().clone();
                                    Location targetOld = target.getLocation().clone();
                                    ctx.safeTeleport(player, targetOld);
                                    ctx.safeTeleport(target, casterOld);
                                    casterOld
                                            .getWorld()
                                            .playSound(
                                                    casterOld,
                                                    Sound.ENTITY_ENDERMAN_TELEPORT,
                                                    1.0f,
                                                    1.2f);
                                    targetOld
                                            .getWorld()
                                            .playSound(
                                                    targetOld,
                                                    Sound.ENTITY_ENDERMAN_TELEPORT,
                                                    1.0f,
                                                    1.2f);
                                    target.playSound(
                                            target.getLocation(),
                                            Sound.BLOCK_NOTE_BLOCK_PLING,
                                            0.9f,
                                            1.5f);
                                    ctx.sendProcToast(
                                            player,
                                            I18n.tr(
                                                            "rounds.proc.generic",
                                                            RoundsCard.PHY_QUANTUM_SWAP.title())
                                                    .color(NamedTextColor.LIGHT_PURPLE));
                                    ctx.sendProcToast(
                                            target,
                                            I18n.tr(
                                                            "rounds.proc.generic",
                                                            RoundsCard.PHY_QUANTUM_SWAP.title())
                                                    .color(NamedTextColor.LIGHT_PURPLE));
                                    TNTPrimed mini =
                                            casterOld
                                                    .getWorld()
                                                    .spawn(
                                                            casterOld.clone().add(0, 0.25, 0),
                                                            TNTPrimed.class,
                                                            tnt -> {
                                                                tnt.setSource(player);
                                                                tnt.setFuseTicks(22);
                                                                tnt.setYield(1.5f);
                                                                tnt.setIsIncendiary(false);
                                                                tnt.setPersistent(false);
                                                                tnt.getPersistentDataContainer()
                                                                        .set(
                                                                                TNT_KEY,
                                                                                PersistentDataType
                                                                                        .STRING,
                                                                                "swap");
                                                                tnt.getPersistentDataContainer()
                                                                        .set(
                                                                                TNT_OWNER_KEY,
                                                                                PersistentDataType
                                                                                        .STRING,
                                                                                player.getUniqueId()
                                                                                        .toString());
                                                            });
                                    if (mini.isValid()) {
                                        ctx.trackEntity(mini);
                                    }
                                },
                                0L,
                                2L);
        ctx.trackTask(holder[0]);

        state.setCooldown(
                RoundsCard.PHY_QUANTUM_SWAP,
                now,
                8_000L,
                ctx.playerCdr(player.getUniqueId()),
                true);
        ctx.onActiveGadgetUsed(player, RoundsCard.PHY_QUANTUM_SWAP, 8_000L);
        long rem = state.remainingMs(RoundsCard.PHY_QUANTUM_SWAP, now);
        if (rem > 0L) {
            player.setCooldown(Material.CHORUS_FRUIT, (int) Math.ceil(rem / 50.0));
        }
        return true;
    }

    private boolean activateTimeAnchor(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.META_TIME_ANCHOR, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.META_TIME_ANCHOR, now));
            return true;
        }
        RoundsFighterState.HistoryPoint snapshot = state.historyAtOrBefore(now - 3_500L);
        if (snapshot == null
                || snapshot.location() == null
                || !ctx.arena().contains(snapshot.location())
                || !player.getWorld().getWorldBorder().isInside(snapshot.location())) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_target").color(NamedTextColor.YELLOW));
            return true;
        }

        double lost = Math.min(7.0, state.healthLostInLast(now, 3_500L, player.getHealth()));
        Location from = player.getLocation().clone();
        from.getWorld()
                .spawnParticle(
                        Particle.PORTAL, from.clone().add(0, 1, 0), 18, 0.35, 0.5, 0.35, 0.1);
        ctx.safeTeleport(player, snapshot.location());
        RoundsElementalStance.detachStickyBombToLocation(ctx, player, from);
        player.setFireTicks(0);
        if (lost > 0.0) {
            ctx.grantHeal(player, lost);
        }
        player.getWorld()
                .spawnParticle(
                        Particle.END_ROD,
                        player.getLocation().add(0, 1, 0),
                        16,
                        0.3,
                        0.5,
                        0.3,
                        0.05);
        player.getWorld()
                .playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.4f);

        state.setCooldown(
                RoundsCard.META_TIME_ANCHOR,
                now,
                13_000L,
                ctx.playerCdr(player.getUniqueId()),
                true);
        ctx.onActiveGadgetUsed(player, RoundsCard.META_TIME_ANCHOR, 13_000L);
        long rem = state.remainingMs(RoundsCard.META_TIME_ANCHOR, now);
        if (rem > 0L) {
            player.setCooldown(Material.RECOVERY_COMPASS, (int) Math.ceil(rem / 50.0));
        }
        ctx.sendProcToast(player, I18n.tr("rounds.proc.time_anchor").color(NamedTextColor.AQUA));
        return true;
    }

    private boolean activateBouncePad(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (ctx.hasCard(player.getUniqueId(), RoundsCard.PHY_HEAVY_CURSE)) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return true;
        }
        if (!state.isReady(RoundsCard.PHY_BOUNCE_PAD, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.PHY_BOUNCE_PAD, now));
            return true;
        }

        Vector vel = player.getVelocity();
        player.setVelocity(new Vector(vel.getX(), 1.05, vel.getZ()));
        Block beneath = player.getLocation().subtract(0, 0.2, 0).getBlock();
        if (beneath.getType() != Material.BARRIER && ctx.arena().contains(beneath.getLocation())) {
            ctx.arena()
                    .addTempBlock(
                            player.getUniqueId(), beneath, Material.SLIME_BLOCK, now + 5_000L, 2);
        }
        ctx.grantAbsorption(player, 2.5, 80);
        player.getWorld()
                .playSound(player.getLocation(), Sound.BLOCK_SLIME_BLOCK_PLACE, 1.0f, 1.2f);
        ctx.onMobilityTrigger(player);
        completeActiveUse(
                player, state, RoundsCard.PHY_BOUNCE_PAD, 4_000L, now, Material.HONEY_BLOCK);
        return true;
    }

    private boolean activateBloodOffering(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (!state.isReady(RoundsCard.PERK_BLOOD_OFFERING, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.PERK_BLOOD_OFFERING, now));
            return true;
        }
        if (player.getHealth() <= 2.5) {
            ctx.sendActionBar(player, I18n.tr("rounds.proc.low_hp").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return true;
        }
        Map<RoundsCard, Long> before = new HashMap<>();
        for (var entry : state.perkIcdUntil.entrySet()) {
            if (entry.getValue() > now) {
                before.put(entry.getKey(), entry.getValue());
            }
        }
        state.reduceNonProtectedCooldowns(6_000L);
        List<RoundsCard> reducedCards = new ArrayList<>();
        for (var entry : before.entrySet()) {
            RoundsCard card = entry.getKey();
            long after = state.perkIcdUntil.getOrDefault(card, 0L);
            if (after < entry.getValue()) {
                reducedCards.add(card);
            }
        }
        if (reducedCards.isEmpty()) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_cd_to_cut").color(NamedTextColor.YELLOW));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            return true;
        }

        player.setHealth(Math.max(1.0, player.getHealth() - 2.5));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1));
        for (RoundsCard reduced : reducedCards) {
            Material reducedMat = cooldownMaterialOf(reduced);
            if (reducedMat != null) {
                long remReduced = state.remainingMs(reduced, now);
                player.setCooldown(
                        reducedMat, remReduced > 0L ? (int) Math.ceil(remReduced / 50.0) : 0);
            }
        }

        state.setCooldown(
                RoundsCard.PERK_BLOOD_OFFERING,
                now,
                8_000L,
                ctx.playerCdr(player.getUniqueId()),
                true);
        ctx.onActiveGadgetUsed(player, RoundsCard.PERK_BLOOD_OFFERING, 8_000L);
        long rem = state.remainingMs(RoundsCard.PERK_BLOOD_OFFERING, now);
        if (rem > 0L) {
            player.setCooldown(Material.CRIMSON_FUNGUS, (int) Math.ceil(rem / 50.0));
        }

        player.getWorld()
                .playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 1.4f);
        player.getWorld()
                .spawnParticle(
                        Particle.CRIMSON_SPORE,
                        player.getLocation().add(0, 1.0, 0),
                        16,
                        0.3,
                        0.4,
                        0.3,
                        0.05);
        ctx.onConditionalProc(player, RoundsCard.PERK_BLOOD_OFFERING);
        ctx.sendProcToast(player, I18n.tr("rounds.proc.blood_offering").color(NamedTextColor.RED));
        return true;
    }

    private boolean armEnderShot(Player player, RoundsFighterState state, long now) {
        if (state == null) return false;
        if (state.enderShotInFlight || !state.isReady(RoundsCard.PERK_ENDER_SHOT, now)) {
            long rem = state.remainingMs(RoundsCard.PERK_ENDER_SHOT, now);
            if (rem > 0L) {
                sendCooldown(player, rem);
            }
            return true;
        }
        state.enderShotArmedUntilMs = now + 4_000L;
        player.getWorld()
                .playSound(player.getLocation(), Sound.ENTITY_ENDER_EYE_LAUNCH, 0.8f, 1.4f);
        player.getWorld()
                .spawnParticle(
                        Particle.PORTAL,
                        player.getLocation().add(0, 1.0, 0),
                        14,
                        0.3,
                        0.4,
                        0.3,
                        0.05);
        ctx.sendProcToast(
                player, I18n.tr("rounds.proc.ender_armed").color(NamedTextColor.LIGHT_PURPLE));
        return true;
    }

    private void tryArmEnderShotOnLaunch(
            Player player, RoundsFighterState state, Projectile proj, RoundsCard weapon, long now) {
        if (state == null || weapon == null || !weapon.supportsEnderShot()) return;
        UUID id = player.getUniqueId();
        if (!ctx.hasCard(id, RoundsCard.PERK_ENDER_SHOT)
                || ctx.hasCard(id, RoundsCard.PHY_HEAVY_CURSE)) {
            return;
        }
        if (now <= state.enderShotArmedUntilMs && !state.enderShotInFlight) {
            state.enderShotArmedUntilMs = 0L;
            state.enderShotInFlight = true;
            proj.getPersistentDataContainer()
                    .set(PROJ_ENDER_KEY, PersistentDataType.BYTE, (byte) 1);
            activeEnderProjByPlayer.put(id, proj.getUniqueId());
            state.setCooldown(RoundsCard.PERK_ENDER_SHOT, now, 6_000L, ctx.playerCdr(id), false);
            player.getWorld()
                    .playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1.6f);
        }
    }

    /**
     * Resolves {@code PERK_ENDER_SHOT} landing after a primary projectile terminates (never during
     * ricochet). Package-private so {@code RoundsSession} can invoke cleanly when needed.
     */
    void handleEnderShotLanding(Player shooter, Projectile proj, ProjectileHitEvent event) {
        if (shooter == null || proj == null || !isEnderShotProjectile(proj)) return;
        proj.getPersistentDataContainer().remove(PROJ_ENDER_KEY);
        UUID shooterId = shooter.getUniqueId();
        activeEnderProjByPlayer.remove(shooterId);
        RoundsFighterState state = ctx.state(shooterId);
        if (state != null) {
            state.enderShotInFlight = false;
        }
        if (!ctx.isFighting(shooter) || ctx.hasCard(shooterId, RoundsCard.PHY_HEAVY_CURSE)) {
            return;
        }

        Location safeSpot = findEnderShotLanding(shooter, proj, event);
        if (safeSpot == null) {
            if (state != null) {
                state.perkIcdUntil.remove(RoundsCard.PERK_ENDER_SHOT);
            }
            ctx.sendActionBar(
                    shooter, I18n.tr("rounds.proc.ender_unsafe").color(NamedTextColor.YELLOW));
            return;
        }

        safeSpot.setYaw(shooter.getLocation().getYaw());
        safeSpot.setPitch(shooter.getLocation().getPitch());

        Particle.DustOptions markerDust = new Particle.DustOptions(Color.fromRGB(0xB84DFF), 1.3f);
        spawnEnderMarker(safeSpot, markerDust);

        int epoch = this.roundEpoch;
        BukkitTask markerTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                ctx.plugin(),
                                () -> {
                                    if (epoch == this.roundEpoch && ctx.isFighting(shooter)) {
                                        spawnEnderMarker(safeSpot, markerDust);
                                    }
                                },
                                3L);
        ctx.trackTask(markerTask);

        BukkitTask teleportTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                ctx.plugin(),
                                () -> {
                                    if (epoch != this.roundEpoch
                                            || !ctx.isFighting(shooter)
                                            || ctx.hasCard(shooterId, RoundsCard.PHY_HEAVY_CURSE)) {
                                        return;
                                    }
                                    shooter.getWorld()
                                            .spawnParticle(
                                                    Particle.PORTAL,
                                                    shooter.getLocation().add(0, 1.0, 0),
                                                    16,
                                                    0.3,
                                                    0.5,
                                                    0.3,
                                                    0.1);
                                    ctx.safeTeleport(shooter, safeSpot);
                                    RoundsFighterState st = ctx.state(shooterId);
                                    if (st != null) {
                                        st.enderTeleBuffUntilMs = ctx.nowMs() + 3_000L;
                                    }
                                    ctx.onMobilityTrigger(shooter);
                                    ctx.onConditionalProc(shooter, RoundsCard.PERK_ENDER_SHOT);
                                    safeSpot.getWorld()
                                            .spawnParticle(
                                                    Particle.REVERSE_PORTAL,
                                                    safeSpot.clone().add(0, 1.0, 0),
                                                    20,
                                                    0.3,
                                                    0.5,
                                                    0.3,
                                                    0.08);
                                    safeSpot.getWorld()
                                            .playSound(
                                                    safeSpot,
                                                    Sound.ENTITY_ENDERMAN_TELEPORT,
                                                    1.0f,
                                                    1.2f);
                                },
                                6L);
        ctx.trackTask(teleportTask);
    }

    private boolean activateWoolReturn(
            Player player, RoundsFighterState state, long now, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (state == null) return true;
        if (!state.isReady(RoundsCard.PERK_WOOL_RETURN, now)) {
            sendCooldown(player, state.remainingMs(RoundsCard.PERK_WOOL_RETURN, now));
            return true;
        }
        Location woolLoc = state.lastPlacedWool;
        if (woolLoc == null
                || now - state.lastPlacedWoolAtMs > 8_000L
                || !player.getWorld().equals(woolLoc.getWorld())
                || player.getLocation().distanceSquared(woolLoc) > 16.0 * 16.0) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_escape_wool").color(NamedTextColor.YELLOW));
            return true;
        }

        Block woolBlock = woolLoc.getBlock();
        if (!woolBlock.getType().name().endsWith("_WOOL")) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_escape_wool").color(NamedTextColor.YELLOW));
            return true;
        }

        Block above1 = woolBlock.getRelative(0, 1, 0);
        Block above2 = woolBlock.getRelative(0, 2, 0);
        Location dest = woolBlock.getLocation().add(0.5, 0.1, 0.5);
        dest.setYaw(player.getLocation().getYaw());
        dest.setPitch(player.getLocation().getPitch());
        if (!above1.isPassable()
                || above1.isLiquid()
                || !above2.isPassable()
                || above2.isLiquid()
                || !ctx.arena().contains(dest)
                || !player.getWorld().getWorldBorder().isInside(dest)) {
            ctx.sendActionBar(
                    player, I18n.tr("rounds.proc.no_escape_wool").color(NamedTextColor.YELLOW));
            return true;
        }

        ctx.consumeLastPlacedWool(player);
        player.getWorld()
                .spawnParticle(
                        Particle.CLOUD,
                        player.getLocation().add(0, 0.5, 0),
                        10,
                        0.25,
                        0.3,
                        0.25,
                        0.04);
        ctx.safeTeleport(player, dest);
        ctx.grantAbsorption(player, 3.0, 80);
        ctx.onMobilityTrigger(player);
        ctx.onConditionalProc(player, RoundsCard.PERK_WOOL_RETURN);
        completeActiveUse(player, state, RoundsCard.PERK_WOOL_RETURN, 6_500L, now, Material.SHEARS);
        player.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.35f);
        ctx.sendProcToast(player, I18n.tr("rounds.proc.wool_return").color(NamedTextColor.AQUA));
        return true;
    }

    private void completeActiveUse(
            Player player,
            RoundsFighterState state,
            RoundsCard card,
            long baseCdMs,
            long nowMs,
            Material cooldownMaterial) {
        state.setCooldown(card, nowMs, baseCdMs, ctx.playerCdr(player.getUniqueId()), false);
        ctx.onActiveGadgetUsed(player, card, baseCdMs);
        if (cooldownMaterial != null) {
            long rem = state.remainingMs(card, nowMs);
            if (rem > 0L) {
                player.setCooldown(cooldownMaterial, (int) Math.ceil(rem / 50.0));
            }
        }
    }

    private void handleCryoOrbHit(Player shooter, Projectile proj, ProjectileHitEvent event) {
        if (event.getHitEntity() instanceof Player victim
                && !victim.equals(shooter)
                && ctx.isFighting(victim)) {
            boolean primary = isPrimaryProjectile(proj);
            double damage = primary ? 4.0 : 4.0 * 0.65;
            if (primary) {
                UUID shooterId = shooter.getUniqueId();
                RoundsFighterState shooterState = ctx.state(shooterId);
                RoundsFighterState victimState = ctx.state(victim.getUniqueId());
                long now = ctx.nowMs();
                if (shooterState != null
                        && ctx.hasCard(shooterId, RoundsCard.EL_CATALYST)
                        && shooterState.isReady(RoundsCard.EL_CATALYST, now)
                        && (victimState == null || victimState.canControl(now))
                        && !victim.hasPotionEffect(PotionEffectType.SLOWNESS)
                        && RoundsElementalStance.hasNonSlowHostileStatus(ctx, victim, now)) {
                    damage += 2.5;
                    shooterState.setCooldown(
                            RoundsCard.EL_CATALYST, now, 4_000L, ctx.playerCdr(shooterId), false);
                    victim.getWorld()
                            .spawnParticle(
                                    Particle.END_ROD,
                                    victim.getLocation().add(0, 1.0, 0),
                                    12,
                                    0.3,
                                    0.4,
                                    0.3,
                                    0.06);
                    victim.getWorld()
                            .playSound(
                                    victim.getLocation(),
                                    Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                                    0.9f,
                                    1.5f);
                    ctx.sendProcToast(
                            shooter,
                            I18n.tr("rounds.proc.catalyst").color(NamedTextColor.LIGHT_PURPLE));
                    ctx.onConditionalProc(shooter, RoundsCard.EL_CATALYST);
                }
            }
            double dealt = ctx.dealAbilityDamage(shooter, victim, damage, "frost", false);
            if (primary && ctx.isFighting(victim)) {
                ctx.applyControl(victim, new PotionEffect(PotionEffectType.SLOWNESS, 30, 1));
                victim.getWorld()
                        .spawnParticle(
                                Particle.SNOWFLAKE,
                                victim.getLocation().add(0, 1, 0),
                                12,
                                0.3,
                                0.4,
                                0.3,
                                0.02);
                victim.getWorld()
                        .playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.8f, 1.6f);
            }
            if (primary && ctx.isFighting(shooter) && ctx.isFighting(victim)) {
                ctx.onCryoOrbHit(shooter, victim, dealt);
            }
        }
    }

    private void handleWebCocoonHit(Player shooter, Projectile proj, ProjectileHitEvent event) {
        Location impact =
                event.getHitEntity() != null
                        ? event.getHitEntity().getLocation()
                        : (event.getHitBlock() != null
                                ? event.getHitBlock()
                                        .getRelative(
                                                event.getHitBlockFace() != null
                                                        ? event.getHitBlockFace()
                                                        : BlockFace.UP)
                                        .getLocation()
                                        .add(0.5, 0.0, 0.5)
                                : proj.getLocation());

        long expiresAt = ctx.nowMs() + 2_500L;
        Block center = impact.getBlock();
        int websPlaced = 0;
        if (ctx.arena().canPlace(center) && center.getType().isAir()) {
            ctx.arena().addTempBlock(shooter.getUniqueId(), center, Material.COBWEB, expiresAt, 6);
            websPlaced++;
        }
        if (websPlaced < 2) {
            BlockFace[] neighbors = {
                BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP
            };
            for (BlockFace face : neighbors) {
                Block neighbor = center.getRelative(face);
                if (ctx.arena().canPlace(neighbor) && neighbor.getType().isAir()) {
                    ctx.arena()
                            .addTempBlock(
                                    shooter.getUniqueId(), neighbor, Material.COBWEB, expiresAt, 6);
                    websPlaced++;
                    if (websPlaced >= 2) break;
                }
            }
        }
        impact.getWorld().spawnParticle(Particle.CLOUD, impact, 14, 0.7, 0.3, 0.7, 0.02);
        impact.getWorld().playSound(impact, Sound.BLOCK_COBWEB_PLACE, 1.0f, 0.9f);

        Player target = null;
        if (event.getHitEntity() instanceof Player direct
                && !direct.equals(shooter)
                && ctx.isFighting(direct)) {
            target = direct;
        } else {
            double bestSq = 2.0 * 2.0;
            for (Player enemy : ctx.aliveFighters()) {
                if (enemy.equals(shooter) || !enemy.getWorld().equals(impact.getWorld())) {
                    continue;
                }
                double distSq = enemy.getLocation().distanceSquared(impact);
                if (distSq <= bestSq) {
                    bestSq = distSq;
                    target = enemy;
                }
            }
        }
        if (target != null) {
            ctx.dealAbilityDamage(shooter, target, 3.0, "magic", true);
        }
    }

    private void handleVoidPearlHit(Player shooter, Projectile proj, ProjectileHitEvent event) {
        event.setCancelled(true);
        proj.remove();
        Location dest = proj.getLocation().clone();
        dest.setYaw(shooter.getLocation().getYaw());
        dest.setPitch(shooter.getLocation().getPitch());
        ctx.safeTeleport(shooter, dest);
        shooter.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1));
        RoundsFighterState state = ctx.state(shooter.getUniqueId());
        if (state != null) {
            state.voidPearlBuffUntilMs = ctx.nowMs() + 3_000L;
        }
        ctx.onMobilityTrigger(shooter);
        dest.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.1f);
        dest.getWorld()
                .spawnParticle(
                        Particle.PORTAL, dest.clone().add(0, 1, 0), 20, 0.35, 0.5, 0.35, 0.1);
    }

    private void handleShotgunPelletHit(Player shooter, Projectile proj, ProjectileHitEvent event) {
        if (event.getHitEntity() instanceof Player victim) {
            event.setCancelled(true);
            proj.remove();
            if (!victim.equals(shooter) && ctx.isFighting(victim)) {
                ctx.dealAbilityDamage(shooter, victim, 3.5, "projectile", false);
            }
        } else if (event.getHitEntity() != null) {
            event.setCancelled(true);
            proj.remove();
        }
    }

    private void launchShotgunFan(
            Player player, RoundsFighterState state, Projectile primary, float force, long now) {
        Vector baseDir =
                primary.getVelocity().lengthSquared() > 1.0e-6
                        ? primary.getVelocity().clone().normalize()
                        : player.getEyeLocation().getDirection().normalize();
        primary.setVelocity(baseDir.clone().multiply(2.2));
        if (primary instanceof AbstractArrow primaryArrow) {
            primaryArrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            primaryArrow.setCritical(false);
        }
        Location origin = player.getLocation();
        stampProjectileMetadata(
                primary, "shotgun_arrow", RoundsCard.W_SHOTGUN_CROSSBOW, origin, force);
        if (isPrimaryProjectile(primary)) {
            tryArmEnderShotOnLaunch(player, state, primary, RoundsCard.W_SHOTGUN_CROSSBOW, now);
        }

        double[] yawOffsets = {-11.0, -5.0, 5.0, 11.0};
        for (double yawDeg : yawOffsets) {
            double pitchDeg = ctx.random().nextDouble() * 4.0 - 2.0;
            Vector pelletVel = spreadVelocity(baseDir, yawDeg, pitchDeg, 2.2);
            Arrow pellet =
                    player.getWorld()
                            .spawn(
                                    primary.getLocation(),
                                    Arrow.class,
                                    arrow -> {
                                        arrow.setShooter(player);
                                        arrow.setVelocity(pelletVel);
                                        arrow.setPickupStatus(
                                                AbstractArrow.PickupStatus.DISALLOWED);
                                        arrow.setCritical(false);
                                        arrow.getPersistentDataContainer()
                                                .set(
                                                        RoundsAirbornePhysics.KEY_DERIVED_PROJ,
                                                        PersistentDataType.BYTE,
                                                        (byte) 1);
                                        stampProjectileMetadata(
                                                arrow,
                                                "shotgun_pellet",
                                                RoundsCard.W_SHOTGUN_CROSSBOW,
                                                origin,
                                                force);
                                    });
            if (pellet.isValid()) {
                ctx.trackEntity(pellet);
            }
        }
    }

    private void fireHomingSparks(Player caster) {
        for (int i = 0; i < 3; i++) {
            long delay = i * 4L;
            BukkitTask task =
                    Bukkit.getScheduler()
                            .runTaskLater(
                                    ctx.plugin(),
                                    () -> {
                                        if (!ctx.isFighting(caster)) return;
                                        Player target = nearestVisibleEnemy(caster, 16.0);
                                        if (target == null) {
                                            Location ahead =
                                                    caster.getEyeLocation()
                                                            .add(
                                                                    caster.getEyeLocation()
                                                                            .getDirection()
                                                                            .multiply(4.0));
                                            spawnBeam(
                                                    caster.getEyeLocation(),
                                                    ahead,
                                                    Particle.ELECTRIC_SPARK);
                                            caster.getWorld()
                                                    .playSound(
                                                            caster.getLocation(),
                                                            Sound.ENTITY_FIREWORK_ROCKET_TWINKLE,
                                                            0.8f,
                                                            1.4f);
                                            return;
                                        }
                                        spawnBeam(
                                                caster.getEyeLocation(),
                                                target.getEyeLocation(),
                                                Particle.ELECTRIC_SPARK);
                                        caster.getWorld()
                                                .playSound(
                                                        target.getLocation(),
                                                        Sound.ENTITY_FIREWORK_ROCKET_BLAST,
                                                        0.8f,
                                                        1.6f);
                                        ctx.dealAbilityDamage(
                                                caster, target, 2.5, "lightning", false);
                                    },
                                    delay);
            ctx.trackTask(task);
        }
    }

    private void tickRefill(
            Player player,
            Map<UUID, Long> timers,
            long nowMs,
            long intervalMs,
            int cap,
            Material material,
            java.util.function.Supplier<ItemStack> itemFactory) {
        UUID id = player.getUniqueId();
        int owned = countMaterial(player, material);
        if (owned >= cap) {
            timers.remove(id);
            return;
        }
        Long nextAt = timers.get(id);
        if (nextAt == null) {
            timers.put(id, nowMs + intervalMs);
            return;
        }
        if (nowMs + 50L < nextAt) return;

        ItemStack stack = itemFactory != null ? itemFactory.get() : new ItemStack(material, 1);
        player.getInventory().addItem(stack);
        if (owned + 1 >= cap) {
            timers.remove(id);
        } else {
            timers.put(id, Math.max(nowMs + 500L, nextAt + intervalMs));
        }
    }

    private static void replenishArrows(Player player) {
        PlayerInventory inv = player.getInventory();
        int count = countMaterial(player, Material.ARROW);
        if (count >= 16) return;
        int slot = inv.first(Material.ARROW);
        if (slot >= 0) {
            ItemStack arrows = inv.getItem(slot);
            if (arrows != null) {
                arrows.setAmount(64);
                inv.setItem(slot, arrows);
            }
            return;
        }
        ItemStack slot9 = inv.getItem(9);
        if (slot9 == null || slot9.getType().isAir()) {
            inv.setItem(9, new ItemStack(Material.ARROW, 64));
        } else {
            inv.addItem(new ItemStack(Material.ARROW, 64));
        }
    }

    private ItemStack buildCardItem(Player player, RoundsCard card, RoundsFighterState state) {
        return buildCardItem(player, card, state, -1);
    }

    private ItemStack buildSingleCardItem(
            Player player, RoundsCard card, RoundsFighterState state) {
        return buildCardItem(player, card, state, 1);
    }

    private ItemStack buildCardItem(
            Player player, RoundsCard card, RoundsFighterState state, int amountOverride) {
        int defaultAmount =
                switch (card) {
                    case W_FROST_ORBS -> 4;
                    case W_TNT_SATCHEL -> 3;
                    case W_VOID_PEARLS -> 2;
                    default -> 1;
                };
        int amount = amountOverride > 0 ? amountOverride : defaultAmount;
        int chaosRoll = state != null ? state.nextChaosRoll : 0;
        List<Component> lore = buildCardLore(player, card);
        ItemStack item = new ItemStack(card.icon, amount);
        item.editMeta(
                meta -> {
                    if (card.icon.getMaxStackSize() == 1) {
                        meta.setUnbreakable(true);
                    }
                    Component name =
                            card == RoundsCard.W_CHAOS_DIE
                                    ? I18n.tr(
                                                    "rounds.item.chaos_die",
                                                    I18n.tr("rounds.chaos.roll." + chaosRoll))
                                            .color(card.rarity.color)
                                    : card.title();
                    meta.displayName(name);
                    meta.lore(lore);
                    meta.getPersistentDataContainer()
                            .set(CARD_KEY, PersistentDataType.STRING, card.id());
                });

        item = I18n.item(item, player);

        switch (card) {
            case W_RAIL_CROSSBOW -> item.editMeta(m -> m.addEnchant(Enchantment.PIERCING, 2, true));
            case W_HARPOON -> {
                item.editMeta(m -> m.addEnchant(Enchantment.LOYALTY, 3, true));
                applyWeaponAttributes(item, HARPOON_DMG_KEY, 5.5, HARPOON_SPD_KEY, -2.5);
            }
            case W_KATANA ->
                    applyWeaponAttributes(item, KATANA_DMG_KEY, 4.75, KATANA_SPD_KEY, -2.35);
            case W_MACE_WIND -> applyWeaponAttributes(item, MACE_DMG_KEY, 5.0, MACE_SPD_KEY, -2.75);
            case W_BLINK_DAGGER ->
                    applyWeaponAttributes(item, DAGGER_DMG_KEY, 5.0, DAGGER_SPD_KEY, -2.3);
            case W_SOUL_SCYTHE ->
                    applyWeaponAttributes(item, SCYTHE_DMG_KEY, 5.0, SCYTHE_SPD_KEY, -2.5);
            case W_BLOOD_AXE ->
                    applyWeaponAttributes(item, BLOOD_AXE_DMG_KEY, 6.0, BLOOD_AXE_SPD_KEY, -2.8);
            case W_CHARGE_SPEAR -> {
                var modifiers = copyNonWeaponModifiers(item, true, false);
                modifiers.addModifier(
                        Attribute.ATTACK_DAMAGE,
                        new AttributeModifier(
                                SPEAR_DMG_KEY,
                                5.0,
                                AttributeModifier.Operation.ADD_NUMBER,
                                EquipmentSlotGroup.MAINHAND));
                modifiers.addModifier(
                        Attribute.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(
                                SPEAR_REACH_KEY,
                                0.60,
                                AttributeModifier.Operation.ADD_NUMBER,
                                EquipmentSlotGroup.MAINHAND));
                item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, modifiers.build());
            }
            default -> {}
        }

        return item;
    }

    private static void applyWeaponAttributes(
            ItemStack item,
            NamespacedKey dmgKey,
            double attackDamage,
            NamespacedKey spdKey,
            double attackSpeed) {
        var modifiers = copyNonWeaponModifiers(item, true, true);
        modifiers.addModifier(
                Attribute.ATTACK_DAMAGE,
                new AttributeModifier(
                        dmgKey,
                        attackDamage,
                        AttributeModifier.Operation.ADD_NUMBER,
                        EquipmentSlotGroup.MAINHAND));
        modifiers.addModifier(
                Attribute.ATTACK_SPEED,
                new AttributeModifier(
                        spdKey,
                        attackSpeed,
                        AttributeModifier.Operation.ADD_NUMBER,
                        EquipmentSlotGroup.MAINHAND));
        item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, modifiers.build());
    }

    private static String gadgetNameKey(RoundsCard card) {
        return switch (card) {
            case PHY_QUANTUM_SWAP -> "rounds.item.swap_gadget";
            case META_TIME_ANCHOR -> "rounds.item.anchor_gadget";
            case PHY_BOUNCE_PAD -> "rounds.item.bounce_gadget";
            case PERK_BLOOD_OFFERING -> "rounds.item.blood_offering_gadget";
            default -> null;
        };
    }

    private static Material cooldownMaterialOf(RoundsCard card) {
        if (card == null) return null;
        return switch (card) {
            case W_GRAPPLE_HOOK -> Material.FISHING_ROD;
            case W_TNT_SATCHEL -> Material.TNT;
            case W_SPIDER_COCOON -> Material.COBWEB;
            case W_GRAVITY_STAFF -> Material.ENDER_EYE;
            case W_CHARGE_SPEAR -> Material.GOLDEN_SWORD;
            case W_BLOOD_AXE -> Material.IRON_AXE;
            case W_CHAOS_DIE -> Material.AMETHYST_SHARD;
            case W_LIGHTNING_ROD -> Material.LIGHTNING_ROD;
            case W_BLINK_DAGGER -> Material.STONE_SWORD;
            case W_HARPOON -> Material.TRIDENT;
            case W_FROST_ORBS -> Material.SNOWBALL;
            case W_FANG_STAFF -> Material.BLAZE_ROD;
            case PHY_BOUNCE_PAD -> Material.HONEY_BLOCK;
            case PERK_WOOL_RETURN -> Material.SHEARS;
            case PERK_BLOOD_OFFERING -> Material.CRIMSON_FUNGUS;
            case PHY_QUANTUM_SWAP -> Material.CHORUS_FRUIT;
            case META_TIME_ANCHOR -> Material.RECOVERY_COMPASS;
            default -> null;
        };
    }

    private static boolean hasProjectileTag(Projectile proj, String expected) {
        return proj != null
                && expected.equals(
                        proj.getPersistentDataContainer()
                                .get(PROJECTILE_KEY, PersistentDataType.STRING));
    }

    private static ItemStack buildGadgetItem(Player player, RoundsCard card, String nameKey) {
        List<Component> lore = buildCardLore(player, card);
        ItemStack item = new ItemStack(card.icon, 1);
        item.editMeta(
                meta -> {
                    meta.displayName(I18n.tr(nameKey).color(card.rarity.color));
                    meta.lore(lore);
                    meta.getPersistentDataContainer()
                            .set(CARD_KEY, PersistentDataType.STRING, card.id());
                });
        return I18n.item(item, player);
    }

    private static List<Component> buildCardLore(Player player, RoundsCard card) {
        List<Component> lore =
                new ArrayList<>(
                        RoundsText.wrapLore(
                                card.description(),
                                player,
                                RoundsText.DEFAULT_LORE_WIDTH,
                                NamedTextColor.GRAY));
        if (isActiveRightClickCard(card)) {
            lore.add(Component.empty());
            lore.add(
                    I18n.tr("rounds.item.active_hint")
                            .color(NamedTextColor.GREEN)
                            .decoration(TextDecoration.ITALIC, false));
        }
        return lore;
    }

    private static ItemAttributeModifiers.Builder copyNonWeaponModifiers(
            ItemStack item, boolean skipDamage, boolean skipSpeed) {
        var builder = ItemAttributeModifiers.itemAttributes();
        var original = item.getData(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (original != null) {
            for (var entry : original.modifiers()) {
                if (skipDamage && entry.attribute() == Attribute.ATTACK_DAMAGE) continue;
                if (skipSpeed && entry.attribute() == Attribute.ATTACK_SPEED) continue;
                builder.addModifier(
                        entry.attribute(), entry.modifier(), entry.getGroup(), entry.display());
            }
        }
        return builder;
    }

    private static ItemStack unbreakable(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setUnbreakable(true));
        return item;
    }

    private static void placeFirstFreeSlot(PlayerInventory inv, int startSlot, ItemStack item) {
        for (int i = Math.max(0, startSlot); i < 36; i++) {
            ItemStack existing = inv.getItem(i);
            if (existing == null || existing.getType().isAir()) {
                inv.setItem(i, item);
                return;
            }
        }
        inv.addItem(item);
    }

    private static void placeUtility(
            PlayerInventory inv, int preferredSlot, int fallbackSlot, ItemStack item) {
        ItemStack existing = inv.getItem(preferredSlot);
        if (existing == null || existing.getType().isAir()) {
            inv.setItem(preferredSlot, item);
        } else if (fallbackSlot >= 0
                && fallbackSlot < 9
                && (inv.getItem(fallbackSlot) == null
                        || inv.getItem(fallbackSlot).getType().isAir())) {
            inv.setItem(fallbackSlot, item);
        } else {
            placeFirstFreeSlot(inv, 0, item);
        }
    }

    private static Material woolMaterial(UUID playerId) {
        int index = Math.floorMod(playerId.hashCode(), WOOL_PALETTE.length);
        return WOOL_PALETTE[index];
    }

    private boolean hasCardInInventory(Player player, RoundsCard card) {
        for (ItemStack stack : player.getInventory().getContents()) {
            if (cardOf(stack) == card) return true;
        }
        return false;
    }

    private static int countMaterial(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private static void consumeOne(Player player, EquipmentSlot hand, ItemStack item) {
        int next = item.getAmount() - 1;
        if (hand == EquipmentSlot.OFF_HAND) {
            if (next <= 0) {
                player.getInventory().setItemInOffHand(null);
            } else {
                item.setAmount(next);
                player.getInventory().setItemInOffHand(item);
            }
        } else {
            if (next <= 0) {
                player.getInventory().setItemInMainHand(null);
            } else {
                item.setAmount(next);
                player.getInventory().setItemInMainHand(item);
            }
        }
    }

    private void sendCooldown(Player player, long remainingMs) {
        String formatted = String.format(Locale.ROOT, "%.1f", Math.max(0.1, remainingMs / 1000.0));
        ctx.sendActionBar(
                player, I18n.tr("rounds.proc.cooldown", formatted).color(NamedTextColor.YELLOW));
    }

    private Location forwardBlinkTarget(Player player, double maxRange) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        RayTraceResult hit =
                player.getWorld()
                        .rayTraceBlocks(eye, dir, maxRange, FluidCollisionMode.NEVER, true);
        double dist =
                hit == null
                        ? maxRange
                        : Math.max(0.0, hit.getHitPosition().distance(eye.toVector()) - 0.65);
        Location dest = player.getLocation().clone().add(dir.multiply(dist));
        dest.setYaw(player.getLocation().getYaw());
        dest.setPitch(player.getLocation().getPitch());
        return dest;
    }

    private Player selectAimedTarget(Player caster, double range) {
        Player selected = null;
        double bestAlign = 0.75;
        double bestDistSq = Double.MAX_VALUE;
        Location eye = caster.getEyeLocation();
        Vector facing = eye.getDirection();
        for (Player p : ctx.aliveFighters()) {
            if (p.equals(caster)
                    || !p.getWorld().equals(caster.getWorld())
                    || !caster.hasLineOfSight(p)) {
                continue;
            }
            Vector delta = p.getEyeLocation().toVector().subtract(eye.toVector());
            double distSq = delta.lengthSquared();
            if (distSq > range * range || distSq < 1.0e-6) continue;
            double align = delta.normalize().dot(facing);
            if (align > bestAlign || (align == bestAlign && distSq < bestDistSq)) {
                bestAlign = align;
                bestDistSq = distSq;
                selected = p;
            }
        }
        return selected;
    }

    private Player nearestVisibleEnemy(Player caster, double range) {
        Player nearest = null;
        double bestSq = range * range;
        for (Player p : ctx.aliveFighters()) {
            if (p.equals(caster)
                    || !p.getWorld().equals(caster.getWorld())
                    || !caster.hasLineOfSight(p)) {
                continue;
            }
            double distSq = caster.getLocation().distanceSquared(p.getLocation());
            if (distSq <= bestSq) {
                bestSq = distSq;
                nearest = p;
            }
        }
        return nearest;
    }

    private boolean isGroundedInBorder(Player player) {
        Location loc = player.getLocation();
        return ctx.arena().contains(loc)
                && player.getWorld().getWorldBorder().isInside(loc)
                && ctx.arena().heightAboveGround(loc) <= 4.0;
    }

    private RoundsCard meleeWeaponOf(Player attacker) {
        if (attacker == null) return null;
        ItemStack main = attacker.getInventory().getItemInMainHand();
        RoundsCard mainCard = cardOf(main);
        if (mainCard != null) return mainCard;
        if (main.getType() == Material.MACE
                && ctx.hasCard(attacker.getUniqueId(), RoundsCard.W_MACE_WIND)) {
            return RoundsCard.W_MACE_WIND;
        }
        return null;
    }

    private void igniteTarget(Player victim, int baseTicks) {
        if (victim == null) return;
        int ticks = RoundsElementalStance.adjustBurnTicks(ctx, victim, baseTicks, ctx.nowMs());
        victim.setFireTicks(Math.max(victim.getFireTicks(), ticks));
    }

    private void breakNeighboringWool(Location center, double radius) {
        double radiusSq = radius * radius;
        List<RoundsArena.PlacedWool> candidates = new ArrayList<>();
        for (RoundsArena.PlacedWool wool : ctx.arena().allPlacedWool()) {
            RoundsArena.BlockPos pos = wool.pos();
            double dx = (pos.x() + 0.5) - center.getX();
            double dy = (pos.y() + 0.5) - center.getY();
            double dz = (pos.z() + 0.5) - center.getZ();
            if (dx * dx + dy * dy + dz * dz <= radiusSq) {
                candidates.add(wool);
            }
        }
        candidates.sort(
                Comparator.comparingDouble(
                        w -> {
                            RoundsArena.BlockPos pos = w.pos();
                            double dx = (pos.x() + 0.5) - center.getX();
                            double dy = (pos.y() + 0.5) - center.getY();
                            double dz = (pos.z() + 0.5) - center.getZ();
                            return dx * dx + dy * dy + dz * dz;
                        }));
        int broken = 0;
        for (RoundsArena.PlacedWool wool : candidates) {
            if (broken >= 4) break;
            RoundsArena.BlockPos pos = wool.pos();
            Block block = center.getWorld().getBlockAt(pos.x(), pos.y(), pos.z());
            if (!block.getType().name().endsWith("_WOOL")) continue;
            var blockData = block.getBlockData().clone();
            ctx.arena().removeWool(pos);
            center.getWorld()
                    .spawnParticle(
                            Particle.BLOCK,
                            pos.x() + 0.5,
                            pos.y() + 0.5,
                            pos.z() + 0.5,
                            10,
                            0.25,
                            0.25,
                            0.25,
                            0.05,
                            blockData);
            broken++;
        }
    }

    private Location findEnderShotLanding(
            Player shooter, Projectile proj, ProjectileHitEvent event) {
        Location shooterLoc = shooter.getLocation();
        var world = shooter.getWorld();
        Location rawLanding;

        if (event != null && event.getHitEntity() instanceof LivingEntity hitEntity) {
            Vector facing = hitEntity.getLocation().getDirection().setY(0.0);
            if (facing.lengthSquared() < 1.0e-6) {
                facing =
                        shooterLoc
                                .toVector()
                                .subtract(hitEntity.getLocation().toVector())
                                .setY(0.0);
            }
            if (facing.lengthSquared() < 1.0e-6) {
                facing = new Vector(0, 0, 1);
            } else {
                facing.normalize();
            }
            Location front = hitEntity.getLocation().clone().add(facing.clone().multiply(1.75));
            Location eyeOrigin = hitEntity.getLocation().clone().add(0, 1.0, 0);
            if (hasClearBlockPath(eyeOrigin, front.clone().add(0, 1.0, 0))) {
                rawLanding = front;
            } else {
                Location closeFront =
                        hitEntity.getLocation().clone().add(facing.clone().multiply(0.95));
                rawLanding =
                        hasClearBlockPath(eyeOrigin, closeFront.clone().add(0, 1.0, 0))
                                ? closeFront
                                : hitEntity.getLocation().clone();
            }
        } else if (event != null && event.getHitBlock() != null) {
            BlockFace face =
                    event.getHitBlockFace() != null ? event.getHitBlockFace() : BlockFace.UP;
            rawLanding = event.getHitBlock().getRelative(face).getLocation().add(0.5, 0.5, 0.5);
        } else {
            rawLanding = proj.getLocation().clone();
        }

        Vector delta = rawLanding.toVector().subtract(shooterLoc.toVector());
        if (delta.lengthSquared() > 20.0 * 20.0) {
            rawLanding =
                    shooterLoc.toVector().add(delta.normalize().multiply(20.0)).toLocation(world);
        }

        int bx = Location.locToBlock(rawLanding.getX());
        int by = Location.locToBlock(rawLanding.getY());
        int bz = Location.locToBlock(rawLanding.getZ());

        int[] dyOrder = {0, 1, -1, -2, -3, 2};
        for (int dy : dyOrder) {
            Location cand = new Location(world, bx + 0.5, by + dy, bz + 0.5);
            if (isSafeEnderSpot(shooterLoc, rawLanding, cand, false)) {
                return cand;
            }
        }
        for (int r = 1; r <= 2; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    for (int dy : dyOrder) {
                        Location cand = new Location(world, bx + dx + 0.5, by + dy, bz + dz + 0.5);
                        if (isSafeEnderSpot(shooterLoc, rawLanding, cand, true)) {
                            return cand;
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean isSafeEnderSpot(
            Location shooterLoc, Location rawLanding, Location cand, boolean checkWallSide) {
        if (cand.distanceSquared(shooterLoc) > 20.25 * 20.25) return false;
        if (!ctx.arena().contains(cand) || !cand.getWorld().getWorldBorder().isInside(cand)) {
            return false;
        }
        int bx = cand.getBlockX();
        int by = cand.getBlockY();
        int bz = cand.getBlockZ();
        if (by < RoundsArena.FLOOR - 2 || by > RoundsArena.FLOOR + RoundsArena.WALL_HEIGHT - 2) {
            return false;
        }
        Block under = cand.getWorld().getBlockAt(bx, by - 1, bz);
        if (!under.isSolid() || under.getType() == Material.BARRIER || under.isLiquid()) {
            return false;
        }
        Block feet = cand.getWorld().getBlockAt(bx, by, bz);
        Block head = cand.getWorld().getBlockAt(bx, by + 1, bz);
        if (!feet.isPassable() || feet.isLiquid() || !head.isPassable() || head.isLiquid()) {
            return false;
        }
        if (checkWallSide) {
            return hasClearBlockPath(
                    rawLanding.clone().add(0, 0.8, 0), cand.clone().add(0, 0.8, 0));
        }
        return true;
    }

    private static boolean hasClearBlockPath(Location from, Location to) {
        if (!from.getWorld().equals(to.getWorld())) return false;
        Vector delta = to.toVector().subtract(from.toVector());
        double dist = delta.length();
        return dist < 1.0e-5
                || from.getWorld()
                                .rayTraceBlocks(
                                        from,
                                        delta.normalize(),
                                        dist,
                                        FluidCollisionMode.NEVER,
                                        true)
                        == null;
    }

    private static void spawnEnderMarker(Location spot, Particle.DustOptions dust) {
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI / 5.0;
            spot.getWorld()
                    .spawnParticle(
                            Particle.DUST,
                            spot.getX() + Math.cos(angle) * 0.55,
                            spot.getY() + 0.15,
                            spot.getZ() + Math.sin(angle) * 0.55,
                            1,
                            0,
                            0,
                            0,
                            0,
                            dust);
        }
    }

    private static boolean isNearSolidBlock(Location loc) {
        if (loc.getBlock().isSolid()) return true;
        for (int dx = -1; dx <= 1; dx += 2) {
            if (loc.clone().add(dx * 0.85, 0, 0).getBlock().isSolid()) return true;
            if (loc.clone().add(0, dx * 0.85, 0).getBlock().isSolid()) return true;
            if (loc.clone().add(0, 0, dx * 0.85).getBlock().isSolid()) return true;
        }
        return false;
    }

    private static boolean exposed(Location point, LivingEntity target) {
        Location from = point.clone().add(0, 0.2, 0);
        Vector direction =
                target.getLocation()
                        .add(0, Math.min(0.8, target.getHeight() / 2.0), 0)
                        .toVector()
                        .subtract(from.toVector());
        double distance = direction.length();
        return distance < 1.0e-6
                || point.getWorld()
                                .rayTraceBlocks(
                                        from,
                                        direction.normalize(),
                                        distance,
                                        FluidCollisionMode.NEVER,
                                        true)
                        == null;
    }

    private static Vector vortexPull(Vector victim, Vector center) {
        Vector toward = center.clone().subtract(victim);
        double dist = toward.length();
        if (dist < 0.6) return new Vector(0, 0.04, 0);
        return toward.normalize().multiply(Math.clamp(dist * 0.09 + 0.18, 0.22, 0.52)).setY(0.08);
    }

    private static Vector zipVelocity(Vector from, Vector to) {
        Vector delta = to.clone().subtract(from);
        Vector horiz = delta.clone().setY(0);
        double dist = horiz.length();
        Vector out =
                dist > 1.0e-6
                        ? horiz.normalize().multiply(Math.clamp(dist * 0.13 + 0.45, 0.55, 1.45))
                        : new Vector();
        double y = Math.clamp(delta.getY() * 0.16 + 0.38, 0.30, 0.85);
        return out.setY(y);
    }

    private static Vector yankVelocity(Vector victim, Vector grappler) {
        Vector delta = grappler.clone().subtract(victim).setY(0);
        if (delta.lengthSquared() < 1.0e-6) return new Vector(0, 0.25, 0);
        return delta.normalize().multiply(1.15).setY(0.32);
    }

    private static Vector horizontalPush(
            Location from, Location to, double horizSpeed, double yVel) {
        Vector away = to.toVector().subtract(from.toVector()).setY(0);
        if (away.lengthSquared() < 1.0e-6) away = new Vector(0, 0, 1);
        return away.normalize().multiply(horizSpeed).setY(yVel);
    }

    private Location findFangGround(Location probe, int baseY) {
        if (probe == null || probe.getWorld() == null) return null;
        var world = probe.getWorld();
        int bx = probe.getBlockX();
        int bz = probe.getBlockZ();
        int[] dyOrder = {0, 1, -1, 2, -2};
        for (int pass = 0; pass < 2; pass++) {
            boolean allowWoolGround = pass == 1;
            for (int dy : dyOrder) {
                int y = baseY + dy;
                if (y < RoundsArena.FLOOR - 2
                        || y > RoundsArena.FLOOR + RoundsArena.WALL_HEIGHT - 2) {
                    continue;
                }
                Block floor = world.getBlockAt(bx, y - 1, bz);
                if (!floor.isSolid() || floor.getType() == Material.BARRIER || floor.isLiquid()) {
                    continue;
                }
                boolean floorIsWool = ctx.arena().placedWool(floor) != null;
                if (!allowWoolGround && floorIsWool) {
                    continue;
                }
                Block feet = world.getBlockAt(bx, y, bz);
                boolean feetClear =
                        (feet.isPassable() && !feet.isLiquid())
                                || ctx.arena().placedWool(feet) != null;
                if (!feetClear) {
                    continue;
                }
                Location cand = new Location(world, probe.getX(), y, probe.getZ());
                if (ctx.arena().contains(cand) && world.getWorldBorder().isInside(cand)) {
                    return cand;
                }
            }
        }
        return null;
    }

    private static Vector spreadVelocity(
            Vector baseDir, double yawDeg, double pitchDeg, double speed) {
        Vector dir = baseDir.clone().normalize();
        Vector right = new Vector(-dir.getZ(), 0.0, dir.getX());
        if (right.lengthSquared() < 1.0e-6) {
            right = new Vector(1.0, 0.0, 0.0);
        } else {
            right.normalize();
        }
        dir.rotateAroundAxis(right, Math.toRadians(pitchDeg));
        dir.rotateAroundY(Math.toRadians(yawDeg));
        return dir.normalize().multiply(speed);
    }

    private static void spawnBeam(Location from, Location to, Particle particle) {
        if (!from.getWorld().equals(to.getWorld())) return;
        Vector delta = to.toVector().subtract(from.toVector());
        double dist = delta.length();
        if (dist < 1.0e-4) return;
        Vector step = delta.normalize().multiply(0.5);
        Location cur = from.clone();
        for (double d = 0.0; d <= dist; d += 0.5) {
            from.getWorld().spawnParticle(particle, cur, 1, 0, 0, 0, 0);
            cur.add(step);
        }
    }
}
