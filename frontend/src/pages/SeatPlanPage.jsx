import { useMemo, useState } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import PrintFrame from '../components/print/PrintFrame.jsx'
import SeatPlanCard, { RoomBenchSheet } from '../components/print/SeatPlan.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Alert, Button, Card, EmptyState, LoadState, Table, Td } from '../components/ui.jsx'
import { useExamPicker } from '../hooks/useExamPicker.js'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, plain } from '../utils/format.js'

export default function SeatPlanPage() {
  const { examId: paramExamId } = useParams()
  const { examId, exams, selectedExamId, setSelectedExamId, examsLoading, hasParam } = useExamPicker(paramExamId)
  const [params] = useSearchParams()
  const sectionId = params.get('sectionId')
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'

  const [selectedInstitutionId, setSelectedInstitutionId] = useState('')
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [roomNumber, setRoomNumber] = useState('')
  const [roomFilter, setRoomFilter] = useState('')
  const [viewMode, setViewMode] = useState('SLIP') // 'SLIP' (A4 / 10) | 'ROOM_PLAN' (Room & Bench)
  const [setupOpen, setSetupOpen] = useState(false)
  const [setupTab, setSetupTab] = useState('AUTO') // 'AUTO' | 'MANUAL'

  const institutions = useQuery('/api/institutions')
  const roomsQuery = useQuery('/api/rooms')
  const queryParams = new URLSearchParams({ docType: 'SEAT_PLAN' })
  if (sectionId) queryParams.set('sectionId', sectionId)
  if (selectedInstitutionId) queryParams.set('institutionId', selectedInstitutionId)
  if (selectedTemplateId) queryParams.set('templateId', selectedTemplateId)

  const bundle = useQuery(examId ? `/api/documents/exams/${examId}/admit-bundle?${queryParams.toString()}` : null)
  const seatPlanPath = examId ? `/api/exams/${examId}/seat-plan${sectionId ? `?sectionId=${sectionId}` : ''}` : null
  const seatPlansQuery = useQuery(seatPlanPath)

  const activeInstId = selectedInstitutionId || bundle.data?.institution?.id || ''
  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=SEAT_PLAN` : null,
  )

  const assets = useInstitutionAssets(bundle.data?.institution)
  const students = useMemo(() => bundle.data?.students ?? [], [bundle.data?.students])
  const exam = bundle.data?.exam
  const isLocked = Boolean(exam?.locked)
  const activeRooms = useMemo(() => (roomsQuery.data ?? []).filter((r) => r.active !== false), [roomsQuery.data])

  // Auto-assign form state
  const [allocations, setAllocations] = useState([
    { roomId: '', roomName: 'কক্ষ ১০১', benches: 15, seatsPerBench: 2, startBench: 1 },
  ])
  const [overwriteExisting, setOverwriteExisting] = useState(true)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState('')
  const [actionMessage, setActionMessage] = useState('')

  // Manual edits map: { [enrollmentId]: { roomId, roomName, benchNumber, seatPosition } }
  const [manualEdits, setManualEdits] = useState({})

  const assignedRooms = useMemo(() => {
    const names = new Set()
    for (const st of students) {
      if (st.roomName) names.add(st.roomName)
    }
    return Array.from(names).sort((a, b) => a.localeCompare(b, 'bn'))
  }, [students])

  const filteredStudents = useMemo(() => {
    if (!roomFilter) return students
    if (roomFilter === '__UNASSIGNED__') {
      return students.filter((st) => !st.roomName)
    }
    return students.filter((st) => st.roomName === roomFilter)
  }, [students, roomFilter])

  // প্রতি পাতায় ১০টি (২ কলাম × ৫ সারি) করে ভাগ করা
  const pages = useMemo(() => {
    const out = []
    for (let i = 0; i < filteredStudents.length; i += 10) {
      out.push(filteredStudents.slice(i, i + 10))
    }
    return out
  }, [filteredStudents])

  // কক্ষ ও বেঞ্চ অনুযায়ী গ্রুপিং (Mode: ROOM_PLAN)
  const roomGroups = useMemo(() => {
    const byRoom = new Map()
    for (const st of filteredStudents) {
      if (!st.roomName || st.benchNumber == null) continue
      if (!byRoom.has(st.roomName)) byRoom.set(st.roomName, new Map())
      const benchMap = byRoom.get(st.roomName)
      if (!benchMap.has(st.benchNumber)) benchMap.set(st.benchNumber, [])
      benchMap.get(st.benchNumber).push(st)
    }
    return Array.from(byRoom.entries())
      .sort(([a], [b]) => a.localeCompare(b, 'bn'))
      .map(([rName, benchMap]) => [
        rName,
        Array.from(benchMap.entries()).sort(([a], [b]) => a - b),
      ])
  }, [filteredStudents])

  const totalCapacity = allocations.reduce(
    (sum, item) => sum + (Number(item.benches) || 0) * (Number(item.seatsPerBench) || 0),
    0,
  )

  function reloadAll() {
    bundle.reload()
    seatPlansQuery.reload()
  }

  function updateAllocation(index, patch) {
    setAllocations((prev) => prev.map((row, idx) => (idx === index ? { ...row, ...patch } : row)))
  }

  function addAllocationRow() {
    setAllocations((prev) => [
      ...prev,
      { roomId: '', roomName: `কক্ষ ${101 + prev.length}`, benches: 15, seatsPerBench: 2, startBench: 1 },
    ])
  }

  function removeAllocationRow(index) {
    setAllocations((prev) => (prev.length > 1 ? prev.filter((_, idx) => idx !== index) : prev))
  }

  async function handleAutoAssign(e) {
    e.preventDefault()
    setActionError('')
    setActionMessage('')
    setBusy(true)
    try {
      await api(`/api/exams/${examId}/seat-plan/auto-assign`, {
        method: 'POST',
        body: {
          sectionId: sectionId ? Number(sectionId) : null,
          overwriteExisting,
          roomAllocations: allocations.map((a) => ({
            roomId: a.roomId ? Number(a.roomId) : null,
            roomName: a.roomName.trim(),
            benches: Number(a.benches),
            seatsPerBench: Number(a.seatsPerBench),
            startBench: Number(a.startBench) || 1,
          })),
        },
      })
      setManualEdits({})
      setActionMessage('স্বয়ংক্রিয়ভাবে কক্ষ ও বেঞ্চ বরাদ্দ সম্পন্ন হয়েছে।')
      reloadAll()
    } catch (err) {
      setActionError(err.message || 'সিট বরাদ্দ ব্যর্থ হয়েছে।')
    } finally {
      setBusy(false)
    }
  }

  async function handleClearSeatPlan() {
    setActionError('')
    setActionMessage('')
    setBusy(true)
    try {
      await api(seatPlanPath, { method: 'DELETE' })
      setManualEdits({})
      setActionMessage('সিট প্ল্যান মুছে ফেলা হয়েছে।')
      reloadAll()
    } catch (err) {
      setActionError(err.message || 'সিট প্ল্যান মোছা যায়নি।')
    } finally {
      setBusy(false)
    }
  }

  function openManualTab() {
    const initial = {}
    for (const row of seatPlansQuery.data ?? []) {
      initial[row.enrollmentId] = {
        roomId: row.roomId ? String(row.roomId) : '',
        roomName: row.roomName || '',
        benchNumber: row.benchNumber ?? '',
        seatPosition: row.seatPosition || '',
      }
    }
    setManualEdits(initial)
    setSetupTab('MANUAL')
  }

  async function handleSaveManual(e) {
    e.preventDefault()
    setActionError('')
    setActionMessage('')
    const assignments = Object.entries(manualEdits)
      .filter(([, v]) => v.roomName?.trim() && Number(v.benchNumber) > 0)
      .map(([enrollmentId, v]) => ({
        enrollmentId: Number(enrollmentId),
        roomId: v.roomId ? Number(v.roomId) : null,
        roomName: v.roomName.trim(),
        benchNumber: Number(v.benchNumber),
        seatPosition: v.seatPosition?.trim() || null,
      }))
    if (assignments.length === 0) {
      setActionError('অন্তত একজন শিক্ষার্থীর কক্ষ ও বেঞ্চ নম্বর দিন।')
      return
    }
    setBusy(true)
    try {
      await api(`/api/exams/${examId}/seat-plan`, {
        method: 'PUT',
        body: { assignments },
      })
      setActionMessage('ম্যানুয়াল সিট প্ল্যান সংরক্ষিত হয়েছে।')
      reloadAll()
    } catch (err) {
      setActionError(err.message || 'সংরক্ষণ ব্যর্থ হয়েছে।')
    } finally {
      setBusy(false)
    }
  }

  const toolbarExtra = (
    <div className="space-y-3 text-xs">
      <div className="flex flex-wrap items-center gap-3">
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
        <div className="inline-flex rounded-lg border border-hairline bg-subtle p-0.5">
          <button
            type="button"
            onClick={() => setViewMode('SLIP')}
            className={`rounded-md px-3 py-1.5 font-semibold transition ${
              viewMode === 'SLIP' ? 'bg-accent text-accent-contrast' : 'text-secondary hover:text-primary'
            }`}
          >
            বেঞ্চ স্লিপ (A4 / ১০টি)
          </button>
          <button
            type="button"
            onClick={() => setViewMode('ROOM_PLAN')}
            className={`rounded-md px-3 py-1.5 font-semibold transition ${
              viewMode === 'ROOM_PLAN' ? 'bg-accent text-accent-contrast' : 'text-secondary hover:text-primary'
            }`}
          >
            কক্ষ ও বেঞ্চ তালিকা
          </button>
        </div>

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

        {assignedRooms.length > 0 ? (
          <label className="flex items-center gap-2">
            <span className="font-semibold text-primary">কক্ষ ফিল্টার:</span>
            <select
              value={roomFilter}
              onChange={(e) => setRoomFilter(e.target.value)}
              className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary outline-none focus-ring"
            >
              <option value="" className="bg-surface text-primary">সব কক্ষ</option>
              {assignedRooms.map((r) => (
                <option key={r} value={r} className="bg-surface text-primary">{r}</option>
              ))}
              <option value="__UNASSIGNED__" className="bg-surface text-primary">অবরাদ্দকৃত</option>
            </select>
          </label>
        ) : (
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
        )}

        {isAdmin && (
          <Button
            size="sm"
            variant={setupOpen ? 'primary' : 'secondary'}
            onClick={() => setSetupOpen((v) => !v)}
          >
            {setupOpen ? 'সিট প্ল্যান সেটআপ বন্ধ করুন' : 'কক্ষ ও বেঞ্চ বরাদ্দ করুন'}
          </Button>
        )}
      </div>

      {isAdmin && setupOpen && (
        <div className="border-t border-hairline pt-3">
          {isLocked ? (
            <Alert>
              পরীক্ষাটি লক করা আছে। সিট প্ল্যান পরিবর্তন করতে হলে আগে পরীক্ষার পাতা থেকে আনলক করুন।
            </Alert>
          ) : (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="inline-flex rounded-lg border border-hairline bg-subtle p-0.5">
                  <button
                    type="button"
                    onClick={() => setSetupTab('AUTO')}
                    className={`rounded-md px-3 py-1 font-semibold ${
                      setupTab === 'AUTO' ? 'bg-surface text-primary shadow-xs' : 'text-secondary'
                    }`}
                  >
                    স্বয়ংক্রিয় বরাদ্দ (Room & Bench)
                  </button>
                  <button
                    type="button"
                    onClick={openManualTab}
                    className={`rounded-md px-3 py-1 font-semibold ${
                      setupTab === 'MANUAL' ? 'bg-surface text-primary shadow-xs' : 'text-secondary'
                    }`}
                  >
                    ম্যানুয়াল এডিট ({plain((seatPlansQuery.data ?? []).length)})
                  </button>
                </div>

                {assignedRooms.length > 0 && (
                  <Button size="sm" variant="danger" disabled={busy} onClick={handleClearSeatPlan}>
                    সব সিট মুছুন
                  </Button>
                )}
              </div>

              {actionError && <Alert>{actionError}</Alert>}
              {actionMessage && <Alert type="info">{actionMessage}</Alert>}

              {setupTab === 'AUTO' ? (
                <form onSubmit={handleAutoAssign} className="space-y-2.5">
                  <div className="space-y-2">
                    {allocations.map((row, idx) => (
                      <div key={idx} className="grid grid-cols-12 items-end gap-2">
                        <label className="col-span-3 block">
                          <span className="mb-1 block text-[11px] font-medium text-secondary">সেভ করা কক্ষ (ঐচ্ছিক)</span>
                          <select
                            value={row.roomId}
                            onChange={(e) => {
                              const found = activeRooms.find((r) => String(r.id) === e.target.value)
                              updateAllocation(idx, {
                                roomId: e.target.value,
                                roomName: found ? found.name : row.roomName,
                              })
                            }}
                            className="w-full rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary"
                          >
                            <option value="">কাস্টম কক্ষ</option>
                            {activeRooms.map((r) => (
                              <option key={r.id} value={String(r.id)}>
                                {r.name}{r.capacity ? ` (আসন ${plain(r.capacity)})` : ''}
                              </option>
                            ))}
                          </select>
                        </label>
                        <label className="col-span-3 block">
                          <span className="mb-1 block text-[11px] font-medium text-secondary">কক্ষের নাম</span>
                          <input
                            type="text"
                            required
                            value={row.roomName}
                            onChange={(e) => updateAllocation(idx, { roomName: e.target.value })}
                            className="w-full rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary"
                          />
                        </label>
                        <label className="col-span-2 block">
                          <span className="mb-1 block text-[11px] font-medium text-secondary">বেঞ্চ সংখ্যা</span>
                          <input
                            type="number"
                            min={1}
                            max={500}
                            required
                            value={row.benches}
                            onChange={(e) => updateAllocation(idx, { benches: e.target.value })}
                            className="w-full rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary"
                          />
                        </label>
                        <label className="col-span-2 block">
                          <span className="mb-1 block text-[11px] font-medium text-secondary">প্রতি বেঞ্চে আসন</span>
                          <input
                            type="number"
                            min={1}
                            max={6}
                            required
                            value={row.seatsPerBench}
                            onChange={(e) => updateAllocation(idx, { seatsPerBench: e.target.value })}
                            className="w-full rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-primary"
                          />
                        </label>
                        <label className="col-span-1 block">
                          <span className="mb-1 block text-[11px] font-medium text-secondary">শুরু</span>
                          <input
                            type="number"
                            min={1}
                            max={500}
                            value={row.startBench}
                            onChange={(e) => updateAllocation(idx, { startBench: e.target.value })}
                            className="w-full rounded-lg border border-hairline bg-subtle px-2 py-1.5 text-primary"
                          />
                        </label>
                        <div className="col-span-1 flex justify-end">
                          {allocations.length > 1 && (
                            <Button type="button" size="sm" variant="secondary" onClick={() => removeAllocationRow(idx)}>
                              ×
                            </Button>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                    <div className="flex flex-wrap items-center gap-3">
                      <Button type="button" size="sm" variant="secondary" onClick={addAllocationRow}>
                        + আরেকটি কক্ষ যোগ করুন
                      </Button>
                      <label className="inline-flex items-center gap-1.5 text-secondary">
                        <input
                          type="checkbox"
                          checked={overwriteExisting}
                          onChange={(e) => setOverwriteExisting(e.target.checked)}
                        />
                        <span>আগের বরাদ্দ প্রতিস্থাপন করুন</span>
                      </label>
                      <span className="text-secondary tabular-nums">
                        মোট আসন: <strong className="text-primary">{bnNumber(totalCapacity)}</strong> · শিক্ষার্থী:{' '}
                        <strong className="text-primary">{bnNumber(students.length)}</strong>
                      </span>
                    </div>
                    <Button type="submit" size="sm" disabled={busy}>
                      {busy ? 'বরাদ্দ হচ্ছে...' : 'স্বয়ংক্রিয়ভাবে বরাদ্দ করুন'}
                    </Button>
                  </div>
                </form>
              ) : (
                <form onSubmit={handleSaveManual} className="space-y-2.5">
                  <div className="max-h-72 overflow-y-auto rounded-lg border border-hairline">
                    <Table headers={['রোল', 'নাম', 'শাখা', 'কক্ষের নাম', 'বেঞ্চ নং', 'আসন']}>
                      {(seatPlansQuery.data ?? []).map((row) => {
                        const edit = manualEdits[row.enrollmentId] || {
                          roomId: row.roomId ? String(row.roomId) : '',
                          roomName: row.roomName || '',
                          benchNumber: row.benchNumber ?? '',
                          seatPosition: row.seatPosition || '',
                        }
                        return (
                          <tr key={row.enrollmentId}>
                            <Td className="tabular-nums">{plain(row.rollNumber)}</Td>
                            <Td>{row.fullName}</Td>
                            <Td>{row.sectionName}</Td>
                            <Td>
                              <input
                                type="text"
                                value={edit.roomName}
                                onChange={(e) =>
                                  setManualEdits((prev) => ({
                                    ...prev,
                                    [row.enrollmentId]: { ...edit, roomName: e.target.value },
                                  }))
                                }
                                placeholder="কক্ষ ১০১"
                                className="w-28 rounded border border-hairline bg-subtle px-2 py-1 text-xs"
                              />
                            </Td>
                            <Td>
                              <input
                                type="number"
                                min={1}
                                value={edit.benchNumber}
                                onChange={(e) =>
                                  setManualEdits((prev) => ({
                                    ...prev,
                                    [row.enrollmentId]: { ...edit, benchNumber: e.target.value },
                                  }))
                                }
                                placeholder="১"
                                className="w-20 rounded border border-hairline bg-subtle px-2 py-1 text-xs"
                              />
                            </Td>
                            <Td>
                              <input
                                type="text"
                                value={edit.seatPosition}
                                onChange={(e) =>
                                  setManualEdits((prev) => ({
                                    ...prev,
                                    [row.enrollmentId]: { ...edit, seatPosition: e.target.value },
                                  }))
                                }
                                placeholder="১ / বাম"
                                className="w-20 rounded border border-hairline bg-subtle px-2 py-1 text-xs"
                              />
                            </Td>
                          </tr>
                        )
                      })}
                    </Table>
                  </div>
                  <div className="flex justify-end">
                    <Button type="submit" size="sm" disabled={busy}>
                      {busy ? 'সংরক্ষণ হচ্ছে...' : 'পরিবর্তন সংরক্ষণ করুন'}
                    </Button>
                  </div>
                </form>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  )

  return (
    <PrintFrame
      title="পরীক্ষার আসন বিন্যাস ও বেঞ্চ স্লিপ (Seat Plan & Bench Slip)"
      hint={
        viewMode === 'SLIP'
          ? filteredStudents.length > 0
            ? `মোট ${bnNumber(filteredStudents.length)}টি বেঞ্চ স্লিপ (${bnNumber(pages.length)} পাতা, প্রতি পাতায় সর্বোচ্চ ১০টি)।`
            : undefined
          : roomGroups.length > 0
            ? `মোট ${bnNumber(roomGroups.length)}টি কক্ষের আসন বিন্যাস।`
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
              ) : viewMode === 'SLIP' ? (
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
              ) : roomGroups.length === 0 ? (
                <Card>
                  <EmptyState>
                    এখনো কোনো কক্ষ ও বেঞ্চ বরাদ্দ করা হয়নি। উপরের &ldquo;কক্ষ ও বেঞ্চ বরাদ্দ করুন&rdquo; বাটন থেকে সিট প্ল্যান তৈরি করুন।
                  </EmptyState>
                </Card>
              ) : (
                <div className="space-y-6 print:space-y-0">
                  {roomGroups.map(([rName, benches]) => (
                    <RoomBenchSheet
                      key={rName}
                      institution={bundle.data.institution}
                      exam={bundle.data.exam}
                      roomName={rName}
                      benches={benches}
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
