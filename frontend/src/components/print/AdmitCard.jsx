import { bnNumber, formatDate, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'double',
  accentColor: '#111414',
  titleText: 'প্রবেশপত্র',
  showLogo: true,
  showWatermark: false,
  showStudentPhoto: true,
  showFatherMother: true,
  showSubjects: true,
  showInstructions: true,
  showDigitalSignature: true,
  leftSignatureLabel: 'হিসাব শাখা (বকেয়া পরিশোধিত)',
  centerSignatureLabel: 'শ্রেণি শিক্ষকের স্বাক্ষর',
  rightSignatureLabel: 'প্রধান শিক্ষকের স্বাক্ষর ও সিল',
  instructionsText:
    '১. পরীক্ষা শুরুর অন্তত ৩০ মিনিট পূর্বে নির্ধারিত কক্ষে আসন গ্রহণ করতে হবে।\n২. মূল প্রবেশপত্র ও কলম-পেন্সিল ব্যতীত কোনো কাগজ, নোট বা বই পরীক্ষার কক্ষে আনা যাবে না।\n৩. পরীক্ষার কক্ষে মোবাইল ফোন, স্মার্টওয়াচ বা যেকোনো ইলেকট্রনিক ডিভাইস সম্পূর্ণ নিষিদ্ধ।\n৪. উত্তরপত্রের নির্ধারিত স্থানে রোল নম্বর, স্টুডেন্ট আইডি ও বিষয় কোড স্পষ্টভাবে লিখতে হবে।',
}

