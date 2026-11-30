package com.playverse.server.persistence;

import com.playverse.shared.model.GameType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** One finished match. */
@Entity
@Table(name = "match_records", indexes = @Index(name = "idx_match_finished", columnList = "finishedAt"))
public class MatchRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private GameType gameType;

    @Column(nullable = false, length = 8)
    private String roomCode;

    @Column(nullable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private Instant finishedAt;

    private int roundsPlayed;

    private int humanPlayers;

    /** Comma-separated names in finishing order. */
    @Column(nullable = false, length = 400)
    private String players;

    /** Comma-separated names of the winners. */
    @Column(nullable = false, length = 200)
    private String winners;

    protected MatchRecord() {
        // for JPA
    }

    public MatchRecord(GameType gameType, String roomCode, Instant startedAt, Instant finishedAt,
                       int roundsPlayed, int humanPlayers, String players, String winners) {
        this.gameType = gameType;
        this.roomCode = roomCode;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.roundsPlayed = roundsPlayed;
        this.humanPlayers = humanPlayers;
        this.players = players;
        this.winners = winners;
    }

    public Long getId() { return id; }
    public GameType getGameType() { return gameType; }
    public String getRoomCode() { return roomCode; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public int getRoundsPlayed() { return roundsPlayed; }
    public int getHumanPlayers() { return humanPlayers; }
    public String getPlayers() { return players; }
    public String getWinners() { return winners; }
}
