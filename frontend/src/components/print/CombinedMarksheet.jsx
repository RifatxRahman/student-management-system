import { bnNumber, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { getBorderWrapperStyle, parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'EN',
  borderStyle: 'classic',
  accentColor: '#212121',
  titleText: 'Marks Sheet (Grand Final)',
  showLogo: true,
  showWatermark: true,
  showStudentPhoto: true,
  showGradeScaleTop: true,
  showAttendance: true,
  showComments: true,
  showDigitalSignature: true,
  leftSignatureLabel: "Guardian's Signature",
  centerSignatureLabel: "Class Teacher's Signature",
  rightSignatureLabel: "Head Master's Signature",
  footerNote: 'Powered by Student Management System',
}

export default function CombinedMarksheet({
  institution,
  sessionName,
  className,
  exams = [],
  gradeScale = [],
  student,
  template,
  assets = {},
}) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#212121'
  const fmtNum = (val, minDec, maxDec) => (isEn ? plain(val, minDec, maxDec) : bnNumber(val, minDec, maxDec))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''
  const borderStyle = getBorderWrapperStyle(cfg.borderStyle, accent)

  return (
    <article
      style={borderStyle}
      className="marksheet relative mx-auto mb-6 w-[275mm] max-w-full overflow-hidden bg-white p-5 text-gray-900 shadow print:mb-0 print:w-full print:break-after-page print:shadow-none print:last:break-after-auto"
    >
      {cfg.showWatermark && (assets.watermark || assets.logo) && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.06]">
          <img src={assets.watermark || assets.logo} alt="" className="max-h-[90mm] max-w-[90mm] object-contain" />
        </div>
      )}

      <div className="relative z-10">
        {/* হেডার + গ্রেড স্কেল */}
        <header className="flex items-start justify-between gap-3 border-b border-gray-300 pb-2">
          <div className="flex items-start gap-3">
            {cfg.showStudentPhoto && (
              <PrintStudentPhoto
                studentId={student.studentId}
                hasPhoto={student.hasPhoto}
                name={student.studentName}
                className="h-20 w-16 shrink-0"
                placeholderText={isEn ? 'Photo' : 'ছবি'}
              />
            )}
            <div className="flex items-start gap-3">
              {cfg.showLogo && assets.logo && (
                <img src={assets.logo} alt="লোগো" className="h-14 w-14 shrink-0 object-contain" />
              )}
              <div>
                <h2 className="text-lg font-bold text-gray-900">{schoolName}</h2>
                {schoolAddress && <p className="text-[11px] text-gray-700">{schoolAddress}</p>}
                <div className="mt-1">
                  <span style={{ backgroundColor: accent }} className="inline-block rounded px-3 py-0.5 text-[11px] font-bold text-white">
                    {cfg.titleText || 'Marks Sheet (Grand Final)'}
                  </span>
                </div>
              </div>
            </div>
          </div>

          {cfg.showGradeScaleTop && gradeScale.length > 0 && (
            <table className="shrink-0 border-collapse text-[9px]">
              <thead>
                <tr className="bg-gray-100">
                  <th className="border border-gray-500 px-1.5 py-0.5">Range</th>
                  <th className="border border-gray-500 px-1.5 py-0.5">Grade</th>
                  <th className="border border-gray-500 px-1.5 py-0.5">GPA</th>
                </tr>
              </thead>
              <tbody>
                {gradeScale.map((b) => (
                  <tr key={b.grade}>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center tabular-nums">
                      {fmtNum(b.fromPercent)}–{b.toInclusive ? fmtNum(b.toPercent) : fmtNum(Number(b.toPercent) - 0.01)}
                    </td>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center font-semibold">{b.grade}</td>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center tabular-nums">{fmtNum(b.gradePoint, 2, 2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </header>

        {/* শিক্ষার্থী তথ্য */}
        <section className="mt-2 grid grid-cols-3 gap-x-4 gap-y-0.5 text-[11px]">
          <p>
            <span className="text-gray-600">{isEn ? "Student's Name" : 'নাম'}: </span>
            <strong>{student.studentName}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Class / Section' : 'শ্রেণি / শাখা'}: </span>
            <strong>{className} / {student.sectionName}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Session' : 'শিক্ষাবর্ষ'}: </span>
            <strong className="tabular-nums">{fmtDigits(sessionName)}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Roll No.' : 'রোল'}: </span>
            <strong className="tabular-nums">{fmtNum(student.rollNumber)}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? "Student's ID" : 'আইডি'}: </span>
            <strong className="font-mono tabular-nums">{fmtDigits(student.studentCode)}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Group / Shift' : 'বিভাগ / শিফট'}: </span>
            <span>{student.groupName || '—'} / {student.shift || '—'}</span>
          </p>
        </section>

        {/* মাল্টি-এক্সাম কম্পোনেন্ট টেবিল (PDF Page 2 এর মতো) */}
        <table className="mt-2 w-full border-collapse text-[10px]">
          <thead>
            <tr style={{ backgroundColor: `${accent}14` }}>
              <th rowSpan={2} className="border border-gray-500 px-2 py-1 text-left">
                {isEn ? 'Name of Subjects' : 'বিষয়'}
              </th>
              <th rowSpan={2} className="border border-gray-500 px-1.5 py-1 text-center">
                {isEn ? 'Full Mark' : 'পূর্ণমান'}
              </th>
              {exams.map((ex) => (
                <th key={ex.id} colSpan={4} className="border border-gray-500 px-1 py-0.5 text-center">
                  {ex.name}
                </th>
              ))}
              <th colSpan={4} className="border border-gray-500 px-1 py-0.5 text-center">
                {isEn ? 'Grand Final' : 'সমন্বিত'}
              </th>
              <th rowSpan={2} className="border border-gray-500 px-1.5 py-1 text-center">
                {isEn ? 'Total Marks' : 'গড় মোট'}
              </th>
              <th rowSpan={2} className="border border-gray-500 px-1.5 py-1 text-center">
                {isEn ? 'Letter Grade' : 'গ্রেড'}
              </th>
              <th rowSpan={2} className="border border-gray-500 px-1.5 py-1 text-center">
                {isEn ? 'Grade Point' : 'পয়েন্ট'}
              </th>
            </tr>
            <tr style={{ backgroundColor: `${accent}0D` }}>
              {exams.map((ex) => (
                <FragmentCells key={ex.id} />
              ))}
              <FragmentCells />
            </tr>
          </thead>
          <tbody>
            {(student.subjects || []).map((sub) => (
              <tr key={sub.subjectId}>
                <td className="border border-gray-500 px-2 py-1 font-medium">
                  {sub.subjectName}{sub.optional ? ' (Opt)' : ''}
                </td>
                <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(sub.fullMarks)}</td>
                {sub.perExam.map((part) => (
                  <ExamComponentCells key={part.examId} part={part} fmtNum={fmtNum} />
                ))}
                <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(sub.combinedMcq)}</td>
                <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(sub.combinedCq)}</td>
                <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(sub.combinedCa)}</td>
                <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(sub.combinedPrc)}</td>
                <td className="border border-gray-500 px-1.5 py-1 text-center font-bold tabular-nums">
                  {fmtNum(sub.combinedTotalMarks)}
                </td>
                <td className="border border-gray-500 px-1.5 py-1 text-center font-semibold">{sub.grade}</td>
                <td className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">{fmtNum(sub.gradePoint, 2, 2)}</td>
              </tr>
            ))}
          </tbody>
        </table>

        {/* নিচের সামারি (Exam-wise + Grand Final + Attendance + Comments) */}
        <section className="mt-3 grid grid-cols-12 gap-3 text-[10px]">
          <div className="col-span-7">
            <table className="w-full border-collapse text-center">
              <thead>
                <tr className="bg-gray-100 font-semibold">
                  <th className="border border-gray-500 px-2 py-1 text-left">Exam Name</th>
                  <th className="border border-gray-500 px-1.5 py-1">Total Marks</th>
                  <th className="border border-gray-500 px-1.5 py-1">Letter Grade</th>
                  <th className="border border-gray-500 px-1.5 py-1">Grade Point</th>
                  <th className="border border-gray-500 px-1.5 py-1">Result Status</th>
                  <th className="border border-gray-500 px-1.5 py-1">Position</th>
                  <th className="border border-gray-500 px-1.5 py-1">Failed Subject(s)</th>
                </tr>
              </thead>
              <tbody>
                {(student.examSummaries || []).map((es) => (
                  <tr key={es.examId}>
                    <td className="border border-gray-500 px-2 py-1 text-left font-medium">{es.examName}</td>
                    <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(es.totalMarks)}</td>
                    <td className="border border-gray-500 px-1.5 py-1 font-semibold">{es.grade}</td>
                    <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(es.gpa, 2, 2)}</td>
                    <td className="border border-gray-500 px-1.5 py-1">{es.passed ? 'Passed' : 'Failed'}</td>
                    <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{es.position ?? '—'}</td>
                    <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(es.failedSubjects)}</td>
                  </tr>
                ))}
                <tr style={{ backgroundColor: `${accent}14` }} className="font-bold">
                  <td className="border border-gray-500 px-2 py-1 text-left">Grand Final</td>
                  <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(student.grandTotalMarks)}</td>
                  <td className="border border-gray-500 px-1.5 py-1">{student.grandGrade}</td>
                  <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(student.grandGpa, 2, 2)}</td>
                  <td className="border border-gray-500 px-1.5 py-1">{student.grandPassed ? 'Passed' : 'Failed'}</td>
                  <td className="border border-gray-500 px-1.5 py-1 tabular-nums">
                    {student.grandPassed ? fmtNum(student.grandPositionInClass) : '—'}
                  </td>
                  <td className="border border-gray-500 px-1.5 py-1 tabular-nums">{fmtNum(student.grandFailedSubjects)}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <div className="col-span-5 space-y-2">
            {cfg.showAttendance && (
              <table className="w-full border-collapse text-center">
                <thead>
                  <tr className="bg-gray-100 font-semibold">
                    <th className="border border-gray-500 px-2 py-1">Working Days</th>
                    <th className="border border-gray-500 px-2 py-1">Present Days</th>
                    <th className="border border-gray-500 px-2 py-1">Absent Days</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td className="border border-gray-500 px-2 py-1 tabular-nums">
                      {student.workingDays > 0 ? fmtNum(student.workingDays) : ''}
                    </td>
                    <td className="border border-gray-500 px-2 py-1 tabular-nums">
                      {student.workingDays > 0 ? fmtNum(student.presentDays) : ''}
                    </td>
                    <td className="border border-gray-500 px-2 py-1 tabular-nums">
                      {student.workingDays > 0 ? fmtNum(student.absentDays) : ''}
                    </td>
                  </tr>
                </tbody>
              </table>
            )}
            {cfg.showComments && (
              <div className="h-14 rounded border border-gray-500 p-2">
                <span className="font-semibold underline">Comments:</span>
              </div>
            )}
          </div>
        </section>

        {/* স্বাক্ষর */}
        <footer className="mt-8 grid grid-cols-3 items-end gap-6 text-center text-[11px]">
          <div className="border-t border-dotted border-gray-700 pt-1">{cfg.leftSignatureLabel}</div>
          <div className="border-t border-dotted border-gray-700 pt-1">{cfg.centerSignatureLabel}</div>
          <div className="flex flex-col items-center">
            {cfg.showDigitalSignature && assets.signature && (
              <img src={assets.signature} alt="স্বাক্ষর" className="mb-1 h-8 object-contain" />
            )}
            <div className="w-full border-t border-dotted border-gray-700 pt-1">{cfg.rightSignatureLabel}</div>
          </div>
        </footer>
      </div>
    </article>
  )
}

