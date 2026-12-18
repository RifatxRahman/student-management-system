import { useState } from 'react'
import { useSearchParams } from 'react-router'
import CombinedMarksheet from '../components/print/CombinedMarksheet.jsx'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function CombinedMarksheetPage() {
  const [params] = useSearchParams()
  const sessions = useQuery('/api/lookups/sessions')
  const classes = useQuery('/api/lookups/classes')
  const institutions = useQuery('/api/institutions')

  const [sessionId, setSessionId] = useState(params.get('sessionId') || '')
  const [classId, setClassId] = useState(params.get('classId') || '')
  const [sectionId, setSectionId] = useState(params.get('sectionId') || '')
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')

  const activeSessionId = sessionId || String(sessions.data?.find((s) => s.active)?.id || '')
  const activeClassId = classId || String(classes.data?.find((c) => c.active)?.id || '')

  const sections = useQuery(activeClassId ? `/api/lookups/classes/${activeClassId}/sections` : null)

  const q = new URLSearchParams()
  if (activeSessionId) q.set('sessionId', activeSessionId)
  if (activeClassId) q.set('classId', activeClassId)
  if (sectionId) q.set('sectionId', sectionId)
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const bundle = useQuery(
    activeSessionId && activeClassId ? `/api/documents/combined-marksheet?${q.toString()}` : null,
  )

  const activeInstId = institutionId || String(bundle.data?.institution?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=COMBINED_MARKSHEET` : null,
  )
  const assets = useInstitutionAssets(bundle.data?.institution)

  const students = bundle.data?.students ?? []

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
      title="কম্বাইন্ড / Grand Final মার্কশিট"
      orientation="landscape"
      hint="একই সেশনের সব প্রকাশিত পরীক্ষা (যেমন Half Yearly + Final) সমন্বয় করে Grand Final মার্কশিট প্রিন্ট করুন।"
      backTo="/exams"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[297mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={sessions.loading || classes.loading || bundle.loading} error={bundle.error}>
          {bundle.data && (
            <>
              {students.length === 0 ? (
                <Card>
                  <EmptyState>
                    এই সেশন ও ক্লাসে সমন্বিত ফলাফল দেখানোর জন্য কোনো প্রকাশিত পরীক্ষা পাওয়া যায়নি।
                  </EmptyState>
                </Card>
              ) : (
                students.map((st) => (
                  <CombinedMarksheet
                    key={st.enrollmentId}
                    institution={bundle.data.institution}
                    sessionName={bundle.data.sessionName}
                    className={bundle.data.className}
                    exams={bundle.data.exams}
                    gradeScale={bundle.data.gradeScale}
                    student={st}
                    template={bundle.data.template}
                    assets={assets}
                  />
                ))
              )}
            </>
          )}
        </LoadState>
      </div>
    </PrintFrame>
  )
}
