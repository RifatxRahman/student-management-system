import PrintStudentPhoto from './PrintStudentPhoto.jsx'
import { parseTemplateConfig } from './printUtils.js'

export default function StudentIdCardPrint({
  institution,
  sessionName,
  student,
  template,
  assets = {},
}) {
  const cfg = parseTemplateConfig(template)
  const accent = cfg.accentColor || '#212121'
  const showLogo = cfg.showLogo !== false
  const showPhoto = cfg.showStudentPhoto !== false
  const showFather = cfg.showFatherMother !== false
  const showPhone = cfg.showPhone !== false
  const showQr = cfg.showQr !== false
  const showSig = cfg.showDigitalSignature !== false

  return (
    <div
      style={{
        borderColor: accent,
        borderWidth: cfg.borderStyle === 'double' ? '3px' : '1.5px',
        borderStyle: cfg.borderStyle === 'double' ? 'double' : 'solid',
      }}
      className="relative flex flex-col justify-between bg-white text-gray-900 rounded-lg overflow-hidden p-2.5 h-[62mm] break-inside-avoid"
    >
      {/* উপরের হেডার ব্যানার */}
      <div
        style={{ borderBottomColor: accent }}
        className="flex items-center gap-2 border-b pb-1.5"
      >
        {showLogo && assets.logo && (
          <img src={assets.logo} alt="" className="h-7 w-7 shrink-0 object-contain" />
        )}
        <div className="min-w-0 flex-1 leading-tight">
          <div className="truncate text-[10.5px] font-bold text-gray-900">
            {institution?.name || 'প্রতিষ্ঠানের নাম'}
          </div>
          {institution?.address && (
            <div className="truncate text-[8px] text-gray-600">{institution.address}</div>
          )}
        </div>
        <span
          style={{ backgroundColor: accent }}
          className="shrink-0 rounded px-1.5 py-0.5 text-[7.5px] font-bold uppercase tracking-wide text-white"
        >
          ID CARD
        </span>
      </div>

      {/* মূল অংশ: ছবি + তথ্য + QR */}
      <div className="my-auto flex items-center gap-2.5 py-1">
        {showPhoto && (
          <div className="shrink-0">
            <PrintStudentPhoto
              studentId={student.studentId}
              hasPhoto={student.hasPhoto}
              className="h-[22mm] w-[18mm] rounded border border-gray-400 object-cover bg-gray-50"
            />
          </div>
        )}

        <div className="min-w-0 flex-1 space-y-0.5 text-[8.5px] leading-snug">
          <div className="truncate text-[10.5px] font-bold text-gray-900">
            {student.fullName}
          </div>
          <div className="grid grid-cols-2 gap-x-2 gap-y-0.5">
            <div className="truncate">
              <span className="text-gray-500">ID:</span>{' '}
              <span className="font-mono font-semibold tabular-nums">{student.studentCode}</span>
            </div>
            <div className="truncate">
              <span className="text-gray-500">Roll:</span>{' '}
              <span className="font-mono font-semibold tabular-nums">{student.rollNumber}</span>
            </div>
            <div className="truncate">
              <span className="text-gray-500">Class:</span>{' '}
              <span className="font-semibold">{student.className}</span>
            </div>
            <div className="truncate">
              <span className="text-gray-500">Sec:</span>{' '}
              <span className="font-semibold">{student.sectionName}</span>
            </div>
          </div>
          {showFather && student.fatherName && (
            <div className="truncate">
              <span className="text-gray-500">Father:</span> {student.fatherName}
            </div>
          )}
          {showPhone && student.phone && (
            <div className="truncate font-mono tabular-nums">
              <span className="text-gray-500 font-sans">Phone:</span> {student.phone}
            </div>
          )}
        </div>

        {showQr && student.qrPathData && (
          <div className="shrink-0 flex flex-col items-center">
            <svg
              viewBox={`0 0 ${student.qrSize} ${student.qrSize}`}
              className="h-11 w-11 border border-gray-200 p-0.5 bg-white"
              shapeRendering="crispEdges"
            >
              <path d={student.qrPathData} fill="#111111" />
            </svg>
          </div>
        )}
      </div>

      {/* ফুটার: সেশন ও অধ্যক্ষের স্বাক্ষর */}
      <div className="flex items-end justify-between border-t border-gray-200 pt-1 text-[7.5px] text-gray-600">
        <span>Session: <strong className="text-gray-800">{sessionName}</strong></span>
        <div className="text-right">
          {showSig && assets.signature && (
            <img src={assets.signature} alt="" className="ml-auto h-4 max-w-[18mm] object-contain" />
          )}
          <span className="block border-t border-gray-400 px-1 pt-0.5 font-semibold text-gray-800">
            {cfg.rightSignatureLabel || 'Principal'}
          </span>
        </div>
      </div>
    </div>
  )
}
