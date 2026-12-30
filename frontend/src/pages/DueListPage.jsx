import { useState } from 'react'
import { api, apiBlob } from '../api/client.js'
import PrintFrame from '../components/print/PrintFrame.jsx'
import PrintStudentPhoto from '../components/print/PrintStudentPhoto.jsx'
import { parseTemplateConfig, useInstitutionAssets } from '../components/print/printUtils.js'
import { Alert, Button, Card, EmptyState, LoadState, Modal } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { downloadCsv } from '../utils/csv.js'
import { saveBlob } from '../utils/download.js'
import { bnNumber, plain, toBanglaDigits, todayISO } from '../utils/format.js'

const MONTHS_EN = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']
const MONTHS_BN = ['জানু', 'ফেব্রু', 'মার্চ', 'এপ্রি', 'মে', 'জুন', 'জুলাই', 'আগ', 'সেপ্টে', 'অক্টো', 'নভে', 'ডিসে']

const DEFAULT_SMS_MESSAGE =
  'প্রিয় অভিভাবক, {student_name} ({class_name}, রোল {roll_no})-এর মোট বকেয়া ৳{due_amount}। অনুগ্রহ করে দ্রুত পরিশোধ করুন। — {school_name}'

// Accent রঙের ওপর সাদা লেখা AA (4.5:1) না হলে গাঢ় লেখা নিই
function accentTextColor(hex) {
  const m = /^#?([0-9a-f]{6})$/i.exec(String(hex ?? '').trim())
  if (!m) return '#071416'
  const n = parseInt(m[1], 16)
  const channel = (v) => {
    const s = v / 255
    return s <= 0.03928 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4
  }
  const lum = 0.2126 * channel((n >> 16) & 255) + 0.7152 * channel((n >> 8) & 255) + 0.0722 * channel(n & 255)
  const contrastWithWhite = 1.05 / (lum + 0.05)
  return contrastWithWhite >= 4.5 ? '#FFFFFF' : '#071416'
}

const DEFAULT_CFG = {
  language: 'BILINGUAL',
  accentColor: '#1F9D55',
  titleText: 'Due List / বকেয়া তালিকা',
  showLogo: true,
  showStudentPhoto: true,
  showPhone: true,
}

