package me.petr1furious.potatominigames.games.clash;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import me.petr1furious.potatominigames.core.command.CommandFailure;
import me.petr1furious.potatominigames.core.game.EndReason;
import me.petr1furious.potatominigames.core.game.GameSession;
import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.player.Participant;
import me.petr1furious.potatominigames.core.team.TeamColor;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Full Clash Royale match session: Deck Pick -> Countdown -> 10 Hz real-time Battle with flying
 * overhead commanders, live Elixir XP bars, 4-card hotbar cycling, Quick Emotes, BossBar, Sidebar
 * HUD, optional solo practice AI ({@link ClashBot}), and zero-leak cleanup.
 */
final class ClashSession implements GameSession {
    private static final int COUNTDOWN_SECONDS = 3;
    private static final int DECK_OPENER_SLOT = 4;
    private static final int NEXT_CARD_SLOT = 4;
    private static final int DECK_BOOK_SLOT = 6;
    private static final int EMOTE_SLOT = 8;
    private static final int EMOTE_COOLDOWN_TICKS = 20;

    private static final List<String> EMOTES =
            List.of(
                    "clash.emote.good_luck",
                    "clash.emote.well_played",
                    "clash.emote.thanks",
                    "clash.emote.oops",
                    "clash.emote.good_game");
    private static final List<Sound> EMOTE_SOUNDS =
            List.of(
                    Sound.BLOCK_NOTE_BLOCK_CHIME,
                    Sound.ENTITY_PLAYER_LEVELUP,
                    Sound.BLOCK_NOTE_BLOCK_BELL,
                    Sound.ENTITY_VILLAGER_NO,
                    Sound.UI_TOAST_CHALLENGE_COMPLETE);
    private static final float[] EMOTE_PITCHES = {1.35f, 1.25f, 1.4f, 0.9f, 1.15f};

    private static final Title.Times SHORT_TITLE_TIMES =
            Title.Times.times(
                    Duration.ofMillis(100), Duration.ofMillis(750), Duration.ofMillis(200));
    private static final Title.Times EVENT_TITLE_TIMES =
            Title.Times.times(
                    Duration.ofMillis(150), Duration.ofMillis(1500), Duration.ofMillis(350));
    private static final Title.Times END_TITLE_TIMES =
            Title.Times.times(
                    Duration.ofMillis(200), Duration.ofMillis(2800), Duration.ofMillis(600));

    private enum Stage {
        DECK_PICK,
        COUNTDOWN,
        BATTLE,
        ENDED
    }

    private static final class CommanderState {
        final UUID id;
        final String name;
        final ClashTeam team;
        final List<ClashCard> selectedCards;
        boolean ready;
        boolean online = true;
        ClashDeck deck;
        int lastWholeElixir = -1;
        int emoteIndex;
        long lastEmoteTick = -EMOTE_COOLDOWN_TICKS;
        int lastInteractTick = -1;

        CommanderState(UUID id, String name, ClashTeam team) {
            this.id = id;
            this.name = name;
            this.team = team;
            this.selectedCards = new ArrayList<>(ClashDeck.Preset.CLASSIC_BEATDOWN.cards());
        }
    }

    private final SessionServices services;
    private final ClashConfig config;
    private final String mode;
    private final boolean mode2v2;
    private final ClashDeckMenu deckMenu = new ClashDeckMenu();
    private final Map<UUID, CommanderState> commanders = new LinkedHashMap<>();
    private final Random random = new Random();

    private World world;
    private ClashMatchState matchState;
    private ClashSimulation simulation;
    private ClashTowerVisuals towerVisuals;
    private ClashVisuals unitVisuals;
    private ClashPreview preview;
    private ClashBot bot;
    private BossBar bossBar;
    private BukkitTask simTask;
    private ClashSimulation.Events simEvents;

    private Stage stage = Stage.DECK_PICK;
    private int deckPickTotalSeconds;
    private int deckPickRemainingSeconds;
    private int countdownRemainingSeconds;
    private int subTick;
    private long simTicks;
    private boolean closed;
    private Component result;
    private List<Component> summaryLines = List.of();

    ClashSession(SessionServices services, ClashConfig config, String mode) {
        this.services = services;
        this.config = config;
        this.mode = mode;
        this.mode2v2 = ClashGame.MODE_2V2.equals(mode);
    }

    @Override
    public void onStart() throws CommandFailure {
        List<Player> players = services.participants().onlinePlayers();
        int maxPlayers = mode2v2 ? 4 : 2;
        if (services.isTest()) {
            if (players.isEmpty() || players.size() > maxPlayers) {
                throw new CommandFailure(
                        I18n.tr(mode2v2 ? "clash.roster.2v2" : "clash.roster.1v1"));
            }
        } else if (players.size() != maxPlayers) {
            throw new CommandFailure(I18n.tr(mode2v2 ? "clash.roster.2v2" : "clash.roster.1v1"));
        }

        try {
            assignTeams(players);

            world = services.worlds().createVoid("clash");
            configureWorld(world);
            ClashArena.build(world);

            matchState = new ClashMatchState(config);
            simulation = new ClashSimulation(matchState);
            towerVisuals = new ClashTowerVisuals(world);
            towerVisuals.spawnAll(matchState);
            unitVisuals = new ClashVisuals(world);
            preview = new ClashPreview(world);
            simEvents = createSimulationEvents();

            deckPickTotalSeconds = Math.max(5, config.deckPickSeconds.get());
            deckPickRemainingSeconds = deckPickTotalSeconds;
            stage = Stage.DECK_PICK;

            bossBar =
                    services.bossBars()
                            .create(
                                    I18n.tr("clash.bossbar.deck_pick", deckPickRemainingSeconds),
                                    BossBar.Color.YELLOW,
                                    BossBar.Overlay.PROGRESS);
            services.bossBars().showAll(bossBar);

            for (Player player : players) {
                CommanderState state = commanders.get(player.getUniqueId());
                if (state == null) {
                    continue;
                }
                prepareCommander(player, state);
                if (!player.teleport(ClashArena.commanderSpawn(world, state.team))) {
                    throw new CommandFailure(I18n.tr("clash.transport_failed"));
                }
                player.setAllowFlight(true);
                player.setFlying(true);
                giveDeckPickItems(player);
                deckMenu.open(player, state.selectedCards, state.ready, deckPickRemainingSeconds);
            }

            services.messages().broadcast(I18n.tr("clash.deck_pick.start", deckPickTotalSeconds));
            updateHud();

            simTask =
                    Bukkit.getScheduler()
                            .runTaskTimer(
                                    services.plugin(),
                                    () -> {
                                        try {
                                            tickSimulation();
                                        } catch (RuntimeException error) {
                                            services.plugin()
                                                    .getLogger()
                                                    .log(
                                                            Level.SEVERE,
                                                            "Clash Royale tick failed",
                                                            error);
                                            services.session().endGame(EndReason.ABORTED);
                                        }
                                    },
                                    2L,
                                    2L);
        } catch (CommandFailure | RuntimeException error) {
            cleanupResources();
            throw error;
        }
    }

