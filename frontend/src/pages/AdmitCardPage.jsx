import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import AdmitCard from '../components/print/AdmitCard.jsx'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useExamPicker } from '../hooks/useExamPicker.js'
import { useQuery } from '../hooks/useQuery.js'

export default function AdmitCardPage() {
  const { examId: paramExamId } = useParams()
  const { examId, exams, selectedExamId, setSelectedExamId, examsLoading, hasParam } = useExamPicker(paramExamId)
  const [params] = useSearchParams()
  const sectionId = params.get('sectionId')
  const studentId = params.get('studentId')

  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [hideWithDues, setHideWithDues] = useState(false)

  const institutions = useQuery('/api/institutions')
  const queryParams = new URLSearchParams({ docType: 'ADMIT_CARD' })
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)
  if (selectedTemplateId) queryParams.set('templateId', selectedTemplateId)

  const bundle = useQuery(examId ? `/api/documents/exams/${examId}/admit-bundle?${queryParams.toString()}` : null)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=ADMIT_CARD` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)

  const allStudents = bundle.data?.students ?? []
  const dueCount = allStudents.filter((s) => Number(s.outstandingDue || 0) > 0).length
  const filteredStudents = (
    studentId ? allStudents.filter((s) => String(s.studentId) === studentId) : allStudents
  )
    .filter((s) => !hideWithDues || Number(s.outstandingDue || 0) <= 0)
    .slice()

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
          {(institutions.data ?? []).map((inst) => (
            <option key={inst.id} value={String(inst.id)} className="bg-surface text-primary">
              {inst.name} ({inst.code})
            </option>
          ))}
        </select>
      </label>

      <label className="flex items-center gap-2">
        <span className="font-semibold text-primary">টেমপ্লেট:</span>
        <select
          value={selectedTemplateId || (bundle.data?.template?.id ? String(bundle.data.template.id) : '')}
          onChange={(e) => setSelectedTemplateId(e.target.value)}
          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
        >
          {(templates.data ?? []).map((tpl) => (
            <option key={tpl.id} value={String(tpl.id)} className="bg-surface text-primary">
              {tpl.name}
            </option>
          ))}
        </select>
      </label>

      {dueCount > 0 && (
        <label className="flex items-center gap-2 cursor-pointer">
          <input
            type="checkbox"
            checked={hideWithDues}
            onChange={(e) => setHideWithDues(e.target.checked)}
            className="h-4 w-4 rounded border-hairline accent-[var(--accent-solid)]"
          />
          <span className="font-semibold text-primary">
            বকেয়া থাকলে বাদ দিন ({dueCount} জন)
          </span>
        </label>
      )}
    </div>
  )

  return (
    <PrintFrame
      title="পরীক্ষার প্রবেশপত্র (Admit Card)"
      hint={
        filteredStudents.length > 0
          ? `মোট ${filteredStudents.length} জন শিক্ষার্থীর প্রবেশপত্র তৈরি হয়েছে। প্রতি পাতায় ২টি করে প্রবেশপত্র ছাপা হবে।`
          : undefined
      }
      backTo={hasParam ? `/exams/${examId}` : '/exams'}
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[210mm] px-4 print:max-w-none print:px-0">
        {!examId && !examsLoading ? (
          <Card>
            <EmptyState>কোনো পরীক্ষা পাওয়া যায়নি। আগে &ldquo;পরীক্ষা ও ফল&rdquo; পাতা থেকে একটি পরীক্ষা তৈরি করুন।</EmptyState>
          </Card>
        ) : (
        <LoadState loading={examsLoading || bundle.loading} error={bundle.error}>
          {bundle.data && (
            <>
              {filteredStudents.length === 0 ? (
                <Card>
                  <EmptyState>কোনো শিক্ষার্থী পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <div className="space-y-4 print:space-y-0">
                  {filteredStudents.map((st) => (
                    <AdmitCard
                      key={st.enrollmentId}
                      institution={bundle.data.institution}
                      exam={bundle.data.exam}
                      student={st}
                      subjects={bundle.data.subjects}
                      template={bundle.data.template}
                      assets={assets}
                    />
                  ))}
                </div>
              )}
            </>
          )}
        </LoadState>
        )}
      </div>
    </PrintFrame>
  )
}
