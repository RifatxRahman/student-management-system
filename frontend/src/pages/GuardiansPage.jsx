import { useState } from 'react'
import { Link } from 'react-router'
import { api, apiBlob } from '../api/client.js'
import ClassSectionFields from '../components/ClassSectionFields.jsx'
import GuardianFormModal from '../components/GuardianFormModal.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, SelectField, Table, TextField, Td } from '../components/ui.jsx'
import { useDebounce } from '../hooks/useDebounce.js'
import { useQuery } from '../hooks/useQuery.js'
import { relationLabel, todayISO } from '../utils/format.js'
import { saveBlob } from '../utils/download.js'

function SendSmsModal({ guardian, onClose, onSent }) {
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState('')

  async function submit(e) {
    e.preventDefault()
    if (!message.trim()) return
    setBusy(true)
    setErr('')
    try {
      await api(`/api/guardians/${guardian.id}/send-sms`, {
        method: 'POST',
        body: { message: message.trim() },
      })
      onSent()
    } catch (error) {
      setErr(error.message || 'SMS পাঠানো যায়নি')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={`${guardian.fullName}-কে SMS পাঠান`} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        <p className="text-xs text-muted">
          প্রাপক নম্বর: <strong className="num text-primary">{guardian.phone}</strong>
        </p>
        <div>
          <label className="block text-xs font-semibold text-primary mb-1">বার্তা (Message)</label>
          <textarea
            rows={4}
            required
            maxLength={500}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            placeholder="প্রয়োজনীয় বার্তা লিখুন..."
            className="w-full rounded-xl border border-hairline bg-subtle p-3 text-sm text-primary outline-none focus-ring"
          />
        </div>
        {err && <Alert tone="red">{err}</Alert>}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            বাতিল
          </Button>
          <Button type="submit" disabled={busy}>
            {busy ? 'পাঠানো হচ্ছে...' : 'SMS পাঠান'}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

export default function GuardiansPage() {
  const [filters, setFilters] = useState({ q: '', sessionId: '', classId: '', sectionId: '' })
  const [modal, setModal] = useState(null)
  const [notice, setNotice] = useState('')
  const [excelBusy, setExcelBusy] = useState(false)
  const q = useDebounce(filters.q.trim())

  async function handleExportExcel() {
    setExcelBusy(true)
    try {
      const blob = await apiBlob('/api/reports/export/guardians')
      saveBlob(blob, `guardians_${todayISO()}.xlsx`)
    } catch (err) {
      setNotice('')
      alert(err.message || 'এক্সেল তৈরি করা যায়নি')
    } finally {
      setExcelBusy(false)
    }
  }

  const sessions = useQuery('/api/sessions')

  function update(patch) {
    setFilters((prev) => ({ ...prev, ...patch }))
  }

  const params = new URLSearchParams()
  if (q) params.set('q', q)
  if (filters.sessionId) params.set('sessionId', filters.sessionId)
  if (filters.classId) params.set('classId', filters.classId)
  if (filters.sectionId) params.set('sectionId', filters.sectionId)

  const { data, error, loading, reload } = useQuery(`/api/guardians?${params.toString()}`)
  const items = data ?? []

  function saved(guardian) {
    const wasEdit = Boolean(modal?.guardian)
    setModal(null)
    if (wasEdit) {
      reload()
    } else {
      update({ q: guardian.phone })
    }
  }

  return (
    <>
      <PageHeader
        title="অভিভাবক তালিকা (Guardian Directory)"
        subtitle="অভিভাবকের নাম, মোবাইল নম্বর অথবা শিক্ষার্থীর নাম ও রোল দিয়ে দ্রুত খুঁজুন"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={handleExportExcel} disabled={excelBusy}>
              {excelBusy ? 'তৈরি...' : '📥 এক্সেল'}
            </Button>
            <Button onClick={() => setModal({ type: 'form' })}>নতুন অভিভাবক</Button>
          </div>
        }
      />

      {notice && (
        <div className="mb-4">
          <Alert tone="green">{notice}</Alert>
        </div>
      )}

      {/* সার্চ ও ক্লাস-ভিত্তিক ফিল্টার */}
      <Card className="mb-4 p-4">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <div className="lg:col-span-2">
            <TextField
              label="খুঁজুন"
              hint="অভিভাবকের নাম, মোবাইল, NID অথবা শিক্ষার্থীর নাম / রোল"
              value={filters.q}
              onChange={(event) => update({ q: event.target.value })}
            />
          </div>
          <SelectField
            label="শিক্ষাবর্ষ"
            value={filters.sessionId}
            onChange={(e) => update({ sessionId: e.target.value })}
          >
            <option value="">সক্রিয় সেশন</option>
            {(sessions.data ?? []).map((s) => (
              <option key={s.id} value={String(s.id)}>{s.name}</option>
            ))}
          </SelectField>
          <ClassSectionFields
            allowAll
            classId={filters.classId}
            sectionId={filters.sectionId}
            onChange={(patch) => update(patch)}
          />
        </div>
      </Card>

      <Card>
        <LoadState loading={loading} error={error}>
          {items.length === 0 ? (
            <EmptyState>কোনো অভিভাবক পাওয়া যায়নি।</EmptyState>
          ) : (
            <Table headers={['অভিভাবক', 'মোবাইল ও পেশা', 'সন্তান ও শ্রেণি', 'কাজ']}>
              {items.map((g) => (
                <tr key={g.id}>
                  <Td>
                    <Link
                      to={`/guardians/${g.id}`}
                      className="font-semibold text-primary hover:underline block"
                    >
                      {g.fullName}
                    </Link>
                    {g.fullNameEn && (
                      <span className="text-[11px] text-muted num block">{g.fullNameEn}</span>
                    )}
                  </Td>
                  <Td>
                    <div className="num text-xs font-semibold text-primary">{g.phone}</div>
                    <div className="text-[11px] text-muted">
                      {g.occupation || 'পেশা উল্লেখ নেই'}
                      {g.altPhone ? ` · ${g.altPhone}` : ''}
                    </div>
                  </Td>
                  <Td>
                    {g.children && g.children.length > 0 ? (
                      <div className="space-y-1">
                        <div className="flex flex-wrap gap-1.5">
                          {g.children.map((ch) => (
                            <Link
                              key={ch.studentId}
                              to={`/students/${ch.studentId}`}
                              className="inline-flex items-center gap-1 rounded-md border border-hairline bg-subtle px-2 py-0.5 text-xs text-primary hover:bg-strong"
                            >
                              <span className="font-medium">{ch.fullName}</span>
                              {ch.className && (
                                <span className="text-[11px] text-muted">
                                  ({ch.className}{ch.sectionName ? `-${ch.sectionName}` : ''})
                                </span>
                              )}
                              {ch.emergency && (
                                <Badge tone="amber">জরুরি</Badge>
                              )}
                            </Link>
                          ))}
                        </div>
                        <span className="text-[11px] text-muted">
                          মোট <span className="num font-semibold">{g.childrenCount}</span> জন ·{' '}
                          {relationLabel(g.children[0].relation)}
                        </span>
                      </div>
                    ) : (
                      <span className="text-xs text-muted">কোনো সন্তান যুক্ত নেই</span>
                    )}
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-1.5">
                      <Link
                        to={`/guardians/${g.id}`}
                        className="rounded border border-hairline bg-subtle px-2 py-1 text-xs font-medium text-primary hover:bg-strong"
                      >
                        প্রোফাইল
                      </Link>
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => setModal({ type: 'form', guardian: g })}
                      >
                        সম্পাদনা
                      </Button>
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => setModal({ type: 'sms', guardian: g })}
                      >
                        SMS
                      </Button>
                    </div>
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>

      {modal?.type === 'form' && (
        <GuardianFormModal guardian={modal.guardian} onSaved={saved} onClose={() => setModal(null)} />
      )}
      {modal?.type === 'sms' && (
        <SendSmsModal
          guardian={modal.guardian}
          onClose={() => setModal(null)}
          onSent={() => {
            setModal(null)
            setNotice(`${modal.guardian.fullName}-এর নম্বরে SMS কিউ করা হয়েছে।`)
          }}
        />
      )}
    </>
  )
}
