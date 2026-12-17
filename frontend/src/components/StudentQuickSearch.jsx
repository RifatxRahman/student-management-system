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
  const [active, setActive] = useState(-1)
  const text = term.trim()
  const q = useDebounce(text, 250)
  const settled = text === q
  const { data, error, loading } = useQuery(
    q ? `/api/students?size=8&q=${encodeURIComponent(q)}` : null,
  )
  // debounce শেষ হওয়ার আগের পুরনো ফল দেখানো বা খোলা হয় না
  const ready = settled && !loading
  const items = ready ? (data?.items ?? []) : []
  const total = ready ? (data?.totalElements ?? 0) : 0
  const busy = Boolean(text) && (!settled || loading)

  function onTermChange(value) {
    setTerm(value)
    setActive(-1)
  }

  function openStudent(id) {
    onClose()
    navigate(`/students/${id}`)
  }

  function openAll() {
    onClose()
    navigate(text ? `/students?q=${encodeURIComponent(text)}` : '/students')
  }

  function onKeyDown(event) {
    if (!items.length) return
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setActive((i) => (i + 1) % items.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setActive((i) => (i <= 0 ? items.length - 1 : i - 1))
    }
  }

  function onSubmit(event) {
    event.preventDefault()
    if (active >= 0 && items[active]) {
      openStudent(items[active].id)
      return
    }
    if (items.length === 1) {
      openStudent(items[0].id)
      return
    }
    if (text) openAll()
  }

  return createPortal(
    <Modal title="শিক্ষার্থী খুঁজুন" onClose={onClose}>
      <form onSubmit={onSubmit}>
        <input
          autoFocus
          type="search"
          value={term}
          onChange={(event) => onTermChange(event.target.value)}
          onKeyDown={onKeyDown}
          placeholder="নাম, আইডি, রোল বা মোবাইল নম্বর লিখুন..."
          aria-label="শিক্ষার্থী খুঁজুন"
          className="block w-full min-h-10 rounded-[7px] border border-hairline px-3 py-2 text-sm bg-surface text-primary placeholder:text-muted outline-none transition duration-200 focus:border-[var(--accent)] focus-ring"
        />
      </form>

      <p className="mt-1.5 text-xs text-muted">
        নাম, শিক্ষার্থী আইডি, রোল নম্বর অথবা নিজের/অভিভাবকের মোবাইল নম্বর — যেকোনো একটি লিখুন।
      </p>

      {text && (
        <div className="mt-3 max-h-72 overflow-y-auto" aria-live="polite">
          {busy && <p className="py-3 text-sm text-muted">খোঁজা হচ্ছে...</p>}
          {!busy && error && (
            <p role="alert" className="py-3 text-sm text-primary">
              {error.message || 'খোঁজা যায়নি'}
            </p>
          )}
          {!busy && !error && ready && items.length === 0 && (
            <p className="py-3 text-sm text-muted">কোনো শিক্ষার্থী পাওয়া যায়নি।</p>
          )}
          {ready && !error && items.length > 0 && (
            <ul className="sms-list-stagger divide-y divide-hairline border-y border-hairline">
              {items.map((s, index) => (
                <li key={s.id} style={{ animationDelay: `${Math.min(index, 8) * 26}ms` }}>
                  <button
                    type="button"
                    ref={
                      index === active
                        ? (el) => el?.scrollIntoView({ block: 'nearest' })
                        : undefined
                    }
                    onMouseEnter={() => setActive(index)}
                    onClick={() => openStudent(s.id)}
                    className={`w-full px-2 py-2 text-left rounded-[7px] focus-ring transition-colors ${
                      index === active ? 'bg-[var(--surface-hover)]' : 'hover:bg-[var(--surface-hover)]'
                    }`}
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
          {items.length > 0
            ? `মোট ${total} জন${total > items.length ? ` · প্রথম ${items.length} জন দেখানো হচ্ছে` : ''}`
            : '↑↓ দিয়ে বেছে Enter চাপুন'}
        </span>
        <Button type="button" variant="secondary" onClick={openAll}>
          {text ? 'সব ফলাফল দেখুন' : 'সব শিক্ষার্থী দেখুন'}
        </Button>
      </div>
    </Modal>,
    document.body,
  )
}
