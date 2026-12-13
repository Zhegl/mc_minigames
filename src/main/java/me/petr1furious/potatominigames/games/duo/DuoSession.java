package me.petr1furious.potatominigames.games.duo;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;

import me.petr1furious.potatominigames.core.command.CommandFailure;
import me.petr1furious.potatominigames.core.game.*;
import me.petr1furious.potatominigames.games.party.CountdownFreeze;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;
import java.util.logging.Level;

/** One fixed pair per disposable world. Only completed games award points. */
abstract class DuoSession implements GameSession {
    final SessionServices services;
    final Random random = new Random();
    final Map<UUID, String> names = new LinkedHashMap<>();
    final Component title;
    World world;
    private final String id;
    private final boolean coop;
    private final int countdown;
    private final CountdownFreeze freeze = new CountdownFreeze();
    private long clock;
    private BukkitTask ticker;
    private BossBar bar;
    private boolean stopped, teleporting;
    private List<Component> results = List.of();

    DuoSession(SessionServices s, DuoConfig c, String mode, boolean coop) {
        services = s;
        id = mode;
        this.coop = coop;
        title = I18n.tr("duo.menu.title." + mode).color(NamedTextColor.AQUA);
        countdown = c.countdownSeconds.get() * 20;
    }

    abstract void buildArena();

    abstract Location spawn(int index, int count);

    abstract Location viewpoint();

    abstract double outHeight();

    abstract int durationSeconds();

    abstract Component instructions();

    abstract void playTick(long elapsed);

    abstract Component status();

    abstract List<Component> sidebarLines(Player player, Component line);

    abstract List<UUID> winners();

    abstract Component scoreLine();

    void preparePlayer(Player p) {}

    void beginPlay() {}

    void cleanup() {}

    long arenaTime() {
        return 6000;
    }

    final long elapsed() {
        return Math.max(0, clock - countdown);
    }

    final long remainingRoundTicks() {
        return Math.max(0, durationSeconds() * 20L - elapsed());
    }

    final boolean playing() {
        return !stopped && clock >= countdown;
    }

    final boolean alive(Player p) {
        return !stopped && names.containsKey(p.getUniqueId()) && p.isOnline() && !p.isDead();
    }

    final List<Player> alivePlayers() {
        return services.participants().onlinePlayers().stream().filter(this::alive).toList();
    }

    final void freezeMovement(Player p) {
        freeze.freeze(p);
    }

    final void releaseMovement() {
        freeze.releaseAll();
    }

    final void say(Component line) {
        services.messages().broadcast(line.colorIfAbsent(NamedTextColor.GOLD));
    }

    final void announceTitle(Component main, Component sub, int seconds) {
        var message =
                Title.title(
                        main,
                        sub,
                        Title.Times.times(
                                Duration.ZERO,
                                Duration.ofSeconds(seconds),
                                Duration.ofMillis(100)));
        for (Player p : services.session().audiencePlayers()) p.showTitle(message);
    }

    final void teleport(Player p, Location location) {
        teleporting = true;
        try {
            if (!p.teleport(location)) throw new IllegalStateException("Arena teleport failed");
        } finally {
            teleporting = false;
        }
        p.setFallDistance(0);
        p.setVelocity(new org.bukkit.util.Vector());
    }

    public final void onStart() throws CommandFailure {
        var players = services.participants().onlinePlayers();
        if (players.size() != 2 || services.participants().size() != 2)
            throw new CommandFailure(I18n.tr("duo.menu.pair"));
        for (Player p : players) names.put(p.getUniqueId(), p.getName());
        world =
                services.worlds()
                        .createVoid(
                                "duo_" + id + "_" + UUID.randomUUID().toString().replace("-", ""));
        services.arena().applyStandardGameRules(world);
        world.setTime(arenaTime());
        world.setStorm(false);
        world.setThundering(false);
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        try {
            buildArena();
            bar =
                    services.bossBars()
                            .create(
                                    title,
                                    coop ? BossBar.Color.GREEN : BossBar.Color.BLUE,
                                    BossBar.Overlay.PROGRESS);
            int index = 0;
            for (Player p : players) {
                if (p.isDead()) p.spigot().respawn();
                p.closeInventory();
                p.setItemOnCursor(null);
                services.playerState().resetForRound(p, GameMode.SURVIVAL);
                p.setAbsorptionAmount(0);
                preparePlayer(p);
                teleport(p, spawn(index++, 2));
                freezeMovement(p);
            }
            services.bossBars().showAll(bar);
            say(instructions());
            hud();
            ticker = Bukkit.getScheduler().runTaskTimer(services.plugin(), this::tick, 1L, 1L);
        } catch (RuntimeException failure) {
            onEnd(EndReason.ABORTED);
            throw failure;
        }
    }

