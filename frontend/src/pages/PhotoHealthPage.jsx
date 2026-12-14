import { useState } from 'react'
import { Link } from 'react-router'
import { Badge, Button, Card, EmptyState, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function PhotoHealthPage() {
  const [filter, setFilter] = useState('ALL')
  const [entityType, setEntityType] = useState('ALL')
  const report = useQuery('/api/admin/photo-health')

  const d = report.data
  const filtered = (d?.issues ?? []).filter((item) => {
    if (entityType !== 'ALL' && item.entityType !== entityType) return false
    if (filter !== 'ALL' && item.issue !== filter) return false
    return true
  })

  return (
    <div className="space-y-6">
      <PageHeader
        title="ছবি স্বাস্থ্য পরীক্ষা (Photo Storage Health)"
        subtitle="কোন শিক্ষার্থী বা শিক্ষকের ছবি আপলোড করা নেই বা ফাইল হারিয়ে গেছে তা এখান থেকে দেখুন"
        action={
          <Button variant="secondary" onClick={report.reload}>
            আবার পরীক্ষা করুন
          </Button>
        }
      />

      <LoadState loading={report.loading} error={report.error}>
        {d && (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <Card className="p-4">
                <p className="text-xs text-muted">সক্রিয় শিক্ষার্থী</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.healthyStudents} / {d.totalStudents}
                </p>
                <p className="mt-1 text-[11px] text-muted">স্বাস্থ্যকর ছবি রয়েছে</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">শিক্ষার্থী: ছবি নেই / ফাইল নষ্ট</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.missingStudentPhotos} / {d.brokenStudentFiles}
                </p>
                <p className="mt-1 text-[11px] text-muted">আপলোড প্রয়োজন</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">সক্রিয় শিক্ষক</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.healthyTeachers} / {d.totalTeachers}
                </p>
                <p className="mt-1 text-[11px] text-muted">স্বাস্থ্যকর ছবি রয়েছে</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">শিক্ষক: ছবি নেই / ফাইল নষ্ট</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.missingTeacherPhotos} / {d.brokenTeacherFiles}
                </p>
                <p className="mt-1 text-[11px] text-muted">আপলোড প্রয়োজন</p>
              </Card>
            </div>

            <Card className="p-4 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap gap-2">
                  {[
                    ['ALL', 'সব'],
                    ['STUDENT', 'শিক্ষার্থী'],
                    ['TEACHER', 'শিক্ষক'],
                  ].map(([k, label]) => (
                    <Button
                      key={k}
                      size="sm"
                      variant={entityType === k ? 'primary' : 'secondary'}
                      onClick={() => setEntityType(k)}
                    >
                      {label}
                    </Button>
                  ))}
                </div>

                <div className="flex flex-wrap gap-2">
                  {[
                    ['ALL', `সব সমস্যা (${d.issues.length})`],
                    ['MISSING_PHOTO', 'ছবি আপলোড নেই'],
                    ['BROKEN_FILE', 'ডিস্কে ফাইল পাওয়া যায়নি'],
                  ].map(([k, label]) => (
                    <Button
                      key={k}
                      size="sm"
                      variant={filter === k ? 'primary' : 'secondary'}
                      onClick={() => setFilter(k)}
                    >
                      {label}
                    </Button>
                  ))}
                </div>
              </div>

              {filtered.length === 0 ? (
                <EmptyState
                  title="কোনো ছবির সমস্যা পাওয়া যায়নি"
                  hint="সকল সক্রিয় শিক্ষার্থী ও শিক্ষকের ছবি ডিস্কে সঠিকভাবে সংরক্ষিত আছে।"
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead>
                      <tr className="border-b border-hairline text-xs text-muted">
                        <th className="py-2 pr-3">ধরন</th>
                        <th className="py-2 pr-3">আইডি</th>
                        <th className="py-2 pr-3">নাম</th>
                        <th className="py-2 pr-3">মোবাইল</th>
                        <th className="py-2 pr-3">অবস্থা</th>
                        <th className="py-2 text-right">কার্যক্রম</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-hairline">
                      {filtered.map((item) => (
                        <tr key={`${item.entityType}-${item.id}`}>
                          <td className="py-2.5 pr-3 font-medium">
                            {item.entityType === 'STUDENT' ? 'শিক্ষার্থী' : 'শিক্ষক'}
                          </td>
                          <td className="py-2.5 pr-3 font-mono tabular-nums">{item.code || '—'}</td>
                          <td className="py-2.5 pr-3 font-semibold text-primary">{item.fullName}</td>
                          <td className="py-2.5 pr-3 font-mono tabular-nums text-muted">
                            {item.phone || '—'}
                          </td>
                          <td className="py-2.5 pr-3">
                            {item.issue === 'BROKEN_FILE' ? (
                              <Badge tone="red">ফাইল পাওয়া যায়নি</Badge>
                            ) : (
                              <Badge tone="amber">ছবি নেই</Badge>
                            )}
                          </td>
                          <td className="py-2.5 text-right">
                            <Link
                              to={
                                item.entityType === 'STUDENT'
                                  ? `/students/${item.id}`
                                  : `/teachers/${item.id}`
                              }
                              className="inline-flex items-center rounded-lg border border-hairline bg-subtle px-3 py-1 text-xs font-medium text-primary hover:bg-strong"
                            >
                              ছবি আপলোড করুন
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          </>
        )}
      </LoadState>
    </div>
  )
}
