import { Link } from 'react-router'
import { Badge, Button, Card, EmptyState, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function HeadmasterMonitoringPage() {
  const res = useQuery('/api/admin/monitoring')
  const d = res.data

  return (
    <div className="space-y-6">
      <PageHeader
        title="প্রধান শিক্ষক মনিটরিং (Headmaster View)"
        subtitle={
          d
            ? `তারিখ: ${d.date} · সক্রিয় শিক্ষাবর্ষ: ${d.activeSessionName}`
            : 'আজকের শ্রেণি ও শিক্ষক হাজিরা, পরীক্ষা ও হিসাবের একনজর সারসংক্ষেপ'
        }
        action={
          <Button variant="secondary" onClick={res.reload}>
            রিফ্রেশ করুন
          </Button>
        }
      />

      <LoadState loading={res.loading} error={res.error}>
        {d && (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <Card className="p-4">
                <p className="text-xs text-muted">শিক্ষক উপস্থিতি (আজ)</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.teacherSummary.present + d.teacherSummary.late} / {d.teacherSummary.totalActive}
                </p>
                <p className="mt-1 text-[11px] text-muted tabular-nums">
                  অনুপস্থিত: {d.teacherSummary.absent} · ছুটি: {d.teacherSummary.onLeave} · বাকি:{' '}
                  {d.teacherSummary.notMarked}
                </p>
              </Card>

              <Card className="p-4">
                <p className="text-xs text-muted">হাজিরা নেওয়া হয়েছে (সেকশন)</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.sectionAttendances.filter((s) => s.marked).length} / {d.sectionAttendances.length}
                </p>
                <p className="mt-1 text-[11px] text-muted">সক্রিয় সেকশনের আজকের অবস্থা</p>
              </Card>

              <Card className="p-4">
                <p className="text-xs text-muted">অপেক্ষমাণ ছুটির আবেদন</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.pendingLeaveApplications} টি
                </p>
                <Link to="/leaves" className="mt-1 inline-block text-[11px] font-semibold text-muted hover:text-primary">
                  আবেদন দেখুন →
                </Link>
              </Card>

              <Card className="p-4">
                <p className="text-xs text-muted">মোট বকেয়া ফি</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  ৳ {Number(d.totalUnpaidDues || 0).toLocaleString('en-US')}
                </p>
                <Link to="/fee-collection" className="mt-1 inline-block text-[11px] font-semibold text-muted hover:text-primary">
                  বকেয়া ও আদায় →
                </Link>
              </Card>
            </div>

            {d.branchComparison?.length > 0 && (
              <Card className="p-5 space-y-4">
                <div className="flex items-center justify-between border-b border-hairline pb-3">
                  <div>
                    <h2 className="text-sm font-bold text-primary">শাখাভিত্তিক তুলনা</h2>
                    <p className="mt-0.5 text-xs text-muted">
                      প্রতিটি শাখার সক্রিয় সেকশন, শিক্ষার্থী, আজকের উপস্থিতি ও বকেয়া ফি এক নজরে
                    </p>
                  </div>
                  <Link to="/fee-collection" className="text-xs font-semibold text-muted hover:text-primary">
                    ফি আদায় পাতা →
                  </Link>
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead>
                      <tr className="border-b border-hairline text-xs text-muted">
                        <th className="py-2 pr-3">শাখা</th>
                        <th className="py-2 pr-3 text-right">সক্রিয় সেকশন</th>
                        <th className="py-2 pr-3 text-right">শিক্ষার্থী</th>
                        <th className="py-2 pr-3 text-right">আজ হাজিরা</th>
                        <th className="py-2 pr-3 text-right">উপস্থিতির হার</th>
                        <th className="py-2 text-right">মোট বকেয়া</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-hairline tabular-nums">
                      {d.branchComparison.map((b) => (
                        <tr key={b.institutionId ?? 'unassigned'}>
                          <td className="py-2.5 pr-3 font-medium text-primary">
                            {b.institutionName}
                            {b.institutionCode && (
                              <span className="ml-1.5 font-mono text-[11px] text-muted">{b.institutionCode}</span>
                            )}
                          </td>
                          <td className="py-2.5 pr-3 text-right">{b.activeSections}</td>
                          <td className="py-2.5 pr-3 text-right">{b.totalStudents}</td>
                          <td className="py-2.5 pr-3 text-right">
                            {b.markedSections} / {b.activeSections} সেকশন
                          </td>
                          <td className="py-2.5 pr-3 text-right">
                            {b.markedSections > 0 ? (
                              <Badge tone={Number(b.todayAttendancePercent) >= 75 ? 'green' : 'amber'}>
                                {Number(b.todayAttendancePercent).toFixed(1)}%
                              </Badge>
                            ) : (
                              <Badge tone="gray">নেওয়া হয়নি</Badge>
                            )}
                          </td>
                          <td className="py-2.5 text-right font-medium text-primary">
                            ৳ {Number(b.dueAmount || 0).toLocaleString('en-US')}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </Card>
            )}

            <div className="grid gap-6 lg:grid-cols-3">
              <Card className="p-5 lg:col-span-2 space-y-4">
                <div className="flex items-center justify-between border-b border-hairline pb-3">
                  <h2 className="text-sm font-bold text-primary">শ্রেণি ও সেকশনভিত্তিক আজকের হাজিরা</h2>
                  <Link to="/attendance" className="text-xs font-semibold text-muted hover:text-primary">
                    হাজিরা পাতা →
                  </Link>
                </div>

                {d.sectionAttendances.length === 0 ? (
                  <EmptyState title="কোনো সক্রিয় সেকশন পাওয়া যায়নি" />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-sm text-left">
                      <thead>
                        <tr className="border-b border-hairline text-xs text-muted">
                          <th className="py-2 pr-3">শ্রেণি / সেকশন</th>
                          <th className="py-2 pr-3 text-right">মোট</th>
                          <th className="py-2 pr-3 text-right">উপস্থিত</th>
                          <th className="py-2 pr-3 text-right">অনুপস্থিত</th>
                          <th className="py-2 text-right">অবস্থা</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-hairline tabular-nums">
                        {d.sectionAttendances.map((s) => (
                          <tr key={s.sectionId}>
                            <td className="py-2.5 pr-3 font-medium text-primary">
                              {s.className} — {s.sectionName}
                            </td>
                            <td className="py-2.5 pr-3 text-right">{s.totalEnrolled}</td>
                            <td className="py-2.5 pr-3 text-right">{s.marked ? s.present + s.late : '—'}</td>
                            <td className="py-2.5 pr-3 text-right">{s.marked ? s.absent : '—'}</td>
                            <td className="py-2.5 text-right">
                              {s.marked ? (
                                <Badge tone={Number(s.percentage) >= 75 ? 'green' : 'amber'}>
                                  {Number(s.percentage).toFixed(1)}%
                                </Badge>
                              ) : (
                                <Badge tone="gray">নেওয়া হয়নি</Badge>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>

              <Card className="p-5 space-y-4">
                <div className="flex items-center justify-between border-b border-hairline pb-3">
                  <h2 className="text-sm font-bold text-primary">সাম্প্রতিক পরীক্ষা</h2>
                  <Link to="/exams" className="text-xs font-semibold text-muted hover:text-primary">
                    সব পরীক্ষা →
                  </Link>
                </div>

                {d.recentExams.length === 0 ? (
                  <EmptyState title="কোনো পরীক্ষা নেই" />
                ) : (
                  <div className="divide-y divide-hairline">
                    {d.recentExams.map((ex) => (
                      <Link
                        key={ex.id}
                        to={`/exams/${ex.id}`}
                        className="flex items-center justify-between gap-2 py-2.5 hover:bg-subtle rounded-lg px-2 transition-colors"
                      >
                        <div className="min-w-0">
                          <p className="truncate text-sm font-medium text-primary">{ex.name}</p>
                          <p className="text-xs text-muted">{ex.className}</p>
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0">
                          <Badge tone={ex.status === 'PUBLISHED' ? 'green' : 'amber'}>
                            {ex.status === 'PUBLISHED' ? 'প্রকাশিত' : 'খসড়া'}
                          </Badge>
                          {ex.locked && <Badge tone="red">লক</Badge>}
                        </div>
                      </Link>
                    ))}
                  </div>
                )}
              </Card>
            </div>
          </>
        )}
      </LoadState>
    </div>
  )
}
