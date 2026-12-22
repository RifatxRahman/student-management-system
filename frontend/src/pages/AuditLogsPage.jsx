import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { apiBlob } from '../api/client.js'
import { Pagination } from '../components/extra.jsx'
import { Badge, Button, Card, EmptyState, LoadState, PageHeader, SelectField, Table, TextField, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { actionLabel, ENTITY_TYPE_OPTIONS, STATUS_OPTIONS } from '../utils/audit.js'
import { saveBlob } from '../utils/download.js'
import { formatDateTime } from '../utils/format.js'

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/

// URL থেকে ফিল্টার পড়ি, যাতে লিংক শেয়ার বা রিফ্রেশ করলেও একই ভিউ থাকে
function filtersFromParams(params) {
  const date = (key) => {
    const value = params.get(key) ?? ''
    return DATE_RE.test(value) ? value : ''
  }
  const digits = (key) => {
    const value = (params.get(key) ?? '').trim()
    return /^\d+$/.test(value) ? value : ''
  }
  return {
    entityType: params.get('entityType') ?? '',
    entityId: digits('entityId'),
    status: params.get('status') ?? '',
    action: params.get('action') ?? '',
    actor: params.get('actor') ?? '',
    startDate: date('startDate'),
    endDate: date('endDate'),
  }
}

function pageFromParams(params) {
  const fromUrl = Number(params.get('page'))
  return Number.isInteger(fromUrl) && fromUrl > 0 ? fromUrl : 0
}

// ফিল্টার ও পেজ URL-এ লিখি (লিংক কপি করলে ঠিক এই ভিউই খোলে)
function filtersToSearchParams(filters, page) {
  const params = new URLSearchParams()
  if (filters.entityType) params.set('entityType', filters.entityType)
  if (filters.entityId) params.set('entityId', filters.entityId)
  if (filters.status) params.set('status', filters.status)
  if (filters.action) params.set('action', filters.action)
  // ব্যাবহারকারীর লেখা কাঁচা রাখি (মাঝে স্পেস টাইপ করা যায়); API-তে পাঠানোর সময় trim হয়
  if (filters.actor.trim()) params.set('actor', filters.actor)
  if (filters.startDate) params.set('startDate', filters.startDate)
  if (filters.endDate) params.set('endDate', filters.endDate)
  if (page > 0) params.set('page', String(page))
  return params
}

// ঢাকার দিনের শুরু/শেষ UTC ISO-তে পাঠাই, যাতে backend Instant ফিল্টার ঠিক মেলে
function dhakaDayStart(date) {
  return new Date(`${date}T00:00:00+06:00`).toISOString()
}

function dhakaDayEnd(date) {
  return new Date(`${date}T23:59:59.999+06:00`).toISOString()
}

// তালিকা ও CSV—দুই জায়গায় একই ফিল্টার যায়
function buildFilterParams(filters) {
  const params = new URLSearchParams()
  if (filters.entityType) params.set('entityType', filters.entityType)
  if (filters.entityId) params.set('entityId', filters.entityId)
  if (filters.status) params.set('status', filters.status)
  if (filters.action) params.set('action', filters.action)
  if (filters.actor.trim()) params.set('actor', filters.actor.trim())
  if (filters.startDate) params.set('startDate', dhakaDayStart(filters.startDate))
  if (filters.endDate) params.set('endDate', dhakaDayEnd(filters.endDate))
  return params
}

export default function AuditLogsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  // URL-ই ফিল্টার ও পেজের একমাত্র সূত্র, তাই Back/Forward-এ পর্দাও URL-এর মতো বদলায়
  const filters = filtersFromParams(searchParams)
  const page = pageFromParams(searchParams)
  const [exporting, setExporting] = useState(false)
  const [exportError, setExportError] = useState('')
  const [copied, setCopied] = useState(false)
  const [copyError, setCopyError] = useState('')
  const copyTimer = useRef(null)

  useEffect(() => () => window.clearTimeout(copyTimer.current), [])

  function update(patch) {
    const next = { ...filters, ...patch }
    setSearchParams(filtersToSearchParams(next, 0), { replace: true })
  }

  function clearFilters() {
    setSearchParams(new URLSearchParams(), { replace: true })
  }

  function changePage(nextPage) {
    setSearchParams(filtersToSearchParams(filters, nextPage), { replace: true })
  }

  async function handleCopyLink() {
    setCopyError('')
    try {
      await navigator.clipboard.writeText(window.location.href)
      setCopied(true)
      window.clearTimeout(copyTimer.current)
      copyTimer.current = window.setTimeout(() => setCopied(false), 2000)
    } catch {
      setCopied(false)
      setCopyError('লিংক কপি করা যায়নি — ব্রাউজার অনুমতি দেয়নি')
    }
  }

  const filterParams = buildFilterParams(filters)
  const listParams = new URLSearchParams(filterParams)
  listParams.set('page', String(page))
  listParams.set('size', '50')

  async function handleExport() {
    try {
      setExporting(true)
      setExportError('')
      const blob = await apiBlob(`/api/admin/audit-logs/export?${filterParams}`)
      saveBlob(blob, `audit-logs_${new Date().toISOString().slice(0, 10)}.csv`)
    } catch (err) {
      setExportError(err.message || 'CSV নামাতে সমস্যা হয়েছে')
    } finally {
      setExporting(false)
    }
  }

  const { data, error, loading } = useQuery(`/api/admin/audit-logs?${listParams}`)
  const { data: actions } = useQuery('/api/admin/audit-logs/actions')
  const { data: users } = useQuery('/api/admin/users')
  const { data: loginAlert } = useQuery('/api/admin/audit-logs/login-alert?hours=24&threshold=5')
  const actorOptions = [
    { value: '', label: 'সব ব্যবহারকারী' },
    ...(users ?? []).map((u) => ({ value: u.username, label: `${u.fullName} (${u.username})` })),
  ]
  // ড্রপডাউনে কেবল তখনই কিছু দেখাই যখন ফিল্টারের মান হুবহু কোনো username
  const actorDropdownValue = (users ?? []).some((u) => u.username === filters.actor) ? filters.actor : ''
  const actionOptions = [
    { value: '', label: 'সব কাজ' },
    ...(actions ?? []).map((action) => ({
      value: action,
      label: actionLabel(action) === action ? action : `${actionLabel(action)} (${action})`,
    })),
  ]

  return (
    <>
      <PageHeader
        title="সিস্টেম অডিট ও নিরাপত্তা লগ (Audit Trail)"
        subtitle="কে, কখন, কোথা থেকে (IP) এবং কী কাজ করেছে তার অপরিবর্তনীয় প্রমাণ"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={handleCopyLink}>
              {copied ? 'লিংক কপি হয়েছে ✓' : 'ফিল্টার লিংক কপি'}
            </Button>
            <Button variant="secondary" onClick={handleExport} disabled={exporting}>
              {exporting ? 'প্রস্তুত হচ্ছে...' : 'CSV ডাউনলোড'}
            </Button>
          </div>
        }
      />

      {exportError && <p className="mb-3 text-sm text-red-600">{exportError}</p>}
      {copyError && <p className="mb-3 text-sm text-red-600">{copyError}</p>}

      {loginAlert?.alerts?.length > 0 && (
        <div className="mb-4 rounded-xl border border-hairline bg-subtle p-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-sm font-semibold text-[var(--ink-primary)]">
              সতর্কতা: গত {loginAlert.hours} ঘণ্টায় একই IP থেকে {loginAlert.threshold}+ বার লগইন ব্যর্থ হয়েছে
            </p>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => update({ action: 'AUTH_LOGIN_FAILED', status: 'FAILED' })}
            >
              ব্যর্থ লগইনগুলো দেখুন
            </Button>
          </div>
          <ul className="mt-2 space-y-1 text-xs text-[var(--ink-secondary)]">
            {loginAlert.alerts.map((a) => (
              <li key={a.ipAddress}>
                <span className="font-mono font-semibold text-primary">{a.ipAddress}</span> — {a.failedCount} বার ব্যর্থ
                {a.usernames ? ` (${a.usernames})` : ''} · শেষ চেষ্টা: {formatDateTime(a.lastAttemptAt)}
              </li>
            ))}
          </ul>
        </div>
      )}

      <Card className="mb-4 p-4">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4 items-end">
          <TextField
            label="ব্যবহারকারী (নাম বা ID)"
            placeholder="যেমন: admin বা 12"
            value={filters.actor}
            onChange={(event) => update({ actor: event.target.value })}
          />
          <SelectField
            label="ব্যবহারকারী বাছুন"
            options={actorOptions}
            value={actorDropdownValue}
            onChange={(event) => update({ actor: event.target.value })}
          />
          <SelectField
            label="কাজের ধরন"
            options={actionOptions}
            value={filters.action}
            onChange={(event) => update({ action: event.target.value })}
          />
          <SelectField
            label="বিষয়ের ধরন"
            options={ENTITY_TYPE_OPTIONS}
            value={filters.entityType}
            onChange={(event) => update({ entityType: event.target.value })}
          />
          <SelectField
            label="কাজের অবস্থা"
            options={STATUS_OPTIONS}
            value={filters.status}
            onChange={(event) => update({ status: event.target.value })}
          />
          <TextField
            label="শুরুর তারিখ"
            type="date"
            value={filters.startDate}
            onChange={(event) => update({ startDate: event.target.value })}
          />
          <TextField
            label="শেষ তারিখ"
            type="date"
            value={filters.endDate}
            onChange={(event) => update({ endDate: event.target.value })}
          />
          <TextField
            label="বিষয়ের নম্বর (ঐচ্ছিক)"
            type="number"
            min="1"
            placeholder="যেমন: ID 12"
            value={filters.entityId}
            onChange={(event) => update({ entityId: event.target.value })}
          />
          <Button variant="secondary" onClick={clearFilters} className="w-full">
            ফিল্টার মুছুন
          </Button>
        </div>
      </Card>

      <Card>
        <LoadState loading={loading} error={error}>
          {data?.items.length === 0 ? (
            <EmptyState>কোনো লগ পাওয়া যায়নি।</EmptyState>
          ) : (
            <>
              <Table headers={['সময়', 'কে', 'কাজ ও মডিউল', 'বিষয়', 'আইপি ও ক্লায়েন্ট', 'অবস্থা', 'বিবরণ']}>
                {data?.items.map((log) => (
                  <tr key={log.id}>
                    <Td className="whitespace-nowrap text-xs text-[var(--ink-secondary)] font-mono">
                      {formatDateTime(log.createdAt)}
                    </Td>
                    <Td className="font-mono text-xs font-semibold text-[var(--ink-primary)]">
                      {log.actorUsername ? log.actorUsername : <span className="text-[var(--ink-tertiary)]">সিস্টেম</span>}
                    </Td>
                    <Td>
                      <p className="font-medium text-[var(--ink-primary)] text-xs">{actionLabel(log.action)}</p>
                      <p className="font-mono text-[11px] text-[var(--ink-tertiary)]">{log.action}</p>
                    </Td>
                    <Td className="whitespace-nowrap text-xs">
                      <span className="font-medium text-[var(--ink-secondary)]">{log.entityType}</span>
                      {log.entityId ? <span className="font-mono text-[var(--ink-tertiary)]"> #{log.entityId}</span> : ''}
                    </Td>
                    <Td className="text-xs">
                      <div className="font-mono text-primary font-medium">
                        {log.ipAddress || '127.0.0.1'}
                      </div>
                      <div className="text-[11px] text-[var(--ink-tertiary)] truncate max-w-[140px]" title={log.userAgent}>
                        {log.userAgent || 'Unknown'}
                      </div>
                    </Td>
                    <Td className="whitespace-nowrap">
                      <div className="flex flex-col gap-0.5">
                        <Badge tone={log.status === 'SUCCESS' ? 'green' : 'red'}>
                          {log.status === 'SUCCESS' ? 'সফল' : 'ব্যর্থ'}
                        </Badge>
                        {log.executionTimeMs > 0 && (
                          <span className="text-[10px] text-[var(--ink-tertiary)] font-mono">
                            {log.executionTimeMs} ms
                          </span>
                        )}
                      </div>
                    </Td>
                    <Td className="max-w-xs text-xs text-[var(--ink-primary)]">
                      <span className="break-words font-sans">{log.details ?? '—'}</span>
                    </Td>
                  </tr>
                ))}
              </Table>
              {data && (
                <Pagination
                  page={data.page}
                  totalPages={data.totalPages}
                  totalElements={data.totalElements}
                  unit="টি লগ"
                  onChange={changePage}
                />
              )}
            </>
          )}
        </LoadState>
      </Card>
    </>
  )
}
