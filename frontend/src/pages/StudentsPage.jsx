import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api/client.js'
import ClassSectionFields from '../components/ClassSectionFields.jsx'
import StudentBulkImportModal from '../components/StudentBulkImportModal.jsx'
import PrintStudentPhoto from '../components/print/PrintStudentPhoto.jsx'
import { ConfirmModal, Pagination } from '../components/extra.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, Table, TextField, Td } from '../components/ui.jsx'
import { useDebounce } from '../hooks/useDebounce.js'
import { useQuery } from '../hooks/useQuery.js'
import { GENDER_OPTIONS, STUDENT_STATUS_OPTIONS, studentStatusInfo } from '../utils/format.js'

const STATUS_FILTER = [{ value: '', label: 'সব অবস্থা' }, ...STUDENT_STATUS_OPTIONS]
const GENDER_FILTER = [{ value: '', label: 'সব লিঙ্গ' }, ...GENDER_OPTIONS]
const EMPTY_FILTERS = { q: '', status: '', gender: '', sessionId: '', classId: '', sectionId: '' }

export default function StudentsPage() {
  const navigate = useNavigate()
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [page, setPage] = useState(0)
  const [selectedIds, setSelectedIds] = useState([])
  const [showImportModal, setShowImportModal] = useState(false)
  const [exporting, setExporting] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [actionErr, setActionErr] = useState('')
  const searchInputRef = useRef(null)
  const q = useDebounce(filters.q.trim())

  useEffect(() => {
    function onKey(e) {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault()
        searchInputRef.current?.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])

  const sessions = useQuery('/api/sessions')
  const activeSession = (sessions.data ?? []).find((s) => s.active)

  function update(patch) {
    setFilters((current) => ({ ...current, ...patch }))
    setPage(0)
    setSelectedIds([])
  }

  const params = new URLSearchParams({ page: String(page), size: '20' })
  if (q) params.set('q', q)
  if (filters.status) params.set('status', filters.status)
  if (filters.gender) params.set('gender', filters.gender)
  if (filters.sessionId) params.set('sessionId', filters.sessionId)
  if (filters.classId) params.set('classId', filters.classId)
  if (filters.sectionId) params.set('sectionId', filters.sectionId)

  const { data, error, loading, reload } = useQuery(`/api/students?${params}`)
  const items = data?.items ?? []

  function toggleOne(id) {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]))
  }

  function toggleAll() {
    if (selectedIds.length === items.length && items.length > 0) {
      setSelectedIds([])
    } else {
      setSelectedIds(items.map((s) => s.id))
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return
    setActionErr('')
    try {
      await api(`/api/students/${deleteTarget.id}`, { method: 'DELETE' })
      setDeleteTarget(null)
      reload()
    } catch (err) {
      setDeleteTarget(null)
      setActionErr(err.message || 'শিক্ষার্থী মোছা যায়নি')
    }
  }

  async function handleExport() {
    if (!filters.classId) {
      alert('এক্সেল ফাইল এক্সপোর্ট করতে অনুগ্রহ করে নিচের ফিল্টার থেকে একটি শ্রেণি নির্বাচন করুন।')
      return
    }
    const targetSessionId = filters.sessionId || activeSession?.id
    if (!targetSessionId) {
      alert('কোনো সক্রিয় শিক্ষাবর্ষ/সেশন পাওয়া যায়নি।')
      return
    }

    try {
      setExporting(true)
      const exportParams = new URLSearchParams({
        sessionId: String(targetSessionId),
        classId: filters.classId,
      })
      if (filters.sectionId) {
        exportParams.set('sectionId', filters.sectionId)
      }

      const token = window.__accessToken || localStorage.getItem('token')
      const res = await fetch(`/api/students/export?${exportParams}`, {
        headers: token ? { Authorization: `Bearer ${token}` } : {},
      })
      if (!res.ok) throw new Error('এক্সেল ফাইল তৈরিতে ব্যর্থ হয়েছে')

      const blob = await res.blob()
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `students_class_${filters.classId}.xlsx`
      document.body.appendChild(a)
      a.click()
      a.remove()
      window.URL.revokeObjectURL(url)
    } catch (err) {
      alert(err.message || 'এক্সপোর্ট করতে সমস্যা হয়েছে')
    } finally {
      setExporting(false)
    }
  }

  return (
    <>
      <PageHeader
        title="শিক্ষার্থী তালিকা ও ব্যবস্থাপনা"
        subtitle="নাম, আইডি বা মোবাইল নম্বর দিয়ে খুঁজুন এবং সেশন, শ্রেণি, লিঙ্গ ও অবস্থা অনুযায়ী ফিল্টার করুন"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={handleExport} disabled={exporting}>
              {exporting ? 'প্রস্তুত হচ্ছে...' : 'এক্সেল এক্সপোর্ট'}
            </Button>
            <Button variant="secondary" onClick={() => setShowImportModal(true)}>
              বাল্ক ইমপোর্ট
            </Button>
            <Button variant="secondary" onClick={() => navigate('/students/deleted')}>
              মোছা শিক্ষার্থী
            </Button>
            <Button onClick={() => navigate('/students/new')}>নতুন ভর্তি</Button>
          </div>
        }
      />

      {actionErr && (
        <div className="mb-4">
          <Alert tone="red">{actionErr}</Alert>
        </div>
      )}

      {/* Underline Status Tabs (Oneleet pattern) */}
      <div className="mb-5 border-b border-hairline flex flex-wrap items-center gap-6" role="tablist">
        {[
          { key: '', label: 'সকল শিক্ষার্থী' },
          { key: 'ACTIVE', label: 'নিয়মিত (সক্রিয়)' },
          { key: 'INACTIVE', label: 'নিষ্ক্রিয়' },
          { key: 'GRADUATED', label: 'গ্র্যাজুয়েট' },
        ].map((t) => (
          <button
            key={t.key || 'all'}
            type="button"
            role="tab"
            aria-selected={filters.status === t.key}
            onClick={() => update({ status: t.key })}
            className={`u-tab ${filters.status === t.key ? 'active' : ''}`}
          >
            <span>{t.label}</span>
            {filters.status === t.key && data?.totalElements != null && (
              <span className="num text-xs px-1.5 py-0.5 rounded bg-strong text-muted">
                {data.totalElements}
              </span>
            )}
          </button>
        ))}
      </div>

      {/* সার্চ ও ফিল্টার বার */}
      <Card className="mb-4 p-4">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <div className="lg:col-span-2">
            <TextField
              ref={searchInputRef}
              label="খুঁজুন (⌘K)"
              hint="নাম, শিক্ষার্থী আইডি বা মোবাইল নম্বর"
              value={filters.q}
              onChange={(event) => update({ q: event.target.value })}
            />
          </div>
          <SelectField
            label="শিক্ষাবর্ষ"
            value={filters.sessionId}
            onChange={(event) => update({ sessionId: event.target.value })}
          >
            <option value="">সক্রিয় সেশন</option>
            {(sessions.data ?? []).map((s) => (
              <option key={s.id} value={String(s.id)}>{s.name}</option>
            ))}
          </SelectField>
          <SelectField
            label="অবস্থা"
            options={STATUS_FILTER}
            value={filters.status}
            onChange={(event) => update({ status: event.target.value })}
          />
          <SelectField
            label="লিঙ্গ"
            options={GENDER_FILTER}
            value={filters.gender}
            onChange={(event) => update({ gender: event.target.value })}
          />
          <div className="flex items-end">
            <Button
              variant="ghost"
              size="sm"
              onClick={() => update(EMPTY_FILTERS)}
              className="w-full"
            >
              ফিল্টার রিসেট
            </Button>
          </div>
        </div>
        <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <ClassSectionFields
            allowAll
            classId={filters.classId}
            sectionId={filters.sectionId}
            onChange={(patch) => update(patch)}
          />
        </div>
      </Card>

      {/* বাল্ক অ্যাকশন বার */}
      {selectedIds.length > 0 && (
        <Card className="mb-4 flex flex-wrap items-center justify-between gap-3 p-3 bg-subtle">
          <span className="text-xs font-semibold text-primary">
            নির্বাচিত শিক্ষার্থী: <span className="num">{selectedIds.length}</span> জন
          </span>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant="secondary" onClick={() => navigate('/promotion')}>
              শ্রেণি প্রমোশন
            </Button>
            <Button
              size="sm"
              variant="secondary"
              onClick={() =>
                navigate(
                  filters.classId
                    ? `/documents/id-cards?classId=${filters.classId}${filters.sectionId ? `&sectionId=${filters.sectionId}` : ''}`
                    : '/documents/id-cards',
                )
              }
            >
              আইডি কার্ড প্রিন্ট
            </Button>
            <Button size="sm" variant="ghost" onClick={() => setSelectedIds([])}>
              নির্বাচন বাতিল
            </Button>
          </div>
        </Card>
      )}

      <Card>
        <LoadState loading={loading} error={error}>
          {items.length === 0 ? (
            <EmptyState>কোনো শিক্ষার্থী পাওয়া যায়নি।</EmptyState>
          ) : (
            <>
              <Table
                headers={[
                  <input
                    key="select-all"
                    type="checkbox"
                    checked={items.length > 0 && selectedIds.length === items.length}
                    onChange={toggleAll}
                    aria-label="সব নির্বাচন"
                  />,
                  'শিক্ষার্থী',
                  'ID / রোল',
                  'শ্রেণি',
                  'অভিভাবক',
                  'মোবাইল',
                  'অবস্থা',
                  'কাজ',
                ]}
              >
                {items.map((s) => {
                  const info = studentStatusInfo(s.status)
                  return (
                    <tr key={s.id}>
                      <Td>
                        <input
                          type="checkbox"
                          checked={selectedIds.includes(s.id)}
                          onChange={() => toggleOne(s.id)}
                          aria-label={`${s.fullName} নির্বাচন`}
                        />
                      </Td>
                      <Td>
                        <div className="flex items-center gap-2.5">
                          <PrintStudentPhoto
                            studentId={s.id}
                            hasPhoto={s.hasPhoto}
                            name={s.fullName}
                            className="h-9 w-9 rounded-lg border border-hairline object-cover shrink-0"
                            placeholderText="ছবি"
                          />
                          <div className="min-w-0">
                            <Link
                              to={`/students/${s.id}`}
                              className="font-semibold text-primary hover:underline block truncate"
                            >
                              {s.fullName}
                            </Link>
                            {s.fullNameEn && (
                              <span className="text-[11px] text-muted num block truncate">{s.fullNameEn}</span>
                            )}
                          </div>
                        </div>
                      </Td>
                      <Td>
                        <div className="metric-strip">
                          <span className="num font-semibold text-primary">{s.studentCode}</span>
                          <span className="num text-muted">
                            {s.rollNumber != null ? `রোল ${s.rollNumber}` : '—'}
                          </span>
                        </div>
                      </Td>
                      <Td>{s.className ? `${s.className} - ${s.sectionName}` : '—'}</Td>
                      <Td>{s.guardianName || '—'}</Td>
                      <Td className="num text-xs">{s.guardianPhone || '—'}</Td>
                      <Td>
                        <Badge tone={info.tone}>{info.label}</Badge>
                      </Td>
                      <Td>
                        <div className="flex flex-wrap gap-1.5">
                          <Link
                            to={`/students/${s.id}`}
                            className="rounded border border-hairline bg-subtle px-2 py-1 text-xs font-medium text-primary hover:bg-strong"
                          >
                            প্রোফাইল
                          </Link>
                          <Link
                            to={`/documents/id-cards?studentId=${s.id}`}
                            className="rounded border border-hairline bg-subtle px-2 py-1 text-xs font-medium text-primary hover:bg-strong"
                          >
                            ID
                          </Link>
                          <button
                            type="button"
                            onClick={() => setDeleteTarget(s)}
                            className="rounded border border-hairline bg-subtle px-2 py-1 text-xs font-medium text-status-bad hover:bg-strong cursor-pointer"
                          >
                            মুছুন
                          </button>
                        </div>
                      </Td>
                    </tr>
                  )
                })}
              </Table>
              {data && (
                <Pagination
                  page={data.page}
                  totalPages={data.totalPages}
                  totalElements={data.totalElements}
                  onChange={setPage}
                />
              )}
            </>
          )}
        </LoadState>
      </Card>

      {showImportModal && (
        <StudentBulkImportModal
          onClose={() => setShowImportModal(false)}
          onSuccess={() => {
            if (reload) reload()
          }}
        />
      )}

      {deleteTarget && (
        <ConfirmModal
          title="শিক্ষার্থী মুছে ফেলুন"
          message={`আপনি কি "${deleteTarget.fullName}" (${deleteTarget.studentCode})-কে মুছে ফেলতে চান? (চলতি ভর্তি থাকলে আগে ছাড়পত্র দিন)`}
          confirmLabel="মুছে ফেলুন"
          danger
          onConfirm={handleDelete}
          onCancel={() => setDeleteTarget(null)}
        />
      )}
    </>
  )
}