    private void configureWorld(World target) {
        services.arena().applyStandardGameRules(target);
        target.setDifficulty(Difficulty.NORMAL);
        target.setTime(6000);
        target.setStorm(false);
        target.setThundering(false);
        target.setGameRule(GameRules.ADVANCE_TIME, false);
        target.setGameRule(GameRules.ADVANCE_WEATHER, false);
        target.setGameRule(GameRules.PVP, false);
        target.setGameRule(GameRules.LOCATOR_BAR, false);
        target.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        target.setGameRule(GameRules.MOB_GRIEFING, false);
    }

    private void assignTeams(List<Player> players) {
        commanders.clear();
        if (players.size() == 1) {
            Player solo = players.getFirst();
            assignPlayerTeam(solo, ClashTeam.BLUE);
            return;
        }

        int maxPerTeam = (players.size() + 1) / 2;
        Map<ClashTeam, Integer> counts = new EnumMap<>(ClashTeam.class);
        counts.put(ClashTeam.BLUE, 0);
        counts.put(ClashTeam.RED, 0);

        List<Player> unassigned = new ArrayList<>();
        for (Player player : players) {
            TeamColor preferred =
                    services.participants()
                            .find(player.getUniqueId())
                            .map(Participant::team)
                            .orElse(null);
            ClashTeam mapped =
                    preferred == TeamColor.BLUE
                            ? ClashTeam.BLUE
                            : (preferred == TeamColor.RED ? ClashTeam.RED : null);
            if (mapped != null && counts.get(mapped) < maxPerTeam) {
                assignPlayerTeam(player, mapped);
                counts.merge(mapped, 1, Integer::sum);
            } else {
                unassigned.add(player);
            }
        }
        for (Player player : unassigned) {
            ClashTeam chosen =
                    counts.get(ClashTeam.BLUE) <= counts.get(ClashTeam.RED)
                            ? ClashTeam.BLUE
                            : ClashTeam.RED;
            assignPlayerTeam(player, chosen);
            counts.merge(chosen, 1, Integer::sum);
        }
    }

    private void assignPlayerTeam(Player player, ClashTeam team) {
        TeamColor color = team == ClashTeam.BLUE ? TeamColor.BLUE : TeamColor.RED;
        services.participants()
                .find(player.getUniqueId())
                .ifPresent(participant -> participant.setTeam(color));
        services.sidebar().setNameColor(player, color);
        commanders.put(
                player.getUniqueId(),
                new CommanderState(player.getUniqueId(), player.getName(), team));
    }

    private void prepareCommander(Player player, CommanderState state) {
        services.playerState().resetForRound(player, GameMode.ADVENTURE);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setLevel(0);
        player.setExp(0.0f);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        services.sidebar()
                .setNameColor(
                        player, state.team == ClashTeam.BLUE ? TeamColor.BLUE : TeamColor.RED);
    }

    private void giveDeckPickItems(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.clear();
        inv.setItem(DECK_OPENER_SLOT, deckMenu.openerItem(player));
        inv.setHeldItemSlot(DECK_OPENER_SLOT);
    }

    private void tickSimulation() {
        if (closed || stage == Stage.ENDED) {
            return;
        }
        simTicks++;
        subTick++;

        clampAllCommanders();

        if (stage == Stage.DECK_PICK) {
            if (allOnlineCommandersReady()) {
                lockDecksAndStartCountdown();
                return;
            }
            if (subTick >= 10) {
                subTick = 0;
                deckPickRemainingSeconds--;
                if (deckPickRemainingSeconds <= 0) {
                    lockDecksAndStartCountdown();
                    return;
                }
                updateBossBar();
                updateHud();
                for (CommanderState state : commanders.values()) {
                    Player player = Bukkit.getPlayer(state.id);
                    if (player != null && player.isOnline()) {
                        deckMenu.refreshIfOpen(
                                player, state.selectedCards, state.ready, deckPickRemainingSeconds);
                    }
                }
            }
            return;
        }

        if (stage == Stage.COUNTDOWN) {
            if (subTick >= 10) {
                subTick = 0;
                countdownRemainingSeconds--;
                if (countdownRemainingSeconds <= 0) {
                    beginBattle();
                } else {
                    announceCountdown(countdownRemainingSeconds);
                    updateBossBar();
                }
            }
            return;
        }

        if (stage == Stage.BATTLE) {
            int multiplier = matchState.elixirMultiplier();
            for (CommanderState state : commanders.values()) {
                if (state.deck == null) {
                    continue;
                }
                state.deck.tick(multiplier);
                Player player = Bukkit.getPlayer(state.id);
                if (player != null && player.isOnline() && world.equals(player.getWorld())) {
                    syncElixirBar(player, state);
                }
            }

            if (bot != null && matchState.phase() != ClashMatchState.Phase.TIEBREAKER) {
                ClashBot.Decision decision =
                        bot.tick(matchState, simulation.threats(), ClashSimulation.TICK_SECONDS);
                if (decision != null) {
                    simulation.deployCard(
                            bot.team(), decision.card(), decision.x(), decision.z(), simEvents);
                    if (closed || stage == Stage.ENDED) {
                        return;
                    }
                }
            }

            simulation.step(simEvents);
            if (closed || stage == Stage.ENDED) {
                return;
            }
            unitVisuals.syncAll(simulation);
            towerVisuals.sync(matchState, simulation.frozenTowers());

            if (subTick >= 5) {
                subTick = 0;
                updateBossBar();
                updateHud();
            }
        }
    }

