import { bnNumber, examTypeLabel, formatInstantDate, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'double',
  accentColor: '#111414',
  titleText: 'একাডেমিক নম্বরপত্র',
  showLogo: true,
  showWatermark: true,
  showStudentPhoto: true,
  showFatherMother: true,
  showGradeScaleTop: true,
  showHighestMarks: true,
  showAttendance: true,
  showComments: true,
  showDigitalSignature: true,
  leftSignatureLabel: 'অভিভাবকের স্বাক্ষর',
  centerSignatureLabel: 'শ্রেণি শিক্ষকের স্বাক্ষর',
  rightSignatureLabel: 'প্রধান শিক্ষকের স্বাক্ষর ও সিল',
  footerNote: '',
}

export default function Marksheet({
  institution,
  exam,
  row,
  gradeScale = [],
  highestMarksBySubject = {},
  template,
  assets = {},
}) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#111414'
  const fmtNum = (val, minDec, maxDec) => (isEn ? plain(val, minDec, maxDec) : bnNumber(val, minDec, maxDec))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''

  const subjects = row.subjects || []
  const compulsorySubjects = subjects.filter((s) => !s.optional)
  const optionalSubjects = subjects.filter((s) => s.optional)
  const hasComponents = subjects.some(
    (s) => s.hasComponents || s.mcqMarks != null || s.cqMarks != null || s.caMarks != null || s.practicalMarks != null,
  )
  const failedCount = row.failedSubjects ?? subjects.filter((s) => !s.passed).length
  const percentage =
    row.totalFullMarks && Number(row.totalFullMarks) > 0
      ? ((Number(row.totalMarks) * 100) / Number(row.totalFullMarks)).toFixed(2)
      : '0.00'

  const attPct =
    row.workingDays > 0 ? ((Number(row.presentDays) * 100) / Number(row.workingDays)).toFixed(1) : null

  return (
    <article
      style={{ border: `2px solid ${accent}`, padding: '4px' }}
      className="marksheet relative mx-auto mb-6 w-[195mm] max-w-full bg-white text-[#111414] shadow print:mb-0 print:w-full print:break-after-page print:shadow-none print:last:break-after-auto"
    >
      <div
        style={{ border: `1px solid ${accent}` }}
        className="relative overflow-hidden p-5 print:p-4"
      >
        {cfg.showWatermark && (assets.watermark || assets.logo) && (
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.06]">
            <img src={assets.watermark || assets.logo} alt="" className="max-h-[90mm] max-w-[90mm] object-contain" />
          </div>
        )}

        <div className="relative z-10 space-y-3">
          {/* ১. হেডার: লোগো + প্রতিষ্ঠান (বামে) + কম্প্যাক্ট গ্রেডিং স্কেল (ডানে) */}
          <div
            style={{ borderBottom: `1px solid ${accent}` }}
            className="grid grid-cols-1 md:grid-cols-12 gap-3 pb-3 items-start"
          >
            <div className="md:col-span-8 flex items-start gap-3">
              {cfg.showLogo && assets.logo && (
                <img src={assets.logo} alt="লোগো" className="h-14 w-14 shrink-0 object-contain" />
              )}
              <div className="flex-1">
                <h1 className="text-xl font-bold leading-snug text-[#111414]">{schoolName}</h1>
                <p className="text-xs text-[#374151] mt-0.5">
                  {schoolAddress}
                  {institution?.estdYear ? ` | স্থাপিত: ${institution.estdYear}` : ''}
                  {institution?.eiin ? (
                    <span>
                      {' '}| <span className="num font-semibold text-[#111414]">EIIN: {institution.eiin}</span>
                    </span>
                  ) : null}
                </p>
                <div className="mt-2 inline-block border border-[#111414] bg-[#F5F7F7] px-3.5 py-1 text-xs font-bold text-[#111414]">
                  {cfg.titleText || 'একাডেমিক নম্বরপত্র'} — {exam.name} ({exam.sessionName})
                </div>
              </div>
            </div>

            {cfg.showGradeScaleTop && gradeScale.length > 0 && (
              <div className="md:col-span-4">
                <table className="w-full border-collapse text-[10px] text-center">
                  <thead>
                    <tr className="bg-[#F5F7F7] font-semibold">
                      <th className="border border-[#6B7280] px-1 py-0.5">নম্বর (%)</th>
                      <th className="border border-[#6B7280] px-1 py-0.5">গ্রেড</th>
                      <th className="border border-[#6B7280] px-1 py-0.5">পয়েন্ট</th>
                    </tr>
                  </thead>
                  <tbody>
                    {gradeScale.map((g) => (
                      <tr key={g.id || g.gradeName}>
                        <td className="border border-[#6B7280] px-1 py-0.5 num">
                          {plain(g.minPercentage, 0, 0)}-{plain(g.maxPercentage, 0, 0)}
                        </td>
                        <td className="border border-[#6B7280] px-1 py-0.5 num font-semibold">{g.gradeName}</td>
                        <td className="border border-[#6B7280] px-1 py-0.5 num">{plain(g.gradePoint, 2, 2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* ২. শিক্ষার্থীর তথ্য টেবিল */}
          <div className="flex items-start gap-3">
            <table className="flex-1 border-collapse text-xs">
              <tbody>
                <tr>
                  <td className="w-[18%] border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                    {isEn ? "Student's Name" : 'শিক্ষার্থীর নাম'}
                  </td>
                  <td className="w-[34%] border border-[#4B5563] px-2 py-1.5 font-bold">{row.studentName}</td>
                  <td className="w-[18%] border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                    {isEn ? 'Class & Section' : 'শ্রেণি ও শাখা'}
                  </td>
                  <td className="w-[30%] border border-[#4B5563] px-2 py-1.5">
                    {exam.className} ({row.sectionName || '—'})
                  </td>
                </tr>
                {cfg.showFatherMother && (
                  <tr>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? "Father's Name" : 'পিতার নাম'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5">{row.fatherName || '—'}</td>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Group / Shift' : 'বিভাগ / শিফট'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5">
                      {row.groupName || 'সাধারণ'} · {row.shift || institution?.defaultShift || '—'}
                    </td>
                  </tr>
                )}
                {cfg.showFatherMother && (
                  <tr>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? "Mother's Name" : 'মাতার নাম'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5">{row.motherName || '—'}</td>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Roll No' : 'রোল নম্বর'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5 num font-bold">{fmtNum(row.rollNumber)}</td>
                  </tr>
                )}
                <tr>
                  <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                    {isEn ? 'Exam Type' : 'পরীক্ষার ধরন'}
                  </td>
                  <td className="border border-[#4B5563] px-2 py-1.5">{examTypeLabel(exam.type)}</td>
                  <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                    {isEn ? 'Student ID' : 'স্টুডেন্ট আইডি'}
                  </td>
                  <td className="border border-[#4B5563] px-2 py-1.5 num font-medium">
                    {fmtDigits(row.studentCode)}
                  </td>
                </tr>
              </tbody>
            </table>

            {cfg.showStudentPhoto && (
              <PrintStudentPhoto
                studentId={row.studentId}
                hasPhoto={row.hasPhoto}
                name={row.studentName}
                className="h-24 w-20 shrink-0 border border-[#4B5563] object-cover"
              />
            )}
          </div>

          {/* ৩. বিষয়ভিত্তিক নম্বর তালিকা */}
          <table className="w-full border-collapse text-xs">
            <thead>
              <tr className="bg-[#F5F7F7] font-semibold">
                <th className="border border-[#4B5563] px-2 py-1.5 text-center w-10">ক্রমিক</th>
                <th className="border border-[#4B5563] px-2 py-1.5 text-left">বিষয়ের নাম</th>
                <th className="border border-[#4B5563] px-2 py-1.5 text-center w-14">পূর্ণমান</th>
                {hasComponents && (
                  <>
                    <th className="border border-[#4B5563] px-1.5 py-1.5 text-center w-12">সৃ.</th>
                    <th className="border border-[#4B5563] px-1.5 py-1.5 text-center w-12">ব.</th>
                    <th className="border border-[#4B5563] px-1.5 py-1.5 text-center w-12">ব্যা.</th>
                  </>
                )}
                <th className="border border-[#4B5563] px-2 py-1.5 text-center w-16">প্রাপ্ত মোট</th>
                {cfg.showHighestMarks && (
                  <th className="border border-[#4B5563] px-2 py-1.5 text-center w-14">সর্বোচ্চ</th>
                )}
                <th className="border border-[#4B5563] px-2 py-1.5 text-center w-14">গ্রেড</th>
                <th className="border border-[#4B5563] px-2 py-1.5 text-center w-16">পয়েন্ট</th>
              </tr>
            </thead>
            <tbody>
              {compulsorySubjects.map((s, idx) => {
                const highest = highestMarksBySubject[s.examSubjectId] ?? highestMarksBySubject[String(s.examSubjectId)]
                return (
                  <tr key={s.examSubjectId}>
                    <td className="border border-[#4B5563] px-2 py-1 text-center num">{idx + 1}</td>
                    <td className="border border-[#4B5563] px-2 py-1 font-medium">{s.subjectName}</td>
                    <td className="border border-[#4B5563] px-2 py-1 text-center num">{fmtNum(s.fullMarks)}</td>
                    {hasComponents && (
                      <>
                        <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                          {s.cqMarks != null ? fmtNum(s.cqMarks) : '—'}
                        </td>
                        <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                          {s.mcqMarks != null ? fmtNum(s.mcqMarks) : '—'}
                        </td>
                        <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                          {s.practicalMarks != null ? fmtNum(s.practicalMarks) : '—'}
                        </td>
                      </>
                    )}
                    <td
                      className={`border border-[#4B5563] px-2 py-1 text-center num font-semibold ${
                        !s.passed ? 'text-[#B91C1C]' : ''
                      }`}
                    >
                      {s.absent ? 'অনু.' : fmtNum(s.marks)}
                    </td>
                    {cfg.showHighestMarks && (
                      <td className="border border-[#4B5563] px-2 py-1 text-center num">
                        {highest != null ? fmtNum(highest) : '—'}
                      </td>
                    )}
                    <td
                      className={`border border-[#4B5563] px-2 py-1 text-center num font-bold ${
                        !s.passed ? 'text-[#B91C1C]' : ''
                      }`}
                    >
                      {s.grade}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1 text-center num">
                      {fmtNum(s.gradePoint, 2, 2)}
                    </td>
                  </tr>
                )
              })}

              {optionalSubjects.length > 0 && (
                <>
                  <tr className="bg-[#F5F7F7]">
                    <td
                      colSpan={hasComponents ? 10 : 7}
                      className="border border-[#4B5563] px-2 py-1 font-bold text-[#111414]"
                    >
                      ঐচ্ছিক বিষয় (৪র্থ বিষয়)
                    </td>
                  </tr>
                  {optionalSubjects.map((s, idx) => {
                    const highest = highestMarksBySubject[s.examSubjectId] ?? highestMarksBySubject[String(s.examSubjectId)]
                    return (
                      <tr key={s.examSubjectId}>
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">
                          {compulsorySubjects.length + idx + 1}
                        </td>
                        <td className="border border-[#4B5563] px-2 py-1 font-medium">{s.subjectName}</td>
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">{fmtNum(s.fullMarks)}</td>
                        {hasComponents && (
                          <>
                            <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                              {s.cqMarks != null ? fmtNum(s.cqMarks) : '—'}
                            </td>
                            <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                              {s.mcqMarks != null ? fmtNum(s.mcqMarks) : '—'}
                            </td>
                            <td className="border border-[#4B5563] px-1.5 py-1 text-center num">
                              {s.practicalMarks != null ? fmtNum(s.practicalMarks) : '—'}
                            </td>
                          </>
                        )}
                        <td className="border border-[#4B5563] px-2 py-1 text-center num font-semibold">
                          {s.absent ? 'অনু.' : fmtNum(s.marks)}
                        </td>
                        {cfg.showHighestMarks && (
                          <td className="border border-[#4B5563] px-2 py-1 text-center num">
                            {highest != null ? fmtNum(highest) : '—'}
                          </td>
                        )}
                        <td className="border border-[#4B5563] px-2 py-1 text-center num font-bold">{s.grade}</td>
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">
                          {fmtNum(s.gradePoint, 2, 2)}
                        </td>
                      </tr>
                    )
                  })}
                </>
              )}
            </tbody>
          </table>

          {/* ৪. ফলাফল সারসংক্ষেপ */}
          <table className="w-full border-collapse text-xs">
            <tbody>
              <tr>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">মোট পূর্ণমান</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">
                  {fmtNum(row.totalFullMarks)}
                </td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">মোট প্রাপ্ত নম্বর</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">
                  {fmtNum(row.totalMarks)}
                </td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">শতকরা হার</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">{percentage}%</td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">ফলাফল</td>
                <td
                  className={`border border-[#4B5563] px-2 py-1.5 text-center font-bold ${
                    !row.passed ? 'text-[#B91C1C]' : ''
                  }`}
                >
                  {row.passed ? 'উত্তীর্ণ' : `অকৃতকার্য (${failedCount})`}
                </td>
              </tr>
              <tr>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">চূড়ান্ত জিপিএ</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">
                  {fmtNum(row.gpa, 2, 2)}
                </td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">চূড়ান্ত গ্রেড</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">{row.grade}</td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">শ্রেণি অবস্থান</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">
                  {row.positionInClass != null ? fmtNum(row.positionInClass) : '—'}
                </td>
                <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">শাখা অবস্থান</td>
                <td className="border border-[#4B5563] px-2 py-1.5 text-center num font-bold">
                  {row.positionInSection != null ? fmtNum(row.positionInSection) : '—'}
                </td>
              </tr>
            </tbody>
          </table>

          {/* ৫. উপস্থিতি ও মন্তব্য */}
          {(cfg.showAttendance || cfg.showComments) && (
            <div className="grid grid-cols-2 sm:grid-cols-4 border border-[#4B5563] text-xs divide-y sm:divide-y-0 sm:divide-x divide-[#4B5563]">
              <div className="p-2">
                <div className="text-[11px] text-[#374151]">মোট কর্মদিবস</div>
                <div className="font-semibold num mt-0.5">{fmtNum(row.workingDays ?? 0)} দিন</div>
              </div>
              <div className="p-2">
                <div className="text-[11px] text-[#374151]">উপস্থিতি</div>
                <div className="font-semibold num mt-0.5">
                  {fmtNum(row.presentDays ?? 0)} দিন {attPct ? `(${attPct}%)` : ''}
                </div>
              </div>
              <div className="p-2">
                <div className="text-[11px] text-[#374151]">আচরণ</div>
                <div className="font-semibold mt-0.5">সন্তোষজনক</div>
              </div>
              <div className="p-2">
                <div className="text-[11px] text-[#374151]">শ্রেণি শিক্ষকের মন্তব্য</div>
                <div className="font-semibold mt-0.5">
                  {!row.passed
                    ? 'আরও মনোযোগ প্রয়োজন'
                    : Number(row.gpa) >= 4.5
                      ? 'অসাধারণ ফলাফল'
                      : Number(row.gpa) >= 3.5
                        ? 'ভালো ফলাফল'
                        : 'সন্তোষজনক ফলাফল'}
                </div>
              </div>
            </div>
          )}

          {/* ৬. ৩টি স্বাক্ষর ও ফুটার */}
          <footer className="pt-8">
            <div className="grid grid-cols-3 gap-6 text-center text-xs pt-2">
              <div className="border-t border-[#111414] pt-1.5 font-semibold">
                {cfg.leftSignatureLabel || 'অভিভাবকের স্বাক্ষর'}
              </div>
              <div className="flex flex-col items-center">
                {assets.seal && (
                  <img src={assets.seal} alt="সিল" className="-mt-8 mb-1 h-8 w-8 object-contain opacity-80" />
                )}
                <div className="w-full border-t border-[#111414] pt-1.5 font-semibold">
                  {cfg.centerSignatureLabel || 'শ্রেণি শিক্ষকের স্বাক্ষর'}
                </div>
              </div>
              <div className="flex flex-col items-center">
                {cfg.showDigitalSignature && assets.signature && (
                  <img src={assets.signature} alt="স্বাক্ষর" className="-mt-8 mb-1 h-7 max-w-[95px] object-contain" />
                )}
                <div className="w-full border-t border-[#111414] pt-1.5 font-semibold">
                  {cfg.rightSignatureLabel ||
                    (isEn ? institution?.headTitleEn : institution?.headTitleBn) ||
                    'প্রধান শিক্ষকের স্বাক্ষর ও সিল'}
                </div>
              </div>
            </div>
            <div className="mt-3 pt-2 border-t border-[#D1D5DB] flex items-center justify-between text-[11px] text-[#374151]">
              <span>
                ফলাফল প্রকাশের তারিখ:{' '}
                <span className="num font-medium text-[#111414]">
                  {exam.publishedAt ? formatInstantDate(exam.publishedAt) : '—'}
                </span>
              </span>
              <span>{cfg.footerNote || schoolName}</span>
            </div>
          </footer>
        </div>
      </div>
    </article>
  )
}
