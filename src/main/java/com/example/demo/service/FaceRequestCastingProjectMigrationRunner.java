package com.example.demo.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Safe idempotent startup migration runner that tags pre-existing Casting Company projects as LEGACY_CC
 * and links previously accepted Face Requests to their working CastingProject records.
 */
@Component
public class FaceRequestCastingProjectMigrationRunner implements ApplicationRunner {

    private final FaceRequestCastingProjectSyncService syncService;

    public FaceRequestCastingProjectMigrationRunner(FaceRequestCastingProjectSyncService syncService) {
        this.syncService = syncService;
    }

    @Override
    public void run(ApplicationArguments args) {
        syncService.migrateExistingData();
    }
}
