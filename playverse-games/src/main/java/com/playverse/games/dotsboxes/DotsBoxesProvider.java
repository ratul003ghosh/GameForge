package com.playverse.games.dotsboxes;

import com.playverse.api.GameProvider;
import com.playverse.api.MiniGame;

public class DotsBoxesProvider implements GameProvider {
    public static final String PROVIDER_ID = "dots-boxes-provider";

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayName() {
        return "Dots & Boxes Provider";
    }

    @Override
    public MiniGame createGame() {
        return new DotsBoxesGame();
    }
}