function FragmentCells() {
  return (
    <>
      <th className="border border-gray-500 px-1 py-0.5 text-center">MCQ</th>
      <th className="border border-gray-500 px-1 py-0.5 text-center">CQ</th>
      <th className="border border-gray-500 px-1 py-0.5 text-center">CA</th>
      <th className="border border-gray-500 px-1 py-0.5 text-center">PRC</th>
    </>
  )
}

function ExamComponentCells({ part, fmtNum }) {
  if (!part.counted) {
    return (
      <>
        <td className="border border-gray-500 px-1 py-1 text-center">—</td>
        <td className="border border-gray-500 px-1 py-1 text-center">—</td>
        <td className="border border-gray-500 px-1 py-1 text-center">—</td>
        <td className="border border-gray-500 px-1 py-1 text-center">—</td>
      </>
    )
  }
  const hasBreakdown =
    Number(part.mcq) > 0 || Number(part.cq) > 0 || Number(part.ca) > 0 || Number(part.prc) > 0
  if (!hasBreakdown) {
    // একক নম্বরের পরীক্ষা হলে CQ/Written কলামে মোট নম্বর দেখানো হয়
    return (
      <>
        <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">0</td>
        <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(part.totalMarks)}</td>
        <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">0</td>
        <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">0</td>
      </>
    )
  }
  return (
    <>
      <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(part.mcq)}</td>
      <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(part.cq)}</td>
      <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(part.ca)}</td>
      <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">{fmtNum(part.prc)}</td>
    </>
  )
}
