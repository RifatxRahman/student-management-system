import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import Marksheet from '../components/print/Marksheet.jsx'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function MarksheetPage() {
  const { examId } = useParams()
  const [params] = useSearchParams()
  const sectionId = params.get('sectionId')
  const enrollmentId = params.get('enrollmentId')

  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [hideWithDues, setHideWithDues] = useState(false)

  const institutions = useQuery('/api/institutions')
  const queryParams = new URLSearchParams()
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)
  if (selectedTemplateId) queryParams.set('templateId', selectedTemplateId)

  const bundle = useQuery(`/api/documents/exams/${examId}/marksheet-bundle?${queryParams.toString()}`)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=MARKSHEET` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)

  const all = bundle.data?.rows ?? []
  const dueCount = all.filter((r) => Number(r.outstandingDue || 0) > 0).length
  const rows = (enrollmentId ? all.filter((r) => String(r.enrollmentId) === enrollmentId) : all)
    .filter((r) => !hideWithDues || Number(r.outstandingDue || 0) <= 0)
    .slice()
    .sort((a, b) => (a.sectionName || '').localeCompare(b.sectionName || '', 'bn') || a.rollNumber - b.rollNumber)

  const toolbarExtra = (
    <div className="flex flex-wrap items-center gap-4 text-xs">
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
      title="মার্কশিট (Academic Transcript)"
      hint={rows.length > 0 ? `${rows.length}টি মার্কশিট। প্রতিজন আলাদা পাতায় ছাপা হবে।` : undefined}
      backTo={`/exams/${examId}/results`}
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[210mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={bundle.loading} error={bundle.error}>
          {bundle.data && (
            <>
              {rows.length === 0 ? (
                <Card>
                  <EmptyState>কোনো ফল পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                rows.map((row) => (
                  <Marksheet
                    key={row.enrollmentId}
                    institution={bundle.data.institution}
                    exam={bundle.data.exam}
                    row={row}
                    gradeScale={bundle.data.gradeScale}
                    highestMarksBySubject={bundle.data.highestMarksBySubject}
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
