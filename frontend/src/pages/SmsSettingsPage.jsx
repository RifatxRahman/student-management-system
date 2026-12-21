import { useState } from 'react'
import { api } from '../api/client.js'
import { Alert, Button, Card, LoadState, PageHeader, SelectField, TextField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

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
          </div>
        )}
      </LoadState>
    </>
  )
}
