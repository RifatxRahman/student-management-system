import { useMemo, useState } from 'react'
import { useQuery } from './useQuery.js'

export function useExamPicker(paramExamId, { preferPublished = false } = {}) {
  const [selectedId, setSelectedId] = useState('')
  const examsQuery = useQuery(paramExamId ? null : '/api/exams')

  const exams = useMemo(() => examsQuery.data ?? [], [examsQuery.data])

  const defaultId = useMemo(() => {
    if (paramExamId || exams.length === 0) return ''
    if (preferPublished) {
      const pub = exams.find((e) => e.status === 'PUBLISHED')
      if (pub) return String(pub.id)
    }
    return String(exams[0].id)
  }, [exams, paramExamId, preferPublished])

  const examId = paramExamId || selectedId || defaultId

  return {
    examId,
    exams,
    selectedExamId: selectedId || defaultId,
    setSelectedExamId: setSelectedId,
    examsLoading: examsQuery.loading,
    examsError: examsQuery.error,
    hasParam: Boolean(paramExamId),
  }
}
