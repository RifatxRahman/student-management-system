package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.SeatPlanDtos.AutoAssignSeatPlanRequest;
import com.sms.studentmanagement.dto.SeatPlanDtos.BulkSaveSeatPlanRequest;
import com.sms.studentmanagement.dto.SeatPlanDtos.RoomAllocationItem;
import com.sms.studentmanagement.dto.SeatPlanDtos.SeatPlanAssignmentItem;
import com.sms.studentmanagement.dto.SeatPlanDtos.SeatPlanRow;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamSeatPlan;
import com.sms.studentmanagement.entity.Room;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSeatPlanRepository;
import com.sms.studentmanagement.repository.RoomRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SeatPlanService {

    private final ExamRepository examRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final RoomRepository roomRepository;
    private final ExamSeatPlanRepository seatPlanRepository;

    @Transactional(readOnly = true)
    public List<SeatPlanRow> list(Long examId, Long sectionId) {
        Exam exam = findExam(examId);
        List<Enrollment> enrollments = loadEnrollments(exam, sectionId);
        Map<Long, ExamSeatPlan> byEnrollment = loadSeatPlanMap(examId);
        return enrollments.stream()
                .map(e -> toRow(examId, e, byEnrollment.get(e.getId())))
                .toList();
    }

    @Transactional
    public List<SeatPlanRow> autoAssign(Long examId, AutoAssignSeatPlanRequest request) {
        Exam exam = findExam(examId);
        requireEditable(exam);

        List<Enrollment> enrollments = loadEnrollments(exam, request.sectionId());
        if (enrollments.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সিট প্ল্যানের জন্য কোনো সক্রিয় শিক্ষার্থী পাওয়া যায়নি");
        }

        boolean overwrite = request.overwriteExisting() == null || request.overwriteExisting();
        Map<Long, ExamSeatPlan> existingByEnrollment = loadSeatPlanMap(examId);

        List<Enrollment> targets = overwrite
                ? enrollments
                : enrollments.stream().filter(e -> !existingByEnrollment.containsKey(e.getId())).toList();

        if (targets.isEmpty()) {
            return enrollments.stream()
                    .map(e -> toRow(examId, e, existingByEnrollment.get(e.getId())))
                    .toList();
        }

        int totalCapacity = request.roomAllocations().stream()
                .mapToInt(r -> r.benches() * r.seatsPerBench())
                .sum();
        if (targets.size() > totalCapacity) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "নির্বাচিত কক্ষগুলোতে মোট আসন (" + totalCapacity + ") শিক্ষার্থীর সংখ্যার (" + targets.size() + ") চেয়ে কম");
        }

        Map<Long, Room> roomsById = loadRoomsById(
                request.roomAllocations().stream().map(RoomAllocationItem::roomId).toList());

        List<SeatSlot> slots = buildSlots(request.roomAllocations(), roomsById, targets.size());
        List<ExamSeatPlan> toSave = new ArrayList<>(targets.size());
        for (int i = 0; i < targets.size(); i++) {
            Enrollment enrollment = targets.get(i);
            SeatSlot slot = slots.get(i);
            ExamSeatPlan plan = existingByEnrollment.getOrDefault(enrollment.getId(), new ExamSeatPlan());
            plan.setExam(exam);
            plan.setEnrollment(enrollment);
            plan.setRoom(slot.room());
            plan.setRoomName(slot.roomName());
            plan.setBenchNumber(slot.benchNumber());
            plan.setSeatPosition(slot.seatPosition());
            toSave.add(plan);
        }
        seatPlanRepository.saveAll(toSave);

        Map<Long, ExamSeatPlan> updatedMap = loadSeatPlanMap(examId);
        return enrollments.stream()
                .map(e -> toRow(examId, e, updatedMap.get(e.getId())))
                .toList();
    }

    @Transactional
    public List<SeatPlanRow> bulkSave(Long examId, BulkSaveSeatPlanRequest request) {
        Exam exam = findExam(examId);
        requireEditable(exam);

        List<Enrollment> enrollments = loadEnrollments(exam, null);
        Map<Long, Enrollment> enrollmentById = new HashMap<>();
        for (Enrollment e : enrollments) {
            enrollmentById.put(e.getId(), e);
        }

        Map<Long, Room> roomsById = loadRoomsById(
                request.assignments().stream().map(SeatPlanAssignmentItem::roomId).toList());
        Map<Long, ExamSeatPlan> existingByEnrollment = loadSeatPlanMap(examId);

        List<ExamSeatPlan> toSave = new ArrayList<>(request.assignments().size());
        for (SeatPlanAssignmentItem item : request.assignments()) {
            Enrollment enrollment = enrollmentById.get(item.enrollmentId());
            if (enrollment == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "শিক্ষার্থী এই পরীক্ষার শ্রেণি/সেশনের সাথে যুক্ত নয়");
            }
            Room room = item.roomId() != null ? roomsById.get(item.roomId()) : null;
            String roomName = item.roomName().trim();
            if (roomName.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "কক্ষের নাম ফাঁকা হতে পারবে না");
            }
            ExamSeatPlan plan = existingByEnrollment.getOrDefault(enrollment.getId(), new ExamSeatPlan());
            plan.setExam(exam);
            plan.setEnrollment(enrollment);
            plan.setRoom(room);
            plan.setRoomName(roomName);
            plan.setBenchNumber(item.benchNumber());
            plan.setSeatPosition(trimToNull(item.seatPosition()));
            toSave.add(plan);
        }
        seatPlanRepository.saveAll(toSave);

        Map<Long, ExamSeatPlan> updatedMap = loadSeatPlanMap(examId);
        return enrollments.stream()
                .map(e -> toRow(examId, e, updatedMap.get(e.getId())))
                .toList();
    }

    @Transactional
    public void clear(Long examId, Long sectionId) {
        Exam exam = findExam(examId);
        requireEditable(exam);
        if (sectionId == null) {
            seatPlanRepository.deleteByExamId(examId);
            return;
        }
        List<Long> enrollmentIds = loadEnrollments(exam, sectionId).stream()
                .map(Enrollment::getId)
                .toList();
        if (!enrollmentIds.isEmpty()) {
            seatPlanRepository.deleteByExamIdAndEnrollmentIdIn(examId, enrollmentIds);
        }
    }

    private Exam findExam(Long examId) {
        return examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));
    }

    private void requireEditable(Exam exam) {
        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.CONFLICT, "লক করা সেশনে সিট প্ল্যান পরিবর্তন করা যাবে না");
        }
        if (exam.isLocked()) {
            throw new ApiException(HttpStatus.CONFLICT, "লক করা পরীক্ষায় সিট প্ল্যান পরিবর্তন করা যাবে না; আগে আনলক করুন");
        }
    }

    private List<Enrollment> loadEnrollments(Exam exam, Long sectionId) {
        List<Enrollment> raw = sectionId != null
                ? enrollmentRepository.findBySessionIdAndSectionIdAndStatus(
                        exam.getSession().getId(), sectionId, EnrollmentStatus.ACTIVE)
                : enrollmentRepository.findInClassAndSession(
                        exam.getSession().getId(), exam.getSchoolClass().getId(), EnrollmentStatus.ACTIVE);
        return raw.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getSection().getName())
                        .thenComparingInt(Enrollment::getRollNumber))
                .toList();
    }

    private Map<Long, ExamSeatPlan> loadSeatPlanMap(Long examId) {
        Map<Long, ExamSeatPlan> map = new HashMap<>();
        for (ExamSeatPlan sp : seatPlanRepository.findAllByExamId(examId)) {
            map.put(sp.getEnrollment().getId(), sp);
        }
        return map;
    }

    private Map<Long, Room> loadRoomsById(List<Long> roomIds) {
        List<Long> ids = roomIds.stream().filter(id -> id != null).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Room> map = new HashMap<>();
        for (Room room : roomRepository.findAllById(ids)) {
            map.put(room.getId(), room);
        }
        return map;
    }

    private List<SeatSlot> buildSlots(
            List<RoomAllocationItem> allocations, Map<Long, Room> roomsById, int needed) {
        List<SeatSlot> slots = new ArrayList<>(needed);
        for (RoomAllocationItem item : allocations) {
            Room room = item.roomId() != null ? roomsById.get(item.roomId()) : null;
            String roomName = room != null ? room.getName() : item.roomName().trim();
            int startBench = item.startBench() != null ? item.startBench() : 1;
            int endBench = startBench + item.benches() - 1;
            for (int bench = startBench; bench <= endBench; bench++) {
                for (int seat = 1; seat <= item.seatsPerBench(); seat++) {
                    String pos = item.seatsPerBench() > 1 ? String.valueOf(seat) : null;
                    slots.add(new SeatSlot(room, roomName, bench, pos));
                    if (slots.size() >= needed) {
                        return slots;
                    }
                }
            }
        }
        return slots;
    }

    private SeatPlanRow toRow(Long examId, Enrollment e, ExamSeatPlan sp) {
        String group = e.getGroupName() != null ? e.getGroupName() : e.getSection().getGroupName();
        return new SeatPlanRow(
                sp != null ? sp.getId() : null,
                examId,
                e.getId(),
                e.getStudent().getId(),
                e.getStudent().getStudentCode(),
                e.getStudent().getFullName(),
                e.getRollNumber(),
                e.getSection().getId(),
                e.getSection().getName(),
                group,
                sp != null && sp.getRoom() != null ? sp.getRoom().getId() : null,
                sp != null ? sp.getRoomName() : null,
                sp != null ? sp.getBenchNumber() : null,
                sp != null ? sp.getSeatPosition() : null);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record SeatSlot(Room room, String roomName, int benchNumber, String seatPosition) {
    }
}
