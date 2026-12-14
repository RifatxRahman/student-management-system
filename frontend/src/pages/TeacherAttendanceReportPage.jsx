import { useState } from 'react'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { parseTemplateConfig, useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, plain, toBanglaDigits } from '../utils/format.js'

const DEFAULT_CFG = {
  language: 'EN',
  accentColor: '#0E7490',
  titleText: 'Teacher Attendance Report Details',
  showLogo: true,
  showDigitalSignature: true,
  leftSignatureLabel: 'Office Assistant',
  rightSignatureLabel: 'Principal / Headmaster',
}

export default function TeacherAttendanceReportPage() {
  const [monthValue, setMonthValue] = useState(() => new Date().toISOString().slice(0, 7))
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')

  const [yr, mo] = monthValue.split('-').map(Number)
  const institutions = useQuery('/api/institutions')

  const q = new URLSearchParams({ year: String(yr), month: String(mo) })
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const report = useQuery(`/api/documents/teacher-attendance-report?${q.toString()}`)

  const activeInstId = institutionId || String(report.data?.institution?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=TEACHER_ATTENDANCE_REPORT` : null,
  )

  const inst = report.data?.institution
  const assets = useInstitutionAssets(inst)
  const cfg = parseTemplateConfig(report.data?.template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const fmtNum = (v, minD, maxD) => (isEn ? plain(v, minD, maxD) : bnNumber(v, minD, maxD))
  const fmtDigits = (v) => (isEn ? String(v ?? '') : toBanglaDigits(v ?? ''))

  const monthTitle = new Date(yr, mo - 1, 1).toLocaleString(isEn ? 'en-US' : 'bn-BD', {
    month: 'long',
    year: 'numeric',
  })

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-3 text-xs">
      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">মাস:</span>
        <input
          type="month"
          value={monthValue}
          onChange={(e) => setMonthValue(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        />
      </label>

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
    </div>
  )

  return (
    <PrintFrame
      title="শিক্ষক মাসিক হাজিরা রিপোর্ট"
      orientation="landscape"
      hint="Working Days, Day OFF, Present, Absent, Leave, Late, Early Out ও Total Payable Days।"
      backTo="/teacher-attendance"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[297mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={report.loading} error={report.error}>
          {report.data && inst && (
            <div className="bg-white p-6 text-gray-900 shadow print:p-0 print:shadow-none">
              <header className="flex items-center justify-center gap-4 pb-4 text-center">
                {cfg.showLogo && assets.logo && (
                  <img src={assets.logo} alt="" className="h-16 w-16 object-contain" />
                )}
                <div>
                  <h2 className="text-xl font-bold uppercase">{isEn && inst.nameEn ? inst.nameEn : inst.name}</h2>
                  {(inst.address || inst.addressEn) && (
                    <p className="text-xs text-gray-600">{isEn && inst.addressEn ? inst.addressEn : inst.address}</p>
                  )}
                  <h3 className="mt-1 text-base font-bold text-gray-900">
                    {cfg.titleText || 'Teacher Attendance Report Details'}
                  </h3>
                  <p style={{ color: cfg.accentColor || '#0E7490' }} className="text-xs font-semibold">
                    {isEn ? 'Date:' : 'মাস:'} ({monthTitle})
                  </p>
                </div>
              </header>

              {(report.data.rows || []).length === 0 ? (
                <Card>
                  <EmptyState>কোনো সক্রিয় শিক্ষক পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <table className="w-full border-collapse text-xs">
                  <thead>
                    <tr className="border-b-2 border-gray-400 text-gray-700 font-semibold">
                      <th className="py-2 px-2 text-center">SL.</th>
                      <th className="py-2 px-2 text-left">Reg ID</th>
                      <th className="py-2 px-2 text-left">Name</th>
                      <th className="py-2 px-2 text-center">Working Days</th>
                      <th className="py-2 px-2 text-center">Day OFF</th>
                      <th className="py-2 px-2 text-center">Present</th>
                      <th className="py-2 px-2 text-center">Absent</th>
                      <th className="py-2 px-2 text-center">Leave</th>
                      <th className="py-2 px-2 text-center">Late</th>
                      <th className="py-2 px-2 text-center">Early Out</th>
                      <th className="py-2 px-2 text-center">Total Payable Days</th>
                      <th className="py-2 px-2 text-right">Present (%)</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-200">
                    {report.data.rows.map((r, idx) => (
                      <tr key={r.teacherId}>
                        <td className="py-1.5 px-2 text-center tabular-nums">{idx + 1}</td>
                        <td className="py-1.5 px-2 font-mono tabular-nums">{fmtDigits(r.employeeId)}</td>
                        <td className="py-1.5 px-2 font-medium">
                          {r.teacherName}
                          {r.designation && <span className="ml-1.5 text-[10px] text-gray-500">({r.designation})</span>}
                        </td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.workingDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.dayOffDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.presentDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.absentDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.leaveDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.lateDays)}</td>
                        <td className="py-1.5 px-2 text-center tabular-nums">{fmtNum(r.earlyOutDays)}</td>
                        <td className="py-1.5 px-2 text-center font-semibold tabular-nums">{fmtNum(r.payableDays)}</td>
                        <td className="py-1.5 px-2 text-right font-semibold tabular-nums">
                          {fmtNum(r.attendancePercentage, 0, 2)}%
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}

              <footer className="mt-12 flex items-end justify-between px-8 text-xs">
                <div className="w-44 border-t border-gray-600 pt-1.5 text-center">{cfg.leftSignatureLabel}</div>
                <div className="flex flex-col items-center">
                  {cfg.showDigitalSignature && assets.signature && (
                    <img src={assets.signature} alt="" className="mb-1 h-8 object-contain" />
                  )}
                  <div className="w-48 border-t border-gray-600 pt-1.5 text-center">{cfg.rightSignatureLabel}</div>
                </div>
              </footer>
            </div>
          )}
        </LoadState>
      </div>
    </PrintFrame>
  )
}
