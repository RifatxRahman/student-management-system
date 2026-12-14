import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import TeacherPhoto from '../components/TeacherPhoto.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

const STATUSES = [
  { value: 'PRESENT', label: 'উপস্থিত' },
  { value: 'LATE', label: 'বিলম্বে' },
  { value: 'ABSENT', label: 'অনুপস্থিত' },
  { value: 'LEAVE', label: 'ছুটি' },
  { value: 'HALF_DAY', label: 'অর্ধ-দিবস' },
]

export default function TeacherAttendancePage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'
  const [date, setDate] = useState(() => new Date().toISOString().slice(0, 10))
  const sheet = useQuery(`/api/teacher-attendance/sheet?date=${date}`)
  const [rows, setRows] = useState([])
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  // সার্ভারের নতুন ডেটা এলে সারি আপডেট (effect-এর বদলে render-এর সময়ে সিঙ্ক)
  const [syncedData, setSyncedData] = useState(null)
  if (sheet.data !== syncedData) {
    setSyncedData(sheet.data)
    if (sheet.data?.rows) {
      setRows(
        sheet.data.rows.map((r) => ({
          teacherId: r.teacherId,
          employeeId: r.employeeId,
          teacherName: r.teacherName,
          designation: r.designation,
          status: r.status || (r.hasApprovedLeave ? 'LEAVE' : 'PRESENT'),
          inTime: r.inTime || '',
          outTime: r.outTime || '',
          remark: r.remark || '',
          hasApprovedLeave: r.hasApprovedLeave,
          leaveType: r.leaveType,
        }))
      )
    }
  }

  function updateRow(teacherId, patch) {
    setRows((prev) =>
      prev.map((r) => (r.teacherId === teacherId ? { ...r, ...patch } : r))
    )
  }

  function markAllPresent() {
    setRows((prev) =>
      prev.map((r) =>
        r.hasApprovedLeave ? r : { ...r, status: 'PRESENT' }
      )
    )
  }

  async function save() {
    setSaving(true)
    setMessage('')
    setError('')
    try {
      const body = {
        date,
        entries: rows.map((r) => ({
          teacherId: r.teacherId,
          status: r.status,
          inTime: r.inTime ? r.inTime : null,
          outTime: r.outTime ? r.outTime : null,
          remark: r.remark || null,
        })),
      }
      await api('/api/teacher-attendance/sheet', { method: 'POST', body })
      setMessage('শিক্ষক হাজিরা সফলভাবে সংরক্ষিত হয়েছে।')
      sheet.reload()
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  const counts = rows.reduce(
    (acc, r) => {
      if (r.status) acc[r.status] = (acc[r.status] || 0) + 1
      return acc
    },
    { PRESENT: 0, LATE: 0, ABSENT: 0, LEAVE: 0, HALF_DAY: 0 }
  )

  return (
    <>
      <PageHeader
        title="শিক্ষক ও স্টাফ হাজিরা"
        subtitle="দৈনিক শিক্ষক উপস্থিতি, বিলম্ব ও ছুটির খতিয়ান"
        action={
          <div className="flex flex-wrap items-center gap-3">
            {isAdmin && (
              <Button variant="secondary" size="sm" onClick={() => navigate('/documents/teacher-attendance-report')}>
                মাসিক রিপোর্ট ও প্রিন্ট
              </Button>
            )}
            <input
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              className="rounded-xl border border-hairline bg-subtle px-3 py-1.5 text-sm font-medium text-primary shadow-xs focus-ring outline-none"
            />
            <Button variant="secondary" size="sm" onClick={markAllPresent}>
              সবাইকে উপস্থিত দাগান
            </Button>
            <Button size="sm" disabled={saving || rows.length === 0} onClick={save}>
              {saving ? 'সংরক্ষণ হচ্ছে...' : 'হাজিরা সংরক্ষণ করুন'}
            </Button>
          </div>
        }
      />

      {message && (
        <div className="mb-4">
          <Alert type="success">{message}</Alert>
        </div>
      )}
      {error && (
        <div className="mb-4">
          <Alert type="error">{error}</Alert>
        </div>
      )}

      {/* সারসংক্ষেপ কার্ড */}
      <div className="mb-6 grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-6">
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium">মোট শিক্ষক</p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{rows.length}</p>
        </div>
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium flex items-center justify-center gap-1">
            <svg className="h-3 w-3 text-status-ok shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M5 13l4 4L19 7" />
            </svg>
            উপস্থিত
          </p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{counts.PRESENT}</p>
        </div>
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium flex items-center justify-center gap-1">
            <svg className="h-3 w-3 text-status-warn shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.2} d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            বিলম্বে
          </p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{counts.LATE}</p>
        </div>
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium flex items-center justify-center gap-1">
            <svg className="h-3 w-3 text-status-bad shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M6 18L18 6M6 6l12 12" />
            </svg>
            অনুপস্থিত
          </p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{counts.ABSENT}</p>
        </div>
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium">ছুটিতে</p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{counts.LEAVE}</p>
        </div>
        <div className="solid-panel rounded-2xl p-3 text-center">
          <p className="text-xs text-muted font-medium">অর্ধ-দিবস</p>
          <p className="text-xl font-bold text-primary font-display tabular-nums">{counts.HALF_DAY}</p>
        </div>
      </div>

      <Card>
        <LoadState loading={sheet.loading} error={sheet.error}>
          {rows.length === 0 ? (
            <EmptyState>কোনো শিক্ষক তালিকা পাওয়া যায়নি।</EmptyState>
          ) : (
            <Table headers={['শিক্ষক ও আইডি', 'পদবি', 'উপস্থিতি স্ট্যাটাস', 'প্রবেশ / প্রস্থান', 'মন্তব্য']}>
              {rows.map((r) => (
                <tr key={r.teacherId} className={r.hasApprovedLeave ? 'bg-subtle' : ''}>
                  <Td>
                    <div className="flex items-center gap-3">
                      <TeacherPhoto teacherId={r.teacherId} name={r.teacherName} className="h-9 w-9 text-xs" />
                      <div>
                        <p className="font-semibold text-primary">{r.teacherName}</p>
                        <p className="font-mono text-xs text-muted">{r.employeeId || 'আইডি নেই'}</p>
                      </div>
                    </div>
                  </Td>
                  <Td className="text-sm text-muted">{r.designation || '—'}</Td>
                  <Td>
                    <div className="flex flex-wrap items-center gap-1.5">
                      {STATUSES.map((s) => {
                        const active = r.status === s.value
                        return (
                          <button
                            key={s.value}
                            type="button"
                            onClick={() => updateRow(r.teacherId, { status: s.value })}
                            className={`rounded-xl px-2.5 py-1 text-xs font-medium transition focus-ring ${
                              active
                                ? 'bg-accent text-accent-contrast shadow-xs'
                                : 'border border-hairline bg-subtle text-muted hover:bg-strong hover:text-primary'
                            }`}
                          >
                            {s.label}
                          </button>
                        )
                      })}
                      {r.hasApprovedLeave && (
                        <span className="ml-1">
                          <Badge tone="gray">অনুমোদিত ছুটি ({r.leaveType})</Badge>
                        </span>
                      )}
                    </div>
                  </Td>
                  <Td>
                    <div className="flex items-center gap-1.5">
                      <input
                        type="time"
                        value={r.inTime}
                        onChange={(e) => updateRow(r.teacherId, { inTime: e.target.value })}
                        className="w-24 rounded-xl border border-hairline bg-subtle text-primary px-2 py-1 text-xs focus-ring outline-none"
                      />
                      <span className="text-muted">-</span>
                      <input
                        type="time"
                        value={r.outTime}
                        onChange={(e) => updateRow(r.teacherId, { outTime: e.target.value })}
                        className="w-24 rounded-xl border border-hairline bg-subtle text-primary px-2 py-1 text-xs focus-ring outline-none"
                      />
                    </div>
                  </Td>
                  <Td>
                    <input
                      type="text"
                      placeholder="মন্তব্য..."
                      value={r.remark}
                      onChange={(e) => updateRow(r.teacherId, { remark: e.target.value })}
                      className="w-full rounded-xl border border-hairline bg-subtle text-primary placeholder:text-muted px-2.5 py-1 text-xs focus-ring outline-none"
                    />
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>
    </>
  )
}
