package com.playverse.games.dotsboxes;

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
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Dots &amp; Boxes on an n x n grid of boxes (4x4 for two players, 5x5 for three or four).
 *
 * <p>Lines are stored in two arrays:
 * horizontal line (row r, col c) is h[r * n + c] for r in 0..n, c in 0..n-1;
 * vertical line (row r, col c) is v[r * (n + 1) + c] for r in 0..n-1, c in 0..n.
 * Each entry holds the seat that drew it, or -1.
 */
public class DotsAndBoxesRound extends AbstractRound {

    private final int n;
    private final int[] h;
    private final int[] v;
    private final int[] boxes;
    private int turnSeat;
    private Move.Line lastLine;

    public DotsAndBoxesRound(RoundContext context) {
        super(context);
        if (players.size() < 2 || players.size() > 4) {
            throw new IllegalArgumentException("Dots & Boxes needs 2 to 4 players");
        }
        n = players.size() == 2 ? 4 : 5;
        h = new int[(n + 1) * n];
        v = new int[n * (n + 1)];
        boxes = new int[n * n];
        Arrays.fill(h, -1);
        Arrays.fill(v, -1);
        Arrays.fill(boxes, -1);
    }

    private DotsAndBoxesRound(DotsAndBoxesRound other) {
        super(other);
        n = other.n;
        h = other.h.clone();
        v = other.v.clone();
        boxes = other.boxes.clone();
        turnSeat = other.turnSeat;
        lastLine = other.lastLine;
    }

    @Override
    public GameType type() {
        return GameType.DOTS_AND_BOXES;
    }

    public int size() {
        return n;
    }

    @Override
    public String currentPlayer() {
        return isOver() ? null : players.get(turnSeat);
    }

    @Override
    public void apply(String playerId, Move move) {
        requireTurn(playerId);
        if (!(move instanceof Move.Line line)) {
            throw new IllegalMoveException("Pick a line between two dots");
        }
        int[] lines = line.orient() == 'H' ? h : v;
        if (line.index() < 0 || line.index() >= lines.length) {
            throw new IllegalMoveException("That line is not on the board");
        }
        if (lines[line.index()] >= 0) {
            throw new IllegalMoveException("That line is already drawn");
        }
        lines[line.index()] = turnSeat;
        lastLine = line;

        int closed = claimClosedBoxes(turnSeat);
        if (closed > 0) {
            event("box", name(playerId) + " closed " + (closed == 1 ? "a box" : closed + " boxes") + " and goes again",
                    playerId);
        } else {
            turnSeat = (turnSeat + 1) % players.size();
        }
        if (allBoxesClaimed()) {
            finish();
        }
    }

