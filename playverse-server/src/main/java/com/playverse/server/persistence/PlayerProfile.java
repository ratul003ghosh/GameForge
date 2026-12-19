package com.playverse.server.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Lifetime results for a player name. There are no accounts: players are grouped by name,
 * ignoring upper/lower case. Bots are never stored.
 */
@Entity
@Table(name = "player_profiles", uniqueConstraints = @UniqueConstraint(name = "uk_player_name", columnNames = "nameKey"))
public class PlayerProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String nameKey;

    @Column(nullable = false, length = 32)
    private String displayName;

    private int matchesPlayed;

    private int matchesWon;

    private Instant lastPlayedAt;

    protected PlayerProfile() {
        // for JPA
    }

    public PlayerProfile(String displayName) {
        this.displayName = displayName;
        this.nameKey = keyFor(displayName);
    }

    public static String keyFor(String name) {
        return name.trim().toLowerCase();
    }

    public void recordMatch(String displayName, boolean won, Instant at) {
        this.displayName = displayName;
        this.matchesPlayed++;
        if (won) {
            this.matchesWon++;
        }
        this.lastPlayedAt = at;
    }

    public Long getId() { return id; }
    public String getNameKey() { return nameKey; }
    public String getDisplayName() { return displayName; }
    public int getMatchesPlayed() { return matchesPlayed; }
    public int getMatchesWon() { return matchesWon; }
    public Instant getLastPlayedAt() { return lastPlayedAt; }
}
