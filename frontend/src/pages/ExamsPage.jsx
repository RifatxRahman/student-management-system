import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { ExamCreateModal } from '../components/ExamModals.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { examStatusInfo, examTypeLabel } from '../utils/format.js'

export default function ExamsPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const focusAction = searchParams.get('focus') || ''
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'
  const sessions = useQuery(isAdmin ? '/api/sessions' : '/api/teachers/me/sessions')
  const classes = useQuery(isAdmin ? '/api/classes' : '/api/teachers/me/classes')
  const [sessionFilter, setSessionFilter] = useState('') // '' = সক্রিয় সেশন, 'all' = সব সেশন
  const [classFilter, setClassFilter] = useState('')
  const [creating, setCreating] = useState(false)

  const sessionList = sessions.data ?? []
  const activeSession = sessionList.find((s) => s.active)
  let sessionId = ''
  if (sessionFilter && sessionFilter !== 'all') {
    sessionId = sessionFilter
  } else if (!sessionFilter && activeSession) {
    sessionId = String(activeSession.id)
  }

  const params = new URLSearchParams()
  if (sessionId) params.set('sessionId', sessionId)
  if (classFilter) params.set('classId', classFilter)
  const query = params.toString()
  // সেশনের তালিকা আসার আগে আনি না (নইলে প্রথমে সব, পরে ছাঁকা, এমন ঝিলিক দেখা যায়)
  const exams = useQuery(sessions.loading ? null : `/api/exams${query ? `?${query}` : ''}`)

  const sessionOptions = [
    { value: '', label: activeSession ? `সক্রিয় সেশন (${activeSession.name})` : 'সব সেশন' },
    ...sessionList.map((s) => ({ value: String(s.id), label: s.name })),
    { value: 'all', label: 'সব সেশন' },
  ]
  const classOptions = [
    { value: '', label: 'সব ক্লাস' },
    ...(classes.data ?? []).map((c) => ({ value: String(c.id), label: c.name })),
  ]

  return (
    <>
      <PageHeader
        title="পরীক্ষা"
        subtitle="পরীক্ষার তালিকা, বিষয়, মার্কস এন্ট্রি ও ফল"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => navigate('/documents/combined-marksheet')}>
              সমন্বিত মার্কশিট (Grand Final)
            </Button>
            <Button variant="secondary" onClick={() => navigate('/documents/result-summary')}>
              ফলাফল সামারি (Boys/Girls)
            </Button>
            {isAdmin && <Button onClick={() => setCreating(true)}>নতুন পরীক্ষা</Button>}
          </div>
        }
      />

      <Card className="mb-4 p-4">
        <div className="grid gap-3 sm:grid-cols-2">
          <SelectField
            label="সেশন"
            options={sessionOptions}
            value={sessionFilter}
            onChange={(event) => setSessionFilter(event.target.value)}
          />
          <SelectField
            label="ক্লাস"
            options={classOptions}
            value={classFilter}
            onChange={(event) => setClassFilter(event.target.value)}
          />
        </div>
      </Card>

      {focusAction && (
        <div className="mb-4">
          <Alert type="info">
            {focusAction === 'admit-cards' && 'যে পরীক্ষার প্রবেশপত্র প্রিন্ট করতে চান, নিচের তালিকা থেকে তার পাশে "প্রবেশপত্র" লিংকে ক্লিক করুন।'}
            {focusAction === 'seat-plans' && 'যে পরীক্ষার সিট প্ল্যান ও বেঞ্চ স্লিপ (A4/10) তৈরি বা প্রিন্ট করতে চান, তার পাশে "সিট প্ল্যান" লিংকে ক্লিক করুন।'}
            {focusAction === 'marks' && 'যে পরীক্ষার নম্বর ইনপুট দিতে চান, তার পাশে "মার্কস" লিংকে ক্লিক করুন।'}
            {focusAction === 'results' && 'যে পরীক্ষার ফলাফল, মেধাক্রম ও ফলাফল বিশ্লেষণ দেখতে চান, তার পাশে "ফলাফল ও বিশ্লেষণ" লিংকে ক্লিক করুন।'}
            {focusAction === 'result-sheet' && 'যে পরীক্ষার ট্যাবুলেশন শিট বা মার্কশিট প্রিন্ট করতে চান, তার পাশে "ট্যাবুলেশন" বা "মার্কশিট" লিংকে ক্লিক করুন।'}
          </Alert>
        </div>
      )}

      <Card>
        <LoadState loading={sessions.loading || exams.loading} error={exams.error}>
          {exams.data?.length === 0 ? (
            <EmptyState>কোনো পরীক্ষা পাওয়া যায়নি।</EmptyState>
          ) : (
            <Table headers={['পরীক্ষা', 'ধরন', 'ক্লাস', 'সেশন', 'অবস্থা', 'কুইক অ্যাকশন']}>
              {exams.data?.map((exam) => {
                const info = examStatusInfo(exam.status)
                const isPublished = exam.status === 'PUBLISHED'
                return (
                  <tr key={exam.id}>
                    <Td className="font-medium text-[var(--ink-primary)]">
                      <Link to={`/exams/${exam.id}`} className="hover:text-primary hover:underline transition-colors">
                        {exam.name}
                      </Link>
                    </Td>
                    <Td>{examTypeLabel(exam.type)}</Td>
                    <Td>{exam.className}</Td>
                    <Td>{exam.sessionName}</Td>
                    <Td>
                      <div className="flex items-center gap-1.5">
                        <Badge tone={info.tone}>{info.label}</Badge>
                        {exam.locked && <Badge tone="red">লক</Badge>}
                      </div>
                    </Td>
                    <Td>
                      <div className="flex flex-wrap items-center gap-2 text-xs">
                        <Link to={`/exams/${exam.id}`} className="text-primary hover:underline">
                          বিস্তারিত
                        </Link>
                        {isAdmin && (
                          <>
                            <span className="text-muted">·</span>
                            <Link
                              to={`/exams/${exam.id}/admit-cards`}
                              className={focusAction === 'admit-cards' ? 'font-semibold text-accent underline' : 'text-secondary hover:text-primary hover:underline'}
                            >
                              প্রবেশপত্র
                            </Link>
                            <span className="text-muted">·</span>
                            <Link
                              to={`/exams/${exam.id}/seat-plans`}
                              className={focusAction === 'seat-plans' ? 'font-semibold text-accent underline' : 'text-secondary hover:text-primary hover:underline'}
                            >
                              সিট প্ল্যান
                            </Link>
                          </>
                        )}
                        <span className="text-muted">·</span>
                        <Link
                          to={`/exams/${exam.id}/marks`}
                          className={focusAction === 'marks' ? 'font-semibold text-accent underline' : 'text-secondary hover:text-primary hover:underline'}
                        >
                          মার্কস
                        </Link>
                        {isPublished && (
                          <>
                            <span className="text-muted">·</span>
                            <Link
                              to={`/exams/${exam.id}/results`}
                              className={focusAction === 'results' ? 'font-semibold text-accent underline' : 'text-secondary hover:text-primary hover:underline'}
                            >
                              ফলাফল ও বিশ্লেষণ
                            </Link>
                            <span className="text-muted">·</span>
                            <Link
                              to={`/exams/${exam.id}/result-sheet`}
                              className={focusAction === 'result-sheet' ? 'font-semibold text-accent underline' : 'text-secondary hover:text-primary hover:underline'}
                            >
                              ট্যাবুলেশন
                            </Link>
                          </>
                        )}
                      </div>
                    </Td>
                  </tr>
                )
              })}
            </Table>
          )}
        </LoadState>
      </Card>

      {creating && (
        <ExamCreateModal
          onDone={(detail) => navigate(`/exams/${detail.exam.id}`)}
          onClose={() => setCreating(false)}
        />
      )}
    </>
  )
}