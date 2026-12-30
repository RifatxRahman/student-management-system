import { useState } from 'react'
import { Badge, Card, EmptyState, LoadState, PageHeader, Table, Td } from '../components/ui.jsx'
import { useTabList } from '../hooks/useTabList.js'
import ExamRoutineList from '../components/ExamRoutineList.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { formatDate, relationLabel } from '../utils/format.js'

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

const PORTAL_TABS = [
  { key: 'attendance', label: 'হাজিরা (Attendance)' },
  { key: 'results', label: 'ফলাফল (Results)' },
  { key: 'fees', label: 'ফি ও বকেয়া (Fees)' },
  { key: 'exam-routine', label: 'পরীক্ষার রুটিন' },
]

function currentMonthIso() {
  const now = new Date()
  const y = now.getFullYear()
  const m = String(now.getMonth() + 1).padStart(2, '0')
  return `${y}-${m}`
}

export default function ParentPortalPage() {
  const { data, loading, error } = useQuery('/api/portal/me')
  const [selectedStudentId, setSelectedStudentId] = useState(null)
  const [tab, setTab] = useState('attendance')
  const [month, setMonth] = useState(currentMonthIso)
  const portalTabs = useTabList(PORTAL_TABS, tab, setTab, 'সন্তানের তথ্য')

  const guardian = data?.guardian
  const children = data?.children ?? []
  const notices = data?.notices ?? []

  const activeChild =
    children.find((c) => c.studentId === selectedStudentId) ?? children[0] ?? null

  const childId = activeChild?.studentId

  const attQuery = useQuery(
    childId && tab === 'attendance'
      ? `/api/portal/children/${childId}/attendance?month=${encodeURIComponent(month)}`
      : null,
  )
  const resultsQuery = useQuery(
    childId && tab === 'results' ? `/api/portal/children/${childId}/results` : null,
  )
  const feesQuery = useQuery(
    childId && tab === 'fees' ? `/api/portal/children/${childId}/fees` : null,
  )
  const examRoutineQuery = useQuery(
    childId && tab === 'exam-routine' ? `/api/portal/children/${childId}/exam-routine` : null,
  )

  return (
    <div className="space-y-6">
      <PageHeader
        title={guardian ? `স্বাগতম, ${guardian.fullName}` : 'অভিভাবক পোর্টাল'}
        subtitle={
          guardian
            ? `মোবাইল: ${guardian.phone}${guardian.address ? ` · ${guardian.address}` : ''}`
            : 'আপনার সন্তানের হাজিরা, ফলাফল ও ফি-র তথ্য'
        }
      />

      <LoadState loading={loading} error={error}>
        {notices.length > 0 && (
          <Card className="p-4 border-l-4 border-l-primary">
            <p className="text-xs font-semibold text-muted mb-1">স্কুল নোটিশ</p>
            <div className="space-y-1">
              {notices.map((n) => (
                <p key={n.id} className="text-sm text-primary">
                  • {n.title}
                </p>
              ))}
            </div>
          </Card>
        )}

        {children.length === 0 ? (
          <Card className="p-8">
            <EmptyState>আপনার অ্যাকাউন্টের সাথে এখনো কোনো শিক্ষার্থী সংযুক্ত নেই।</EmptyState>
          </Card>
        ) : (
          <>
            {/* সন্তানের কার্ড / সিলেক্টর */}
            <div role="group" aria-label="সন্তান নির্বাচন" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {children.map((ch) => {
                const isSelected = ch.studentId === activeChild?.studentId
                const att = ch.monthAttendance
                const pct =
                  att && att.total > 0
                    ? Math.round(((att.present + att.late) * 100) / att.total)
                    : null
                return (
                  <button
                    key={ch.studentId}
                    type="button"
                    aria-pressed={isSelected}
                    onClick={() => setSelectedStudentId(ch.studentId)}
                    className={`text-left rounded-2xl border p-4 transition-all focus-ring ${
                      isSelected
                        ? 'border-primary bg-surface shadow-sm ring-1 ring-primary'
                        : 'border-hairline bg-surface hover:border-primary/40'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-bold text-primary font-display">{ch.fullName}</p>
                        <p className="text-xs text-muted num">
                          ID: {ch.studentCode} · {relationLabel(ch.relation)}
                        </p>
                      </div>
                      {isSelected && <Badge tone="green">নির্বাচিত</Badge>}
                    </div>

                    <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-hairline pt-2.5 text-xs">
                      <span>
                        {ch.className ? `${ch.className} (${ch.sectionName})` : 'ভর্তি নেই'}
                        {ch.rollNumber != null && <span className="num"> · রোল {ch.rollNumber}</span>}
                      </span>
                      <span className="num font-semibold">
                        বকেয়া: ৳ {Number(ch.outstandingDue || 0).toLocaleString('en-US')}
                      </span>
                    </div>
                    <p className="mt-1 text-[11px] text-muted num">
                      চলতি মাসের উপস্থিতি: {pct != null ? `${pct}% (${att.present}/${att.total})` : 'তথ্য নেই'}
                    </p>
                  </button>
                )
              })}
            </div>

            {activeChild && (
              <div className="space-y-4">
                {/* ট্যাব বার (Underline Tabs) */}
                <div {...portalTabs.tabListProps} className="flex flex-wrap gap-6 border-b border-hairline">
                  {PORTAL_TABS.map((item, index) => (
                    <button key={item.key} {...portalTabs.getTabProps(item, index)}>
                      {item.label}
                    </button>
                  ))}
                </div>

                <div {...portalTabs.tabPanelProps} className="space-y-4 rounded-lg focus-ring">
                {/* ১. হাজিরা ট্যাব */}
                {tab === 'attendance' && (
                  <Card className="p-5 space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div>
                        <h3 className="text-base font-bold text-primary">
                          {activeChild.fullName} — মাসিক হাজিরা
                        </h3>
                        {attQuery.data && (
                          <div className="mt-2 flex flex-wrap gap-2 text-xs">
                            <Badge tone="green">উপস্থিত: {attQuery.data.present}</Badge>
                            <Badge tone="red">অনুপস্থিত: {attQuery.data.absent}</Badge>
                            <Badge tone="amber">বিলম্ব: {attQuery.data.late}</Badge>
                            <Badge tone="gray">ছুটি: {attQuery.data.leave}</Badge>
                            <Badge tone="brand">হার: {attQuery.data.percentage}%</Badge>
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

                    <LoadState loading={attQuery.loading} error={attQuery.error}>
                      {(attQuery.data?.days ?? []).length === 0 ? (
                        <EmptyState>এই মাসে কোনো হাজিরার রেকর্ড পাওয়া যায়নি।</EmptyState>
                      ) : (
                        <Table headers={['তারিখ', 'অবস্থা', 'মন্তব্য']}>
                          {attQuery.data.days.map((d) => {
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

                {/* ২. ফলাফল ট্যাব */}
                {tab === 'results' && (
                  <Card className="p-5 space-y-4">
                    <h3 className="text-base font-bold text-primary">
                      {activeChild.fullName} — প্রকাশিত পরীক্ষার ফলাফল
                    </h3>
                    <LoadState loading={resultsQuery.loading} error={resultsQuery.error}>
                      {(resultsQuery.data?.results ?? []).length === 0 ? (
                        <EmptyState>এখনো কোনো প্রকাশিত পরীক্ষার ফলাফল নেই।</EmptyState>
                      ) : (
                        <Table headers={['পরীক্ষা', 'সেশন ও শ্রেণি', 'মোট নম্বর', 'গড়', 'GPA / গ্রেড', 'মেধাক্রম', 'ফলাফল']}>
                          {resultsQuery.data.results.map((r) => (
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
                                <Badge tone={r.passed ? 'green' : 'red'}>
                                  {r.passed ? 'উত্তীর্ণ' : 'অনুত্তীর্ণ'}
                                </Badge>
                              </Td>
                            </tr>
                          ))}
                        </Table>
                      )}
                    </LoadState>
                  </Card>
                )}

                {/* ৩. ফি ও বকেয়া ট্যাব */}
                {tab === 'fees' && (
                  <Card className="p-5 space-y-4">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <h3 className="text-base font-bold text-primary">
                        {activeChild.fullName} — ফি ও ইনভয়েস
                      </h3>
                      {feesQuery.data && (
                        <div className="flex flex-wrap gap-2 text-xs num">
                          <Badge tone="green">
                            পরিশোধিত: ৳ {Number(feesQuery.data.totalPaid || 0).toLocaleString('en-US')}
                          </Badge>
                          <Badge tone={Number(feesQuery.data.totalDue || 0) > 0 ? 'red' : 'gray'}>
                            মোট বকেয়া: ৳ {Number(feesQuery.data.totalDue || 0).toLocaleString('en-US')}
                          </Badge>
                        </div>
                      )}
                    </div>

                    <LoadState loading={feesQuery.loading} error={feesQuery.error}>
                      {(feesQuery.data?.invoices ?? []).length === 0 ? (
                        <EmptyState>কোনো ফি ইনভয়েস পাওয়া যায়নি।</EmptyState>
                      ) : (
                        <Table headers={['ইনভয়েস নং', 'বিবরণ', 'মাস', 'শেষ তারিখ', 'মোট', 'পরিশোধ', 'বকেয়া', 'অবস্থা']}>
                          {feesQuery.data.invoices.map((inv) => {
                            const st = INV_STATUS[inv.status] ?? { label: inv.status, tone: 'gray' }
                            return (
                              <tr key={inv.id}>
                                <Td className="num text-xs font-medium">{inv.invoiceNumber}</Td>
                                <Td className="text-sm">{inv.title}</Td>
                                <Td className="num text-xs">{inv.billingMonth}</Td>
                                <Td className="num text-xs">{formatDate(inv.dueDate)}</Td>
                                <Td className="num">৳ {Number(inv.netAmount || 0).toLocaleString('en-US')}</Td>
                                <Td className="num">৳ {Number(inv.paidAmount || 0).toLocaleString('en-US')}</Td>
                                <Td className="num font-semibold">
                                  ৳ {Number(inv.dueAmount || 0).toLocaleString('en-US')}
                                </Td>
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

                {/* ৪. পরীক্ষার রুটিন ট্যাব */}
                {tab === 'exam-routine' && (
                  <LoadState loading={examRoutineQuery.loading} error={examRoutineQuery.error}>
                    <ExamRoutineList items={examRoutineQuery.data} />
                  </LoadState>
                )}
                </div>
              </div>
            )}
          </>
        )}
      </LoadState>
    </div>
  )
}
