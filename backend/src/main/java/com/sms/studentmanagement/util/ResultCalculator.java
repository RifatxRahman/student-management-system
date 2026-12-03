package com.sms.studentmanagement.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResultCalculator {

    private static final BigDecimal ZERO_POINT = new BigDecimal("0.00");

    private ResultCalculator() {
    }

    /** entered = মার্কস সারি আছে কি না। absent = অনুপস্থিত। marks = নম্বর (অনুপস্থিত হলে null)। */
    public record SubjectInput(
            Long examSubjectId, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
            boolean entered, boolean absent, BigDecimal marks,
            Long subjectId, Long combinedPairSubjectId,
            BigDecimal cqPass, BigDecimal mcqPass, BigDecimal practicalPass,
            BigDecimal cqMarks, BigDecimal mcqMarks, BigDecimal practicalMarks) {

        public SubjectInput(
                Long examSubjectId, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean entered, boolean absent, BigDecimal marks) {
            this(examSubjectId, fullMarks, passMarks, optional, entered, absent, marks,
                    null, null, null, null, null, null, null, null);
        }
    }

    /** counted = false মানে এই বিষয়ে কিছু ধরা হয়নি (ঐচ্ছিক বিষয় শিক্ষার্থী নেয়নি)। */
    public record SubjectResult(
            Long examSubjectId, boolean optional, boolean counted, boolean absent,
            BigDecimal marks, String grade, BigDecimal gradePoint, boolean passed) {
    }

    public record Result(
            List<SubjectResult> subjects, BigDecimal totalMarks, BigDecimal totalFullMarks,
            BigDecimal averageMarks, BigDecimal gpa, String grade, boolean passed) {
    }

    /**
     * একজন শিক্ষার্থীর ফল। আবশ্যিক বিষয়ের মার্কস না থাকলে (entered = false) IllegalStateException।
     * ঐচ্ছিক বিষয়ে মার্কস না থাকলে বা অনুপস্থিত হলে ধরে নেওয়া হয় বিষয়টা নেয়নি।
     */
    public static Result calculate(
            List<SubjectInput> inputs, List<GradeBand> bands, BigDecimal optionalBaseGpa, BigDecimal maxGpa) {
        GradeBand lowest = bands.stream()
                .min(Comparator.comparing(GradeBand::minPercent))
                .orElseThrow(() -> new IllegalStateException("গ্রেড স্কেল খালি"));

        List<SubjectResult> results = new ArrayList<>();
        Map<Long, SubjectInput> bySubjectId = new HashMap<>();
        for (SubjectInput in : inputs) {
            if (in.subjectId() != null && in.entered() && !(in.optional() && in.absent())) {
                bySubjectId.put(in.subjectId(), in);
            }
        }

        BigDecimal totalMarks = BigDecimal.ZERO;
        BigDecimal totalFull = BigDecimal.ZERO;
        BigDecimal pointSum = BigDecimal.ZERO;
        BigDecimal bestBonus = BigDecimal.ZERO;
        int compulsory = 0;
        int counted = 0;
        boolean allPassed = true;

        for (int i = 0; i < inputs.size(); i++) {
            SubjectInput in = inputs.get(i);
            if (!in.entered() && !in.optional()) {
                throw new IllegalStateException("আবশ্যিক বিষয়ের মার্কস এন্ট্রি বাকি");
            }
            boolean taken = in.entered() && !(in.optional() && in.absent());
            if (!taken) {
                results.add(new SubjectResult(in.examSubjectId(), in.optional(), false, false, null, null, null, true));
                continue;
            }

            BigDecimal marks = in.absent() ? null : in.marks();
            SubjectInput partner = in.combinedPairSubjectId() != null
                    ? bySubjectId.get(in.combinedPairSubjectId())
                    : null;

            boolean passed;
            BigDecimal evalMarks;
            BigDecimal evalFull;
            if (partner != null) {
                passed = !in.absent() && !partner.absent()
                        && nz(marks).add(nz(partner.marks()))
                                .compareTo(nz(in.passMarks()).add(nz(partner.passMarks()))) >= 0
                        && meetsCombinedComponentPass(in.cqPass(), partner.cqPass(), in.cqMarks(), partner.cqMarks())
                        && meetsCombinedComponentPass(in.mcqPass(), partner.mcqPass(), in.mcqMarks(), partner.mcqMarks())
                        && meetsCombinedComponentPass(
                                in.practicalPass(), partner.practicalPass(), in.practicalMarks(), partner.practicalMarks());
                evalMarks = nz(marks).add(nz(partner.marks()));
                evalFull = nz(in.fullMarks()).add(nz(partner.fullMarks()));
            } else {
                passed = !in.absent()
                        && marks.compareTo(in.passMarks()) >= 0
                        && meetsComponentPass(in.cqPass(), in.cqMarks())
                        && meetsComponentPass(in.mcqPass(), in.mcqMarks())
                        && meetsComponentPass(in.practicalPass(), in.practicalMarks());
                evalMarks = marks;
                evalFull = in.fullMarks();
            }

            String grade;
            BigDecimal point;
            if (passed) {
                GradeCalculator.Result found = GradeCalculator.lookup(bands, evalMarks, evalFull);
                grade = found.grade();
                point = found.gradePoint();
            } else {
                grade = lowest.grade();
                point = ZERO_POINT;
            }

            totalMarks = totalMarks.add(marks == null ? BigDecimal.ZERO : marks);
            totalFull = totalFull.add(in.fullMarks());
            counted++;
            if (in.optional()) {
                if (passed) {
                    bestBonus = bestBonus.max(point.subtract(optionalBaseGpa).max(BigDecimal.ZERO));
                }
            } else {
                compulsory++;
                pointSum = pointSum.add(point);
                if (!passed) {
                    allPassed = false;
                }
            }
            results.add(new SubjectResult(in.examSubjectId(), in.optional(), true, in.absent(), marks, grade, point, passed));
        }

        if (compulsory == 0) {
            throw new IllegalStateException("কমপক্ষে একটা আবশ্যিক বিষয় লাগবে");
        }

        BigDecimal gpa;
        if (allPassed) {
            BigDecimal raw = pointSum.add(bestBonus).divide(BigDecimal.valueOf(compulsory), 10, RoundingMode.HALF_UP);
            gpa = raw.min(maxGpa).setScale(2, RoundingMode.HALF_UP);
        } else {
            gpa = ZERO_POINT;
        }
        String grade = allPassed ? overallGrade(bands, gpa) : lowest.grade();
        BigDecimal average = totalMarks.divide(BigDecimal.valueOf(counted), 2, RoundingMode.HALF_UP);

        return new Result(
                results, totalMarks.setScale(2, RoundingMode.HALF_UP), totalFull.setScale(2, RoundingMode.HALF_UP),
                average, gpa, grade, allPassed);
    }

    /** GPA-র সমান বা ঠিক নিচের গ্রেড পয়েন্টওয়ালা গ্রেড (যেমন GPA ৪.৮৩ ➜ ৪.০০ = A)। */
    public static String overallGrade(List<GradeBand> bands, BigDecimal gpa) {
        return bands.stream()
                .filter(b -> b.gradePoint().compareTo(gpa) <= 0)
                .max(Comparator.comparing(GradeBand::gradePoint).thenComparing(GradeBand::minPercent))
                .map(GradeBand::grade)
                .orElseGet(() -> bands.stream()
                        .min(Comparator.comparing(GradeBand::minPercent))
                        .map(GradeBand::grade)
                        .orElseThrow());
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static boolean meetsComponentPass(BigDecimal passThreshold, BigDecimal obtained) {
        if (passThreshold == null || passThreshold.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return obtained != null && obtained.compareTo(passThreshold) >= 0;
    }

    private static boolean meetsCombinedComponentPass(
            BigDecimal passA, BigDecimal passB, BigDecimal marksA, BigDecimal marksB) {
        BigDecimal required = nz(passA).add(nz(passB));
        if (required.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return nz(marksA).add(nz(marksB)).compareTo(required) >= 0;
    }
}