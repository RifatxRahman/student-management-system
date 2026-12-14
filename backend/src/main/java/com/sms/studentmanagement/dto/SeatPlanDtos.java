package com.sms.studentmanagement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class SeatPlanDtos {

    private SeatPlanDtos() {
    }

    public record SeatPlanRow(
            Long id,
            Long examId,
            Long enrollmentId,
            Long studentId,
            String studentCode,
            String fullName,
            int rollNumber,
            Long sectionId,
            String sectionName,
            String groupName,
            Long roomId,
            String roomName,
            Integer benchNumber,
            String seatPosition) {
    }

    public record RoomAllocationItem(
            Long roomId,
            @NotBlank @Size(max = 60) String roomName,
            @NotNull @Min(1) @Max(500) Integer benches,
            @NotNull @Min(1) @Max(6) Integer seatsPerBench,
            @Min(1) @Max(500) Integer startBench) {
    }

    public record AutoAssignSeatPlanRequest(
            Long sectionId,
            @NotEmpty @Valid List<RoomAllocationItem> roomAllocations,
            Boolean overwriteExisting) {
    }

    public record SeatPlanAssignmentItem(
            @NotNull Long enrollmentId,
            Long roomId,
            @NotBlank @Size(max = 60) String roomName,
            @NotNull @Min(1) @Max(500) Integer benchNumber,
            @Size(max = 20) String seatPosition) {
    }

    public record BulkSaveSeatPlanRequest(
            @NotEmpty @Valid List<SeatPlanAssignmentItem> assignments) {
    }
}
