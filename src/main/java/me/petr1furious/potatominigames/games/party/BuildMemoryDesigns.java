package me.petr1furious.potatominigames.games.party;

import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Material;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One line per horizontal layer, starting at the floor. Spaces separate rows from north to south.
 */
final class BuildMemoryDesigns {
    private BuildMemoryDesigns() {}

    private record Tile(char symbol, MemoryBlock block) {}

    private static Tile tile(char symbol, Material material, String... properties) {
        return new Tile(symbol, MemoryBlock.of(material, properties));
    }

    // Related parts (roof, body, trim) change together, never independently.
    private static Material pick(int style, Material... options) {
        return options[style % options.length];
    }

    private static BuildMemoryPattern design(
            String key, int size, List<String> layers, Tile... tiles) {
        Map<Character, MemoryBlock> palette = new HashMap<>();
        for (var tile : tiles) {
            if (palette.put(tile.symbol(), tile.block()) != null)
                throw new IllegalArgumentException("Duplicate symbol in " + key);
        }
        Map<BuildMemoryPattern.Cell, MemoryBlock> cells = new HashMap<>();
        for (int y = 0; y < layers.size(); y++) {
            String[] rows = layers.get(y).split(" ");
            for (int z = 0; z < rows.length; z++) {
                for (int x = 0; x < rows[z].length(); x++) {
                    char symbol = rows[z].charAt(x);
                    if (symbol == '.') continue;
                    var block = palette.get(symbol);
                    if (block == null)
                        throw new IllegalArgumentException(
                                "Unknown symbol " + symbol + " in " + key);
                    cells.put(new BuildMemoryPattern.Cell(x, y, z), block);
                }
            }
        }
        return new BuildMemoryPattern(
                I18n.tr("party.rounds.build_memory.model." + key), cells, size);
    }

