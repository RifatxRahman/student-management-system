import { useCallback, useEffect, useId, useRef, useState } from 'react'
import { reloadAllQueries } from '../hooks/useQuery.js'

const FOCUSABLE = 'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'

export function Spinner({ size = 'md' }) {
  const sizes = { sm: 'h-4 w-4', md: 'h-5 w-5', lg: 'h-8 w-8' }
  return (
    <div
      role="status"
      aria-label="লোড হচ্ছে"
      className={`animate-spin rounded-full border-2 border-hairline border-t-primary will-change-transform ${sizes[size]}`}
    />
  )
}

export function FullPageSpinner() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas">
      <Spinner size="lg" />
    </div>
  )
}

const BUTTON_VARIANTS = {
  primary:
    'bg-accent text-accent-contrast font-semibold hover:bg-[var(--accent-hover)] active:opacity-90 focus-ring',
  secondary:
    'bg-surface text-primary border border-hairline font-medium hover:bg-subtle hover:border-line active:bg-strong focus-ring',
  danger:
    'border border-hairline text-primary hover:bg-subtle active:bg-strong font-medium focus-ring',
  ghost:
    'text-muted hover:text-primary hover:bg-subtle font-medium focus-ring',
}

const BUTTON_SIZES = {
  md: 'min-h-10 min-w-[40px] px-4 py-2 text-sm rounded-[7px]',
  sm: 'min-h-8 min-w-[34px] px-3 py-1.5 text-xs rounded-[7px]',
}

export function Button({ variant = 'primary', size = 'md', className = '', type = 'button', children, ...props }) {
  return (
    <button
      type={type}
      className={`inline-flex items-center justify-center transition-[background-color,border-color,color,opacity,transform] duration-200 ease-[cubic-bezier(0.22,1,0.36,1)] enabled:active:scale-[0.98] outline-none disabled:cursor-not-allowed disabled:opacity-40 ${BUTTON_VARIANTS[variant]} ${BUTTON_SIZES[size]} ${className}`}
      {...props}
    >
      {variant === 'danger' && (
        <svg className="h-4 w-4 mr-1.5 text-status-bad shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16" />
        </svg>
      )}
      {children}
    </button>
  )
}

export function Card({ children, className = '' }) {
  return (
    <div className={`solid-panel rounded-xl ${className}`}>
      {children}
    </div>
  )
}

export function PageHeader({ title, subtitle, action }) {
  return (
    <div className="mb-6 flex flex-wrap items-start justify-between gap-4">
      <div>
        <h1 className="text-2xl font-bold text-primary font-display leading-snug">{title}</h1>
        {subtitle && <p className="mt-1 text-sm text-muted font-normal">{subtitle}</p>}
      </div>
      {action}
    </div>
  )
}

export function Alert({ type = 'error', children }) {
  const icons = {
    error: (
      <svg className="h-5 w-5 shrink-0 text-status-bad" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
      </svg>
    ),
    success: (
      <svg className="h-5 w-5 shrink-0 text-status-ok" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M5 13l4 4L19 7" />
      </svg>
    ),
    info: (
      <svg className="h-5 w-5 shrink-0 text-status-warn" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
      </svg>
    ),
  }

  return (
    <div
      role={type === 'error' ? 'alert' : 'status'}
      className="solid-panel rounded-xl p-4 text-sm flex items-start gap-3"
    >
      {icons[type]}
      <div className="flex-1 leading-relaxed text-primary">{children}</div>
    </div>
  )
}