export default function AdmitCard({ institution, exam, student, subjects = [], template, assets = {} }) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#111414'
  const fmtNum = (val) => (isEn ? plain(val) : bnNumber(val))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''
  const instructionLines = String(cfg.instructionsText || '')
    .split('\n')
    .map((l) => l.trim())
    .filter(Boolean)

  return (
    <div
      style={{ border: `2px solid ${accent}`, padding: '4px' }}
      className="admit-card relative mb-6 bg-white text-[#111414] print:mb-4 print:break-inside-avoid"
    >
      <div
        style={{ border: `1px solid ${accent}` }}
        className="relative overflow-hidden p-4 sm:p-5"
      >
        {cfg.showWatermark && (assets.watermark || assets.logo) && (
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.06]">
            <img src={assets.watermark || assets.logo} alt="" className="max-h-[55mm] max-w-[55mm] object-contain" />
          </div>
        )}

        <div className="relative z-10 space-y-4">
          {/* ১. হেডার: লোগো + প্রতিষ্ঠান + ডানে ডাবল-বর্ডার প্রবেশপত্র বক্স */}
          <div
            style={{ borderBottom: `1px solid ${accent}` }}
            className="flex flex-col sm:flex-row items-center justify-between gap-3 pb-3"
          >
            <div className="flex items-center gap-3">
              {cfg.showLogo && assets.logo && (
                <img src={assets.logo} alt="লোগো" className="h-14 w-14 shrink-0 object-contain" />
              )}
              <div>
                <h1 className="text-xl font-bold leading-snug text-[#111414]">{schoolName}</h1>
                <p className="text-xs text-[#374151]">
                  {schoolAddress}
                  {institution?.estdYear ? ` | স্থাপিত: ${institution.estdYear}` : ''}
                  {institution?.eiin ? (
                    <span>
                      {' '}| <span className="num font-semibold text-[#111414]">EIIN: {institution.eiin}</span>
                    </span>
                  ) : null}
                </p>
                <p className="mt-0.5 text-xs font-semibold text-[#111414]">
                  {exam.name} · {exam.sessionName}
                </p>
              </div>
            </div>

            <div
              style={{ border: `2px solid ${accent}` }}
              className="bg-[#F5F7F7] px-5 py-1.5 text-sm font-bold text-[#111414] shrink-0"
            >
              {cfg.titleText || (isEn ? 'ADMIT CARD' : 'প্রবেশপত্র')}
            </div>
          </div>

          {/* ২. শিক্ষার্থীর তথ্য টেবিল (বামে) + পাসপোর্ট ছবি ও পরীক্ষার্থীর স্বাক্ষর (ডানে) */}
          <div className="grid grid-cols-1 sm:grid-cols-12 gap-4 items-start">
            <div className="sm:col-span-9">
              <table className="w-full border-collapse text-xs">
                <tbody>
                  <tr>
                    <td className="w-[24%] border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? "Examinee's Name" : 'শিক্ষার্থীর নাম'}
                    </td>
                    <td className="w-[36%] border border-[#4B5563] px-2 py-1.5 font-bold">
                      {student.fullName}
                    </td>
                    <td className="w-[18%] border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Roll No' : 'রোল নম্বর'}
                    </td>
                    <td className="w-[22%] border border-[#4B5563] px-2 py-1.5 num font-bold text-sm">
                      {student.rollNumber != null ? fmtNum(student.rollNumber) : '—'}
                    </td>
                  </tr>
                  {cfg.showFatherMother && (
                    <tr>
                      <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                        {isEn ? "Father's Name" : 'পিতার নাম'}
                      </td>
                      <td className="border border-[#4B5563] px-2 py-1.5">{student.fatherName || '—'}</td>
                      <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                        {isEn ? 'Student ID' : 'স্টুডেন্ট আইডি'}
                      </td>
                      <td className="border border-[#4B5563] px-2 py-1.5 num font-medium">
                        {fmtDigits(student.studentCode)}
                      </td>
                    </tr>
                  )}
                  <tr>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? "Mother's Name" : 'মাতার নাম'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5">{student.motherName || '—'}</td>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Class & Section' : 'শ্রেণি ও শাখা'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5 font-semibold">
                      {student.className || exam.className} ({student.sectionName || '—'})
                    </td>
                  </tr>
                  <tr>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Group / Shift' : 'বিভাগ / শিফট'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5">
                      {student.groupName || 'সাধারণ'} · {student.shift || institution?.defaultShift || '—'}
                    </td>
                    <td className="border border-[#4B5563] bg-[#F5F7F7] px-2 py-1.5 font-semibold">
                      {isEn ? 'Session' : 'শিক্ষাবর্ষ'}
                    </td>
                    <td className="border border-[#4B5563] px-2 py-1.5 num">{exam.sessionName}</td>
                  </tr>
                </tbody>
              </table>
            </div>

            {cfg.showStudentPhoto && (
              <div className="sm:col-span-3 flex flex-col items-center">
                <PrintStudentPhoto
                  studentId={student.studentId}
                  hasPhoto={student.hasPhoto}
                  name={student.fullName}
                  className="h-[36mm] w-[28mm] border border-dashed border-[#374151] bg-[#FAFAFA] object-cover"
                  placeholderText="সত্যায়িত ছবি"
                />
                <div className="mt-5 w-[28mm] border-t border-[#111414] pt-1 text-center text-[10px] font-medium">
                  {isEn ? 'Candidate Signature' : 'পরীক্ষার্থীর স্বাক্ষর'}
                </div>
              </div>
            )}
          </div>

          {/* ৩. বিষয় তালিকা টেবিল */}
          {cfg.showSubjects && subjects.length > 0 && (() => {
            const hasSchedule = subjects.some((s) => s.examDate || s.examTime)
            return (
              <div>
                <p className="mb-1 text-xs font-bold text-[#111414]">
                  {isEn ? 'Exam Subjects' : 'পরীক্ষার বিষয় তালিকা'}
                </p>
                <table className="w-full border-collapse text-[11px]">
                  <thead>
                    <tr className="bg-[#F5F7F7]">
                      <th className="border border-[#4B5563] px-2 py-1 text-center w-12">ক্রমিক</th>
                      <th className="border border-[#4B5563] px-2 py-1 text-center w-20">বিষয় কোড</th>
                      <th className="border border-[#4B5563] px-2 py-1 text-left">বিষয়ের নাম</th>
                      {hasSchedule && (
                        <th className="border border-[#4B5563] px-2 py-1 text-center w-32">তারিখ ও সময়</th>
                      )}
                      <th className="border border-[#4B5563] px-2 py-1 text-center w-20">পূর্ণমান</th>
                      <th className="border border-[#4B5563] px-2 py-1 text-center w-36">কক্ষ পরিদর্শকের স্বাক্ষর</th>
                    </tr>
                  </thead>
                  <tbody>
                    {subjects.map((sub, idx) => (
                      <tr key={sub.id || idx}>
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">{idx + 1}</td>
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">{sub.subjectCode || '—'}</td>
                        <td className="border border-[#4B5563] px-2 py-1 font-medium">
                          {sub.subjectName}
                          {sub.optional ? ' (ঐচ্ছিক)' : ''}
                        </td>
                        {hasSchedule && (
                          <td className="border border-[#4B5563] px-2 py-1 text-center num text-[10px]">
                            {sub.examDate ? formatDate(sub.examDate) : ''}
                            {sub.examTime ? (sub.examDate ? ` · ${sub.examTime}` : sub.examTime) : ''}
                            {!sub.examDate && !sub.examTime ? '—' : ''}
                          </td>
                        )}
                        <td className="border border-[#4B5563] px-2 py-1 text-center num">{fmtNum(sub.fullMarks)}</td>
                        <td className="border border-[#4B5563] px-2 py-1"></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )
          })()}

          {/* ৪. জরুরি নির্দেশাবলী */}
          {cfg.showInstructions && instructionLines.length > 0 && (
            <div className="border border-[#4B5563] bg-[#FAFAFA] p-2.5 text-[11px] leading-relaxed text-[#1F2937] print:bg-white">
              <p className="font-bold text-[#111414] mb-1">
                {isEn ? 'Important Instructions:' : 'পরীক্ষার্থীদের জন্য জরুরি নির্দেশাবলী:'}
              </p>
              <div className="space-y-0.5">
                {instructionLines.map((line, i) => (
                  <p key={i}>{line}</p>
                ))}
              </div>
            </div>
          )}

          {/* ৫. ৩টি স্বাক্ষর সারি */}
          <div className="grid grid-cols-3 gap-6 pt-8 text-center text-[11px] font-semibold text-[#111414]">
            <div>
              <div className="border-t border-[#111414] pt-1">
                {cfg.leftSignatureLabel || 'শ্রেণি শিক্ষকের স্বাক্ষর'}
              </div>
            </div>
            <div className="flex flex-col items-center">
              {assets.seal && (
                <img src={assets.seal} alt="সিল" className="-mt-7 mb-1 h-8 w-8 object-contain opacity-80" />
              )}
              <div className="w-full border-t border-[#111414] pt-1">
                {cfg.centerSignatureLabel || 'হিসাব / পরীক্ষা নিয়ন্ত্রক'}
              </div>
            </div>
            <div className="flex flex-col items-center">
              {cfg.showDigitalSignature && assets.signature && (
                <img src={assets.signature} alt="স্বাক্ষর" className="-mt-7 mb-1 h-7 max-w-[90px] object-contain" />
              )}
              <div className="w-full border-t border-[#111414] pt-1">
                {cfg.rightSignatureLabel ||
                  (isEn ? institution?.headTitleEn : institution?.headTitleBn) ||
                  'প্রধান শিক্ষকের স্বাক্ষর ও সিল'}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
