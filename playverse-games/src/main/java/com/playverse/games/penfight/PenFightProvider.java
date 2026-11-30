package com.playverse.games.penfight;

import com.playverse.api.GameProvider;
import com.playverse.api.MiniGame;

public class PenFightProvider implements GameProvider {
    public static final String PROVIDER_ID = "pen-fight-provider";

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayName() {
        return "Pen Fight Provider";
    }

    @Override
    public MiniGame createGame() {
        return new PenFightGame();
    }
}
