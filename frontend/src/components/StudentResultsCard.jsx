import { Link } from 'react-router'
import { useQuery } from '../hooks/useQuery.js'
import { examTypeLabel } from '../utils/format.js'
import { Badge, Card, EmptyState, LoadState, Table, Td } from './ui.jsx'

export default function StudentResultsCard({ studentId }) {
  const { data, error, loading } = useQuery(`/api/students/${studentId}/results`)

  return (
    <section>
      <h2 className="mb-3 text-lg font-bold text-primary font-display">পরীক্ষার ফল</h2>
      <Card>
        <LoadState loading={loading} error={error}>
          {data?.length === 0 ? (
            <EmptyState>এখনো কোনো পরীক্ষার ফল প্রকাশ হয়নি।</EmptyState>
          ) : (
            <Table headers={['পরীক্ষা', 'সেশন', 'ক্লাস', 'GPA', 'গ্রেড', 'ফল', 'অবস্থান', '']}>
              {data?.map((r) => (
                <tr key={r.resultId}>
                  <Td className="font-medium text-primary">
                    <Link to={`/exams/${r.examId}`} className="hover:text-primary hover:underline">
                      {r.examName}
                    </Link>
                    <p className="text-xs font-normal text-muted">{examTypeLabel(r.examType)}</p>
                  </Td>
                  <Td>{r.sessionName}</Td>
                  <Td>
                    {r.className} / {r.sectionName}
                  </Td>
                  <Td className="tabular-nums font-semibold font-display text-primary">{Number(r.gpa).toFixed(2)}</Td>
                  <Td className="font-semibold text-primary">{r.grade}</Td>
                  <Td>
                    <Badge tone={r.passed ? 'green' : 'red'}>{r.passed ? 'পাস' : 'ফেল'}</Badge>
                  </Td>
                  <Td className="text-xs text-muted">
                    {r.passed ? `শ্রেণিতে ${r.positionInClass}, শাখায় ${r.positionInSection}` : '—'}
                  </Td>
                  <Td>
                    <Link
                      to={`/exams/${r.examId}/marksheets?sectionId=${r.sectionId}&enrollmentId=${r.enrollmentId}`}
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
    </section>
  )
}