export function Badge({ tone = 'gray', className = '', children }) {
  const toneClass =
    tone === 'red'
      ? 'pill-due'
      : tone === 'amber' || tone === 'yellow'
        ? 'pill-incomplete'
        : tone === 'green'
          ? 'pill-regular'
          : tone === 'brand'
            ? 'pill-brand'
            : 'bg-strong border-hairline text-muted'

  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ${toneClass} ${className}`}
    >
      {children}
    </span>
  )
}

export function TextField({ label, error, hint, className = '', ...props }) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = error ? errorId : hint ? hintId : undefined

  return (
    <div>
      {label && (
        <label htmlFor={id} className="block text-[13px] font-semibold text-primary mb-1.5">
          {label}
        </label>
      )}
      <input
        id={id}
        aria-describedby={describedBy}
        aria-invalid={Boolean(error)}
        className={`block w-full min-h-10 rounded-[7px] border px-3 py-2 text-sm bg-surface text-primary placeholder:text-muted outline-none transition duration-150 focus:border-[var(--accent)] focus-ring ${
          error ? 'border-status-bad' : 'border-hairline'
        } ${className}`}
        {...props}
      />
      {hint && !error && (
        <p id={hintId} className="mt-1 text-xs text-muted">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} role="alert" className="mt-1.5 flex items-center gap-1 text-xs text-primary font-medium">
          <svg className="h-3.5 w-3.5 shrink-0 text-status-bad" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
          </svg>
          {error}
        </p>
      )}
    </div>
  )
}

export function SelectField({ label, error, hint, options, children, className = '', ...props }) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = error ? errorId : hint ? hintId : undefined

  return (
    <div>
      {label && (
        <label htmlFor={id} className="block text-[13px] font-semibold text-primary mb-1.5">
          {label}
        </label>
      )}
      <select
        id={id}
        aria-describedby={describedBy}
        aria-invalid={Boolean(error)}
        className={`block w-full min-h-10 rounded-[7px] border bg-surface px-3 py-2 text-sm text-primary outline-none transition duration-150 focus:border-[var(--accent)] focus-ring ${
          error ? 'border-status-bad' : 'border-hairline'
        } ${className}`}
        {...props}
      >
        {options
          ? options.map((option) => (
              <option key={option.value} value={option.value} className="bg-surface text-primary">
                {option.label}
              </option>
            ))
          : children}
      </select>
      {hint && !error && (
        <p id={hintId} className="mt-1 text-xs text-muted">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} role="alert" className="mt-1.5 flex items-center gap-1 text-xs text-primary font-medium">
          <svg className="h-3.5 w-3.5 shrink-0 text-status-bad" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
          </svg>
          {error}
        </p>
      )}
    </div>
  )
}

export function Modal({ title, onClose, dismissible = true, children }) {
  const dialogRef = useRef(null)
  const titleId = useId()
  const [closing, setClosing] = useState(false)
  const closingRef = useRef(false)
  const closeTimer = useRef(null)
  const onCloseRef = useRef(onClose)
  useEffect(() => {
    onCloseRef.current = onClose
  })

  // বন্ধ হওয়ার আগে ছোট exit animation চালাই, তারপর আসল onClose
  const requestClose = useCallback(() => {
    if (closingRef.current) return
    closingRef.current = true
    setClosing(true)
    closeTimer.current = window.setTimeout(() => onCloseRef.current?.(), 180)
  }, [])

  useEffect(() => () => window.clearTimeout(closeTimer.current), [])

  // UX-04: খোলার সময় focus ডায়ালগের ভিতরে যায়, বন্ধ হলে আগের জায়গায় ফেরে
  useEffect(() => {
    const previous = document.activeElement
    const node = dialogRef.current
    const first = node ? node.querySelector(FOCUSABLE) : null
    if (first) first.focus()
    return () => {
      if (previous && typeof previous.focus === 'function') previous.focus()
    }
  }, [])

  useEffect(() => {
    const onKey = (event) => {
      if (event.key === 'Escape' && dismissible) {
        requestClose()
        return
      }
      // UX-04: Tab চাপলে focus ডায়ালগের ভিতরেই ঘুরতে থাকে
      if (event.key !== 'Tab') return
      const node = dialogRef.current
      if (!node) return
      const focusables = Array.from(node.querySelectorAll(FOCUSABLE)).filter(
        (el) => !el.disabled && el.offsetParent !== null,
      )
      if (focusables.length === 0) return
      const first = focusables[0]
      const last = focusables[focusables.length - 1]
      if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      } else if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [dismissible, requestClose])

  return (
    <div
      className={`${closing ? 'sms-overlay-leave' : 'sms-overlay-enter'} fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-[2px] p-4`}
      onMouseDown={dismissible ? requestClose : undefined}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className={`${closing ? 'sms-modal-leave' : 'sms-modal-enter'} w-full max-w-md bg-surface border border-hairline rounded-xl p-6 shadow-lg`}
        onMouseDown={(event) => event.stopPropagation()}
      >
        <div className="pb-3 border-b border-hairline">
          <h2 id={titleId} className="text-lg font-bold text-primary font-display">
            {title}
          </h2>
        </div>
        <div className="mt-4">{children}</div>
      </div>
    </div>
  )
}

export function Table({ headers, children }) {
  return (
    <div className="overflow-x-auto rounded-xl solid-panel">
      <table className="min-w-full divide-y divide-hairline text-sm">
        <thead className="bg-subtle border-b border-hairline">
          <tr>
            {headers.map((header, index) => (
              <th
                key={`${header}-${index}`}
                scope="col"
                className="px-4 py-2.5 text-left text-[11.5px] font-semibold text-muted"
              >
                {header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-hairline bg-surface">{children}</tbody>
      </table>
    </div>
  )
}

export function Td({ children, className = '' }) {
  return <td className={`px-4 py-3.5 text-primary ${className}`}>{children}</td>
}

export function EmptyState({ children }) {
  return (
    <div className="flex flex-col items-center justify-center px-4 py-12 text-center">
      <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-subtle border border-hairline text-muted shadow-xs">
        <svg className="h-6 w-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5} d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2" />
        </svg>
      </div>
      <p className="max-w-md text-sm font-medium text-primary leading-relaxed">{children}</p>
    </div>
  )
}

export function LoadState({ loading, error, children }) {
  if (loading) {
    return (
      <div className="flex justify-center py-12">
        <Spinner />
      </div>
    )
  }
  if (error) {
    // UX-04: ব্যর্থ হলে শুধু লাল লেখা নয় — আবার চেষ্টা করার বোতামও থাকে
    return (
      <div className="space-y-3">
        <Alert>{error.message}</Alert>
        <div className="flex justify-center">
          <Button variant="secondary" size="sm" onClick={reloadAllQueries}>
            আবার চেষ্টা করুন
          </Button>
        </div>
      </div>
    )
  }
  return children
}
