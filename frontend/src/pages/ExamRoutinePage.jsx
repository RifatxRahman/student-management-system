import { useState } from 'react'
import { Button, Card, EmptyState, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { useInstitutionName } from '../hooks/useInstitution.js'
import ExamRoutineList from '../components/ExamRoutineList.jsx'

// পরীক্ষার তারিখ-ভিত্তিক রুটিন: দেখা, শ্রেণি বেছে ছাঁকা ও A4-তে প্রিন্ট
export default function ExamRoutinePage() {
  const institutionName = useInstitutionName()
  const res = useQuery('/api/exam-routine')
  const [classFilter, setClassFilter] = useState('')

  const all = res.data ?? []
  const classNames = [...new Set(all.map((e) => e.className))]
  const items = classFilter ? all.filter((e) => e.className === classFilter) : all

  return (
    <div className="space-y-6">
      <div className="print:hidden">
        <PageHeader
          title="পরীক্ষার রুটিন"
          subtitle="পরীক্ষার তারিখ ও সময় অনুযায়ী বিষয়ের তালিকা — প্রিন্ট করে শিক্ষার্থীদের দেওয়া যায়"
          action={
            <Button variant="secondary" onClick={() => window.print()} disabled={items.length === 0}>
              প্রিন্ট করুন
            </Button>
          }
        />
      </div>

      <div className="hidden print:block">
        <h1 className="text-center text-xl font-bold text-primary">{institutionName}</h1>
        <h2 className="mt-1 text-center text-lg font-bold text-primary">পরীক্ষার রুটিন</h2>
      </div>

      <Card className="p-4 print:hidden">
        <label className="flex flex-wrap items-center gap-2 text-xs text-muted">
          শ্রেণি:
          <select
            aria-label="শ্রেণি বাছুন"
            value={classFilter}
            onChange={(event) => setClassFilter(event.target.value)}
            className="rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring"
          >
            <option value="">সব শ্রেণি</option>
            {classNames.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
      </Card>

      <LoadState loading={res.loading} error={res.error}>
        {all.length === 0 ? (
          <Card className="p-5">
            <EmptyState>
              সক্রিয় সেশনে কোনো পরীক্ষার বিষয় নেই। পরীক্ষা পাতায় বিষয় যোগ করলে এখানে রুটিন দেখা যাবে।
            </EmptyState>
          </Card>
        ) : (
          <ExamRoutineList items={items} />
        )}
      </LoadState>
    </div>
  )
}
