import { useState } from 'react'
import { api } from '../api/client.js'
import { Alert, Badge, Button, Card, EmptyState, LoadState, PageHeader, TextField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function ScrollingNoticesPage() {
  const list = useQuery('/api/notices')
  const [title, setTitle] = useState('')
  const [priority, setPriority] = useState('1')
  const [expiresAt, setExpiresAt] = useState('')
  const [saving, setSaving] = useState(false)
  const [err, setErr] = useState('')

  async function handleCreate(e) {
    e.preventDefault()
    if (!title.trim()) return
    setSaving(true)
    setErr('')
    try {
      await api('/api/notices', {
        method: 'POST',
        body: {
          title: title.trim(),
          active: true,
          priority: Number(priority) || 0,
          expiresAt: expiresAt || null,
        },
      })
      setTitle('')
      setExpiresAt('')
      list.reload()
    } catch (error) {
      setErr(error.message || 'নোটিশ সংরক্ষণ করা যায়নি')
    } finally {
      setSaving(false)
    }
  }

  async function toggleActive(item) {
    await api(`/api/notices/${item.id}`, {
      method: 'PUT',
      body: {
        title: item.title,
        active: !item.active,
        priority: item.priority,
        expiresAt: item.expiresAt || null,
      },
    })
    list.reload()
  }

  async function handleDelete(id) {
    await api(`/api/notices/${id}`, { method: 'DELETE' })
    list.reload()
  }

  const items = list.data ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title="চলমান নোটিশ (Scrolling Notice)"
        subtitle="ড্যাশবোর্ডের ওপরে প্রদর্শিত চলমান ঘোষণা যোগ ও নিয়ন্ত্রণ করুন"
      />

      <Card className="p-5">
        <form onSubmit={handleCreate} className="grid gap-3 sm:grid-cols-6 items-end">
          <div className="sm:col-span-3">
            <TextField
              label="নোটিশের লেখা"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="যেমন: আগামী সোমবার অর্ধবার্ষিক পরীক্ষার প্রবেশপত্র বিতরণ করা হবে..."
              required
            />
          </div>
          <div>
            <TextField
              label="অগ্রাধিকার (Priority)"
              type="number"
              value={priority}
              onChange={(e) => setPriority(e.target.value)}
            />
          </div>
          <div>
            <TextField
              label="মেয়াদ শেষ (ঐচ্ছিক)"
              type="date"
              value={expiresAt}
              onChange={(e) => setExpiresAt(e.target.value)}
            />
          </div>
          <Button type="submit" disabled={saving}>
            {saving ? 'যোগ হচ্ছে...' : 'নোটিশ যোগ করুন'}
          </Button>
        </form>
        {err && <Alert tone="red" className="mt-3">{err}</Alert>}
      </Card>

      <Card className="p-5">
        <LoadState loading={list.loading} error={list.error}>
          {items.length === 0 ? (
            <EmptyState title="কোনো চলমান নোটিশ নেই" hint="উপরের ফর্ম থেকে নতুন নোটিশ যোগ করুন।" />
          ) : (
            <div className="divide-y divide-hairline">
              {items.map((n) => (
                <div key={n.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div className="min-w-0 flex-1 space-y-1">
                    <p className="text-sm font-medium text-primary">{n.title}</p>
                    <div className="flex items-center gap-2 text-xs text-muted">
                      <Badge tone={n.active ? 'green' : 'gray'}>
                        {n.active ? 'সক্রিয়' : 'বন্ধ'}
                      </Badge>
                      <span>অগ্রাধিকার: {n.priority}</span>
                      {n.expiresAt && <span>· মেয়াদ: {n.expiresAt}</span>}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <Button size="sm" variant="secondary" onClick={() => toggleActive(n)}>
                      {n.active ? 'বন্ধ করুন' : 'চালু করুন'}
                    </Button>
                    <Button size="sm" variant="danger" onClick={() => handleDelete(n.id)}>
                      মুছুন
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </LoadState>
      </Card>
    </div>
  )
}