    /** Gives every newly completed box to {@code seat}; returns how many were closed. */
    private int claimClosedBoxes(int seat) {
        int closed = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (boxes[r * n + c] < 0 && sidesDrawn(r, c) == 4) {
                    boxes[r * n + c] = seat;
                    closed++;
                }
            }
        }
        return closed;
    }

    private int sidesDrawn(int r, int c) {
        int count = 0;
        if (h[r * n + c] >= 0) count++;
        if (h[(r + 1) * n + c] >= 0) count++;
        if (v[r * (n + 1) + c] >= 0) count++;
        if (v[r * (n + 1) + c + 1] >= 0) count++;
        return count;
    }

    private boolean allBoxesClaimed() {
        for (int owner : boxes) {
            if (owner < 0) {
                return false;
            }
        }
        return true;
    }

    private Map<String, Integer> boxCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        players.forEach(p -> counts.put(p, 0));
        for (int owner : boxes) {
            if (owner >= 0) {
                counts.merge(players.get(owner), 1, Integer::sum);
            }
        }
        return counts;
    }

    @Override
    public Map<String, Integer> livePoints() {
        return boxCounts();
    }

    private void finish() {
        Map<String, Integer> counts = boxCounts();
        int best = counts.values().stream().max(Integer::compare).orElse(0);
        List<String> winners = counts.entrySet().stream()
                .filter(e -> e.getValue() == best).map(Map.Entry::getKey).toList();
        String summary = winners.size() == 1
                ? name(winners.get(0)) + " took the most boxes (" + best + ")"
                : "Tied on " + best + " boxes";
        outcome = new RoundOutcome(winners, counts, summary);
    }

    // ------------------------------------------------------------------ bots

    @Override
    public void onTimeout() {
        List<Move.Line> free = freeLines();
        apply(currentPlayer(), free.get(new Random().nextInt(free.size())));
    }

    @Override
    public Move chooseBotMove(Difficulty difficulty, Random random) {
        List<Move.Line> free = freeLines();
        if (difficulty == Difficulty.EASY && random.nextDouble() < 0.5) {
            return free.get(random.nextInt(free.size()));
        }
        List<Move.Line> completing = new ArrayList<>();
        List<Move.Line> safe = new ArrayList<>();
        List<Move.Line> risky = new ArrayList<>();
        for (Move.Line line : free) {
            int[] before = countSidesAround(line);
            if (before[1] > 0) {
                completing.add(line);
            } else if (before[0] > 0) {
                risky.add(line);
            } else {
                safe.add(line);
            }
        }
        if (!completing.isEmpty()) {
            return completing.get(random.nextInt(completing.size()));
        }
        if (!safe.isEmpty()) {
            return safe.get(random.nextInt(safe.size()));
        }
        if (difficulty != Difficulty.HARD) {
            return risky.get(random.nextInt(risky.size()));
        }
        // Hard: give away as few boxes as possible.
        Move.Line best = risky.get(0);
        int fewest = Integer.MAX_VALUE;
        for (Move.Line line : risky) {
            int given = boxesGivenAway(line);
            if (given < fewest) {
                fewest = given;
                best = line;
            }
        }
        return best;
    }

    /**
     * For the boxes touching this line, returns {boxes that would get a 3rd side, boxes that would be closed}.
     */
    private int[] countSidesAround(Move.Line line) {
        int third = 0;
        int closes = 0;
        for (int[] box : adjacentBoxes(line)) {
            int sides = sidesDrawn(box[0], box[1]);
            if (sides == 3) closes++;
            if (sides == 2) third++;
        }
        return new int[]{third, closes};
    }

    /** Simulates the opponent greedily closing boxes after this line and counts them. */
    private int boxesGivenAway(Move.Line line) {
        DotsAndBoxesRound sim = new DotsAndBoxesRound(this);
        (line.orient() == 'H' ? sim.h : sim.v)[line.index()] = turnSeat;
        int given = 0;
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Move.Line candidate : sim.freeLines()) {
                if (sim.countSidesAround(candidate)[1] > 0) {
                    (candidate.orient() == 'H' ? sim.h : sim.v)[candidate.index()] = 0;
                    given += sim.claimClosedBoxes(0);
                    progress = true;
                    break;
                }
            }
        }
        return given;
    }

    private List<int[]> adjacentBoxes(Move.Line line) {
        List<int[]> result = new ArrayList<>(2);
        if (line.orient() == 'H') {
            int r = line.index() / n;
            int c = line.index() % n;
            if (r > 0) result.add(new int[]{r - 1, c});
            if (r < n) result.add(new int[]{r, c});
        } else {
            int r = line.index() / (n + 1);
            int c = line.index() % (n + 1);
            if (c > 0) result.add(new int[]{r, c - 1});
            if (c < n) result.add(new int[]{r, c});
        }
        return result;
    }

    private List<Move.Line> freeLines() {
        List<Move.Line> free = new ArrayList<>();
        for (int i = 0; i < h.length; i++) if (h[i] < 0) free.add(new Move.Line('H', i));
        for (int i = 0; i < v.length; i++) if (v[i] < 0) free.add(new Move.Line('V', i));
        return free;
    }

    @Override
    public GameRound copy() {
        return new DotsAndBoxesRound(this);
    }

    @Override
    public ObjectNode view(String viewerId) {
        ObjectNode view = baseView();
        view.put("size", n);
        view.set("h", ownersArray(h));
        view.set("v", ownersArray(v));
        view.set("boxes", ownersArray(boxes));
        ObjectNode counts = view.putObject("boxCounts");
        new HashMap<>(boxCounts()).forEach(counts::put);
        if (lastLine != null) {
            ObjectNode last = view.putObject("last");
            last.put("orient", String.valueOf(lastLine.orient()));
            last.put("index", lastLine.index());
        }
        return view;
    }
}