    private void tick() {
        if (stopped || !services.session().isRunning()) return;
        try {
            clock++;
            if (clock < countdown) {
                if (clock % 20 == 0) hud();
                return;
            }
            if (clock == countdown) {
                releaseMovement();
                for (Player p : alivePlayers())
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, .7f, 1.6f);
                beginPlay();
            }
            playTick(elapsed());
            if (stopped) return;
            if (remainingRoundTicks() == 0) {
                finish(winners());
                return;
            }
            for (Player p : alivePlayers()) {
                if (!world.equals(p.getWorld()) || p.getLocation().getY() < outHeight())
                    teleport(p, spawn(new ArrayList<>(names.keySet()).indexOf(p.getUniqueId()), 2));
            }
            if (clock % 20 == 0) hud();
        } catch (RuntimeException failure) {
            services.plugin().getLogger().log(Level.SEVERE, "Duo round failed: " + id, failure);
            services.session().endGame(EndReason.ABORTED);
        }
    }

    private void hud() {
        Component line =
                playing() ? status() : I18n.tr("duo.menu.countdown", (countdown - clock) / 20);
        bar.name(title.append(Component.space()).append(line.colorIfAbsent(NamedTextColor.WHITE)));
        bar.progress(
                playing()
                        ? (float) remainingRoundTicks() / (durationSeconds() * 20)
                        : 1f - (float) clock / countdown);
        for (Player p : services.session().audiencePlayers())
            services.sidebar().update(p, title, sidebarLines(p, line));
    }

    final void finish(List<UUID> winners) {
        if (!playing()) return;
        Component outcome =
                coop
                        ? I18n.tr(winners.isEmpty() ? "duo.menu.failure" : "duo.menu.success")
                        : winners.isEmpty()
                                ? I18n.tr("duo.menu.draw")
                                : I18n.tr("duo.menu.winner", names.get(winners.getFirst()));
        results = List.of(outcome, scoreLine());
        for (UUID winner : winners) services.award("duo", winner, 3);
        services.session().endGame(EndReason.FINISHED);
    }

    public final List<Component> summary() {
        return results;
    }

    public final Component globalResult() {
        return results.isEmpty()
                ? null
                : title.append(Component.space()).append(results.getFirst());
    }

    public final Location spectatorLocation(Player viewer) {
        return viewpoint();
    }

    public final boolean isInGame(Player p) {
        return alive(p);
    }

    public final boolean arePlayersFriendly(Player a, Player b) {
        return coop;
    }

    public final void onEnd(EndReason reason) {
        if (stopped) return;
        stopped = true;
        if (ticker != null) ticker.cancel();
        releaseMovement();
        services.bossBars().hideAll();
        cleanup();
    }

    private void interrupt() {
        if (stopped) return;
        say(I18n.tr("duo.menu.interrupted"));
        services.session().endGame(EndReason.ABORTED);
    }

    public final void onParticipantQuit(Player p) {
        interrupt();
    }

    public final void onParticipantLeave(Player p) {
        interrupt();
    }

    public final void onPlayerDeath(PlayerDeathEvent e) {
        if (names.containsKey(e.getPlayer().getUniqueId())) interrupt();
    }

    public final void onPlayerMove(PlayerMoveEvent e) {
        if (!teleporting && alive(e.getPlayer()) && !freeze.hold(e)) handleMove(e);
    }

    protected void handleMove(PlayerMoveEvent e) {}

    public final void onPlayerJump(PlayerJumpEvent e) {
        freeze.onJump(e);
    }

    public final void onPlayerTeleport(PlayerTeleportEvent e) {
        if (!teleporting && alive(e.getPlayer())) e.setCancelled(true);
    }

    public final void onEntityDamage(EntityDamageEvent e) {
        if (world != null && world.equals(e.getEntity().getWorld())) handleDamage(e);
    }

    protected void handleDamage(EntityDamageEvent e) {
        e.setCancelled(true);
    }

    public final void onBlockPlace(BlockPlaceEvent e) {
        handleBlockPlace(e);
    }

    public final void onBlockBreak(BlockBreakEvent e) {
        handleBlockBreak(e);
    }

    protected void handleBlockPlace(BlockPlaceEvent e) {
        e.setCancelled(true);
    }

    protected void handleBlockBreak(BlockBreakEvent e) {
        e.setCancelled(true);
    }

    public void onPlayerInteract(PlayerInteractEvent e) {
        e.setCancelled(true);
    }

    public final void onFoodLevelChange(FoodLevelChangeEvent e) {
        e.setCancelled(true);
    }

    public final void onDropItem(PlayerDropItemEvent e) {
        e.setCancelled(true);
    }

    public final void onPickupItem(EntityPickupItemEvent e) {
        e.setCancelled(true);
    }

    public final void onSwapHandItems(PlayerSwapHandItemsEvent e) {
        e.setCancelled(true);
    }

    public final void onInventoryClick(InventoryClickEvent e) {
        e.setCancelled(true);
    }

    public final void onInventoryDrag(InventoryDragEvent e) {
        e.setCancelled(true);
    }
}
