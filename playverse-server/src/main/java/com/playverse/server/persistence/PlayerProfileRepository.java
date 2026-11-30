package com.playverse.server.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlayerProfileRepository extends JpaRepository<PlayerProfile, Long> {

    Optional<PlayerProfile> findByNameKey(String nameKey);

    List<PlayerProfile> findTop10ByOrderByMatchesWonDescMatchesPlayedAscDisplayNameAsc();
}
