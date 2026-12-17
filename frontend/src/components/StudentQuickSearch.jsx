import { useState } from 'react'
import { createPortal } from 'react-dom'
import { useNavigate } from 'react-router'
import { useDebounce } from '../hooks/useDebounce.js'
import { useQuery } from '../hooks/useQuery.js'
import { Button, Modal } from './ui.jsx'

// সাইডবারের সার্বজনীন শিক্ষার্থী খোঁজা: নাম, আইডি/কোড, রোল বা মোবাইল নম্বর দিলেই ফল আসে।
export default function StudentQuickSearch({ onClose }) {
  const navigate = useNavigate()
  const [term, setTerm] = useState('')
  const q = useDebounce(term.trim(), 250)
  const { data, error, loading } = useQuery(
    q ? `/api/students?size=8&q=${encodeURIComponent(q)}` : null,
  )
  const items = data?.items ?? []
  const total = data?.totalElements ?? 0

  function openStudent(id) {
    onClose()
    navigate(`/students/${id}`)
  }

  function openAll() {
    const text = term.trim()
    onClose()
    navigate(text ? `/students?q=${encodeURIComponent(text)}` : '/students')
  }

  function onSubmit(event) {
    event.preventDefault()
    if (items.length === 1) {
      openStudent(items[0].id)
      return
    }
    if (term.trim()) openAll()
  }

  return createPortal(
    <Modal title="শিক্ষার্থী খুঁজুন" onClose={onClose}>
      <form onSubmit={onSubmit}>
        <input
          autoFocus
          type="search"
          value={term}
          onChange={(event) => setTerm(event.target.value)}
          placeholder="নাম, আইডি, রোল বা মোবাইল নম্বর লিখুন..."
          aria-label="শিক্ষার্থী খুঁজুন"
          className="block w-full min-h-10 rounded-[7px] border border-hairline px-3 py-2 text-sm bg-surface text-primary placeholder:text-muted outline-none transition duration-150 focus:border-[var(--accent)] focus-ring"
        />
      </form>

      <p className="mt-1.5 text-xs text-muted">
        নাম, শিক্ষার্থী আইডি, আইডি নম্বর, রোল নম্বর অথবা নিজের/অভিভাবকের মোবাইল নম্বর দিয়ে খুঁজুন।
      </p>

      {q && (
        <div className="mt-3 max-h-72 overflow-y-auto">
          {loading && <p className="py-3 text-sm text-muted">খোঁজা হচ্ছে...</p>}
          {error && (
            <p role="alert" className="py-3 text-sm text-primary">
              {error.message || 'খোঁজা যায়নি'}
            </p>
          )}
          {!loading && !error && items.length === 0 && (
            <p className="py-3 text-sm text-muted">কোনো শিক্ষার্থী পাওয়া যায়নি।</p>
          )}
          {!loading && !error && items.length > 0 && (
            <ul className="divide-y divide-hairline border-y border-hairline">
              {items.map((s) => (
                <li key={s.id}>
                  <button
                    type="button"
                    onClick={() => openStudent(s.id)}
                    className="w-full px-1 py-2 text-left hover:bg-[var(--surface-hover)] focus-ring rounded-[7px]"
                  >
                    <span className="block text-sm font-semibold text-primary">{s.fullName}</span>
                    <span className="block text-xs text-muted mt-0.5">
                      {s.studentCode}
                      {s.className ? ` · ${s.className}` : ''}
                      {s.sectionName ? ` (${s.sectionName})` : ''}
                      {s.rollNumber != null ? ` · রোল ${s.rollNumber}` : ''}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      <div className="mt-4 flex items-center justify-between gap-2">
        <span className="text-xs text-muted">
          {q && data ? `মোট ${total} জন` : 'Enter চাপলে সব ফলাফল দেখাবে'}
        </span>
        <Button type="button" variant="secondary" onClick={openAll}>
          সব ফলাফল দেখুন
        </Button>
      </div>
    </Modal>,
    document.body,
  )
}
