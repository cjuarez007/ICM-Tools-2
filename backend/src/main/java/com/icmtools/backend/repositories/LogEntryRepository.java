package com.icmtools.backend.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icmtools.backend.models.LogEntry;

public interface LogEntryRepository extends JpaRepository<LogEntry, Long> {
}
