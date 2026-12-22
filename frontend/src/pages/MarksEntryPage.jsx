import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, TextField } from '../components/ui.jsx'
import { useExamPicker } from '../hooks/useExamPicker.js'
import { useQuery } from '../hooks/useQuery.js'
import { examStatusInfo, formatInstantDate, plain } from '../utils/format.js'

const MIN_REASON = 5
const NUMBER_FORMAT = /^\d+(\.\d{1,2})?$/

function clean(text) {
  return (text ?? '').trim()
}

function fmtInitial(val) {
  return val === null || val === undefined ? '' : String(Number(val))
}

function MarksEditor({ sheet, onSaved, onReload, isAdmin, previous }) {
  const [baselineRows, setBaselineRows] = useState(() => sheet.rows)
  const rows = baselineRows
  const full = Number(sheet.fullMarks)
  const pass = Number(sheet.passMarks)
  const hasComp = Boolean(sheet.hasComponents)
  const draftKey = `sms-marks-draft:${sheet.examId}:${sheet.sectionId}:${sheet.subjectId}`

  function buildInitialDraft(sourceRows = rows) {
    return Object.fromEntries(
      sourceRows.map((row) => [
        row.enrollmentId,
        {
          marks: fmtInitial(row.marks),
          mcqMarks: fmtInitial(row.mcqMarks),
          cqMarks: fmtInitial(row.cqMarks),
          caMarks: fmtInitial(row.caMarks),
          practicalMarks: fmtInitial(row.practicalMarks),
          absent: row.absent,
        },
      ]),
    )
  }

  const [initialState] = useState(() => {
    const base = buildInitialDraft(sheet.rows)
    if (!sheet.editable) return { data: base, restored: false }
    try {
      const saved = localStorage.getItem(draftKey)
      if (saved) {
        const parsed = JSON.parse(saved)
        if (parsed && typeof parsed === 'object') {
          const merged = { ...base }
          for (const row of sheet.rows) {
            if (parsed[row.enrollmentId]) {
              merged[row.enrollmentId] = { ...merged[row.enrollmentId], ...parsed[row.enrollmentId] }
            }
          }
          return { data: merged, restored: true }
        }
      }
    } catch {
      // ignore storage errors
    }
    return { data: base, restored: false }
  })

  const [draft, setDraft] = useState(initialState.data)
  const [restoredFromCache, setRestoredFromCache] = useState(initialState.restored)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [autoSaveState, setAutoSaveState] = useState('idle') // 'idle' | 'saving' | 'saved' | 'error'
  const [submitBusy, setSubmitBusy] = useState(false)
  const [error, setError] = useState('')
  const savingRef = useRef(false)

  const locked = !sheet.editable

  useEffect(() => {
    if (locked) return
    const timer = setTimeout(() => {
      try {
        localStorage.setItem(draftKey, JSON.stringify(draft))
      } catch {
        // ignore quota errors
      }
    }, 400)
    return () => clearTimeout(timer)
  }, [draft, draftKey, locked])

  function discardLocalDraft() {
    try {
      localStorage.removeItem(draftKey)
    } catch {
      // ignore
    }
    setDraft(buildInitialDraft())
    setRestoredFromCache(false)
  }

  const { problems, changedRows, entered } = useMemo(() => {
    const nextProblems = {}
    const nextChanged = []
    let nextEntered = 0

    for (const row of rows) {
      const current = draft[row.enrollmentId]

      if (current.absent) {
        nextEntered += 1
        if (!(row.entered && row.absent)) nextChanged.push(row)
        continue
      }

      if (hasComp) {
        const comps = [
          ['mcqMarks', 'MCQ', Number(sheet.mcqFull ?? 0)],
          ['cqMarks', 'CQ', Number(sheet.cqFull ?? 0)],
          ['caMarks', 'CA', Number(sheet.caFull ?? 0)],
          ['practicalMarks', 'PRC', Number(sheet.practicalFull ?? 0)],
        ].filter(([, , cap]) => cap > 0)

        const activeTexts = comps.map(([key]) => clean(current[key]))
        const allEmpty = activeTexts.every((t) => t === '')
        if (allEmpty) {
          if (row.entered) {
            nextProblems[row.enrollmentId] = 'আগে দেওয়া নম্বর মুছে ফেলা যায় না। ঠিক নম্বর লিখুন বা অনুপস্থিত দিন'
          }
          continue
        }

        let rowErr = ''
        let sum = 0
        for (const [key, label, cap] of comps) {
          const t = clean(current[key])
          if (t === '') continue
          if (!NUMBER_FORMAT.test(t)) {
            rowErr = `${label} নম্বর সংখ্যা হতে হবে`
            break
          }
          const num = Number(t)
          if (num > cap) {
            rowErr = `${label} সর্বোচ্চ ${plain(cap)}-এর বেশি হতে পারে না`
            break
          }
          sum += num
        }
        if (rowErr) {
          nextProblems[row.enrollmentId] = rowErr
        } else if (sum > full) {
          nextProblems[row.enrollmentId] = `মোট নম্বর ফুল মার্কস (${plain(full)})-এর বেশি হতে পারে না`
        } else {
          nextEntered += 1
          const changed =
            !(row.entered && !row.absent) ||
            Number(row.mcqMarks ?? 0) !== (Number(clean(current.mcqMarks)) || 0) ||
            Number(row.cqMarks ?? 0) !== (Number(clean(current.cqMarks)) || 0) ||
            Number(row.caMarks ?? 0) !== (Number(clean(current.caMarks)) || 0) ||
            Number(row.practicalMarks ?? 0) !== (Number(clean(current.practicalMarks)) || 0)
          if (changed) nextChanged.push(row)
        }
      } else {
        const text = clean(current.marks)
        if (text === '') {
          if (row.entered) nextProblems[row.enrollmentId] = 'আগে দেওয়া নম্বর মুছে ফেলা যায় না। ঠিক নম্বর লিখুন বা অনুপস্থিত দিন'
          continue
        }
        const value = Number(text)
        if (!NUMBER_FORMAT.test(text)) {
          nextProblems[row.enrollmentId] = 'নম্বর সংখ্যা হতে হবে (দশমিকের পরে সর্বোচ্চ ২ ঘর)'
        } else if (value > full) {
          nextProblems[row.enrollmentId] = `ফুল মার্কস (${plain(full)})-এর বেশি হতে পারে না`
        } else {
          nextEntered += 1
          if (!(row.entered && !row.absent && Number(row.marks) === value)) nextChanged.push(row)
        }
      }
    }

    return { problems: nextProblems, changedRows: nextChanged, entered: nextEntered }
  }, [draft, full, hasComp, rows, sheet.caFull, sheet.cqFull, sheet.mcqFull, sheet.practicalFull])

  const problemCount = Object.keys(problems).length
  const needsReason = sheet.requiresReason && changedRows.length > 0
  const reasonOk = clean(reason).length >= MIN_REASON
  const canSave = !locked && changedRows.length > 0 && problemCount === 0 && (!needsReason || reasonOk)

  function setField(enrollmentId, field, value) {
    setDraft((current) => ({ ...current, [enrollmentId]: { ...current[enrollmentId], [field]: value } }))
  }

  function setAbsent(enrollmentId, absent) {
    setDraft((current) => ({
      ...current,
      [enrollmentId]: {
        ...current[enrollmentId],
        marks: absent ? '' : current[enrollmentId].marks,
        mcqMarks: absent ? '' : current[enrollmentId].mcqMarks,
        cqMarks: absent ? '' : current[enrollmentId].cqMarks,
        caMarks: absent ? '' : current[enrollmentId].caMarks,
        practicalMarks: absent ? '' : current[enrollmentId].practicalMarks,
        absent,
      },
    }))
  }

  const buildEntriesPayload = useCallback(
    (targetRows) =>
      targetRows.map((row) => {
        const cur = draft[row.enrollmentId]
        if (cur.absent) {
          return { enrollmentId: row.enrollmentId, marks: null, absent: true }
        }
        if (hasComp) {
          const mcq = Number(clean(cur.mcqMarks)) || 0
          const cq = Number(clean(cur.cqMarks)) || 0
          const ca = Number(clean(cur.caMarks)) || 0
          const prc = Number(clean(cur.practicalMarks)) || 0
          return {
            enrollmentId: row.enrollmentId,
            marks: mcq + cq + ca + prc,
            absent: false,
            mcqMarks: mcq,
            cqMarks: cq,
            caMarks: ca,
            practicalMarks: prc,
          }
        }
        return {
          enrollmentId: row.enrollmentId,
          marks: Number(clean(cur.marks)),
          absent: false,
        }
      }),
    [draft, hasComp],
  )

  const commitSave = useCallback(
    async ({ silent = false } = {}) => {
      if (savingRef.current || locked || changedRows.length === 0 || problemCount > 0) return
      if (needsReason && !reasonOk) return
      savingRef.current = true
      if (silent) {
        setAutoSaveState('saving')
      } else {
        setBusy(true)
      }
      setError('')
      const entries = buildEntriesPayload(changedRows)
      try {
        const result = await api('/api/marks/save', {
          method: 'POST',
          body: {
            examId: sheet.examId,
            sectionId: sheet.sectionId,
            subjectId: sheet.subjectId,
            entries,
            reason: needsReason ? clean(reason) : null,
          },
        })
        const savedById = new Map(entries.map((e) => [e.enrollmentId, e]))
        setBaselineRows((prev) =>
          prev.map((row) => {
            const applied = savedById.get(row.enrollmentId)
            if (!applied) return row
            return {
              ...row,
              entered: true,
              absent: applied.absent,
              marks: applied.absent ? null : applied.marks,
              mcqMarks: applied.absent ? null : (applied.mcqMarks ?? null),
              cqMarks: applied.absent ? null : (applied.cqMarks ?? null),
              caMarks: applied.absent ? null : (applied.caMarks ?? null),
              practicalMarks: applied.absent ? null : (applied.practicalMarks ?? null),
            }
          }),
        )
        try {
          localStorage.removeItem(draftKey)
        } catch {
          // ignore
        }
        setRestoredFromCache(false)
        setAutoSaveState('saved')
        if (!silent) {
          setReason('')
          onSaved(result)
        }
      } catch (err) {
        setError(err.message)
        if (silent) setAutoSaveState('error')
      } finally {
        savingRef.current = false
        if (!silent) setBusy(false)
      }
    },
    [
      buildEntriesPayload,
      changedRows,
      draftKey,
      locked,
      needsReason,
      onSaved,
      problemCount,
      reason,
      reasonOk,
      sheet.examId,
      sheet.sectionId,
      sheet.subjectId,
    ],
  )

  useEffect(() => {
    if (locked || sheet.requiresReason || problemCount > 0 || changedRows.length === 0 || busy) {
      return
    }
    const timer = setTimeout(() => {
      commitSave({ silent: true })
    }, 1200)
    return () => clearTimeout(timer)
  }, [busy, changedRows.length, commitSave, locked, problemCount, sheet.requiresReason])

  async function save() {
    await commitSave({ silent: false })
  }

  const canSubmit =
    !locked &&
    !sheet.submitted &&
    !sheet.requiresReason &&
    rows.length > 0 &&
    entered === rows.length &&
    problemCount === 0 &&
    changedRows.length === 0 &&
    !busy &&
    !submitBusy

  async function submitMarks() {
    if (!canSubmit) return
    if (!window.confirm('জমা দিলে এই বিষয়ের মার্কস আর বদলানো যাবে না। Admin পুনরায় না খুললে বদলানো যাবে না। আপনি কি নিশ্চিত?')) {
      return
    }
    setSubmitBusy(true)
    setError('')
    try {
      await api('/api/marks/submit', {
        method: 'POST',
        body: { examId: sheet.examId, sectionId: sheet.sectionId, subjectId: sheet.subjectId },
      })
      onReload()
    } catch (err) {
      setError(err.message)
    } finally {
      setSubmitBusy(false)
    }
  }

  async function reopenMarks() {
    if (!window.confirm('মার্কস পুনরায় খুলে দিলে শিক্ষক আবার বদলাতে পারবেন। আপনি কি নিশ্চিত?')) {
      return
    }
    setSubmitBusy(true)
    setError('')
    try {
      await api('/api/marks/reopen', {
        method: 'POST',
        body: { examId: sheet.examId, sectionId: sheet.sectionId, subjectId: sheet.subjectId },
      })
      onReload()
    } catch (err) {
      setError(err.message)
    } finally {
      setSubmitBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      {sheet.submitted && (
        <Alert type="success">
          মার্কস জমা দেওয়া হয়েছে{sheet.submittedAt ? ` (${formatInstantDate(sheet.submittedAt)})` : ''}।
          {isAdmin
            ? ' বদলাতে হলে আগে পুনরায় খুলুন।'
            : ' এখন বদলানো যাবে না; Admin পুনরায় খুললে বদলানো যাবে।'}
        </Alert>
      )}
      {locked && <Alert type="info">{sheet.lockReason}</Alert>}
      {restoredFromCache && !locked && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-hairline bg-subtle px-4 py-2.5 text-xs text-primary">
          <span>অসংরক্ষিত লোকাল ড্রাফট স্বয়ংক্রিয়ভাবে রিস্টোর করা হয়েছে (Auto-Save)।</span>
          <Button size="sm" variant="secondary" onClick={discardLocalDraft}>
            ড্রাফট বাতিল করুন
          </Button>
        </div>
      )}
      {sheet.requiresReason && !locked && (
        <Alert type="info">
          ফল প্রকাশিত হয়ে গেছে। এখন যেকোনো বদলে কারণ লিখতে হবে। প্রতিটা বদল অডিট লগে থাকবে আর ফল ও মেধাক্রম নিজে নতুন করে হিসাব হবে।
        </Alert>
      )}

      {rows.length === 0 ? (
        <Card>
          <EmptyState>এই সেকশনে কোনো চলমান শিক্ষার্থী নেই।</EmptyState>
        </Card>
      ) : (
        <>
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--border-hairline)] px-4 py-3 text-sm text-[var(--ink-secondary)]">
              <span>
                {sheet.subjectName} · ফুল মার্কস <strong>{plain(sheet.fullMarks)}</strong> · পাস মার্কস{' '}
                <strong>{plain(sheet.passMarks)}</strong>
                {sheet.optional ? ' · ঐচ্ছিক বিষয়' : ''}
                {hasComp && (
                  <span className="ml-2 text-xs text-muted">
                    (MCQ: {plain(sheet.mcqFull ?? 0)}, CQ: {plain(sheet.cqFull ?? 0)}, CA: {plain(sheet.caFull ?? 0)},
                    PRC: {plain(sheet.practicalFull ?? 0)})
                  </span>
                )}
              </span>
              <div className="flex flex-wrap items-center gap-2">
                {!locked && !sheet.requiresReason && (
                  <Badge
                    tone={
                      autoSaveState === 'saving'
                        ? 'amber'
                        : autoSaveState === 'error'
                          ? 'red'
                          : changedRows.length > 0
                            ? 'amber'
                            : 'green'
                    }
                  >
                    {autoSaveState === 'saving'
                      ? 'Auto-Save হচ্ছে...'
                      : autoSaveState === 'error'
                        ? 'Auto-Save ব্যর্থ'
                        : changedRows.length > 0
                          ? 'অসংরক্ষিত'
                          : autoSaveState === 'saved'
                            ? 'Auto-Saved ✓'
                            : 'সর্বশেষ সংরক্ষিত'}
                  </Badge>
                )}
                {sheet.submitted && <Badge tone="green">জমা দেওয়া হয়েছে</Badge>}
                {isAdmin && sheet.submitted && (
                  <Button variant="secondary" size="sm" disabled={submitBusy} onClick={reopenMarks}>
                    {submitBusy ? 'অপেক্ষা করুন...' : 'পুনরায় খুলুন (Reopen)'}
                  </Button>
                )}
                <Badge tone={entered === rows.length ? 'green' : 'amber'}>
                  {entered}/{rows.length} জনের এন্ট্রি হয়েছে
                </Badge>
              </div>
            </div>

            <ul className="divide-y divide-[var(--border-hairline)]">
              {rows.map((row) => {
                const current = draft[row.enrollmentId]
                const problem = problems[row.enrollmentId]
                const totalValue = hasComp
                  ? (Number(clean(current.mcqMarks)) || 0) +
                    (Number(clean(current.cqMarks)) || 0) +
                    (Number(clean(current.caMarks)) || 0) +
                    (Number(clean(current.practicalMarks)) || 0)
                  : Number(clean(current.marks))
                const hasAnyInput = hasComp
                  ? clean(current.mcqMarks) !== '' ||
                    clean(current.cqMarks) !== '' ||
                    clean(current.caMarks) !== '' ||
                    clean(current.practicalMarks) !== ''
                  : clean(current.marks) !== ''
                const willFail = !problem && (current.absent || (hasAnyInput && totalValue < pass))
                // আগের পরীক্ষার নম্বরের সঙ্গে পার্থক্য (শুধু দুটোতেই নম্বর থাকলে)
                const prevRow = previous?.rows?.[row.enrollmentId]
                let prevDelta = null
                if (prevRow && !prevRow.absent && !current.absent && hasAnyInput) {
                  const prevMarks = Number(prevRow.marks)
                  if (Number.isFinite(prevMarks)) prevDelta = totalValue - prevMarks
                }

                return (
                  <li key={row.enrollmentId} className="px-4 py-3">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center gap-3">
                        <span className="flex h-8 w-8 items-center justify-center rounded-full bg-[var(--surface-subtle)] text-sm font-medium text-[var(--ink-secondary)] border border-[var(--border-hairline)] tabular-nums">
                          {row.rollNumber}
                        </span>
                        <div>
                          <p className="text-sm font-semibold text-[var(--ink-primary)]">{row.studentName}</p>
                          <p className="font-mono text-xs text-[var(--ink-secondary)]">{row.studentCode}</p>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2.5">
                        {hasComp ? (
                          <>
                            {Number(sheet.mcqFull ?? 0) > 0 && (
                              <input
                                type="text"
                                inputMode="decimal"
                                disabled={locked || current.absent}
                                value={current.mcqMarks}
                                onChange={(e) => setField(row.enrollmentId, 'mcqMarks', e.target.value)}
                                placeholder={`MCQ (${plain(sheet.mcqFull)})`}
                                className="w-20 rounded-xl border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50 tabular-nums"
                              />
                            )}
                            {Number(sheet.cqFull ?? 0) > 0 && (
                              <input
                                type="text"
                                inputMode="decimal"
                                disabled={locked || current.absent}
                                value={current.cqMarks}
                                onChange={(e) => setField(row.enrollmentId, 'cqMarks', e.target.value)}
                                placeholder={`CQ (${plain(sheet.cqFull)})`}
                                className="w-20 rounded-xl border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50 tabular-nums"
                              />
                            )}
                            {Number(sheet.caFull ?? 0) > 0 && (
                              <input
                                type="text"
                                inputMode="decimal"
                                disabled={locked || current.absent}
                                value={current.caMarks}
                                onChange={(e) => setField(row.enrollmentId, 'caMarks', e.target.value)}
                                placeholder={`CA (${plain(sheet.caFull)})`}
                                className="w-20 rounded-xl border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50 tabular-nums"
                              />
                            )}
                            {Number(sheet.practicalFull ?? 0) > 0 && (
                              <input
                                type="text"
                                inputMode="decimal"
                                disabled={locked || current.absent}
                                value={current.practicalMarks}
                                onChange={(e) => setField(row.enrollmentId, 'practicalMarks', e.target.value)}
                                placeholder={`PRC (${plain(sheet.practicalFull)})`}
                                className="w-20 rounded-xl border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary placeholder:text-muted outline-none focus-ring disabled:opacity-50 tabular-nums"
                              />
                            )}
                            <span className="min-w-[48px] text-right text-xs font-bold text-primary tabular-nums">
                              = {current.absent ? 'অনু.' : plain(totalValue)}
                            </span>
                          </>
                        ) : (
                          <input
                            type="text"
                            inputMode="decimal"
                            disabled={locked || current.absent}
                            value={current.marks}
                            onChange={(event) => setField(row.enrollmentId, 'marks', event.target.value)}
                            placeholder="নম্বর"
                            aria-label={`${row.studentName}-এর নম্বর`}
                            className={`w-24 rounded-xl border px-3 py-1.5 text-sm bg-subtle text-primary placeholder:text-muted outline-none transition focus-ring disabled:opacity-50 tabular-nums ${
                              problem ? 'border-status-bad' : 'border-hairline'
                            }`}
                          />
                        )}

                        <label className="flex items-center gap-1.5 text-sm text-[var(--ink-secondary)] cursor-pointer">
                          <input
                            type="checkbox"
                            disabled={locked}
                            checked={current.absent}
                            onChange={(event) => setAbsent(row.enrollmentId, event.target.checked)}
                            className="rounded border-hairline text-primary focus-ring"
                          />
                          <span>অনুপস্থিত</span>
                          {current.absent && <Badge tone="red">AB</Badge>}
                        </label>
                      </div>
                    </div>
                    {problem && <p className="mt-1.5 text-xs text-primary font-medium">{problem}</p>}
                    {prevRow && previous && (
                      <p className="mt-1.5 text-xs text-[var(--ink-secondary)]">
                        আগের পরীক্ষা ({previous.examName}): {prevRow.absent ? 'অনুপস্থিত' : plain(prevRow.marks)}
                        {current.absent
                          ? ' · এবার অনুপস্থিত'
                          : prevDelta !== null && (
                              <span
                                className={`ml-1.5 font-semibold ${
                                  prevDelta > 0
                                    ? 'text-status-ok'
                                    : prevDelta < 0
                                      ? 'text-status-bad'
                                      : 'text-muted'
                                }`}
                              >
                                {prevDelta > 0 ? `+${plain(prevDelta)}` : plain(prevDelta)}{' '}
                                ({prevDelta > 0 ? 'উন্নতি' : prevDelta < 0 ? 'অবনতি' : 'একই'})
                              </span>
                            )}
                      </p>
                    )}
                    {willFail && (
                      <p className="mt-1.5 text-xs text-muted font-medium">
                        {current.absent ? 'অনুপস্থিত মানে এই বিষয়ে ফেল' : `পাস মার্কসের (${plain(sheet.passMarks)}) নিচে, ফেল ধরা হবে`}
                      </p>
                    )}
                  </li>
                )
              })}
            </ul>
          </Card>

          {!locked && (
            <Card className="space-y-3 p-4">
              {needsReason && (
                <TextField
                  label="বদলের কারণ"
                  hint={`কমপক্ষে ${MIN_REASON} অক্ষর`}
                  maxLength={500}
                  value={reason}
                  onChange={(event) => setReason(event.target.value)}
                />
              )}
              {error && <Alert>{error}</Alert>}
              {problemCount > 0 && (
                <p className="text-xs text-primary font-medium">{problemCount}টা সারিতে সমস্যা আছে, ঠিক না করলে সেভ হবে না।</p>
              )}
              <div className="flex flex-wrap items-center justify-between gap-3">
                <p className="text-xs text-[var(--ink-secondary)]">
                  {changedRows.length > 0 ? `${changedRows.length} জনের নতুন বা বদলানো নম্বর সেভ হবে।` : 'সেভ করার মতো কোনো বদল নেই।'}
                </p>
                <Button disabled={!canSave || busy} onClick={save}>
                  {busy ? 'অপেক্ষা করুন...' : 'মার্কস সংরক্ষণ করুন'}
                </Button>
              </div>
              {!sheet.submitted && (
                <div className="flex flex-wrap items-center justify-between gap-3 border-t border-hairline pt-3">
                  <p className="text-xs text-[var(--ink-secondary)]">
                    {entered < rows.length
                      ? `সবার নম্বর বা অনুপস্থিতি দিলে জমা দেওয়া যাবে। বাকি ${rows.length - entered} জন।`
                      : changedRows.length > 0 || busy
                        ? 'আগে নম্বর সংরক্ষণ সম্পন্ন হতে দিন, তারপর জমা দিন।'
                        : 'সব শিক্ষার্থীর নম্বর দেওয়া হয়েছে। জমা দিলে আর বদলানো যাবে না।'}
                  </p>
                  <Button variant="danger" disabled={!canSubmit} onClick={submitMarks}>
                    {submitBusy ? 'অপেক্ষা করুন...' : 'জমা দিন'}
                  </Button>
                </div>
              )}
            </Card>
          )}
        </>
      )}
    </div>
  )
}

