package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.game.RankedGame;
import me.petr1furious.potatominigames.core.game.SessionServices;
import me.petr1furious.potatominigames.core.text.TimeFormat;
import me.petr1furious.potatominigames.games.party.SumoCombat;
import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

final class BridgesSession extends DuoSession {
    private static final int STOCK = 24;
    private final SumoCombat combat = new SumoCombat();
    private final BridgesRound match = new BridgesRound();
    private BridgesArena arena;
    private BridgesRound.Layout layout;
    private final BridgesPlatform.Rotation platforms;
    private BridgesPlatform platform;
    private boolean persistent;
    private List<UUID> runners;
    private long restartAt;

    BridgesSession(SessionServices s, DuoConfig c, BridgesPlatform.Rotation platforms) {
        super(s, c, "bridges", false);
        this.platforms = platforms;
    }

    @Override
    void buildArena() {
        runners = List.copyOf(names.keySet());
        world.setGameRule(GameRules.PVP, true);
        // The Classic wool bridge uses "straight". The legacy "classic" ID selects Casual.
        String variant =
                services.session().game() instanceof RankedGame
                        ? "straight"
                        : services.option("variant");
        persistent = "persistent".equals(variant);
        layout = BridgesRound.Layout.initial(variant, random);
        platform = platforms.choose(layout, random);
        arena = new BridgesArena(world, platform);
        arena.reset(layout);
    }

    @Override
    Location spawn(int index, int count) {
        var id = runners.get(index);
        int side = side(id);
        int place = team(side).indexOf(id);
        int lane = (place + 1) / 2 * (place % 2 == 0 ? -1 : 1);
        return arena.spawn(side).add(0, 0, Math.floorMod(lane + 5, 11) - 5);
    }

    @Override
    Location viewpoint() {
        return new Location(world, .5, BridgesRound.FLOOR + 14, 19.5, 180, 38);
    }

    @Override
    double outHeight() {
        return BridgesRound.FLOOR - 20;
    }

    @Override
    int durationSeconds() {
        return 300;
    }

    @Override
    Component instructions() {
        String rules =
                layout == BridgesRound.Layout.STRAIGHT
                        ? "duo.bridges.straight"
                        : persistent ? "duo.bridges.persistent" : "duo.bridges.classic";
        Component text =
                I18n.tr("duo.bridges.rules", BridgesRound.TARGET)
                        .append(Component.space())
                        .append(I18n.tr(rules));
        if (layout == BridgesRound.Layout.STRAIGHT) {
            text =
                    text.append(Component.space())
                            .append(
                                    I18n.tr(
                                            "duo.bridges.tip."
                                                    + platform.name()
                                                            .toLowerCase(java.util.Locale.ROOT)));
        }
        return text;
    }

    private int side(Player player) {
        return side(player.getUniqueId());
    }

    private Material wool(Player player) {
        return side(player) == 0 ? Material.RED_WOOL : Material.BLUE_WOOL;
    }

    @Override
    void preparePlayer(Player player) {
        player.setNoDamageTicks(0);
        var inventory = player.getInventory();
        var shears = new ItemStack(Material.SHEARS);
        shears.editMeta(meta -> meta.setUnbreakable(true));
        inventory.setItem(0, new ItemStack(wool(player), STOCK));
        inventory.setItem(1, shears);
        inventory.setHeldItemSlot(0);
    }

    private void returnHome(Player player) {
        teleport(player, spawn(runners.indexOf(player.getUniqueId()), runners.size()));
        player.getInventory().setItem(0, new ItemStack(wool(player), STOCK));
    }

