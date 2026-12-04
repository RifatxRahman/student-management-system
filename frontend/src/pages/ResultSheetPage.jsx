import { useMemo, useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { parseTemplateConfig, useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useExamPicker } from '../hooks/useExamPicker.js'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, examTypeLabel, plain, toBanglaDigits } from '../utils/format.js'

const DEFAULT_CFG = {
  language: 'BN',
  borderStyle: 'clean',
  accentColor: '#212121',
  titleText: 'শ্রেণিভিত্তিক ফলাফল (Result Sheet)',
  showLogo: true,
  showRemarks: true,
  leftSignatureLabel: 'শ্রেণি শিক্ষকের স্বাক্ষর',
  centerSignatureLabel: 'পরীক্ষা নিয়ন্ত্রকের স্বাক্ষর',
  rightSignatureLabel: 'অধ্যক্ষের স্বাক্ষর',
}

// ঠিকানা: /exams/{পরীক্ষার নম্বর}/result-sheet?sectionId=.. অথবা /exams/tabulation
export default function ResultSheetPage() {
  const { examId: paramExamId } = useParams()
  const { examId, exams, selectedExamId, setSelectedExamId, examsLoading, hasParam } = useExamPicker(paramExamId, {
    preferPublished: true,
  })
  const [params] = useSearchParams()
  const sectionId = params.get('sectionId')

  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [sortBy, setSortBy] = useState('ROLL') // 'ROLL' | 'MERIT'
  const [showComponents, setShowComponents] = useState(false)

  const institutions = useQuery('/api/institutions')
  const queryParams = new URLSearchParams()
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)

  const exam = useQuery(examId ? `/api/exams/${examId}` : null)
  const bundle = useQuery(examId ? `/api/documents/exams/${examId}/marksheet-bundle?${queryParams.toString()}` : null)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=RESULT_SHEET` : null,
  )
  const tplList = templates.data ?? []
  const activeTemplate =
    tplList.find((t) => String(t.id) === selectedTemplateId) ||
    tplList.find((t) => t.defaultTemplate) ||
    tplList[0] ||
    null

  const cfg = parseTemplateConfig(activeTemplate, DEFAULT_CFG)
  const isEn = cfg.language === 'EN'
  const accent = cfg.accentColor || '#212121'
  const fmtNum = (val, minDec, maxDec) => (isEn ? plain(val, minDec, maxDec) : bnNumber(val, minDec, maxDec))
  const fmtDigits = (val) => (isEn ? String(val ?? '') : toBanglaDigits(val ?? ''))

  const assets = useInstitutionAssets(bundle.data?.institution)
  const loading = exam.loading || bundle.loading
  const error = exam.error || bundle.error

  const rows = useMemo(() => {
    const raw = bundle.data?.rows ?? []
    if (sortBy === 'MERIT') {
      return raw.slice().sort((a, b) => {
        if (a.passed !== b.passed) return a.passed ? -1 : 1
        const posA = sectionId ? a.positionInSection : a.positionInClass
        const posB = sectionId ? b.positionInSection : b.positionInClass
        if (posA != null && posB != null && posA !== posB) return posA - posB
        return a.rollNumber - b.rollNumber
      })
    }
    return raw
  }, [bundle.data?.rows, sectionId, sortBy])
  const hasAnyComponents = useMemo(
    () => (exam.data?.subjects ?? []).some((s) => s.hasComponents),
    [exam.data?.subjects],
  )
  const inst = bundle.data?.institution
  const examData = exam.data?.exam

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-4 text-xs">
      {!hasParam && (
        <label className="flex items-center gap-2">
          <span className="font-semibold text-primary">পরীক্ষা:</span>
          <select
            value={selectedExamId}
            onChange={(e) => setSelectedExamId(e.target.value)}
            className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
          >
            {exams.map((ex) => (
              <option key={ex.id} value={String(ex.id)} className="bg-surface text-primary">
                {ex.name} ({ex.className} · {ex.sessionName})
              </option>
            ))}
          </select>
        </label>
      )}
      <label className="flex items-center gap-2">
        <span className="font-semibold text-primary">স্কুল / ব্রাঞ্চ:</span>
        <select
          value={activeInstId}
          onChange={(e) => {
            setSelectedInstitutionId(e.target.value)
            setSelectedTemplateId('')
          }}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(institutions.data ?? []).map((i) => (
            <option key={i.id} value={String(i.id)} className="bg-surface text-primary">
              {i.name} ({i.code})
            </option>
          ))}
        </select>
      </label>
      <label className="flex items-center gap-2">
        <span className="font-semibold text-primary">টেমপ্লেট:</span>
        <select
          value={activeTemplate ? String(activeTemplate.id) : ''}
          onChange={(e) => setSelectedTemplateId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {tplList.map((tpl) => (
            <option key={tpl.id} value={String(tpl.id)} className="bg-surface text-primary">
              {tpl.name}
            </option>
          ))}
        </select>
      </label>
      <label className="flex items-center gap-2">
        <span className="font-semibold text-primary">ক্রম:</span>
        <select
          value={sortBy}
          onChange={(e) => setSortBy(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          <option value="ROLL" className="bg-surface text-primary">রোল অনুযায়ী</option>
          <option value="MERIT" className="bg-surface text-primary">মেধাক্রম অনুযায়ী</option>
        </select>
      </label>
      {hasAnyComponents && (
        <label className="flex items-center gap-1.5 cursor-pointer">
          <input
            type="checkbox"
            checked={showComponents}
            onChange={(e) => setShowComponents(e.target.checked)}
          />
          <span className="font-semibold text-primary">CQ/MCQ বিস্তারিত (Tabulation)</span>
        </label>
      )}
    </div>
  )

  return (
    <PrintFrame
      title="রেজাল্ট শিট (Class Wise Result)"
      orientation="landscape"
      hint="প্রিন্টে পাতা আড়াআড়ি (Landscape) হবে।"
      backTo={hasParam ? `/exams/${examId}/results` : '/exams'}
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[297mm] px-4 print:max-w-none print:px-0">
        {!examId && !examsLoading ? (
          <Card>
            <EmptyState>কোনো পরীক্ষা পাওয়া যায়নি।</EmptyState>
          </Card>
        ) : (
        <LoadState loading={examsLoading || loading} error={error}>
          {examData && inst && bundle.data && (
            <div className="bg-white p-6 text-gray-900 shadow print:p-0 print:shadow-none">
              <header className="flex items-center justify-center gap-3 border-b-2 border-gray-800 pb-2 text-center">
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
                    className="mt-1 inline-block rounded px-4 py-0.5 text-xs font-bold text-white"
                  >
                    {cfg.titleText || 'Class Wise Result'}
                  </span>
                </div>
              </header>

              {/* মেটা বার (PDF Page 3 এর মতো) */}
              <table className="mt-2 w-full border-collapse text-center text-[11px]">
                <thead>
                  <tr className="bg-gray-100 font-semibold">
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Shift' : 'শিফট'}</th>
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Medium' : 'মাধ্যম'}</th>
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Class' : 'শ্রেণি'}</th>
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Section' : 'শাখা'}</th>
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Exam' : 'পরীক্ষা'}</th>
                    <th className="border border-gray-400 px-2 py-1">{isEn ? 'Session' : 'শিক্ষাবর্ষ'}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td className="border border-gray-400 px-2 py-1">{rows[0]?.shift || inst.defaultShift || '—'}</td>
                    <td className="border border-gray-400 px-2 py-1">{rows[0]?.medium || inst.defaultMedium || '—'}</td>
                    <td className="border border-gray-400 px-2 py-1">{examData.className}</td>
                    <td className="border border-gray-400 px-2 py-1">
                      {sectionId && rows.length > 0 ? rows[0].sectionName : isEn ? 'All' : 'সব'}
                    </td>
                    <td className="border border-gray-400 px-2 py-1">
                      {examData.name} ({isEn ? examData.type : examTypeLabel(examData.type)})
                    </td>
                    <td className="border border-gray-400 px-2 py-1 tabular-nums">{fmtDigits(examData.sessionName)}</td>
                  </tr>
                </tbody>
              </table>

              {rows.length === 0 ? (
                <Card className="mt-4">
                  <EmptyState>কোনো ফল পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <table className="mt-3 w-full border-collapse text-[11px]">
                  <thead>
                    <tr className="bg-gray-100">
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Sec' : 'শাখা'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Roll' : 'রোল'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'ID' : 'আইডি'}</th>
                      <th className="border border-gray-500 px-1.5 py-1 text-left">{isEn ? 'Name' : 'নাম'}</th>
                      {exam.data.subjects.map((es) => (
                        <th key={es.id} className="border border-gray-500 px-1.5 py-1">
                          {es.subjectName}
                          <br />
                          <span className="font-normal">({fmtNum(es.fullMarks)})</span>
                        </th>
                      ))}
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Total' : 'মোট'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">GPA</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Grade' : 'গ্রেড'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Status' : 'ফল'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Merit (Cls)' : 'শ্রেণিতে'}</th>
                      <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Merit (Sec)' : 'শাখায়'}</th>
                      {cfg.showRemarks && (
                        <th className="border border-gray-500 px-1.5 py-1">{isEn ? 'Remarks' : 'মন্তব্য'}</th>
                      )}
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((row) => (
                      <tr key={row.enrollmentId}>
                        <td className="border border-gray-500 px-1.5 py-1 text-center">{row.sectionName}</td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">
                          {fmtNum(row.rollNumber)}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 font-mono tabular-nums">
                          {fmtDigits(row.studentCode)}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 font-medium">{row.studentName}</td>
                        {exam.data.subjects.map((es) => {
                          const s = row.subjects.find((x) => x.examSubjectId === es.id)
                          let text = '—'
                          if (s) {
                            if (s.absent) {
                              text = isEn ? 'Abs' : 'অনু.'
                            } else if (showComponents && es.hasComponents) {
                              const parts = []
                              if (s.cqMarks != null) parts.push(`CQ:${fmtNum(s.cqMarks)}`)
                              if (s.mcqMarks != null) parts.push(`MCQ:${fmtNum(s.mcqMarks)}`)
                              if (s.caMarks != null) parts.push(`CA:${fmtNum(s.caMarks)}`)
                              if (s.practicalMarks != null) parts.push(`PRC:${fmtNum(s.practicalMarks)}`)
                              text = `${fmtNum(s.marks)} (${s.grade})${s.passed ? '' : '*'}${parts.length ? ` [${parts.join(', ')}]` : ''}`
                            } else {
                              text = `${fmtNum(s.marks)} (${s.grade})${s.passed ? '' : '*'}`
                            }
                          }
                          return (
                            <td key={es.id} className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">
                              {text}
                            </td>
                          )
                        })}
                        <td className="border border-gray-500 px-1.5 py-1 text-center font-semibold tabular-nums">
                          {fmtNum(row.totalMarks)}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center font-semibold tabular-nums">
                          {fmtNum(row.gpa, 2, 2)}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center font-semibold">{row.grade}</td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center">
                          {row.passed ? (isEn ? 'Pass' : 'উত্তীর্ণ') : isEn ? 'Fail' : 'অনুত্তীর্ণ'}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">
                          {row.passed ? fmtNum(row.positionInClass) : '—'}
                        </td>
                        <td className="border border-gray-500 px-1.5 py-1 text-center tabular-nums">
                          {row.passed ? fmtNum(row.positionInSection) : '—'}
                        </td>
                        {cfg.showRemarks && <td className="border border-gray-500 px-1.5 py-1" />}
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}

              <p className="mt-2 text-[10px] text-gray-600">
                * ফেল করা বিষয়। অনু. = অনুপস্থিত। (—) = বিষয়টা নেওয়া হয়নি।
              </p>

              <footer className="mt-10 grid grid-cols-3 gap-6 text-center text-xs">
                <div className="border-t border-gray-700 pt-2">
                  {cfg.leftSignatureLabel || 'শ্রেণি শিক্ষকের স্বাক্ষর'}
                </div>
                <div className="border-t border-gray-700 pt-2">
                  {cfg.centerSignatureLabel || 'পরীক্ষা নিয়ন্ত্রকের স্বাক্ষর'}
                </div>
                <div className="border-t border-gray-700 pt-2">
                  {cfg.rightSignatureLabel || 'অধ্যক্ষের স্বাক্ষর'}
                </div>
              </footer>
            </div>
          )}
        </LoadState>
        )}
      </div>
    </PrintFrame>
  )
}
