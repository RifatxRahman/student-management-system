import { useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import ClassSectionFields from '../components/ClassSectionFields.jsx'
import RoutineGrid from '../components/RoutineGrid.jsx'
import RoutineCellModal from '../components/RoutineModals.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function RoutinePage() {
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'
  const [mode, setMode] = useState(isAdmin ? 'section' : 'me') // 'section' | 'teacher' | 'me'
  const [place, setPlace] = useState({ classId: '', sectionId: '' })
  const [teacherId, setTeacherId] = useState('')
  const [cell, setCell] = useState(null) // { day, slot, entry? }

  const session = useQuery(isAdmin ? '/api/sessions/active' : '/api/teachers/me/active-session')
  const slots = useQuery('/api/time-slots')
  const teachers = useQuery(isAdmin && mode === 'teacher' ? '/api/teachers' : null)

  let path = null
  if (mode === 'me') {
    path = '/api/timetable/me'
  } else if (mode === 'section' && place.sectionId) {
    path = `/api/timetable/sections/${place.sectionId}`
  } else if (mode === 'teacher' && teacherId) {
    path = `/api/timetable/teachers/${teacherId}`
  }
  // সক্রিয় সেশন না থাকলে রুটিনও নেই
  const routine = useQuery(session.data ? path : null)

  const tabs = isAdmin
    ? [
        { key: 'section', label: 'সেকশনের রুটিন' },
        { key: 'teacher', label: 'শিক্ষকের রুটিন' },
        { key: 'workload', label: 'কাজের চাপ (Workload)' },
      ]
    : [
        { key: 'me', label: 'আমার রুটিন' },
        { key: 'section', label: 'সেকশনের রুটিন' },
      ]

  const workload = useQuery(isAdmin && mode === 'workload' ? '/api/timetable/workload' : null)

  const canEdit = isAdmin && mode === 'section' && Boolean(session.data) && Boolean(place.sectionId)
  const noSession = session.error?.status === 404

  const teacherOptions = [
    { value: '', label: 'বাছুন' },
    ...(teachers.data ?? []).filter((t) => t.active).map((t) => ({ value: String(t.id), label: t.fullName })),
  ]

  function openCell(day, slot) {
    setCell({ day, slot })
  }

  function openEntry(entry) {
    const slot = (slots.data ?? []).find((s) => s.id === entry.timeSlotId)
    if (slot) setCell({ day: entry.dayOfWeek, slot, entry })
  }

  function done() {
    setCell(null)
    routine.reload()
  }

  return (
    <>
      <PageHeader
        title="ক্লাস রুটিন"
        subtitle={session.data ? `সক্রিয় সেশন: ${session.data.name}` : 'সপ্তাহের ক্লাসের ছক'}
        action={
          <div className="flex flex-wrap gap-2 print:hidden">
            {mode !== 'workload' && routine.data && (
              <Button variant="secondary" size="sm" onClick={() => window.print()}>
                রুটিন প্রিন্ট করুন
              </Button>
            )}
            {isAdmin && (
              <Link
                to="/routine/setup"
                className="rounded-lg bg-[var(--surface-subtle)] px-4 py-2 text-sm font-medium text-[var(--ink-primary)] border border-[var(--border-hairline)] hover:bg-[var(--surface-hover)] transition-colors"
              >
                রুম ও পিরিয়ড
              </Link>
            )}
          </div>
        }
      />

      {noSession && (
        <div className="mb-4 print:hidden">
          <Alert>কোনো সেশন সক্রিয় নেই। সেশন পাতা থেকে একটা সেশন সক্রিয় করুন।</Alert>
        </div>
      )}

      <div className="mb-5 flex flex-wrap gap-6 border-b border-hairline print:hidden" role="tablist">
        {tabs.map((tab) => (
          <button
            key={tab.key}
            type="button"
            role="tab"
            aria-selected={mode === tab.key}
            onClick={() => setMode(tab.key)}
            className={`u-tab ${mode === tab.key ? 'active' : ''}`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {mode === 'section' && (
        <Card className="mb-4 p-4 print:hidden">
          <div className="grid gap-3 sm:grid-cols-2">
            <ClassSectionFields
              classId={place.classId}
              sectionId={place.sectionId}
              required
              onChange={(next) => setPlace(next)}
            />
          </div>
        </Card>
      )}

      {mode === 'teacher' && (
        <Card className="mb-4 max-w-sm p-4 print:hidden">
          <SelectField
            label="শিক্ষক"
            options={teacherOptions}
            value={teacherId}
            onChange={(event) => setTeacherId(event.target.value)}
          />
        </Card>
      )}

      {canEdit && (
        <div className="mb-4 print:hidden">
          <Alert type="info">
            ফাঁকা ঘরে <strong>+</strong> চেপে ক্লাস বসান, বসানো ঘরে চেপে বদলান বা সরান। শুধু ওই সেকশনে যে শিক্ষকের বিষয়-বরাদ্দ
            আছে তাঁকেই বসানো যায়, আর একই শিক্ষক বা রুম একই সময়ে দুজায়গায় বসানো যায় না।
          </Alert>
        </div>
      )}

      {mode === 'workload' && (
        <Card>
          <LoadState loading={workload.loading} error={workload.error}>
            {workload.data?.rows?.length === 0 ? (
              <EmptyState>কোনো শিক্ষক বা রুটিন পাওয়া যায়নি।</EmptyState>
            ) : (
              <div>
                <div className="mb-4 flex flex-wrap items-center justify-between gap-4 border-b border-[var(--border-hairline)] pb-3">
                  <div>
                    <h3 className="text-base font-bold text-[var(--ink-primary)]">শিক্ষক সাপ্তাহিক কাজের চাপ (Workload)</h3>
                    <p className="text-xs text-[var(--ink-tertiary)]">প্রতি শিক্ষকের সাপ্তাহিক পিরিয়ড ও কর্মবণ্টন সূচক</p>
                  </div>
                  <div className="flex gap-4 text-xs">
                    <span className="font-medium text-[var(--ink-secondary)]">মোট শিক্ষক: <strong className="text-[var(--ink-primary)]">{workload.data?.totalTeachers}</strong></span>
                    <span className="font-medium text-[var(--ink-secondary)]">মোট বরাদ্দকৃত পিরিয়ড: <strong className="text-primary font-bold font-display tabular-nums">{workload.data?.totalAssignedPeriods}</strong></span>
                  </div>
                </div>
                <Table headers={['শিক্ষক ও আইডি', 'পদবি', 'মোট ক্লাস (সপ্তাহে)', 'শনি', 'রবি', 'সোম', 'মঙ্গল', 'বুধ', 'বৃহঃ', 'অবস্থা']}>
                  {workload.data?.rows?.map((row) => (
                    <tr key={row.teacherId}>
                      <Td>
                        <p className="font-semibold text-[var(--ink-primary)]">{row.teacherName}</p>
                        <p className="font-mono text-xs text-[var(--ink-secondary)] font-medium">{row.employeeId || '—'}</p>
                      </Td>
                      <Td className="text-xs text-[var(--ink-secondary)]">{row.designation || '—'}</Td>
                      <Td className="font-bold text-sm text-[var(--ink-primary)]">{row.totalWeeklyPeriods} টি</Td>
                      <Td className="text-xs">{row.periodsPerDay?.SATURDAY || 0}</Td>
                      <Td className="text-xs">{row.periodsPerDay?.SUNDAY || 0}</Td>
                      <Td className="text-xs">{row.periodsPerDay?.MONDAY || 0}</Td>
                      <Td className="text-xs">{row.periodsPerDay?.TUESDAY || 0}</Td>
                      <Td className="text-xs">{row.periodsPerDay?.WEDNESDAY || 0}</Td>
                      <Td className="text-xs">{row.periodsPerDay?.THURSDAY || 0}</Td>
                      <Td>
                        <Badge tone={row.overloaded ? 'red' : 'green'}>
                          {row.overloaded ? 'অতিরিক্ত চাপ (>২৫)' : 'স্বাভাবিক'}
                        </Badge>
                      </Td>
                    </tr>
                  ))}
                </Table>
              </div>
            )}
          </LoadState>
        </Card>
      )}

      {path === null && !noSession && (
        <Card>
          <EmptyState>
            {mode === 'section' ? 'রুটিন দেখতে ক্লাস ও সেকশন বাছুন।' : 'রুটিন দেখতে একজন শিক্ষক বাছুন।'}
          </EmptyState>
        </Card>
      )}

      {path !== null && session.data && (
        <Card>
          <LoadState loading={routine.loading || slots.loading} error={routine.error || slots.error}>
            {routine.data && slots.data && (
              <>
                {slots.data.length === 0 ? (
                  <EmptyState>
                    এখনো কোনো পিরিয়ড (সময়ের স্লট) বানানো হয়নি।
                    {isAdmin && (
                      <>
                        {' '}
                        <Link to="/routine/setup" className="font-medium text-primary hover:underline">
                          রুম ও পিরিয়ড পাতা থেকে বানান
                        </Link>
                      </>
                    )}
                  </EmptyState>
                ) : (
                  <RoutineGrid
                    entries={routine.data}
                    slots={slots.data}
                    mode={mode === 'section' ? 'section' : 'teacher'}
                    canEdit={canEdit}
                    onCellClick={openCell}
                    onEntryClick={openEntry}
                  />
                )}
              </>
            )}
          </LoadState>
        </Card>
      )}

      {cell && session.data && (
        <RoutineCellModal
          sessionId={session.data.id}
          sectionId={place.sectionId}
          day={cell.day}
          slot={cell.slot}
          entry={cell.entry}
          onDone={done}
          onClose={() => setCell(null)}
        />
      )}
    </>
  )
}