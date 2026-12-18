import { useState } from 'react'
import { useSearchParams } from 'react-router'
import PrintFrame from '../components/print/PrintFrame.jsx'
import StudentIdCardPrint from '../components/print/StudentIdCardPrint.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState, SelectField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function StudentIdCardsPage() {
  const [params] = useSearchParams()
  const studentId = params.get('studentId') || ''
  const [sessionId, setSessionId] = useState(params.get('sessionId') || '')
  const [classId, setClassId] = useState(params.get('classId') || '')
  const [sectionId, setSectionId] = useState(params.get('sectionId') || '')
  const [selectedInstitutionId, setSelectedInstitutionId] = useState(params.get('institutionId') || '')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [cardsPerPage, setCardsPerPage] = useState(8)

  const sessions = useQuery('/api/lookups/sessions')
  const classes = useQuery('/api/lookups/classes')
  const sections = useQuery(classId ? `/api/lookups/classes/${classId}/sections` : null)
  const institutions = useQuery('/api/institutions')

  const effectiveSessionId = studentId ? sessionId : sessionId || (sessions.data?.[0]?.id ? String(sessions.data[0].id) : '')
  const effectiveClassId = studentId ? classId : classId || (classes.data?.[0]?.id ? String(classes.data[0].id) : '')

  const queryParams = new URLSearchParams()
  if (studentId) queryParams.set('studentId', studentId)
  if (effectiveSessionId) queryParams.set('sessionId', effectiveSessionId)
  if (effectiveClassId) queryParams.set('classId', effectiveClassId)
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)
  if (selectedTemplateId) queryParams.set('templateId', selectedTemplateId)

  const canFetch = Boolean(studentId || (effectiveSessionId && effectiveClassId))
  const bundle = useQuery(canFetch ? `/api/documents/id-cards?${queryParams.toString()}` : null)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=STUDENT_ID_CARD` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)
  const students = bundle.data?.students ?? []

  const pages = []
  for (let i = 0; i < students.length; i += cardsPerPage) {
    pages.push(students.slice(i, i + cardsPerPage))
  }

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-3 text-xs">
      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">সেশন:</span>
        <select
          value={effectiveSessionId}
          onChange={(e) => setSessionId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
        >
          {(sessions.data ?? []).map((s) => (
            <option key={s.id} value={String(s.id)} className="bg-surface text-primary">
              {s.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">শ্রেণি:</span>
        <select
          value={effectiveClassId}
          onChange={(e) => {
            setClassId(e.target.value)
            setSectionId('')
          }}
          className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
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
          className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
        >
          <option value="" className="bg-surface text-primary">সব সেকশন</option>
          {(sections.data ?? []).map((sec) => (
            <option key={sec.id} value={String(sec.id)} className="bg-surface text-primary">
              {sec.name}
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">প্রতি পাতায়:</span>
        <select
          value={cardsPerPage}
          onChange={(e) => setCardsPerPage(Number(e.target.value))}
          className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
        >
          <option value={8} className="bg-surface text-primary">৮টি (২×৪)</option>
          <option value={10} className="bg-surface text-primary">১০টি (২×৫)</option>
        </select>
      </label>

      <label className="flex items-center gap-1.5">
        <span className="font-semibold text-primary">স্কুল / ব্রাঞ্চ:</span>
        <select
          value={activeInstId}
          onChange={(e) => {
            setSelectedInstitutionId(e.target.value)
            setSelectedTemplateId('')
          }}
          className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
        >
          {(institutions.data ?? []).map((inst) => (
            <option key={inst.id} value={String(inst.id)} className="bg-surface text-primary">
              {inst.name}
            </option>
          ))}
        </select>
      </label>

      {(templates.data ?? []).length > 0 && (
        <label className="flex items-center gap-1.5">
          <span className="font-semibold text-primary">টেমপ্লেট:</span>
          <select
            value={selectedTemplateId}
            onChange={(e) => setSelectedTemplateId(e.target.value)}
            className="rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary outline-none focus-ring"
          >
            <option value="" className="bg-surface text-primary">ডিফল্ট টেমপ্লেট</option>
            {(templates.data ?? []).map((t) => (
              <option key={t.id} value={String(t.id)} className="bg-surface text-primary">
                {t.name}
              </option>
            ))}
          </select>
        </label>
      )}
    </div>
  )

  return (
    <PrintFrame
      title={`শিক্ষার্থী আইডি কার্ড (${students.length} জন)`}
      backTo="/reports"
      backLabel="রিপোর্ট সেন্টার"
      toolbarExtra={toolbarExtra}
    >
      {!canFetch ? (
        <Card className="mx-auto max-w-lg p-6">
          <SelectField label="সেশন" value={effectiveSessionId} onChange={(e) => setSessionId(e.target.value)}>
            <option value="">বাছুন</option>
          </SelectField>
        </Card>
      ) : (
        <LoadState loading={bundle.loading} error={bundle.error}>
          {students.length === 0 ? (
            <EmptyState title="কোনো শিক্ষার্থী পাওয়া যায়নি" hint="অন্য শ্রেণি বা সেকশন বাছাই করুন" />
          ) : (
            <div className="space-y-6">
              {pages.map((group, idx) => (
                <div
                  key={idx}
                  className="mx-auto bg-white p-[10mm] shadow-sm print:shadow-none print:break-after-page last:print:break-after-auto"
                  style={{ width: '210mm', minHeight: '297mm' }}
                >
                  <div className="grid grid-cols-2 gap-3.5">
                    {group.map((st) => (
                      <StudentIdCardPrint
                        key={st.enrollmentId}
                        institution={bundle.data.institution}
                        sessionName={bundle.data.sessionName}
                        student={st}
                        template={bundle.data.template}
                        assets={assets}
                      />
                    ))}
                  </div>
                </div>
              ))}
            </div>
          )}
        </LoadState>
      )}
    </PrintFrame>
  )
}
