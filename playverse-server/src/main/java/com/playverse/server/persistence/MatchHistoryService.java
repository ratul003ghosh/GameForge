package com.playverse.server.persistence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Saves finished matches. Called from room game-loop threads, but the work runs on the
 * "db-writer" pool (@Async), so a slow database never freezes a game.
 */
@Service
public class MatchHistoryService {

    private static final Logger log = LoggerFactory.getLogger(MatchHistoryService.class);

    private final MatchRecordRepository matches;
    private final PlayerProfileRepository profiles;
    private final TransactionTemplate transaction;

    public MatchHistoryService(MatchRecordRepository matches, PlayerProfileRepository profiles,
                               TransactionTemplate transaction) {
        this.matches = matches;
        this.profiles = profiles;
        this.transaction = transaction;
    }

    @Async("dbExecutor")
    public CompletableFuture<Long> record(MatchSummary summary) {
        try {
            Long id = transaction.execute(status -> save(summary));
            log.info("Saved {} match from room {} on {}", summary.game(), summary.roomCode(),
                    Thread.currentThread().getName());
            return CompletableFuture.completedFuture(id);
        } catch (RuntimeException e) {
            log.error("Could not save match from room {}", summary.roomCode(), e);
            return CompletableFuture.failedFuture(e);
        }
    }

    private Long save(MatchSummary summary) {
        List<MatchSummary.Participant> people = summary.participants();
        String players = people.stream().map(MatchSummary.Participant::name).collect(Collectors.joining(", "));
        String winners = people.stream().filter(MatchSummary.Participant::winner)
                .map(MatchSummary.Participant::name).collect(Collectors.joining(", "));
        int humans = (int) people.stream().filter(p -> !p.bot()).count();

        MatchRecord record = matches.save(new MatchRecord(summary.game(), summary.roomCode(), summary.startedAt(),
                summary.finishedAt(), summary.rounds(), humans, truncate(players, 400), truncate(winners, 200)));

        for (MatchSummary.Participant person : people) {
            if (person.bot()) {
                continue;
            }
            PlayerProfile profile = profiles.findByNameKey(PlayerProfile.keyFor(person.name()))
                    .orElseGet(() -> new PlayerProfile(person.name()));
            profile.recordMatch(person.name(), person.winner(), summary.finishedAt());
            profiles.save(profile);
        }
        return record.getId();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
