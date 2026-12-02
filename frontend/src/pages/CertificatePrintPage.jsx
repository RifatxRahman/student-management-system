import { useState } from 'react'
import { useParams } from 'react-router'
import CertificatePrint from '../components/print/CertificatePrint.jsx'
import PrintFrame from '../components/print/PrintFrame.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { LoadState } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function CertificatePrintPage() {
  const { id } = useParams()
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')

  const institutions = useQuery('/api/institutions')
  const q = new URLSearchParams()
  if (institutionId) q.set('institutionId', institutionId)
  if (templateId) q.set('templateId', templateId)

  const bundle = useQuery(`/api/certificates/${id}?${q.toString()}`)

  const activeInstId = institutionId || String(bundle.data?.institution?.id || '')
  const docType = bundle.data?.certificate?.certificateType
  const templates = useQuery(
    activeInstId && docType ? `/api/document-templates?institutionId=${activeInstId}&docType=${docType}` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)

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
      title={bundle.data ? `${bundle.data.certificate.certificateTypeLabel} — ${bundle.data.certificate.serialNumber}` : 'সার্টিফিকেট প্রিন্ট'}
      hint="প্রিন্ট বা PDF সেভ করার আগে উপর থেকে ব্রাঞ্চ বা টেমপ্লেট পরিবর্তন করতে পারবেন।"
      backTo="/certificates"
      toolbarExtra={toolbarExtra}
    >
      <div className="mx-auto max-w-[210mm] px-4 print:max-w-none print:px-0">
        <LoadState loading={bundle.loading} error={bundle.error}>
          {bundle.data && <CertificatePrint bundle={bundle.data} assets={assets} />}
        </LoadState>
      </div>
    </PrintFrame>
  )
}
