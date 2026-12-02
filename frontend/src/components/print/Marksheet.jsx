import { bnNumber, examTypeLabel, formatInstantDate, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { getBorderWrapperStyle, parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'classic',
  accentColor: '#212121',
  titleText: 'একাডেমিক ট্রান্সক্রিপ্ট / Marks Sheet',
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
  rightSignatureLabel: 'প্রধান শিক্ষক / অধ্যক্ষের স্বাক্ষর',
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
  const accent = cfg.accentColor || '#212121'
  const fmtNum = (val, minDec, maxDec) => (isEn ? plain(val, minDec, maxDec) : bnNumber(val, minDec, maxDec))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''
  const borderStyle = getBorderWrapperStyle(cfg.borderStyle, accent)

  const subjects = row.subjects || []
  const failedCount = row.failedSubjects ?? subjects.filter((s) => !s.passed).length

  return (
    <article
      style={borderStyle}
      className="marksheet relative mx-auto mb-6 w-[190mm] max-w-full overflow-hidden bg-white p-6 text-gray-900 shadow print:mb-0 print:w-full print:break-after-page print:shadow-none print:last:break-after-auto"
    >
      {/* জলছাপ / Watermark */}
      {cfg.showWatermark && (assets.watermark || assets.logo) && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.07]">
          <img src={assets.watermark || assets.logo} alt="" className="max-h-[95mm] max-w-[95mm] object-contain" />
        </div>
      )}

      <div className="relative z-10">
        {/* উপরের অংশ: লোগো + প্রতিষ্ঠানের নাম + ডান পাশে গ্রেড স্কেল টেবিল */}
        <header className="flex items-start justify-between gap-3 border-b border-gray-300 pb-3">
          <div className="flex items-start gap-3">
            {cfg.showLogo && assets.logo && (
              <img src={assets.logo} alt="লোগো" className="h-16 w-16 shrink-0 object-contain" />
            )}
            <div>
              <h2 className="text-xl font-bold leading-snug text-gray-900">{schoolName}</h2>
              {schoolAddress && <p className="text-xs text-gray-700">{schoolAddress}</p>}
              {(institution?.phone || institution?.eiin) && (
                <p className="text-[11px] text-gray-600">
                  {institution.phone ? `${isEn ? 'Phone' : 'ফোন'}: ${institution.phone}` : ''}
                  {institution.phone && institution.eiin ? ' · ' : ''}
                  {institution.eiin ? `EIIN: ${institution.eiin}` : ''}
                </p>
              )}
              <div className="mt-2 inline-block">
                <span
                  style={{ backgroundColor: accent }}
                  className="inline-block rounded-md px-4 py-1 text-xs font-bold text-white"
                >
                  {cfg.titleText || 'Marks Sheet'}
                </span>
              </div>
            </div>
          </div>

          {cfg.showGradeScaleTop && gradeScale.length > 0 && (
            <table className="shrink-0 border-collapse text-[10px]">
              <thead>
                <tr className="bg-gray-100">
                  <th className="border border-gray-500 px-1.5 py-0.5">{isEn ? 'Range' : 'নম্বর'}</th>
                  <th className="border border-gray-500 px-1.5 py-0.5">{isEn ? 'Grade' : 'গ্রেড'}</th>
                  <th className="border border-gray-500 px-1.5 py-0.5">GPA</th>
                </tr>
              </thead>
              <tbody>
                {gradeScale.map((band) => (
                  <tr key={band.grade}>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center tabular-nums">
                      {fmtNum(band.fromPercent)}–
                      {band.toInclusive ? fmtNum(band.toPercent) : fmtNum(Number(band.toPercent) - 0.01)}
                    </td>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center font-semibold">{band.grade}</td>
                    <td className="border border-gray-500 px-1.5 py-0.5 text-center tabular-nums">
                      {fmtNum(band.gradePoint, 2, 2)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </header>

        {/* শিক্ষার্থীর পরিচিতি ও ছবি */}
        <section className="mt-3 flex items-start gap-4 text-xs">
          {cfg.showStudentPhoto && (
            <PrintStudentPhoto
              studentId={row.studentId}
              hasPhoto={row.hasPhoto}
              name={row.studentName}
              className="h-24 w-20 shrink-0"
              placeholderText={isEn ? 'Photo' : 'ছবি'}
            />
          )}

          <div className="grid flex-1 grid-cols-2 gap-x-6 gap-y-1">
            <p>
              <span className="text-gray-600">{isEn ? "Student's Name" : 'শিক্ষার্থীর নাম'}: </span>
              <span className="font-bold">{row.studentName}</span>
            </p>
            <p>
              <span className="text-gray-600">{isEn ? 'Exam' : 'পরীক্ষা'}: </span>
              <span className="font-semibold">
                {exam.name} ({isEn ? exam.type : examTypeLabel(exam.type)}) · {fmtDigits(exam.sessionName)}
              </span>
            </p>

            {cfg.showFatherMother && (
              <>
                <p>
                  <span className="text-gray-600">{isEn ? "Father's Name" : 'পিতার নাম'}: </span>
                  <span className="font-medium">{row.fatherName || '—'}</span>
                </p>
                <p>
                  <span className="text-gray-600">{isEn ? 'Section' : 'শাখা'}: </span>
                  <span className="font-semibold">{row.sectionName}</span>
                  {row.groupName ? ` (${row.groupName})` : ''}
                </p>
                <p>
                  <span className="text-gray-600">{isEn ? "Mother's Name" : 'মাতার নাম'}: </span>
                  <span className="font-medium">{row.motherName || '—'}</span>
                </p>
                <p>
                  <span className="text-gray-600">{isEn ? 'Medium / Shift' : 'মাধ্যম / শিফট'}: </span>
                  <span className="font-medium">
                    {row.medium || institution?.defaultMedium || '—'} / {row.shift || institution?.defaultShift || '—'}
                  </span>
                </p>
              </>
            )}

            <p>
              <span className="text-gray-600">{isEn ? 'Class & Roll' : 'শ্রেণি ও রোল'}: </span>
              <span className="font-semibold">
                {exam.className} · {isEn ? 'Roll' : 'রোল'}: {fmtNum(row.rollNumber)}
              </span>
            </p>
            <p>
              <span className="text-gray-600">{isEn ? "Student's ID" : 'শিক্ষার্থী আইডি'}: </span>
              <span className="font-mono font-semibold tabular-nums">{fmtDigits(row.studentCode)}</span>
            </p>
          </div>
        </section>

        {/* বিষয়ভিত্তিক নম্বর তালিকা */}
        <table className="mt-3 w-full border-collapse text-xs">
          <thead>
            <tr style={{ backgroundColor: `${accent}14` }}>
              <th className="border border-gray-500 px-2.5 py-1.5 text-left font-semibold">
                {isEn ? 'Name of Subjects' : 'বিষয়ের নাম'}
              </th>
              <th className="border border-gray-500 px-2 py-1.5 text-center font-semibold">
                {isEn ? 'Full Marks' : 'পূর্ণমান'}
              </th>
              {cfg.showHighestMarks && (
                <th className="border border-gray-500 px-2 py-1.5 text-center font-semibold">
                  {isEn ? 'Highest Marks' : 'সর্বোচ্চ নম্বর'}
                </th>
              )}
              <th className="border border-gray-500 px-2 py-1.5 text-center font-semibold">
                {isEn ? 'Total Marks' : 'প্রাপ্ত নম্বর'}
              </th>
              <th className="border border-gray-500 px-2 py-1.5 text-center font-semibold">
                {isEn ? 'Letter Grade' : 'লেটার গ্রেড'}
              </th>
              <th className="border border-gray-500 px-2 py-1.5 text-center font-semibold">
                {isEn ? 'Grade Point' : 'গ্রেড পয়েন্ট'}
              </th>
            </tr>
          </thead>
          <tbody>
            {subjects.map((s) => {
              const highest = highestMarksBySubject[s.examSubjectId] ?? highestMarksBySubject[String(s.examSubjectId)]
              return (
                <tr key={s.examSubjectId}>
                  <td className="border border-gray-500 px-2.5 py-1">
                    {s.subjectName}
                    {s.optional ? (isEn ? ' (Optional)' : ' (ঐচ্ছিক)') : ''}
                  </td>
                  <td className="border border-gray-500 px-2 py-1 text-center tabular-nums">
                    {fmtNum(s.fullMarks)}
                  </td>
                  {cfg.showHighestMarks && (
                    <td className="border border-gray-500 px-2 py-1 text-center tabular-nums">
                      {highest != null ? fmtNum(highest) : '—'}
                    </td>
                  )}
                  <td className="border border-gray-500 px-2 py-1 text-center font-medium tabular-nums">
                    {s.absent ? (isEn ? 'Absent' : 'অনুপস্থিত') : fmtNum(s.marks)}
                  </td>
                  <td className="border border-gray-500 px-2 py-1 text-center font-semibold">{s.grade}</td>
                  <td className="border border-gray-500 px-2 py-1 text-center tabular-nums">
                    {fmtNum(s.gradePoint, 2, 2)}
                  </td>
                </tr>
              )
            })}
            <tr style={{ backgroundColor: `${accent}14` }} className="font-bold">
              <td className="border border-gray-500 px-2.5 py-1.5">
                {isEn ? 'Obtained Marks & GPA' : 'মোট প্রাপ্ত নম্বর ও জিপিএ'}
              </td>
              <td className="border border-gray-500 px-2 py-1.5 text-center tabular-nums">
                {fmtNum(row.totalFullMarks)}
              </td>
              {cfg.showHighestMarks && <td className="border border-gray-500 px-2 py-1.5" />}
              <td className="border border-gray-500 px-2 py-1.5 text-center tabular-nums">
                {fmtNum(row.totalMarks)}
              </td>
              <td className="border border-gray-500 px-2 py-1.5 text-center">{row.grade}</td>
              <td className="border border-gray-500 px-2 py-1.5 text-center tabular-nums">
                {fmtNum(row.gpa, 2, 2)}
              </td>
            </tr>
          </tbody>
        </table>

        {/* নিচের সামারি বক্স + মন্তব্য */}
        <section className="mt-3 grid grid-cols-12 gap-3 text-xs">
          <div className={cfg.showComments ? 'col-span-5' : 'col-span-12'}>
            <table className="w-full border-collapse">
              <tbody>
                <tr>
                  <td className="border border-gray-500 px-2 py-1 text-gray-700">
                    {isEn ? 'Result Status' : 'ফলাফল'}
                  </td>
                  <td className="border border-gray-500 px-2 py-1 font-bold">
                    {row.passed ? (isEn ? 'Passed' : 'উত্তীর্ণ') : isEn ? 'Failed' : 'অনুত্তীর্ণ'}
                  </td>
                </tr>
                <tr>
                  <td className="border border-gray-500 px-2 py-1 text-gray-700">
                    {isEn ? 'Position (Class / Section)' : 'মেধাক্রম (শ্রেণি / শাখা)'}
                  </td>
                  <td className="border border-gray-500 px-2 py-1 font-bold tabular-nums">
                    {row.passed
                      ? `${fmtNum(row.positionInClass)} / ${fmtNum(row.positionInSection)}`
                      : '—'}
                  </td>
                </tr>
                <tr>
                  <td className="border border-gray-500 px-2 py-1 text-gray-700">GPA</td>
                  <td className="border border-gray-500 px-2 py-1 font-bold tabular-nums">
                    {fmtNum(row.gpa, 2, 2)}
                  </td>
                </tr>
                <tr>
                  <td className="border border-gray-500 px-2 py-1 text-gray-700">
                    {isEn ? 'Failed Subject(s)' : 'অকৃতকার্য বিষয়'}
                  </td>
                  <td className="border border-gray-500 px-2 py-1 tabular-nums">{fmtNum(failedCount)}</td>
                </tr>
                {cfg.showAttendance && (
                  <>
                    <tr>
                      <td className="border border-gray-500 px-2 py-1 text-gray-700">
                        {isEn ? 'Working Days' : 'মোট কার্যদিবস'}
                      </td>
                      <td className="border border-gray-500 px-2 py-1 tabular-nums">
                        {row.workingDays > 0 ? fmtNum(row.workingDays) : ''}
                      </td>
                    </tr>
                    <tr>
                      <td className="border border-gray-500 px-2 py-1 text-gray-700">
                        {isEn ? 'Present Days' : 'উপস্থিত দিন'}
                      </td>
                      <td className="border border-gray-500 px-2 py-1 tabular-nums">
                        {row.workingDays > 0 ? fmtNum(row.presentDays ?? 0) : ''}
                      </td>
                    </tr>
                    <tr>
                      <td className="border border-gray-500 px-2 py-1 text-gray-700">
                        {isEn ? 'Absent Days' : 'অনুপস্থিত দিন'}
                      </td>
                      <td className="border border-gray-500 px-2 py-1 tabular-nums">
                        {row.workingDays > 0 ? fmtNum(row.absentDays ?? 0) : ''}
                      </td>
                    </tr>
                  </>
                )}
              </tbody>
            </table>
          </div>

          {cfg.showComments && (
            <div className="col-span-7 flex flex-col justify-between rounded border border-gray-500 p-2.5">
              <div>
                <p className="font-semibold underline">{isEn ? 'Comments:' : 'শ্রেণি শিক্ষকের মন্তব্য:'}</p>
                <p className="mt-2 text-xs text-gray-500">
                  {row.passed
                    ? isEn
                      ? 'Keep up the good effort.'
                      : 'ভালো ফলাফলের ধারা অব্যাহত রাখুন।'
                    : isEn
                      ? 'Needs extra attention in failed subject(s).'
                      : 'অকৃতকার্য বিষয়ে অতিরিক্ত মনোযোগ প্রয়োজন।'}
                </p>
              </div>
              {!cfg.showGradeScaleTop && gradeScale.length > 0 && (
                <div className="mt-2 text-[10px] text-gray-600">
                  {gradeScale.map((g) => `${g.grade}: ${fmtNum(g.fromPercent)}+`).join(' · ')}
                </div>
              )}
            </div>
          )}
        </section>

        {/* স্বাক্ষর অংশ */}
        <footer className="mt-10 grid grid-cols-3 items-end gap-6 text-center text-xs">
          <div>
            <div className="border-t border-dotted border-gray-700 pt-1.5">
              {cfg.leftSignatureLabel || (isEn ? "Guardian's Signature" : 'অভিভাবকের স্বাক্ষর')}
            </div>
          </div>
          <div>
            <div className="border-t border-dotted border-gray-700 pt-1.5">
              {cfg.centerSignatureLabel || (isEn ? "Class Teacher's Signature" : 'শ্রেণি শিক্ষকের স্বাক্ষর')}
            </div>
          </div>
          <div className="flex flex-col items-center">
            {cfg.showDigitalSignature && assets.signature && (
              <img src={assets.signature} alt="স্বাক্ষর" className="mb-1 h-10 max-w-[120px] object-contain" />
            )}
            <div className="w-full border-t border-dotted border-gray-700 pt-1.5">
              {cfg.rightSignatureLabel ||
                (isEn ? institution?.headTitleEn : institution?.headTitleBn) ||
                'অধ্যক্ষ / প্রধান শিক্ষকের স্বাক্ষর'}
            </div>
          </div>
        </footer>

        <div className="mt-4 flex items-center justify-between text-[10px] text-gray-500">
          <span>{cfg.footerNote || ''}</span>
          <span>
            {isEn ? 'Published Date' : 'ফল প্রকাশের তারিখ'}: {formatInstantDate(exam.publishedAt)}
          </span>
        </div>
      </div>
    </article>
  )
}
