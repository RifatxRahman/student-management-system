import { bnNumber, plain, toBanglaDigits } from '../../utils/format.js'
import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'clean',
  accentColor: '#374151',
  titleText: 'Seat Plan / আসন বিন্যাস',
  showLogo: true,
  showStudentPhoto: true,
}

export default function SeatPlanCard({ institution, exam, student, roomNumber = '', template, assets = {} }) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#374151'
  const fmtNum = (val) => (isEn ? plain(val) : bnNumber(val))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''
  const effectiveRoom = student.roomName || roomNumber || ''
  const hasBench = student.benchNumber != null

  return (
    <div className="flex flex-col justify-between rounded border border-gray-400 bg-white p-2.5 text-gray-900 print:break-inside-avoid">
      <div className="flex items-center gap-2 border-b border-gray-200 pb-1.5">
        {cfg.showLogo && assets.logo && (
          <img src={assets.logo} alt="" className="h-8 w-8 shrink-0 object-contain" />
        )}
        <div className="min-w-0 flex-1 text-center">
          <p className="truncate text-[11px] font-bold text-gray-900">{schoolName}</p>
          {schoolAddress && <p className="truncate text-[9px] text-gray-600">{schoolAddress}</p>}
        </div>
      </div>

      <div className="my-1.5 flex items-center justify-between gap-2">
        <div className="w-8" />
        <span
          style={{ backgroundColor: accent }}
          className="rounded px-3 py-0.5 text-[10px] font-bold text-white"
        >
          {cfg.titleText || 'Exam Bench Slip'}
        </span>
        {cfg.showStudentPhoto ? (
          <PrintStudentPhoto
            studentId={student.studentId || student.id}
            hasPhoto={student.hasPhoto}
            name={student.fullName}
            className="h-12 w-10 shrink-0"
            placeholderText={isEn ? 'Photo' : 'ছবি'}
          />
        ) : (
          <div className="w-8" />
        )}
      </div>

      <div className="grid grid-cols-12 gap-x-2 gap-y-0.5 text-[10px] leading-snug">
        <div className="col-span-7 space-y-0.5">
          <p className="truncate">
            <span className="text-gray-600">{isEn ? 'Name' : 'নাম'}: </span>
            <strong className="font-bold">{student.fullName}</strong>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Class' : 'শ্রেণি'}: </span>
            <span className="font-semibold">{student.className || exam.className}</span>
          </p>
          <p>
            <span className="text-gray-600">{isEn ? 'Roll' : 'রোল'}: </span>
            <strong className="font-bold tabular-nums">{fmtNum(student.rollNumber)}</strong>
          </p>
        </div>

        <div className="col-span-5 space-y-0.5">
          <p className="truncate">
            <span className="text-gray-600">ID: </span>
            <span className="font-mono font-semibold tabular-nums">{fmtDigits(student.studentCode)}</span>
          </p>
          <p className="truncate">
            <span className="text-gray-600">{isEn ? 'Group' : 'বিভাগ'}: </span>
            <span>{student.groupName || '—'}</span>
          </p>
          <p className="truncate">
            <span className="text-gray-600">{isEn ? 'Section' : 'শাখা'}: </span>
            <span className="font-semibold">{student.sectionName || '—'}</span>
          </p>
        </div>
      </div>

      {(effectiveRoom || hasBench) && (
        <div className="mt-1.5 flex flex-wrap items-center justify-between gap-2 rounded bg-gray-100 px-2 py-1 text-[10px] font-semibold text-gray-800">
          {effectiveRoom && (
            <span>
              {isEn ? 'Room' : 'কক্ষ'}: <strong>{effectiveRoom}</strong>
            </span>
          )}
          {hasBench && (
            <span className="tabular-nums">
              {isEn ? 'Bench' : 'বেঞ্চ'}: <strong>{fmtNum(student.benchNumber)}</strong>
              {student.seatPosition ? ` (${isEn ? 'Seat' : 'আসন'} ${fmtDigits(student.seatPosition)})` : ''}
            </span>
          )}
        </div>
      )}

      <div className="mt-1 flex justify-between border-t border-gray-200 pt-1 text-[9px] text-gray-500">
        <span>{exam.name}</span>
        <span className="tabular-nums">{fmtDigits(exam.sessionName)}</span>
      </div>
    </div>
  )
}

export function RoomBenchSheet({ institution, exam, roomName, benches, template, assets = {} }) {
  const cfg = parseTemplateConfig(template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const fmtNum = (val) => (isEn ? plain(val) : bnNumber(val))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))
  const schoolName = isEn && institution?.nameEn ? institution.nameEn : institution?.name || 'প্রতিষ্ঠানের নাম'
  const schoolAddress = isEn && institution?.addressEn ? institution.addressEn : institution?.address || ''

  return (
    <div className="rounded bg-white p-6 text-gray-900 shadow print:break-after-page print:p-0 print:shadow-none print:last:break-after-auto">
      <div className="mb-4 flex items-center gap-3 border-b-2 border-gray-300 pb-3">
        {cfg.showLogo && assets.logo && (
          <img src={assets.logo} alt="" className="h-12 w-12 shrink-0 object-contain" />
        )}
        <div className="flex-1 text-center">
          <h2 className="text-base font-bold text-gray-900">{schoolName}</h2>
          {schoolAddress && <p className="text-xs text-gray-600">{schoolAddress}</p>}
          <p className="mt-1 text-xs font-semibold text-gray-800">
            {exam.name} ({fmtDigits(exam.sessionName)}) — {exam.className}
          </p>
        </div>
      </div>

      <div className="mb-3 flex items-center justify-between text-xs font-semibold">
        <span>কক্ষ নং: {roomName}</span>
        <span>মোট বেঞ্চ: {fmtNum(benches.length)}</span>
      </div>

      <table className="w-full border-collapse text-xs">
        <thead>
          <tr className="bg-gray-100 text-left">
            <th className="w-24 border border-gray-300 px-2.5 py-1.5 font-semibold">বেঞ্চ নং</th>
            <th className="border border-gray-300 px-2.5 py-1.5 font-semibold">আসন ও পরীক্ষার্থী</th>
          </tr>
        </thead>
        <tbody>
          {benches.map(([benchNum, occupants]) => (
            <tr key={benchNum} className="break-inside-avoid">
              <td className="border border-gray-300 px-2.5 py-1.5 font-semibold tabular-nums">
                বেঞ্চ {fmtNum(benchNum)}
              </td>
              <td className="border border-gray-300 px-2.5 py-1.5">
                <div className="flex flex-wrap gap-x-4 gap-y-1">
                  {occupants.map((st) => (
                    <span key={st.enrollmentId} className="inline-flex items-center gap-1">
                      {st.seatPosition && (
                        <span className="rounded bg-gray-100 px-1.5 py-0.5 text-[10px] font-semibold">
                          আসন {fmtDigits(st.seatPosition)}
                        </span>
                      )}
                      <span className="font-semibold">{st.fullName}</span>
                      <span className="text-gray-600 tabular-nums">
                        (রোল {fmtNum(st.rollNumber)} · {st.sectionName})
                      </span>
                    </span>
                  ))}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
