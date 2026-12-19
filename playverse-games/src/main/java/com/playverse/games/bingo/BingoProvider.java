package com.playverse.games.bingo;

import com.playverse.api.GameProvider;
import com.playverse.api.MiniGame;

public class BingoProvider implements GameProvider {
    public static final String PROVIDER_ID = "bingo-provider";

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayName() {
        return "Bingo Provider";
    }

    @Override
    public MiniGame createGame() {
        return new BingoGame();
    }
}
