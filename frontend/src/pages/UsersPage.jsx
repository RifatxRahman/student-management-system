import { useState, useEffect } from 'react'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import EntityForm from '../components/EntityForm.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, SelectField, Table, Td, TextField } from '../components/ui.jsx'
import { useFetch } from '../hooks/useFetch.js'
import { formatDateTime, roleLabel } from '../utils/format.js'

const FIELDS = [
  {
    name: 'username',
    label: 'ইউজারনেম',
    hint: 'ইংরেজি অক্ষর, সংখ্যা, ডট, আন্ডারস্কোর বা হাইফেন (কমপক্ষে ৩ অক্ষর)',
    required: true,
  },
  { name: 'fullName', label: 'পুরো নাম', required: true },
  {
    name: 'phone',
    label: 'মোবাইল নম্বর',
    hint: 'ঐচ্ছিক — পাসওয়ার্ড ভুলে গেলে এই নম্বরে SMS কোড যাবে',
  },
  {
    name: 'role',
    label: 'ভূমিকা',
    defaultValue: 'TEACHER',
    required: true,
    options: [
      { value: 'ADMIN', label: 'অ্যাডমিন' },
      { value: 'TEACHER', label: 'শিক্ষক' },
      { value: 'ACCOUNTANT', label: 'হিসাবরক্ষক' },
      { value: 'STAFF', label: 'অফিস সহকারী' },
    ],
  },
]

const STALE_DAYS = 90
const STALE_MS = STALE_DAYS * 24 * 60 * 60 * 1000

// শেষ লগইন ৯০ দিনের পুরনো হলে সতর্কতা দেখাই
function isStale(lastLoginAt) {
  if (!lastLoginAt) return false
  return Date.now() - new Date(lastLoginAt).getTime() > STALE_MS
}

const LOGIN_FILTER_OPTIONS = [
  { value: '', label: 'সব ইউজার' },
  { value: 'stale', label: `${STALE_DAYS} দিনে লগইন করেনি` },
  { value: 'never', label: 'কখনো লগইন করেনি' },
]

const USER_SORT_OPTIONS = [
  { value: 'name', label: 'নাম অনুযায়ী' },
  { value: 'loginDesc', label: 'শেষ লগইন — নতুন আগে' },
  { value: 'loginAsc', label: 'শেষ লগইন — পুরনো আগে' },
  { value: 'role', label: 'ভূমিকা অনুযায়ী' },
]

const MODULE_LABELS = {
  STUDENTS: 'শিক্ষার্থী ও অভিভাবক',
  ATTENDANCE: 'হাজিরা ও উপস্থিতি',
  MARKS: 'পরীক্ষা ও ফলাফল',
  FEES: 'ফি ও ইনভয়েস কালেকশন',
  EXPENSES: 'ব্যয় ও হিসাবরক্ষণ',
  NOTIFICATIONS: 'এসএমএস ও নোটিফিকেশন',
  ADMIN: 'ইউজার ও সিস্টেম প্রশাসন',
}

function PasswordDialog({ title, username, password, onClose }) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    try {
      await navigator.clipboard.writeText(password)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <Modal title={title} onClose={onClose} dismissible={false}>
      <div className="space-y-4">
        <Alert type="info">
          এই পাসওয়ার্ড শুধু এখন একবারই দেখা যাবে। ব্যবহারকারীকে নিরাপদে জানান। সে প্রথম লগইনেই এটা বদলে নেবে।
        </Alert>
        <div>
          <p className="text-sm text-[var(--ink-secondary)]">
            ইউজারনেম: <span className="font-medium text-[var(--ink-primary)]">{username}</span>
          </p>
          <p className="mt-2 select-all rounded-lg bg-[var(--surface-subtle)] border border-[var(--border-hairline)] text-[var(--ink-primary)] px-4 py-3 text-center font-mono text-lg tracking-wider">
            {password}
          </p>
        </div>
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={copy}>
            {copied ? 'কপি হয়েছে ✓' : 'কপি করুন'}
          </Button>
          <Button onClick={onClose}>বন্ধ করুন</Button>
        </div>
      </div>
    </Modal>
  )
}

