package com.playverse.server.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MatchRecordRepository extends JpaRepository<MatchRecord, Long> {

    List<MatchRecord> findTop10ByOrderByFinishedAtDesc();
}