    static BuildMemoryPattern generate(int model, int style, int size) {
        return switch (model) {
            case 0 ->
                    design(
                            "penguin",
                            size,
                            List.of(".o.o. .bbb.", "bwwwb .bbb.", ".sss. .bbb.", ".bob. .bbb."),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL),
                            tile('o', Material.ORANGE_CONCRETE),
                            tile(
                                    's',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.YELLOW_CONCRETE)));
            case 1 ->
                    design(
                            "jukebox",
                            size,
                            List.of("hhh hhh", "xbx hhh", "xfx hhh", ".b. .b."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.BROWN_CONCRETE,
                                            Material.SPRUCE_PLANKS,
                                            Material.POLISHED_BLACKSTONE,
                                            Material.POLISHED_ANDESITE)),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.REDSTONE_BLOCK,
                                            Material.GOLD_BLOCK,
                                            Material.SEA_LANTERN,
                                            Material.LIME_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('f', Material.GOLD_BLOCK));
            case 2 ->
                    design(
                            "lighthouse",
                            size,
                            List.of(".s. sss sss", ".x. xxx .x.", ".w. www .w.", "... .l. ..."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.GREEN_CONCRETE,
                                            Material.ORANGE_CONCRETE)),
                            tile('w', Material.WHITE_WOOL),
                            tile('s', Material.POLISHED_ANDESITE),
                            tile('l', Material.SEA_LANTERN));
            case 3 ->
                    design(
                            "plane_rocket",
                            size,
                            List.of(
                                    "..x.. x.b.x ..x..",
                                    "..w.. xwwwx ..w..",
                                    "..s.. .www. ..w..",
                                    "..x.. .xxx. ..x.."),
                            tile('w', Material.WHITE_WOOL),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.ORANGE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.SEA_LANTERN));
            case 4 ->
                    design(
                            "mouse",
                            size,
                            List.of(
                                    "..p. .ggg .ggg ..g. ..p.",
                                    ".... .bgb .ggg .... ....",
                                    ".... .... .p.p .... ...."),
                            tile(
                                    'g',
                                    pick(
                                            style,
                                            Material.LIGHT_GRAY_CONCRETE,
                                            Material.BROWN_CONCRETE,
                                            Material.GRAY_CONCRETE,
                                            Material.WHITE_CONCRETE)),
                            tile('p', Material.PINK_CONCRETE),
                            tile('b', Material.BLACK_WOOL));
            case 5 ->
                    design(
                            "cake",
                            size,
                            List.of("ooo ooo ooo", "www www www", "r.r .c. r..", "... .t. ..."),
                            tile('o', Material.BIRCH_PLANKS),
                            tile('w', Material.WHITE_WOOL),
                            tile('r', Material.RED_NETHER_BRICK_SLAB),
                            tile(
                                    'c',
                                    pick(
                                            style,
                                            Material.PINK_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.PURPLE_CONCRETE)),
                            tile('t', Material.TORCH));
            case 6 ->
                    design(
                            "bee",
                            size,
                            List.of(
                                    ".yyy. .yyy. .bbb. .yyy.",
                                    ".byb. .yyy. .bbb. .yyy.",
                                    "..... ..... ww.ww ....."),
                            tile(
                                    'y',
                                    pick(
                                            style,
                                            Material.YELLOW_WOOL,
                                            Material.ORANGE_WOOL,
                                            Material.WHITE_WOOL,
                                            Material.LIME_WOOL)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.QUARTZ_SLAB));
            case 7 ->
                    design(
                            "book",
                            size,
                            List.of("x.x.x xxxxx x.x.x", "twcwu twcwu twcwu", "..... ..... ..c.."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.GREEN_CONCRETE,
                                            Material.BROWN_CONCRETE)),
                            tile('w', Material.QUARTZ_SLAB),
                            tile('t', Material.QUARTZ_STAIRS, "facing=west"),
                            tile('u', Material.QUARTZ_STAIRS, "facing=east"),
                            tile('c', Material.YELLOW_CONCRETE));
            case 8 ->
                    design(
                            "tractor",
                            size,
                            List.of("b..b .xx. b..b", "xxxx sxxx xxxx", "..b. .f.. ..b."),
                            tile('b', Material.BLACK_WOOL),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.GREEN_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.BLUE_CONCRETE)),
                            tile('f', Material.IRON_BARS),
                            tile('s', Material.SEA_LANTERN));
            case 9 ->
                    design(
                            "sundae",
                            size,
                            List.of(".s. sqs .s.", "... .q. ...", ".q. qxq .q.", ".x. yyr .x."),
                            tile('q', Material.QUARTZ_BLOCK),
                            tile('s', Material.QUARTZ_SLAB),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.PINK_WOOL,
                                            Material.LIGHT_BLUE_WOOL,
                                            Material.YELLOW_WOOL,
                                            Material.LIME_WOOL)),
                            tile('y', Material.WHITE_WOOL),
                            tile('r', Material.RED_WOOL));
            case 10 ->
                    design(
                            "tent",
                            size,
                            List.of(
                                    "..m.. xx.xx xx.xx xx.xx",
                                    "..t.. .x.x. .x.x. .x.x.",
                                    "..... .xxx. .xxx. .xxx."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.LIME_CONCRETE)),
                            tile('m', Material.MAGMA_BLOCK),
                            tile('t', Material.TORCH));
            case 11 ->
                    design(
                            "pet_house",
                            size,
                            List.of(
                                    "..a. .h.h .h.h .hhh",
                                    ".... .h.h .h.h .hhh",
                                    ".... .lhu .lhu .lhu",
                                    ".... ..x. ..x. ..x."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.OAK_PLANKS,
                                            Material.SPRUCE_PLANKS,
                                            Material.BIRCH_PLANKS,
                                            Material.CHERRY_PLANKS)),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.ORANGE_CONCRETE)),
                            tile('a', Material.QUARTZ_SLAB),
                            tile('l', Material.OAK_STAIRS, "facing=east"),
                            tile('u', Material.OAK_STAIRS, "facing=west"));
            case 12 ->
                    design(
                            "owl",
                            size,
                            List.of(
                                    "hhhhh ..... .....",
                                    ".ggg. .ggg. .....",
                                    "..o.. ggggg .ggg.",
                                    "..... .bgb. .ggg."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.SPRUCE_LOG,
                                            Material.OAK_LOG,
                                            Material.SPRUCE_LOG,
                                            Material.OAK_LOG),
                                    "axis=x"),
                            tile('b', Material.BLACK_WOOL),
                            tile(
                                    'g',
                                    pick(
                                            style,
                                            Material.BROWN_WOOL,
                                            Material.LIGHT_GRAY_WOOL,
                                            Material.WHITE_WOOL,
                                            Material.ORANGE_WOOL)),
                            tile('o', Material.ORANGE_CONCRETE));
            case 13 ->
                    design(
                            "couch_tv",
                            size,
                            List.of(".a.a. .....", "hsssh hbbbh", "hsssh hbbbh", ".f.f. ....."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.BROWN_CONCRETE,
                                            Material.GRAY_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.PURPLE_CONCRETE)),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('b', Material.POLISHED_BLACKSTONE),
                            tile('a', Material.POLISHED_ANDESITE_SLAB),
                            tile('f', Material.IRON_BARS));
            case 14 ->
                    design(
                            "ice_pop",
                            size,
                            List.of(".h.", "xxx", "xww", "xxx"),
                            tile('h', Material.OAK_PLANKS),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.PINK_WOOL,
                                            Material.LIGHT_BLUE_WOOL,
                                            Material.LIME_WOOL,
                                            Material.ORANGE_WOOL)),
                            tile('w', Material.WHITE_WOOL));
            case 15 ->
                    design(
                            "cactus",
                            size,
                            List.of(".t. .t.", ".g. .g.", "ggg ...", "f.g ..."),
                            tile(
                                    't',
                                    pick(
                                            style,
                                            Material.RED_TERRACOTTA,
                                            Material.ORANGE_TERRACOTTA,
                                            Material.PINK_TERRACOTTA,
                                            Material.BLUE_TERRACOTTA)),
                            tile('g', Material.GREEN_WOOL),
                            tile(
                                    'f',
                                    pick(
                                            style,
                                            Material.PINK_WOOL,
                                            Material.YELLOW_WOOL,
                                            Material.RED_WOOL,
                                            Material.WHITE_WOOL)));
            case 16 ->
                    design(
                            "headphones",
                            size,
                            List.of("....f b...b", "..... xb.bx", "..... x...x", "..... aaaaa"),
                            tile('b', Material.BLACK_CONCRETE),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.PURPLE_CONCRETE,
                                            Material.LIME_CONCRETE)),
                            tile('a', Material.LIGHT_GRAY_CONCRETE),
                            tile('f', Material.IRON_BARS));
            case 17 ->
                    design(
                            "rubber_boots",
                            size,
                            List.of("b.b b.b", "x.x x.x", "... x.x", "... w.w"),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.YELLOW_CONCRETE,
                                            Material.RED_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE)),
                            tile('b', Material.BLACK_CONCRETE),
                            tile('w', Material.WHITE_WOOL));
            case 18 ->
                    design(
                            "tulip",
                            size,
                            List.of(".m.", "ff.", "xfx", "xxx"),
                            tile('f', Material.GREEN_CONCRETE),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.PURPLE_CONCRETE)),
                            tile('m', Material.MOSS_BLOCK));
            case 19 ->
                    design(
                            "snack",
                            size,
                            List.of("wwwf www.", "xbx. xbx."),
                            tile('w', Material.WHITE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.ORANGE_CONCRETE,
                                            Material.RED_CONCRETE,
                                            Material.PINK_WOOL,
                                            Material.ORANGE_WOOL)),
                            tile('f', Material.LIME_CONCRETE));
            case 20 ->
                    design(
                            "racing_car",
                            size,
                            List.of(
                                    ".b...b. .xxxxx. .b...b.",
                                    ".xxxxx. wxxaxxx .xxxxx.",
                                    ".....w. ...d.w. .....w."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.YELLOW_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL),
                            tile('a', Material.LIGHT_BLUE_WOOL),
                            tile('d', Material.GRAY_WOOL));
            case 22 ->
                    design(
                            "locust",
                            size,
                            List.of(
                                    ".x.x. ..... .x.x. ..x.. ..x.. .....",
                                    ".xxx. .xxx. .xxx. .xxx. ..x.. ..x..",
                                    ".bxb. .xxx. yyxyy yxxxy ..... ..x..",
                                    ".w.w. ..... y...y ..... ..... ....."),
                            tile('x', pick(style, Material.LIME_WOOL, Material.PURPLE_WOOL)),
                            tile('b', Material.BLACK_WOOL),
                            tile('y', Material.YELLOW_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 23 ->
                    design(
                            "sphinx",
                            size,
                            List.of(
                                    "ss.ss ss.ss sssss .sss. .sss.",
                                    "..... ..... .sss. .sss. .sss.",
                                    "..... ..... bkskb .sss. .....",
                                    "..... ..... bgggb ..... ....."),
                            tile('s', pick(style, Material.SANDSTONE, Material.RED_SANDSTONE)),
                            tile('g', Material.GOLD_BLOCK),
                            tile('b', Material.BLUE_WOOL),
                            tile('k', Material.BLACK_WOOL));
            case 24 ->
                    design(
                            "chalet",
                            size,
                            List.of(
                                    ".....m .hh.hh .h...h .hhhhh",
                                    "...... .fs.sf .h...h .fhshf",
                                    "...... .lhhhr .lhhhr .lhhhr",
                                    "...... ..lhr. ..lbr. ..lhr."),
                            tile('h', pick(style, Material.SPRUCE_PLANKS, Material.OAK_PLANKS)),
                            tile('b', Material.BRICKS),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('l', Material.SPRUCE_STAIRS, "facing=east"),
                            tile('r', Material.SPRUCE_STAIRS, "facing=west"),
                            tile('f', Material.SPRUCE_LOG),
                            tile('m', Material.MOSS_BLOCK));
            case 25 ->
                    design(
                            "sushi_set",
                            size,
                            List.of(
                                    "h.....h ....... h.....h",
                                    "hhhhhhh hhhhhhh hhhhhhh",
                                    ".www.w. .www.b. .......",
                                    ".obo.g. .obo.b. ......."),
                            tile('h', pick(style, Material.SPRUCE_PLANKS, Material.OAK_PLANKS)),
                            tile('w', Material.WHITE_WOOL),
                            tile('o', Material.ORANGE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('g', Material.LIME_WOOL));
            case 26 ->
                    design(
                            "chick",
                            size,
                            List.of(".b.b .... ....", ".yyy .yyy ....", "..b. .kyk .yyy"),
                            tile('y', pick(style, Material.YELLOW_WOOL, Material.WHITE_WOOL)),
                            tile('b', Material.ORANGE_CONCRETE),
                            tile('k', Material.BLACK_WOOL));
            case 27 ->
                    design(
                            "music",
                            size,
                            List.of("bb.bb", ".x..x", ".x..x", ".xxxx"),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.PURPLE_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.RED_CONCRETE,
                                            Material.YELLOW_CONCRETE)),
                            tile('b', Material.BLACK_WOOL));
            case 28 ->
                    design(
                            "campfire",
                            size,
                            List.of("hhh .m. hhh", "... mym ...", "... .f. ..."),
                            tile('h', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG), "axis=x"),
                            tile('m', Material.MAGMA_BLOCK),
                            tile('y', Material.ORANGE_CONCRETE),
                            tile('f', Material.YELLOW_CONCRETE));
            case 30 ->
                    design(
                            "twin_cherries",
                            size,
                            List.of("aa.aa aa.aa", ".f.f. .....", ".fff. .....", "..gg. ....."),
                            tile('a', pick(style, Material.RED_WOOL, Material.PINK_WOOL)),
                            tile('f', Material.GREEN_CONCRETE),
                            tile('g', Material.OAK_LEAVES));
            case 31 ->
                    design(
                            "crab",
                            size,
                            List.of("r...r rrrrr .s.s.", "c...d .b.b. ....."),
                            tile('r', pick(style, Material.RED_CONCRETE, Material.ORANGE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.RED_NETHER_BRICK_SLAB),
                            tile('c', Material.RED_NETHER_BRICK_STAIRS, "facing=west"),
                            tile('d', Material.RED_NETHER_BRICK_STAIRS, "facing=east"));
            case 32 ->
                    design(
                            "mug",
                            size,
                            List.of("xxx xx.", "x.x xx.", "xxx cc."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.RED_CONCRETE)),
                            tile('c', Material.BROWN_CONCRETE));
            case 33 ->
                    design(
                            "duck_float",
                            size,
                            List.of(".rr. w..w w..w .rr.", ".ww. r..r r..r .ww."),
                            tile(
                                    'r',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.ORANGE_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.PINK_CONCRETE)),
                            tile('w', Material.WHITE_WOOL));
            case 34 ->
                    design(
                            "scooter",
                            size,
                            List.of(
                                    ".b. ... ... ... .b.",
                                    ".x. .x. .x. .x. .x.",
                                    ".f. ... ... ... ...",
                                    "fff ... ... ... ..."),
                            tile('b', Material.BLACK_WOOL),
                            tile('f', Material.IRON_BARS),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.LIME_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.RED_CONCRETE)));
            case 35 ->
                    design(
                            "butterfly",
                            size,
                            List.of(".aba.", ".wbw.", "aabaa", "wa.aw"),
                            tile(
                                    'a',
                                    pick(
                                            style,
                                            Material.PINK_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PURPLE_CONCRETE,
                                            Material.ORANGE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 36 ->
                    design(
                            "gamepad",
                            size,
                            List.of("x...x .....", "xxbxx xxxxx", ".b.r. ...g."),
                            tile('b', Material.BLACK_WOOL),
                            tile('x', pick(style, Material.WHITE_CONCRETE, Material.GRAY_CONCRETE)),
                            tile('r', Material.RED_WOOL),
                            tile('g', Material.GREEN_CONCRETE));
            case 37 ->
                    design(
                            "toad",
                            size,
                            List.of("xxyxx .xxx.", ".xxx. .aaa.", ".b.b. ....."),
                            tile('x', pick(style, Material.LIME_CONCRETE, Material.GREEN_CONCRETE)),
                            tile('a', Material.GREEN_WOOL),
                            tile('y', Material.YELLOW_WOOL),
                            tile('b', Material.BLACK_WOOL));
            case 38 ->
                    design(
                            "sakura",
                            size,
                            List.of(
                                    "..... ..tm. .....",
                                    "..... ..t.. .....",
                                    ".c... chttc .c...",
                                    "...c. ..ccc ....."),
                            tile('c', pick(style, Material.CHERRY_LEAVES, Material.OAK_LEAVES)),
                            tile('t', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG)),
                            tile('h', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG), "axis=x"),
                            tile('m', Material.MOSS_BLOCK));
            case 41 ->
                    design(
                            "mail",
                            size,
                            List.of("wwxww", "wxxxw", "wxwxw"),
                            tile('w', Material.WHITE_WOOL),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.PINK_CONCRETE)));
            case 42 ->
                    design(
                            "boat",
                            size,
                            List.of("bxxxb .xxx.", "..h.. .....", ".xxx. .....", "..x.. ....."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.WHITE_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE)),
                            tile('b', pick(style, Material.BLUE_CONCRETE, Material.RED_CONCRETE)),
                            tile('h', Material.SPRUCE_FENCE));
            case 43 ->
                    design(
                            "snail",
                            size,
                            List.of("xx xx xx xx", "ff tt tt ..", "bb .. .. .."),
                            tile(
                                    'x',
                                    pick(style, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE)),
                            tile(
                                    't',
                                    pick(style, Material.BROWN_CONCRETE, Material.ORANGE_CONCRETE)),
                            tile('f', Material.BIRCH_FENCE),
                            tile('b', Material.BLACK_WOOL));
            case 44 ->
                    design(
                            "horseshoe",
                            size,
                            List.of("x...x x...x x...x xxxxx", "b...b ..... ..... .b.b."),
                            tile('x', pick(style, Material.POLISHED_ANDESITE, Material.GOLD_BLOCK)),
                            tile('b', Material.POLISHED_BLACKSTONE));
            case 46 ->
                    design(
                            "strawberry",
                            size,
                            List.of(".x. .x.", "xwx xxx", "xxx xxx", ".f. ..."),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.PINK_CONCRETE)),
                            tile('w', Material.WHITE_WOOL),
                            tile('f', Material.OAK_LEAVES));
            case 47 ->
                    design(
                            "dino_egg",
                            size,
                            List.of(".w. www .w.", ".w. waw .a.", ".a. www .w.", "... .w. ..."),
                            tile('w', Material.WHITE_WOOL),
                            tile(
                                    'a',
                                    pick(
                                            style,
                                            Material.LIME_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PURPLE_CONCRETE,
                                            Material.ORANGE_CONCRETE)));
            case 48 ->
                    design(
                            "lantern_fish",
                            size,
                            List.of(
                                    "..... .xxx. ..x..",
                                    "..... .bxb. xxxxx",
                                    "..... ..f.. .....",
                                    "..y.. ..f.. ....."),
                            tile(
                                    'x',
                                    pick(style, Material.BLUE_CONCRETE, Material.PURPLE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('y', Material.SEA_LANTERN),
                            tile('f', Material.IRON_CHAIN));
            case 49 ->
                    design(
                            "hat",
                            size,
                            List.of(
                                    ".xxx. xxxxx .xxx.",
                                    "..... .xgx. .....",
                                    "..... ..x.. .....",
                                    "..... ..x.. ....."),
                            tile(
                                    'x',
                                    pick(style, Material.PURPLE_CONCRETE, Material.BLUE_CONCRETE)),
                            tile('g', Material.GOLD_BLOCK));
            case 50 ->
                    design(
                            "turtle",
                            size,
                            List.of(
                                    "..l.. lgggl .ggg. lgggl .....",
                                    ".blb. .sds. .ddd. .sds. ..l..",
                                    "..... ..... ..p.. ..... ....."),
                            tile('b', Material.BLACK_WOOL),
                            tile('g', Material.GREEN_TERRACOTTA),
                            tile('l', pick(style, Material.LIME_WOOL, Material.LIME_CONCRETE)),
                            tile('d', Material.MOSS_BLOCK),
                            tile('s', Material.MOSSY_COBBLESTONE_SLAB),
                            tile('p', Material.DARK_PRISMARINE_SLAB));
            case 51 ->
                    design(
                            "piglet",
                            size,
                            List.of(
                                    ".... .p.p .... .p.p",
                                    "..s. .ppp .ppp .ppp",
                                    ".... .bpb .ppp ....",
                                    ".... .p.p .... ...."),
                            tile('p', pick(style, Material.PINK_WOOL, Material.PINK_CONCRETE)),
                            tile('s', Material.PINK_TERRACOTTA),
                            tile('b', Material.BLACK_WOOL));
            case 52 ->
                    design(
                            "clownfish",
                            size,
                            List.of(
                                    ".ow.. ..... .....",
                                    "okowo oowoo ....o",
                                    "oowoo oowo. ....o",
                                    ".ss.. ..... ....."),
                            tile('o', pick(style, Material.ORANGE_WOOL, Material.YELLOW_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('k', Material.BLACK_WOOL),
                            tile('s', Material.RED_NETHER_BRICK_SLAB));
            case 53 ->
                    design(
                            "buoy",
                            size,
                            List.of(
                                    "..w.. wwwww ..w..",
                                    "..x.. .xxx. ..x..",
                                    "..b.. .bwb. ..b..",
                                    "..... ..x.. ....."),
                            tile('x', pick(style, Material.RED_WOOL, Material.BLUE_WOOL)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 54 ->
                    design(
                            "bunny",
                            size,
                            List.of(
                                    "o... .w.w .www ..w.",
                                    "l... .wpw .www ....",
                                    ".... .bwb .www ....",
                                    ".... .w.w .... ...."),
                            tile('w', pick(style, Material.WHITE_WOOL, Material.LIGHT_GRAY_WOOL)),
                            tile('p', Material.PINK_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('o', Material.ORANGE_WOOL),
                            tile('l', Material.LIME_WOOL));
            case 55 ->
                    design(
                            "cup",
                            size,
                            List.of(".xxx. .xxx.", "..g.. ..g..", "ggggg .ggg.", "g...g .ggg."),
                            tile('g', Material.GOLD_BLOCK),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.POLISHED_BLACKSTONE,
                                            Material.POLISHED_ANDESITE,
                                            Material.GRAY_CONCRETE,
                                            Material.BROWN_CONCRETE)));
            case 56 ->
                    design(
                            "barrel_cactus",
                            size,
                            List.of(
                                    ".sss. sbbss ssbss .sss.",
                                    "..... g..g. ...g. .....",
                                    "..... g.gg. ...g. .....",
                                    "..... f..l. ..... ....."),
                            tile('s', pick(style, Material.SANDSTONE, Material.RED_SANDSTONE)),
                            tile('b', Material.LIGHT_BLUE_WOOL),
                            tile('g', Material.GREEN_WOOL),
                            tile('l', Material.LIME_WOOL),
                            tile('f', Material.PINK_WOOL));
            case 57 ->
                    design(
                            "magnifier",
                            size,
                            List.of("hhhhh .h...", ".xxx. .h...", ".xsx. .h...", ".xxx. ....."),
                            tile('x', pick(style, Material.GOLD_BLOCK, Material.POLISHED_ANDESITE)),
                            tile('h', Material.POLISHED_BLACKSTONE),
                            tile('s', Material.LIGHT_BLUE_WOOL));
            case 58 ->
                    design(
                            "whale",
                            size,
                            List.of(
                                    ".www. .www. ..... ..... .....",
                                    ".bkb. bbbbb .bbb. ..b.. .bbb.",
                                    ".bbb. .bbb. ..... ..... .....",
                                    "..... ..s.. ..... ..... ....."),
                            tile('b', pick(style, Material.BLUE_WOOL, Material.CYAN_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('k', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_WOOL));
            case 59 ->
                    design(
                            "toaster",
                            size,
                            List.of("bbbb bbbb", "xxxx xxxa", "xxxx xxxx", ".ff. .ff."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.PINK_CONCRETE)),
                            tile('b', Material.POLISHED_BLACKSTONE),
                            tile('f', Material.BIRCH_PLANKS),
                            tile('a', Material.POLISHED_ANDESITE_SLAB));
            case 60 ->
                    design(
                            "fox",
                            size,
                            List.of(
                                    ".x.x .xxx ...x ...w",
                                    ".www .xxx ...x ....",
                                    ".bxb .xxx .... ....",
                                    ".x.x .... .... ...."),
                            tile('x', pick(style, Material.ORANGE_WOOL, Material.BROWN_WOOL)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 61 ->
                    design(
                            "snow_chick",
                            size,
                            List.of(
                                    ".o.o. .ooo. ..... .....",
                                    "..... .xxx. xxxxx .xxx.",
                                    "..o.. .bxb. .xxx. .....",
                                    "..... ..r.. ..... ....."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.WHITE_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.LIGHT_GRAY_CONCRETE)),
                            tile('r', Material.RED_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('o', Material.ORANGE_CONCRETE));
            case 62 ->
                    design(
                            "teapot",
                            size,
                            List.of(".xxx. .xxx.", "xxxx. .xxxx", "txxx. .x.xx", ".aaa. ..y.."),
                            tile('x', pick(style, Material.WHITE_WOOL, Material.LIGHT_BLUE_WOOL)),
                            tile('y', Material.GOLD_BLOCK),
                            tile('t', Material.QUARTZ_STAIRS, "facing=west"),
                            tile('a', Material.POLISHED_ANDESITE_SLAB));
            case 63 ->
                    design(
                            "holiday_tree",
                            size,
                            List.of(".w. wbw .w.", "grg ggg ggg", ".g. ggg .g.", "... .t. ..."),
                            tile('b', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG)),
                            tile('g', pick(style, Material.GREEN_WOOL, Material.LIME_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('t', Material.GOLD_BLOCK),
                            tile('r', Material.RED_WOOL));
            case 64 ->
                    design(
                            "sub",
                            size,
                            List.of(".xxx. .xxx.", "xsxsx xxxxb", "..xx. .....", "..g.. ....."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.YELLOW_CONCRETE,
                                            Material.ORANGE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_CONCRETE),
                            tile('g', Material.IRON_BARS));
            case 65 ->
                    design(
                            "chest",
                            size,
                            List.of(
                                    "bhhb bhhb ....",
                                    "hghh hgs. hhhh",
                                    ".... .... bhhb",
                                    ".... .... hhhh"),
                            tile('h', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG), "axis=x"),
                            tile('b', Material.POLISHED_BLACKSTONE),
                            tile('g', Material.GOLD_BLOCK),
                            tile('s', Material.SEA_LANTERN));
            case 66 ->
                    design(
                            "flaming_tower",
                            size,
                            List.of(
                                    "...b... ..bbb.. .bbbbb. ...b... .......",
                                    "...w... ..www.. .wwwww. wwwwwww ...w...",
                                    "...x... ...w... ...w... ...w... ...o..."),
                            tile('w', Material.WHITE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('o', pick(style, Material.ORANGE_WOOL, Material.RED_WOOL)),
                            tile('x', Material.LIGHT_BLUE_WOOL));
            case 67 ->
                    design(
                            "panda",
                            size,
                            List.of(
                                    ".b.b.f .www.. .b.b..",
                                    ".www.f .bwb.. .bwb..",
                                    ".bwb.f .www.. .www..",
                                    ".www.. .b.b.. ......"),
                            tile('w', Material.WHITE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile(
                                    'f',
                                    pick(style, Material.LIME_CONCRETE, Material.GREEN_CONCRETE)));
            case 68 ->
                    design(
                            "octopus",
                            size,
                            List.of(
                                    ".x.x. xxxxx .xxx. xxxxx .x.x.",
                                    "..... .xxx. .xxx. .xxx. .....",
                                    "..... .bwb. .xxx. .xxx. ....."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.PURPLE_CONCRETE,
                                            Material.PINK_CONCRETE,
                                            Material.MAGENTA_CONCRETE,
                                            Material.BLUE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 69 ->
                    design(
                            "ferris",
                            size,
                            List.of(
                                    "hhhhh hhhhh .....",
                                    ".x.y. hhhhh .x.y.",
                                    "..... h.a.h .....",
                                    ".g.b. hhhhh .g.b."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.POLISHED_BLACKSTONE,
                                            Material.POLISHED_ANDESITE)),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.BLUE_CONCRETE)),
                            tile('y', Material.YELLOW_CONCRETE),
                            tile('g', Material.LIME_WOOL),
                            tile('b', Material.LIGHT_BLUE_WOOL),
                            tile('a', Material.QUARTZ_SLAB));
            case 70 ->
                    design(
                            "train",
                            size,
                            List.of(
                                    "b.b.b .xxx. b.b.b",
                                    "xxxxx sxxxx xxxxx",
                                    "...x. .b.x. ...x.",
                                    "...ww ...ww ...ww"),
                            tile('b', Material.BLACK_WOOL),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.GREEN_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.YELLOW_CONCRETE)),
                            tile('w', Material.WHITE_WOOL),
                            tile('s', Material.SEA_LANTERN));
            case 71 ->
                    design(
                            "radio",
                            size,
                            List.of(
                                    "hhhhhhh hhhhhhh",
                                    "bgbhbgb .......",
                                    "bbbsbbb .......",
                                    "..fff.. ......."),
                            tile(
                                    'h',
                                    pick(
                                            style,
                                            Material.GRAY_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PURPLE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('g', Material.GOLD_BLOCK),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('f', Material.IRON_BARS));
            case 72 ->
                    design(
                            "palm",
                            size,
                            List.of(
                                    "..sss.. .sssss. sssssss .sssss. ..sss..",
                                    "....... ....... ...t... ....... .......",
                                    "....... ....... ..btb.. ....... .......",
                                    "...f... ...f... .fffff. ...f... ...f..."),
                            tile('s', pick(style, Material.SANDSTONE, Material.RED_SANDSTONE)),
                            tile('t', Material.OAK_LOG),
                            tile('f', Material.OAK_LEAVES),
                            tile('b', Material.BROWN_WOOL));
            case 73 ->
                    design(
                            "biplane",
                            size,
                            List.of(
                                    "....... ....... ..b.b.. ....... ....... ...b...",
                                    "..gxg.. ...x... wxxxxxw ...x... ...x... ..wxw..",
                                    "....... ...y... .p...p. ...a... ....... ...x...",
                                    "....... ....... wxxxxxw ....... ....... ......."),
                            tile('b', Material.BLACK_WOOL),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.BLUE_CONCRETE)),
                            tile('w', Material.WHITE_WOOL),
                            tile('p', Material.OAK_FENCE),
                            tile('g', Material.GRAY_CONCRETE),
                            tile('y', Material.YELLOW_CONCRETE),
                            tile('a', Material.LIGHT_BLUE_WOOL));
            case 74 ->
                    design(
                            "helicopter",
                            size,
                            List.of(
                                    ".bbb... ....... .bbb... ....... .......",
                                    ".xxx... xxxxxxx .xxx... ....... .......",
                                    ".ssx... ssxx..w .ssx... ....... .......",
                                    "..g.... ..g.... ggggg.. ..g.... ..g...."),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('w', Material.WHITE_WOOL),
                            tile('g', Material.POLISHED_BLACKSTONE));
            case 75 ->
                    design(
                            "dachshund",
                            size,
                            List.of(
                                    "..x..x. ....... ..x..x.",
                                    ".xxxxx. bxxxxxx .xxxxx.",
                                    ".bxxxx. .xpxxxx .bxxxx.",
                                    ".b..... .x....x .b....."),
                            tile('x', pick(style, Material.BROWN_WOOL, Material.ORANGE_WOOL)),
                            tile('b', Material.BLACK_WOOL),
                            tile('p', Material.RED_WOOL));
            case 76 ->
                    design(
                            "stereo",
                            size,
                            List.of(
                                    "..... xxxxx xxxxx",
                                    "..... xgggx xgggx",
                                    ".rgy. xgggx xsssx",
                                    "..... ..... xxxxx"),
                            tile('x', pick(style, Material.PURPLE_CONCRETE, Material.RED_CONCRETE)),
                            tile('g', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('r', Material.RED_CONCRETE),
                            tile('y', Material.YELLOW_CONCRETE));
            case 77 ->
                    design(
                            "paddle",
                            size,
                            List.of(
                                    "..w.. .www. .www. .www. .www. .www.",
                                    "..x.. .xxx. xxxxx xwwwx xwwwx .xxx.",
                                    "..... ..... .sss. ..... ..... ..b.."),
                            tile('w', Material.WHITE_CONCRETE),
                            tile('x', pick(style, Material.BLUE_CONCRETE, Material.RED_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_WOOL));
            case 78 ->
                    design(
                            "tortoise",
                            size,
                            List.of(
                                    "..... .a.a. .aaa. .aaa. .a.a.",
                                    "..k.. .aka. ahhha ahhha .hhh.",
                                    "..... .hhh. .hhh. .hhh. .....",
                                    "..... ..... ..r.. ..l.. ....."),
                            tile('h', pick(style, Material.BROWN_WOOL, Material.GRAY_WOOL)),
                            tile('k', Material.BLACK_WOOL),
                            tile('a', Material.LIGHT_GRAY_WOOL),
                            tile('r', Material.RED_WOOL),
                            tile('l', Material.OAK_LEAVES));
            case 79 ->
                    design(
                            "pinball",
                            size,
                            List.of(
                                    "h.....h ....... ....... h.....h",
                                    "hhhhhhh hgggggh hgggggh hhhhhhh",
                                    "b..b..b .w..r.. ....y.. b..b..b"),
                            tile('h', pick(style, Material.SPRUCE_PLANKS, Material.OAK_PLANKS)),
                            tile('g', Material.GREEN_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('r', Material.RED_WOOL),
                            tile('w', Material.WHITE_WOOL),
                            tile('y', Material.YELLOW_CONCRETE));
            case 80 ->
                    design(
                            "bunker",
                            size,
                            List.of(
                                    ".w.w. wwwww w...w w...w wwwww",
                                    "..... ww.ww w...w w...w wwwww",
                                    "..... .sss. .sbs. .sss. ....."),
                            tile('w', Material.WHITE_WOOL),
                            tile('s', Material.QUARTZ_SLAB),
                            tile('b', pick(style, Material.LIGHT_BLUE_WOOL, Material.CYAN_WOOL)));
            case 81 ->
                    design(
                            "steamship",
                            size,
                            List.of(
                                    ".xxxxx. xxxxxxx .xxxxx.",
                                    "wwwwwww whhhhhw wwwwwww",
                                    "..sws.. ..www.. ..sws..",
                                    "...b... ...b... ......."),
                            tile('w', Material.WHITE_WOOL),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.BLUE_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('h', Material.SPRUCE_PLANKS));
            case 82 ->
                    design(
                            "dragon_boat",
                            size,
                            List.of(
                                    ".hhhhh. hhhhhhh .hhhhh.",
                                    "howowoh h..f..h howowoh",
                                    "....... hawaw.h .......",
                                    "....... .awawa. ......."),
                            tile('h', pick(style, Material.SPRUCE_LOG, Material.OAK_LOG), "axis=x"),
                            tile('o', Material.SPRUCE_PLANKS),
                            tile('a', pick(style, Material.RED_WOOL, Material.BLUE_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('f', Material.BIRCH_FENCE));
            case 83 ->
                    design(
                            "bear",
                            size,
                            List.of(
                                    ".xx.xx .xx.xx .xxxxx",
                                    "..wpw. .xwwwx .xxxxx",
                                    "..wbw. .xbxbx .xxxxx",
                                    "...... .x...x .xxxxx"),
                            tile('b', Material.BLACK_WOOL),
                            tile('x', pick(style, Material.BROWN_WOOL, Material.LIGHT_GRAY_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('p', Material.RED_WOOL));
            case 84 ->
                    design(
                            "ice_cream_truck",
                            size,
                            List.of(
                                    ".b...b. ....... .b...b.",
                                    "spppppp ppppppp spppppp",
                                    ".ap...p .ap...p .appppp",
                                    ".wpwpwp .wwwwww .wwwwww"),
                            tile('b', Material.BLACK_WOOL),
                            tile('p', pick(style, Material.PINK_WOOL, Material.LIGHT_BLUE_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('a', Material.LIGHT_BLUE_WOOL),
                            tile('s', Material.SEA_LANTERN));
            case 85 ->
                    design(
                            "croc",
                            size,
                            List.of(
                                    "..x..x. xxxxxxx ..x..x.",
                                    "xxxgxx. xxxxxxx xxxgxx.",
                                    ".w.b... ...xxx. .w.b...",
                                    "xxxx... xxxx... xxxx..."),
                            tile('x', pick(style, Material.GREEN_WOOL, Material.LIME_WOOL)),
                            tile('g', Material.LIME_WOOL),
                            tile('w', Material.WHITE_WOOL),
                            tile('b', Material.BLACK_WOOL));
            case 86 ->
                    design(
                            "stadium",
                            size,
                            List.of(
                                    "ggggggg ggbgggg ggggggg ggggggg",
                                    "....... ....... .w...w. .fffff.",
                                    "....... ....... .w...w. .fffff.",
                                    "....... ....... .wwwww. .fffff."),
                            tile('w', Material.WHITE_WOOL),
                            tile('f', Material.IRON_BARS),
                            tile('g', pick(style, Material.GREEN_WOOL, Material.LIME_WOOL)),
                            tile('b', Material.BLACK_WOOL));
            case 87 ->
                    design(
                            "shark",
                            size,
                            List.of(
                                    "..www.. ..www.. ..www.. ....... ....... .......",
                                    "..sbs.. .sssss. sssssss ..sss.. ...s... ..sss..",
                                    "..sss.. ..sss.. ..sys.. ...s... ...s... ..s.s..",
                                    "....... ....... ...y... ....... ....... ......."),
                            tile(
                                    's',
                                    pick(
                                            style,
                                            Material.LIGHT_GRAY_WOOL,
                                            Material.LIGHT_BLUE_WOOL)),
                            tile('w', Material.WHITE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('y', Material.GRAY_WOOL));
            case 88 ->
                    design(
                            "bus_stop",
                            size,
                            List.of(
                                    "g.....g xxxxxxx xxxxxxx",
                                    "g.....g .hhhh.. gsssyyg",
                                    "g.....g ....... gsssyyg",
                                    "....... xxxlxxx xxxxxxx"),
                            tile('g', Material.POLISHED_BLACKSTONE),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.POLISHED_ANDESITE,
                                            Material.POLISHED_DIORITE)),
                            tile('h', Material.SPRUCE_PLANKS),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('y', Material.YELLOW_WOOL),
                            tile('l', Material.REDSTONE_LAMP));
            case 89 ->
                    design(
                            "fort",
                            size,
                            List.of(
                                    "ss...ss ss...ss sss.sss",
                                    "ss...ss ss...ss ssl.rss",
                                    "ss...ss ss...ss sssssss",
                                    "t.....t s.....s .s...s."),
                            tile('s', pick(style, Material.STONE_BRICKS, Material.BRICKS)),
                            tile('l', Material.STONE_BRICK_STAIRS, "facing=east"),
                            tile('r', Material.STONE_BRICK_STAIRS, "facing=west"),
                            tile('t', Material.TORCH));
            case 90 ->
                    design(
                            "instant_camera",
                            size,
                            List.of("xxxx ....", ".bb. xxxx", ".... fxxx", ".... ...a"),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.WHITE_CONCRETE,
                                            Material.YELLOW_CONCRETE,
                                            Material.LIGHT_BLUE_CONCRETE,
                                            Material.PINK_CONCRETE)),
                            tile('b', Material.BLACK_WOOL),
                            tile('f', Material.SEA_LANTERN),
                            tile('a', Material.POLISHED_ANDESITE_SLAB));
            case 92 ->
                    design(
                            "racer",
                            size,
                            List.of("b.b ... b.b", "xxx .x. xxx", "... .s. www"),
                            tile('b', Material.BLACK_CONCRETE),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.LIME_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.YELLOW_CONCRETE)),
                            tile('s', Material.SPRUCE_SLAB),
                            tile('w', Material.WHITE_WOOL));
            case 93 ->
                    design(
                            "medal",
                            size,
                            List.of(".gg.", "gggg", ".xx.", "xxxx"),
                            tile('g', Material.GOLD_BLOCK),
                            tile(
                                    'x',
                                    pick(
                                            style,
                                            Material.RED_CONCRETE,
                                            Material.BLUE_CONCRETE,
                                            Material.PURPLE_CONCRETE,
                                            Material.LIME_CONCRETE)));
            case 94 ->
                    design(
                            "hotdog",
                            size,
                            List.of("bbbb aaaa bbbb", ".... .yy. ...."),
                            tile('b', pick(style, Material.SANDSTONE, Material.BIRCH_PLANKS)),
                            tile('a', Material.RED_TERRACOTTA),
                            tile('y', Material.YELLOW_WOOL));
            case 95 ->
                    design(
                            "magnet",
                            size,
                            List.of("xxxx", "x..x", "x..x", "w..w"),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.BLUE_CONCRETE)),
                            tile('w', Material.LIGHT_GRAY_CONCRETE));
            case 98 ->
                    design(
                            "goose",
                            size,
                            List.of(
                                    "...f ...f .... .... ....",
                                    "..x. .xxx .xwx .xxx ..x.",
                                    "..x. .... .... .... ....",
                                    "bxx. .... .... .... ...."),
                            tile('x', pick(style, Material.PINK_WOOL, Material.RED_WOOL)),
                            tile('f', Material.BIRCH_FENCE),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 100 ->
                    design(
                            "brazier",
                            size,
                            List.of("hhh hhh hhh", "hmh hhh hhh", "aaa aaa aaa", "... ... ..b"),
                            tile('h', pick(style, Material.BRICKS, Material.STONE_BRICKS)),
                            tile('a', Material.POLISHED_ANDESITE),
                            tile('b', Material.POLISHED_BLACKSTONE),
                            tile('m', Material.MAGMA_BLOCK));
            case 102 ->
                    design(
                            "pickup",
                            size,
                            List.of(
                                    "b...b. ...pp. b...b.",
                                    "lxxxxx gxx..x lxxxxx",
                                    ".ax... .aa... .ax...",
                                    ".ss... .ss... .ss..."),
                            tile('b', Material.BLACK_WOOL),
                            tile('p', Material.SPRUCE_PLANKS),
                            tile('l', Material.SEA_LANTERN),
                            tile('g', Material.GRAY_CONCRETE),
                            tile('a', Material.LIGHT_BLUE_WOOL),
                            tile('x', pick(style, Material.RED_CONCRETE, Material.BLUE_CONCRETE)),
                            tile(
                                    's',
                                    pick(
                                            style,
                                            Material.RED_NETHER_BRICK_SLAB,
                                            Material.POLISHED_ANDESITE_SLAB)));
            case 103 ->
                    design(
                            "sectional",
                            size,
                            List.of(
                                    "rr... rrrrr rrrrr rrrrr",
                                    "..... s...s sw.ws rrrrr",
                                    "..... ..... ..... sssss"),
                            tile('r', pick(style, Material.RED_WOOL, Material.PINK_WOOL)),
                            tile('s', pick(style, Material.CRIMSON_SLAB, Material.CHERRY_SLAB)),
                            tile('w', Material.QUARTZ_STAIRS, "facing=south"));
            case 104 ->
                    design(
                            "screen",
                            size,
                            List.of(
                                    "aaaaaa abbbba abbbba aaaaaa",
                                    "...... ...... ...... abbbba",
                                    "...... ...... ...... aswwsa",
                                    "...... ...... ...... aaaaaa"),
                            tile(
                                    'a',
                                    pick(
                                            style,
                                            Material.POLISHED_ANDESITE,
                                            Material.POLISHED_DIORITE)),
                            tile('s', Material.LIGHT_BLUE_WOOL),
                            tile('b', Material.BLACK_WOOL),
                            tile('w', Material.WHITE_WOOL));
            case 105 ->
                    design(
                            "swing",
                            size,
                            List.of(
                                    "ss...ss .s...s. ss...ss",
                                    ".h...h. .hwwwh. .h...h.",
                                    ".h...h. .hf.fh. .h...h.",
                                    ".t...t. hhhhhhh .t...t."),
                            tile('h', pick(style, Material.SPRUCE_PLANKS, Material.OAK_PLANKS)),
                            tile('f', Material.IRON_CHAIN),
                            tile('w', pick(style, Material.RED_WOOL, Material.BLUE_WOOL)),
                            tile('s', Material.STONE_BRICKS),
                            tile('t', Material.SPRUCE_SLAB));
            case 107 ->
                    design(
                            "pyramid",
                            size,
                            List.of(
                                    ".sssss. sssssss sssssss sssssss .sssss.",
                                    "....... .sssss. .sssss. .sssss. .......",
                                    "....... ....... ..bbb.. ....... .......",
                                    "....... ....... ...g... ....... ......."),
                            tile('s', pick(style, Material.SANDSTONE, Material.RED_SANDSTONE)),
                            tile('g', Material.GOLD_BLOCK),
                            tile('b', Material.BLUE_WOOL));
            default -> throw new IllegalArgumentException("Unknown model: " + model);
        };
    }
}
