package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.entity.Subject;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.util.GradeBand;
import com.sms.studentmanagement.util.ResultCalculator;
import com.sms.studentmanagement.util.ResultCalculator.SubjectInput;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class AcademicStep2Test {

    @Test
    void subjectDeleteGuardBlocksWhenUsedInClassOrExam() {
        SubjectRepository subRepo = mock(SubjectRepository.class);
        ClassSubjectRepository csRepo = mock(ClassSubjectRepository.class);
        ExamSubjectRepository esRepo = mock(ExamSubjectRepository.class);

        Subject sub = new Subject();
        sub.setId(5L);
        sub.setName("বাংলা ১ম পত্র");
        sub.setCode("BAN1");
        when(subRepo.findById(5L)).thenReturn(Optional.of(sub));

        SubjectService service = new SubjectService(subRepo, csRepo, esRepo);

        when(csRepo.existsBySubjectId(5L)).thenReturn(true);
        ApiException ex = assertThrows(ApiException.class, () -> service.delete(5L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());

        when(csRepo.existsBySubjectId(5L)).thenReturn(false);
        when(esRepo.existsBySubjectId(5L)).thenReturn(false);
        service.delete(5L);
        verify(subRepo).delete(sub);
    }

    @Test
    void combinedPassAndComponentPassWorkInResultCalculator() {
        List<GradeBand> bands = List.of(
                new GradeBand(new BigDecimal("80"), "A+", new BigDecimal("5.00")),
                new GradeBand(new BigDecimal("33"), "D", new BigDecimal("1.00")),
                new GradeBand(new BigDecimal("0"), "F", new BigDecimal("0.00"))
        );

        // Bangla 1st (subjectId=1, paired with 2): 25 marks (below 33 alone, but paired!)
        // Bangla 2nd (subjectId=2, paired with 1): 55 marks -> combined 80/200 = 40% >= 33% -> PASS!
        SubjectInput ban1 = new SubjectInput(
                101L, new BigDecimal("100"), new BigDecimal("33"), false, true, false, new BigDecimal("25"),
                1L, 2L, new BigDecimal("23"), new BigDecimal("10"), null,
                new BigDecimal("15"), new BigDecimal("10"), null);
        SubjectInput ban2 = new SubjectInput(
                102L, new BigDecimal("100"), new BigDecimal("33"), false, true, false, new BigDecimal("55"),
                2L, 1L, new BigDecimal("23"), new BigDecimal("10"), null,
                new BigDecimal("40"), new BigDecimal("15"), null);

        ResultCalculator.Result res = ResultCalculator.calculate(
                List.of(ban1, ban2), bands, new BigDecimal("2.00"), new BigDecimal("5.00"));
        assertTrue(res.passed());
        assertTrue(res.subjects().get(0).passed());
        assertTrue(res.subjects().get(1).passed());

        // Standalone subject failing component CQ pass (total 40 >= 33, but CQ 18 < cqPass 23) -> FAIL!
        SubjectInput math = new SubjectInput(
                103L, new BigDecimal("100"), new BigDecimal("33"), false, true, false, new BigDecimal("40"),
                3L, null, new BigDecimal("23"), new BigDecimal("10"), null,
                new BigDecimal("18"), new BigDecimal("22"), null);
        ResultCalculator.Result failRes = ResultCalculator.calculate(
                List.of(math), bands, new BigDecimal("2.00"), new BigDecimal("5.00"));
        assertFalse(failRes.passed());
        assertFalse(failRes.subjects().get(0).passed());
    }
}
