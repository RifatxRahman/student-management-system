import { useState } from 'react'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { parseTemplateConfig, useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { EXAM_TYPE_OPTIONS, bnNumber, plain, toBanglaDigits } from '../utils/format.js'

const DEFAULT_CFG = {
  language: 'EN',
  accentColor: '#1F9D55',
  titleText: 'Result Summary',
  showLogo: true,
  leftSignatureLabel: 'Exam Controller',
  rightSignatureLabel: 'Principal / Headmaster',
}

export default function ResultSummaryPage() {
  const sessions = useQuery('/api/lookups/sessions')
  const institutions = useQuery('/api/institutions')

  const [sessionId, setSessionId] = useState('')
  const [examType, setExamType] = useState('')
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')

  const activeSessionId = sessionId || String(sessions.data?.find((s) => s.active)?.id || '')

  const q = new URLSearchParams()
  if (activeSessionId) q.set('sessionId', activeSessionId)
  if (examType) q.set('examType', examType)
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const summary = useQuery(activeSessionId ? `/api/documents/result-summary?${q.toString()}` : null)

  const activeInstId = institutionId || String(summary.data?.institution?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=RESULT_SUMMARY` : null,
  )

  const inst = summary.data?.institution
  const assets = useInstitutionAssets(inst)
  const cfg = parseTemplateConfig(summary.data?.template, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#1F9D55'
  const fmtNum = (v) => (v === 0 ? '—' : isEn ? plain(v) : bnNumber(v))
  const fmtDigits = (v) => (isEn ? String(v ?? '') : toBanglaDigits(v ?? ''))

  const rows = summary.data?.rows ?? []
  const totals = summary.data?.totals
  const gradeCols = summary.data?.gradeColumns ?? []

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
        <span className="font-semibold text-primary">পরীক্ষার ধরন:</span>
        <select
          value={examType}
          onChange={(e) => setExamType(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          <option value="" className="bg-surface text-primary">সকল প্রকাশিত পরীক্ষা</option>
          {EXAM_TYPE_OPTIONS.map((opt) => (
            <option key={opt.value} value={opt.value} className="bg-surface text-primary">
              {opt.label}
            </option>
          ))}
        </select>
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
          value={templateId || (summary.data?.template?.id ? String(summary.data.template.id) : '')}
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
      title="ফলাফল সামারি (Class-wise Boys/Girls Grade Matrix)"
      orientation="landscape"
      hint="সব ক্লাসের মোট পরীক্ষার্থী, উপস্থিতি ও গ্রেড (A+ থেকে F) অনুসারে ছাত্র-ছাত্রীর সংখ্যা।"
      backTo="/exams"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[297mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={sessions.loading || summary.loading} error={summary.error}>
          {summary.data && inst && (
            <div className="bg-white p-6 text-gray-900 shadow print:p-0 print:shadow-none">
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
                    className="mt-1.5 inline-block rounded px-5 py-0.5 text-xs font-bold text-white"
                  >
                    {cfg.titleText || 'Result Summary'}
                  </span>
                </div>
              </header>

              <table className="mx-auto mb-3 w-full max-w-lg border-collapse text-center text-xs">
                <thead>
                  <tr className="bg-gray-100 font-semibold">
                    <th className="border border-gray-500 px-2 py-1">Shift</th>
                    <th className="border border-gray-500 px-2 py-1">Medium</th>
                    <th className="border border-gray-500 px-2 py-1">Exam</th>
                    <th className="border border-gray-500 px-2 py-1">Year</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td className="border border-gray-500 px-2 py-1">{inst.defaultShift || '—'}</td>
                    <td className="border border-gray-500 px-2 py-1">{inst.defaultMedium || '—'}</td>
                    <td className="border border-gray-500 px-2 py-1">{summary.data.examLabel}</td>
                    <td className="border border-gray-500 px-2 py-1 tabular-nums">{fmtDigits(summary.data.sessionName)}</td>
                  </tr>
                </tbody>
              </table>

              {rows.length === 0 ? (
                <Card>
                  <EmptyState>কোনো ক্লাস বা প্রকাশিত ফলাফল পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <table className="w-full border-collapse text-center text-[10px]">
                  <thead>
                    <tr className="bg-gray-100 font-bold">
                      <th rowSpan={2} className="border border-gray-500 px-2 py-1 text-left">Class</th>
                      <th colSpan={3} className="border border-gray-500 px-1 py-0.5">Total</th>
                      <th colSpan={3} className="border border-gray-500 px-1 py-0.5">Present</th>
                      <th colSpan={3} className="border border-gray-500 px-1 py-0.5">Absent</th>
                      {gradeCols.map((g) => (
                        <th key={g} colSpan={3} className="border border-gray-500 px-1 py-0.5">{g}</th>
                      ))}
                    </tr>
                    <tr className="bg-gray-50 text-[9px]">
                      {Array.from({ length: 3 + gradeCols.length }).map((_, idx) => (
                        <SubGenderHeaders key={idx} />
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((r) => (
                      <tr key={r.classId}>
                        <td className="border border-gray-500 px-2 py-1 text-left font-semibold">{r.className}</td>
                        <GenderCells gc={r.enrolled} fmtNum={fmtNum} />
                        <GenderCells gc={r.present} fmtNum={fmtNum} />
                        <GenderCells gc={r.absent} fmtNum={fmtNum} />
                        {gradeCols.map((g) => (
                          <GenderCells key={g} gc={r.grades?.[g]} fmtNum={fmtNum} />
                        ))}
                      </tr>
                    ))}
                    {totals && (
                      <tr className="bg-gray-100 font-bold">
                        <td className="border border-gray-500 px-2 py-1 text-left">{totals.className}</td>
                        <GenderCells gc={totals.enrolled} fmtNum={fmtNum} />
                        <GenderCells gc={totals.present} fmtNum={fmtNum} />
                        <GenderCells gc={totals.absent} fmtNum={fmtNum} />
                        {gradeCols.map((g) => (
                          <GenderCells key={g} gc={totals.grades?.[g]} fmtNum={fmtNum} />
                        ))}
                      </tr>
                    )}
                  </tbody>
                </table>
              )}

              <footer className="mt-10 flex items-end justify-between px-8 text-xs">
                <div className="border-t border-gray-700 pt-1.5 w-44 text-center">{cfg.leftSignatureLabel}</div>
                <div className="flex flex-col items-center">
                  {assets.signature && (
                    <img src={assets.signature} alt="" className="mb-1 h-8 object-contain" />
                  )}
                  <div className="border-t border-gray-700 pt-1.5 w-48 text-center">{cfg.rightSignatureLabel}</div>
                </div>
              </footer>
            </div>
          )}
        </LoadState>
      </div>
    </PrintFrame>
  )
}

function SubGenderHeaders() {
  return (
    <>
      <th className="border border-gray-500 px-1 py-0.5">A</th>
      <th className="border border-gray-500 px-1 py-0.5">Boys</th>
      <th className="border border-gray-500 px-1 py-0.5">Girl</th>
    </>
  )
}

function GenderCells({ gc, fmtNum }) {
  return (
    <>
      <td className="border border-gray-500 px-1 py-1 tabular-nums">{fmtNum(gc?.total ?? 0)}</td>
      <td className="border border-gray-500 px-1 py-1 tabular-nums">{fmtNum(gc?.boys ?? 0)}</td>
      <td className="border border-gray-500 px-1 py-1 tabular-nums">{fmtNum(gc?.girls ?? 0)}</td>
    </>
  )
}