function UserPermissionsModal({ user, onClose, onUpdated }) {
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [data, setData] = useState(null)
  const [saving, setSaving] = useState(false)
  // overrides state: { [permissionId]: 'DEFAULT' | 'GRANT' | 'REVOKE' }
  const [overrides, setOverrides] = useState({})

  useEffect(() => {
    async function load() {
      try {
        setLoading(true)
        const res = await api(`/api/admin/rbac/users/${user.id}`)
        setData(res)
        const initial = {}
        for (let i = 0; i < res.permissions.length; i++) {
          const p = res.permissions[i]
          if (p.customOverride === true) {
            initial[p.permissionId] = 'GRANT'
          } else if (p.customOverride === false) {
            initial[p.permissionId] = 'REVOKE'
          } else {
            initial[p.permissionId] = 'DEFAULT'
          }
        }
        setOverrides(initial)
      } catch (err) {
        setError(err.message)
      } finally {
        setLoading(false)
      }
    }
    load()
  }, [user.id])

  async function handleSave() {
    try {
      setSaving(true)
      setError('')
      const overrideItems = []
      const keys = Object.keys(overrides)
      for (let i = 0; i < keys.length; i++) {
        const permId = Number(keys[i])
        const state = overrides[permId]
        if (state === 'GRANT') {
          overrideItems.push({ permissionId: permId, granted: true })
        } else if (state === 'REVOKE') {
          overrideItems.push({ permissionId: permId, granted: false })
        }
      }

      await api(`/api/admin/rbac/users/${user.id}`, {
        method: 'PUT',
        body: { overrides: overrideItems },
      })
      onUpdated?.()
      onClose()
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  // গ্রুপ অনুযায়ী বিন্যাস
  const grouped = {}
  if (data?.permissions) {
    for (let i = 0; i < data.permissions.length; i++) {
      const p = data.permissions[i]
      if (!grouped[p.module]) {
        grouped[p.module] = []
      }
      grouped[p.module].push(p)
    }
  }

  return (
    <Modal title={`${user.fullName} (${user.username}) - পারমিশন নিয়ন্ত্রণ`} onClose={onClose}>
      <div className="space-y-4 max-h-[75vh] overflow-y-auto pr-1">
        {error && <Alert>{error}</Alert>}
        <div className="bg-subtle border border-hairline rounded-xl p-3 text-xs text-primary flex justify-between items-center">
          <div>
            মূল ভূমিকা: <span className="font-semibold">{roleLabel(user.role)}</span>
          </div>
          <div className="text-muted">
            রোল ডিফল্ট পারমিশনের বাইরে নির্দিষ্ট ইউজারের জন্য বিশেষ অনুমতি দিতে বা বাতিল করতে পারবেন।
          </div>
        </div>

        {loading ? (
          <div className="py-8 text-center text-[var(--ink-secondary)] text-sm">অনুমতি ডেটা লোড হচ্ছে...</div>
        ) : (
          <div className="space-y-6">
            {Object.entries(grouped).map(([moduleName, items]) => (
              <div key={moduleName} className="border border-[var(--border-hairline)] bg-[var(--surface-subtle)] rounded-lg p-3">
                <h4 className="font-semibold text-sm text-[var(--ink-primary)] border-b border-[var(--border-hairline)] pb-2 mb-3">
                  {MODULE_LABELS[moduleName] || moduleName}
                </h4>
                <div className="space-y-3">
                  {items.map((item) => {
                    const currentVal = overrides[item.permissionId] || 'DEFAULT'
                    return (
                      <div
                        key={item.permissionId}
                        className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 p-2 rounded hover:bg-[var(--surface-hover)] border-b border-[var(--border-hairline)] last:border-0"
                      >
                        <div className="text-sm">
                          <div className="font-medium text-[var(--ink-primary)]">{item.name}</div>
                          <div className="text-xs text-[var(--ink-tertiary)] font-mono">
                            {item.code} • রোলের ডিফল্ট:{' '}
                            <span className={item.roleDefault ? 'text-primary font-semibold' : 'text-muted'}>
                              {item.roleDefault ? 'অনুমোদিত' : 'অননুমোদিত'}
                            </span>
                          </div>
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0 text-xs">
                          <button
                            type="button"
                            onClick={() =>
                              setOverrides((prev) => ({ ...prev, [item.permissionId]: 'DEFAULT' }))
                            }
                            className={`px-2.5 py-1 rounded transition ${
                              currentVal === 'DEFAULT'
                                ? 'bg-accent text-accent-contrast font-medium'
                                : 'bg-surface text-muted border border-hairline hover:bg-subtle'
                            }`}
                          >
                            রোলের মতো
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              setOverrides((prev) => ({ ...prev, [item.permissionId]: 'GRANT' }))
                            }
                            className={`px-2.5 py-1 rounded transition ${
                              currentVal === 'GRANT'
                                ? 'bg-accent text-accent-contrast font-medium'
                                : 'bg-surface text-muted border border-hairline hover:bg-subtle hover:text-primary'
                            }`}
                          >
                            অনুমতি দিন ✓
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              setOverrides((prev) => ({ ...prev, [item.permissionId]: 'REVOKE' }))
                            }
                            className={`px-2.5 py-1 rounded transition ${
                              currentVal === 'REVOKE'
                                ? 'bg-accent text-accent-contrast font-medium'
                                : 'bg-surface text-muted border border-hairline hover:bg-subtle hover:text-primary'
                            }`}
                          >
                            বাতিল করুন ✕
                          </button>
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
            ))}
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2 border-t border-[var(--border-hairline)]">
          <Button variant="secondary" onClick={onClose} disabled={saving}>
            বাতিল
          </Button>
          <Button onClick={handleSave} disabled={saving || loading}>
            {saving ? 'সংরক্ষণ হচ্ছে...' : 'পারমিশন আপডেট করুন'}
          </Button>
        </div>
      </div>
    </Modal>
  )
}

function RoleMatrixTab() {
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [permissions, setPermissions] = useState([])
  const [selectedRole, setSelectedRole] = useState('TEACHER')
  const [saving, setSaving] = useState(false)
  const [rolePermMap, setRolePermMap] = useState({}) // { [role]: Set of permIds }

  useEffect(() => {
    async function loadData() {
      try {
        setLoading(true)
        setError('')
        const [permsRes, rolesRes] = await Promise.all([
          api('/api/admin/rbac/permissions'),
          api('/api/admin/rbac/roles'),
        ])
        setPermissions(permsRes)

        const map = {}
        for (let i = 0; i < rolesRes.length; i++) {
          const r = rolesRes[i]
          map[r.role] = new Set(r.assignedPermissionIds)
        }
        setRolePermMap(map)
      } catch (err) {
        setError(err.message)
      } finally {
        setLoading(false)
      }
    }
    loadData()
  }, [])

  function togglePerm(role, permId) {
    if (role === 'ADMIN') return // ADMIN has all by default
    setRolePermMap((prev) => {
      const currentSet = new Set(prev[role] || [])
      if (currentSet.has(permId)) {
        currentSet.delete(permId)
      } else {
        currentSet.add(permId)
      }
      return { ...prev, [role]: currentSet }
    })
  }

  async function handleSaveRolePermissions(role) {
    try {
      setSaving(true)
      setError('')
      setSuccess('')
      const ids = Array.from(rolePermMap[role] || [])
      await api('/api/admin/rbac/roles', {
        method: 'PUT',
        body: { role, permissionIds: ids },
      })
      setSuccess(`${roleLabel(role)} রোলের পারমিশন সফলভাবে সংরক্ষিত হয়েছে!`)
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  // গ্রুপ অনুযায়ী পারমিশন
  const grouped = {}
  for (let i = 0; i < permissions.length; i++) {
    const p = permissions[i]
    if (!grouped[p.module]) grouped[p.module] = []
    grouped[p.module].push(p)
  }

  const roleList = [
    { code: 'TEACHER', label: 'শিক্ষক' },
    { code: 'ACCOUNTANT', label: 'হিসাবরক্ষক' },
    { code: 'STAFF', label: 'অফিস সহকারী' },
    { code: 'ADMIN', label: 'অ্যাডমিন (সর্বোচ্চ ক্ষমতা)' },
  ]

  return (
    <div className="space-y-4">
      {error && <Alert>{error}</Alert>}
      {success && <Alert type="success">{success}</Alert>}

      {/* ভূমিকা বাছার ট্যাব (Underline Tabs) */}
      <div className="flex flex-wrap gap-6 border-b border-hairline" role="tablist">
        {roleList.map((r) => (
          <button
            key={r.code}
            type="button"
            role="tab"
            aria-selected={selectedRole === r.code}
            onClick={() => {
              setSelectedRole(r.code)
              setSuccess('')
            }}
            className={`u-tab ${selectedRole === r.code ? 'active' : ''}`}
          >
            {r.label}
          </button>
        ))}
      </div>

      <LoadState loading={loading} error={null}>
        <div className="space-y-6">
          <div className="flex items-center justify-between bg-[var(--surface-subtle)] p-3 rounded-[12px] border border-[var(--border-hairline)]">
            <div>
              <span className="font-semibold text-[var(--ink-primary)]">{roleLabel(selectedRole)}</span> রোলের অনুমোদিত ক্ষমতা
              {selectedRole === 'ADMIN' && (
                <span className="text-xs text-muted ml-2 font-medium">(অ্যাডমিনের সব পারমিশন অপরিবর্তনীয়ভাবে চালু থাকে)</span>
              )}
            </div>
            {selectedRole !== 'ADMIN' && (
              <Button onClick={() => handleSaveRolePermissions(selectedRole)} disabled={saving}>
                {saving ? 'সংরক্ষণ হচ্ছে...' : `${roleLabel(selectedRole)} পারমিশন সংরক্ষণ`}
              </Button>
            )}
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {Object.entries(grouped).map(([mod, perms]) => (
              <Card key={mod} className="p-4">
                <h4 className="font-semibold text-sm text-[var(--ink-primary)] border-b border-[var(--border-hairline)] pb-2 mb-3 flex items-center justify-between">
                  <span>{MODULE_LABELS[mod] || mod}</span>
                  <span className="text-xs font-normal text-[var(--ink-secondary)]">{perms.length} টি ক্ষমতা</span>
                </h4>
                <div className="space-y-2">
                  {perms.map((p) => {
                    const isChecked = selectedRole === 'ADMIN' || (rolePermMap[selectedRole]?.has(p.id) ?? false)
                    return (
                      <label
                        key={p.id}
                        className={`flex items-start gap-2.5 p-2 rounded-lg cursor-pointer transition ${
                          isChecked ? 'bg-subtle border border-hairline' : 'hover:bg-subtle border border-transparent'
                        } ${selectedRole === 'ADMIN' ? 'cursor-not-allowed opacity-80' : ''}`}
                      >
                        <input
                          type="checkbox"
                          checked={isChecked}
                          disabled={selectedRole === 'ADMIN'}
                          onChange={() => togglePerm(selectedRole, p.id)}
                          className="mt-0.5 rounded border-hairline text-primary focus-ring"
                        />
                        <div className="text-xs">
                          <div className="font-medium text-[var(--ink-primary)]">{p.name}</div>
                          <div className="text-[var(--ink-secondary)] font-mono">{p.code}</div>
                        </div>
                      </label>
                    )
                  })}
                </div>
              </Card>
            ))}
          </div>
        </div>
      </LoadState>
    </div>
  )
}

function PhoneModal({ user, onClose, onSaved }) {
  const [phone, setPhone] = useState(user.phone || '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function save(event) {
    event.preventDefault()
    setError('')
    setSaving(true)
    try {
      await api(`/api/admin/users/${user.id}/phone`, { method: 'PUT', body: { phone } })
      onSaved?.()
      onClose()
    } catch (err) {
      setError(err.message)
      setSaving(false)
    }
  }

  return (
    <Modal title={`${user.fullName} — মোবাইল নম্বর`} onClose={onClose}>
      <form onSubmit={save} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <p className="text-sm text-[var(--ink-secondary)]">
          পাসওয়ার্ড ভুলে গেলে এই নম্বরে SMS কোড যাবে। খালি রাখলে নম্বর মুছে যাবে।
        </p>
        <TextField
          label="মোবাইল নম্বর"
          value={phone}
          onChange={(event) => setPhone(event.target.value)}
          hint="যেমন: 01712345678"
        />
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={saving}>
            বাতিল
          </Button>
          <Button type="submit" disabled={saving}>
            {saving ? 'সংরক্ষণ হচ্ছে...' : 'সংরক্ষণ করুন'}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

export default function UsersPage() {
  const { user: me } = useAuth()
  const { data, error, loading, reload } = useFetch('/api/admin/users')
  const [activeTab, setActiveTab] = useState('users') // 'users' | 'matrix'
  const [showCreate, setShowCreate] = useState(false)
  const [passwordInfo, setPasswordInfo] = useState(null)
  const [actionError, setActionError] = useState('')
  const [selectedUserForPerms, setSelectedUserForPerms] = useState(null)
  const [selectedUserForPhone, setSelectedUserForPhone] = useState(null)
  const [loginFilter, setLoginFilter] = useState('')
  const [sortBy, setSortBy] = useState('name')

  // ফিল্টার ও sort ক্লায়েন্টেই করি, কারণ ইউজারের তালিকা ছোট ও পুরোটাই একবারে আসে
  const visibleUsers = (data ?? [])
    .filter((u) => {
      if (loginFilter === 'never') return !u.lastLoginAt
      if (loginFilter === 'stale') return isStale(u.lastLoginAt)
      return true
    })
    .sort((a, b) => {
      if (sortBy === 'loginDesc' || sortBy === 'loginAsc') {
        const at = a.lastLoginAt ? new Date(a.lastLoginAt).getTime() : 0
        const bt = b.lastLoginAt ? new Date(b.lastLoginAt).getTime() : 0
        if (at !== bt) return sortBy === 'loginDesc' ? bt - at : at - bt
        return a.fullName.localeCompare(b.fullName, 'bn')
      }
      if (sortBy === 'role') {
        return a.role.localeCompare(b.role) || a.fullName.localeCompare(b.fullName, 'bn')
      }
      return a.fullName.localeCompare(b.fullName, 'bn')
    })

  async function run(action) {
    setActionError('')
    try {
      await action()
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  async function createUser(values) {
    const result = await api('/api/admin/users', { method: 'POST', body: values })
    // SEC-10: response-এ পাসওয়ার্ড নেই; one-time token দিয়ে একবার দেখানো হয়
    const revealed = await api(`/api/admin/users/temp-password/${result.revealToken}`, { method: 'POST' })
    setShowCreate(false)
    setPasswordInfo({
      title: 'অ্যাকাউন্ট তৈরি হয়েছে',
      username: result.user.username,
      password: revealed.temporaryPassword,
    })
    reload()
  }

  function resetPassword(target) {
    if (!window.confirm(`${target.username}-এর পাসওয়ার্ড রিসেট করবেন? তার সব লগইন বন্ধ হয়ে যাবে।`)) return
    run(async () => {
      const result = await api(`/api/admin/users/${target.id}/reset-password`, { method: 'POST' })
      // SEC-10: response-এ পাসওয়ার্ড নেই; one-time token দিয়ে একবার দেখানো হয়
      const revealed = await api(`/api/admin/users/temp-password/${result.revealToken}`, { method: 'POST' })
      setPasswordInfo({
        title: 'নতুন অস্থায়ী পাসওয়ার্ড',
        username: target.username,
        password: revealed.temporaryPassword,
      })
    })
  }

  function deactivate(target) {
    if (!window.confirm(`${target.username}-কে নিষ্ক্রিয় করবেন? সে সাথে সাথে বাইরে চলে যাবে।`)) return
    run(() => api(`/api/admin/users/${target.id}/deactivate`, { method: 'POST' }))
  }

  return (
    <>
      <PageHeader
        title="ইউজার ও ভূমিকা নিয়ন্ত্রণ (RBAC)"
        subtitle="সিস্টেম ইউজার, রোল এবং সূক্ষ্ম পারমিশন (Fine-Grained Permissions) ব্যবস্থাপনা"
        action={
          activeTab === 'users' && (
            <Button onClick={() => setShowCreate(true)}>নতুন ইউজার</Button>
          )
        }
      />

      {actionError && (
        <div className="mb-4">
          <Alert>{actionError}</Alert>
        </div>
      )}

      {/* ট্যাব নেভিগেশন */}
      <div className="flex border-b border-[var(--border-hairline)] mb-6 gap-6">
        <button
          type="button"
          onClick={() => setActiveTab('users')}
          className={`pb-3 text-sm font-semibold transition border-b-2 -mb-px ${
            activeTab === 'users'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:text-primary'
          }`}
        >
          ইউজার তালিকা ও অ্যাকাউন্ট
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('matrix')}
          className={`pb-3 text-sm font-semibold transition border-b-2 -mb-px ${
            activeTab === 'matrix'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:text-primary'
          }`}
        >
          রোল ও পারমিশন ম্যাট্রিক্স
        </button>
      </div>

      {activeTab === 'users' ? (
        <Card>
          <div className="flex flex-wrap items-end gap-3 border-b border-hairline p-4">
            <div className="w-full sm:w-56">
              <SelectField
                label="লগইন অনুযায়ী ফিল্টার"
                options={LOGIN_FILTER_OPTIONS}
                value={loginFilter}
                onChange={(event) => setLoginFilter(event.target.value)}
              />
            </div>
            <div className="w-full sm:w-64">
              <SelectField
                label="সাজানোর ক্রম"
                options={USER_SORT_OPTIONS}
                value={sortBy}
                onChange={(event) => setSortBy(event.target.value)}
              />
            </div>
            <span className="pb-2 text-xs text-muted">
              মোট <span className="num font-semibold text-primary">{visibleUsers.length}</span> জন
            </span>
          </div>
          <LoadState loading={loading} error={error}>
            {visibleUsers.length === 0 ? (
              <EmptyState>
                {data?.length === 0 ? 'কোনো ইউজার নেই।' : 'এই ফিল্টারে কোনো ইউজার নেই।'}
              </EmptyState>
            ) : (
              <Table headers={['নাম', 'ইউজারনেম', 'ভূমিকা', 'মোবাইল', 'অবস্থা', 'শেষ লগইন', 'পারমিশন', 'কাজ']}>
                {visibleUsers.map((u) => (
                  <tr key={u.id}>
                    <Td className="font-medium text-[var(--ink-primary)]">{u.fullName}</Td>
                    <Td className="font-mono text-[var(--ink-primary)]">{u.username}</Td>
                    <Td>
                      <Badge tone={u.role === 'ADMIN' ? 'red' : u.role === 'TEACHER' ? 'brand' : 'amber'}>
                        {roleLabel(u.role)}
                      </Badge>
                    </Td>
                    <Td className="whitespace-nowrap text-xs text-[var(--ink-secondary)]">
                      {u.phone ? (
                        <span className="font-mono">{u.phone}</span>
                      ) : (
                        <span className="text-[var(--ink-tertiary)]">নেই</span>
                      )}
                    </Td>
                    <Td>
                      <div className="flex flex-wrap gap-1">
                        <Badge tone={u.status === 'ACTIVE' ? 'green' : 'gray'}>
                          {u.status === 'ACTIVE' ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                        </Badge>
                        {u.mustChangePassword && <Badge tone="amber">প্রথম লগইন বাকি</Badge>}
                      </div>
                    </Td>
                    <Td className="whitespace-nowrap text-xs text-[var(--ink-secondary)]">
                      {u.lastLoginAt ? (
                        <div className="flex flex-col gap-1">
                          <span>{formatDateTime(u.lastLoginAt)}</span>
                          {u.status === 'ACTIVE' && isStale(u.lastLoginAt) && (
                            <Badge tone="amber">{STALE_DAYS}+ দিন লগইন নেই</Badge>
                          )}
                        </div>
                      ) : (
                        <span className="text-[var(--ink-tertiary)]">কখনো নয়</span>
                      )}
                    </Td>
                    <Td>
                      <Button
                        variant="secondary"
                        size="sm"
                        onClick={() => setSelectedUserForPerms(u)}
                      >
                        অনুমতি কাস্টমাইজ
                      </Button>
                    </Td>
                    <Td>
                      <div className="flex flex-wrap gap-2">
                        <Button variant="secondary" size="sm" onClick={() => setSelectedUserForPhone(u)}>
                          মোবাইল
                        </Button>
                        <Button variant="secondary" size="sm" onClick={() => resetPassword(u)}>
                          পাসওয়ার্ড রিসেট
                        </Button>
                        {u.status === 'ACTIVE' ? (
                          <Button variant="ghost" size="sm" disabled={u.id === me.id} onClick={() => deactivate(u)}>
                            নিষ্ক্রিয় করুন
                          </Button>
                        ) : (
                          <Button
                            size="sm"
                            onClick={() => run(() => api(`/api/admin/users/${u.id}/activate`, { method: 'POST' }))}
                          >
                            সক্রিয় করুন
                          </Button>
                        )}
                      </div>
                    </Td>
                  </tr>
                ))}
              </Table>
            )}
          </LoadState>
        </Card>
      ) : (
        <RoleMatrixTab />
      )}

      {showCreate && (
        <Modal title="নতুন ইউজার" onClose={() => setShowCreate(false)}>
          <EntityForm
            fields={FIELDS}
            submitLabel="তৈরি করুন"
            onSubmit={createUser}
            onCancel={() => setShowCreate(false)}
          />
        </Modal>
      )}

      {selectedUserForPerms && (
        <UserPermissionsModal
          user={selectedUserForPerms}
          onClose={() => setSelectedUserForPerms(null)}
          onUpdated={reload}
        />
      )}

      {selectedUserForPhone && (
        <PhoneModal
          user={selectedUserForPhone}
          onClose={() => setSelectedUserForPhone(null)}
          onSaved={reload}
        />
      )}

      {passwordInfo && (
        <PasswordDialog
          title={passwordInfo.title}
          username={passwordInfo.username}
          password={passwordInfo.password}
          onClose={() => setPasswordInfo(null)}
        />
      )}
    </>
  )
}