export default function DueListPage() {
  const sessions = useQuery('/api/lookups/sessions')
  const classes = useQuery('/api/lookups/classes')
  const institutions = useQuery('/api/institutions')

  const [sessionId, setSessionId] = useState('')
  const [classId, setClassId] = useState('')
  const [sectionId, setSectionId] = useState('')
  const [year, setYear] = useState('')
  const [onlyWithDue, setOnlyWithDue] = useState(false)
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')
  const [smsOpen, setSmsOpen] = useState(false)
  const [smsMessage, setSmsMessage] = useState(DEFAULT_SMS_MESSAGE)
  const [smsBusy, setSmsBusy] = useState(false)
  const [smsError, setSmsError] = useState('')
  const [smsResult, setSmsResult] = useState(null)
  const [excelBusy, setExcelBusy] = useState(false)

  const activeSessionId = sessionId || String(sessions.data?.find((s) => s.active)?.id || '')
  const activeClassId = classId || String(classes.data?.find((c) => c.active)?.id || '')
  const sections = useQuery(activeClassId ? `/api/lookups/classes/${activeClassId}/sections` : null)

  const q = new URLSearchParams()
  if (activeSessionId) q.set('sessionId', activeSessionId)
  if (activeClassId) q.set('classId', activeClassId)
  if (sectionId) q.set('sectionId', sectionId)
  if (year.trim()) q.set('year', year.trim())
  if (onlyWithDue) q.set('onlyWithDue', 'true')
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const report = useQuery(activeSessionId && activeClassId ? `/api/documents/due-list?${q.toString()}` : null)

  const activeInstId = institutionId || String(report.data?.institution?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=DUE_LIST` : null,
  )

  const inst = report.data?.institution
  const assets = useInstitutionAssets(inst)
  const cfg = parseTemplateConfig(report.data?.template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#1F9D55'
  const fmtNum = (v) => (isEn ? plain(v) : bnNumber(v))
  const fmtDigits = (v) => (isEn ? String(v ?? '') : toBanglaDigits(v ?? ''))
  const monthLabels = isEn ? MONTHS_EN : MONTHS_BN

  const rows = report.data?.rows ?? []
  const monthlyTotals = report.data?.monthlyTotals ?? []
  const hasOtherDue = rows.some((r) => Number(r.otherDue || 0) > 0)
  const dueRows = rows.filter((r) => Number(r.totalDue || 0) > 0)

  async function handleSendSms() {
    if (!smsMessage.trim()) {
      setSmsError('এসএমএস-এর লেখা দিন')
      return
    }
    setSmsBusy(true)
    setSmsError('')
    setSmsResult(null)
    try {
      const result = await api('/api/documents/due-list/sms-reminders', {
        method: 'POST',
        body: {
          sessionId: Number(activeSessionId),
          classId: Number(activeClassId),
          sectionId: sectionId ? Number(sectionId) : null,
          year: year.trim() || null,
          message: smsMessage.trim(),
        },
      })
      setSmsResult(result)
    } catch (err) {
      setSmsError(err.message || 'SMS পাঠাতে সমস্যা হয়েছে')
    } finally {
      setSmsBusy(false)
    }
  }

  async function handleExportExcel() {
    if (!activeSessionId || !activeClassId) return
    setExcelBusy(true)
    try {
      const params = new URLSearchParams()
      params.set('sessionId', activeSessionId)
      params.set('classId', activeClassId)
      if (sectionId) params.set('sectionId', sectionId)
      if (year.trim()) params.set('yearFilter', year.trim())
      params.set('onlyWithDue', onlyWithDue ? 'true' : 'false')
      const blob = await apiBlob(`/api/reports/export/due-list?${params.toString()}`)
      saveBlob(blob, `due_list_${todayISO()}.xlsx`)
    } catch (err) {
      alert(err.message || 'এক্সেল তৈরি করা যায়নি')
    } finally {
      setExcelBusy(false)
    }
  }

  // পর্দার তালিকাই CSV-তে নামাই: একই কলাম, একই ফিল্টার, শেষে সর্বমোট
  function handleExportCsv() {
    if (!report.data || rows.length === 0) return
    const headers = [
      'শিক্ষার্থী',
      'আইডি',
      'রোল',
      'মোবাইল',
      ...monthLabels,
      ...(hasOtherDue ? ['অন্যান্য'] : []),
      'মোট বকেয়া',
    ]
    const dataRows = rows.map((r) => [
      r.studentName,
      r.studentCode,
      r.rollNumber,
      r.phone ?? '',
      ...(r.monthlyDues || []).map((amt) => plain(amt ?? 0)),
      ...(hasOtherDue ? [plain(r.otherDue ?? 0)] : []),
      plain(r.totalDue ?? 0),
    ])
    dataRows.push([
      'সর্বমোট',
      '',
      '',
      '',
      ...monthlyTotals.map((amt) => plain(amt ?? 0)),
      ...(hasOtherDue ? [''] : []),
      plain(report.data.grandTotalDue ?? 0),
    ])
    // ফাইলের নামে শ্রেণি ও সেকশন রাখি, যাতে একাধিক তালিকা আলাদা চেনা যায়
    const safePart = (text) => String(text ?? '').trim().replace(/[\\/:*?"<>|\s]+/g, '-')
    const className = safePart(report.data.className)
    const sectionName = safePart(report.data.sectionName)
    const nameParts = ['due-list', className, sectionName].filter(Boolean)
    downloadCsv(headers, dataRows, `${nameParts.join('_')}_${todayISO()}.csv`)
  }

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-3 text-xs">
      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">সেশন:</span>
        <select
          value={activeSessionId}
          onChange={(e) => setSessionId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(sessions.data ?? []).map((s) => (
            <option key={s.id} value={String(s.id)} className="bg-surface text-primary">
              {s.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">ক্লাস:</span>
        <select
          value={activeClassId}
          onChange={(e) => {
            setClassId(e.target.value)
            setSectionId('')
          }}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(classes.data ?? []).map((c) => (
            <option key={c.id} value={String(c.id)} className="bg-surface text-primary">
              {c.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">সেকশন:</span>
        <select
          value={sectionId}
          onChange={(e) => setSectionId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          <option value="" className="bg-surface text-primary">সব সেকশন</option>
          {(sections.data ?? []).filter((s) => s.active).map((s) => (
            <option key={s.id} value={String(s.id)} className="bg-surface text-primary">
              {s.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">বছর:</span>
        <input
          type="text"
          value={year}
          onChange={(e) => setYear(e.target.value)}
          placeholder="সব / 2026"
          className="w-24 rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary placeholder:text-muted outline-none focus-ring"
        />
      </label>

      <label className="flex items-center gap-1.5 cursor-pointer font-medium text-primary">
        <input
          type="checkbox"
          checked={onlyWithDue}
          onChange={(e) => setOnlyWithDue(e.target.checked)}
          className="h-4 w-4 rounded border-hairline accent-[var(--accent-solid)]"
        />
        শুধু বকেয়াদার
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">স্কুল:</span>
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
          value={templateId || (report.data?.template?.id ? String(report.data.template.id) : '')}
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

      <button
        type="button"
        onClick={handleExportCsv}
        disabled={rows.length === 0}
        className="rounded-lg border border-hairline bg-surface px-3 py-1.5 font-medium text-primary transition hover:bg-subtle disabled:cursor-not-allowed disabled:opacity-40"
      >
        CSV ডাউনলোড
      </button>

      <button
        type="button"
        onClick={handleExportExcel}
        disabled={!report.data || excelBusy}
        className="rounded-lg border border-hairline bg-surface px-3 py-1.5 font-medium text-primary transition hover:bg-subtle disabled:cursor-not-allowed disabled:opacity-40"
      >
        {excelBusy ? 'তৈরি...' : '📥 এক্সেল'}
      </button>

      <button
        type="button"
        onClick={() => {
          setSmsOpen(true)
          setSmsError('')
          setSmsResult(null)
        }}
        disabled={dueRows.length === 0}
        className="rounded-lg border border-hairline bg-surface px-3 py-1.5 font-medium text-primary transition hover:bg-subtle disabled:cursor-not-allowed disabled:opacity-40"
      >
        বকেয়া SMS রিমাইন্ডার ({dueRows.length} জন)
      </button>
    </div>
  )

  return (
    <>
    <PrintFrame
      title="১২ মাসের বকেয়া তালিকা (Jan–Dec Due List)"
      orientation="landscape"
      hint="এক নজরে শ্রেণি/সেকশনভিত্তিক প্রতি শিক্ষার্থীর জানুয়ারি থেকে ডিসেম্বর মাসের বকেয়া ও মোট পাওনা।"
      backTo="/fee-collection"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[297mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={sessions.loading || classes.loading || report.loading} error={report.error}>
          {report.data && inst && (
            <div className="bg-white p-5 text-gray-900 shadow print:p-0 print:shadow-none">
              <header className="flex items-center justify-center gap-3 pb-2 text-center">
                {cfg.showLogo && assets.logo && (
                  <img src={assets.logo} alt="" className="h-14 w-14 object-contain" />
                )}
                <div>
                  <h2 className="text-xl font-bold">{isEn && inst.nameEn ? inst.nameEn : inst.name}</h2>
                  {(inst.address || inst.addressEn) && (
                    <p className="text-xs text-gray-600">{isEn && inst.addressEn ? inst.addressEn : inst.address}</p>
                  )}
                  <span
                    style={{ backgroundColor: accent, color: accentTextColor(accent) }}
                    className="mt-1 inline-block rounded px-5 py-0.5 text-xs font-bold"
                  >
                    {cfg.titleText || 'Due List'}
                  </span>
                </div>
              </header>

              <table className="mx-auto mb-3 w-full max-w-2xl border-collapse text-center text-[11px]">
                <thead>
                  <tr className="bg-gray-100 font-semibold">
                    <th className="border border-gray-500 px-2 py-0.5">{isEn ? 'Shift' : 'শিফট'}</th>
                    <th className="border border-gray-500 px-2 py-0.5">{isEn ? 'Medium' : 'মাধ্যম'}</th>
                    <th className="border border-gray-500 px-2 py-0.5">{isEn ? 'Class' : 'শ্রেণি'}</th>
                    <th className="border border-gray-500 px-2 py-0.5">{isEn ? 'Section' : 'শাখা'}</th>
                    <th className="border border-gray-500 px-2 py-0.5">{isEn ? 'Year Session' : 'সেশন'}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td className="border border-gray-500 px-2 py-0.5">{report.data.shift}</td>
                    <td className="border border-gray-500 px-2 py-0.5">{report.data.medium}</td>
                    <td className="border border-gray-500 px-2 py-0.5">{report.data.className}</td>
                    <td className="border border-gray-500 px-2 py-0.5">{report.data.sectionName}</td>
                    <td className="border border-gray-500 px-2 py-0.5 tabular-nums">{fmtDigits(report.data.yearLabel)}</td>
                  </tr>
                </tbody>
              </table>

              {rows.length === 0 ? (
                <Card>
                  <EmptyState>কোনো বকেয়া তথ্য পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <table className="w-full border-collapse text-[10px]">
                  <thead>
                    <tr className="bg-gray-100 font-bold">
                      {cfg.showStudentPhoto && <th className="border border-gray-500 px-1 py-1 text-center">{isEn ? 'Photo' : 'ছবি'}</th>}
                      <th className="border border-gray-500 px-2 py-1 text-left">{isEn ? 'Student Name' : 'শিক্ষার্থী'}</th>
                      {cfg.showPhone && <th className="border border-gray-500 px-1.5 py-1 text-left">{isEn ? 'Phone' : 'মোবাইল'}</th>}
                      {monthLabels.map((m) => (
                        <th key={m} className="border border-gray-500 px-1 py-1 text-center">{m}</th>
                      ))}
                      {hasOtherDue && <th className="border border-gray-500 px-1 py-1 text-center">{isEn ? 'Other' : 'অন্যান্য'}</th>}
                      <th className="border border-gray-500 px-1.5 py-1 text-center">{isEn ? 'Total Due' : 'মোট বকেয়া'}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((r) => (
                      <tr key={r.studentId}>
                        {cfg.showStudentPhoto && (
                          <td className="border border-gray-500 p-0.5 text-center">
                            <PrintStudentPhoto
                              studentId={r.studentId}
                              hasPhoto={r.hasPhoto}
                              name={r.studentName}
                              className="mx-auto h-10 w-8"
                              placeholderText=""
                            />
                          </td>
                        )}
                        <td className="border border-gray-500 px-1.5 py-1 leading-tight">
                          <div className="font-semibold">{r.studentName}</div>
                          <div className="text-[9px] text-gray-600 tabular-nums">
                            ID: {fmtDigits(r.studentCode)}, {isEn ? 'Roll' : 'রোল'}: {fmtNum(r.rollNumber)}
                          </div>
                        </td>
                        {cfg.showPhone && (
                          <td className="border border-gray-500 px-1.5 py-1 font-mono text-[9px] tabular-nums">
                            {fmtDigits(r.phone)}
                          </td>
                        )}
                        {(r.monthlyDues || []).map((amt, idx) => (
                          <td key={idx} className="border border-gray-500 px-1 py-1 text-center tabular-nums">
                            {Number(amt) > 0 ? fmtNum(amt) : '—'}
                          </td>
                        ))}
                        {hasOtherDue && (
                          <td className="border border-gray-500 px-1 py-1 text-center tabular-nums">
                            {Number(r.otherDue) > 0 ? fmtNum(r.otherDue) : '—'}
                          </td>
                        )}
                        <td className="border border-gray-500 px-1.5 py-1 text-center font-bold tabular-nums">
                          {fmtNum(r.totalDue)}
                        </td>
                      </tr>
                    ))}
                    <tr className="bg-gray-100 font-bold">
                      <td
                        colSpan={(cfg.showStudentPhoto ? 1 : 0) + 1 + (cfg.showPhone ? 1 : 0)}
                        className="border border-gray-500 px-2 py-1 text-right"
                      >
                        {isEn ? 'Total' : 'সর্বমোট'}:
                      </td>
                      {monthlyTotals.map((amt, idx) => (
                        <td key={idx} className="border border-gray-500 px-1 py-1 text-center tabular-nums">
                          {Number(amt) > 0 ? fmtNum(amt) : '0'}
                        </td>
                      ))}
                      {hasOtherDue && <td className="border border-gray-500 px-1 py-1" />}
                      <td className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">
                        {fmtNum(report.data.grandTotalDue)}
                      </td>
                    </tr>
                  </tbody>
                </table>
              )}
            </div>
          )}
        </LoadState>
      </div>
    </PrintFrame>

      {smsOpen && (
        <Modal title="বকেয়া ফি SMS রিমাইন্ডার" onClose={() => setSmsOpen(false)}>
          <div className="space-y-4">
            <Alert type="info">
              বকেয়া আছে এমন {dueRows.length} জন শিক্ষার্থীর অভিভাবককে SMS যাবে। লেখায় এগুলো বসাতে পারেন:{' '}
              <span className="font-mono text-xs">
                {'{student_name}'} {'{class_name}'} {'{section_name}'} {'{roll_no}'} {'{due_amount}'}{' '}
                {'{school_name}'} {'{date}'}
              </span>
            </Alert>
            <p className="text-xs text-muted">
              প্রতি মাসের নির্দিষ্ট তারিখে নিজে থেকেই পাঠাতে SMS সেটিংস পাতায় “বকেয়া ফি অটো রিমাইন্ডার” চালু করুন।
            </p>
            {smsError && <Alert>{smsError}</Alert>}
            {smsResult && (
              <Alert type="success">
                মোট {smsResult.total} জনের মধ্যে পাঠানো হয়েছে {smsResult.sent} টি, ব্যর্থ {smsResult.failed} টি,
                ফোন বা অভিভাবক না থাকায় বাদ {smsResult.skipped} টি।
                {smsResult.demo ? ' (ডেমো মোড: আসল SMS পাঠানো হয়নি, শুধু লগ হয়েছে।)' : ''}
              </Alert>
            )}
            <div>
              <label htmlFor="due-sms-message" className="mb-1.5 block text-[13px] font-semibold text-primary">
                এসএমএস-এর লেখা
              </label>
              <textarea
                id="due-sms-message"
                rows={5}
                maxLength={500}
                value={smsMessage}
                onChange={(event) => setSmsMessage(event.target.value)}
                className="w-full rounded-[7px] border border-hairline bg-surface px-3 py-2 text-sm text-primary outline-none focus:border-[var(--accent)] focus-ring"
              />
              <p className="mt-1 text-xs text-muted">
                {smsMessage.length}/৫০০ অক্ষর — প্রতিটি শিক্ষার্থীর নাম, শ্রেণি ও বকেয়া বসে আলাদা বার্তা হবে।
              </p>
            </div>
            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setSmsOpen(false)} disabled={smsBusy}>
                বন্ধ করুন
              </Button>
              <Button onClick={handleSendSms} disabled={smsBusy || dueRows.length === 0}>
                {smsBusy ? 'পাঠানো হচ্ছে...' : 'SMS পাঠান'}
              </Button>
            </div>
          </div>
        </Modal>
      )}
    </>
  )
}
