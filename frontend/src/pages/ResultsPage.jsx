import { useMemo, useState } from 'react'
import { Link, useParams } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { Alert, Badge, Card, EmptyState, LoadState, PageHeader, SelectField, Table, Td } from '../components/ui.jsx'
import { useExamPicker } from '../hooks/useExamPicker.js'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, plain } from '../utils/format.js'

const LINK_BUTTON =
  'rounded-lg bg-[var(--surface-subtle)] px-4 py-2 text-sm font-medium text-[var(--ink-primary)] border border-[var(--border-hairline)] hover:bg-[var(--surface-hover)] transition-colors'

export default function ResultsPage() {
  const { examId: paramExamId } = useParams()
  const { examId, exams, selectedExamId, setSelectedExamId, examsLoading, hasParam } = useExamPicker(paramExamId, {
    preferPublished: true,
  })
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'
  const exam = useQuery(examId ? `/api/exams/${examId}` : null)
  const [sectionChoice, setSectionChoice] = useState('')
  const [activeTab, setActiveTab] = useState('LIST') // 'LIST' | 'ANALYSIS'
  const [sortBy, setSortBy] = useState('MERIT') // 'MERIT' | 'ROLL'

  // Admin: ক্লাসের সব সেকশন। শিক্ষক: মার্কস এন্ট্রির তালিকা থেকে তাঁর সেকশনগুলো (একই সেকশন একবার)
  const adminSections = useQuery(isAdmin && exam.data ? `/api/classes/${exam.data.exam.classId}/sections` : null)
  const teacherTargets = useQuery(!isAdmin && examId ? `/api/marks/targets?examId=${examId}` : null)

  // eslint-disable-next-line no-useless-assignment
  let sectionOptions = []
  if (isAdmin) {
    sectionOptions = [
      { value: '', label: 'সব সেকশন (পুরো ক্লাস)' },
      ...(adminSections.data ?? []).filter((s) => s.active).map((s) => ({ value: String(s.id), label: s.name })),
    ]
  } else {
    const seen = new Set()
    sectionOptions = [{ value: '', label: 'বাছুন' }]
    for (const target of teacherTargets.data ?? []) {
      if (!seen.has(target.sectionId)) {
        seen.add(target.sectionId)
        sectionOptions.push({ value: String(target.sectionId), label: `${target.className} / ${target.sectionName}` })
      }
    }
  }

  // শিক্ষকের একটাই সেকশন থাকলে নিজে থেকে সেটাই বাছা হয়
  const onlyOne = !isAdmin && sectionOptions.length === 2 ? sectionOptions[1].value : ''
  const sectionId = sectionChoice || onlyOne
  const canLoad = Boolean(examId) && (isAdmin || Boolean(sectionId))
  const sectionQuery = sectionId ? `?sectionId=${sectionId}` : ''

  const results = useQuery(canLoad ? `/api/exams/${examId}/results${sectionQuery}` : null)
  const analysis = useQuery(canLoad ? `/api/exams/${examId}/analysis${sectionQuery}` : null)

  const sortedRows = useMemo(() => {
    const list = results.data ?? []
    if (sortBy === 'MERIT') return list
    return list
      .slice()
      .sort((a, b) => (a.sectionName || '').localeCompare(b.sectionName || '', 'bn') || a.rollNumber - b.rollNumber)
  }, [results.data, sortBy])

  const toppers = useMemo(() => {
    const list = (results.data ?? []).filter((r) => r.passed)
    return list.slice(0, 3)
  }, [results.data])

  return (
    <>
      <div className="mb-3">
        <Link to={hasParam ? `/exams/${examId}` : '/exams'} className="text-sm text-[var(--ink-secondary)] hover:text-[var(--ink-primary)] transition-colors">
          ← {hasParam ? 'পরীক্ষায় ফিরে যান' : 'সব পরীক্ষা'}
        </Link>
      </div>

      <PageHeader
        title="ফলাফল ও বিশ্লেষণ"
        subtitle={exam.data ? `${exam.data.exam.name} · ${exam.data.exam.className} · ${exam.data.exam.sessionName}` : undefined}
        action={
          canLoad && (
            <div className="flex flex-wrap gap-2">
              <Link to={`/exams/${examId}/marksheets${sectionQuery}`} className={LINK_BUTTON}>
                মার্কশিট প্রিন্ট
              </Link>
              <Link to={`/exams/${examId}/result-sheet${sectionQuery}`} className={LINK_BUTTON}>
                ট্যাবুলেশন / রেজাল্ট শিট প্রিন্ট
              </Link>
            </div>
          )
        }
      />

      <Card className="mb-4 p-4">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className={`grid w-full gap-3 ${hasParam ? 'max-w-sm' : 'max-w-2xl sm:grid-cols-2'}`}>
            {!hasParam && (
              <SelectField
                label="পরীক্ষা"
                options={exams.map((ex) => ({
                  value: String(ex.id),
                  label: `${ex.name} (${ex.className} · ${ex.sessionName})`,
                }))}
                value={selectedExamId}
                onChange={(event) => {
                  setSelectedExamId(event.target.value)
                  setSectionChoice('')
                }}
              />
            )}
            <SelectField
              label="সেকশন"
              options={sectionOptions}
              value={sectionId}
              onChange={(event) => setSectionChoice(event.target.value)}
            />
          </div>

          {canLoad && (
            <div className="flex flex-wrap items-center gap-3">
              {activeTab === 'LIST' && (
                <div className="inline-flex rounded-lg border border-hairline bg-subtle p-0.5 text-xs">
                  <button
                    type="button"
                    onClick={() => setSortBy('MERIT')}
                    className={`rounded-md px-3 py-1.5 font-semibold transition ${
                      sortBy === 'MERIT' ? 'bg-surface text-primary shadow-xs' : 'text-secondary hover:text-primary'
                    }`}
                  >
                    মেধাক্রম অনুযায়ী
                  </button>
                  <button
                    type="button"
                    onClick={() => setSortBy('ROLL')}
                    className={`rounded-md px-3 py-1.5 font-semibold transition ${
                      sortBy === 'ROLL' ? 'bg-surface text-primary shadow-xs' : 'text-secondary hover:text-primary'
                    }`}
                  >
                    রোল অনুযায়ী
                  </button>
                </div>
              )}

              <div className="inline-flex rounded-lg border border-hairline bg-subtle p-0.5 text-xs">
                <button
                  type="button"
                  onClick={() => setActiveTab('LIST')}
                  className={`rounded-md px-3 py-1.5 font-semibold transition ${
                    activeTab === 'LIST' ? 'bg-accent text-accent-contrast' : 'text-secondary hover:text-primary'
                  }`}
                >
                  ফলাফল ও মেধাক্রম
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab('ANALYSIS')}
                  className={`rounded-md px-3 py-1.5 font-semibold transition ${
                    activeTab === 'ANALYSIS' ? 'bg-accent text-accent-contrast' : 'text-secondary hover:text-primary'
                  }`}
                >
                  ফলাফল বিশ্লেষণ
                </button>
              </div>
            </div>
          )}
        </div>
      </Card>

      {!examId && !examsLoading && (
        <Card>
          <EmptyState>কোনো পরীক্ষা পাওয়া যায়নি। আগে &ldquo;পরীক্ষা ও ফল&rdquo; পাতা থেকে পরীক্ষা তৈরি ও প্রকাশ করুন।</EmptyState>
        </Card>
      )}

      {Boolean(examId) && !canLoad && (
        <Card>
          <EmptyState>
            {teacherTargets.loading
              ? 'লোড হচ্ছে...'
              : sectionOptions.length <= 1
                ? 'এই পরীক্ষায় আপনার জন্য কোনো সেকশন নেই। Admin-কে বলুন আপনাকে বরাদ্দ দিতে।'
                : 'ফল দেখতে ওপর থেকে একটা সেকশন বাছুন।'}
          </EmptyState>
        </Card>
      )}

      {canLoad && activeTab === 'LIST' && (
        <>
          {toppers.length > 0 && (
            <div className="mb-4 grid gap-3 sm:grid-cols-3">
              {toppers.map((t) => (
                <Card key={t.enrollmentId} className="p-4">
                  <div className="flex items-center justify-between gap-2">
                    <Badge tone="green">
                      মেধাক্রম {bnNumber(sectionId ? t.positionInSection : t.positionInClass)}
                    </Badge>
                    <span className="text-xs font-semibold text-secondary tabular-nums">
                      GPA {Number(t.gpa).toFixed(2)} ({t.grade})
                    </span>
                  </div>
                  <p className="mt-2 text-sm font-semibold text-primary">{t.studentName}</p>
                  <p className="text-xs text-secondary tabular-nums">
                    {t.sectionName} · রোল {plain(t.rollNumber)} · মোট {plain(t.totalMarks)} / {plain(t.totalFullMarks)}
                  </p>
                </Card>
              ))}
            </div>
          )}

          <Card>
            <LoadState loading={results.loading} error={results.error}>
              {sortedRows.length === 0 ? (
                <EmptyState>কোনো ফল পাওয়া যায়নি।</EmptyState>
              ) : (
                <Table
                  headers={['শাখা', 'রোল', 'নাম', 'আইডি', 'মোট', 'গড়', 'GPA', 'গ্রেড', 'ফল', 'শ্রেণিতে', 'শাখায়', '']}
                >
                  {sortedRows.map((row) => (
                    <tr key={row.enrollmentId}>
                      <Td>{row.sectionName}</Td>
                      <Td>{row.rollNumber}</Td>
                      <Td className="font-medium text-[var(--ink-primary)]">{row.studentName}</Td>
                      <Td className="font-mono text-xs text-[var(--ink-secondary)]">{row.studentCode}</Td>
                      <Td>
                        {plain(row.totalMarks)} / {plain(row.totalFullMarks)}
                      </Td>
                      <Td>{plain(row.averageMarks)}</Td>
                      <Td>{Number(row.gpa).toFixed(2)}</Td>
                      <Td>{row.grade}</Td>
                      <Td>
                        <Badge tone={row.passed ? 'green' : 'red'}>{row.passed ? 'পাস' : 'ফেল'}</Badge>
                      </Td>
                      <Td>{row.passed ? row.positionInClass : '—'}</Td>
                      <Td>{row.passed ? row.positionInSection : '—'}</Td>
                      <Td>
                        <Link
                          to={`/exams/${examId}/marksheets?sectionId=${row.sectionId}&enrollmentId=${row.enrollmentId}`}
                          className="text-xs font-medium text-muted hover:text-primary hover:underline"
                        >
                          মার্কশিট
                        </Link>
                      </Td>
                    </tr>
                  ))}
                </Table>
              )}
            </LoadState>
          </Card>

          {results.data && (
            <div className="mt-4">
              <Alert type="info">
                মেধাক্রম শুধু পাস করাদের মধ্যে, আগে GPA আর সমান হলে মোট নম্বর দিয়ে। দুজনের দুটোই সমান হলে একই অবস্থান (১, ২, ২,
                ৪...)। ফেল করাদের অবস্থান নেই।
              </Alert>
            </div>
          )}
        </>
      )}

      {canLoad && activeTab === 'ANALYSIS' && (
        <LoadState loading={analysis.loading} error={analysis.error}>
          {analysis.data && (
            <div className="space-y-4">
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
                <Card className="p-4">
                  <p className="text-xs text-secondary">মোট পরীক্ষার্থী</p>
                  <p className="mt-1 text-2xl font-bold text-primary tabular-nums">{bnNumber(analysis.data.totalStudents)}</p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-secondary">উত্তীর্ণ (Pass)</p>
                  <p className="mt-1 text-2xl font-bold text-primary tabular-nums">
                    {bnNumber(analysis.data.passedCount)}{' '}
                    <span className="text-sm font-semibold text-secondary">({bnNumber(analysis.data.passRate)}%)</span>
                  </p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-secondary">অনুত্তীর্ণ (Fail)</p>
                  <p className="mt-1 text-2xl font-bold text-primary tabular-nums">{bnNumber(analysis.data.failedCount)}</p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-secondary">গড় GPA</p>
                  <p className="mt-1 text-2xl font-bold text-primary tabular-nums">{bnNumber(analysis.data.averageGpa, 2, 2)}</p>
                </Card>
                <Card className="p-4">
                  <p className="text-xs text-secondary">সর্বোচ্চ মোট নম্বর</p>
                  <p className="mt-1 text-2xl font-bold text-primary tabular-nums">{bnNumber(analysis.data.highestTotal)}</p>
                </Card>
              </div>

              <Card className="p-4">
                <h2 className="mb-3 text-sm font-semibold text-primary">গ্রেডভিত্তিক পরিসংখ্যান</h2>
                <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-4">
                  {(analysis.data.gradeDistribution ?? []).map((g) => (
                    <div key={g.grade} className="rounded-xl border border-hairline bg-subtle p-3">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-bold text-primary">{g.grade}</span>
                        <span className="text-secondary tabular-nums">
                          {bnNumber(g.count)} জন ({bnNumber(g.percentage)}%)
                        </span>
                      </div>
                      <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-surface">
                        <div
                          className="h-full rounded-full bg-accent"
                          style={{ width: `${Math.min(100, Number(g.percentage) || 0)}%` }}
                        />
                      </div>
                    </div>
                  ))}
                </div>
              </Card>

              <Card>
                <div className="border-b border-hairline px-4 py-3">
                  <h2 className="text-sm font-semibold text-primary">বিষয়ভিত্তিক ফলাফল বিশ্লেষণ</h2>
                </div>
                {(analysis.data.subjectAnalysis ?? []).length === 0 ? (
                  <EmptyState>বিষয়ভিত্তিক বিশ্লেষণ পাওয়া যায়নি।</EmptyState>
                ) : (
                  <Table headers={['বিষয়', 'পূর্ণমান', 'উপস্থিত', 'অনুপস্থিত', 'পাস', 'ফেল', 'পাসের হার', 'সর্বোচ্চ', 'গড়']}>
                    {analysis.data.subjectAnalysis.map((s) => (
                      <tr key={s.examSubjectId}>
                        <Td className="font-medium text-primary">
                          {s.subjectName}
                          {s.optional ? ' (ঐচ্ছিক)' : ''}
                        </Td>
                        <Td className="tabular-nums">{bnNumber(s.fullMarks)}</Td>
                        <Td className="tabular-nums">{bnNumber(s.appearedCount)}</Td>
                        <Td className="tabular-nums">{bnNumber(s.absentCount)}</Td>
                        <Td className="tabular-nums">{bnNumber(s.passedCount)}</Td>
                        <Td className="tabular-nums">{bnNumber(s.failedCount)}</Td>
                        <Td className="tabular-nums font-semibold">{bnNumber(s.passRate)}%</Td>
                        <Td className="tabular-nums">{bnNumber(s.highestMarks)}</Td>
                        <Td className="tabular-nums">{bnNumber(s.averageMarks)}</Td>
                      </tr>
                    ))}
                  </Table>
                )}
              </Card>
            </div>
          )}
        </LoadState>
      )}
    </>
  )
}
