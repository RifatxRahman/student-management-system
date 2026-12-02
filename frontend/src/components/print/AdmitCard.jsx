import { bnNumber, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { getBorderWrapperStyle, parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'classic',
  accentColor: '#212121',
  titleText: 'প্রবেশপত্র / ADMIT CARD',
  showLogo: true,
  showWatermark: false,
  showStudentPhoto: true,
  showFatherMother: false,
  showSubjects: true,
  showInstructions: true,
  showDigitalSignature: true,
  leftSignatureLabel: 'শ্রেণি শিক্ষকের স্বাক্ষর',
  rightSignatureLabel: 'অধ্যক্ষ / প্রধান শিক্ষকের স্বাক্ষর',
  instructionsText:
    '১. পরীক্ষা শুরুর অন্তত ২০ মিনিট পূর্বে নিজ নিজ আসনে প্রবেশ করতে হবে। প্রবেশপত্র ছাড়া পরীক্ষা কক্ষে প্রবেশ নিষেধ।\n২. পরীক্ষা কক্ষে মোবাইল ফোন বা অননুমোদিত ইলেকট্রনিক ডিভাইস বহন সম্পূর্ণ নিষিদ্ধ।',
}

export default function AdmitCard({ institution, exam, student, subjects = [], template, assets = {} }) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#212121'
  const fmtNum = (val) => (isEn ? plain(val) : bnNumber(val))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'আদর্শ উচ্চ বিদ্যালয়'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''
  const borderStyle = getBorderWrapperStyle(cfg.borderStyle, accent)
  const instructionLines = String(cfg.instructionsText || '')
    .split('\n')
    .map((l) => l.trim())
    .filter(Boolean)

  return (
    <div
      style={borderStyle}
      className="admit-card relative mb-5 overflow-hidden bg-white p-4 text-gray-900 print:mb-4 print:break-inside-avoid"
    >
      {cfg.showWatermark && (assets.watermark || assets.logo) && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.06]">
          <img src={assets.watermark || assets.logo} alt="" className="max-h-[55mm] max-w-[55mm] object-contain" />
        </div>
      )}

      <div className="relative z-10">
        {/* ১. প্রাতিষ্ঠানিক হেডার */}
        <div className="flex items-center justify-between gap-3 border-b border-gray-300 pb-2">
          <div className="w-14 shrink-0">
            {cfg.showLogo && assets.logo && (
              <img src={assets.logo} alt="লোগো" className="h-12 w-12 object-contain" />
            )}
          </div>

          <div className="flex-1 text-center">
            <h2 className="text-lg font-bold text-gray-900">{schoolName}</h2>
            {schoolAddress && (
              <p className="text-[11px] text-gray-600">
                {schoolAddress} {institution?.phone ? `· ${institution.phone}` : ''}
              </p>
            )}
            <div className="mt-1.5 flex items-center justify-center">
              <span
                style={{ backgroundColor: accent }}
                className="rounded px-3.5 py-0.5 text-[11px] font-bold text-white"
              >
                {cfg.titleText || 'Admit Card'}
              </span>
            </div>
            <p className="mt-1 text-xs font-semibold text-gray-800">
              {isEn ? 'Exam' : 'পরীক্ষা'}: {exam.name} ({fmtDigits(exam.sessionName || '')})
            </p>
          </div>

          <div className="flex w-20 shrink-0 justify-end">
            {cfg.showStudentPhoto && (
              <PrintStudentPhoto
                studentId={student.studentId || student.id}
                hasPhoto={student.hasPhoto}
                name={student.fullName}
                className="h-20 w-16"
                placeholderText={isEn ? 'Photo' : 'ছবি'}
              />
            )}
          </div>
        </div>

        {/* ২. শিক্ষার্থী বিবরণী */}
        <div className="my-2.5 grid grid-cols-12 gap-x-3 gap-y-1 text-xs">
          <div className="col-span-7 space-y-1">
            <p>
              <span className="inline-block w-28 text-gray-600">{isEn ? 'Name' : 'শিক্ষার্থীর নাম'}</span>
              <strong className="font-bold">: {student.fullName}</strong>
            </p>
            <p>
              <span className="inline-block w-28 text-gray-600">{isEn ? 'Student ID' : 'শিক্ষার্থী আইডি'}</span>
              <span className="font-mono font-semibold tabular-nums">: {fmtDigits(student.studentCode)}</span>
            </p>
            {cfg.showFatherMother && (
              <p>
                <span className="inline-block w-28 text-gray-600">{isEn ? "Father's Name" : 'পিতার নাম'}</span>
                <span>: {student.fatherName || '—'}</span>
              </p>
            )}
            <p>
              <span className="inline-block w-28 text-gray-600">{isEn ? 'Medium / Shift' : 'মাধ্যম / শিফট'}</span>
              <span>
                : {student.medium || institution?.defaultMedium || '—'} /{' '}
                {student.shift || institution?.defaultShift || '—'}
              </span>
            </p>
          </div>

          <div className="col-span-5 space-y-1">
            <div className="flex items-center gap-2">
              <span className="w-16 text-gray-600">{isEn ? 'Roll' : 'রোল নং'}</span>
              <span className="flex-1 border border-gray-400 px-2 py-0.5 font-bold tabular-nums">
                {student.rollNumber != null ? fmtNum(student.rollNumber) : '—'}
              </span>
            </div>
            <div className="flex items-center gap-2">
              <span className="w-16 text-gray-600">{isEn ? 'Class' : 'শ্রেণি'}</span>
              <span className="flex-1 border border-gray-400 px-2 py-0.5 font-semibold">
                {student.className || exam.className}
              </span>
            </div>
            <div className="flex items-center gap-2">
              <span className="w-16 text-gray-600">{isEn ? 'Group' : 'বিভাগ'}</span>
              <span className="flex-1 border border-gray-400 px-2 py-0.5">{student.groupName || '—'}</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="w-16 text-gray-600">{isEn ? 'Section' : 'শাখা'}</span>
              <span className="flex-1 border border-gray-400 px-2 py-0.5 font-semibold">
                {student.sectionName || '—'}
              </span>
            </div>
          </div>
        </div>

        {/* ৩. পরীক্ষার বিষয়সমূহ */}
        {cfg.showSubjects && (
          <div className="my-2 border-t border-gray-200 pt-2">
            <p className="mb-1 text-[11px] font-semibold text-gray-700">
              {isEn ? 'Subject Code and Name' : 'পরীক্ষার বিষয়সমূহ ও কোড'}
            </p>
            {subjects.length > 0 ? (
              <div className="grid grid-cols-3 gap-x-4 gap-y-0.5 text-[11px] text-gray-800">
                {subjects.map((sub, idx) => (
                  <div key={sub.id || idx} className="truncate">
                    {sub.subjectName} <span className="text-[10px] text-gray-500">({sub.subjectCode})</span>
                  </div>
                ))}
              </div>
            ) : (
              <p className="text-[11px] text-gray-400">পরীক্ষার বিষয় তালিকা যুক্ত করা হয়নি</p>
            )}
          </div>
        )}

        {/* ৪. নির্দেশাবলী */}
        {cfg.showInstructions && instructionLines.length > 0 && (
          <div className="mt-2 rounded bg-gray-50 p-2 text-[10px] leading-snug text-gray-700 print:bg-white">
            <p className="font-semibold mb-0.5">{isEn ? 'Instructions:' : 'পরীক্ষার্থীদের জন্য নির্দেশাবলী:'}</p>
            {instructionLines.map((line, i) => (
              <p key={i}>{line}</p>
            ))}
          </div>
        )}

        {/* ৫. স্বাক্ষর */}
        <div className="mt-6 flex items-end justify-between px-4 text-[11px] font-semibold text-gray-800">
          <div className="text-center">
            <div className="w-36 border-t border-dotted border-gray-500 pt-1">
              {cfg.leftSignatureLabel || (isEn ? "Class Teacher's Signature" : 'শ্রেণি শিক্ষকের স্বাক্ষর')}
            </div>
          </div>
          {assets.seal && (
            <img src={assets.seal} alt="সিল" className="h-10 w-10 object-contain opacity-80" />
          )}
          <div className="flex flex-col items-center text-center">
            {cfg.showDigitalSignature && assets.signature && (
              <img src={assets.signature} alt="স্বাক্ষর" className="mb-1 h-8 max-w-[100px] object-contain" />
            )}
            <div className="w-40 border-t border-dotted border-gray-500 pt-1">
              {cfg.rightSignatureLabel ||
                (isEn ? institution?.headTitleEn : institution?.headTitleBn) ||
                'অধ্যক্ষ / প্রধান শিক্ষকের স্বাক্ষর'}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
