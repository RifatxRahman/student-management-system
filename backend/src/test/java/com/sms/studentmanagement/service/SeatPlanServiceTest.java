package com.sms.studentmanagement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.SeatPlanDtos.AutoAssignSeatPlanRequest;
import com.sms.studentmanagement.dto.SeatPlanDtos.RoomAllocationItem;
import com.sms.studentmanagement.dto.SeatPlanDtos.SeatPlanRow;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamSeatPlan;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSeatPlanRepository;
import com.sms.studentmanagement.repository.RoomRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SeatPlanServiceTest {

    @Mock
    private ExamRepository examRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private ExamSeatPlanRepository seatPlanRepository;

    @InjectMocks
    private SeatPlanService service;

    @Test
    void autoAssignDistributesStudentsByRoomAndBench() {
        Exam exam = makeExam(false, false);
        List<Enrollment> enrollments = List.of(
                makeEnrollment(10L, "S001", "A", 1),
                makeEnrollment(11L, "S002", "A", 2),
                makeEnrollment(12L, "S003", "A", 3));

        when(examRepository.findById(1L)).thenReturn(Optional.of(exam));
        when(enrollmentRepository.findInClassAndSession(1L, 1L, EnrollmentStatus.ACTIVE))
                .thenReturn(enrollments);
        when(seatPlanRepository.findAllByExamId(1L)).thenReturn(List.of());
        when(seatPlanRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<SeatPlanRow> result = service.autoAssign(
                1L,
                new AutoAssignSeatPlanRequest(
                        null,
                        List.of(new RoomAllocationItem(null, "Room 101", 2, 2, 1)),
                        true));

        verify(seatPlanRepository).saveAll(anyList());
        assertThat(result).hasSize(3);
    }

    @Test
    void autoAssignRejectsInsufficientCapacity() {
        Exam exam = makeExam(false, false);
        List<Enrollment> enrollments = List.of(
                makeEnrollment(10L, "S001", "A", 1),
                makeEnrollment(11L, "S002", "A", 2),
                makeEnrollment(12L, "S003", "A", 3));

        when(examRepository.findById(1L)).thenReturn(Optional.of(exam));
        when(enrollmentRepository.findInClassAndSession(1L, 1L, EnrollmentStatus.ACTIVE))
                .thenReturn(enrollments);
        when(seatPlanRepository.findAllByExamId(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.autoAssign(
                1L,
                new AutoAssignSeatPlanRequest(
                        null,
                        List.of(new RoomAllocationItem(null, "Room 101", 1, 2, 1)),
                        true)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("আসন");
    }

    @Test
    void autoAssignRejectsWhenExamIsLocked() {
        Exam exam = makeExam(true, false);
        when(examRepository.findById(1L)).thenReturn(Optional.of(exam));

        assertThatThrownBy(() -> service.autoAssign(
                1L,
                new AutoAssignSeatPlanRequest(
                        null,
                        List.of(new RoomAllocationItem(null, "Room 101", 2, 2, 1)),
                        true)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("লক করা");
    }

    private Exam makeExam(boolean examLocked, boolean sessionLocked) {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setLocked(sessionLocked);

        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setId(1L);
        schoolClass.setName("Class 6");

        Exam exam = new Exam();
        exam.setId(1L);
        exam.setSession(session);
        exam.setSchoolClass(schoolClass);
        exam.setLocked(examLocked);
        return exam;
    }

    private Enrollment makeEnrollment(Long id, String code, String sectionName, int roll) {
        Student st = new Student();
        st.setId(id);
        st.setStudentCode(code);
        st.setFullName("Student " + code);

        Section sec = new Section();
        sec.setId(1L);
        sec.setName(sectionName);

        Enrollment e = new Enrollment();
        e.setId(id);
        e.setStudent(st);
        e.setSection(sec);
        e.setRollNumber(roll);
        e.setStatus(EnrollmentStatus.ACTIVE);
        return e;
    }
}
