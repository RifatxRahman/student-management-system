import { Badge, Card, EmptyState, Table, Td } from './ui.jsx'
import { examTypeLabel, formatDate } from '../utils/format.js'

function dayName(iso) {
  if (!iso) return '—'
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d).toLocaleDateString('bn-BD', { weekday: 'long' })
}

function sortSubjects(subjects) {
  return [...subjects].sort((a, b) => {
    const ad = a.examDate ?? '9999-12-31'
    const bd = b.examDate ?? '9999-12-31'
    if (ad !== bd) return ad.localeCompare(bd)
    return (a.subjectOrder ?? 0) - (b.subjectOrder ?? 0)
  })
}

// পরীক্ষার তারিখ অনুযায়ী সাজানো বিষয়ের তালিকা (প্রিন্ট-বান্ধব)
export default function ExamRoutineList({ items, emptyText = 'কোনো পরীক্ষার রুটিন তৈরি হয়নি।' }) {
  if (!items || items.length === 0) {
    return (
      <Card className="p-5">
        <EmptyState>{emptyText}</EmptyState>
      </Card>
    )
  }
  return (
    <div className="space-y-6">
      {items.map((exam) => (
        <Card key={exam.examId} className="break-inside-avoid p-5 print:border-0 print:shadow-none">
          <div className="mb-4 flex flex-wrap items-start justify-between gap-2 border-b border-hairline pb-3">
            <div>
              <h3 className="text-base font-bold text-primary font-display">{exam.examName}</h3>
              <p className="mt-0.5 text-xs text-muted">
                {exam.className} · {exam.sessionName}
                {exam.startDate ? ` · ${formatDate(exam.startDate)}` : ''}
                {exam.endDate ? ` থেকে ${formatDate(exam.endDate)}` : ''}
              </p>
            </div>
            <Badge tone="brand">{examTypeLabel(exam.examType)}</Badge>
          </div>
          <Table headers={['তারিখ', 'বার', 'বিষয়', 'সময়', 'পূর্ণমান', 'পাস', 'ধরন']}>
            {sortSubjects(exam.subjects).map((s) => (
              <tr key={s.examSubjectId}>
                <Td className="num whitespace-nowrap">{s.examDate ? formatDate(s.examDate) : 'তারিখ নির্ধারিত হয়নি'}</Td>
                <Td>{dayName(s.examDate)}</Td>
                <Td className="font-medium">
                  {s.subjectName}{' '}
                  <span className="font-mono text-xs text-muted">({s.subjectCode})</span>
                </Td>
                <Td>{s.examTime || '—'}</Td>
                <Td className="num">{s.fullMarks}</Td>
                <Td className="num">{s.passMarks}</Td>
                <Td>
                  <Badge tone={s.optional ? 'amber' : 'gray'}>{s.optional ? 'ঐচ্ছিক' : 'বাধ্যতামূলক'}</Badge>
                </Td>
              </tr>
            ))}
          </Table>
        </Card>
      ))}
    </div>
  )
}
