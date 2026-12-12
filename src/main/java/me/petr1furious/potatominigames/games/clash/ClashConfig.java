package me.petr1furious.potatominigames.games.clash;

import me.petr1furious.potatominigames.core.config.ConfigRegistry;
import me.petr1furious.potatominigames.core.config.Property;
import me.petr1furious.potatominigames.core.config.PropertyBag;
import me.petr1furious.potatominigames.core.config.PropertyCodec;

final class ClashConfig {
    private final PropertyBag bag = new PropertyBag("clash");
    final Property<Integer> regularSeconds =
            bag.define("regularSeconds", PropertyCodec.INT, 120).validate(n -> n >= 30 && n <= 300);
    final Property<Integer> doubleElixirSeconds =
            bag.define("doubleElixirSeconds", PropertyCodec.INT, 60)
                    .validate(n -> n >= 15 && n <= 180);
    final Property<Integer> overtimeSeconds =
            bag.define("overtimeSeconds", PropertyCodec.INT, 60).validate(n -> n >= 15 && n <= 180);
    final Property<Integer> deckPickSeconds =
            bag.define("deckPickSeconds", PropertyCodec.INT, 15).validate(n -> n >= 5 && n <= 60);
    final Property<Integer> startingElixir =
            bag.define("startingElixir", PropertyCodec.INT, 5).validate(n -> n >= 0 && n <= 10);

    ClashConfig(ConfigRegistry registry) {
        registry.register(bag, "games/clash.yml", "");
    }
}
