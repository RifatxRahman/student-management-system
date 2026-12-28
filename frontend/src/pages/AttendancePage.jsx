import { useState } from 'react'
import { api } from '../api/client.js'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, TextField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { ATTENDANCE_STATUSES, todayISO } from '../utils/format.js'

const MIN_REASON = 5

const GRID_TONE = {
  PRESENT: 'border-status-ok text-status-ok',
  ABSENT: 'border-status-bad text-status-bad',
  LATE: 'border-status-warn text-status-warn',
  LEAVE: 'border-hairline text-muted',
}

const GRID_VIEW_KEY = 'sms_attendance_view'

// বাছা বোতামের স্ট্যাটাস আইকন ও স্টাইল
function clean(text) {
  return (text ?? '').trim()
}

function StatusButtons({ value, disabled, onChange }) {
  const getIcon = (statusValue, isSelected) => {
    switch (statusValue) {
      case 'PRESENT':
        return (
          <svg className={`h-3.5 w-3.5 shrink-0 ${isSelected ? 'text-status-ok' : 'text-status-ok/70'}`} fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M5 13l4 4L19 7" />
          </svg>
        )
      case 'ABSENT':
        return (
          <svg className={`h-3.5 w-3.5 shrink-0 ${isSelected ? 'text-status-bad' : 'text-status-bad/70'}`} fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M6 18L18 6M6 6l12 12" />
          </svg>
        )
      case 'LATE':
        return (
          <svg className={`h-3.5 w-3.5 shrink-0 ${isSelected ? 'text-status-warn' : 'text-status-warn/70'}`} fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.2} d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
          </svg>
        )
      case 'LEAVE':
        return (
          <svg className="h-3.5 w-3.5 shrink-0 text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
          </svg>
        )
      default:
        return null
    }
  }

  return (
    <div className="flex flex-wrap gap-1.5" role="group" aria-label="হাজিরার অবস্থা">
      {ATTENDANCE_STATUSES.map((status) => {
        const isSelected = value === status.value
        return (
          <button
            key={status.value}
            type="button"
            disabled={disabled}
            aria-pressed={isSelected}
            onClick={() => onChange(status.value)}
            className={`inline-flex min-h-9 items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-medium transition duration-150 focus-ring disabled:cursor-not-allowed disabled:opacity-40 ${
              isSelected
                ? 'bg-accent text-accent-contrast shadow-xs'
                : 'bg-subtle text-muted border border-hairline hover:bg-strong hover:text-primary'
            }`}
          >
            {getIcon(status.value, isSelected)}
            <span>{status.label}</span>
          </button>
        )
      })}
    </div>
  )
}

