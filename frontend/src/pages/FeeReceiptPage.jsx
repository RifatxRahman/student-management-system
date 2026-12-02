import { useState } from 'react'
import { useParams } from 'react-router'
import PrintFrame from '../components/print/PrintFrame.jsx'
import PrintStudentPhoto from '../components/print/PrintStudentPhoto.jsx'
import { parseTemplateConfig, useInstitutionAssets } from '../components/print/printUtils.js'
import { LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, plain, toBanglaDigits } from '../utils/format.js'

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  borderStyle: 'clean',
  accentColor: '#1F9D55',
  titleText: 'Fee Receipt / টাকা জমার রসিদ',
  showLogo: true,
  showWatermark: false,
  showStudentPhoto: true,
  showDigitalSignature: true,
  leftSignatureLabel: "Accountant's Signature",
  rightSignatureLabel: "Principal's Signature",
  footerNote: 'Powered by Student Management System',
}

export default function FeeReceiptPage() {
  const { invoiceId } = useParams()
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')

  const institutions = useQuery('/api/institutions')
  const q = new URLSearchParams()
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const bundle = useQuery(`/api/documents/invoices/${invoiceId}/receipt-bundle?${q.toString()}`)

  const activeInstId = institutionId || String(bundle.data?.institution?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=FEE_RECEIPT` : null,
  )

  const inst = bundle.data?.institution
  const inv = bundle.data?.invoice
  const assets = useInstitutionAssets(inst)
  const cfg = parseTemplateConfig(bundle.data?.template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#1F9D55'
  const fmtNum = (v, minD, maxD) => (isEn ? plain(v, minD, maxD) : bnNumber(v, minD, maxD))
  const fmtDigits = (v) => (isEn ? String(v ?? '') : toBanglaDigits(v ?? ''))

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-3 text-xs">
      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">স্কুল / ব্রাঞ্চ:</span>
        <select
          value={activeInstId}
          onChange={(e) => {
            setInstitutionId(e.target.value)
            setTemplateId('')
          }}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(institutions.data ?? []).map((i) => (
            <option key={i.id} value={String(i.id)} className="bg-surface text-primary">
              {i.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">টেমপ্লেট:</span>
        <select
          value={templateId || (bundle.data?.template?.id ? String(bundle.data.template.id) : '')}
          onChange={(e) => setTemplateId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(templates.data ?? []).map((t) => (
            <option key={t.id} value={String(t.id)} className="bg-surface text-primary">
              {t.name}
            </option>
          ))}
        </select>
      </label>
    </div>
  )

  return (
    <PrintFrame
      title="অফিশিয়াল ফি রসিদ (Money Receipt)"
      hint="ইনভয়েসের পরিশোধিত টাকার ও ফি খাতের পূর্ণাঙ্গ রসিদ প্রিন্ট বা PDF সংরক্ষণ করুন।"
      backTo="/fee-collection"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[190mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={bundle.loading} error={bundle.error}>
          {inst && inv && (
            <article className="relative bg-white p-8 text-gray-900 shadow print:p-2 print:shadow-none border border-gray-200">
              {cfg.showWatermark && (assets.watermark || assets.logo) && (
                <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.06]">
                  <img src={assets.watermark || assets.logo} alt="" className="max-h-72 object-contain" />
                </div>
              )}

              <div className="relative z-10">
                {/* হেডার */}
                <header className="flex items-center justify-center gap-3 pb-3 text-center">
                  {cfg.showLogo && assets.logo && (
                    <img src={assets.logo} alt="" className="h-14 w-14 object-contain" />
                  )}
                  <div>
                    <h2 className="text-xl font-bold">{isEn && inst.nameEn ? inst.nameEn : inst.name}</h2>
                    {(inst.address || inst.addressEn) && (
                      <p className="text-xs text-gray-600">{isEn && inst.addressEn ? inst.addressEn : inst.address}</p>
                    )}
                    <span
                      style={{ backgroundColor: accent }}
                      className="mt-1.5 inline-block rounded-md px-5 py-1 text-xs font-bold text-white"
                    >
                      {cfg.titleText || 'Fee Receipt'} ({inv.billingMonth})
                    </span>
                  </div>
                </header>

                {/* শিক্ষার্থী তথ্য */}
                <section className="mt-3 flex items-stretch gap-3 border border-gray-300 text-xs">
                  <div className="flex-1">
                    <div className="bg-gray-100 py-1 text-center font-bold border-b border-gray-300">
                      {isEn ? 'Student Details' : 'শিক্ষার্থীর বিবরণ'}
                    </div>
                    <div className="grid grid-cols-2 divide-x divide-y divide-gray-200">
                      <div className="col-span-2 flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Name' : 'নাম'}</span>
                        <span className="font-bold">: {inv.studentName}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Class' : 'শ্রেণি'}</span>
                        <span>: {inv.className}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Shift' : 'শিফট'}</span>
                        <span>: {bundle.data.shift}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Group' : 'বিভাগ'}</span>
                        <span>: {bundle.data.groupName || '—'}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Medium' : 'মাধ্যম'}</span>
                        <span>: {bundle.data.medium}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Section' : 'শাখা'}</span>
                        <span>: {inv.sectionName}</span>
                      </div>
                      <div className="flex px-2 py-1">
                        <span className="w-24 text-gray-600">{isEn ? 'Roll No' : 'রোল'}</span>
                        <span className="tabular-nums">: {bundle.data.rollNumber != null ? fmtNum(bundle.data.rollNumber) : '—'}</span>
                      </div>
                    </div>
                  </div>

                  {cfg.showStudentPhoto && (
                    <div className="flex w-28 flex-col items-center justify-center border-l border-gray-300 p-2">
                      <PrintStudentPhoto
                        studentId={inv.studentId}
                        hasPhoto={bundle.data.hasPhoto}
                        name={inv.studentName}
                        className="h-20 w-16"
                        placeholderText={isEn ? 'Photo' : 'ছবি'}
                      />
                      <span className="mt-1 font-mono text-[10px] font-bold tabular-nums">
                        {fmtDigits(inv.studentCode)}
                      </span>
                    </div>
                  )}
                </section>

                {/* পেমেন্ট বিবরণ */}
                <section className="mt-4">
                  <div className="border border-b-0 border-gray-300 bg-gray-100 py-1 text-center text-xs font-bold">
                    {isEn ? 'Payment Details' : 'পেমেন্ট বিবরণ'}
                  </div>
                  <table className="w-full border-collapse text-xs">
                    <thead>
                      <tr className="bg-gray-50">
                        <th className="border border-gray-300 px-2 py-1 text-center w-10">SL.</th>
                        <th className="border border-gray-300 px-2 py-1 text-left">Receipt / Invoice No</th>
                        <th className="border border-gray-300 px-2 py-1 text-left">Date</th>
                        <th className="border border-gray-300 px-2 py-1 text-left">Method</th>
                        <th className="border border-gray-300 px-2 py-1 text-left">Collected By</th>
                        <th className="border border-gray-300 px-2 py-1 text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(inv.payments || []).length === 0 ? (
                        <tr>
                          <td colSpan={6} className="border border-gray-300 px-2 py-2 text-center text-gray-500">
                            এখনো কোনো পেমেন্ট জমা হয়নি ({inv.invoiceNumber})
                          </td>
                        </tr>
                      ) : (
                        inv.payments.map((p, i) => (
                          <tr key={p.paymentId}>
                            <td className="border border-gray-300 px-2 py-1 text-center tabular-nums">{i + 1}</td>
                            <td className="border border-gray-300 px-2 py-1 font-mono text-[11px]">
                              {p.receiptNumber}
                            </td>
                            <td className="border border-gray-300 px-2 py-1 tabular-nums">
                              {new Date(p.paymentDate).toLocaleString(isEn ? 'en-GB' : 'bn-BD')}
                            </td>
                            <td className="border border-gray-300 px-2 py-1">
                              {isEn ? p.paymentMethod : p.paymentMethodBangla}
                            </td>
                            <td className="border border-gray-300 px-2 py-1">{p.collectedBy}</td>
                            <td className="border border-gray-300 px-2 py-1 text-right font-semibold tabular-nums">
                              {fmtNum(p.amount, 2, 2)} Tk
                            </td>
                          </tr>
                        ))
                      )}
                    </tbody>
                  </table>
                </section>

                {/* ফি খাতের তালিকা */}
                <section className="mt-4">
                  <div className="border border-b-0 border-gray-300 bg-gray-100 py-1 text-center text-xs font-bold">
                    {isEn ? 'Fee Head List' : 'ফি খাতের তালিকা'} ({inv.title})
                  </div>
                  <table className="w-full border-collapse text-xs">
                    <thead>
                      <tr className="bg-gray-50">
                        <th className="border border-gray-300 px-2 py-1 text-center w-10">SL.</th>
                        <th className="border border-gray-300 px-2 py-1 text-left">Fee Name</th>
                        <th className="border border-gray-300 px-2 py-1 text-center">Waiver</th>
                        <th className="border border-gray-300 px-2 py-1 text-center">Status</th>
                        <th className="border border-gray-300 px-2 py-1 text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(inv.items || []).map((item, idx) => (
                        <tr key={item.id}>
                          <td className="border border-gray-300 px-2 py-1 text-center tabular-nums">{idx + 1}</td>
                          <td className="border border-gray-300 px-2 py-1 font-medium">{item.feeHeadName}</td>
                          <td className="border border-gray-300 px-2 py-1 text-center tabular-nums">
                            {Number(item.waiverAmount) > 0 ? fmtNum(item.waiverAmount, 2, 2) : '0.00'}
                          </td>
                          <td className="border border-gray-300 px-2 py-1 text-center">
                            {isEn ? inv.status : inv.statusBangla}
                          </td>
                          <td className="border border-gray-300 px-2 py-1 text-right tabular-nums">
                            {fmtNum(item.netAmount, 2, 2)} Tk
                          </td>
                        </tr>
                      ))}
                      {Number(inv.fineAmount) > 0 && (
                        <tr>
                          <td className="border border-gray-300 px-2 py-1 text-center">•</td>
                          <td className="border border-gray-300 px-2 py-1">Late Fine</td>
                          <td className="border border-gray-300 px-2 py-1 text-center">0.00</td>
                          <td className="border border-gray-300 px-2 py-1 text-center">—</td>
                          <td className="border border-gray-300 px-2 py-1 text-right tabular-nums">
                            {fmtNum(inv.fineAmount, 2, 2)} Tk
                          </td>
                        </tr>
                      )}
                    </tbody>
                  </table>
                </section>

                {/* ডানদিকের মোট হিসাব */}
                <div className="mt-3 text-right text-xs space-y-1 font-bold">
                  <p className="tabular-nums">Payable Amount = {fmtNum(inv.netAmount, 2, 2)} TK</p>
                  <p style={{ color: accent }} className="tabular-nums">
                    Paid = {fmtNum(inv.paidAmount, 2, 2)} TK
                  </p>
                  <p className="tabular-nums">Due = {fmtNum(inv.dueAmount, 2, 2)} TK</p>
                </div>

                {/* স্বাক্ষর */}
                <footer className="mt-14 flex items-end justify-between px-10 text-xs">
                  <div className="w-40 border-t border-dashed border-gray-600 pt-1 text-center">
                    {cfg.leftSignatureLabel || "Accountant's Signature"}
                  </div>
                  <div className="flex flex-col items-center">
                    {cfg.showDigitalSignature && assets.signature && (
                      <img src={assets.signature} alt="" className="mb-1 h-8 object-contain" />
                    )}
                    <div className="w-40 border-t border-dashed border-gray-600 pt-1 text-center">
                      {cfg.rightSignatureLabel || "Principal's Signature"}
                    </div>
                  </div>
                </footer>

                <div className="mt-4 flex justify-between border-t border-gray-200 pt-2 text-[10px] text-gray-500">
                  <span>{cfg.footerNote || ''}</span>
                  <span>Invoice: {inv.invoiceNumber} · Print Date: {new Date().toLocaleDateString()}</span>
                </div>
              </div>
            </article>
          )}
        </LoadState>
      </div>
    </PrintFrame>
  )
}
