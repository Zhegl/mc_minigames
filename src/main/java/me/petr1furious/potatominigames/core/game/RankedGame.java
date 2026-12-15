package me.petr1furious.potatominigames.core.game;

import me.petr1furious.potatominigames.core.score.DuelRatings;

/** Queue-only, parallel one-on-one matches with a fixed roster and Elo scoring. */
public interface RankedGame extends Minigame {
    DuelRatings ratings();

    @Override
    default int maxPlayers(String mode) {
        return 2;
    }
}
