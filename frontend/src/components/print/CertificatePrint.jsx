import { getBorderWrapperStyle, parseTemplateConfig } from './printUtils.js'

const DEFAULT_CFG = {
  language: 'EN',
  borderStyle: 'ornate',
  accentColor: '#1E3A8A',
  titleText: 'Certificate',
  showLogo: true,
  showWatermark: true,
  showQr: true,
  showDigitalSignature: true,
  rightSignatureLabel: 'Headmaster / Principal Signature',
}

export default function CertificatePrint({ bundle, template, assets = {} }) {
  const cert = bundle.certificate
  const inst = bundle.institution
  const cfg = parseTemplateConfig(template || bundle.template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#1E3A8A'
  const borderStyle = getBorderWrapperStyle(cfg.borderStyle, accent)

  const schoolName = isEn && inst?.nameEn ? inst.nameEn : inst?.name || 'Institution Name'
  const schoolAddress = isEn && inst?.addressEn ? inst.addressEn : inst?.address || ''

  const formattedDate = cert.issueDate
    ? new Date(cert.issueDate).toLocaleDateString('en-GB')
    : new Date().toLocaleDateString('en-GB')

  return (
    <article
      style={borderStyle}
      className="certificate relative mx-auto w-[190mm] max-w-full overflow-hidden bg-white p-10 text-gray-900 shadow print:w-full print:shadow-none"
    >
      {/* জলছাপ */}
      {cfg.showWatermark && (assets.watermark || assets.logo) && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.08]">
          <img src={assets.watermark || assets.logo} alt="" className="max-h-[95mm] max-w-[95mm] object-contain" />
        </div>
      )}

      {cert.revoked && (
        <div className="pointer-events-none absolute inset-0 z-20 flex items-center justify-center">
          <span className="-rotate-12 border-4 border-red-600 px-6 py-2 text-3xl font-bold uppercase text-red-600 opacity-70">
            REVOKED / বাতিল
          </span>
        </div>
      )}

      <div className="relative z-10">
        {/* উপরের প্রতিষ্ঠান তথ্য */}
        <header className="text-center">
          <h1 className="text-2xl font-bold tracking-tight text-gray-900">{schoolName}</h1>
          {schoolAddress && <p className="mt-0.5 text-xs text-gray-700">{schoolAddress}</p>}
          {(inst?.email || inst?.phone || inst?.eiin) && (
            <p className="mt-0.5 text-[11px] font-medium text-gray-700">
              {inst.email ? `Email: ${inst.email}` : ''}
              {inst.email && inst.phone ? ' · ' : ''}
              {inst.phone ? `Phone: ${inst.phone}` : ''}
              {(inst.email || inst.phone) && inst.eiin ? ' · ' : ''}
              {inst.eiin ? `EIIN: ${inst.eiin}` : ''}
            </p>
          )}

          {cfg.showLogo && assets.logo && (
            <img src={assets.logo} alt="লোগো" className="mx-auto my-3 h-16 w-16 object-contain" />
          )}

          <div className="mt-2">
            <span
              style={{ backgroundColor: accent }}
              className="inline-block rounded px-6 py-1 text-sm font-bold text-white"
            >
              {cfg.titleText || cert.certificateTypeLabel}
            </span>
          </div>
        </header>

        {/* সিরিয়াল ও তারিখ */}
        <div className="mt-7 flex items-center justify-between text-xs font-semibold text-gray-800">
          <p className="tabular-nums">Serial No. {cert.serialNumber}</p>
          <p className="tabular-nums">Date: {formattedDate}</p>
        </div>

        {/* মূল বক্তব্য */}
        <div className="mt-7 min-h-[120px] whitespace-pre-line text-[14px] leading-[1.85] text-gray-900">
          {bundle.renderedBody}
        </div>

        {/* নিচের অংশ: বাম পাশে QR ভেরিফিকেশন, ডান পাশে সিল ও স্বাক্ষর */}
        <footer className="mt-14 flex items-end justify-between gap-6">
          {cfg.showQr !== false && bundle.qrPath ? (
            <div className="flex items-center gap-2.5 text-[10px] text-gray-600">
              <svg
                viewBox={`0 0 ${bundle.qrSize} ${bundle.qrSize}`}
                className="h-16 w-16 border border-gray-300 bg-white p-0.5"
                shapeRendering="crispEdges"
              >
                <path d={bundle.qrPath} fill="#111827" />
              </svg>
              <div>
                <p className="font-semibold text-gray-800">Scan to Verify</p>
                <p className="font-mono text-[9px] text-gray-700">{cert.verificationCode}</p>
              </div>
            </div>
          ) : (
            <div />
          )}

          <div className="flex items-end gap-6">
            {assets.seal && (
              <img src={assets.seal} alt="সিল" className="h-14 w-14 object-contain opacity-85" />
            )}
            <div className="flex flex-col items-center text-center text-xs font-semibold text-gray-800">
              {cfg.showDigitalSignature && assets.signature && (
                <img src={assets.signature} alt="স্বাক্ষর" className="mb-1 h-10 max-w-[130px] object-contain" />
              )}
              <div className="w-52 border-t border-dashed border-gray-700 pt-1.5">
                {cfg.rightSignatureLabel ||
                  (isEn ? inst?.headTitleEn : inst?.headTitleBn) ||
                  'Headmaster / Principal Signature'}
              </div>
            </div>
          </div>
        </footer>
      </div>
    </article>
  )
}
