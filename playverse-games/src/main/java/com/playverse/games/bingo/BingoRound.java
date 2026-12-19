package com.playverse.games.bingo;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.playverse.shared.model.Difficulty;
import com.playverse.shared.model.GameType;
import com.playverse.games.common.AbstractRound;
import com.playverse.games.common.GameRound;
import com.playverse.games.common.IllegalMoveException;
import com.playverse.games.common.Move;
import com.playverse.games.common.RoundContext;
import com.playverse.games.common.RoundOutcome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Pen-and-paper Bingo. Every player gets a private 5x5 card holding 1..25 in a random order.
 * Players take turns calling a number; everyone crosses it off. A full row, column or diagonal
 * is a line. The first player to complete five lines (B-I-N-G-O) wins the round.
 */
public class BingoRound extends AbstractRound {

    public static final int LINES_TO_WIN = 5;

    /** The 12 possible lines on a 5x5 card, as cell indexes. */
    static final int[][] LINES = buildLines();

    private final Map<String, int[]> cards;
    private final boolean[] called = new boolean[26];
    private final List<Integer> callOrder = new ArrayList<>();
    private final List<String> callers = new ArrayList<>();
    private int turnSeat;

    public BingoRound(RoundContext context) {
        super(context);
        cards = new LinkedHashMap<>();
        for (String player : players) {
            List<Integer> numbers = new ArrayList<>();
            for (int i = 1; i <= 25; i++) {
                numbers.add(i);
            }
            Collections.shuffle(numbers, context.random());
            cards.put(player, numbers.stream().mapToInt(Integer::intValue).toArray());
        }
    }

    private BingoRound(BingoRound other) {
        super(other);
        cards = new LinkedHashMap<>();
        other.cards.forEach((player, card) -> cards.put(player, card.clone()));
        System.arraycopy(other.called, 0, called, 0, called.length);
        callOrder.addAll(other.callOrder);
        callers.addAll(other.callers);
        turnSeat = other.turnSeat;
    }

    private static int[][] buildLines() {
        int[][] lines = new int[12][5];
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 5; j++) {
                lines[i][j] = i * 5 + j;      // rows
                lines[5 + i][j] = j * 5 + i;  // columns
            }
            lines[10][i] = i * 5 + i;         // diagonal
            lines[11][i] = i * 5 + (4 - i);   // anti-diagonal
        }
        return lines;
    }

    @Override
    public GameType type() {
        return GameType.BINGO;
    }

    @Override
    public String currentPlayer() {
        return isOver() ? null : players.get(turnSeat);
    }

    @Override
    public void apply(String playerId, Move move) {
        requireTurn(playerId);
        if (!(move instanceof Move.Call(int number))) {
            throw new IllegalMoveException("Pick a number to call");
        }
        if (number < 1 || number > 25) {
            throw new IllegalMoveException("Numbers go from 1 to 25");
        }
        if (called[number]) {
            throw new IllegalMoveException(number + " has already been called");
        }
        called[number] = true;
        callOrder.add(number);
        callers.add(playerId);

        Map<String, Integer> lines = linesPerPlayer();
        List<String> winners = new ArrayList<>();
        for (String player : players) {
            int count = lines.get(player);
            if (count >= LINES_TO_WIN) {
                winners.add(player);
            } else if (count == LINES_TO_WIN - 1 && completedLines(player, withoutLast()) < LINES_TO_WIN - 1) {
                event("close", name(player) + " is one line away", player);
            }
        }
        if (!winners.isEmpty()) {
            Map<String, Integer> points = new HashMap<>();
            winners.forEach(w -> points.put(w, 1));
            String summary = winners.size() == 1
                    ? name(winners.get(0)) + " shouted BINGO"
                    : String.join(" and ", winners.stream().map(this::name).toList()) + " shouted BINGO together";
            outcome = new RoundOutcome(winners, points, summary);
        } else {
            turnSeat = (turnSeat + 1) % players.size();
        }
    }

    private boolean[] withoutLast() {
        boolean[] copy = called.clone();
        copy[callOrder.get(callOrder.size() - 1)] = false;
        return copy;
    }

    private Map<String, Integer> linesPerPlayer() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String player : players) {
            result.put(player, completedLines(player, called));
        }
        return result;
    }

    private int completedLines(String player, boolean[] calledNumbers) {
        int[] card = cards.get(player);
        int count = 0;
        for (int[] line : LINES) {
            boolean done = true;
            for (int cell : line) {
                if (!calledNumbers[card[cell]]) {
                    done = false;
                    break;
                }
            }
            if (done) {
                count++;
            }
        }
        return count;
    }

    @Override
    public Map<String, Integer> livePoints() {
        return linesPerPlayer();
    }

    // ------------------------------------------------------------------ bots

    @Override
    public void onTimeout() {
        List<Integer> open = openNumbers();
        apply(currentPlayer(), new Move.Call(open.get(new Random().nextInt(open.size()))));
    }

    @Override
    public Move chooseBotMove(Difficulty difficulty, Random random) {
        List<Integer> open = openNumbers();
        if (difficulty == Difficulty.EASY && random.nextDouble() < 0.6) {
            return new Move.Call(open.get(random.nextInt(open.size())));
        }
        // A bot only looks at its own card, just like a person would.
        int[] card = cards.get(currentPlayer());
        int[] position = new int[26];
        for (int i = 0; i < 25; i++) {
            position[card[i]] = i;
        }
        double bestScore = Double.NEGATIVE_INFINITY;
        int bestNumber = open.get(0);
        for (int number : open) {
            double score = 0;
            int cell = position[number];
            for (int[] line : LINES) {
                boolean contains = false;
                int marked = 0;
                for (int c : line) {
                    if (c == cell) contains = true;
                    if (called[card[c]]) marked++;
                }
                if (contains) {
                    score += (marked + 1) * (marked + 1);
                    if (marked == 4) score += 50; // completes a line
                }
            }
            if (difficulty == Difficulty.NORMAL) {
                score += random.nextDouble() * 6;
            }
            if (score > bestScore) {
                bestScore = score;
                bestNumber = number;
            }
        }
        return new Move.Call(bestNumber);
    }

    private List<Integer> openNumbers() {
        List<Integer> open = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            if (!called[i]) open.add(i);
        }
        return open;
    }

    @Override
    public GameRound copy() {
        return new BingoRound(this);
    }

    @Override
    public ObjectNode view(String viewerId) {
        ObjectNode view = baseView();
        int[] card = cards.get(viewerId);
        if (card != null) {
            view.set("card", intArray(card));
            ArrayNode done = view.putArray("myLines");
            for (int i = 0; i < LINES.length; i++) {
                boolean complete = true;
                for (int cell : LINES[i]) {
                    if (!called[card[cell]]) {
                        complete = false;
                        break;
                    }
                }
                if (complete) done.add(i);
            }
        }
        ArrayNode calledArray = view.putArray("called");
        callOrder.forEach(calledArray::add);
        ArrayNode callerArray = view.putArray("callers");
        callers.forEach(callerArray::add);
        ObjectNode lines = view.putObject("lines");
        linesPerPlayer().forEach(lines::put);
        view.put("linesToWin", LINES_TO_WIN);
        // Reveal every card once the round is over.
        if (isOver()) {
            ObjectNode all = view.putObject("cards");
            cards.forEach((player, c) -> all.set(player, intArray(c)));
        }
        return view;
    }
}
