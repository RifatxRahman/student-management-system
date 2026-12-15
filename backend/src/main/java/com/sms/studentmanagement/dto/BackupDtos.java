package com.sms.studentmanagement.dto;

import java.time.Instant;
import java.util.Map;

/** ARC-02: ব্যাকআপের response গুলো controller থেকে আলাদা রাখা হয়েছে। */
public final class BackupDtos {

    private BackupDtos() {
    }

    public record BackupSummaryResponse(
            Instant generatedAt,
            Map<String, Long> tableCounts,
            int photoFileCount,
            long photoTotalBytes) {
    }

    public record BackupVerifyResponse(
            boolean valid,
            String message,
            int totalEntries,
            int dataFiles,
            int photoFiles,
            Map<String, Object> manifest) {
    }

    public record RestoreResponse(
            boolean valid,
            boolean dryRun,
            String message,
            int tableCount,
            int insertStatements,
            String safetyCopy) {
    }
}
