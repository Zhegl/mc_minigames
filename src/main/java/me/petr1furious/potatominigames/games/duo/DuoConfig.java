package me.petr1furious.potatominigames.games.duo;

import me.petr1furious.potatominigames.core.config.*;

final class DuoConfig {
    private final PropertyBag bag = new PropertyBag("duo");
    final Property<Integer> countdownSeconds =
            bag.define("countdownSeconds", PropertyCodec.INT, 6).validate(v -> v >= 3 && v <= 15);

    void register(ConfigRegistry configs) {
        configs.register(bag, "games/duo.yml", "");
    }
}
