package com.playverse.server.web;

import com.playverse.shared.model.GameType;
import com.playverse.server.monitor.ServerMonitor;
import com.playverse.server.persistence.MatchRecord;
import com.playverse.server.persistence.MatchRecordRepository;
import com.playverse.server.persistence.PlayerProfile;
import com.playverse.server.persistence.PlayerProfileRepository;
import com.playverse.server.room.RoomManager;
import com.playverse.server.room.RoomSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Read-only REST API used by the web client's home screen. Real-time play does
 * not use HTTP;
 * it goes over the WebSocket (browser) or the TCP socket (desktop).
 */
@RestController
@RequestMapping("/api")
public class ArenaRestController {

        private final RoomManager rooms;
        private final MatchRecordRepository matches;
        private final PlayerProfileRepository profiles;
        private final ServerMonitor monitor;

        public ArenaRestController(RoomManager rooms, MatchRecordRepository matches,
                        PlayerProfileRepository profiles, ServerMonitor monitor) {
                this.rooms = rooms;
                this.matches = matches;
                this.profiles = profiles;
                this.monitor = monitor;
        }

        public record GameInfo(String id, String name, String summary, int minPlayers, int maxPlayers,
                        String kind, String scoring) {
        }

        public record RoomInfo(String code, String game, String gameName, String host, int players, int maxPlayers) {
        }

        public record LeaderboardRow(String name, int played, int won, int winRate, Instant lastPlayed) {
        }

        public record MatchRow(long id, String game, String gameName, String players, String winners,
                        int rounds, Instant finishedAt) {
        }

        @GetMapping("/games")
        public List<GameInfo> games() {
                return GameType.values().stream()
                                .map(g -> new GameInfo(g.name(), g.displayName(), g.summary(), g.minPlayers(),
                                                g.maxPlayers(),
                                                g.kind().name(), g.scoring().name()))
                                .toList();
        }

        @GetMapping("/rooms")
        public List<RoomInfo> rooms() {
                return rooms.publicRooms().stream()
                                .map((RoomSummary r) -> new RoomInfo(r.code(), r.game().name(), r.gameName(),
                                                r.hostName(),
                                                r.players(), r.maxPlayers()))
                                .toList();
        }

        @GetMapping("/leaderboard")
        public List<LeaderboardRow> leaderboard() {
                return profiles.findTop10ByOrderByMatchesWonDescMatchesPlayedAscDisplayNameAsc().stream()
                                .map((PlayerProfile p) -> new LeaderboardRow(p.getDisplayName(), p.getMatchesPlayed(),
                                                p.getMatchesWon(),
                                                p.getMatchesPlayed() == 0 ? 0
                                                                : Math.round(100f * p.getMatchesWon()
                                                                                / p.getMatchesPlayed()),
                                                p.getLastPlayedAt()))
                                .toList();
        }

        @GetMapping("/matches/recent")
        public List<MatchRow> recentMatches() {
                return matches.findTop10ByOrderByFinishedAtDesc().stream()
                                .map((MatchRecord m) -> new MatchRow(m.getId(), m.getGameType().name(),
                                                m.getGameType().displayName(),
                                                m.getPlayers(), m.getWinners(), m.getRoundsPlayed(), m.getFinishedAt()))
                                .toList();
        }

        @GetMapping("/server/status")
        public ServerMonitor.Status status() {
                return monitor.status();
        }
}
