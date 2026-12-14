package com.playverse.server.web;

import com.playverse.games.penfight.PenFightScenario;
import com.playverse.games.penfight.PenFightScenarioGenerator;
import com.playverse.server.persistence.ChampionshipService;
import com.playverse.server.persistence.ChampionshipService.ChampionshipSnapshot;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST API for the Grand Rewind Championship progression, rewards, and Pen Fight Scenario Generator.
 */
@RestController
@RequestMapping("/api")
public class ChampionshipController {

    private final ChampionshipService service;

    public ChampionshipController(ChampionshipService service) {
        this.service = service;
    }

    @GetMapping("/championship")
    public ChampionshipSnapshot state(@RequestParam(defaultValue = "Kai") String player) {
        return service.getOrCreate(player);
    }

    @PostMapping("/championship/start")
    public ChampionshipSnapshot startNewRun(@RequestBody Map<String, String> body) {
        String player = body.getOrDefault("player", "Kai");
        String difficulty = body.getOrDefault("difficulty", "NORMAL");
        return service.startNewRun(player, difficulty);
    }

    @PostMapping("/championship/round/begin")
    public ChampionshipSnapshot beginRound(@RequestBody Map<String, Object> body) {
        String player = String.valueOf(body.getOrDefault("player", "Kai"));
        int round = body.get("round") instanceof Number n ? n.intValue() : 1;
        return service.setRoundInProgress(player, round);
    }

    @PostMapping("/championship/result")
    public ChampionshipSnapshot recordResult(@RequestBody Map<String, Object> body) {
        String player = String.valueOf(body.getOrDefault("player", "Kai"));
        String runId = body.get("runId") != null ? String.valueOf(body.get("runId")) : null;
        int round = body.get("round") instanceof Number n ? n.intValue() : 1;
        String outcome = String.valueOf(body.getOrDefault("outcome", "LOSS"));
        String nativeResult = body.get("nativeResult") != null ? String.valueOf(body.get("nativeResult")) : null;
        return service.recordRoundResult(player, runId, round, outcome, nativeResult);
    }

    @GetMapping("/scenarios/generate")
    public PenFightScenario generateScenario(
            @RequestParam(defaultValue = "FREE_PLAY") String policy,
            @RequestParam(required = false) Long seed,
            @RequestParam(required = false) String opponent
    ) {
        PenFightScenario.Policy p = PenFightScenario.Policy.parse(policy, PenFightScenario.Policy.FREE_PLAY);
        return PenFightScenarioGenerator.generate(p, seed, opponent);
    }
}
