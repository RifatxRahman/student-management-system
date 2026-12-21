import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api/client.js'
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  LoadState,
  PageHeader,
  SelectField,
  Table,
  Td,
  TextField,
} from '../components/ui.jsx'
import { Pagination } from '../components/extra.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { formatDate, plain } from '../utils/format.js'

const CERT_TYPES = [
  { value: 'TESTIMONIAL', label: 'প্রশংসাপত্র (Testimonial)' },
  { value: 'TRANSFER_CERTIFICATE', label: 'ছাড়পত্র (Transfer Certificate / TC)' },
  { value: 'BONAFIDE_CERTIFICATE', label: 'প্রত্যয়নপত্র (Studentship / Bonafide)' },
]

const CERT_PAGE_SIZE = 50

export default function CertificatesPage() {
  const navigate = useNavigate()
  const students = useQuery('/api/students?size=200')
  const institutions = useQuery('/api/institutions')

  const [studentId, setStudentId] = useState('')
  const [certType, setCertType] = useState('TESTIMONIAL')
  const [institutionId, setInstitutionId] = useState('')
  const [templateId, setTemplateId] = useState('')
  const [examResultId, setExamResultId] = useState('')

  const [draft, setDraft] = useState({ key: '', serial: null, body: null })
  const [issueDate, setIssueDate] = useState(() => new Date().toISOString().slice(0, 10))
  const [ignoreDuesWarning, setIgnoreDuesWarning] = useState(false)
  const [issuing, setIssuing] = useState(false)
  const [issueError, setIssueError] = useState('')

  const [searchQ, setSearchQ] = useState('')
  const [filterType, setFilterType] = useState('')
  const [certPage, setCertPage] = useState(0)

  const activeInstId = institutionId || String(institutions.data?.[0]?.id || '')
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=${certType.toUpperCase()}` : null,
  )

  const prevQ = new URLSearchParams({ type: certType })
  if (studentId) prevQ.set('studentId', studentId)
  if (activeInstId) prevQ.set('institutionId', activeInstId)
  if (templateId) prevQ.set('templateId', templateId)
  if (examResultId) prevQ.set('examResultId', examResultId)

  const preview = useQuery(studentId ? `/api/certificates/preview?${prevQ.toString()}` : null)

  const listQ = new URLSearchParams()
  if (filterType) listQ.set('type', filterType)
  if (searchQ.trim()) listQ.set('q', searchQ.trim())
  listQ.set('page', String(certPage))
  listQ.set('size', String(CERT_PAGE_SIZE))
  const issuedList = useQuery(`/api/certificates?${listQ.toString()}`)
  const issuedItems = issuedList.data?.items ?? []

  const previewKey = preview.data
    ? `${preview.data.studentId}:${preview.data.certificateType}:${preview.data.institution?.id}:${preview.data.template?.id}:${preview.data.examResultId ?? ''}`
    : ''

  // suggested নম্বর শুধু দেখানোর জন্য; user না বদলালে backend ইস্যুর সময়েই নম্বর দেবে
  const serialEdited = draft.key === previewKey && draft.serial !== null
  const serialValue = serialEdited ? draft.serial : preview.data?.suggestedSerialNumber || ''
  const bodyValue =
    draft.key === previewKey && draft.body !== null
      ? draft.body
      : preview.data?.suggestedBody || ''

  async function handleIssue(e) {
    e.preventDefault()
    if (!preview.data) return
    setIssuing(true)
    setIssueError('')
    try {
      const created = await api('/api/certificates', {
        method: 'POST',
        body: {
          studentId: preview.data.studentId,
          institutionId: preview.data.institution.id,
          certificateType: certType,
          enrollmentId: preview.data.enrollmentId,
          examResultId: certType === 'TESTIMONIAL' ? preview.data.examResultId : null,
          serialNumber: serialEdited ? serialValue : null,
          issueDate,
          renderedBody: bodyValue,
          ignoreDuesWarning,
        },
      })
      issuedList.reload()
      navigate(`/documents/certificates/${created.id}`)
    } catch (err) {
      setIssueError(err.message)
      setIssuing(false)
    }
  }

  async function handleRevoke(cert) {
    const reason = window.prompt(`সার্টিফিকেট ${cert.serialNumber} বাতিল করার কারণ লিখুন:`)
    if (!reason || !reason.trim()) return
    try {
      await api(`/api/certificates/${cert.id}/revoke`, {
        method: 'POST',
        body: { reason: reason.trim() },
      })
      issuedList.reload()
    } catch (err) {
      alert(err.message)
    }
  }

  const studentList = students.data?.items ?? []

  return (
    <>
      <PageHeader
        title="সার্টিফিকেট ও প্রশংসাপত্র কেন্দ্র"
        subtitle="Testimonial, Transfer Certificate (TC) ও প্রত্যয়নপত্র ইস্যু, অটো-বকেয়া চেক ও QR ভেরিফিকেশন"
        action={
          <Link
            to="/verify"
            className="inline-flex min-h-11 items-center rounded-xl border border-hairline bg-subtle px-4 py-2 text-sm font-medium text-primary hover:bg-strong"
          >
            পাবলিক ভেরিফিকেশন পেজ →
          </Link>
        }
      />

      {/* সার্টিফিকেট তৈরি ফর্ম */}
      <Card className="mb-6 p-5 space-y-4">
        <h2 className="text-base font-bold text-primary font-display">নতুন সার্টিফিকেট ইস্যু করুন</h2>

        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <SelectField
            label="শিক্ষার্থী"
            value={studentId}
            onChange={(e) => {
              setStudentId(e.target.value)
              setExamResultId('')
              setIgnoreDuesWarning(false)
            }}
            options={[
              { value: '', label: 'শিক্ষার্থী বাছুন' },
              ...studentList.map((s) => ({
                value: String(s.id),
                label: `${s.fullName} (${s.studentCode})`,
              })),
            ]}
          />

          <SelectField
            label="সার্টিফিকেটের ধরন"
            value={certType}
            onChange={(e) => {
              setCertType(e.target.value)
              setTemplateId('')
            }}
            options={CERT_TYPES}
          />

          <SelectField
            label="স্কুল / ব্রাঞ্চ"
            value={activeInstId}
            onChange={(e) => {
              setInstitutionId(e.target.value)
              setTemplateId('')
            }}
            options={(institutions.data ?? []).map((i) => ({
              value: String(i.id),
              label: `${i.name} (${i.code})`,
            }))}
          />

          <SelectField
            label="টেমপ্লেট"
            value={templateId}
            onChange={(e) => setTemplateId(e.target.value)}
            options={[
              { value: '', label: 'ডিফল্ট টেমপ্লেট' },
              ...(templates.data ?? []).map((t) => ({ value: String(t.id), label: t.name })),
            ]}
          />
        </div>

        {studentId && (
          <LoadState loading={preview.loading} error={preview.error}>
            {preview.data && (
              <form onSubmit={handleIssue} className="space-y-4 border-t border-hairline pt-4">
                {/* বকেয়া ক্লিয়ারেন্স অ্যালার্ট */}
                {preview.data.duesCleared ? (
                  <Alert type="success">
                    এই শিক্ষার্থীর কোনো ফি বকেয়া নেই (Dues Cleared)।
                  </Alert>
                ) : (
                  <div className="space-y-2">
                    <Alert>
                      সতর্কতা: এই শিক্ষার্থীর মোট <strong>৳ {plain(preview.data.outstandingDue)}</strong> বকেয়া রয়েছে (
                      {preview.data.unpaidInvoicesCount}টি ইনভয়েস)।
                      {certType === 'TRANSFER_CERTIFICATE' && ' TC ইস্যু করতে বকেয়া পরিশোধ করুন অথবা নিচের ব্যতিক্রম টিক দিন।'}
                    </Alert>
                    {certType === 'TRANSFER_CERTIFICATE' && (
                      <label className="flex items-center gap-2 text-xs font-medium text-primary cursor-pointer">
                        <input
                          type="checkbox"
                          checked={ignoreDuesWarning}
                          onChange={(e) => setIgnoreDuesWarning(e.target.checked)}
                          className="h-4 w-4 rounded border-hairline accent-[var(--accent-solid)]"
                        />
                        বকেয়া থাকা সত্ত্বেও বিশেষ অনুমোদনে TC ইস্যু করুন
                      </label>
                    )}
                  </div>
                )}

                <div className="grid gap-3 sm:grid-cols-3">
                  <TextField
                    label="সিরিয়াল নম্বর (Serial No.)"
                    value={serialValue}
                    onChange={(e) =>
                      setDraft((prev) => ({
                        key: previewKey,
                        serial: e.target.value,
                        body: prev.key === previewKey ? prev.body : null,
                      }))
                    }
                    required
                  />
                  <TextField
                    label="ইস্যুর তারিখ"
                    type="date"
                    value={issueDate}
                    onChange={(e) => setIssueDate(e.target.value)}
                    required
                  />
                  {certType === 'TESTIMONIAL' && (
                    <SelectField
                      label="প্রশংসাপত্রের পরীক্ষা"
                      value={examResultId || String(preview.data.examResultId || '')}
                      onChange={(e) => setExamResultId(e.target.value)}
                      options={
                        preview.data.examHistory?.length > 0
                          ? preview.data.examHistory.map((ex) => ({
                              value: String(ex.resultId),
                              label: `${ex.examName} (${ex.sessionName}) — GPA ${ex.gpa} (${ex.grade})`,
                            }))
                          : [{ value: '', label: 'কোনো প্রকাশিত পরীক্ষা নেই' }]
                      }
                    />
                  )}
                </div>

                <div>
                  <label className="block text-[13px] font-semibold text-primary mb-1.5">
                    সার্টিফিকেটের মূল বক্তব্য (প্রয়োজনে এডিট করুন)
                  </label>
                  <textarea
                    rows={6}
                    value={bodyValue}
                    onChange={(e) =>
                      setDraft((prev) => ({
                        key: previewKey,
                        serial: prev.key === previewKey ? prev.serial : null,
                        body: e.target.value,
                      }))
                    }
                    required
                    className="block w-full rounded-xl border border-hairline bg-subtle p-3 text-sm text-primary outline-none focus-ring"
                  />
                </div>

                {issueError && <Alert>{issueError}</Alert>}

                <div className="flex justify-end">
                  <Button type="submit" disabled={issuing}>
                    {issuing ? 'তৈরি হচ্ছে...' : 'সার্টিফিকেট ইস্যু ও প্রিন্ট করুন'}
                  </Button>
                </div>
              </form>
            )}
          </LoadState>
        )}
      </Card>

      {/* ইস্যু করা সার্টিফিকেট রেজিস্ট্রি */}
      <Card className="p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-bold text-primary font-display">ইস্যু করা সার্টিফিকেট রেজিস্ট্রি</h2>
          <div className="flex flex-wrap gap-2">
            <select
              value={filterType}
              onChange={(e) => {
                setFilterType(e.target.value)
                setCertPage(0)
              }}
              className="rounded-xl border border-hairline bg-subtle px-3 py-2 text-xs text-primary outline-none focus-ring"
            >
              <option value="" className="bg-surface text-primary">সকল ধরন</option>
              {CERT_TYPES.map((t) => (
                <option key={t.value} value={t.value} className="bg-surface text-primary">
                  {t.label}
                </option>
              ))}
            </select>
            <input
              type="text"
              value={searchQ}
              onChange={(e) => {
                setSearchQ(e.target.value)
                setCertPage(0)
              }}
              placeholder="নাম, আইডি বা সিরিয়াল..."
              className="rounded-xl border border-hairline bg-subtle px-3 py-2 text-xs text-primary placeholder:text-muted outline-none focus-ring"
            />
          </div>
        </div>

        <LoadState loading={issuedList.loading} error={issuedList.error}>
          {issuedItems.length === 0 ? (
            <EmptyState>এখনো কোনো সার্টিফিকেট ইস্যু করা হয়নি।</EmptyState>
          ) : (
            <Table headers={['সিরিয়াল ও কোড', 'শিক্ষার্থী', 'ধরন', 'ইস্যুকারী', 'তারিখ', 'বকেয়া / অবস্থা', 'কাজ']}>
              {issuedItems.map((c) => (
                <tr key={c.id}>
                  <Td>
                    <p className="font-mono text-xs font-bold text-primary">{c.serialNumber}</p>
                    <p className="font-mono text-[11px] text-muted">{c.verificationCode}</p>
                  </Td>
                  <Td>
                    <p className="font-semibold text-primary">{c.studentName}</p>
                    <p className="text-xs text-muted">
                      {c.studentCode} {c.className ? `· ${c.className}` : ''}
                    </p>
                  </Td>
                  <Td className="text-xs">{c.certificateTypeLabel}</Td>
                  <Td className="text-xs">{c.issuedBy || '—'}</Td>
                  <Td className="text-xs tabular-nums">{formatDate(c.issueDate)}</Td>
                  <Td>
                    <div className="flex flex-wrap gap-1.5">
                      {c.revoked ? (
                        <Badge tone="red">বাতিল</Badge>
                      ) : (
                        <Badge tone="green">বৈধ</Badge>
                      )}
                      {!c.duesCleared && <Badge tone="amber">বকেয়া ছিল</Badge>}
                    </div>
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => navigate(`/documents/certificates/${c.id}`)}
                      >
                        প্রিন্ট / দেখুন
                      </Button>
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() => navigate(`/verify/${c.verificationCode}`)}
                      >
                        যাচাই
                      </Button>
                      {!c.revoked && (
                        <Button variant="ghost" size="sm" onClick={() => handleRevoke(c)}>
                          বাতিল
                        </Button>
                      )}
                    </div>
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
        {issuedList.data && (
          <Pagination
            page={issuedList.data.page}
            totalPages={issuedList.data.totalPages}
            totalElements={issuedList.data.totalElements}
            unit="টি সনদ"
            onChange={setCertPage}
          />
        )}
      </Card>
    </>
  )
}
