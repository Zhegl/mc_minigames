package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.i18n.I18n;

import net.kyori.adventure.text.Component;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class KitchenArena {
    enum Kind {
        SUPPLY,
        BOARD,
        STOVE,
        COUNTER
    }

    record Station(Kind kind, int side, int index) {}

    static final int SPACING = 48;
    private static final int Y = 80;
    private static final Material[] COLORS = {
        Material.LIGHT_BLUE_CONCRETE, Material.ORANGE_CONCRETE
    };
    private static final Material[][] INGREDIENTS = {
        {Material.CARROT, Material.POTATO, Material.BEETROOT, Material.RED_MUSHROOM},
        {Material.CHICKEN, Material.COD, Material.BEEF, Material.PORKCHOP}
    };
    private final World world;
    private final int origin;
    private final Map<Block, Station> stations = new HashMap<>();
    private final List<Display> displays = new ArrayList<>();
    private final TextDisplay[] boards = new TextDisplay[2];
    private final ItemDisplay[][] icons = new ItemDisplay[2][2];

    KitchenArena(World world, int pair) {
        this.world = world;
        origin = pair * SPACING;
    }

    static Material ingredient(int side, int index) {
        return INGREDIENTS[side][index];
    }

    Location spawn(int side) {
        return new Location(
                world, origin + (side == 0 ? -3.5 : 4.5), Y + 1, .5, side == 0 ? 90 : -90, 5);
    }

    Location viewpoint() {
        return new Location(world, origin + .5, Y + 13, 10, 180, 55);
    }

    private Block put(int x, int y, int z, Material material) {
        Block b = world.getBlockAt(origin + x, Y + y, z);
        b.setType(material, false);
        return b;
    }

    // Keep the rotating item clear of both the station top and the wall behind it.
    static Location iconLocation(Location station, BlockFace front) {
        return station.clone().add(.5 + .35 * front.getModX(), 1 + .85, .5 + .35 * front.getModZ());
    }

    // Mount labels parallel to the face, clear of the block and below the rotating icon.
    static Location labelLocation(Location station, BlockFace front) {
        return station.clone()
                .add(.5 + .55 * front.getModX(), .12, .5 + .55 * front.getModZ())
                .setDirection(front.getDirection());
    }

    private TextDisplay label(Block station, BlockFace front, Component title) {
        TextDisplay display =
                world.spawn(
                        labelLocation(station.getLocation(), front),
                        TextDisplay.class,
                        d -> {
                            d.setPersistent(false);
                            d.setBillboard(Display.Billboard.FIXED);
                            d.setShadowed(true);
                            d.setBrightness(new Display.Brightness(15, 15));
                            d.setLineWidth(108);
                            d.text(title);
                        });
        displays.add(display);
        return display;
    }

    void localizeBoard(int side, Player chef) {
        boards[side].text(I18n.render(I18n.tr("duo.kitchen.board"), chef));
    }

    private ItemDisplay icon(Block station, BlockFace front, Material material) {
        ItemDisplay display =
                world.spawn(
                        iconLocation(station.getLocation(), front),
                        ItemDisplay.class,
                        d -> {
                            d.setBillboard(Display.Billboard.CENTER);
                            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                            d.setBrightness(new Display.Brightness(15, 15));
                            d.setItemStack(new ItemStack(material));
                            d.setPersistent(false);
                        });
        displays.add(display);
        return display;
    }

    void build() {
        for (int x = -9; x <= 9; x++)
            for (int z = -11; z <= 11; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                Material floor = (x + z) % 2 == 0 ? Material.QUARTZ_BLOCK : Material.SMOOTH_STONE;
                if (ax == 4 && az >= 3) floor = COLORS[z < 0 ? 0 : 1];
                put(x, 0, z, floor);
                if (ax == 9 || az == 11) {
                    int stripe = ax == 9 ? az : ax;
                    put(x, 1, z, Material.DARK_OAK_PLANKS);
                    put(x, 2, z, Material.SPRUCE_PLANKS);
                    put(x, 3, z, stripe % 4 == 0 ? Material.SEA_LANTERN : Material.GLASS);
                    put(x, 4, z, stripe % 2 == 0 ? Material.RED_WOOL : Material.WHITE_WOOL);
                    put(x, 5, z, Material.DARK_OAK_PLANKS);
                } else if (x == 0) {
                    put(x, 1, z, Material.POLISHED_ANDESITE);
                    for (int y = 2; y <= 5; y++)
                        put(
                                x,
                                y,
                                z,
                                y == 4 && az % 4 == 0
                                        ? Material.SEA_LANTERN
                                        : Material.SMOOTH_QUARTZ);
                }
            }
        for (int side = 0; side < 2; side++) {
            int dir = side == 0 ? -1 : 1;
            BlockFace towardPantry = dir < 0 ? BlockFace.WEST : BlockFace.EAST;
            Station board = new Station(Kind.BOARD, side, 0);
            stations.put(put(dir, 1, 0, Material.STRIPPED_OAK_WOOD), board);
            Block surface = put(dir, 2, 0, Material.BIRCH_SLAB);
            stations.put(surface, board);
            icon(surface, towardPantry, Material.SHEARS);
            boards[side] = label(surface, towardPantry, Component.empty());
            for (int n = 0; n < KitchenRound.PANTRY_SIZE; n++) {
                int z = n * 4 - 6;
                Station supply = new Station(Kind.SUPPLY, side, n);
                stations.put(put(dir * 8, 1, z, Material.SPRUCE_PLANKS), supply);
                Block barrel = put(dir * 8, 2, z, Material.BARREL);
                stations.put(barrel, supply);
                icon(barrel, towardPantry.getOppositeFace(), ingredient(side, n));
                label(
                        barrel,
                        towardPantry.getOppositeFace(),
                        Component.translatable(ingredient(side, n).translationKey()));
            }
            for (int lane = 0; lane < 2; lane++) {
                int end = lane == 0 ? -1 : 1;
                Station stove = new Station(Kind.STOVE, side, lane);
                for (int z = 2; z <= 4; z++) {
                    stations.put(put(dir, 1, end * z, COLORS[lane]), stove);
                    Block top = put(dir, 2, end * z, z == 3 ? Material.SMOKER : COLORS[lane]);
                    stations.put(top, stove);
                    if (z == 3) icons[side][lane] = icon(top, towardPantry, Material.BOWL);
                }
                Station counter = new Station(Kind.COUNTER, side, lane);
                for (int x = 2; x <= 6; x++) {
                    stations.put(put(dir * x, 1, end * 10, COLORS[lane]), counter);
                    Block top =
                            put(dir * x, 2, end * 10, x == 4 ? Material.GOLD_BLOCK : COLORS[lane]);
                    stations.put(top, counter);
                    if (x == 4)
                        icon(top, end < 0 ? BlockFace.SOUTH : BlockFace.NORTH, Material.BELL);
                }
            }
        }
    }

    Station station(Block block) {
        return stations.get(block);
    }

    // World displays are shared. Only the public appliance state may affect them.
    void refresh(int lane, KitchenRound.Phase phase) {
        Material icon =
                switch (phase) {
                    case CLOSED -> Material.BARRIER;
                    case PREP -> Material.BOWL;
                    case COOKING -> Material.CLOCK;
                    case READY -> Material.RABBIT_STEW;
                    case CARRIED -> Material.BELL;
                };
        for (int side = 0; side < 2; side++) {
            icons[side][lane].setItemStack(new ItemStack(icon));
        }
    }

    void close() {
        displays.forEach(Display::remove);
        displays.clear();
    }
}
