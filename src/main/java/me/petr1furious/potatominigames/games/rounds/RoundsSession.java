package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.core.command.CommandFailure;
import me.petr1furious.potatominigames.core.game.EndReason;
import me.petr1furious.potatominigames.core.game.GameSession;
import me.petr1furious.potatominigames.core.game.RankedGame;
import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.player.Participant;
import me.petr1furious.potatominigames.core.text.TimeFormat;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Runtime match session for the ROUNDS roguelite PvP minigame. */
final class RoundsSession implements GameSession, RoundsCombatContext, Listener {

    enum Phase {
        STARTER_DRAFT,
        COUNTDOWN,
        FIGHT,
        ROUND_RESULT,
        BETWEEN_DRAFT,
        DONE
    }

    private static final Title.Times COUNTDOWN_TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(200));
    private static final Title.Times BANNER_TIMES =
            Title.Times.times(
                    Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(400));
    private static final List<RoundsCard> ACTIVE_PERK_GADGETS =
            List.of(
                    RoundsCard.PHY_QUANTUM_SWAP,
                    RoundsCard.META_TIME_ANCHOR,
                    RoundsCard.PHY_BOUNCE_PAD,
                    RoundsCard.PERK_BLOOD_OFFERING);
    private static final Particle.DustOptions CROWN_GOLD =
            new Particle.DustOptions(Color.fromRGB(255, 215, 0), 1.0f);
    private static final Particle.DustOptions STORM_WARN =
            new Particle.DustOptions(Color.fromRGB(255, 220, 60), 1.2f);
    private static final EquipmentSlot[] PLAYER_SLOTS = {
        EquipmentSlot.HAND,
        EquipmentSlot.OFF_HAND,
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET
    };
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

    private final SessionServices services;
    private final RoundsConfig config;
    private final RoundsMode mode;
    private final RoundsGame owner;
    private final Random random = new Random();
    private final NamespacedKey supplyDropKey;
    private final NamespacedKey rouletteFireballKey;

    private final List<UUID> rosterIds = new ArrayList<>();
    private final Map<UUID, String> names = new LinkedHashMap<>();
    private final Map<UUID, RoundsFighterState> states = new HashMap<>();
    private final Map<UUID, Location> spawnAnchors = new HashMap<>();
    private final Map<UUID, Double> lastRoundSurvivorHp = new LinkedHashMap<>();
    private final Map<UUID, Float> projBowForce = new HashMap<>();
    private final Set<UUID> maskedPlayers = new HashSet<>();
    private final Set<UUID> activeDraftPlayers = new HashSet<>();
    private final Set<UUID> roulettePearls = new HashSet<>();
    private final Set<UUID> roulettePearlTeleporters = new HashSet<>();
    private final List<BukkitTask> trackedTasks = new ArrayList<>();
    private final List<Entity> trackedEntities = new ArrayList<>();

    private World world;
    private RoundsArena arena;
    private RoundsStandings standings;
    private RoundsDraftEngine draft;
    private RoundsDraftMenu draftMenu;
    private RoundsWeaponPack weapons;
    private RoundsAirbornePhysics airPhysics;
    private RoundsElementalStance elementalStance;
    private RoundsBloodMeta bloodMeta;
    private List<RoundsArena.Layout> layoutRotation = List.of();
    private BossBar bossBar;
    private BukkitTask combatTask;

    private Phase phase = Phase.STARTER_DRAFT;
    private RoundsMutator activeMutator;
    private int roundNumber;
    private long phaseSecondsLeft;
    private long draftTotalSeconds = 30L;
    private long fightStartedAtMs;
    private int combatTickCounter;
    private long nextStormStrikeAtMs;
    private long nextSupplyDropAtMs;
    private long nextMineWoolAtMs;
    private boolean overtimeTriggered;
    private boolean roundFinishPending;
    private boolean inProcDamage;
    private double lastProcFinalDamage;
    private boolean internalTeleport;
    private boolean closed;

    private List<Component> summaryLines = List.of();
    private Component globalResultLine;

    RoundsSession(
            SessionServices services, RoundsConfig config, RoundsMode mode, RoundsGame owner) {
        this.services = Objects.requireNonNull(services, "services");
        this.config = Objects.requireNonNull(config, "config");
        this.mode = Objects.requireNonNull(mode, "mode");
        this.owner = Objects.requireNonNull(owner, "owner");
        this.supplyDropKey = new NamespacedKey(services.plugin(), "rounds_supply_drop");
        this.rouletteFireballKey = new NamespacedKey(services.plugin(), "rounds_roulette_fireball");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onStart() throws CommandFailure {
        try {
            start();
        } catch (CommandFailure | RuntimeException failure) {
            onEnd(EndReason.ABORTED);
            throw failure;
        }
    }

    private void start() throws CommandFailure {
        var participants = new ArrayList<>(services.participants().all());
        if (participants.isEmpty()
                || participants.size() > mode.maxPlayers
                || (!services.isTest() && participants.size() < mode.minPlayers)) {
            throw new CommandFailure(I18n.tr("rounds.error.roster", mode.maxPlayers));
        }

        for (Participant p : participants) {
            rosterIds.add(p.id());
            names.put(p.id(), p.name());
            states.put(p.id(), new RoundsFighterState(p.id()));
        }
        owner.started(this, rosterIds);

        world = services.worlds().createVoid("rounds_" + UUID.randomUUID());
        services.arena().applyStandardGameRules(world);
        world.setDifficulty(Difficulty.NORMAL);
        world.setTime(6000);
        world.setStorm(false);
        world.setThundering(false);
        world.setGameRule(GameRules.PVP, true);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, true);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);

        arena = new RoundsArena(world);
        standings = new RoundsStandings(rosterIds, mode);
        draft = new RoundsDraftEngine(mode, random);
        draftMenu = new RoundsDraftMenu();
        weapons = new RoundsWeaponPack(this);
        airPhysics = new RoundsAirbornePhysics(this);
        elementalStance = new RoundsElementalStance(this);
        bloodMeta = new RoundsBloodMeta(this);
        bloodMeta.setOnMartyrKill(
                martyrId -> {
                    if (martyrId != null) {
                        standings.addBonusPoint(martyrId, 1);
                    }
                });

        List<RoundsArena.Layout> shuffled = new ArrayList<>(List.of(RoundsArena.Layout.values()));
        Collections.shuffle(shuffled, random);
        layoutRotation = List.copyOf(shuffled);

        bossBar =
                services.bossBars()
                        .create(Component.empty(), BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        services.bossBars().showAll(bossBar);

        Bukkit.getPluginManager().registerEvents(this, services.plugin());

        services.messages()
                .broadcast(
                        I18n.tr(mode.duel ? "rounds.duel.rules" : "rounds.rules", mode.matchTarget)
                                .color(NamedTextColor.LIGHT_PURPLE));

        beginStarterDraft();
        combatTask =
                Bukkit.getScheduler()
                        .runTaskTimer(
                                services.plugin(),
                                () -> {
                                    try {
                                        tickCombat();
                                    } catch (RuntimeException failure) {
                                        services.plugin()
                                                .getLogger()
                                                .log(
                                                        java.util.logging.Level.SEVERE,
                                                        "ROUNDS combat tick failed",
                                                        failure);
                                        services.session().endGame(EndReason.ABORTED);
                                    }
                                },
                                2L,
                                2L);
    }

    @Override
    public void onSecondTick(long secondsElapsed) {
        if (closed || phase == Phase.DONE) return;

        switch (phase) {
            case STARTER_DRAFT -> {
                phaseSecondsLeft--;
                updateHud();
                if (phaseSecondsLeft <= 0L) {
                    autoFinishDrafts();
                    startCountdown();
                } else {
                    sendDraftReminders();
                }
            }
            case BETWEEN_DRAFT -> {
                phaseSecondsLeft--;
                if (phaseSecondsLeft <= 0L) {
                    RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
                    if (shared == null || shared.isDone()) {
                        closeDraftMenus();
                        startCountdown();
                        break;
                    }
                    UUID picker = shared.currentPicker();
                    RoundsCard chosen = draft.autoPickCurrentShared();
                    if (chosen != null && picker != null) {
                        Player pickerPlayer = player(picker);
                        if (pickerPlayer != null) {
                            pickerPlayer.sendMessage(
                                    services.messages()
                                            .prefixed(
                                                    I18n.tr(
                                                                    "rounds.draft.auto_picked",
                                                                    chosen.title())
                                                            .color(NamedTextColor.YELLOW)));
                            pickerPlayer.sendMessage(
                                    Component.text("  ", NamedTextColor.DARK_GRAY)
                                            .append(
                                                    chosen.description()
                                                            .color(NamedTextColor.GRAY)));
                        }
                        services.messages()
                                .broadcast(
                                        I18n.tr(
                                                        "rounds.draft.shared_picked",
                                                        Component.text(
                                                                nameOf(picker),
                                                                NamedTextColor.GOLD),
                                                        chosen.title())
                                                .color(NamedTextColor.AQUA));
                        for (Player online : services.participants().onlinePlayers()) {
                            online.playSound(
                                    online.getLocation(),
                                    Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                    0.7f,
                                    1.2f);
                        }
                    }
                    skipOfflineSharedPickers(null);
                    if (shared.isDone()) {
                        closeDraftMenus();
                        startCountdown();
                    } else {
                        phaseSecondsLeft = RoundsBalance.SHARED_DRAFT_TURN_SECONDS;
                        openSharedDraftForAll();
                        announceSharedTurn(shared);
                        updateHud();
                    }
                } else {
                    updateHud();
                    sendSharedDraftActionBars();
                }
            }
            case COUNTDOWN -> {
                phaseSecondsLeft--;
                updateHud();
                if (phaseSecondsLeft <= 0L) {
                    beginFight();
                } else {
                    broadcastCountdown(phaseSecondsLeft);
                }
            }
            case FIGHT -> {
                if (roundFinishPending) {
                    updateHud();
                    break;
                }
                phaseSecondsLeft--;
                long now = nowMs();
                long elapsedMs = roundElapsedMs();

                weapons.tickSecond(now);
                bloodMeta.tickSecond(now, elapsedMs);

                if (now >= nextMineWoolAtMs) {
                    nextMineWoolAtMs = now + 4_000L;
                    replenishMineWool();
                }

                int roundSec = Math.max(10, config.roundSeconds.get());
                int overtimeAt = Math.min(config.overtimeStartSeconds.get(), roundSec - 5);
                if (!overtimeTriggered && elapsedMs >= overtimeAt * 1_000L) {
                    triggerOvertime(roundSec - overtimeAt);
                }

                for (Player p : aliveFighters()) {
                    RoundsFighterState st = state(p.getUniqueId());
                    if (now - st.lastCombatActivityMs >= RoundsBalance.ANTI_CAMP_SECONDS * 1_000L) {
                        p.addPotionEffect(
                                new PotionEffect(
                                        PotionEffectType.GLOWING, 30, 0, true, false, true));
                        sendActionBar(
                                p, I18n.tr("rounds.round.anticamp").color(NamedTextColor.YELLOW));
                    }
                }

                if (activeMutator == RoundsMutator.STORM_STRIKES && now >= nextStormStrikeAtMs) {
                    nextStormStrikeAtMs = now + 6_000L;
                    spawnStormStrike();
                }
                if (activeMutator == RoundsMutator.SUPPLY_DROPS && now >= nextSupplyDropAtMs) {
                    nextSupplyDropAtMs = now + 10_000L;
                    spawnSupplyDrop();
                }

                updateHud();

                int alive = standings.aliveCount();
                boolean endedByElim = services.isTest() ? alive <= 0 : alive <= 1;
                if (endedByElim) {
                    scheduleRoundFinish();
                } else if (phaseSecondsLeft <= 0L) {
                    finishRound();
                }
            }
            case ROUND_RESULT -> {
                phaseSecondsLeft--;
                updateHud();
                if (phaseSecondsLeft <= 0L) {
                    if (standings.matchComplete()) {
                        finishMatch();
                    } else {
                        beginBetweenDraft();
                    }
                }
            }
            case DONE -> {}
        }
    }

    @Override
    public void onEnd(EndReason reason) {
        if (closed) return;
        closed = true;
        roundFinishPending = false;

        if (combatTask != null) {
            combatTask.cancel();
            combatTask = null;
        }
        cancelTrackedTasks();
        clearTrackedEntities();
        HandlerList.unregisterAll(this);

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (draftMenu != null) {
                draftMenu.close(p);
            }
            if (rosterIds.contains(p.getUniqueId())) {
                if (maskedPlayers.contains(p.getUniqueId())) {
                    unmaskEquipment(p);
                }
                if (airPhysics != null) {
                    airPhysics.clearAttributes(p);
                }
                p.setInvulnerable(false);
                p.setAbsorptionAmount(0.0);
                p.setFireTicks(0);
            }
        }
        maskedPlayers.clear();

        if (arena != null) {
            arena.clearAllPlacedBlocks();
        }
        if (services != null) {
            services.bossBars().hideAll();
        }
        owner.ended(this);
    }

    // ── Draft & Round Transitions ─────────────────────────────────────────────

    private void beginStarterDraft() {
        phase = Phase.STARTER_DRAFT;
        draftTotalSeconds = Math.max(10, config.starterDraftSeconds.get());
        phaseSecondsLeft = draftTotalSeconds;
        activeMutator = null;

        arena.build(layoutForRound(1), null);
        services.arena()
                .applyBorder(
                        world,
                        arena.center(),
                        RoundsArena.BORDER_SIZE,
                        RoundsArena.BORDER_SIZE,
                        0L);

        List<UUID> onlineIds = onlineRosterIds();
        activeDraftPlayers.clear();
        activeDraftPlayers.addAll(onlineIds);
        draft.beginStarterDraft(onlineIds);

        prepareDraftViewers(onlineIds, true);
        showDraftBanner(onlineIds, "rounds.draft.banner_weapon", NamedTextColor.GOLD);
        services.messages()
                .broadcast(
                        I18n.tr("rounds.draft.start_chat", phaseSecondsLeft)
                                .color(NamedTextColor.AQUA));
        updateHud();
    }

    private void beginBetweenDraft() {
        phase = Phase.BETWEEN_DRAFT;
        draftTotalSeconds = RoundsBalance.SHARED_DRAFT_TURN_SECONDS;
        phaseSecondsLeft = RoundsBalance.SHARED_DRAFT_TURN_SECONDS;

        List<UUID> onlineIds = onlineRosterIds();
        if (onlineIds.isEmpty()) {
            services.session().endGame(EndReason.ALL_PLAYERS_LEFT);
            return;
        }
        activeDraftPlayers.clear();
        activeDraftPlayers.addAll(onlineIds);

        List<UUID> pickOrder = standings.draftPickOrder(onlineIds, lastRoundSurvivorHp);
        RoundsDraftEngine.SharedDraftState shared =
                draft.beginSharedBetweenDraft(pickOrder, standings);
        if (shared == null || shared.isDone()) {
            startCountdown();
            return;
        }

        prepareDraftViewers(onlineIds, false);
        openSharedDraftForAll();
        services.messages()
                .broadcast(
                        I18n.tr("rounds.draft.shared_start", shared.pool.size())
                                .color(NamedTextColor.AQUA));
        announceSharedTurn(shared);
        updateHud();
    }

    private void prepareDraftViewers(List<UUID> onlineIds, boolean openMenu) {
        spawnAnchors.clear();
        int count = onlineIds.size();
        for (int i = 0; i < count; i++) {
            UUID id = onlineIds.get(i);
            Location spawn = arena.spawn(i, count);
            spawnAnchors.put(id, spawn);
            Player p = player(id);
            if (p == null) continue;
            if (p.isDead()) p.spigot().respawn();
            airPhysics.clearAttributes(p);
            unmaskEquipment(p);
            resetForRound(p, GameMode.ADVENTURE);
            p.setAllowFlight(false);
            p.setFlying(false);
            p.setInvulnerable(true);
            teleportDirect(p, spawn);
            p.getInventory().setItem(4, draftMenu.openerItem(p));
            p.getInventory().setHeldItemSlot(4);
            if (openMenu) {
                openDraftMenu(p);
            }
        }
    }

    private Location draftAnchorFor(UUID id) {
        Location anchor = spawnAnchors.get(id);
        if (anchor != null) return anchor;
        int idx = rosterIds.indexOf(id);
        int count = Math.max(1, rosterIds.size());
        Location fallback = idx >= 0 ? arena.spawn(idx, count) : arena.spectator();
        spawnAnchors.put(id, fallback);
        return fallback;
    }

    private void openDraftMenu(Player player) {
        if (player == null || closed) return;
        UUID id = player.getUniqueId();
        if (phase == Phase.BETWEEN_DRAFT) {
            RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
            if (shared != null && !shared.isDone()) {
                RoundsDraftEngine.PlayerDeck deck = draft.deck(id);
                draftMenu.openShared(
                        player, shared, names, phaseSecondsLeft, deck.perks(), deck.weapons());
            }
            return;
        }
        RoundsDraftEngine.DraftState ds = draft.state(id);
        if (ds == null || ds.done()) return;
        RoundsDraftEngine.PlayerDeck deck = draft.deck(id);
        draftMenu.open(
                player,
                ds.currentOffer,
                ds.currentPickNumber(),
                ds.totalPicks,
                0,
                false,
                deck.perks(),
                deck.weapons(),
                ds.weaponOnlyCurrentPick,
                Map.of());
    }

    private void openSharedDraftForAll() {
        RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
        if (shared == null || shared.isDone()) return;
        for (UUID id : onlineRosterIds()) {
            Player p = player(id);
            if (p == null) continue;
            RoundsDraftEngine.PlayerDeck deck = draft.deck(id);
            draftMenu.openShared(p, shared, names, phaseSecondsLeft, deck.perks(), deck.weapons());
        }
    }

    private void closeDraftMenus() {
        for (Player p : services.participants().onlinePlayers()) {
            draftMenu.close(p);
        }
    }

    private void autoFinishDrafts() {
        Map<UUID, List<RoundsCard>> autoPicked = draft.autoFinishAll(standings);
        for (var entry : autoPicked.entrySet()) {
            Player p = player(entry.getKey());
            if (p == null) continue;
            Component list =
                    Component.join(
                            JoinConfiguration.separator(Component.text(", ")),
                            entry.getValue().stream().map(RoundsCard::title).toList());
            p.sendMessage(
                    services.messages()
                            .prefixed(
                                    I18n.tr("rounds.draft.auto_picked", list)
                                            .color(NamedTextColor.YELLOW)));
            for (RoundsCard chosen : entry.getValue()) {
                p.sendMessage(
                        Component.text("  ", NamedTextColor.DARK_GRAY)
                                .append(chosen.description().color(NamedTextColor.GRAY)));
            }
        }
        for (Player p : services.participants().onlinePlayers()) {
            draftMenu.close(p);
        }
    }

    private void startCountdown() {
        if (closed) return;
        for (Player p : services.participants().onlinePlayers()) {
            draftMenu.close(p);
        }

        roundNumber++;
        List<UUID> roundPlayers = onlineRosterIds();
        if (roundPlayers.isEmpty()) {
            services.session().endGame(EndReason.ALL_PLAYERS_LEFT);
            return;
        }

        if (mode.chaos || (mode == RoundsMode.ENDURANCE && roundNumber == mode.matchTarget)) {
            activeMutator = RoundsMutator.pick(random);
        } else {
            activeMutator = null;
        }

        RoundsArena.Layout layout = layoutForRound(roundNumber);
        arena.build(layout, activeMutator);
        services.arena()
                .applyBorder(
                        world,
                        arena.center(),
                        RoundsArena.BORDER_SIZE,
                        RoundsArena.BORDER_SIZE,
                        0L);
        overtimeTriggered = false;
        roundFinishPending = false;
        activeDraftPlayers.clear();
        spawnAnchors.clear();
        projBowForce.clear();
        clearRoundEntities();

        standings.startRound(roundPlayers);
        for (UUID id : rosterIds) {
            state(id).reset();
        }
        weapons.clearRound();
        airPhysics.clearRound();
        elementalStance.clearRound();
        bloodMeta.clearRound();

        int count = roundPlayers.size();
        for (int i = 0; i < count; i++) {
            UUID id = roundPlayers.get(i);
            Player p = player(id);
            if (p == null) continue;
            if (p.isDead()) p.spigot().respawn();
            airPhysics.clearAttributes(p);
            unmaskEquipment(p);
            resetForRound(p, GameMode.SURVIVAL);
            p.setFoodLevel(20);
            p.setSaturation(RoundsBalance.STARTING_SATURATION);
            p.setAbsorptionAmount(0.0);

            Location spawn = arena.spawn(i, count);
            spawnAnchors.put(id, spawn);
            teleportDirect(p, spawn);

            weapons.equipLoadout(p);
            airPhysics.refreshAttributes(p);
            p.setHealth(maxHealth(p));
        }

        phase = Phase.COUNTDOWN;
        phaseSecondsLeft = Math.max(1, config.countdownSeconds.get());

        services.messages().broadcast(roundTitle(roundNumber).color(NamedTextColor.GOLD));
        services.messages()
                .broadcast(
                        I18n.tr("rounds.round.arena", layout.title().color(NamedTextColor.AQUA))
                                .color(NamedTextColor.GRAY));
        broadcastCountdown(phaseSecondsLeft);
        updateHud();
    }

    private void broadcastCountdown(long seconds) {
        Component msg = I18n.tr("rounds.round.countdown", seconds).color(NamedTextColor.YELLOW);
        Component subtitle =
                arena != null
                        ? arena.layout()
                                .title()
                                .color(NamedTextColor.AQUA)
                                .append(Component.text(" • ", NamedTextColor.DARK_GRAY))
                                .append(msg)
                        : msg;
        Title title =
                Title.title(
                        roundTitle(roundNumber).color(NamedTextColor.GOLD),
                        subtitle,
                        COUNTDOWN_TIMES);
        for (Player p : services.session().audiencePlayers()) {
            p.showTitle(title);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1.2f);
        }
    }

    private void beginFight() {
        if (closed) return;
        phase = Phase.FIGHT;
        fightStartedAtMs = nowMs();
        combatTickCounter = 0;
        phaseSecondsLeft = Math.max(10, config.roundSeconds.get());
        nextStormStrikeAtMs = fightStartedAtMs + 6_000L;
        nextSupplyDropAtMs = fightStartedAtMs + 10_000L;
        nextMineWoolAtMs = fightStartedAtMs + 4_000L;

        List<Player> fighters = aliveFighters();
        for (Player p : fighters) {
            RoundsFighterState st = state(p.getUniqueId());
            st.lastCombatActivityMs = fightStartedAtMs;
            st.recordHistory(fightStartedAtMs, p.getLocation(), p.getHealth());
        }

        bloodMeta.onRoundStart(fighters);
        for (Player p : aliveFighters()) {
            airPhysics.refreshAttributes(p);
            UUID id = p.getUniqueId();
            RoundsFighterState st = state(id);
            if (st.plagiarizedCard != null) {
                weapons.ensureGadgetEquipped(p, st.plagiarizedCard);
            }
            if (hasPlagiarismFallback(id) && !hasCard(id, RoundsCard.BLD_BLOOD_PACT)) {
                p.setHealth(maxHealth(p));
            }
        }

        Component fightMsg = I18n.tr("rounds.round.fight").color(NamedTextColor.GREEN);
        services.messages().broadcast(fightMsg);
        if (activeMutator != null) {
            services.messages()
                    .broadcast(
                            I18n.tr(
                                            "rounds.round.mutator",
                                            activeMutator
                                                    .title()
                                                    .color(NamedTextColor.LIGHT_PURPLE),
                                            activeMutator.description().color(NamedTextColor.GRAY))
                                    .color(NamedTextColor.YELLOW));
        }
        UUID leaderId = standings.bountyLeader();
        if (leaderId != null) {
            services.messages()
                    .broadcast(
                            I18n.tr(
                                            "rounds.round.bounty",
                                            Component.text(nameOf(leaderId), NamedTextColor.GOLD))
                                    .color(NamedTextColor.YELLOW));
        }

        Title fightTitle = Title.title(fightMsg, Component.empty(), COUNTDOWN_TIMES);
        for (Player p : services.session().audiencePlayers()) {
            p.showTitle(fightTitle);
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.7f, 1.3f);
        }
        updateHud();
    }

    private void finishRound() {
        if (closed || phase != Phase.FIGHT) return;
        roundFinishPending = false;
        phase = Phase.ROUND_RESULT;
        phaseSecondsLeft = Math.max(2, config.intermissionSeconds.get());
        services.arena()
                .applyBorder(
                        world,
                        arena.center(),
                        RoundsArena.BORDER_SIZE,
                        RoundsArena.BORDER_SIZE,
                        0L);

        List<UUID> survivors = standings.alive();
        lastRoundSurvivorHp.clear();
        for (UUID sid : survivors) {
            Player sp = player(sid);
            if (sp != null) {
                lastRoundSurvivorHp.put(sid, sp.getHealth());
            }
        }
        standings.finishRound(survivors);

        Component titleHeadline;
        if (survivors.size() == 1) {
            UUID winId = survivors.getFirst();
            Component winnerName = Component.text(nameOf(winId), NamedTextColor.GOLD);
            titleHeadline = I18n.tr("rounds.round.winner", winnerName).color(NamedTextColor.GOLD);
            services.messages()
                    .broadcast(
                            I18n.tr("rounds.round.winner", winnerName).color(NamedTextColor.GREEN));
        } else {
            titleHeadline = I18n.tr("rounds.round.draw").color(NamedTextColor.YELLOW);
            services.messages().broadcast(titleHeadline);
        }

        boolean finalRound = standings.matchComplete();
        Component titleSub =
                I18n.tr(finalRound ? "rounds.round.match_end_sub" : "rounds.round.next_draft_sub")
                        .color(NamedTextColor.GRAY);
        Title roundTitle = Title.title(titleHeadline, titleSub, BANNER_TIMES);
        for (Player p : services.session().audiencePlayers()) {
            p.showTitle(roundTitle);
        }

        for (Player p : services.participants().onlinePlayers()) {
            unmaskEquipment(p);
            airPhysics.clearAttributes(p);
            p.setFireTicks(0);
            p.setAbsorptionAmount(0.0);
            p.getActivePotionEffects().forEach(ef -> p.removePotionEffect(ef.getType()));
            p.getInventory().clear();
            p.setGameMode(GameMode.SPECTATOR);
            p.setInvulnerable(false);
            teleportDirect(p, arena.spectator());
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.4f);
        }

        arena.clearAllPlacedBlocks();
        clearRoundEntities();
        cancelTrackedTasks();
        // The final result is already public. Disconnects during the intermission cannot change it.
        if (finalRound && services.session().game() instanceof RankedGame) finishMatch();
        else updateHud();
    }

    private void finishMatch() {
        if (closed || phase == Phase.DONE) return;
        phase = Phase.DONE;

        List<UUID> ranked = standings.ranked();
        int[] leagueRewards = {3, 2, 1};
        for (int i = 0; i < Math.min(3, ranked.size()); i++) {
            services.award("rounds", ranked.get(i), leagueRewards[i]);
        }

        boolean tiedTop =
                ranked.size() >= 2
                        && standings.points(ranked.get(0)) == standings.points(ranked.get(1))
                        && standings.wins(ranked.get(0)) == standings.wins(ranked.get(1))
                        && standings.kills(ranked.get(0)) == standings.kills(ranked.get(1));

        Component headline;
        if (ranked.isEmpty() || tiedTop) {
            headline = I18n.tr("rounds.match.draw").color(NamedTextColor.YELLOW);
            globalResultLine = null;
        } else {
            UUID champ = ranked.getFirst();
            Component champName = Component.text(nameOf(champ), NamedTextColor.GOLD);
            headline =
                    I18n.tr("rounds.match.winner", champName, standings.points(champ))
                            .color(NamedTextColor.GREEN);
            globalResultLine =
                    I18n.tr("rounds.match.global_result", champName)
                            .color(NamedTextColor.LIGHT_PURPLE);
        }

        services.messages().broadcast(headline);

        List<Component> lines = new ArrayList<>();
        lines.add(headline);
        for (int i = 0; i < ranked.size(); i++) {
            UUID id = ranked.get(i);
            lines.add(
                    I18n.tr(
                                    "rounds.match.standing",
                                    i + 1,
                                    Component.text(nameOf(id), NamedTextColor.AQUA),
                                    standings.points(id),
                                    standings.kills(id))
                            .color(NamedTextColor.GRAY));
        }
        summaryLines = List.copyOf(lines);

        for (Player p : services.participants().onlinePlayers()) {
            boolean winner =
                    !tiedTop && !ranked.isEmpty() && p.getUniqueId().equals(ranked.getFirst());
            p.playSound(
                    p.getLocation(),
                    winner ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_NOTE_BLOCK_BASS,
                    0.8f,
                    1.0f);
        }

        services.session().finishGame(ranked.isEmpty() || tiedTop ? null : ranked.getFirst());
    }

    // ── Combat Tick ───────────────────────────────────────────────────────────

    private void tickCombat() {
        if (closed || phase != Phase.FIGHT) return;
        long now = nowMs();
        UUID leaderId = standings.bountyLeader();

        for (Player p : aliveFighters()) {
            UUID id = p.getUniqueId();
            RoundsFighterState st = state(id);

            Block under = p.getLocation().getBlock().getRelative(BlockFace.DOWN);
            Block atFeet = p.getLocation().getBlock();
            if ((arena.isJumpPad(under) || arena.isJumpPad(atFeet))
                    && now - st.lastJumpPadMs >= 800L) {
                st.lastJumpPadMs = now;
                double launchY = activeMutator == RoundsMutator.SUPER_JUMP_PADS ? 1.25 : 0.95;
                Vector vel = p.getVelocity();
                p.setVelocity(new Vector(vel.getX(), launchY, vel.getZ()));
                p.setFallDistance(0.0f);
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SLIME_BLOCK_FALL, 0.9f, 1.4f);
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 8, 0.3, 0.1, 0.3, 0.05);
                onMobilityTrigger(p);
            }

            if (p.getLocation().getY() < RoundsArena.FLOOR - 2
                    && now - st.lastPitBounceMs > 1_200L) {
                st.lastPitBounceMs = now;
                st.lastCombatActivityMs = now;
                double dmg = 4.0 * bloodMeta.incomingDamageMultiplier(p, "pit");
                if (p.getHealth() - dmg <= 0.0) {
                    Player lastAtt = lastRecentAttacker(st, now);
                    if (!bloodMeta.tryCheatDeath(p, lastAtt)) {
                        eliminate(p, lastAtt);
                        continue;
                    }
                } else {
                    p.setHealth(Math.max(0.5, p.getHealth() - dmg));
                    if (hasCard(id, RoundsCard.BLD_ADRENALINE)) {
                        airPhysics.refreshAttributes(p);
                    }
                    bloodMeta.onSelfNonDotHit(p, dmg);
                    safeTeleport(p, arena.center());
                    p.setVelocity(new Vector(0.0, 0.75, 0.0));
                    p.addPotionEffect(
                            new PotionEffect(
                                    PotionEffectType.SLOW_FALLING, 25, 0, true, false, true));
                    p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1.0f, 0.9f);
                    sendActionBar(p, I18n.tr("rounds.round.pit_bounce").color(NamedTextColor.RED));
                }
            }

            // airPhysics.tickPlayer reads state.wasSneaking before elementalStance updates it.
            airPhysics.tickPlayer(p, now);
            elementalStance.tickPlayer(p, now);
            st.wasSneaking = p.isSneaking();

            if (st.history.isEmpty() || now - st.history.peekLast().atMs() >= 500L) {
                st.recordHistory(now, p.getLocation(), p.getHealth());
            }

            if (st.invisibleUntilMs > 0L && now >= st.invisibleUntilMs) {
                unmaskEquipment(p);
            }

            if (leaderId != null && leaderId.equals(id) && now >= st.invisibleUntilMs) {
                world.spawnParticle(
                        Particle.DUST,
                        p.getLocation().add(0.0, p.getHeight() + 0.45, 0.0),
                        2,
                        0.15,
                        0.05,
                        0.15,
                        0.0,
                        CROWN_GOLD);
            }
        }

        arena.tickTempBlocks(now);
        arena.tickWoolDecay(now);

        combatTickCounter++;
        if (combatTickCounter % 5 == 0) {
            for (Player p : aliveFighters()) {
                if (now >= state(p.getUniqueId()).actionBarLockUntilMs) {
                    Component bar = buildCombatActionBar(p, now);
                    if (bar != null) {
                        p.sendActionBar(bar);
                    }
                }
            }
        }
    }

    private void triggerOvertime(long shrinkSeconds) {
        overtimeTriggered = true;
        arena.clearAllPlacedBlocks();
        services.arena()
                .applyBorder(
                        world,
                        arena.center(),
                        RoundsArena.BORDER_SIZE,
                        7.0,
                        Math.max(10L, shrinkSeconds));
        services.messages().broadcast(I18n.tr("rounds.round.overtime").color(NamedTextColor.RED));
        Title overtimeTitle =
                Title.title(
                        I18n.tr("rounds.round.overtime_title").color(NamedTextColor.RED),
                        I18n.tr("rounds.round.overtime_sub").color(NamedTextColor.YELLOW),
                        BANNER_TIMES);
        for (Player p : services.session().audiencePlayers()) {
            p.showTitle(overtimeTitle);
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.8f, 0.9f);
        }
    }

    private void spawnStormStrike() {
        double maxOffset = Math.max(2.0, world.getWorldBorder().getSize() / 2.0 - 2.0);
        int rx = (int) Math.round((random.nextDouble() * 2.0 - 1.0) * maxOffset);
        int rz = (int) Math.round((random.nextDouble() * 2.0 - 1.0) * maxOffset);
        Location strikeLoc = findSurfaceAt(rx, rz);
        if (strikeLoc == null) return;

        world.spawnParticle(
                Particle.ELECTRIC_SPARK,
                strikeLoc.clone().add(0.0, 0.4, 0.0),
                16,
                0.7,
                0.2,
                0.7,
                0.04);
        for (int i = 0; i < 12; i++) {
            double ang = (Math.PI * 2.0 * i) / 12.0;
            world.spawnParticle(
                    Particle.DUST,
                    strikeLoc.getX() + Math.cos(ang) * 2.6,
                    strikeLoc.getY() + 0.15,
                    strikeLoc.getZ() + Math.sin(ang) * 2.6,
                    1,
                    0,
                    0,
                    0,
                    0,
                    STORM_WARN);
        }

        BukkitTask strikeTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                services.plugin(),
                                () -> {
                                    if (closed || phase != Phase.FIGHT || roundFinishPending)
                                        return;
                                    world.strikeLightningEffect(strikeLoc);
                                    for (Player foe : aliveFighters()) {
                                        if (foe.getLocation().distanceSquared(strikeLoc)
                                                <= 2.8 * 2.8) {
                                            dealAbilityDamage(null, foe, 3.5, "lightning", false);
                                        }
                                    }
                                },
                                20L);
        trackTask(strikeTask);
    }

    private void spawnSupplyDrop() {
        int rx = random.nextInt(-6, 7);
        int rz = random.nextInt(-6, 7);
        Location spot = findSurfaceAt(rx, rz);
        if (spot == null) spot = arena.center();
        Location dropLoc = spot.clone().add(0.0, 1.5, 0.0);
        ItemStack stack = new ItemStack(Material.GOLDEN_APPLE, 1);
        Item item = world.dropItem(dropLoc, stack);
        item.setGlowing(true);
        item.setPickupDelay(10);
        item.setVelocity(new Vector(0.0, 0.15, 0.0));
        item.getPersistentDataContainer().set(supplyDropKey, PersistentDataType.BYTE, (byte) 1);
        trackEntity(item);
        world.spawnParticle(Particle.END_ROD, dropLoc, 14, 0.4, 0.4, 0.4, 0.05);
        world.playSound(dropLoc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.5f);
    }

    private void replenishMineWool() {
        for (Player p : aliveFighters()) {
            UUID id = p.getUniqueId();
            if (!hasCard(id, RoundsCard.PHY_MINE_WOOL)) continue;
            int woolCount = 0;
            for (ItemStack stack : p.getInventory().getContents()) {
                if (stack != null && stack.getType().name().endsWith("_WOOL")) {
                    woolCount += stack.getAmount();
                }
            }
            if (woolCount < 4) {
                Material mat = WOOL_PALETTE[Math.floorMod(id.hashCode(), WOOL_PALETTE.length)];
                ItemStack wool = new ItemStack(mat, 1);
                wool.editMeta(
                        meta ->
                                meta.displayName(
                                        I18n.tr("rounds.item.wool").color(NamedTextColor.WHITE)));
                p.getInventory().addItem(I18n.item(wool, p));
            }
        }
    }

    // ── HUD & Commands ────────────────────────────────────────────────────────

    void sendBuildSummary(Player p) {
        UUID id = p.getUniqueId();
        RoundsDraftEngine.PlayerDeck deck = draft.deck(id);
        int total = deck.totalCardCount();
        p.sendMessage(I18n.tr("rounds.cmd.build_header", total).color(NamedTextColor.LIGHT_PURPLE));
        if (total == 0) {
            p.sendMessage(I18n.tr("rounds.draft.build_empty").color(NamedTextColor.GRAY));
            return;
        }
        for (RoundsCard weapon : deck.weapons()) {
            p.sendMessage(Component.text(" • ", NamedTextColor.DARK_GRAY).append(weapon.title()));
        }
        for (var entry : deck.perks().entrySet()) {
            Component line =
                    Component.text(" • ", NamedTextColor.DARK_GRAY).append(entry.getKey().title());
            if (entry.getValue() > 1) {
                line = line.append(Component.text(" x" + entry.getValue(), NamedTextColor.GRAY));
            }
            p.sendMessage(line);
        }
    }

    private Component roundTitle(int number) {
        return I18n.tr(
                mode.duel ? "rounds.duel.round" : "rounds.round.title", number, mode.matchTarget);
    }

    private void updateHud() {
        if (closed || bossBar == null) return;

        int displayRound =
                switch (phase) {
                    case STARTER_DRAFT, BETWEEN_DRAFT -> roundNumber + 1;
                    default -> roundNumber;
                };
        Component round =
                mode.duel
                        ? roundTitle(displayRound)
                        : I18n.tr("rounds.bar.round", displayRound, mode.matchTarget);
        switch (phase) {
            case STARTER_DRAFT -> {
                bossBar.name(I18n.tr("rounds.bar.draft", round, Math.max(0L, phaseSecondsLeft)));
                bossBar.color(BossBar.Color.PURPLE);
                bossBar.progress(
                        Math.clamp(
                                (float) phaseSecondsLeft / Math.max(1L, draftTotalSeconds),
                                0f,
                                1f));
            }
            case BETWEEN_DRAFT -> {
                RoundsDraftEngine.SharedDraftState shared =
                        draft != null ? draft.sharedState() : null;
                UUID picker = shared != null ? shared.currentPicker() : null;
                String pickerName = picker != null ? nameOf(picker) : "?";
                bossBar.name(
                        I18n.tr(
                                "rounds.bar.shared_draft",
                                displayRound,
                                mode.matchTarget,
                                pickerName,
                                Math.max(0L, phaseSecondsLeft)));
                bossBar.color(BossBar.Color.PURPLE);
                bossBar.progress(
                        Math.clamp(
                                (float) phaseSecondsLeft / Math.max(1L, draftTotalSeconds),
                                0f,
                                1f));
            }
            case COUNTDOWN -> {
                bossBar.name(
                        I18n.tr("rounds.bar.countdown", round, Math.max(0L, phaseSecondsLeft)));
                bossBar.color(BossBar.Color.YELLOW);
                bossBar.progress(
                        Math.clamp(
                                (float) phaseSecondsLeft
                                        / Math.max(1, config.countdownSeconds.get()),
                                0f,
                                1f));
            }
            case FIGHT -> {
                if (overtimeTriggered) {
                    bossBar.name(I18n.tr("rounds.bar.overtime", round, standings.aliveCount()));
                    bossBar.color(BossBar.Color.RED);
                } else {
                    bossBar.name(
                            I18n.tr(
                                    "rounds.bar.fight",
                                    round,
                                    TimeFormat.clock(Math.max(0L, phaseSecondsLeft)),
                                    standings.aliveCount()));
                    bossBar.color(BossBar.Color.GREEN);
                }
                bossBar.progress(
                        Math.clamp(
                                (float) phaseSecondsLeft / Math.max(1, config.roundSeconds.get()),
                                0f,
                                1f));
            }
            case ROUND_RESULT, DONE -> {
                bossBar.name(roundTitle(roundNumber));
                bossBar.color(BossBar.Color.BLUE);
                bossBar.progress(1f);
            }
        }

        Component title = I18n.tr("rounds.name").color(NamedTextColor.LIGHT_PURPLE);
        List<UUID> ranked = standings.ranked();
        UUID leaderId = standings.bountyLeader();

        for (Player viewer : services.participants().onlinePlayers()) {
            List<Component> lines = new ArrayList<>();
            lines.add(
                    (mode.duel
                                    ? round
                                    : I18n.tr("rounds.hud.round", displayRound, mode.matchTarget))
                            .color(NamedTextColor.GOLD));
            lines.add(
                    I18n.tr("rounds.hud.alive", standings.aliveCount())
                            .color(NamedTextColor.GREEN));
            lines.add(
                    I18n.tr("rounds.hud.points", standings.points(viewer.getUniqueId()))
                            .color(NamedTextColor.AQUA));
            lines.add(
                    I18n.tr("rounds.hud.cards", draft.deck(viewer.getUniqueId()).totalCardCount())
                            .color(NamedTextColor.WHITE));
            if (activeMutator != null) {
                lines.add(
                        I18n.tr("rounds.hud.mutator", activeMutator.title())
                                .color(NamedTextColor.LIGHT_PURPLE));
            }
            if (leaderId != null) {
                lines.add(
                        I18n.tr(
                                        "rounds.hud.bounty",
                                        Component.text(nameOf(leaderId), NamedTextColor.GOLD))
                                .color(NamedTextColor.YELLOW));
            }
            int limit = Math.min(4, ranked.size());
            for (int i = 0; i < limit; i++) {
                UUID id = ranked.get(i);
                lines.add(
                        I18n.tr(
                                        "rounds.hud.leader_row",
                                        Component.text(nameOf(id), NamedTextColor.AQUA),
                                        standings.points(id))
                                .color(NamedTextColor.GRAY));
            }
            services.sidebar().update(viewer, title, lines);
            viewer.showBossBar(bossBar);
        }
    }

    // ── Elimination ───────────────────────────────────────────────────────────

    private void eliminate(Player victim, Player killer) {
        if (victim == null || closed || phase != Phase.FIGHT) return;
        UUID victimId = victim.getUniqueId();
        if (!standings.isAlive(victimId)) return;

        Location deathLoc = victim.getLocation().clone();
        boolean wasBurning = victim.getFireTicks() > 0;
        boolean wasPoisoned =
                victim.hasPotionEffect(PotionEffectType.POISON)
                        || victim.hasPotionEffect(PotionEffectType.WITHER);
        boolean wasSlowed = victim.hasPotionEffect(PotionEffectType.SLOWNESS);

        standings.recordElimination(victimId);
        unmaskEquipment(victim);
        airPhysics.clearAttributes(victim);
        victim.setFireTicks(0);
        victim.setAbsorptionAmount(0.0);
        victim.getActivePotionEffects().forEach(ef -> victim.removePotionEffect(ef.getType()));
        victim.setGameMode(GameMode.SPECTATOR);
        teleportDirect(victim, arena.spectator());

        if (killer != null && !killer.equals(victim) && rosterIds.contains(killer.getUniqueId())) {
            UUID killerId = killer.getUniqueId();
            boolean bounty = standings.recordKill(killerId, victimId);
            if (isFighting(killer)) {
                double heal =
                        bounty ? RoundsBalance.BOUNTY_KILL_HEAL : RoundsBalance.BASE_KILL_HEAL;
                grantKillHeal(killer, heal);
                weapons.onKill(killer, victim);
            }
            services.messages()
                    .broadcast(
                            I18n.tr(
                                            "rounds.round.eliminated",
                                            Component.text(nameOf(victimId), NamedTextColor.RED),
                                            Component.text(nameOf(killerId), NamedTextColor.GOLD))
                                    .color(NamedTextColor.GRAY));
            if (bounty) {
                services.messages()
                        .broadcast(
                                I18n.tr(
                                                "rounds.round.bounty_claimed",
                                                Component.text(
                                                        nameOf(killerId), NamedTextColor.GOLD),
                                                Component.text(
                                                        nameOf(victimId), NamedTextColor.RED))
                                        .color(NamedTextColor.YELLOW));
                killer.playSound(
                        killer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.3f);
            }
        } else {
            services.messages()
                    .broadcast(
                            I18n.tr(
                                            "rounds.round.eliminated_env",
                                            Component.text(nameOf(victimId), NamedTextColor.RED))
                                    .color(NamedTextColor.GRAY));
        }

        bloodMeta.onElimination(victim, deathLoc, killer);
        elementalStance.onDeathNearby(victim, deathLoc, wasBurning, wasPoisoned, wasSlowed, killer);

        int alive = standings.aliveCount();
        boolean endedByElim = services.isTest() ? alive <= 0 : alive <= 1;
        if (endedByElim && !roundFinishPending) {
            scheduleRoundFinish();
        }
    }

    private void scheduleRoundFinish() {
        if (closed || phase != Phase.FIGHT || roundFinishPending) return;
        roundFinishPending = true;
        BukkitTask finishTask =
                Bukkit.getScheduler()
                        .runTaskLater(
                                services.plugin(),
                                () -> {
                                    roundFinishPending = false;
                                    if (!closed && phase == Phase.FIGHT) {
                                        finishRound();
                                    }
                                },
                                40L);
        trackTask(finishTask);
    }

    // ── Damage Pipeline ───────────────────────────────────────────────────────

    @Override
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (closed || phase != Phase.FIGHT || !isFighting(victim)) {
            event.setCancelled(true);
            return;
        }

        Player attacker = resolveAttacker(event.getDamager());

        if (inProcDamage) {
            if (victim.getHealth() - event.getFinalDamage() <= 0.0) {
                Player killer =
                        (attacker != null && !attacker.equals(victim))
                                ? attacker
                                : lastRecentAttacker(state(victim.getUniqueId()), nowMs());
                if (bloodMeta.tryCheatDeath(victim, killer)) {
                    event.setCancelled(true);
                    return;
                }
                lastProcFinalDamage = event.getFinalDamage();
                event.setCancelled(true);
                eliminate(victim, killer);
                return;
            }
            lastProcFinalDamage = event.getFinalDamage();
            return;
        }

        if (event.getDamager() instanceof TNTPrimed) {
            // TNT damage is handled via custom explosion handler in RoundsWeaponPack.
            event.setCancelled(true);
            return;
        }

        if (event.getDamager() instanceof SmallFireball fireball
                && fireball.getPersistentDataContainer()
                        .has(rouletteFireballKey, PersistentDataType.BYTE)) {
            // Roulette fireball damage & ignite are handled in onProjectileHit.
            event.setCancelled(true);
            return;
        }

        if (event.getDamager() instanceof WindCharge) {
            if (attacker != null && isFighting(attacker)) {
                event.setDamage(0.0);
                if (!attacker.equals(victim)) {
                    state(attacker.getUniqueId()).lastCombatActivityMs = nowMs();
                    state(victim.getUniqueId()).lastCombatActivityMs = nowMs();
                }
            } else {
                event.setCancelled(true);
            }
            return;
        }

        if (event.getDamager() instanceof EvokerFangs) {
            // W_FANG_STAFF deals custom 5.5 ability damage in RoundsWeaponPack.
            event.setCancelled(true);
            return;
        }

        if (event.getDamager() instanceof Projectile p
                && (RoundsWeaponPack.isCryoOrb(p)
                        || RoundsWeaponPack.isWebCocoon(p)
                        || RoundsWeaponPack.isShotgunPellet(p))) {
            event.setCancelled(true);
            return;
        }

        if (attacker == null || attacker.equals(victim) || !isFighting(attacker)) {
            event.setCancelled(true);
            return;
        }

        long now = nowMs();
        RoundsFighterState victimState = state(victim.getUniqueId());
        RoundsFighterState attackerState = state(attacker.getUniqueId());
        if (victimState.invulnerableNoAttack(now) || attackerState.invulnerableNoAttack(now)) {
            event.setCancelled(true);
            return;
        }

        attackerState.lastCombatActivityMs = now;
        victimState.lastCombatActivityMs = now;
        victimState.recordDamager(attacker.getUniqueId(), now);

        boolean parried = elementalStance.onIncomingAttack(victim, attacker, event);
        boolean melee = event.getDamager() instanceof Player;
        Projectile proj = event.getDamager() instanceof Projectile p ? p : null;
        boolean projectile = proj != null;
        boolean isCrit =
                melee
                        ? event.isCritical()
                        : (proj instanceof AbstractArrow arrow && arrow.isCritical());

        boolean vanillaBlocked =
                victim.isBlocking()
                        && !victimState.isShieldBroken(now)
                        && !(proj instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0)
                        && isFrontalBlock(victim, event.getDamager());

        double baseDamage = event.getDamage();
        if (melee && isCrit) {
            baseDamage *= RoundsBalance.MELEE_CRIT_SCALE;
        }
        String damageType = projectile ? "projectile" : "melee";
        double distance =
                attacker.getWorld().equals(victim.getWorld())
                        ? attacker.getLocation().distance(victim.getLocation())
                        : 0.0;
        HitCalculation hit =
                new HitCalculation(
                        attacker, victim, baseDamage, damageType, melee, projectile, distance);
        hit.isCrit = isCrit;

        boolean victimHadStatusBeforeHit = elementalStance.hasHostileStatus(victim, now);
        double shotDistance =
                projectile ? weapons.shotDistance(proj, attacker, victim, distance) : distance;
        float bowForce = projectile ? weapons.forceOfProjectile(proj) : 1.0f;

        weapons.onAttackModifiers(hit, event);
        airPhysics.onAttackModifiers(hit, proj);
        elementalStance.onAttackModifiers(
                hit, proj, hit.isCrit, bowForce, victimHadStatusBeforeHit, shotDistance);
        bloodMeta.onAttackModifiers(hit);

        double rawDmg =
                RoundsBalance.computeHitDamage(
                        hit.baseDamage, hit.multiplier, hit.weaponBonus, hit.flatBonus);
        boolean sideShot = projectile && RoundsAirbornePhysics.isSideShot(proj);
        if (sideShot) {
            rawDmg *= RoundsAirbornePhysics.SIDE_SHOT_DAMAGE_FACTOR;
        }

        if (vanillaBlocked) {
            boolean isAxe =
                    melee
                            && attacker.getInventory()
                                    .getItemInMainHand()
                                    .getType()
                                    .name()
                                    .endsWith("_AXE");
            boolean hasPierce = hasCard(attacker.getUniqueId(), RoundsCard.PHY_PIERCE_SHOT);
            double incomingBlockDmg = Math.max(0.0, hit.baseDamage + hit.weaponBonus);
            weapons.onShieldBlock(victim, attacker, incomingBlockDmg, isAxe, hasPierce);
            boolean broke = victimState.isShieldBroken(now) || hit.shieldBreak;
            if (broke) {
                victim.clearActiveItem();
                if (!victimState.isShieldBroken(now)) {
                    victim.setCooldown(Material.SHIELD, 40);
                }
                event.setCancelled(true);
                dealAbilityDamage(attacker, victim, rawDmg * 0.65, hit.damageType, false);
            }
            return;
        }

        if (parried) {
            rawDmg *= RoundsElementalStance.parryDamageFactor();
        }
        double dmg = rawDmg * bloodMeta.incomingDamageMultiplier(victim, hit.damageType);
        if (hit.armorIgnoreFraction > 0.0) {
            double frac = Math.clamp(hit.armorIgnoreFraction, 0.0, 1.0);
            AttributeInstance armorAttr = victim.getAttribute(Attribute.ARMOR);
            double armor = armorAttr != null ? armorAttr.getValue() : 0.0;
            double extra = Math.min(4.0, dmg * Math.min(0.50, armor * 0.03) * frac);
            dmg += extra;
        }
        double finalDmg = attackerState.applyBurstCap(victim.getUniqueId(), now, dmg);

        event.setDamage(finalDmg);

        double dealt = event.getFinalDamage();
        standings.recordDamage(attacker.getUniqueId(), dealt);

        if (victim.getHealth() - dealt <= 0.0) {
            if (bloodMeta.tryCheatDeath(victim, attacker)) {
                event.setCancelled(true);
                return;
            }
            event.setCancelled(true);
            eliminate(victim, attacker);
            return;
        }

        boolean isCryoOrb = RoundsWeaponPack.isCryoOrb(proj);
        boolean isFlameBow = RoundsWeaponPack.isFlameArrow(proj);
        boolean fullMeleeSwing = melee && RoundsWeaponPack.isFullMeleeSwing(attacker);
        double weaponBaseDmg = (melee && hit.isCrit) ? (hit.baseDamage / 1.25) : hit.baseDamage;
        double kbMult = RoundsBalance.clampKnockback(hit.knockbackMultiplier);
        if (kbMult > 0.0) {
            tagKnockback(victim, attacker, 0.45 * kbMult);
        }

        BukkitTask postTask =
                Bukkit.getScheduler()
                        .runTask(
                                services.plugin(),
                                () -> {
                                    if (closed || phase != Phase.FIGHT || roundFinishPending)
                                        return;
                                    if (Math.abs(kbMult - 1.0) > 0.05 && isFighting(victim)) {
                                        Vector v = victim.getVelocity();
                                        victim.setVelocity(
                                                new Vector(
                                                        v.getX() * kbMult,
                                                        v.getY(),
                                                        v.getZ() * kbMult));
                                    }
                                    if (!isFighting(attacker) || !isFighting(victim)) return;

                                    if (hasCard(victim.getUniqueId(), RoundsCard.BLD_ADRENALINE)) {
                                        airPhysics.refreshAttributes(victim);
                                    }

                                    if (!sideShot) {
                                        weapons.onPostHit(
                                                attacker,
                                                victim,
                                                hit,
                                                proj,
                                                fullMeleeSwing,
                                                bowForce);
                                    }
                                    airPhysics.onPostHit(
                                            attacker, victim, melee, hit.isCrit, false, sideShot);
                                    elementalStance.onPostHit(
                                            attacker,
                                            victim,
                                            melee,
                                            projectile,
                                            hit.isCrit,
                                            isCryoOrb,
                                            isFlameBow,
                                            bowForce,
                                            fullMeleeSwing,
                                            weaponBaseDmg,
                                            proj);
                                    if (!sideShot) {
                                        bloodMeta.onPostHit(attacker, victim);
                                    }
                                    bloodMeta.onDamagedByEnemy(
                                            victim, attacker, dealt, hit.damageType, melee);
                                    airPhysics.onDamaged(victim, attacker);

                                    if (dealt >= 5.0) {
                                        elementalStance.onMobilityOrBigHit(victim);
                                    }
                                });
        trackTask(postTask);
    }

    @Override
    public void onEntityDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent) return;
        if (!(event.getEntity() instanceof Player victim)) return;
        if (closed || phase != Phase.FIGHT || !isFighting(victim)) {
            event.setCancelled(true);
            return;
        }

        if (inProcDamage) {
            if (victim.getHealth() - event.getFinalDamage() <= 0.0) {
                Player lastAtt = lastRecentAttacker(state(victim.getUniqueId()), nowMs());
                if (bloodMeta.tryCheatDeath(victim, lastAtt)) {
                    event.setCancelled(true);
                    return;
                }
                lastProcFinalDamage = event.getFinalDamage();
                event.setCancelled(true);
                eliminate(victim, lastAtt);
                return;
            }
            lastProcFinalDamage = event.getFinalDamage();
            return;
        }

        long now = nowMs();
        RoundsFighterState victimState = state(victim.getUniqueId());
        if (victimState.invulnerableNoAttack(now)) {
            event.setCancelled(true);
            return;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            airPhysics.onFallDamage(victim);
            return;
        }

        if (elementalStance.onEnvironmentalDamage(victim, event)) return;

        EntityDamageEvent.DamageCause cause = event.getCause();
        double mult = bloodMeta.incomingDamageMultiplier(victim, causeTag(cause));
        if (Math.abs(mult - 1.0) > 1e-6) {
            event.setDamage(event.getDamage() * mult);
        }

        if (cause != EntityDamageEvent.DamageCause.FIRE
                && cause != EntityDamageEvent.DamageCause.FIRE_TICK
                && cause != EntityDamageEvent.DamageCause.POISON
                && cause != EntityDamageEvent.DamageCause.WITHER) {
            bloodMeta.onSelfNonDotHit(victim, event.getFinalDamage());
        }

        if (victim.getHealth() - event.getFinalDamage() <= 0.0) {
            Player lastAtt = lastRecentAttacker(victimState, now);
            if (bloodMeta.tryCheatDeath(victim, lastAtt)) {
                event.setCancelled(true);
                return;
            }
            event.setCancelled(true);
            eliminate(victim, lastAtt);
            return;
        }

        if (hasCard(victim.getUniqueId(), RoundsCard.BLD_ADRENALINE)) {
            BukkitTask task =
                    Bukkit.getScheduler()
                            .runTask(
                                    services.plugin(),
                                    () -> {
                                        if (!closed && phase == Phase.FIGHT && isFighting(victim)) {
                                            airPhysics.refreshAttributes(victim);
                                        }
                                    });
            trackTask(task);
        }
    }

    // ── Bukkit & GameSession Event Hooks ──────────────────────────────────────

    @EventHandler
    void onPlayerFish(PlayerFishEvent event) {
        if (closed || phase != Phase.FIGHT) return;
        if (isFighting(event.getPlayer())) {
            weapons.onFish(event);
        }
    }

    @EventHandler
    void onPlayerToggleFlight(PlayerToggleFlightEvent event) {
        if (closed || phase != Phase.FIGHT) return;
        Player player = event.getPlayer();
        if (isFighting(player) && player.getGameMode() == GameMode.SURVIVAL) {
            event.setCancelled(true);
            airPhysics.onToggleFlight(player);
        }
    }

    @EventHandler
    void onPlayerToggleSneak(PlayerToggleSneakEvent event) {
        if (closed || phase != Phase.FIGHT) return;
        Player p = event.getPlayer();
        if (!isFighting(p)) return;
        if (!event.isSneaking()) {
            airPhysics.onToggleSneak(p, false);
            elementalStance.onSneakToggle(p, false);
            return;
        }
        double h = arena.heightAboveGround(p.getLocation());
        if (h <= 0.35) {
            elementalStance.onSneakToggle(p, true);
            if (hasCard(p.getUniqueId(), RoundsCard.POS_CRAB_STANCE)) {
                airPhysics.refreshAttributes(p);
            }
        } else {
            airPhysics.onSneakInAir(p);
        }
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (closed) return;
        Player player = event.getPlayer();
        if (!rosterIds.contains(player.getUniqueId())) return;
        if (phase == Phase.STARTER_DRAFT || phase == Phase.BETWEEN_DRAFT) {
            if (event.getAction().isRightClick()
                    && event.getItem() != null
                    && event.getItem().getType() == Material.NETHER_STAR) {
                event.setCancelled(true);
                openDraftMenu(player);
            }
            return;
        }
        if (phase != Phase.FIGHT || !isFighting(player)) {
            event.setCancelled(true);
            return;
        }
        ItemStack item = event.getItem();
        if (event.getAction().isRightClick()
                && item != null
                && item.getType() == Material.FIRE_CHARGE
                && bloodMeta.isRouletteItem(item)) {
            event.setCancelled(true);
            int nextAmount = item.getAmount() - 1;
            if (event.getHand() == EquipmentSlot.OFF_HAND) {
                if (nextAmount <= 0) {
                    player.getInventory().setItemInOffHand(null);
                } else {
                    item.setAmount(nextAmount);
                    player.getInventory().setItemInOffHand(item);
                }
            } else {
                if (nextAmount <= 0) {
                    player.getInventory().setItemInMainHand(null);
                } else {
                    item.setAmount(nextAmount);
                    player.getInventory().setItemInMainHand(item);
                }
            }
            SmallFireball fireball = player.launchProjectile(SmallFireball.class);
            fireball.setIsIncendiary(false);
            fireball.setYield(0.0f);
            fireball.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(1.4));
            fireball.getPersistentDataContainer()
                    .set(rouletteFireballKey, PersistentDataType.BYTE, (byte) 1);
            trackEntity(fireball);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.9f, 1.1f);
            return;
        }
        weapons.onInteract(player, event);
    }

    @Override
    public void onInventoryClick(InventoryClickEvent event) {
        if (closed || !(event.getWhoClicked() instanceof Player p)) return;
        if (!rosterIds.contains(p.getUniqueId())) return;

        if (draftMenu != null && draftMenu.owns(event.getView().getTopInventory())) {
            event.setCancelled(true);
            if (phase != Phase.STARTER_DRAFT && phase != Phase.BETWEEN_DRAFT) return;
            if (event.getClickedInventory() != event.getView().getTopInventory()) return;

            RoundsDraftMenu.ClickResult res =
                    draftMenu.inspectClick(event.getView().getTopInventory(), p, event.getSlot());
            UUID id = p.getUniqueId();

            if (phase == Phase.BETWEEN_DRAFT) {
                if (res.action() == RoundsDraftMenu.Action.PICK) {
                    RoundsCard chosen = draft.pickShared(id, res.choiceIndex());
                    if (chosen != null) {
                        services.messages()
                                .broadcast(
                                        I18n.tr(
                                                        "rounds.draft.shared_picked",
                                                        Component.text(
                                                                nameOf(id), NamedTextColor.GOLD),
                                                        chosen.title())
                                                .color(NamedTextColor.AQUA));
                        p.sendMessage(
                                Component.text("  ", NamedTextColor.DARK_GRAY)
                                        .append(chosen.description().color(NamedTextColor.GRAY)));
                        for (Player online : services.participants().onlinePlayers()) {
                            online.playSound(
                                    online.getLocation(),
                                    Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                                    0.8f,
                                    1.3f);
                        }
                        RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
                        BukkitTask task =
                                Bukkit.getScheduler()
                                        .runTask(
                                                services.plugin(),
                                                () -> {
                                                    if (closed || phase != Phase.BETWEEN_DRAFT)
                                                        return;
                                                    skipOfflineSharedPickers(null);
                                                    if (shared == null || shared.isDone()) {
                                                        closeDraftMenus();
                                                        startCountdown();
                                                    } else {
                                                        phaseSecondsLeft =
                                                                RoundsBalance
                                                                        .SHARED_DRAFT_TURN_SECONDS;
                                                        openSharedDraftForAll();
                                                        announceSharedTurn(shared);
                                                        updateHud();
                                                    }
                                                });
                        trackTask(task);
                    }
                }
                return;
            }

            boolean underdog = standings.isUnderdog(id);
            boolean topHalf = standings.isTopHalf(id);

            if (res.action() == RoundsDraftMenu.Action.PICK) {
                RoundsCard chosen = draft.pick(id, res.choiceIndex(), underdog, topHalf);
                if (chosen != null) {
                    p.sendMessage(
                            services.messages()
                                    .prefixed(I18n.tr("rounds.draft.picked", chosen.title())));
                    p.sendMessage(
                            Component.text("  ", NamedTextColor.DARK_GRAY)
                                    .append(chosen.description().color(NamedTextColor.GRAY)));
                    p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
                    RoundsDraftEngine.DraftState ds = draft.state(id);
                    boolean playerDone = ds == null || ds.done();
                    if (playerDone) {
                        p.sendMessage(
                                services.messages()
                                        .prefixed(
                                                I18n.tr("rounds.draft.done")
                                                        .color(NamedTextColor.GREEN)));
                    }
                    boolean allDone = draft.allDone(onlineRosterIds());
                    BukkitTask task =
                            Bukkit.getScheduler()
                                    .runTask(
                                            services.plugin(),
                                            () -> {
                                                if (closed) return;
                                                if (allDone) {
                                                    if (phase == Phase.STARTER_DRAFT) {
                                                        autoFinishDrafts();
                                                        startCountdown();
                                                    }
                                                    return;
                                                }
                                                if (!p.isOnline()) return;
                                                if (!playerDone) {
                                                    openDraftMenu(p);
                                                } else {
                                                    draftMenu.close(p);
                                                }
                                            });
                    trackTask(task);
                }
            }
            return;
        }

        if (phase != Phase.FIGHT || event.getSlotType() == InventoryType.SlotType.ARMOR) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onInventoryDrag(InventoryDragEvent event) {
        if (closed) return;
        if ((draftMenu != null && draftMenu.owns(event.getView().getTopInventory()))
                || phase != Phase.FIGHT) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onPlayerMove(PlayerMoveEvent event) {
        if (closed) return;
        Player p = event.getPlayer();
        UUID id = p.getUniqueId();
        if (!rosterIds.contains(id)) return;

        if ((phase == Phase.STARTER_DRAFT || phase == Phase.BETWEEN_DRAFT)
                && p.getGameMode() == GameMode.ADVENTURE) {
            lockToSpawnAnchor(event, draftAnchorFor(id));
            return;
        }

        if (phase == Phase.COUNTDOWN && standings.isAlive(id)) {
            lockToSpawnAnchor(event, spawnAnchors.getOrDefault(id, event.getFrom()));
        }
    }

    private static void lockToSpawnAnchor(PlayerMoveEvent event, Location anchor) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (anchor.getWorld() != null && !anchor.getWorld().equals(to.getWorld())) {
            Location locked = anchor.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
            return;
        }
        if (from.getX() != to.getX()
                || from.getZ() != to.getZ()
                || Math.abs(to.getX() - anchor.getX()) > 0.05
                || Math.abs(to.getZ() - anchor.getZ()) > 0.05) {
            Location locked = from.clone();
            locked.setX(anchor.getX());
            locked.setZ(anchor.getZ());
            locked.setY(to.getY());
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
        }
    }

    @Override
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (!internalTeleport
                && event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                && world != null
                && world.equals(event.getFrom().getWorld())) {
            Player player = event.getPlayer();
            boolean allowRoulette = roulettePearlTeleporters.remove(player.getUniqueId());
            if (!closed
                    && phase == Phase.FIGHT
                    && isFighting(player)
                    && (hasCard(player.getUniqueId(), RoundsCard.W_VOID_PEARLS) || allowRoulette)) {
                if (arena != null && event.getTo() != null) {
                    event.setTo(arena.safeLocationInBorder(event.getTo()));
                }
                onMobilityTrigger(player);
                return;
            }
            event.setCancelled(true);
        }
    }

    @Override
    public void onEntityShootBow(EntityShootBowEvent event) {
        if (closed || phase != Phase.FIGHT) {
            if (event.getEntity() instanceof Player p && rosterIds.contains(p.getUniqueId())) {
                event.setCancelled(true);
            }
            return;
        }
        if (event.getEntity() instanceof Player p && isFighting(p)) {
            weapons.onShootBow(event);
            if (event.getProjectile() != null) {
                projBowForce.put(event.getProjectile().getUniqueId(), event.getForce());
            }
        }
    }

    @Override
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Projectile proj = event.getEntity();
        if (!(proj.getShooter() instanceof Player shooter)
                || !rosterIds.contains(shooter.getUniqueId())) {
            return;
        }
        if (closed || phase != Phase.FIGHT || !isFighting(shooter)) {
            event.setCancelled(true);
            return;
        }
        if (RoundsAirbornePhysics.isDerivedProjectile(proj)) {
            trackEntity(proj);
            return;
        }
        weapons.onProjectileLaunch(event);
        if (event.isCancelled()) return;

        if (proj instanceof EnderPearl pearl) {
            ItemStack main = shooter.getInventory().getItemInMainHand();
            ItemStack off = shooter.getInventory().getItemInOffHand();
            if (bloodMeta.isRouletteItem(pearl.getItem())
                    || (main.getType() == Material.ENDER_PEARL && bloodMeta.isRouletteItem(main))
                    || (off.getType() == Material.ENDER_PEARL && bloodMeta.isRouletteItem(off))) {
                roulettePearls.add(proj.getUniqueId());
            }
        }

        Float recorded = projBowForce.get(proj.getUniqueId());
        float force = recorded != null ? recorded : weapons.forceOfProjectile(proj);
        boolean sideShot = RoundsAirbornePhysics.isSideShot(proj);
        airPhysics.onProjectileShoot(shooter, proj, force, sideShot);
        trackEntity(proj);
    }

    @Override
    public void onProjectileHit(ProjectileHitEvent event) {
        if (closed || phase != Phase.FIGHT) return;
        Projectile proj = event.getEntity();
        if (world == null || !world.equals(proj.getWorld())) return;

        if (proj.getPersistentDataContainer().has(rouletteFireballKey, PersistentDataType.BYTE)) {
            Location impact =
                    event.getHitEntity() != null
                            ? event.getHitEntity().getLocation()
                            : (event.getHitBlock() != null
                                    ? event.getHitBlock().getLocation().add(0.5, 0.5, 0.5)
                                    : proj.getLocation());
            World w = impact.getWorld();
            if (w != null) {
                w.spawnParticle(Particle.FLAME, impact, 18, 0.7, 0.4, 0.7, 0.06);
                w.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
                Player shooter = proj.getShooter() instanceof Player p && isFighting(p) ? p : null;
                double radiusSq = 2.2 * 2.2;
                for (Player target : aliveFighters()) {
                    if (shooter != null && target.equals(shooter)) continue;
                    if (!target.getWorld().equals(w)) continue;
                    if (target.getLocation().distanceSquared(impact) <= radiusSq) {
                        target.setFireTicks(Math.max(target.getFireTicks(), 40));
                        dealAbilityDamage(shooter, target, 3.0, "fire", false);
                    }
                }
            }
            proj.remove();
            return;
        }

        if (proj instanceof EnderPearl && roulettePearls.remove(proj.getUniqueId())) {
            if (proj.getShooter() instanceof Player shooter && isFighting(shooter)) {
                roulettePearlTeleporters.add(shooter.getUniqueId());
            }
        }

        boolean handledByPhysics = airPhysics.onProjectileHit(event);
        if (handledByPhysics) return;
        weapons.onProjectileHit(event);
        if (proj.getShooter() instanceof Player shooter && isFighting(shooter)) {
            weapons.handleEnderShotLanding(shooter, proj, event);
        }

        if (event.getHitBlock() != null
                && event.getHitEntity() == null
                && proj.getShooter() instanceof Player shooter
                && isFighting(shooter)) {
            boolean sideShot =
                    proj.getPersistentDataContainer()
                            .has(RoundsAirbornePhysics.KEY_MULTISHOT_SIDE, PersistentDataType.BYTE);
            boolean isCryoOrb = RoundsWeaponPack.isCryoOrb(proj);
            Float recorded = projBowForce.remove(proj.getUniqueId());
            float force = recorded != null ? recorded : 1.0f;
            Location hitLoc = event.getHitBlock().getLocation().add(0.5, 0.5, 0.5);
            elementalStance.onProjectileMiss(shooter, hitLoc, proj, sideShot, isCryoOrb, force);
            if (proj instanceof AbstractArrow && !(proj instanceof Trident)) {
                proj.remove();
            }
        }
    }

    @Override
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!closed && weapons != null) {
            weapons.onEntityExplode(event);
        }
        event.blockList().clear();
    }

    @Override
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().clear();
    }

    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        if (closed || phase != Phase.FIGHT || !isFighting(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlockPlaced();
        if (block.getType() == Material.COBWEB
                && bloodMeta.isRouletteItem(event.getItemInHand())
                && arena.canPlace(block)) {
            block.setBlockData(event.getBlockReplacedState().getBlockData(), false);
            arena.addTempBlock(block, Material.COBWEB, nowMs() + 4_000L);
            return;
        }
        if (!block.getType().name().endsWith("_WOOL") || !arena.canPlace(block)) {
            event.setCancelled(true);
            return;
        }
        UUID id = event.getPlayer().getUniqueId();
        arena.trackWool(block, id, nowMs(), hasCard(id, RoundsCard.PHY_MINE_WOOL));
        onLastPlacedWool(event.getPlayer(), block.getLocation());
    }

    @Override
    public void onBlockBreak(BlockBreakEvent event) {
        if (closed || phase != Phase.FIGHT || !isFighting(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        RoundsArena.PlacedWool wool = arena.placedWool(block);
        if (wool != null) {
            event.setDropItems(false);
            arena.removeWool(wool.pos());
            Player breaker = event.getPlayer();
            UUID breakerId = breaker.getUniqueId();
            boolean enemyWool = wool.owner() != null && !wool.owner().equals(breakerId);
            if (wool.armedMine() && enemyWool) {
                Location center = block.getLocation().add(0.5, 0.5, 0.5);
                world.spawnParticle(Particle.EXPLOSION, center, 1, 0.1, 0.1, 0.1, 0.0);
                world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);
                Player mineOwner = player(wool.owner());
                Player attacker = mineOwner != null && isFighting(mineOwner) ? mineOwner : null;
                dealAbilityDamage(attacker, breaker, 3.5, "explosion", false);
            }
            long now = nowMs();
            RoundsFighterState breakerState = state(breakerId);
            if (enemyWool
                    && isFighting(breaker)
                    && hasCard(breakerId, RoundsCard.PHY_BREAKER)
                    && breakerState.isReady(RoundsCard.PHY_BREAKER, now)) {
                breakerState.setCooldown(
                        RoundsCard.PHY_BREAKER, now, 3_000L, playerCdr(breakerId), false);
                breaker.addPotionEffect(
                        new PotionEffect(PotionEffectType.SPEED, 30, 1, false, true));
                grantAbsorption(breaker, 1.5, 60);
                onConditionalProc(breaker, RoundsCard.PHY_BREAKER);
            }
            return;
        }
        if (block.getType() == Material.COBWEB) {
            event.setDropItems(false);
            return;
        }
        event.setCancelled(true);
    }

    @Override
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (closed
                || phase != Phase.FIGHT
                || !(event.getEntity() instanceof Player player)
                || !isFighting(player)) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onEntityRegainHealth(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (event.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED) return;
        if (closed || phase != Phase.FIGHT || !isFighting(p)) {
            event.setCancelled(true);
            return;
        }
        long now = nowMs();
        RoundsFighterState st = state(p.getUniqueId());
        double req = event.getAmount();
        if (st.hasAntiHeal(now)) {
            req *= RoundsBalance.ANTI_HEAL_MULT;
        }
        double missing = Math.max(0.0, maxHealth(p) - p.getHealth());
        req = Math.min(req, missing);
        double granted = st.applySatiatedCap(now, req);
        if (granted <= 1e-6) {
            event.setCancelled(true);
        } else {
            event.setAmount(granted);
            if (hasCard(p.getUniqueId(), RoundsCard.BLD_ADRENALINE)) {
                BukkitTask task =
                        Bukkit.getScheduler()
                                .runTask(
                                        services.plugin(),
                                        () -> {
                                            if (!closed && phase == Phase.FIGHT && isFighting(p)) {
                                                airPhysics.refreshAttributes(p);
                                            }
                                        });
                trackTask(task);
            }
        }
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onCraftItem(CraftItemEvent event) {
        event.setCancelled(true);
    }

    @Override
    public void onPickupItem(EntityPickupItemEvent event) {
        if (event.getItem()
                .getPersistentDataContainer()
                .has(supplyDropKey, PersistentDataType.BYTE)) {
            event.setCancelled(true);
            if (!closed
                    && phase == Phase.FIGHT
                    && event.getEntity() instanceof Player p
                    && isFighting(p)) {
                event.getItem().remove();
                grantHeal(p, 3.0);
                grantAbsorption(p, 2.0, 160);
                p.addPotionEffect(
                        new PotionEffect(PotionEffectType.SPEED, 80, 1, true, false, true));
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
                p.getWorld()
                        .spawnParticle(
                                Particle.TOTEM_OF_UNDYING,
                                p.getLocation().add(0.0, 1.0, 0.0),
                                12,
                                0.3,
                                0.4,
                                0.3,
                                0.08);
            }
            return;
        }
        event.setCancelled(true);
    }

    @Override
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (phase != Phase.FIGHT || !isFighting(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onItemHeld(PlayerItemHeldEvent event) {
        if (!closed && phase == Phase.FIGHT && isFighting(event.getPlayer())) {
            bloodMeta.onWeaponSwitch(event.getPlayer());
        }
    }

    @Override
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        if (!rosterIds.contains(p.getUniqueId())) return;
        event.deathMessage(null);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        if (!closed && phase == Phase.FIGHT && standings.isAlive(p.getUniqueId())) {
            Player killer = p.getKiller();
            if (killer == null) {
                killer = lastRecentAttacker(state(p.getUniqueId()), nowMs());
            }
            final Player credited = killer;
            BukkitTask task =
                    Bukkit.getScheduler()
                            .runTask(
                                    services.plugin(),
                                    () -> {
                                        if (p.isDead()) p.spigot().respawn();
                                        eliminate(p, credited);
                                    });
            trackTask(task);
        }
    }

    @Override
    public void onParticipantQuit(Player player) {
        if (closed || player == null) return;
        UUID id = player.getUniqueId();
        if (draftMenu != null) {
            draftMenu.close(player);
        }
        if (airPhysics != null) {
            airPhysics.clearAttributes(player);
        }
        unmaskEquipment(player);
        player.setInvulnerable(false);
        if (player.getGameMode() != GameMode.SPECTATOR) {
            player.setFlying(false);
        }
        player.setAllowFlight(false);

        if (phase == Phase.FIGHT && standings != null && standings.isAlive(id)) {
            Player killer = lastRecentAttacker(state(id), nowMs());
            eliminate(player, killer);
        } else if (phase == Phase.COUNTDOWN && standings != null && standings.isAlive(id)) {
            standings.recordElimination(id);
            player.getInventory().clear();
            player.setGameMode(GameMode.SPECTATOR);
            int alive = standings.aliveCount();
            boolean endedByElim = services.isTest() ? alive <= 0 : alive <= 1;
            if (endedByElim) {
                phase = Phase.FIGHT;
                if (!roundFinishPending) {
                    finishRound();
                }
            }
        } else if (phase == Phase.STARTER_DRAFT) {
            List<UUID> online = onlineRosterIdsExcluding(id);
            if (!online.isEmpty() && draft.allDone(online)) {
                autoFinishDrafts();
                startCountdown();
            }
        } else if (phase == Phase.BETWEEN_DRAFT) {
            handleSharedDraftDisconnect(id);
        }
    }

    @Override
    public void onParticipantLeave(Player player) {
        if (closed || player == null) return;
        UUID id = player.getUniqueId();
        rosterIds.remove(id);
        activeDraftPlayers.remove(id);
        if (draftMenu != null) {
            draftMenu.close(player);
        }
        if (airPhysics != null) {
            airPhysics.clearAttributes(player);
        }
        unmaskEquipment(player);
        player.setInvulnerable(false);
        if (player.getGameMode() != GameMode.SPECTATOR) {
            player.setFlying(false);
        }
        player.setAllowFlight(false);

        if (services.participants().isEmpty()) {
            services.session().endGame(EndReason.ALL_PLAYERS_LEFT);
            return;
        }

        if (phase == Phase.FIGHT && standings != null && standings.isAlive(id)) {
            Player killer = lastRecentAttacker(state(id), nowMs());
            eliminate(player, killer);
        } else if (phase == Phase.COUNTDOWN && standings != null && standings.isAlive(id)) {
            standings.recordElimination(id);
            player.getInventory().clear();
            player.setGameMode(GameMode.SPECTATOR);
            int alive = standings.aliveCount();
            boolean endedByElim = services.isTest() ? alive <= 0 : alive <= 1;
            if (endedByElim) {
                phase = Phase.FIGHT;
                if (!roundFinishPending) {
                    finishRound();
                }
            }
        } else if (phase == Phase.STARTER_DRAFT) {
            List<UUID> online = onlineRosterIdsExcluding(id);
            if (!online.isEmpty() && draft.allDone(online)) {
                autoFinishDrafts();
                startCountdown();
            }
        } else if (phase == Phase.BETWEEN_DRAFT) {
            handleSharedDraftDisconnect(id);
        }
    }

    @Override
    public void onParticipantRejoin(Player player) {
        if (closed || player == null) return;
        UUID id = player.getUniqueId();
        services.bossBars().sync(player);
        if (phase == Phase.BETWEEN_DRAFT && rosterIds.contains(id)) {
            RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
            if (shared != null && !shared.isDone()) {
                activeDraftPlayers.add(id);
                Location anchor = draftAnchorFor(id);
                resetForRound(player, GameMode.ADVENTURE);
                player.setAllowFlight(false);
                player.setFlying(false);
                player.setInvulnerable(true);
                teleportDirect(player, anchor);
                player.getInventory().setItem(4, draftMenu.openerItem(player));
                player.getInventory().setHeldItemSlot(4);
                openDraftMenu(player);
                updateHud();
                return;
            }
        } else if (phase == Phase.STARTER_DRAFT && rosterIds.contains(id)) {
            if (!activeDraftPlayers.contains(id)) {
                activeDraftPlayers.add(id);
                draft.beginStarterDraft(List.of(id));
            }
            RoundsDraftEngine.DraftState ds = draft.state(id);
            if (ds != null && !ds.done()) {
                Location anchor = draftAnchorFor(id);
                resetForRound(player, GameMode.ADVENTURE);
                player.setAllowFlight(false);
                player.setFlying(false);
                player.setInvulnerable(true);
                teleportDirect(player, anchor);
                player.getInventory().setItem(4, draftMenu.openerItem(player));
                player.getInventory().setHeldItemSlot(4);
                openDraftMenu(player);
                updateHud();
                return;
            }
        }
        resetForRound(player, GameMode.SPECTATOR);
        if (arena != null) {
            teleportDirect(player, arena.spectator());
        }
        updateHud();
    }

    // ── GameSession Metadata ──────────────────────────────────────────────────

    @Override
    public boolean isInGame(Player player) {
        if (player == null || closed) return false;
        UUID id = player.getUniqueId();
        if (!rosterIds.contains(id)) return false;
        return switch (phase) {
            case STARTER_DRAFT, BETWEEN_DRAFT -> true;
            case COUNTDOWN, FIGHT -> standings != null && standings.isAlive(id);
            case ROUND_RESULT, DONE -> false;
        };
    }

    @Override
    public boolean allowLateJoin() {
        return false;
    }

    @Override
    public boolean returnToLobbyAfterGame() {
        return true;
    }

    @Override
    public Location spectatorLocation(Player viewer) {
        return arena != null ? arena.spectator() : null;
    }

    @Override
    public List<Component> summary() {
        return summaryLines;
    }

    @Override
    public Component globalResult() {
        return globalResultLine;
    }

    // ── RoundsCombatContext ───────────────────────────────────────────────────

    @Override
    public Plugin plugin() {
        return services.plugin();
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public RoundsArena arena() {
        return arena;
    }

    @Override
    public RoundsMode mode() {
        return mode;
    }

    @Override
    public RoundsMutator activeMutator() {
        return activeMutator;
    }

    @Override
    public Random random() {
        return random;
    }

    @Override
    public long nowMs() {
        return System.currentTimeMillis();
    }

    @Override
    public long roundElapsedMs() {
        return phase == Phase.FIGHT && fightStartedAtMs > 0L
                ? Math.max(0L, nowMs() - fightStartedAtMs)
                : 0L;
    }

    @Override
    public boolean isFighting(Player player) {
        if (player == null || closed || phase != Phase.FIGHT || world == null) return false;
        UUID id = player.getUniqueId();
        return standings != null
                && standings.isAlive(id)
                && player.isOnline()
                && !player.isDead()
                && player.getGameMode() == GameMode.SURVIVAL
                && world.equals(player.getWorld());
    }

    @Override
    public List<Player> aliveFighters() {
        if (standings == null || closed) return List.of();
        List<Player> list = new ArrayList<>();
        for (UUID id : standings.alive()) {
            Player p = player(id);
            if (isFighting(p)) {
                list.add(p);
            }
        }
        return List.copyOf(list);
    }

    @Override
    public Player player(UUID id) {
        return id == null ? null : Bukkit.getPlayer(id);
    }

    @Override
    public RoundsDraftEngine.PlayerDeck deck(UUID id) {
        return draft.deck(id);
    }

    @Override
    public RoundsFighterState state(UUID id) {
        return states.computeIfAbsent(id, RoundsFighterState::new);
    }

    @Override
    public RoundsStandings standings() {
        return standings;
    }

    @Override
    public int effectiveStacks(UUID id, RoundsCard card) {
        if (id == null || card == null) return 0;
        int stacks = draft.deck(id).stacks(card);
        RoundsFighterState st = states.get(id);
        if (st != null) {
            if (st.mirroredCard == card && stacks < card.maxStacks) {
                stacks++;
            }
            if (st.plagiarizedCard == card && stacks < card.maxStacks) {
                stacks++;
            }
        }
        return stacks;
    }

    @Override
    public double playerCdr(UUID id) {
        return bloodMeta != null ? bloodMeta.computeCdr(id) : 0.0;
    }

    @Override
    public boolean isAirborne(Player player) {
        return player != null
                && arena != null
                && arena.heightAboveGround(player.getLocation())
                        >= RoundsBalance.AIRBORNE_MIN_HEIGHT;
    }

    @Override
    public boolean inProcDamage() {
        return inProcDamage;
    }

    @Override
    public double dealAbilityDamage(
            Player attacker, Player victim, double amount, String damageType, boolean ignoreArmor) {
        if (closed
                || phase != Phase.FIGHT
                || victim == null
                || !isFighting(victim)
                || amount <= 0.0) {
            return 0.0;
        }
        long now = nowMs();
        RoundsFighterState victimState = state(victim.getUniqueId());
        if (victimState.invulnerableNoAttack(now)) return 0.0;
        if (attacker != null
                && !attacker.equals(victim)
                && state(attacker.getUniqueId()).invulnerableNoAttack(now)) {
            return 0.0;
        }

        double dmg = amount * bloodMeta.incomingDamageMultiplier(victim, damageType);
        if (attacker != null && !attacker.equals(victim)) {
            dmg = state(attacker.getUniqueId()).applyBurstCap(victim.getUniqueId(), now, dmg);
        }
        if (dmg <= 0.0) return 0.0;

        if (attacker != null && !attacker.equals(victim)) {
            state(attacker.getUniqueId()).lastCombatActivityMs = now;
            victimState.lastCombatActivityMs = now;
            victimState.recordDamager(attacker.getUniqueId(), now);
        } else {
            victimState.lastCombatActivityMs = now;
        }

        boolean prevProc = inProcDamage;
        double prevLastDmg = lastProcFinalDamage;
        inProcDamage = true;
        lastProcFinalDamage = 0.0;
        try {
            victim.setNoDamageTicks(0);
            if (ignoreArmor) {
                DamageSource src =
                        attacker != null
                                ? DamageSource.builder(DamageType.INDIRECT_MAGIC)
                                        .withDirectEntity(attacker)
                                        .withCausingEntity(attacker)
                                        .build()
                                : DamageSource.builder(DamageType.MAGIC).build();
                victim.damage(dmg, src);
            } else if (attacker != null) {
                victim.damage(dmg, attacker);
            } else {
                victim.damage(dmg);
            }
            if (attacker != null && !attacker.equals(victim) && lastProcFinalDamage > 0.0) {
                standings.recordDamage(attacker.getUniqueId(), lastProcFinalDamage);
            }
            if (damageType != null && lastProcFinalDamage > 0.0 && isFighting(victim)) {
                bloodMeta.recordAdaptiveDamage(victim, damageType);
            }
            if (isFighting(victim) && hasCard(victim.getUniqueId(), RoundsCard.BLD_ADRENALINE)) {
                airPhysics.refreshAttributes(victim);
            }
            return lastProcFinalDamage;
        } finally {
            inProcDamage = prevProc;
            lastProcFinalDamage = prevLastDmg;
        }
    }

    @Override
    public double grantHeal(Player player, double amount) {
        if (player == null || !isFighting(player) || amount <= 0.0) return 0.0;
        UUID id = player.getUniqueId();
        long now = nowMs();
        RoundsFighterState st = state(id);
        double postAntiHeal = st.hasAntiHeal(now) ? amount * RoundsBalance.ANTI_HEAL_MULT : amount;

        double maxHp = maxHealth(player);
        double current = player.getHealth();
        double missing = Math.max(0.0, maxHp - current);
        double overflow = Math.max(0.0, postAntiHeal - missing);

        double remaining = RoundsBalance.remainingSustainBudget(st.sustainLog, now);
        double healed = Math.min(Math.min(postAntiHeal, missing), remaining);
        if (healed > 0.0) {
            healed = st.applySustainCap(now, healed);
            if (healed > 0.0) {
                player.setHealth(Math.min(maxHp, current + healed));
            }
        }

        if (overflow > 0.0 && hasCard(id, RoundsCard.BLD_SANGUINE_SHIELD)) {
            double curAbs = player.getAbsorptionAmount();
            double absRoom = Math.max(0.0, 8.0 - curAbs);
            double remainingAfterHp = RoundsBalance.remainingSustainBudget(st.sustainLog, now);
            double absGrant = Math.min(Math.min(overflow, absRoom), remainingAfterHp);
            if (absGrant > 0.0) {
                absGrant = st.applySustainCap(now, absGrant);
                if (absGrant > 0.0) {
                    player.setAbsorptionAmount(Math.min(8.0, curAbs + absGrant));
                    final double decayAmt = absGrant;
                    BukkitTask task =
                            Bukkit.getScheduler()
                                    .runTaskLater(
                                            services.plugin(),
                                            () -> {
                                                if (isFighting(player)) {
                                                    player.setAbsorptionAmount(
                                                            Math.max(
                                                                    0.0,
                                                                    player.getAbsorptionAmount()
                                                                            - decayAmt));
                                                }
                                            },
                                            120L);
                    trackTask(task);
                }
            }
        }

        if (healed > 0.0 && hasCard(id, RoundsCard.BLD_ADRENALINE)) {
            airPhysics.refreshAttributes(player);
        }
        return healed;
    }

    @Override
    public double grantKillHeal(Player killer, double amount) {
        if (killer == null || !isFighting(killer) || amount <= 0.0) return 0.0;
        long now = nowMs();
        RoundsFighterState st = state(killer.getUniqueId());
        double postAntiHeal = st.hasAntiHeal(now) ? amount * RoundsBalance.ANTI_HEAL_MULT : amount;
        double maxHp = maxHealth(killer);
        double current = killer.getHealth();
        double healed = Math.min(postAntiHeal, Math.max(0.0, maxHp - current));
        if (healed > 0.0) {
            killer.setHealth(Math.min(maxHp, current + healed));
            if (hasCard(killer.getUniqueId(), RoundsCard.BLD_ADRENALINE)) {
                airPhysics.refreshAttributes(killer);
            }
        }
        return healed;
    }

    @Override
    public void applyAntiHeal(Player victim) {
        if (victim == null || closed || phase != Phase.FIGHT || !isFighting(victim)) return;
        state(victim.getUniqueId()).applyAntiHeal(nowMs());
    }

    @Override
    public boolean isParryActive(Player player) {
        return elementalStance != null && elementalStance.isParryActive(player, nowMs());
    }

    @Override
    public void onLastPlacedWool(Player player, Location loc) {
        if (player == null || loc == null) return;
        RoundsFighterState st = state(player.getUniqueId());
        st.lastPlacedWool = loc.clone();
        st.lastPlacedWoolAtMs = nowMs();
    }

    @Override
    public void consumeLastPlacedWool(Player player) {
        if (player == null) return;
        RoundsFighterState st = state(player.getUniqueId());
        Location loc = st.lastPlacedWool;
        st.lastPlacedWool = null;
        st.lastPlacedWoolAtMs = 0L;
        if (loc == null || world == null || !world.equals(loc.getWorld())) return;
        Block block = loc.getBlock();
        if (arena != null) {
            arena.removeWool(RoundsArena.BlockPos.of(block));
        }
        if (block.getType() != Material.AIR) {
            block.setType(Material.AIR, false);
        }
    }

    @Override
    public double grantAbsorption(Player player, double amount, int durationTicks) {
        if (player == null || !isFighting(player) || amount <= 0.0) return 0.0;
        long now = nowMs();
        RoundsFighterState st = state(player.getUniqueId());
        double current = player.getAbsorptionAmount();
        double room = Math.max(0.0, 6.0 - current);
        double remaining = RoundsBalance.remainingSustainBudget(st.sustainLog, now);
        double req = Math.min(Math.min(amount, room), remaining);
        if (req <= 0.0) return 0.0;

        double added = st.applySustainCap(now, req);
        if (added > 0.0) {
            player.setAbsorptionAmount(Math.min(6.0, current + added));
            if (durationTicks > 0) {
                final double decayAmt = added;
                BukkitTask task =
                        Bukkit.getScheduler()
                                .runTaskLater(
                                        services.plugin(),
                                        () -> {
                                            if (isFighting(player)) {
                                                player.setAbsorptionAmount(
                                                        Math.max(
                                                                0.0,
                                                                player.getAbsorptionAmount()
                                                                        - decayAmt));
                                            }
                                        },
                                        durationTicks);
                trackTask(task);
            }
        }
        return added;
    }

    @Override
    public boolean applyControl(Player victim, PotionEffect effect) {
        if (victim == null || effect == null || !isFighting(victim)) return false;
        RoundsFighterState st = state(victim.getUniqueId());
        long now = nowMs();
        if (!st.canControl(now)) return false;
        st.markControlled(now);
        return victim.addPotionEffect(effect);
    }

    @Override
    public boolean applyDarkness(Player victim, int durationTicks) {
        if (victim == null || durationTicks <= 0 || !isFighting(victim)) return false;
        RoundsFighterState st = state(victim.getUniqueId());
        long now = nowMs();
        if (!st.canDarken(now)) return false;
        st.markDarkened(now);
        return victim.addPotionEffect(
                new PotionEffect(PotionEffectType.DARKNESS, durationTicks, 0, true, false, true));
    }

    @Override
    public void tagKnockback(Player victim, Player attacker, double horizontalSpeed) {
        if (victim == null || attacker == null || victim.equals(attacker)) return;
        long now = nowMs();
        RoundsFighterState st = state(victim.getUniqueId());
        st.kbTagStartedMs = now;
        st.kbTagStartLoc = victim.getLocation().clone();
        st.kbTagAttacker = attacker.getUniqueId();
        st.kbTagSpeed = horizontalSpeed;
        st.kbTagUntilMs = now + 900L;
    }

    @Override
    public void onConditionalProc(Player player, RoundsCard card) {
        if (bloodMeta != null) bloodMeta.onConditionalProc(player, card);
    }

    @Override
    public void onElementalReaction(Player attacker, Player victim, String statusTag) {
        if (elementalStance != null) {
            elementalStance.onElementalReactionTrigger(attacker, victim, statusTag);
        }
    }

    @Override
    public void onCryoOrbHit(Player shooter, Player victim) {
        onCryoOrbHit(shooter, victim, 2.08);
    }

    @Override
    public void onCryoOrbHit(Player shooter, Player victim, double actualDealt) {
        if (closed || phase != Phase.FIGHT || !isFighting(shooter) || !isFighting(victim)) return;
        elementalStance.onPostHit(
                shooter, victim, false, true, false, true, false, 1.0f, true, 0.0, null);
        bloodMeta.onPostHit(shooter, victim);
        bloodMeta.onDamagedByEnemy(
                victim, shooter, actualDealt > 0.0 ? actualDealt : 2.08, "frost", false);
        airPhysics.onDamaged(victim, shooter);
    }

    @Override
    public void onMobilityTrigger(Player player) {
        if (airPhysics != null) airPhysics.onMobilityTrigger(player);
        if (bloodMeta != null) bloodMeta.onMobilityTrigger(player);
        if (elementalStance != null) elementalStance.onMobilityOrBigHit(player);
    }

    @Override
    public void onMobilityTrigger(Player player, Location from, Location to) {
        if (airPhysics != null) airPhysics.onMobilityTrigger(player, from, to);
        if (bloodMeta != null) bloodMeta.onMobilityTrigger(player);
        if (elementalStance != null) elementalStance.onMobilityOrBigHit(player);
    }

    @Override
    public void onProjectileCloned(Projectile from, Projectile to, boolean carryEnderShot) {
        if (from == null || to == null) return;
        if (weapons != null) {
            weapons.copyProjectileMetadata(from, to, carryEnderShot);
        }
        Float recorded = projBowForce.get(from.getUniqueId());
        if (recorded != null) {
            projBowForce.put(to.getUniqueId(), recorded);
        }
    }

    @Override
    public void onActiveGadgetUsed(Player player, RoundsCard card, long baseCooldownMs) {
        if (bloodMeta != null) bloodMeta.onActiveGadgetUsed(player, card, baseCooldownMs);
    }

    @Override
    public void maskEquipment(Player player, int durationTicks) {
        if (player == null || durationTicks <= 0 || world == null || !isFighting(player)) return;
        RoundsFighterState st = state(player.getUniqueId());
        st.invisibleUntilMs = Math.max(st.invisibleUntilMs, nowMs() + durationTicks * 50L);
        maskedPlayers.add(player.getUniqueId());
        player.addPotionEffect(
                new PotionEffect(
                        PotionEffectType.INVISIBILITY, durationTicks, 0, true, false, false));

        Map<EquipmentSlot, ItemStack> hidden = new EnumMap<>(EquipmentSlot.class);
        ItemStack air = new ItemStack(Material.AIR);
        for (EquipmentSlot slot : PLAYER_SLOTS) {
            hidden.put(slot, air);
        }
        for (Player viewer : world.getPlayers()) {
            if (!viewer.equals(player)) {
                viewer.sendEquipmentChange(player, hidden);
            }
        }
    }

    @Override
    public boolean hasPlagiarismFallback(UUID id) {
        return bloodMeta != null && bloodMeta.hasPlagiarismFallback(id);
    }

    @Override
    public void notifySelfNonDotHit(Player player, double amount) {
        if (bloodMeta != null) {
            bloodMeta.onSelfNonDotHit(player, amount);
        }
    }

    @Override
    public void notifyExplosionPull(Player attacker, Location center) {
        if (airPhysics != null) {
            airPhysics.onExplosionPull(attacker, center);
        }
    }

    @Override
    public void refreshAttributes(Player player) {
        if (airPhysics != null) airPhysics.refreshAttributes(player);
    }

    @Override
    public void safeTeleport(Player player, Location target) {
        if (player == null || target == null || arena == null) return;
        Location safe = arena.safeLocationInBorder(target);
        player.setFallDistance(0.0f);
        teleportDirect(player, safe);
    }

    @Override
    public void sendActionBar(Player player, Component message) {
        if (player == null || message == null) return;
        state(player.getUniqueId()).actionBarLockUntilMs = nowMs() + 1_100L;
        player.sendActionBar(message);
    }

    @Override
    public void sendProcToast(Player player, Component message) {
        if (player == null || message == null) return;
        state(player.getUniqueId()).actionBarLockUntilMs = nowMs() + 1_400L;
        player.sendActionBar(message);
    }

    @Override
    public void trackTask(BukkitTask task) {
        if (task != null) trackedTasks.add(task);
    }

    @Override
    public void trackEntity(Entity entity) {
        if (entity != null) trackedEntities.add(entity);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    @Override
    public void unmaskEquipment(Player player) {
        if (player == null) return;
        UUID id = player.getUniqueId();
        RoundsFighterState st = states.get(id);
        if (st != null) {
            st.invisibleUntilMs = 0L;
        }
        if (!maskedPlayers.remove(id) || world == null) return;

        PlayerInventory inv = player.getInventory();
        Map<EquipmentSlot, ItemStack> real = new EnumMap<>(EquipmentSlot.class);
        real.put(EquipmentSlot.HAND, nonNullItem(inv.getItemInMainHand()));
        real.put(EquipmentSlot.OFF_HAND, nonNullItem(inv.getItemInOffHand()));
        real.put(EquipmentSlot.HEAD, nonNullItem(inv.getHelmet()));
        real.put(EquipmentSlot.CHEST, nonNullItem(inv.getChestplate()));
        real.put(EquipmentSlot.LEGS, nonNullItem(inv.getLeggings()));
        real.put(EquipmentSlot.FEET, nonNullItem(inv.getBoots()));

        for (Player viewer : world.getPlayers()) {
            if (!viewer.equals(player)) {
                viewer.sendEquipmentChange(player, real);
            }
        }
    }

    private void showDraftBanner(List<UUID> onlineIds, String titleKey, NamedTextColor titleColor) {
        Title banner =
                Title.title(
                        I18n.tr(titleKey).color(titleColor),
                        I18n.tr("rounds.draft.banner_sub", phaseSecondsLeft)
                                .color(NamedTextColor.AQUA),
                        BANNER_TIMES);
        for (UUID id : onlineIds) {
            Player p = player(id);
            if (p != null) {
                p.showTitle(banner);
            }
        }
    }

    private void announceSharedTurn(RoundsDraftEngine.SharedDraftState shared) {
        if (shared == null || shared.isDone()) return;
        UUID picker = shared.currentPicker();
        if (picker == null) return;
        long secs = Math.max(0L, phaseSecondsLeft);
        Component pickerName = Component.text(nameOf(picker), NamedTextColor.GOLD);

        Title pickerTitle =
                Title.title(
                        I18n.tr("rounds.draft.banner_shared_turn").color(NamedTextColor.GOLD),
                        I18n.tr("rounds.draft.your_turn_bar", secs).color(NamedTextColor.YELLOW),
                        BANNER_TIMES);
        Title waitTitle =
                Title.title(
                        I18n.tr("rounds.draft.banner_shared_wait")
                                .color(NamedTextColor.LIGHT_PURPLE),
                        I18n.tr("rounds.draft.wait_turn_bar", pickerName, secs)
                                .color(NamedTextColor.YELLOW),
                        BANNER_TIMES);

        for (UUID id : onlineRosterIds()) {
            Player p = player(id);
            if (p == null) continue;
            if (id.equals(picker)) {
                p.showTitle(pickerTitle);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);
                p.sendActionBar(
                        I18n.tr("rounds.draft.your_turn_bar", secs).color(NamedTextColor.GOLD));
            } else {
                p.showTitle(waitTitle);
                p.sendActionBar(
                        I18n.tr("rounds.draft.wait_turn_bar", pickerName, secs)
                                .color(NamedTextColor.YELLOW));
            }
        }
    }

    private void sendSharedDraftActionBars() {
        RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
        if (shared == null || shared.isDone()) return;
        UUID picker = shared.currentPicker();
        if (picker == null) return;
        long secs = Math.max(0L, phaseSecondsLeft);
        Component pickerName = Component.text(nameOf(picker), NamedTextColor.GOLD);
        for (UUID id : onlineRosterIds()) {
            Player p = player(id);
            if (p == null) continue;
            if (id.equals(picker)) {
                p.sendActionBar(
                        I18n.tr("rounds.draft.your_turn_bar", secs).color(NamedTextColor.GOLD));
            } else {
                p.sendActionBar(
                        I18n.tr("rounds.draft.wait_turn_bar", pickerName, secs)
                                .color(NamedTextColor.YELLOW));
            }
        }
    }

    private boolean skipOfflineSharedPickers(UUID disconnectedId) {
        RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
        boolean advanced = false;
        while (shared != null && !shared.isDone()) {
            UUID cur = shared.currentPicker();
            boolean curOnline =
                    cur != null
                            && !cur.equals(disconnectedId)
                            && rosterIds.contains(cur)
                            && player(cur) != null;
            if (curOnline) break;
            RoundsCard chosen = draft.autoPickCurrentShared();
            advanced = true;
            if (chosen != null && cur != null) {
                services.messages()
                        .broadcast(
                                I18n.tr(
                                                "rounds.draft.shared_picked",
                                                Component.text(nameOf(cur), NamedTextColor.GOLD),
                                                chosen.title())
                                        .color(NamedTextColor.AQUA));
            }
        }
        return advanced;
    }

    private void handleSharedDraftDisconnect(UUID disconnectedId) {
        RoundsDraftEngine.SharedDraftState shared = draft.sharedState();
        if (shared == null) return;
        boolean wasCurrent = disconnectedId.equals(shared.currentPicker());
        boolean advanced = skipOfflineSharedPickers(disconnectedId);
        if (shared.isDone()) {
            closeDraftMenus();
            startCountdown();
        } else if (wasCurrent || advanced) {
            phaseSecondsLeft = RoundsBalance.SHARED_DRAFT_TURN_SECONDS;
            openSharedDraftForAll();
            announceSharedTurn(shared);
            updateHud();
        }
    }

    private void sendDraftReminders() {
        long secs = Math.max(0L, phaseSecondsLeft);
        for (UUID id : onlineRosterIds()) {
            Player p = player(id);
            if (p == null) continue;
            RoundsDraftEngine.DraftState ds = draft.state(id);
            if (ds == null) continue;
            if (!ds.done()) {
                if (draftMenu == null || !draftMenu.owns(p.getOpenInventory().getTopInventory())) {
                    p.sendActionBar(
                            I18n.tr("rounds.draft.reopen_bar", secs).color(NamedTextColor.YELLOW));
                }
            } else {
                p.sendActionBar(I18n.tr("rounds.draft.wait_bar", secs).color(NamedTextColor.GREEN));
            }
        }
    }

    private Component buildCombatActionBar(Player p, long now) {
        UUID id = p.getUniqueId();
        RoundsDraftEngine.PlayerDeck deck = draft.deck(id);
        RoundsFighterState st = state(id);
        List<Component> segments = new ArrayList<>(3);

        int activeShown = 0;
        if (deck != null) {
            for (RoundsCard card : deck.weapons()) {
                if (activeShown >= 2 || segments.size() >= 3) break;
                if (!RoundsWeaponPack.isActiveCooldownCard(card) || !hasCard(id, card)) continue;
                segments.add(formatCooldownSegment(card, st, now));
                activeShown++;
            }
        }
        for (RoundsCard gadget : ACTIVE_PERK_GADGETS) {
            if (activeShown >= 2 || segments.size() >= 3) break;
            if (!hasCard(id, gadget)) continue;
            segments.add(formatCooldownSegment(gadget, st, now));
            activeShown++;
        }

        if (segments.size() < 3 && now <= st.enderShotArmedUntilMs) {
            segments.add(I18n.tr("rounds.hud.ender_armed").color(NamedTextColor.LIGHT_PURPLE));
        }
        if (segments.size() < 3 && st.hasAntiHeal(now)) {
            segments.add(I18n.tr("rounds.hud.anti_heal").color(NamedTextColor.RED));
        }

        if (segments.size() < 3 && hasCard(id, RoundsCard.W_AEGIS_SHIELD)) {
            NamedTextColor shieldColor =
                    st.isShieldBroken(now) ? NamedTextColor.RED : NamedTextColor.AQUA;
            segments.add(
                    I18n.tr(
                                    "rounds.hud.shield",
                                    (int) Math.ceil(st.shieldStamina),
                                    (int) RoundsBalance.SHIELD_MAX_STAMINA)
                            .color(shieldColor));
        }

        if (segments.size() < 3 && st.staticCharged) {
            segments.add(I18n.tr("rounds.hud.static_ready").color(NamedTextColor.YELLOW));
        }
        if (segments.size() < 3 && now <= st.ambushBuffUntilMs) {
            segments.add(I18n.tr("rounds.hud.ambush_ready").color(NamedTextColor.GREEN));
        }
        if (segments.size() < 3 && st.skyCharges > 0) {
            segments.add(
                    I18n.tr("rounds.hud.sky_charges", st.skyCharges).color(NamedTextColor.AQUA));
        }
        if (segments.size() < 3 && st.katanaHits > 0 && now <= st.katanaWindowUntilMs) {
            segments.add(I18n.tr("rounds.hud.katana", st.katanaHits).color(NamedTextColor.GOLD));
        }
        if (segments.size() < 3 && st.resonanceStacks > 0) {
            segments.add(
                    I18n.tr("rounds.hud.resonance", st.resonanceStacks)
                            .color(NamedTextColor.LIGHT_PURPLE));
        }
        if (segments.size() < 3 && st.whiffStacks > 0) {
            segments.add(I18n.tr("rounds.hud.whiff", st.whiffStacks).color(NamedTextColor.YELLOW));
        }

        if (segments.isEmpty()) return null;
        return Component.join(
                JoinConfiguration.separator(Component.text(" │ ", NamedTextColor.DARK_GRAY)),
                segments);
    }

    private static Component formatCooldownSegment(
            RoundsCard card, RoundsFighterState st, long now) {
        long rem = st.remainingMs(card, now);
        Component status =
                rem <= 0L
                        ? I18n.tr("rounds.hud.ready").color(NamedTextColor.GREEN)
                        : Component.text(
                                String.format(Locale.ROOT, "%.1fs", rem / 1000.0),
                                NamedTextColor.YELLOW);
        return card.title().append(Component.space()).append(status);
    }

    private static ItemStack nonNullItem(ItemStack item) {
        return item != null ? item : new ItemStack(Material.AIR);
    }

    private void teleportDirect(Player player, Location target) {
        internalTeleport = true;
        try {
            player.teleport(target);
        } finally {
            internalTeleport = false;
        }
    }

    private RoundsArena.Layout layoutForRound(int round) {
        if (layoutRotation.isEmpty()) return RoundsArena.Layout.SKY_CITADEL;
        return layoutRotation.get(Math.floorMod(round - 1, layoutRotation.size()));
    }

    private void resetForRound(Player p, GameMode gameMode) {
        services.playerState().resetForRound(p, gameMode);
        p.setInvulnerable(false);
        if (gameMode != GameMode.CREATIVE && gameMode != GameMode.SPECTATOR) {
            p.setFlying(false);
            p.setAllowFlight(false);
        }
    }

    private List<UUID> onlineRosterIds() {
        return onlineRosterIdsExcluding(null);
    }

    private List<UUID> onlineRosterIdsExcluding(UUID excludedId) {
        List<UUID> list = new ArrayList<>();
        for (UUID id : rosterIds) {
            if (excludedId != null && excludedId.equals(id)) continue;
            if (player(id) != null) {
                list.add(id);
            }
        }
        return list;
    }

    private String nameOf(UUID id) {
        return names.getOrDefault(id, "?");
    }

    private Player lastRecentAttacker(RoundsFighterState st, long nowMs) {
        if (st == null || st.lastAttacker == null) return null;
        if (nowMs - st.lastAttackerMs > 8_000L) return null;
        Player p = player(st.lastAttacker);
        return p != null && rosterIds.contains(p.getUniqueId()) ? p : null;
    }

    private Location findSurfaceAt(int x, int z) {
        if (world == null) return null;
        for (int y = RoundsArena.MAX_BUILD_Y; y >= RoundsArena.FLOOR - 2; y--) {
            Block b = world.getBlockAt(x, y, z);
            if (b.isSolid()
                    && b.getType() != Material.BARRIER
                    && b.getRelative(0, 1, 0).isPassable()) {
                return new Location(world, x + 0.5, y + 1.0, z + 0.5);
            }
        }
        return null;
    }

    private float resolveProjectileForce(Projectile proj) {
        Float recorded = projBowForce.remove(proj.getUniqueId());
        if (recorded != null) return recorded;
        if (proj instanceof AbstractArrow) {
            return (float) Math.min(1.0, proj.getVelocity().length() / 3.0);
        }
        return 1.0f;
    }

    private void cancelTrackedTasks() {
        for (BukkitTask task : trackedTasks) {
            if (task != null) task.cancel();
        }
        trackedTasks.clear();
    }

    private void clearRoundEntities() {
        for (Entity entity : trackedEntities) {
            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }
        trackedEntities.clear();
        projBowForce.clear();
        roulettePearls.clear();
        roulettePearlTeleporters.clear();
    }

    private void clearTrackedEntities() {
        clearRoundEntities();
    }

    private static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        if (damager instanceof TNTPrimed tnt && tnt.getSource() instanceof Player p) return p;
        return null;
    }

    private static boolean isFrontalBlock(Player victim, Entity damager) {
        Vector look = victim.getLocation().getDirection().setY(0.0);
        Vector toDamager =
                damager.getLocation()
                        .toVector()
                        .subtract(victim.getLocation().toVector())
                        .setY(0.0);
        if (look.lengthSquared() < 1e-6 || toDamager.lengthSquared() < 1e-6) return true;
        return look.normalize().dot(toDamager.normalize()) >= 0.0;
    }

    private static double maxHealth(Player player) {
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        return attr != null ? attr.getValue() : RoundsBalance.BASE_MAX_HP;
    }

    private static String causeTag(EntityDamageEvent.DamageCause cause) {
        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA -> "fire";
            case LIGHTNING -> "lightning";
            case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> "explosion";
            case POISON, WITHER, MAGIC -> "magic";
            default -> "physical";
        };
    }
}
