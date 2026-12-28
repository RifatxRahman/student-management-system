import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import EntityForm from '../components/EntityForm.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, Table, Td } from '../components/ui.jsx'
import { useFetch } from '../hooks/useFetch.js'

const FIELDS = [
  { name: 'name', label: 'ক্লাসের নাম (বাংলা)', hint: 'যেমন: ষষ্ঠ শ্রেণি', required: true },
  { name: 'nameEn', label: 'ইংরেজি নাম (ঐচ্ছিক)', hint: 'যেমন: Class Six' },
  { name: 'displayOrder', label: 'ক্রম', type: 'number', hint: 'ছোট সংখ্যা আগে দেখাবে', defaultValue: 0, required: true },
  {
    name: 'hasGroup',
    label: 'গ্রুপ / বিভাগ সাপোর্ট',
    defaultValue: 'false',
    options: [
      { value: 'false', label: 'না (সাধারণ শ্রেণি)' },
      { value: 'true', label: 'হ্যাঁ (বিজ্ঞান / মানবিক / ব্যবসায়)' },
    ],
  },
]

export default function ClassesPage() {
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'
  const { data, error, loading, reload } = useFetch('/api/classes')
  const [sectionClassId, setSectionClassId] = useState('')
  const sectionsUrl = sectionClassId ? `/api/sections?classId=${sectionClassId}` : '/api/sections'
  const allSections = useFetch(sectionsUrl)
  const [modal, setModal] = useState(null)
  const [actionError, setActionError] = useState('')

  async function run(action) {
    setActionError('')
    try {
      await action()
      reload()
      allSections.reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  async function save(values) {
    const body = {
      name: values.name,
      nameEn: values.nameEn || null,
      displayOrder: Number(values.displayOrder),
      hasGroup: values.hasGroup === 'true' || values.hasGroup === true,
    }
    const schoolClass = modal.schoolClass
    if (schoolClass) {
      await api(`/api/classes/${schoolClass.id}`, { method: 'PUT', body })
    } else {
      await api('/api/classes', { method: 'POST', body })
    }
    setModal(null)
    reload()
  }

  return (
    <>
      <PageHeader
        title="ক্লাস ও সেকশন"
        subtitle="ক্লাসের নামে ক্লিক করে সেকশন ও বিষয় দেখুন"
        action={isAdmin && <Button onClick={() => setModal({})}>নতুন ক্লাস</Button>}
      />

      {actionError && (
        <div className="mb-4">
          <Alert>{actionError}</Alert>
        </div>
      )}

      <Card>
        <LoadState loading={loading} error={error}>
          {data?.length === 0 ? (
            <EmptyState>এখনো কোনো ক্লাস নেই।</EmptyState>
          ) : (
            <Table headers={['ক্রম', 'নাম', 'গ্রুপ', 'অবস্থা', isAdmin ? 'কাজ' : '']}>
              {data?.map((schoolClass) => (
                <tr key={schoolClass.id}>
                  <Td className="num">{schoolClass.displayOrder}</Td>
                  <Td>
                    <Link
                      to={`/classes/${schoolClass.id}`}
                      className="font-semibold text-primary hover:underline"
                    >
                      {schoolClass.name}
                    </Link>
                    {schoolClass.nameEn && (
                      <span className="block text-xs text-muted">{schoolClass.nameEn}</span>
                    )}
                  </Td>
                  <Td>
                    <Badge tone={schoolClass.hasGroup ? 'brand' : 'gray'}>
                      {schoolClass.hasGroup ? 'হ্যাঁ' : 'না'}
                    </Badge>
                  </Td>
                  <Td>
                    <Badge tone={schoolClass.active ? 'green' : 'gray'}>
                      {schoolClass.active ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                    </Badge>
                  </Td>
                  <Td>
                    {isAdmin && (
                      <div className="flex flex-wrap gap-2">
                        <Button variant="secondary" size="sm" onClick={() => setModal({ schoolClass })}>
                          সম্পাদনা
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() =>
                            run(() =>
                              api(`/api/classes/${schoolClass.id}/${schoolClass.active ? 'deactivate' : 'activate'}`, {
                                method: 'POST',
                              }),
                            )
                          }
                        >
                          {schoolClass.active ? 'নিষ্ক্রিয় করুন' : 'সক্রিয় করুন'}
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() =>
                            run(() => api(`/api/classes/${schoolClass.id}`, { method: 'DELETE' }))
                          }
                        >
                          মুছুন
                        </Button>
                      </div>
                    )}
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>

      {/* ---------- সব শাখা ও শিফট (Class ক্রম অনুযায়ী) ---------- */}
      <div className="mt-8 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-primary">সকল শাখা ও শিফট (Sections)</h2>
            <p className="text-xs text-muted">শ্রেণির ক্রম অনুযায়ী সাজানো</p>
          </div>
          <select
            value={sectionClassId}
            onChange={(e) => setSectionClassId(e.target.value)}
            className="rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring"
          >
            <option value="">সব শ্রেণি</option>
            {(data ?? []).map((c) => (
              <option key={c.id} value={String(c.id)}>
                {c.name}
              </option>
            ))}
          </select>
        </div>

        <Card>
          <LoadState loading={allSections.loading} error={allSections.error}>
            {(allSections.data ?? []).length === 0 ? (
              <EmptyState>কোনো শাখা পাওয়া যায়নি।</EmptyState>
            ) : (
              <Table headers={['শ্রেণি', 'সেকশন', 'স্কুল / ব্রাঞ্চ', 'শিফট / বিভাগ', 'আসন', 'শ্রেণি শিক্ষক', 'অবস্থা']}>
                {allSections.data.map((sec) => (
                  <tr key={sec.id}>
                    <Td className="font-medium">
                      <Link to={`/classes/${sec.classId}`} className="hover:underline">
                        {sec.className}
                      </Link>
                    </Td>
                    <Td className="font-semibold">{sec.name}</Td>
                    <Td className="text-xs text-muted">{sec.institutionName || '—'}</Td>
                    <Td className="text-xs text-muted">
                      {[sec.shift, sec.medium, sec.groupName].filter(Boolean).join(' · ') || '—'}
                    </Td>
                    <Td className="num text-xs">{sec.capacity ?? '—'}</Td>
                    <Td className="text-xs">{sec.classTeacherName || '—'}</Td>
                    <Td>
                      <Badge tone={sec.active ? 'green' : 'gray'}>
                        {sec.active ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                      </Badge>
                    </Td>
                  </tr>
                ))}
              </Table>
            )}
          </LoadState>
        </Card>
      </div>

      {modal && (
        <Modal title={modal.schoolClass ? 'ক্লাস সম্পাদনা' : 'নতুন ক্লাস'} onClose={() => setModal(null)}>
          <EntityForm
            fields={FIELDS}
            initial={
              modal.schoolClass
                ? {
                    ...modal.schoolClass,
                    hasGroup: modal.schoolClass.hasGroup ? 'true' : 'false',
                  }
                : undefined
            }
            submitLabel="সংরক্ষণ করুন"
            onSubmit={save}
            onCancel={() => setModal(null)}
          />
        </Modal>
      )}
    </>
  )
}