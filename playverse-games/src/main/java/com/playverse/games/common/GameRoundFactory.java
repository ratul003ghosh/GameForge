package com.playverse.games.common;

import com.playverse.shared.model.GameType;
import com.playverse.games.bingo.BingoRound;
import com.playverse.games.dotsboxes.DotsAndBoxesRound;
import com.playverse.games.penfight.BullseyeRound;
import com.playverse.games.penfight.DeskDuelRound;
import com.playverse.games.tictactoe.TicTacToeRound;

/** Creates a fresh round of the requested game. */
public final class GameRoundFactory {

    private GameRoundFactory() {
    }

    public static GameRound create(GameType type, RoundContext context) {
        String id = type != null ? type.id() : "";
        return switch (id) {
            case "tic-tac-toe" -> new TicTacToeRound(context);
            case "dots-boxes", "dots-and-boxes" -> new DotsAndBoxesRound(context);
            case "bingo" -> new BingoRound(context);
            case "bullseye" -> new BullseyeRound(context);
            case "pen-fight", "desk-duel" -> new DeskDuelRound(context);
            default -> new DeskDuelRound(context);
        };
    }
}