    @Override
    void playTick(long elapsed) {
        if (restartAt != 0) {
            if (elapsed < restartAt) return;
            releaseMovement();
            restartAt = 0;
            for (Player runner : alivePlayers())
                runner.playSound(runner.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, .7f, 1.6f);
        }

        boolean red = false, blue = false;
        String scorer = "";
        for (Player runner : alivePlayers()) {
            Location at = runner.getLocation();
            if (!world.equals(at.getWorld()) || at.getY() < layout.fallLimit()) {
                returnHome(runner);
                runner.playSound(runner.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, .6f, .6f);
                continue;
            }
            if (platform.inGoal(side(runner), at.getBlockX(), at.getY(), at.getBlockZ())) {
                scorer = runner.getName();
                if (side(runner) == 0) red = true;
                else blue = true;
            }
        }
        if (!red && !blue) return;
        match.score(red, blue);
        Component goal =
                red && blue
                        ? I18n.tr("duo.bridges.simultaneous")
                        : I18n.tr("duo.bridges.goal", scorer);
        say(goal);
        if (match.won() || remainingRoundTicks() == 0) {
            finish(winners());
            return;
        }

        restartAt = elapsed + 40;
        combat.reset();
        for (Player runner : alivePlayers()) {
            returnHome(runner);
            freezeMovement(runner);
            runner.playSound(runner.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, .8f, 1.2f);
        }
        var next = layout.afterGoal(random, persistent);
        if (next != layout) {
            layout = next;
            arena.reset(layout);
        }
        announceTitle(goal, scoreLine(), 2);
    }

    private boolean active(Player player) {
        return playing() && restartAt == 0 && alive(player) && world.equals(player.getWorld());
    }

    @Override
    protected void handleDamage(EntityDamageEvent event) {
        if (!world.equals(event.getEntity().getWorld())) return;
        event.setCancelled(true);
        if (!(event instanceof EntityDamageByEntityEvent hit)
                || !(hit.getDamager() instanceof Player attacker)
                || !(hit.getEntity() instanceof Player victim)
                || attacker == victim
                || arePlayersFriendly(attacker, victim)
                || !active(attacker)
                || !active(victim)) return;
        var away = victim.getLocation().toVector().subtract(attacker.getLocation().toVector());
        if (away.clone().setY(0).lengthSquared() < 1.0e-6)
            away = attacker.getLocation().getDirection();
        combat.hit(victim, away, attacker.isSprinting(), 0, Bukkit.getCurrentTick());
    }

    @Override
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!active(event.getPlayer())) event.setCancelled(true);
    }

    @Override
    protected void handleBlockPlace(BlockPlaceEvent event) {
        if (!active(event.getPlayer())
                || !event.canBuild()
                || event.getBlock().getType() != wool(event.getPlayer())
                || !event.getBlockReplacedState().getType().isAir()
                || !arena.place(event.getBlock(), layout)) {
            event.setCancelled(true);
            if (active(event.getPlayer()))
                event.getPlayer().sendActionBar(I18n.tr("duo.bridges.limit"));
        }
    }

    @Override
    protected void handleBlockBreak(BlockBreakEvent event) {
        if (!active(event.getPlayer()) || !arena.breakWool(event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        event.setDropItems(false);
        event.setExpToDrop(0);
    }

    @Override
    List<UUID> winners() {
        return match.leader() < 0 ? List.of() : team(match.leader());
    }

    @Override
    Component scoreLine() {
        return I18n.tr(
                "duo.bridges.score", teamNames(0), match.goals(0), match.goals(1), teamNames(1));
    }

    @Override
    Component status() {
        return I18n.tr(
                "duo.bridges.status",
                match.goals(0),
                match.goals(1),
                TimeFormat.clock((remainingRoundTicks() + 19) / 20));
    }

    @Override
    List<Component> sidebarLines(Player player, Component line) {
        String name = layout == BridgesRound.Layout.STRAIGHT ? platform.name() : layout.name();
        var map = I18n.tr("duo.bridges.map." + name.toLowerCase(java.util.Locale.ROOT));
        var board =
                layout == BridgesRound.Layout.STRAIGHT
                        ? I18n.tr("duo.bridges.board_straight", map)
                        : I18n.tr(
                                persistent
                                        ? "duo.bridges.board_persistent"
                                        : "duo.bridges.board_classic",
                                map);
        if (side(player) < 0) return List.of(scoreLine(), board, line);
        return List.of(
                board,
                side(player) == 0 ? I18n.tr("duo.bridges.blue") : I18n.tr("duo.bridges.red"),
                I18n.tr("duo.bridges.target", BridgesRound.TARGET),
                line,
                I18n.tr("duo.bridges.build"),
                I18n.tr("duo.bridges.sprint"));
    }
}
