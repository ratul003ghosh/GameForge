package com.playverse.games.dotsboxes;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.playverse.api.*;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.common.RoundOutcome;

import java.util.*;

public class DotsBoxesGame implements MiniGame {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private GameContext context;
    private GameConfig config;
    private GameStatus status = GameStatus.INITIALIZED;
    private DotsAndBoxesRound round;
    private GameResult result;

    @Override
    public String getGameId() {
        return "dots-boxes";
    }

    @Override
    public void initialize(GameContext context, GameConfig config) {
        this.context = context;
        this.config = config;
        this.status = GameStatus.INITIALIZED;
    }

    @Override
    public void start() {
        RoundContext rc = new RoundContext(context.playerIds(), context.playerNames(), context.random(), config != null ? config.options() : Map.of());
        this.round = new DotsAndBoxesRound(rc);
        this.status = GameStatus.PLAYING;
    }

    @Override
    public void applyAction(String playerId, GameAction action) {
        if (round != null && !round.isOver()) {
            if (action.payload() != null) {
                char orient = 'H';
                if (action.payload().containsKey("orient")) {
                    orient = action.payload().get("orient").toString().charAt(0);
                }
                int index = 0;
                if (action.payload().get("index") instanceof Number n) {
                    index = n.intValue();
                }
                round.apply(playerId, new Move.Line(orient, index));
                if (round.isOver()) {
                    this.status = GameStatus.FINISHED;
                    buildResult();
                }
            }
        }
    }

    @Override
    public void handleTimeout(String playerId) {
        if (round != null && !round.isOver()) {
            round.onTimeout();
            if (round.isOver()) {
                this.status = GameStatus.FINISHED;
                buildResult();
            }
        }
    }

    @Override
    public GameStatus getStatus() {
        return status;
    }

    @Override
    public String getCurrentTurnPlayerId() {
        return round != null ? round.currentPlayer() : null;
    }

    @Override
    public Map<String, Object> getView(String viewerPlayerId) {
        if (round != null) {
            return MAPPER.convertValue(round.view(viewerPlayerId), new TypeReference<Map<String, Object>>() {});
        }
        return Collections.emptyMap();
    }

    @Override
    public GameResult getResult() {
        return result;
    }

    private void buildResult() {
        if (round != null && round.outcome() != null) {
            RoundOutcome outcome = round.outcome();
            this.result = outcome.isDraw()
                    ? GameResult.draw(outcome.summary(), outcome.points())
                    : GameResult.win(outcome.winners(), outcome.points(), outcome.summary());
        }
    }
}