    private void clampAllCommanders() {
        for (CommanderState state : commanders.values()) {
            Player player = Bukkit.getPlayer(state.id);
            if (player != null && player.isOnline() && world.equals(player.getWorld())) {
                if (!player.getAllowFlight()) {
                    player.setAllowFlight(true);
                }
                if (!player.isFlying()) {
                    player.setFlying(true);
                }
                ClashArena.clampCommander(player, state.team);
            }
        }
    }

    private boolean allOnlineCommandersReady() {
        int onlineCount = 0;
        for (CommanderState state : commanders.values()) {
            if (state.online) {
                onlineCount++;
                if (!state.ready) {
                    return false;
                }
            }
        }
        return onlineCount > 0;
    }

    private void lockDecksAndStartCountdown() {
        double startElixir = config.startingElixir.get();
        for (CommanderState state : commanders.values()) {
            List<ClashCard> finalized = finalizeSelection(state.selectedCards);
            state.selectedCards.clear();
            state.selectedCards.addAll(finalized);
            state.deck = new ClashDeck(finalized, startElixir, random);
            state.ready = true;

            Player player = Bukkit.getPlayer(state.id);
            if (player != null && player.isOnline()) {
                deckMenu.close(player);
                populateBattleHotbar(player, state);
                syncElixirBar(player, state);
                player.getInventory().setHeldItemSlot(0);
            }
        }

        if (!hasHumanOnTeam(ClashTeam.RED)) {
            ClashDeck.Preset[] presets = ClashDeck.Preset.values();
            ClashDeck.Preset botPreset = presets[random.nextInt(presets.length)];
            bot = new ClashBot(ClashTeam.RED, botPreset, startElixir, random);
        }

        stage = Stage.COUNTDOWN;
        countdownRemainingSeconds = COUNTDOWN_SECONDS;
        subTick = 0;
        announceCountdown(countdownRemainingSeconds);
        updateBossBar();
        updateHud();
    }

    private static List<ClashCard> finalizeSelection(List<ClashCard> current) {
        if (ClashDeck.isValidDeck(current)) {
            return List.copyOf(current);
        }
        List<ClashCard> filled = new ArrayList<>();
        for (ClashCard card : current) {
            if (card != null && !filled.contains(card) && filled.size() < ClashDeck.DECK_SIZE) {
                filled.add(card);
            }
        }
        for (ClashCard fallback : ClashDeck.Preset.CLASSIC_BEATDOWN.cards()) {
            if (filled.size() >= ClashDeck.DECK_SIZE) {
                break;
            }
            if (!filled.contains(fallback)) {
                filled.add(fallback);
            }
        }
        return List.copyOf(filled);
    }

    private boolean hasHumanOnTeam(ClashTeam team) {
        for (CommanderState state : commanders.values()) {
            if (state.team == team) {
                return true;
            }
        }
        return false;
    }

