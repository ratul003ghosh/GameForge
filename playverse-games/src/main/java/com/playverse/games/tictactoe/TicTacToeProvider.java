package com.playverse.games.tictactoe;

import com.playverse.api.GameProvider;
import com.playverse.api.MiniGame;

public class TicTacToeProvider implements GameProvider {
    public static final String PROVIDER_ID = "tic-tac-toe-provider";

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDisplayName() {
        return "Tic-Tac-Toe Provider";
    }

    @Override
    public MiniGame createGame() {
        return new TicTacToeGame();
    }
}
