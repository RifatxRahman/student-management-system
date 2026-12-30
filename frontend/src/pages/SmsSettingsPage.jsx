import { useState } from 'react'
import { api } from '../api/client.js'
import { Alert, Button, Card, LoadState, PageHeader, SelectField, TextField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, formatDateTime } from '../utils/format.js'

const DAY_CHOICES = Array.from({ length: 31 }, (_, i) => i + 1)

// SMS খরচ ও ডেলিভারি ড্যাশবোর্ড: কত গেছে, কত ব্যর্থ, আনুমানিক খরচ
function SmsAnalyticsCard() {
  const [days, setDays] = useState(30)
  const { data, loading, error, reload } = useQuery(`/api/admin/notifications/analytics?days=${days}`)

  return (
    <Card className="space-y-4 p-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-base font-bold text-primary font-display">SMS খরচ ও ডেলিভারি ড্যাশবোর্ড</h2>
          <p className="mt-1 text-xs text-muted">
            কত SMS গেল, কত ব্যর্থ, আনুমানিক খরচ কত — খরচের হার উপরের সেটিংস থেকে নেওয়া হয়।
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-1.5">
          {[7, 30, 90].map((d) => (
            <button
              key={d}
              type="button"
              aria-pressed={days === d}
              onClick={() => setDays(d)}
              className={`rounded-lg border px-3 py-1.5 text-xs font-semibold transition focus-ring ${
                days === d
                  ? 'border-accent bg-accent text-accent-contrast'
                  : 'border-hairline bg-surface text-muted hover:text-primary'
              }`}
            >
              শেষ {d} দিন
            </button>
          ))}
          <Button size="sm" variant="secondary" onClick={reload}>
            রিফ্রেশ
          </Button>
        </div>
      </div>

      <LoadState loading={loading} error={error}>
        {data && (
          <>
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-xl border border-hairline bg-subtle p-4">
                <p className="text-xs text-muted">মোট SMS পার্ট (সব অবস্থা)</p>
                <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">{data.totalParts}</p>
                <p className="mt-1 text-[11px] text-muted">{data.totalLogs} টি বার্তা</p>
              </div>
              <div className="rounded-xl border border-hairline bg-subtle p-4">
                <p className="text-xs text-muted">সফলভাবে প্রেরিত</p>
                <p className="mt-1 text-2xl font-bold text-status-ok font-display tabular-nums">{data.sent}</p>
                <p className="mt-1 text-[11px] text-muted">{data.sentParts} টি SMS পার্ট</p>
              </div>
              <div className="rounded-xl border border-hairline bg-subtle p-4">
                <p className="text-xs text-muted">ব্যর্থ / অপেক্ষমাণ</p>
                <p className="mt-1 text-2xl font-bold text-status-bad font-display tabular-nums">
                  {data.failed} / {data.pending}
                </p>
                <p className="mt-1 text-[11px] text-muted">ব্যর্থ / অপেক্ষমাণ বার্তা</p>
              </div>
              <div className="rounded-xl border border-hairline bg-subtle p-4">
                <p className="text-xs text-muted">আনুমানিক খরচ (প্রেরিত)</p>
                <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">
                  ৳ {Number(data.estimatedCost || 0).toLocaleString('en-US')}
                </p>
                <p className="mt-1 text-[11px] text-muted">প্রতি পার্ট ৳ {data.costPerSms}</p>
              </div>
            </div>

            <div className="grid gap-4 lg:grid-cols-2">
              <div className="overflow-x-auto rounded-xl border border-hairline">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-hairline bg-subtle text-xs text-muted">
                      <th className="px-3 py-2">অবস্থা</th>
                      <th className="px-3 py-2 text-right">বার্তা</th>
                      <th className="px-3 py-2 text-right">SMS পার্ট</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-hairline tabular-nums">
                    {(data.statusBreakdown ?? []).map((s) => (
                      <tr key={s.status}>
                        <td className="px-3 py-2 text-primary">{s.label}</td>
                        <td className="px-3 py-2 text-right">{s.count}</td>
                        <td className="px-3 py-2 text-right">{s.parts}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <div className="overflow-x-auto rounded-xl border border-hairline">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-hairline bg-subtle text-xs text-muted">
                      <th className="px-3 py-2">বার্তার ধরন</th>
                      <th className="px-3 py-2 text-right">বার্তা</th>
                      <th className="px-3 py-2 text-right">SMS পার্ট</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-hairline tabular-nums">
                    {(data.typeBreakdown ?? []).length === 0 ? (
                      <tr>
                        <td colSpan={3} className="px-3 py-3 text-center text-xs text-muted">
                          এই সময়সীমায় কোনো SMS নেই।
                        </td>
                      </tr>
                    ) : (
                      data.typeBreakdown.map((t) => (
                        <tr key={t.type}>
                          <td className="px-3 py-2 text-primary">{t.label}</td>
                          <td className="px-3 py-2 text-right">{t.count}</td>
                          <td className="px-3 py-2 text-right">{t.parts}</td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          </>
        )}
      </LoadState>
    </Card>
  )
}

// বকেয়া ফি অটো রিমাইন্ডার: মাসের কোন তারিখে, কী লেখায় SMS যাবে
function FeeReminderCard() {
  const { data, loading, error, reload } = useQuery('/api/admin/fee-reminder-settings')
  const [form, setForm] = useState(null)
  const [synced, setSynced] = useState(null)
  const [saving, setSaving] = useState(false)
  const [msg, setMsg] = useState('')
  const [err, setErr] = useState('')
  const [runBusy, setRunBusy] = useState(false)
  const [runResult, setRunResult] = useState(null)

  if (data && data !== synced) {
    setSynced(data)
    setForm({
      enabled: Boolean(data.enabled),
      sendDays: [...(data.sendDays || [])],
      message: data.message || '',
    })
  }

  function toggleDay(day) {
    setForm((prev) => {
      const has = prev.sendDays.includes(day)
      if (has) return { ...prev, sendDays: prev.sendDays.filter((d) => d !== day) }
      if (prev.sendDays.length >= 10) return prev
      return { ...prev, sendDays: [...prev.sendDays, day].sort((a, b) => a - b) }
    })
  }

  async function save(event) {
    event.preventDefault()
    setSaving(true)
    setMsg('')
    setErr('')
    try {
      await api('/api/admin/fee-reminder-settings', {
        method: 'PUT',
        body: { enabled: form.enabled, sendDays: form.sendDays, message: form.message },
      })
      setMsg('অটো রিমাইন্ডার সেটিংস সেভ হয়েছে।')
      reload()
    } catch (e) {
      setErr(e.message)
    } finally {
      setSaving(false)
    }
  }

  async function runNow() {
    setRunBusy(true)
    setRunResult(null)
    setMsg('')
    setErr('')
    try {
      const res = await api('/api/admin/fee-reminder-settings/run-now', { method: 'POST' })
      setRunResult(res)
      reload()
    } catch (e) {
      setErr(e.message)
    } finally {
      setRunBusy(false)
    }
  }

  return (
    <Card className="p-5 space-y-4">
      <div>
        <h2 className="text-base font-bold text-primary font-display">বকেয়া ফি অটো রিমাইন্ডার</h2>
        <p className="mt-1 text-xs text-muted">
          {data?.scheduleHint || 'মাসের বাছা তারিখে সক্রিয় সেশনের সব শ্রেণির বকেয়া শিক্ষার্থীর অভিভাবককে নিজে থেকেই SMS যায়।'}
          {' '}একই শিক্ষার্থীকে একই দিনে দুইবার যায় না।
        </p>
      </div>

      <LoadState loading={loading} error={error}>
        {form && (
          <form onSubmit={save} className="space-y-4">
            {data?.demoMode && (
              <Alert type="info">
                এখন ডেমো মোডে চলছে — অটো রিমাইন্ডারের SMS আসল ফোনে যাবে না, শুধু লগ ও ইতিহাসে থাকবে।
              </Alert>
            )}
            {err && <Alert>{err}</Alert>}
            {msg && <Alert type="success">{msg}</Alert>}
            {runResult && (
              <Alert type="success">
                {runResult.message}
                {runResult.demo ? ' (ডেমো মোড: আসল SMS যায়নি)' : ''}
              </Alert>
            )}

            <label className="flex items-center gap-2 text-sm text-primary">
              <input
                type="checkbox"
                checked={form.enabled}
                onChange={(e) => setForm((prev) => ({ ...prev, enabled: e.target.checked }))}
              />
              অটো রিমাইন্ডার চালু
            </label>

            <div>
              <p className="mb-1.5 text-[13px] font-semibold text-primary">
                মাসের কোন তারিখে যাবে (সর্বোচ্চ ১০টি)
              </p>
              <div className="flex flex-wrap gap-1.5">
                {DAY_CHOICES.map((day) => {
                  const selected = form.sendDays.includes(day)
                  return (
                    <button
                      key={day}
                      type="button"
                      aria-pressed={selected}
                      onClick={() => toggleDay(day)}
                      className={`h-8 w-8 rounded-lg border text-xs font-semibold tabular-nums transition ${
                        selected
                          ? 'border-transparent bg-accent text-accent-contrast'
                          : 'border-hairline bg-surface text-primary hover:bg-subtle'
                      }`}
                    >
                      {bnNumber(day)}
                    </button>
                  )
                })}
              </div>
              <p className="mt-1 text-xs text-muted">
                বাছা হয়েছে: {form.sendDays.length > 0 ? form.sendDays.map((d) => bnNumber(d)).join(', ') : 'কোনো তারিখ নয়'}
                {' '}— যে মাসে এই তারিখ থাকে না, সে মাসে ওই দিন যায় না।
              </p>
            </div>

            <div>
              <label htmlFor="fee-reminder-message" className="mb-1.5 block text-[13px] font-semibold text-primary">
                এসএমএস-এর লেখা
              </label>
              <textarea
                id="fee-reminder-message"
                rows={4}
                maxLength={500}
                value={form.message}
                onChange={(e) => setForm((prev) => ({ ...prev, message: e.target.value }))}
                className="w-full rounded-[7px] border border-hairline bg-surface px-3 py-2 text-sm text-primary outline-none focus:border-[var(--accent)] focus-ring"
              />
              <p className="mt-1 text-xs text-muted">
                {form.message.length}/৫০০ অক্ষর — বসাতে পারেন:{' '}
                <span className="font-mono text-xs">
                  {'{student_name}'} {'{class_name}'} {'{section_name}'} {'{roll_no}'} {'{due_amount}'}{' '}
                  {'{school_name}'} {'{date}'}
                </span>
              </p>
            </div>

            {data?.lastRunAt && (
              <p className="rounded-lg border border-hairline bg-subtle px-3 py-2 text-xs text-[var(--ink-secondary)]">
                শেষ চালানো: {formatDateTime(data.lastRunAt)} — বকেয়া {bnNumber(data.lastTotal ?? 0)} জন,
                পাঠানো {bnNumber(data.lastSent ?? 0)}, ব্যর্থ {bnNumber(data.lastFailed ?? 0)},
                বাদ {bnNumber(data.lastSkipped ?? 0)}
                {data.lastDemo ? ' (ডেমো মোড)' : ''}
              </p>
            )}

            <div className="flex flex-wrap justify-end gap-2">
              <Button type="button" variant="secondary" onClick={runNow} disabled={runBusy || saving}>
                {runBusy ? 'পাঠানো হচ্ছে...' : 'এখনই একবার চালান'}
              </Button>
              <Button type="submit" disabled={saving || runBusy || !form.message.trim() || form.sendDays.length === 0}>
                {saving ? 'সেভ হচ্ছে...' : 'অটো রিমাইন্ডার সেভ করুন'}
              </Button>
            </div>
          </form>
        )}
      </LoadState>
    </Card>
  )
}

// CUS-03: SMS গেটওয়ের সেটিংস — শুধু ADMIN। টোকেন কখনো plain দেখানো হয় না।
export default function SmsSettingsPage() {
  const { data, loading, error, reload } = useQuery('/api/admin/sms-settings')
  const [form, setForm] = useState(null)
  const [syncedData, setSyncedData] = useState(null)
  const [token, setToken] = useState('')
  const [saving, setSaving] = useState(false)
  const [saveMsg, setSaveMsg] = useState('')
  const [saveError, setSaveError] = useState('')

  const [testPhone, setTestPhone] = useState('')
  const [testing, setTesting] = useState(false)
  const [testResult, setTestResult] = useState(null)
  const [testError, setTestError] = useState('')

  // সার্ভার থেকে ডেটা এলে ফর্মে বসাই
  if (data && data !== syncedData) {
    setSyncedData(data)
    setForm({
      enabled: Boolean(data.enabled),
      provider: data.provider || 'greenweb',
      apiUrl: data.apiUrl || '',
      senderId: data.senderId || '',
      defaultLanguage: data.defaultLanguage || 'BN',
      costPerSms: data.costPerSms ?? 0.25,
    })
  }

  function set(key, value) {
    setForm((prev) => ({ ...prev, [key]: value }))
  }

  async function save(e) {
    e.preventDefault()
    setSaving(true)
    setSaveMsg('')
    setSaveError('')
    try {
      await api('/api/admin/sms-settings', {
        method: 'PUT',
        body: {
          ...form,
          token: token.trim() || null,
          costPerSms: Number(form.costPerSms || 0),
        },
      })
      setToken('')
      setSaveMsg('সেটিংস সেভ হয়েছে।')
      reload()
    } catch (err) {
      setSaveError(err.message)
    } finally {
      setSaving(false)
    }
  }

  async function sendTest() {
    setTesting(true)
    setTestResult(null)
    setTestError('')
    try {
      const res = await api('/api/admin/sms-settings/test', {
        method: 'POST',
        body: { phone: testPhone },
      })
      setTestResult(res.message)
    } catch (err) {
      setTestError(err.message)
    } finally {
      setTesting(false)
    }
  }

  return (
    <>
      <PageHeader
        title="SMS সেটিংস"
        subtitle="SMS গেটওয়ের টোকেন, প্রোভাইডার ও খরচের হার — এখান থেকেই বদলানো যায়"
      />

      <LoadState loading={loading} error={error}>
        {form && (
          <div className="space-y-5">
            {data.demoMode && (
              <Alert type="info">
                এখন ডেমো মোডে চলছে — আসল SMS যাবে না, শুধু লগে লেখা হবে। আসল গেটওয়ে চালু করতে
                server-এর <code className="font-mono text-xs">app.sms.enabled=true</code> দিয়ে restart
                করতে হবে।
              </Alert>
            )}

            <Card className="p-5">
              <form onSubmit={save} className="space-y-4">
                {saveError && <Alert>{saveError}</Alert>}
                {saveMsg && <Alert type="success">{saveMsg}</Alert>}

                <div className="grid gap-4 sm:grid-cols-2">
                  <SelectField
                    label="প্রোভাইডার"
                    value={form.provider}
                    onChange={(e) => set('provider', e.target.value)}
                    options={[
                      { value: 'greenweb', label: 'GreenWeb' },
                      { value: 'bulksmsbd', label: 'BulkSMS BD' },
                      { value: 'other', label: 'অন্য' },
                    ]}
                  />
                  <TextField
                    label="API URL"
                    value={form.apiUrl}
                    onChange={(e) => set('apiUrl', e.target.value)}
                  />
                  <TextField
                    label="API টোকেন"
                    type="password"
                    autoComplete="off"
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                    placeholder={data.tokenConfigured ? `সেভ আছে ${data.tokenHint} — বদলাতে নতুন লিখুন` : 'টোকেন দিন'}
                    hint="খালি রাখলে আগের টোকেনই থাকবে। DB-তে encrypted অবস্থায় সেভ হয়।"
                  />
                  <TextField
                    label="Sender ID (মাস্কিং নাম)"
                    value={form.senderId}
                    onChange={(e) => set('senderId', e.target.value)}
                  />
                  <SelectField
                    label="ডিফল্ট ভাষা"
                    value={form.defaultLanguage}
                    onChange={(e) => set('defaultLanguage', e.target.value)}
                    options={[
                      { value: 'BN', label: 'বাংলা (Unicode)' },
                      { value: 'EN', label: 'English' },
                    ]}
                  />
                  <TextField
                    label="প্রতি SMS পার্টের খরচ (৳)"
                    type="number"
                    step="0.01"
                    min="0"
                    value={form.costPerSms}
                    onChange={(e) => set('costPerSms', e.target.value)}
                  />
                </div>

                <label className="flex items-center gap-2 text-sm text-primary">
                  <input
                    type="checkbox"
                    checked={form.enabled}
                    onChange={(e) => set('enabled', e.target.checked)}
                  />
                  SMS পাঠানো সক্রিয় (আসল গেটওয়ে চালু থাকলে কাজ করবে)
                </label>

                <div className="flex justify-end">
                  <Button type="submit" disabled={saving}>
                    {saving ? 'সেভ হচ্ছে...' : 'সেটিংস সেভ করুন'}
                  </Button>
                </div>
              </form>
            </Card>

            <Card className="p-5 space-y-3">
              <h2 className="text-base font-bold text-primary font-display">টেস্ট SMS</h2>
              <p className="text-xs text-muted">
                একটি নম্বরে পরীক্ষামূলক SMS পাঠিয়ে দেখুন গেটওয়ে কাজ করছে কি না।
              </p>
              {testError && <Alert>{testError}</Alert>}
              {testResult && <Alert type="success">{testResult}</Alert>}
              <div className="flex flex-wrap items-end gap-3">
                <TextField
                  label="মোবাইল নম্বর"
                  value={testPhone}
                  onChange={(e) => setTestPhone(e.target.value)}
                  placeholder="01XXXXXXXXX"
                />
                <Button variant="secondary" onClick={sendTest} disabled={testing || !testPhone.trim()}>
                  {testing ? 'পাঠানো হচ্ছে...' : 'টেস্ট SMS পাঠান'}
                </Button>
              </div>
            </Card>

            <FeeReminderCard />
            <SmsAnalyticsCard />
          </div>
        )}
      </LoadState>
    </>
  )
}