// খাতার ভেতরের অংশ। খাতা (তথ্য) বদলালে মা-পাতা key বদলে একে নতুন করে বানায়।
function SheetEditor({ sheet, onSaved }) {
  const rows = sheet.rows
  const [draft, setDraft] = useState(() =>
    Object.fromEntries(rows.map((row) => [row.enrollmentId, { status: row.status ?? '', remark: row.remark ?? '' }])),
  )
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [view, setView] = useState(() => {
    try {
      return localStorage.getItem(GRID_VIEW_KEY) === 'grid' ? 'grid' : 'list'
    } catch {
      return 'list'
    }
  })
  const [gridStatus, setGridStatus] = useState('ABSENT')

  function changeView(next) {
    setView(next)
    try {
      localStorage.setItem(GRID_VIEW_KEY, next)
    } catch {
      // localStorage না থাকলে শুধু এই পাতা পর্যন্ত মোড চলবে
    }
  }

  const locked = !sheet.editable

  // গোনা: কে কোন অবস্থায়, কী বদলেছে
  const counts = { PRESENT: 0, ABSENT: 0, LATE: 0, LEAVE: 0 }
  const changedRows = []
  let unmarked = 0
  let corrections = 0
  for (const row of rows) {
    const current = draft[row.enrollmentId]
    if (!current.status) {
      unmarked += 1
      continue
    }
    counts[current.status] += 1
    if (!row.status) {
      changedRows.push(row) // নতুন হাজিরা
    } else if (current.status !== row.status || clean(current.remark) !== clean(row.remark)) {
      changedRows.push(row) // আগের হাজিরা বদলাচ্ছে (সংশোধন)
      corrections += 1
    }
  }

  const needsReason = corrections > 0
  const reasonOk = clean(reason).length >= MIN_REASON
  const canSave = !locked && changedRows.length > 0 && unmarked === 0 && (!needsReason || reasonOk)

  function setStatus(enrollmentId, status) {
    setDraft((current) => ({
      ...current,
      [enrollmentId]: { status, remark: status === 'PRESENT' ? '' : current[enrollmentId].remark },
    }))
  }

  function setRemark(enrollmentId, remark) {
    setDraft((current) => ({ ...current, [enrollmentId]: { ...current[enrollmentId], remark } }))
  }

  function markRestPresent() {
    setDraft((current) =>
      Object.fromEntries(
        Object.entries(current).map(([id, value]) => [id, value.status ? value : { status: 'PRESENT', remark: '' }]),
      ),
    )
  }

  async function save() {
    setBusy(true)
    setError('')
    try {
      const result = await api('/api/attendance/mark', {
        method: 'POST',
        body: {
          sectionId: sheet.sectionId,
          date: sheet.date,
          entries: changedRows.map((row) => ({
            enrollmentId: row.enrollmentId,
            status: draft[row.enrollmentId].status,
            remark: clean(draft[row.enrollmentId].remark) || null,
          })),
          reason: needsReason ? clean(reason) : null,
        },
      })
      setReason('')
      onSaved(result)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function finalize() {
    if (!window.confirm('আপনি কি নিশ্চিত যে এই দিনের হাজিরা জমা দিতে চান? জমা দিলে (ফাইনাল ও লক) সাধারণ শিক্ষকরা আর পরিবর্তন করতে পারবেন না।')) {
      return
    }
    setBusy(true)
    setError('')
    try {
      await api(`/api/attendance/finalize?sectionId=${sheet.sectionId}&date=${sheet.date}`, {
        method: 'POST',
      })
      onSaved({ finalized: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      {locked && <Alert type="info">{sheet.lockReason}</Alert>}

      {rows.length === 0 ? (
        <Card>
          <EmptyState>এই তারিখে এই সেকশনে কোনো শিক্ষার্থী নেই।</EmptyState>
        </Card>
      ) : (
        <>
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-hairline px-4 py-3 print:hidden">
              <div className="inline-flex rounded-xl border border-hairline bg-subtle p-0.5" role="group" aria-label="হাজিরার প্রদর্শন মোড">
                {[
                  { key: 'list', label: 'তালিকা' },
                  { key: 'grid', label: 'দ্রুত গ্রিড' },
                ].map((item) => (
                  <button
                    key={item.key}
                    type="button"
                    aria-pressed={view === item.key}
                    onClick={() => changeView(item.key)}
                    className={`min-h-9 rounded-lg px-3.5 text-xs font-semibold transition-colors focus-ring ${
                      view === item.key
                        ? 'bg-accent text-accent-contrast shadow-xs'
                        : 'text-muted hover:text-primary'
                    }`}
                  >
                    {item.label}
                  </button>
                ))}
              </div>
              <span className="text-[11px] text-muted">মোবাইলে "দ্রুত গ্রিড": নিচের অবস্থা বেছে রোল কার্ডে চাপ দিন</span>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-hairline px-4 py-3">
              <div className="flex flex-wrap gap-2">
                <Badge tone="green">উপস্থিত {counts.PRESENT}</Badge>
                <Badge tone="red">অনুপস্থিত {counts.ABSENT}</Badge>
                <Badge tone="amber">দেরি {counts.LATE}</Badge>
                <Badge tone="gray">ছুটি {counts.LEAVE}</Badge>
                {sheet.finalized && <Badge tone="red">লক করা (Finalized)</Badge>}
                {unmarked > 0 && <Badge tone="gray">বাকি {unmarked}</Badge>}
              </div>
              {!locked && unmarked > 0 && (
                <Button variant="secondary" size="sm" onClick={markRestPresent}>
                  বাকি সবাইকে উপস্থিত করুন
                </Button>
              )}
            </div>

            {view === 'grid' ? (
              <div className="space-y-3 p-4">
                {!locked && (
                  <div className="space-y-2 rounded-xl border border-hairline bg-subtle p-3">
                    <p className="text-xs font-semibold text-muted">কার্ডে চাপ দিলে যে অবস্থা বসবে:</p>
                    <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
                      {ATTENDANCE_STATUSES.map((status) => {
                        const selected = gridStatus === status.value
                        return (
                          <button
                            key={status.value}
                            type="button"
                            aria-pressed={selected}
                            onClick={() => setGridStatus(status.value)}
                            className={`min-h-11 rounded-xl border px-3 text-sm font-semibold transition-colors focus-ring ${
                              selected
                                ? 'border-accent bg-accent text-accent-contrast shadow-xs'
                                : 'border-hairline bg-surface text-primary hover:bg-strong'
                            }`}
                          >
                            {status.label}
                          </button>
                        )
                      })}
                    </div>
                  </div>
                )}
                <div className="grid grid-cols-2 gap-2 sm:grid-cols-4 lg:grid-cols-6">
                  {rows.map((row) => {
                    const current = draft[row.enrollmentId]
                    const tone = current.status ? GRID_TONE[current.status] : 'border-dashed border-line text-muted'
                    const statusLabel = ATTENDANCE_STATUSES.find((s) => s.value === current.status)?.label
                    return (
                      <div key={row.enrollmentId} className="space-y-1">
                        <button
                          type="button"
                          disabled={locked}
                          aria-label={`রোল ${row.rollNumber}, ${row.studentName}: ${statusLabel ?? 'বাকি'}`}
                          onClick={() => setStatus(row.enrollmentId, gridStatus)}
                          className={`flex min-h-[64px] w-full flex-col items-center justify-center rounded-xl border-2 bg-surface px-2 py-2 text-center transition active:scale-[0.98] focus-ring disabled:cursor-not-allowed disabled:opacity-50 ${tone}`}
                        >
                          <span className="font-display text-lg font-bold tabular-nums leading-none">
                            {row.rollNumber}
                          </span>
                          <span className="mt-1 line-clamp-1 max-w-full text-[11px] font-medium text-primary">
                            {row.studentName}
                          </span>
                          <span className="mt-0.5 text-[10px] font-semibold">{statusLabel ?? 'বাকি'}</span>
                        </button>
                        {current.status && current.status !== 'PRESENT' && (
                          <input
                            type="text"
                            maxLength={255}
                            disabled={locked}
                            value={current.remark}
                            onChange={(event) => setRemark(row.enrollmentId, event.target.value)}
                            placeholder="মন্তব্য"
                            aria-label={`${row.studentName}-এর মন্তব্য`}
                            className="block min-h-9 w-full rounded-lg border border-hairline bg-subtle px-2 py-1 text-xs text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50"
                          />
                        )}
                      </div>
                    )
                  })}
                </div>
              </div>
            ) : (
              <ul className="divide-y divide-hairline">
                {rows.map((row) => {
                  const current = draft[row.enrollmentId]
                  return (
                    <li key={row.enrollmentId} className="space-y-2 px-4 py-3">
                      <div className="flex flex-wrap items-center justify-between gap-3">
                        <div className="flex items-center gap-3">
                          <span className="flex h-8 w-8 items-center justify-center rounded-full bg-subtle border border-hairline text-sm font-bold text-primary font-display tabular-nums">
                            {row.rollNumber}
                          </span>
                          <div>
                            <p className="text-sm font-semibold text-primary">{row.studentName}</p>
                            <p className="font-mono text-xs text-muted">{row.studentCode}</p>
                          </div>
                        </div>
                        <StatusButtons
                          value={current.status}
                          disabled={locked}
                          onChange={(status) => setStatus(row.enrollmentId, status)}
                        />
                      </div>
                      {current.status && current.status !== 'PRESENT' && (
                        <input
                          type="text"
                          maxLength={255}
                          disabled={locked}
                          value={current.remark}
                          onChange={(event) => setRemark(row.enrollmentId, event.target.value)}
                          placeholder="মন্তব্য (ঐচ্ছিক)"
                          aria-label={`${row.studentName}-এর মন্তব্য`}
                          className="block w-full min-h-10 rounded-xl border border-hairline px-3.5 py-2 text-sm bg-subtle text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50"
                        />
                      )}
                    </li>
                  )
                })}
              </ul>
            )}
          </Card>

          {!locked && (
            <Card className="space-y-3 p-4">
              {needsReason && (
                <>
                  <Alert type="info">
                    আগে নেওয়া {corrections} জনের হাজিরা বদলাচ্ছে। কারণ লেখা বাধ্যতামূলক। কে, কী থেকে কী ও কেন, সব
                    অডিট লগে লেখা থাকবে।
                  </Alert>
                  <TextField
                    label="সংশোধনের কারণ"
                    hint={`কমপক্ষে ${MIN_REASON} অক্ষর`}
                    maxLength={500}
                    value={reason}
                    onChange={(event) => setReason(event.target.value)}
                  />
                </>
              )}
              {error && <Alert>{error}</Alert>}
              {unmarked > 0 && <p className="text-xs text-muted font-medium">সবার হাজিরা বাছা বাকি: {unmarked} জন।</p>}
              {counts.ABSENT > 0 && (
                <p className="text-xs text-muted">
                  অনুপস্থিত শিক্ষার্থীর প্রধান অভিভাবকের জন্য একটা বার্তা জমা হবে (Admin পরে পাঠাবেন)।
                </p>
              )}
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  {sheet.alreadyMarked && !sheet.finalized && (
                    <Button variant="danger" size="sm" disabled={busy} onClick={finalize}>
                      জমা দিন (ফাইনাল ও লক)
                    </Button>
                  )}
                </div>
                <Button disabled={!canSave || busy} onClick={save}>
                  {busy ? 'অপেক্ষা করুন...' : sheet.alreadyMarked ? 'সংশোধন সংরক্ষণ করুন' : 'হাজিরা সংরক্ষণ করুন'}
                </Button>
              </div>
            </Card>
          )}
        </>
      )}
    </div>
  )
}

// খাতার তথ্য বদলালে (সংরক্ষণের পর নতুন তথ্য এলে) এই চাবি বদলায়, ফলে SheetEditor নতুন করে শুরু হয়
function sheetKey(sheet) {
  const signature = sheet.rows.map((r) => `${r.enrollmentId}:${r.status ?? ''}:${r.remark ?? ''}`).join('|')
  return `${sheet.sectionId}-${sheet.date}-${signature}`
}

export default function AttendancePage() {
  const [today] = useState(todayISO)
  const [date, setDate] = useState(todayISO)
  const [sectionId, setSectionId] = useState('')
  const [message, setMessage] = useState('')

  const sections = useQuery(`/api/attendance/my-sections?date=${date}`)
  const options = sections.data ?? []
  // একটাই সেকশন থাকলে নিজে থেকেই সেটা বাছা হয়
  const effectiveSectionId = sectionId || (options.length === 1 ? String(options[0].sectionId) : '')

  const sheet = useQuery(
    effectiveSectionId && date ? `/api/attendance/sheet?sectionId=${effectiveSectionId}&date=${date}` : null,
  )
  // বাছা তারিখে ছুটি বা একাডেমিক ইভেন্ট/পরীক্ষা থাকলে আগেই সতর্ক করি
  const holidays = useQuery(date ? `/api/holidays?from=${date}&to=${date}` : null)
  const events = useQuery(date ? `/api/academic-events?from=${date}&to=${date}` : null)
  const holidayNames = (holidays.data ?? []).map((h) => h.name)
  const eventTitles = (events.data ?? []).map((e) => e.title)

  const sectionOptions = [
    { value: '', label: 'বাছুন' },
    ...options.map((s) => ({ value: String(s.sectionId), label: `${s.className} / ${s.sectionName}` })),
  ]

  function changeDate(value) {
    setDate(value)
    setMessage('')
  }

  function changeSection(value) {
    setSectionId(value)
    setMessage('')
  }

  function saved(result) {
    if (result.finalized) {
      setMessage('হাজিরা ফাইনাল ও লক করা হয়েছে।')
    } else {
      setMessage(`সংরক্ষণ হয়েছে: নতুন ${result.created}, সংশোধন ${result.changed}, অপরিবর্তিত ${result.unchanged}`)
    }
    sheet.reload()
  }

  return (
    <>
      <PageHeader title="হাজিরা" subtitle="তারিখ ও সেকশন বেছে প্রতিজনের হাজিরা দিন" />

      <Card className="mb-4 p-4">
        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <TextField
              label="তারিখ"
              type="date"
              max={today}
              value={date}
              onChange={(event) => changeDate(event.target.value)}
            />
            <div className="mt-2.5">
              <button
                type="button"
                onClick={() => changeDate(today)}
                className="inline-flex items-center gap-1.5 text-xs font-medium text-muted hover:text-primary hover:underline focus-ring rounded-lg px-2 py-1"
              >
                <span aria-hidden="true">📅</span> আজকের তারিখ নির্বাচন করুন
              </button>
            </div>
          </div>
          <SelectField
            label="ক্লাস / সেকশন"
            options={sectionOptions}
            value={effectiveSectionId}
            onChange={(event) => changeSection(event.target.value)}
          />
        </div>
      </Card>

      {message && (
        <div className="mb-4">
          <Alert type="success">{message}</Alert>
        </div>
      )}

      {(holidayNames.length > 0 || eventTitles.length > 0) && (
        <div className="mb-4">
          <Alert type="info">
            {holidayNames.length > 0 && (
              <p>
                ছুটির তালিকায় আছে: <strong>{holidayNames.join(', ')}</strong>। তবুও হাজিরা নেওয়া যাবে।
              </p>
            )}
            {eventTitles.length > 0 && (
              <p>এই দিনে একাডেমিক ইভেন্ট/পরীক্ষা আছে: {eventTitles.join(', ')}।</p>
            )}
          </Alert>
        </div>
      )}

      <LoadState loading={sections.loading} error={sections.error}>
        {options.length === 0 ? (
          <Card>
            <EmptyState>
              এই তারিখে আপনার জন্য কোনো সেকশন নেই। শিক্ষক হলে Admin-কে বলুন আপনাকে কোনো সেকশনে বরাদ্দ দিতে।
            </EmptyState>
          </Card>
        ) : (
          !effectiveSectionId && (
            <Card>
              <EmptyState>হাজিরা নিতে ওপর থেকে একটা সেকশন বাছুন।</EmptyState>
            </Card>
          )
        )}
      </LoadState>

      {effectiveSectionId && (
        <LoadState loading={sheet.loading} error={sheet.error}>
          {sheet.data && <SheetEditor key={sheetKey(sheet.data)} sheet={sheet.data} onSaved={saved} />}
        </LoadState>
      )}
    </>
  )
}