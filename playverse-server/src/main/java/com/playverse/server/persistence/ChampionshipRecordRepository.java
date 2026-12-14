package com.playverse.server.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChampionshipRecordRepository extends JpaRepository<ChampionshipRecord, Long> {
    Optional<ChampionshipRecord> findByNameKey(String nameKey);
}