    private void announceCountdown(int seconds) {
        Title title =
                Title.title(
                        I18n.tr("clash.countdown.title", seconds).color(NamedTextColor.GOLD),
                        I18n.tr("clash.countdown.subtitle").color(NamedTextColor.YELLOW),
                        SHORT_TITLE_TIMES);
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.showTitle(title);
            viewer.playSound(
                    viewer.getLocation(),
                    Sound.BLOCK_NOTE_BLOCK_HAT,
                    0.9f,
                    seconds == 1 ? 1.5f : 1.1f);
        }
    }

    private void beginBattle() {
        stage = Stage.BATTLE;
        subTick = 0;

        Title title =
                Title.title(
                        I18n.tr("clash.battle.start.title").color(NamedTextColor.GOLD),
                        I18n.tr("clash.battle.start.subtitle").color(NamedTextColor.YELLOW),
                        EVENT_TITLE_TIMES);
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.showTitle(title);
            viewer.playSound(viewer.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.45f, 1.15f);
            viewer.playSound(viewer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.1f);
        }
        services.messages().broadcast(I18n.tr("clash.battle.start.chat"));

        for (CommanderState state : commanders.values()) {
            Player player = Bukkit.getPlayer(state.id);
            if (player != null && player.isOnline()) {
                startPreviewFor(player, state);
                populateBattleHotbar(player, state);
                syncElixirBar(player, state);
            }
        }

        updateBossBar();
        updateHud();
    }

    private void startPreviewFor(Player player, CommanderState state) {
        if (preview == null || state.deck == null) {
            return;
        }
        preview.watch(
                player,
                services.plugin(),
                state.team,
                matchState,
                () -> state.deck,
                () ->
                        !closed
                                && stage == Stage.BATTLE
                                && state.online
                                && commanders.containsKey(state.id));
    }

    private void populateBattleHotbar(Player player, CommanderState state) {
        if (state.deck == null) {
            return;
        }
        PlayerInventory inv = player.getInventory();
        inv.clear();
        refreshHandSlots(player, state);
        inv.setItem(DECK_BOOK_SLOT, ClashDeckMenu.buildDeckBookItem(state.deck, player));
        inv.setItem(EMOTE_SLOT, ClashDeckMenu.buildEmoteItem(EMOTES.get(state.emoteIndex), player));
    }

    private void refreshHandSlots(Player player, CommanderState state) {
        if (state.deck == null) {
            return;
        }
        int whole = state.deck.wholeElixir();
        PlayerInventory inv = player.getInventory();
        for (int slot = 0; slot < ClashDeck.HAND_SIZE; slot++) {
            inv.setItem(
                    slot,
                    ClashDeckMenu.buildHandCardItem(state.deck.handCard(slot), whole, player));
        }
        ClashCard next = state.deck.nextCard();
        if (next != null) {
            inv.setItem(NEXT_CARD_SLOT, ClashDeckMenu.buildNextCardItem(next, player));
        }
        state.lastWholeElixir = whole;
    }

    private void syncElixirBar(Player player, CommanderState state) {
        if (state.deck == null) {
            return;
        }
        int whole = state.deck.wholeElixir();
        float progress = state.deck.elixirProgress();
        if (player.getLevel() != whole) {
            player.setLevel(whole);
        }
        player.setExp(Math.max(0.0f, Math.min(0.999f, progress)));
        if (whole != state.lastWholeElixir) {
            refreshHandSlots(player, state);
        }
    }

    private ClashSimulation.Events createSimulationEvents() {
        return new ClashSimulation.Events() {
            @Override
            public void onUnitSpawned(ClashUnit unit) {
                if (unitVisuals != null) {
                    unitVisuals.onUnitSpawned(unit);
                }
            }

            @Override
            public void onUnitMoved(ClashUnit unit) {
                if (unitVisuals != null) {
                    unitVisuals.onUnitMoved(unit);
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
                if (unitVisuals != null) {
                    unitVisuals.onUnitAttacked(
                            attacker, targetX, targetY, targetZ, ranged, charged, infernoStage);
                }
            }

            @Override
            public void onUnitDamaged(ClashUnit unit, double damage) {
                if (unitVisuals != null) {
                    unitVisuals.onUnitDamaged(unit, damage);
                }
            }

            @Override
            public void onUnitDied(ClashUnit unit) {
                if (unitVisuals != null) {
                    unitVisuals.onUnitDied(unit);
                }
            }

            @Override
            public void onSpellCast(ClashSimulation.PendingSpell spell) {
                if (unitVisuals != null) {
                    unitVisuals.onSpellCast(spell);
                }
            }

            @Override
            public void onSpellTravel(ClashSimulation.PendingSpell spell, double progress) {
                if (unitVisuals != null) {
                    unitVisuals.onSpellTravel(spell, progress);
                }
            }

            @Override
            public void onSpellImpact(
                    ClashTeam team, ClashCard card, double x, double z, double radius) {
                if (unitVisuals != null) {
                    unitVisuals.onSpellImpact(team, card, x, z, radius);
                }
            }

            @Override
            public void onFreezeZoneTick(ClashSimulation.FreezeZone zone) {
                if (unitVisuals != null) {
                    unitVisuals.onFreezeZoneTick(zone);
                }
            }

            @Override
            public void onTowerShot(
                    ClashMatchState.TowerSlot slot,
                    double targetX,
                    double targetY,
                    double targetZ) {
                if (towerVisuals != null) {
                    towerVisuals.onTowerShot(slot, targetX, targetY, targetZ);
                }
            }

            @Override
            public void onTowerDamaged(
                    ClashMatchState.TowerSlot slot, ClashMatchState.DamageResult res) {
                if (towerVisuals != null) {
                    towerVisuals.updateTower(
                            matchState.tower(slot), simulation.isTowerFrozen(slot));
                }
            }

            @Override
            public void onTowerDestroyed(
                    ClashMatchState.TowerSlot slot, ClashMatchState.DamageResult res) {
                if (towerVisuals != null) {
                    towerVisuals.onTowerDestroyed(slot);
                }
                announceCrownTaken(slot.team().opposite());
                updateBossBar();
                updateHud();
            }

            @Override
            public void onKingActivated(ClashTeam team) {
                if (towerVisuals != null) {
                    towerVisuals.onKingActivated(team);
                }
                announceKingActivated(team);
            }

            @Override
            public void onPhaseChanged(ClashMatchState.TickResult tickResult) {
                announcePhaseTransition(tickResult.currentPhase());
                updateBossBar();
                updateHud();
            }

            @Override
            public void onMatchFinished(ClashTeam winner) {
                finish(winner);
            }
        };
    }

    private void announceCrownTaken(ClashTeam scorer) {
        int blueCrowns = matchState.crowns(ClashTeam.BLUE);
        int redCrowns = matchState.crowns(ClashTeam.RED);
        Component scorerLabel = teamLabel(scorer);
        Title title =
                Title.title(
                        I18n.tr("clash.event.crown_taken.title").color(scorer.color()),
                        I18n.tr(
                                        "clash.event.crown_taken.subtitle",
                                        teamLabel(ClashTeam.BLUE),
                                        blueCrowns,
                                        redCrowns,
                                        teamLabel(ClashTeam.RED))
                                .color(NamedTextColor.WHITE),
                        EVENT_TITLE_TIMES);
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.showTitle(title);
            viewer.playSound(viewer.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.45f, 1.35f);
            viewer.playSound(viewer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
        }
        services.messages()
                .broadcast(
                        I18n.tr(
                                "clash.event.crown_taken.chat",
                                scorerLabel,
                                blueCrowns,
                                redCrowns));
    }

    private void announceKingActivated(ClashTeam team) {
        Component label = teamLabel(team);
        Title title =
                Title.title(
                        I18n.tr("clash.event.king_active.title").color(NamedTextColor.GOLD),
                        I18n.tr("clash.event.king_active.subtitle", label)
                                .color(NamedTextColor.YELLOW),
                        EVENT_TITLE_TIMES);
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.showTitle(title);
            viewer.playSound(viewer.getLocation(), Sound.BLOCK_BELL_USE, 1.0f, 0.9f);
        }
        services.messages().broadcast(I18n.tr("clash.event.king_active.chat", label));
    }

    private void announcePhaseTransition(ClashMatchState.Phase phase) {
        String titleKey;
        String subtitleKey;
        NamedTextColor color;
        Sound sound;
        float pitch;

        switch (phase) {
            case DOUBLE_ELIXIR -> {
                titleKey = "clash.event.double_elixir.title";
                subtitleKey = "clash.event.double_elixir.subtitle";
                color = NamedTextColor.LIGHT_PURPLE;
                sound = Sound.BLOCK_BEACON_ACTIVATE;
                pitch = 1.15f;
            }
            case OVERTIME -> {
                titleKey = "clash.event.overtime.title";
                subtitleKey = "clash.event.overtime.subtitle";
                color = NamedTextColor.RED;
                sound = Sound.ENTITY_ENDER_DRAGON_GROWL;
                pitch = 1.0f;
            }
            case TRIPLE_OVERTIME -> {
                titleKey = "clash.event.triple_overtime.title";
                subtitleKey = "clash.event.triple_overtime.subtitle";
                color = NamedTextColor.LIGHT_PURPLE;
                sound = Sound.BLOCK_BEACON_ACTIVATE;
                pitch = 1.4f;
            }
            case TIEBREAKER -> {
                titleKey = "clash.event.tiebreaker.title";
                subtitleKey = "clash.event.tiebreaker.subtitle";
                color = NamedTextColor.DARK_RED;
                sound = Sound.BLOCK_BELL_USE;
                pitch = 0.75f;
            }
            default -> {
                return;
            }
        }

        Title title =
                Title.title(
                        I18n.tr(titleKey).color(color),
                        I18n.tr(subtitleKey).color(NamedTextColor.YELLOW),
                        EVENT_TITLE_TIMES);
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.showTitle(title);
            viewer.playSound(viewer.getLocation(), sound, 0.85f, pitch);
        }
        services.messages().broadcast(I18n.tr(titleKey).color(color));
    }

    private void updateBossBar() {
        if (bossBar == null) {
            return;
        }
        if (stage == Stage.DECK_PICK) {
            bossBar.name(
                    I18n.tr("clash.bossbar.deck_pick", Math.max(0, deckPickRemainingSeconds))
                            .color(NamedTextColor.YELLOW));
            bossBar.color(BossBar.Color.YELLOW);
            bossBar.progress(
                    clampProgress(
                            (float) deckPickRemainingSeconds / Math.max(1, deckPickTotalSeconds)));
            return;
        }
        if (stage == Stage.COUNTDOWN) {
            bossBar.name(
                    I18n.tr("clash.bossbar.countdown", Math.max(0, countdownRemainingSeconds))
                            .color(NamedTextColor.GREEN));
            bossBar.color(BossBar.Color.GREEN);
            bossBar.progress(clampProgress((float) countdownRemainingSeconds / COUNTDOWN_SECONDS));
            return;
        }
        if (matchState == null) {
            return;
        }

        int blueCrowns = matchState.crowns(ClashTeam.BLUE);
        int redCrowns = matchState.crowns(ClashTeam.RED);
        String clock = formatClock(matchState.remainingClockSeconds());
        ClashMatchState.Phase phase = matchState.phase();

        if (phase == ClashMatchState.Phase.REGULAR) {
            bossBar.name(
                    I18n.tr("clash.bossbar.battle", blueCrowns, redCrowns, clock)
                            .color(NamedTextColor.WHITE));
            bossBar.color(BossBar.Color.BLUE);
            double totalReg =
                    Math.max(1, matchState.regularSeconds() + matchState.doubleElixirSeconds());
            bossBar.progress(
                    clampProgress((float) (matchState.remainingClockSeconds() / totalReg)));
        } else {
            Component banner = phaseBanner(phase);
            bossBar.name(
                    I18n.tr("clash.bossbar.battle_phase", blueCrowns, redCrowns, clock, banner)
                            .color(NamedTextColor.WHITE));
            switch (phase) {
                case DOUBLE_ELIXIR -> {
                    bossBar.color(BossBar.Color.PURPLE);
                    bossBar.progress(
                            clampProgress(
                                    (float)
                                            (matchState.remainingClockSeconds()
                                                    / Math.max(
                                                            1, matchState.doubleElixirSeconds()))));
                }
                case OVERTIME -> {
                    bossBar.color(BossBar.Color.RED);
                    bossBar.progress(
                            clampProgress(
                                    (float)
                                            (matchState.remainingClockSeconds()
                                                    / Math.max(1, matchState.overtimeSeconds()))));
                }
                case TRIPLE_OVERTIME -> {
                    bossBar.color(BossBar.Color.PINK);
                    bossBar.progress(
                            clampProgress(
                                    (float)
                                            (matchState.remainingClockSeconds()
                                                    / Math.max(1, matchState.overtimeSeconds()))));
                }
                default -> {
                    bossBar.color(BossBar.Color.RED);
                    bossBar.progress(1.0f);
                }
            }
        }
    }

    private void updateHud() {
        if (closed || matchState == null) {
            return;
        }
        Component title = I18n.tr("clash.name").color(NamedTextColor.GOLD);
        Component modeLabel = I18n.tr(mode2v2 ? "clash.mode.2v2" : "clash.mode.1v1");

        int readyCount = 0;
        int totalCommanders = Math.max(1, commanders.size());
        for (CommanderState state : commanders.values()) {
            if (state.ready) {
                readyCount++;
            }
        }

        for (CommanderState state : commanders.values()) {
            Player player = Bukkit.getPlayer(state.id);
            if (player == null || !player.isOnline()) {
                continue;
            }
            List<Component> lines = new ArrayList<>();
            lines.add(
                    I18n.tr("clash.hud.mode_team", modeLabel, teamLabel(state.team))
                            .color(state.team.color()));
            if (stage == Stage.DECK_PICK) {
                lines.add(
                        I18n.tr("clash.hud.deck_pick", Math.max(0, deckPickRemainingSeconds))
                                .color(NamedTextColor.YELLOW));
                lines.add(
                        I18n.tr("clash.hud.ready_count", readyCount, totalCommanders)
                                .color(NamedTextColor.GREEN));
            } else {
                int blueCrowns = matchState.crowns(ClashTeam.BLUE);
                int redCrowns = matchState.crowns(ClashTeam.RED);
                lines.add(
                        I18n.tr("clash.hud.crowns", blueCrowns, redCrowns)
                                .color(NamedTextColor.GOLD));
                if (state.deck != null) {
                    lines.add(
                            I18n.tr(
                                            "clash.hud.elixir",
                                            state.deck.wholeElixir(),
                                            matchState.elixirMultiplier())
                                    .color(NamedTextColor.LIGHT_PURPLE));
                    ClashCard next = state.deck.nextCard();
                    if (next != null) {
                        lines.add(
                                I18n.tr("clash.hud.next_card", I18n.tr(next.titleKey()))
                                        .color(NamedTextColor.AQUA));
                    }
                }
                ClashTeam enemy = state.team.opposite();
                lines.add(I18n.tr("clash.hud.enemy_towers").color(enemy.color()));
                lines.add(towerHpLine(enemy));
                lines.add(I18n.tr("clash.hud.your_towers").color(state.team.color()));
                lines.add(towerHpLine(state.team));
            }
            lines.add(
                    I18n.tr("clash.hud.opponent", opponentLabel(state.team))
                            .color(NamedTextColor.GRAY));
            services.sidebar().update(player, title, lines);
        }
    }

    private Component towerHpLine(ClashTeam team) {
        Component left = towerHpToken(ClashMatchState.TowerSlot.leftPrincessOf(team));
        Component king = towerHpToken(ClashMatchState.TowerSlot.kingOf(team));
        Component right = towerHpToken(ClashMatchState.TowerSlot.rightPrincessOf(team));
        return I18n.tr("clash.hud.tower_line", left, king, right).color(NamedTextColor.WHITE);
    }

    private Component towerHpToken(ClashMatchState.TowerSlot slot) {
        ClashMatchState.TowerState tower = matchState.tower(slot);
        if (tower.destroyed()) {
            return I18n.tr("clash.hud.tower_destroyed").color(NamedTextColor.DARK_GRAY);
        }
        int hp = (int) Math.ceil(tower.hp());
        NamedTextColor color =
                tower.hpRatio() > 0.5
                        ? NamedTextColor.GREEN
                        : (tower.hpRatio() > 0.25 ? NamedTextColor.YELLOW : NamedTextColor.RED);
        return Component.text(hp, color);
    }

    private Component opponentLabel(ClashTeam ownTeam) {
        ClashTeam enemy = ownTeam.opposite();
        List<String> names = new ArrayList<>();
        for (CommanderState state : commanders.values()) {
            if (state.team == enemy) {
                names.add(state.name);
            }
        }
        if (names.isEmpty()) {
            return I18n.tr("clash.battle.bot_opponent").color(enemy.color());
        }
        return Component.text(String.join(", ", names), enemy.color());
    }

    private static Component teamLabel(ClashTeam team) {
        return I18n.tr(team.i18nKey()).color(team.color());
    }

    private static Component phaseBanner(ClashMatchState.Phase phase) {
        return switch (phase) {
            case REGULAR -> I18n.tr("clash.phase.regular").color(NamedTextColor.GRAY);
            case DOUBLE_ELIXIR ->
                    I18n.tr("clash.phase.double_elixir").color(NamedTextColor.LIGHT_PURPLE);
            case OVERTIME -> I18n.tr("clash.phase.overtime").color(NamedTextColor.RED);
            case TRIPLE_OVERTIME ->
                    I18n.tr("clash.phase.triple_overtime").color(NamedTextColor.LIGHT_PURPLE);
            case TIEBREAKER -> I18n.tr("clash.phase.tiebreaker").color(NamedTextColor.DARK_RED);
            case FINISHED -> I18n.tr("clash.phase.tiebreaker").color(NamedTextColor.GOLD);
        };
    }

    private static String formatClock(double seconds) {
        int total = Math.max(0, (int) Math.ceil(seconds));
        int mins = total / 60;
        int secs = total % 60;
        return mins + ":" + (secs < 10 ? "0" : "") + secs;
    }

    private static float clampProgress(float value) {
        if (!Float.isFinite(value)) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (closed || world == null || !world.equals(player.getWorld())) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        int currentTick = Bukkit.getCurrentTick();
        if (state.lastInteractTick == currentTick) {
            return;
        }
        state.lastInteractTick = currentTick;

        int slot = player.getInventory().getHeldItemSlot();
        if (stage == Stage.DECK_PICK) {
            if (event.getAction().isRightClick() && slot == DECK_OPENER_SLOT) {
                deckMenu.open(player, state.selectedCards, state.ready, deckPickRemainingSeconds);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.15f);
            }
            return;
        }

        if (stage != Stage.BATTLE) {
            return;
        }

        if (slot == EMOTE_SLOT) {
            if (event.getAction().isLeftClick()) {
                cycleEmote(player, state);
            } else if (event.getAction().isRightClick()) {
                sendEmote(player, state);
            }
            return;
        }

        if (event.getAction().isRightClick() && slot >= 0 && slot < ClashDeck.HAND_SIZE) {
            tryDeployCard(player, state, slot);
        }
    }

    @Override
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (closed || world == null || !world.equals(player.getWorld())) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            return;
        }
        int currentTick = Bukkit.getCurrentTick();
        if (state.lastInteractTick == currentTick) {
            return;
        }
        state.lastInteractTick = currentTick;

        int slot = player.getInventory().getHeldItemSlot();
        if (stage == Stage.DECK_PICK && slot == DECK_OPENER_SLOT) {
            deckMenu.open(player, state.selectedCards, state.ready, deckPickRemainingSeconds);
        } else if (stage == Stage.BATTLE) {
            if (slot >= 0 && slot < ClashDeck.HAND_SIZE) {
                tryDeployCard(player, state, slot);
            } else if (slot == EMOTE_SLOT) {
                sendEmote(player, state);
            }
        }
    }

    private void tryDeployCard(Player player, CommanderState state, int slot) {
        if (state.deck == null || matchState == null || matchState.isFinished()) {
            return;
        }
        if (matchState.phase() == ClashMatchState.Phase.TIEBREAKER) {
            player.sendActionBar(I18n.tr("clash.deploy.failed").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.95f);
            return;
        }
        ClashCard card = state.deck.handCard(slot);
        if (!state.deck.canAfford(card)) {
            player.sendActionBar(
                    I18n.tr("clash.deploy.low_elixir", card.cost()).color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.15f);
            return;
        }
        Location target = ClashArena.raycastArenaFloor(player.getEyeLocation());
        if (target == null
                || !matchState.canDeploy(state.team, card, target.getX(), target.getZ())) {
            player.sendActionBar(I18n.tr("clash.deploy.invalid_zone").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.9f);
            return;
        }
        if (!simulation.deployCard(state.team, card, target.getX(), target.getZ(), simEvents)) {
            player.sendActionBar(I18n.tr("clash.deploy.failed").color(NamedTextColor.RED));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.9f);
            return;
        }
        state.deck.playSlot(slot);
        if (closed || stage != Stage.BATTLE) {
            return;
        }
        refreshHandSlots(player, state);
        syncElixirBar(player, state);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, 1.25f);
    }

    private void cycleEmote(Player player, CommanderState state) {
        state.emoteIndex = (state.emoteIndex + 1) % EMOTES.size();
        String key = EMOTES.get(state.emoteIndex);
        player.getInventory().setItem(EMOTE_SLOT, ClashDeckMenu.buildEmoteItem(key, player));
        player.sendActionBar(
                I18n.tr("clash.emote.selected", I18n.tr(key)).color(NamedTextColor.YELLOW));
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    private void sendEmote(Player player, CommanderState state) {
        if (simTicks - state.lastEmoteTick < EMOTE_COOLDOWN_TICKS) {
            player.sendActionBar(I18n.tr("clash.emote.cooldown").color(NamedTextColor.GRAY));
            return;
        }
        state.lastEmoteTick = simTicks;
        String key = EMOTES.get(state.emoteIndex);
        Sound sound = EMOTE_SOUNDS.get(state.emoteIndex);
        float pitch = EMOTE_PITCHES[state.emoteIndex];
        Component sender = Component.text(player.getName(), state.team.color());
        Component emote = I18n.tr(key).color(NamedTextColor.GOLD);
        services.messages().broadcast(I18n.tr("clash.emote.broadcast", sender, emote));
        for (Player viewer : services.session().audiencePlayers()) {
            viewer.playSound(viewer.getLocation(), sound, 0.75f, pitch);
        }
    }

    @Override
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (closed || world == null || !world.equals(player.getWorld())) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            return;
        }
        event.setCancelled(true);

        Inventory top = event.getView().getTopInventory();
        if (stage != Stage.DECK_PICK || !deckMenu.owns(top)) {
            return;
        }
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= top.getSize()) {
            return;
        }
        ClashDeckMenu.ClickResult click = deckMenu.inspectClick(top, player, rawSlot);
        switch (click.action()) {
            case SELECT_PRESET -> {
                state.selectedCards.clear();
                state.selectedCards.addAll(click.preset().cards());
                state.ready = false;
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.25f);
                deckMenu.refreshIfOpen(
                        player, state.selectedCards, state.ready, deckPickRemainingSeconds);
            }
            case TOGGLE_CARD -> {
                ClashCard card = click.card();
                if (state.selectedCards.contains(card)) {
                    state.selectedCards.remove(card);
                    state.ready = false;
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.9f);
                } else if (state.selectedCards.size() < ClashDeck.DECK_SIZE) {
                    state.selectedCards.add(card);
                    state.ready = false;
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.3f);
                } else {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                }
                deckMenu.refreshIfOpen(
                        player, state.selectedCards, state.ready, deckPickRemainingSeconds);
            }
            case CLEAR -> {
                state.selectedCards.clear();
                state.ready = false;
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.8f);
                deckMenu.refreshIfOpen(
                        player, state.selectedCards, state.ready, deckPickRemainingSeconds);
            }
            case TOGGLE_READY -> {
                if (state.selectedCards.size() != ClashDeck.DECK_SIZE) {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.95f);
                    return;
                }
                state.ready = !state.ready;
                if (state.ready) {
                    player.playSound(
                            player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, 1.4f);
                    services.messages()
                            .broadcast(
                                    I18n.tr(
                                                    "clash.deck_pick.ready",
                                                    Component.text(
                                                            player.getName(), state.team.color()))
                                            .color(NamedTextColor.GREEN));
                    if (allOnlineCommandersReady()) {
                        lockDecksAndStartCountdown();
                        return;
                    }
                } else {
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.95f);
                }
                deckMenu.refreshIfOpen(
                        player, state.selectedCards, state.ready, deckPickRemainingSeconds);
                updateHud();
            }
            case NONE -> {}
        }
    }

    @Override
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player
                && !closed
                && world != null
                && world.equals(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (closed || world == null || !world.equals(player.getWorld())) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            return;
        }
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        boolean blue = state.team == ClashTeam.BLUE;
        double minX = -ClashArena.HALF_X - ClashArena.COMMANDER_MARGIN_X;
        double maxX = ClashArena.HALF_X + ClashArena.COMMANDER_MARGIN_X;
        double minZ =
                blue
                        ? -ClashArena.HALF_Z - ClashArena.COMMANDER_MARGIN_Z
                        : -ClashArena.COMMANDER_RIVER_OVERHANG;
        double maxZ =
                blue
                        ? ClashArena.COMMANDER_RIVER_OVERHANG
                        : ClashArena.HALF_Z + ClashArena.COMMANDER_MARGIN_Z;
        double cx = Math.clamp(to.getX(), minX, maxX);
        double cy = Math.clamp(to.getY(), ClashArena.COMMANDER_MIN_Y, ClashArena.COMMANDER_MAX_Y);
        double cz = Math.clamp(to.getZ(), minZ, maxZ);
        if (cx != to.getX() || cy != to.getY() || cz != to.getZ()) {
            Location clamped = to.clone();
            clamped.setX(cx);
            clamped.setY(cy);
            clamped.setZ(cz);
            event.setTo(clamped);
        }
    }

    @Override
    public void onBlockBreak(BlockBreakEvent event) {
        if (world != null && world.equals(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onBlockPlace(BlockPlaceEvent event) {
        if (world != null && world.equals(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onEntityDamage(EntityDamageEvent event) {
        if (world != null && world.equals(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (world != null && world.equals(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onPrePlayerAttackEntity(PrePlayerAttackEntityEvent event) {
        if (world != null && world.equals(event.getPlayer().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (world != null && world.equals(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onDropItem(PlayerDropItemEvent event) {
        if (world != null && world.equals(event.getPlayer().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onPickupItem(EntityPickupItemEvent event) {
        if (world != null && world.equals(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onCraftItem(CraftItemEvent event) {
        if (world != null && world.equals(event.getWhoClicked().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (world != null && world.equals(event.getPlayer().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        if (world != null && world.equals(event.getPlayer().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onEntityMount(EntityMountEvent event) {
        if (world != null && world.equals(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    @Override
    public boolean arePlayersFriendly(Player first, Player second) {
        if (first == null || second == null) {
            return false;
        }
        CommanderState a = commanders.get(first.getUniqueId());
        CommanderState b = commanders.get(second.getUniqueId());
        return a != null && b != null && a.team == b.team;
    }

    @Override
    public boolean isInGame(Player player) {
        return !closed && player != null && commanders.containsKey(player.getUniqueId());
    }

    @Override
    public Location spectatorLocation(Player viewer) {
        return world == null ? null : ClashArena.spectatorSpawn(world);
    }

    @Override
    public void onParticipantQuit(Player player) {
        if (closed) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            return;
        }
        state.online = false;
        deckMenu.close(player);
        if (preview != null) {
            preview.remove(player.getUniqueId());
        }
        services.messages()
                .broadcast(
                        I18n.tr(
                                        "clash.player.left",
                                        Component.text(player.getName(), state.team.color()))
                                .color(NamedTextColor.YELLOW));
        if (!anyCommanderOnline()) {
            services.session().endGame(EndReason.ALL_PLAYERS_LEFT);
            return;
        }
        if (stage == Stage.DECK_PICK && allOnlineCommandersReady()) {
            lockDecksAndStartCountdown();
        }
    }

    @Override
    public void onParticipantLeave(Player player) {
        if (closed) {
            return;
        }
        deckMenu.close(player);
        if (preview != null) {
            preview.remove(player.getUniqueId());
        }
        CommanderState removed = commanders.remove(player.getUniqueId());
        if (removed == null) {
            return;
        }
        services.messages()
                .broadcast(
                        I18n.tr(
                                        "clash.player.forfeit",
                                        Component.text(player.getName(), removed.team.color()))
                                .color(NamedTextColor.YELLOW));

        if (commanders.isEmpty()) {
            services.session().endGame(EndReason.ALL_PLAYERS_LEFT);
            return;
        }
        if (bot == null && !hasHumanOnTeam(removed.team)) {
            finish(removed.team.opposite());
            return;
        }
        if (stage == Stage.DECK_PICK && allOnlineCommandersReady()) {
            lockDecksAndStartCountdown();
        }
    }

    @Override
    public void onParticipantRejoin(Player player) {
        if (closed || world == null) {
            return;
        }
        CommanderState state = commanders.get(player.getUniqueId());
        if (state == null) {
            services.playerState().resetForRound(player, GameMode.SPECTATOR);
            player.teleport(ClashArena.spectatorSpawn(world));
            if (bossBar != null) {
                services.bossBars().sync(player);
            }
            return;
        }
        state.online = true;
        prepareCommander(player, state);
        player.teleport(ClashArena.commanderSpawn(world, state.team));
        player.setAllowFlight(true);
        player.setFlying(true);
        if (bossBar != null) {
            services.bossBars().sync(player);
        }
        if (stage == Stage.DECK_PICK) {
            giveDeckPickItems(player);
            deckMenu.open(player, state.selectedCards, state.ready, deckPickRemainingSeconds);
        } else {
            if (state.deck == null) {
                state.deck =
                        new ClashDeck(
                                finalizeSelection(state.selectedCards),
                                config.startingElixir.get(),
                                random);
            }
            populateBattleHotbar(player, state);
            syncElixirBar(player, state);
            if (stage == Stage.BATTLE) {
                startPreviewFor(player, state);
            }
        }
        services.messages()
                .broadcast(
                        I18n.tr(
                                        "clash.player.rejoin",
                                        Component.text(player.getName(), state.team.color()))
                                .color(NamedTextColor.GREEN));
        updateHud();
    }

    private boolean anyCommanderOnline() {
        for (CommanderState state : commanders.values()) {
            if (state.online) {
                return true;
            }
        }
        return false;
    }

    private void finish(ClashTeam winner) {
        if (closed || stage == Stage.ENDED) {
            return;
        }
        stage = Stage.ENDED;

        int blueCrowns = matchState != null ? matchState.crowns(ClashTeam.BLUE) : 0;
        int redCrowns = matchState != null ? matchState.crowns(ClashTeam.RED) : 0;
        Component scoreSub =
                I18n.tr("clash.result.subtitle", blueCrowns, redCrowns).color(NamedTextColor.WHITE);

        List<String> winnerNames = new ArrayList<>();
        if (winner != null) {
            for (CommanderState state : commanders.values()) {
                if (state.team == winner) {
                    winnerNames.add(state.name);
                    services.award("clash", state.id, 3);
                }
            }
        }

        for (Player viewer : services.session().audiencePlayers()) {
            CommanderState state = commanders.get(viewer.getUniqueId());
            Component mainTitle;
            Sound sound;
            if (winner == null) {
                mainTitle = I18n.tr("clash.result.draw.title").color(NamedTextColor.YELLOW);
                sound = Sound.BLOCK_NOTE_BLOCK_BASS;
            } else if (state == null || state.team == winner) {
                mainTitle = I18n.tr("clash.result.victory.title").color(NamedTextColor.GREEN);
                sound = Sound.UI_TOAST_CHALLENGE_COMPLETE;
            } else {
                mainTitle = I18n.tr("clash.result.defeat.title").color(NamedTextColor.RED);
                sound = Sound.ENTITY_WITHER_DEATH;
            }
            viewer.showTitle(Title.title(mainTitle, scoreSub, END_TITLE_TIMES));
            viewer.playSound(viewer.getLocation(), sound, 0.7f, 1.0f);
        }

        if (winner == null) {
            result =
                    I18n.tr("clash.result.draw", blueCrowns, redCrowns)
                            .color(NamedTextColor.YELLOW);
            summaryLines =
                    List.of(
                            result,
                            I18n.tr("clash.summary.score", blueCrowns, redCrowns)
                                    .color(NamedTextColor.GRAY));
        } else {
            Component winnerLabel =
                    winnerNames.isEmpty()
                            ? I18n.tr("clash.battle.bot_opponent").color(winner.color())
                            : Component.text(String.join(", ", winnerNames), winner.color());
            result =
                    I18n.tr("clash.result.winner", winnerLabel, blueCrowns, redCrowns)
                            .color(NamedTextColor.GOLD);
            summaryLines =
                    List.of(
                            I18n.tr("clash.summary.winners", winnerLabel)
                                    .color(NamedTextColor.GREEN),
                            I18n.tr("clash.summary.score", blueCrowns, redCrowns)
                                    .color(NamedTextColor.GRAY));
        }

        services.session().endGame(EndReason.FINISHED);
    }

    @Override
    public void onEnd(EndReason reason) {
        closed = true;
        stage = Stage.ENDED;
        for (Player player : services.participants().onlinePlayers()) {
            deckMenu.close(player);
        }
        cleanupResources();
    }

    private void cleanupResources() {
        for (Player player : services.participants().onlinePlayers()) {
            deckMenu.close(player);
        }
        if (simTask != null) {
            simTask.cancel();
            simTask = null;
        }
        if (preview != null) {
            preview.clear();
            preview = null;
        }
        if (unitVisuals != null) {
            unitVisuals.clear();
            unitVisuals = null;
        }
        if (towerVisuals != null) {
            towerVisuals.clear();
            towerVisuals = null;
        }
        bot = null;
        bossBar = null;
    }

    @Override
    public Component globalResult() {
        return result;
    }

    @Override
    public List<Component> summary() {
        return summaryLines;
    }
}
