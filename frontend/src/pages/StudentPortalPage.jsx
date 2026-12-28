import { useMemo, useState } from 'react'
import { Badge, Button, Card, EmptyState, LoadState, PageHeader, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import ExamRoutineList from '../components/ExamRoutineList.jsx'
import RoutineGrid from '../components/RoutineGrid.jsx'
import { formatDate } from '../utils/format.js'

const ATT_LABEL = {
  PRESENT: { label: 'উপস্থিত', tone: 'green' },
  ABSENT: { label: 'অনুপস্থিত', tone: 'red' },
  LATE: { label: 'বিলম্ব', tone: 'amber' },
  LEAVE: { label: 'ছুটি', tone: 'gray' },
}

const INV_STATUS = {
  PAID: { label: 'পরিশোধিত', tone: 'green' },
  PARTIAL: { label: 'আংশিক', tone: 'amber' },
  UNPAID: { label: 'বকেয়া', tone: 'red' },
  CANCELLED: { label: 'বাতিল', tone: 'gray' },
}

function currentMonthIso() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

// রুটিনের এন্ট্রি থেকে পিরিয়ড (time slot) তালিকা বানায়
function slotsFromEntries(entries) {
  const map = new Map()
  for (const e of entries ?? []) {
    if (!map.has(e.timeSlotId)) {
      map.set(e.timeSlotId, {
        id: e.timeSlotId,
        name: e.timeSlotName,
        startTime: e.startTime,
        endTime: e.endTime,
        active: true,
        breakSlot: false,
      })
    }
  }
  return [...map.values()].sort((a, b) => String(a.startTime).localeCompare(String(b.startTime)))
}

export default function StudentPortalPage() {
  const me = useQuery('/api/student/me')
  const [tab, setTab] = useState('attendance')
  const [month, setMonth] = useState(currentMonthIso)

  const profile = me.data?.profile
  const monthAttendance = me.data?.monthAttendance
  const notices = me.data?.notices ?? []

  const attendance = useQuery(tab === 'attendance' ? `/api/student/attendance?month=${encodeURIComponent(month)}` : null)
  const results = useQuery(tab === 'results' ? '/api/student/results' : null)
  const fees = useQuery(tab === 'fees' ? '/api/student/fees' : null)
  const routine = useQuery(tab === 'routine' ? '/api/student/routine' : null)
  const examRoutine = useQuery(tab === 'exam-routine' ? '/api/student/exam-routine' : null)
  const slots = useMemo(() => slotsFromEntries(routine.data), [routine.data])

  return (
    <div className="space-y-6">
      <PageHeader
        title={profile ? `স্বাগতম, ${profile.fullName}` : 'শিক্ষার্থী পোর্টাল'}
        subtitle={
          profile
            ? `${profile.className ? `${profile.className} (${profile.sectionName})` : 'কোনো শ্রেণিতে ভর্তি নেই'}${profile.rollNumber != null ? ` · রোল ${profile.rollNumber}` : ''} · আইডি: ${profile.studentCode}`
            : 'নিজের হাজিরা, ফলাফল, ফি ও রুটিন'
        }
      />

      <LoadState loading={me.loading} error={me.error}>
        {me.data && (
          <>
            {notices.length > 0 && (
              <Card className="border-l-4 border-l-primary p-4">
                <p className="mb-1 text-xs font-semibold text-muted">স্কুল নোটিশ</p>
                <div className="space-y-1">
                  {notices.map((n) => (
                    <p key={n.id} className="text-sm text-primary">
                      • {n.title}
                    </p>
                  ))}
                </div>
              </Card>
            )}

            {profile && (
              <div className="grid gap-4 sm:grid-cols-3">
                <Card className="p-4">
                  <p className="text-xs text-muted">শিক্ষাবর্ষ ও শ্রেণি</p>
                  <p className="mt-1 text-sm font-semibold text-primary">
                    {profile.className ? `${profile.className} / ${profile.sectionName}` : 'ভর্তি নেই'}
                  </p>
                  <p className="mt-1 text-xs text-muted">{profile.sessionName || '—'}</p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-muted">চলতি মাসের উপস্থিতি</p>
                  <p className="mt-1 text-sm font-semibold text-primary num">
                    {monthAttendance && monthAttendance.total > 0
                      ? `${monthAttendance.present + monthAttendance.late}/${monthAttendance.total} দিন`
                      : 'তথ্য নেই'}
                  </p>
                  <p className="mt-1 text-xs text-muted">
                    উপস্থিত {monthAttendance?.present ?? 0} · অনুপস্থিত {monthAttendance?.absent ?? 0}
                  </p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-muted">মোট বকেয়া ফি</p>
                  <p className="mt-1 text-sm font-semibold text-primary num">
                    ৳ {Number(me.data.outstandingDue || 0).toLocaleString('en-US')}
                  </p>
                  <p className="mt-1 text-xs text-muted">
                    অভিভাবক: {profile.guardianName || '—'}
                  </p>
                </Card>
              </div>
            )}

            {profile && !profile.className ? (
              <Card className="p-8">
                <EmptyState>আপনার অ্যাকাউন্টের সাথে এখনো কোনো শ্রেণিতে ভর্তি নেই।</EmptyState>
              </Card>
            ) : (
              <div className="space-y-4">
                <div className="flex flex-wrap gap-6 border-b border-hairline" role="tablist">
                  {[
                    { key: 'attendance', label: 'হাজিরা' },
                    { key: 'results', label: 'ফলাফল' },
                    { key: 'fees', label: 'ফি ও বকেয়া' },
                    { key: 'routine', label: 'ক্লাস রুটিন' },
                    { key: 'exam-routine', label: 'পরীক্ষার রুটিন' },
                  ].map((item) => (
                    <button
                      key={item.key}
                      type="button"
                      role="tab"
                      aria-selected={tab === item.key}
                      onClick={() => setTab(item.key)}
                      className={`u-tab ${tab === item.key ? 'active' : ''}`}
                    >
                      {item.label}
                    </button>
                  ))}
                </div>

                {tab === 'attendance' && (
                  <Card className="space-y-4 p-5">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div>
                        <h3 className="text-base font-bold text-primary">মাসিক হাজিরা</h3>
                        {attendance.data && (
                          <div className="mt-2 flex flex-wrap gap-2 text-xs">
                            <Badge tone="green">উপস্থিত: {attendance.data.present}</Badge>
                            <Badge tone="red">অনুপস্থিত: {attendance.data.absent}</Badge>
                            <Badge tone="amber">বিলম্ব: {attendance.data.late}</Badge>
                            <Badge tone="gray">ছুটি: {attendance.data.leave}</Badge>
                            <Badge tone="brand">হার: {attendance.data.percentage}%</Badge>
                          </div>
                        )}
                      </div>
                      <label className="flex items-center gap-2 text-xs text-muted">
                        মাস:
                        <input
                          type="month"
                          value={month}
                          onChange={(e) => setMonth(e.target.value)}
                          className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary focus-ring"
                        />
                      </label>
                    </div>
                    <LoadState loading={attendance.loading} error={attendance.error}>
                      {(attendance.data?.days ?? []).length === 0 ? (
                        <EmptyState>এই মাসে কোনো হাজিরার রেকর্ড পাওয়া যায়নি।</EmptyState>
                      ) : (
                        <Table headers={['তারিখ', 'অবস্থা', 'মন্তব্য']}>
                          {attendance.data.days.map((d) => {
                            const info = ATT_LABEL[d.status] ?? { label: d.status, tone: 'gray' }
                            return (
                              <tr key={d.date}>
                                <Td className="num">{formatDate(d.date)}</Td>
                                <Td>
                                  <Badge tone={info.tone}>{info.label}</Badge>
                                </Td>
                                <Td className="text-xs text-muted">{d.remark || '—'}</Td>
                              </tr>
                            )
                          })}
                        </Table>
                      )}
                    </LoadState>
                  </Card>
                )}

                {tab === 'results' && (
                  <Card className="space-y-4 p-5">
                    <h3 className="text-base font-bold text-primary">প্রকাশিত পরীক্ষার ফলাফল</h3>
                    <LoadState loading={results.loading} error={results.error}>
                      {(results.data?.results ?? []).length === 0 ? (
                        <EmptyState>এখনো কোনো প্রকাশিত পরীক্ষার ফলাফল নেই।</EmptyState>
                      ) : (
                        <Table headers={['পরীক্ষা', 'সেশন ও শ্রেণি', 'মোট নম্বর', 'গড়', 'GPA / গ্রেড', 'মেধাক্রম', 'ফলাফল']}>
                          {results.data.results.map((r) => (
                            <tr key={r.id}>
                              <Td className="font-medium">{r.examName}</Td>
                              <Td className="text-xs text-muted">
                                {r.sessionName} · {r.className} ({r.sectionName})
                              </Td>
                              <Td className="num">
                                {r.totalMarks} / {r.totalFullMarks}
                              </Td>
                              <Td className="num">{r.averageMarks}</Td>
                              <Td className="num font-semibold">
                                {r.gpa} ({r.grade})
                              </Td>
                              <Td className="num text-xs">
                                শ্রেণি: {r.positionInClass ?? '—'} · শাখা: {r.positionInSection ?? '—'}
                              </Td>
                              <Td>
                                <Badge tone={r.passed ? 'green' : 'red'}>{r.passed ? 'উত্তীর্ণ' : 'অনুত্তীর্ণ'}</Badge>
                              </Td>
                            </tr>
                          ))}
                        </Table>
                      )}
                    </LoadState>
                  </Card>
                )}

                {tab === 'fees' && (
                  <Card className="space-y-4 p-5">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <h3 className="text-base font-bold text-primary">ফি ও ইনভয়েস</h3>
                      {fees.data && (
                        <div className="flex flex-wrap gap-2 text-xs num">
                          <Badge tone="green">পরিশোধিত: ৳ {Number(fees.data.totalPaid || 0).toLocaleString('en-US')}</Badge>
                          <Badge tone={Number(fees.data.totalDue || 0) > 0 ? 'red' : 'gray'}>
                            মোট বকেয়া: ৳ {Number(fees.data.totalDue || 0).toLocaleString('en-US')}
                          </Badge>
                        </div>
                      )}
                    </div>
                    <LoadState loading={fees.loading} error={fees.error}>
                      {(fees.data?.invoices ?? []).length === 0 ? (
                        <EmptyState>কোনো ফি ইনভয়েস পাওয়া যায়নি।</EmptyState>
                      ) : (
                        <Table headers={['ইনভয়েস নং', 'বিবরণ', 'মাস', 'শেষ তারিখ', 'মোট', 'পরিশোধ', 'বকেয়া', 'অবস্থা']}>
                          {fees.data.invoices.map((inv) => {
                            const st = INV_STATUS[inv.status] ?? { label: inv.status, tone: 'gray' }
                            return (
                              <tr key={inv.id}>
                                <Td className="num text-xs font-medium">{inv.invoiceNumber}</Td>
                                <Td className="text-sm">{inv.title}</Td>
                                <Td className="num text-xs">{inv.billingMonth}</Td>
                                <Td className="num text-xs">{formatDate(inv.dueDate)}</Td>
                                <Td className="num">৳ {Number(inv.netAmount || 0).toLocaleString('en-US')}</Td>
                                <Td className="num">৳ {Number(inv.paidAmount || 0).toLocaleString('en-US')}</Td>
                                <Td className="num font-semibold">৳ {Number(inv.dueAmount || 0).toLocaleString('en-US')}</Td>
                                <Td>
                                  <Badge tone={st.tone}>{st.label}</Badge>
                                </Td>
                              </tr>
                            )
                          })}
                        </Table>
                      )}
                    </LoadState>
                  </Card>
                )}

                {tab === 'routine' && (
                  <Card className="space-y-4 p-5">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h3 className="text-base font-bold text-primary">ক্লাস রুটিন</h3>
                      <Button variant="secondary" size="sm" onClick={() => window.print()}>
                        প্রিন্ট করুন
                      </Button>
                    </div>
                    <LoadState loading={routine.loading} error={routine.error}>
                      {(routine.data ?? []).length === 0 || slots.length === 0 ? (
                        <EmptyState>এই শ্রেণির কোনো রুটিন এখনো বসানো হয়নি।</EmptyState>
                      ) : (
                        <RoutineGrid entries={routine.data} slots={slots} mode="section" canEdit={false} />
                      )}
                    </LoadState>
                  </Card>
                )}

                {tab === 'exam-routine' && (
                  <div className="space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <h3 className="text-base font-bold text-primary">পরীক্ষার রুটিন</h3>
                      <Button variant="secondary" size="sm" onClick={() => window.print()}>
                        প্রিন্ট করুন
                      </Button>
                    </div>
                    <LoadState loading={examRoutine.loading} error={examRoutine.error}>
                      <ExamRoutineList items={examRoutine.data} />
                    </LoadState>
                  </div>
                )}
              </div>
            )}
          </>
        )}
      </LoadState>
    </div>
  )
}
