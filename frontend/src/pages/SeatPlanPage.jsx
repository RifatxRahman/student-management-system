import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import PrintFrame from '../components/print/PrintFrame.jsx'
import SeatPlanCard from '../components/print/SeatPlan.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Card, EmptyState, LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function SeatPlanPage() {
  const { examId } = useParams()
  const [params] = useSearchParams()
  const sectionId = params.get('sectionId')

  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [roomNumber, setRoomNumber] = useState('')

  const institutions = useQuery('/api/institutions')
  const queryParams = new URLSearchParams({ docType: 'SEAT_PLAN' })
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)
  if (selectedTemplateId) queryParams.set('templateId', selectedTemplateId)

  const bundle = useQuery(`/api/documents/exams/${examId}/admit-bundle?${queryParams.toString()}`)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=SEAT_PLAN` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)
  const students = bundle.data?.students ?? []

  // প্রতি পাতায় ১০টি (২ কলাম × ৫ সারি) করে ভাগ করা
  const pages = []
  for (let i = 0; i < students.length; i += 10) {
    pages.push(students.slice(i, i + 10))
  }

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

      <label className="flex items-center gap-2">
        <span className="font-semibold text-primary">কক্ষ নং (ঐচ্ছিক):</span>
        <input
          type="text"
          value={roomNumber}
          onChange={(e) => setRoomNumber(e.target.value)}
          placeholder="যেমন: ১০১"
          className="w-28 rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary placeholder:text-muted outline-none focus-ring"
        />
      </label>
    </div>
  )

  return (
    <PrintFrame
      title="পরীক্ষার আসন বিন্যাস (Seat Plan)"
      hint={
        students.length > 0
          ? `মোট ${students.length}টি সিট প্ল্যান কার্ড (${pages.length} পাতা, প্রতি পাতায় সর্বোচ্চ ১০টি)।`
          : undefined
      }
      backTo={`/exams/${examId}`}
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[210mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={bundle.loading} error={bundle.error}>
          {bundle.data && (
            <>
              {students.length === 0 ? (
                <Card>
                  <EmptyState>কোনো শিক্ষার্থী পাওয়া যায়নি।</EmptyState>
                </Card>
              ) : (
                <div className="space-y-6 print:space-y-0">
                  {pages.map((chunk, pageIndex) => (
                    <div
                      key={pageIndex}
                      className="grid grid-cols-2 gap-3 bg-white p-4 shadow print:break-after-page print:p-0 print:shadow-none print:last:break-after-auto"
                    >
                      {chunk.map((st) => (
                        <SeatPlanCard
                          key={st.enrollmentId}
                          institution={bundle.data.institution}
                          exam={bundle.data.exam}
                          student={st}
                          roomNumber={roomNumber}
                          template={bundle.data.template}
                          assets={assets}
                        />
                      ))}
                    </div>
                  ))}
                </div>
              )}
            </>
          )}
        </LoadState>
      </div>
    </PrintFrame>
  )
}