export default function MarksEntryPage() {
  const { examId: paramExamId } = useParams()
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'
  const { examId, exams, selectedExamId, setSelectedExamId, examsLoading, hasParam } = useExamPicker(paramExamId)
  const [params, setParams] = useSearchParams()
  const urlSection = params.get('sectionId') ?? ''
  const urlSubject = params.get('subjectId') ?? ''

  const exam = useQuery(examId ? `/api/exams/${examId}` : null)
  const targets = useQuery(examId ? `/api/marks/targets?examId=${examId}` : null)
  const [savedNotice, setSavedNotice] = useState('')

  const list = targets.data ?? []
  const sections = []
  const seenSections = new Set()
  for (const t of list) {
    if (!seenSections.has(t.sectionId)) {
      seenSections.add(t.sectionId)
      sections.push({ id: String(t.sectionId), label: `${t.className} / ${t.sectionName}` })
    }
  }

  const sectionId = urlSection || (sections.length === 1 ? sections[0].id : '')
  const subjects = list.filter((t) => String(t.sectionId) === sectionId)
  const subjectId = urlSubject || (subjects.length === 1 ? String(subjects[0].subjectId) : '')

  const sheet = useQuery(
    examId && sectionId && subjectId
      ? `/api/marks/sheet?examId=${examId}&sectionId=${sectionId}&subjectId=${subjectId}`
      : null,
  )

  // একই শ্রেণি ও সেশনের আগের পরীক্ষা খুঁজি, যাতে নম্বরের অগ্রগতি তুলনা করা যায়
  const allExams = useQuery('/api/exams')
  const previousExam = useMemo(() => {
    const cur = exam.data?.exam
    const list = allExams.data
    if (!cur || !list) return null
    const candidates = list.filter(
      (ex) => ex.id !== cur.id && ex.classId === cur.classId && ex.sessionId === cur.sessionId,
    )
    const earlier = candidates.filter((ex) => {
      if (cur.startDate && ex.startDate) {
        return ex.startDate < cur.startDate || (ex.startDate === cur.startDate && ex.id < cur.id)
      }
      return ex.id < cur.id
    })
    earlier.sort((a, b) => (b.startDate || '').localeCompare(a.startDate || '') || b.id - a.id)
    return earlier[0] || null
  }, [exam.data, allExams.data])

  const prevSheet = useQuery(
    previousExam && sectionId && subjectId
      ? `/api/marks/sheet?examId=${previousExam.id}&sectionId=${sectionId}&subjectId=${subjectId}`
      : null,
  )
  const previousInfo = useMemo(() => {
    if (!previousExam || !prevSheet.data) return null
    const rows = {}
    for (const row of prevSheet.data.rows ?? []) {
      rows[row.enrollmentId] = row
    }
    return { examName: previousExam.name, rows }
  }, [previousExam, prevSheet.data])

  function pickSection(nextSection) {
    setSavedNotice('')
    const next = new URLSearchParams()
    if (nextSection) next.set('sectionId', nextSection)
    setParams(next, { replace: true })
  }

  function pickSubject(nextSubject) {
    setSavedNotice('')
    const next = new URLSearchParams()
    if (sectionId) next.set('sectionId', sectionId)
    if (nextSubject) next.set('subjectId', nextSubject)
    setParams(next, { replace: true })
  }

  function saved(result) {
    setSavedNotice(`সংরক্ষণ হয়েছে: নতুন ${result.created}, বদলানো ${result.changed}, অপরিবর্তিত ${result.unchanged}`)
    sheet.reload()
  }

  const statusInfo = exam.data ? examStatusInfo(exam.data.exam.status) : null

  return (
    <>
      <div className="mb-3">
        <Link to={hasParam ? `/exams/${examId}` : '/exams'} className="text-sm text-[var(--ink-secondary)] hover:text-[var(--ink-primary)] transition-colors">
          ← {hasParam ? 'পরীক্ষায় ফিরে যান' : 'সব পরীক্ষা'}
        </Link>
      </div>

      <PageHeader
        title="মার্কস এন্ট্রি"
        subtitle={exam.data ? `${exam.data.exam.name} · ${exam.data.exam.className} · ${exam.data.exam.sessionName}` : undefined}
        action={
          <div className="flex items-center gap-2">
            {exam.data?.exam?.locked && <Badge tone="red">লক করা (Locked)</Badge>}
            {statusInfo && <Badge tone={statusInfo.tone}>{statusInfo.label}</Badge>}
          </div>
        }
      />

      <Card className="mb-4 p-4">
        <div className={`grid gap-3 ${hasParam ? 'sm:grid-cols-2' : 'sm:grid-cols-3'}`}>
          {!hasParam && (
            <SelectField
              label="পরীক্ষা"
              options={exams.map((ex) => ({ value: String(ex.id), label: `${ex.name} (${ex.className} · ${ex.sessionName})` }))}
              value={selectedExamId}
              onChange={(event) => {
                setSelectedExamId(event.target.value)
                setParams(new URLSearchParams(), { replace: true })
              }}
            />
          )}
          <SelectField
            label="সেকশন"
            options={[{ value: '', label: 'বাছুন' }, ...sections.map((s) => ({ value: s.id, label: s.label }))]}
            value={sectionId}
            onChange={(event) => pickSection(event.target.value)}
          />
          <SelectField
            label="বিষয়"
            options={[
              { value: '', label: 'বাছুন' },
              ...subjects.map((s) => ({ value: String(s.subjectId), label: `${s.subjectName} (${plain(s.fullMarks)})` })),
            ]}
            value={subjectId}
            disabled={!sectionId}
            onChange={(event) => pickSubject(event.target.value)}
          />
        </div>
      </Card>

      {savedNotice && (
        <div className="mb-4">
          <Alert type="success">{savedNotice}</Alert>
        </div>
      )}

      <LoadState loading={examsLoading || targets.loading} error={targets.error}>
        {!examId && !examsLoading ? (
          <Card>
            <EmptyState>কোনো পরীক্ষা পাওয়া যায়নি।</EmptyState>
          </Card>
        ) : list.length === 0 ? (
          <Card>
            <EmptyState>এই পরীক্ষায় আপনার জন্য কোনো সেকশন-বিষয় নেই।</EmptyState>
          </Card>
        ) : (
          (!sectionId || !subjectId) && (
            <Card>
              <EmptyState>মার্কস দিতে ওপর থেকে সেকশন ও বিষয় বাছুন।</EmptyState>
            </Card>
          )
        )}
      </LoadState>

      {sectionId && subjectId && (
        <LoadState loading={sheet.loading} error={sheet.error}>
          {sheet.data && (
            <MarksEditor
              key={`${sheet.data.examId}-${sheet.data.sectionId}-${sheet.data.subjectId}-${sheet.data.editable ? 1 : 0}-${sheet.data.submitted ? 1 : 0}`}
              sheet={sheet.data}
              onSaved={saved}
              onReload={sheet.reload}
              isAdmin={isAdmin}
              previous={previousInfo}
            />
          )}
        </LoadState>
      )}
    </>
  )
}
