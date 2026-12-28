import { useState } from 'react'
import { useNavigate } from 'react-router'
import { api, apiBlob } from '../api/client.js'
import EntityForm from '../components/EntityForm.jsx'
import TeacherPhoto from '../components/TeacherPhoto.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { downloadCsv } from '../utils/csv.js'
import { saveBlob } from '../utils/download.js'
import { todayISO } from '../utils/format.js'

// পর্দার শিক্ষক তালিকাই CSV-তে নামাই
function handleExportCsv(teachers) {
  if (!teachers || teachers.length === 0) return
  const headers = ['কর্মচারী আইডি', 'নাম', 'ফোন', 'ইমেইল', 'পদবি', 'যোগ্যতা', 'যোগদানের তারিখ', 'লগইন ইউজার', 'অবস্থা']
  const rows = teachers.map((t) => [
    t.employeeId ?? '',
    t.fullName,
    t.phone ?? '',
    t.email ?? '',
    t.designation ?? '',
    t.qualification ?? '',
    t.joiningDate ?? '',
    t.username ?? '',
    t.active ? 'সক্রিয়' : 'নিষ্ক্রিয়',
  ])
  downloadCsv(headers, rows, `teachers_${todayISO()}.csv`)
}

export default function TeachersPage() {
  const navigate = useNavigate()
  const teachers = useQuery('/api/teachers')
  const users = useQuery('/api/admin/users')
  const [modal, setModal] = useState(null) // { teacher? }
  const [actionError, setActionError] = useState('')
  const [excelBusy, setExcelBusy] = useState(false)

  async function handleExportExcel() {
    setExcelBusy(true)
    try {
      const blob = await apiBlob('/api/reports/export/teachers')
      saveBlob(blob, `teachers_${todayISO()}.xlsx`)
    } catch (err) {
      setActionError(err.message || 'এক্সেল তৈরি করা যায়নি')
    } finally {
      setExcelBusy(false)
    }
  }

  async function run(action) {
    setActionError('')
    try {
      await action()
      teachers.reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  // যে সক্রিয় শিক্ষক-ইউজার এখনো কারো সাথে যুক্ত নয় (সম্পাদনার সময় নিজের ইউজারটাও থাকে)
  function buildFields(current) {
    const linked = new Set((teachers.data ?? []).map((t) => t.userId).filter(Boolean))
    const free = (users.data ?? []).filter(
      (u) => u.role === 'TEACHER' && u.status === 'ACTIVE' && (!linked.has(u.id) || u.id === current?.userId),
    )
    return [
      { name: 'employeeId', label: 'কর্মচারী আইডি (ঐচ্ছিক)', hint: 'যেমন: T-2026-001' },
      { name: 'fullName', label: 'পুরো নাম', required: true },
      { name: 'phone', label: 'ফোন নম্বর (ঐচ্ছিক)', hint: 'যেমন: 01712345678' },
      { name: 'email', label: 'ইমেইল (ঐচ্ছিক)', type: 'email' },
      { name: 'designation', label: 'পদবি (ঐচ্ছিক)', hint: 'যেমন: সহকারী শিক্ষক' },
      { name: 'qualification', label: 'শিক্ষাগত যোগ্যতা (ঐচ্ছিক)', hint: 'যেমন: M.Sc in Mathematics' },
      { name: 'joiningDate', label: 'যোগদানের তারিখ (ঐচ্ছিক)', type: 'date' },
      { name: 'address', label: 'ঠিকানা (ঐচ্ছিক)' },
      {
        name: 'userId',
        label: 'লগইন ইউজার (ঐচ্ছিক)',
        options: [
          { value: '', label: 'লগইন যুক্ত নেই' },
          ...free.map((u) => ({ value: String(u.id), label: `${u.fullName} (${u.username})` })),
        ],
      },
    ]
  }

  async function save(values) {
    const body = {
      employeeId: values.employeeId || null,
      fullName: values.fullName,
      phone: values.phone || null,
      email: values.email || null,
      designation: values.designation || null,
      qualification: values.qualification || null,
      joiningDate: values.joiningDate || null,
      address: values.address || null,
      userId: values.userId ? Number(values.userId) : null,
    }
    if (modal.teacher) {
      await api(`/api/teachers/${modal.teacher.id}`, { method: 'PUT', body })
    } else {
      await api('/api/teachers', { method: 'POST', body })
    }
    setModal(null)
    teachers.reload()
  }

  return (
    <>
      <PageHeader
        title="শিক্ষক"
        subtitle="হাজিরা নিতে শিক্ষকের একটা লগইন ইউজার যুক্ত থাকতে হবে"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => handleExportCsv(teachers.data)} disabled={!teachers.data?.length}>
              CSV ডাউনলোড
            </Button>
            <Button variant="secondary" onClick={handleExportExcel} disabled={excelBusy}>
              {excelBusy ? 'তৈরি...' : '📥 এক্সেল'}
            </Button>
            <Button onClick={() => setModal({})}>নতুন শিক্ষক</Button>
          </div>
        }
      />

      {actionError && (
        <div className="mb-4">
          <Alert>{actionError}</Alert>
        </div>
      )}

      <Card>
        <LoadState loading={teachers.loading} error={teachers.error}>
          {teachers.data?.length === 0 ? (
            <EmptyState>এখনো কোনো শিক্ষক নেই।</EmptyState>
          ) : (
            <Table headers={['ছবি', 'আইডি ও নাম', 'যোগাযোগ', 'পদবি ও যোগ্যতা', 'লগইন', 'অবস্থা', 'কাজ']}>
              {teachers.data?.map((t) => (
                <tr key={t.id}>
                  <Td>
                    <TeacherPhoto teacherId={t.id} name={t.fullName} className="h-10 w-10 text-sm" />
                  </Td>
                  <Td>
                    <p className="font-semibold text-[var(--ink-primary)]">{t.fullName}</p>
                    <p className="font-mono text-xs text-[var(--ink-secondary)] font-medium">{t.employeeId ?? '—'}</p>
                  </Td>
                  <Td>
                    <p className="font-mono text-xs">{t.phone ?? '—'}</p>
                    <p className="text-xs text-[var(--ink-secondary)]">{t.email ?? '—'}</p>
                  </Td>
                  <Td>
                    <p className="text-sm font-medium text-[var(--ink-primary)]">{t.designation ?? '—'}</p>
                    <p className="text-xs text-[var(--ink-secondary)]">{t.qualification ?? '—'}</p>
                  </Td>
                  <Td className="font-mono text-xs">{t.username ?? '—'}</Td>
                  <Td>
                    <Badge tone={t.active ? 'green' : 'gray'}>{t.active ? 'সক্রিয়' : 'নিষ্ক্রিয়'}</Badge>
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button size="sm" onClick={() => navigate(`/teachers/${t.id}`)}>
                        বরাদ্দ
                      </Button>
                      <Button variant="secondary" size="sm" onClick={() => setModal({ teacher: t })}>
                        সম্পাদনা
                      </Button>
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() =>
                          run(() => api(`/api/teachers/${t.id}/${t.active ? 'deactivate' : 'activate'}`, { method: 'POST' }))
                        }
                      >
                        {t.active ? 'নিষ্ক্রিয় করুন' : 'সক্রিয় করুন'}
                      </Button>
                    </div>
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>

      {modal && (
        <Modal title={modal.teacher ? 'শিক্ষক সম্পাদনা' : 'নতুন শিক্ষক'} onClose={() => setModal(null)}>
          <EntityForm
            fields={buildFields(modal.teacher)}
            initial={modal.teacher ? { ...modal.teacher, userId: modal.teacher.userId ? String(modal.teacher.userId) : '' } : undefined}
            submitLabel="সংরক্ষণ করুন"
            onSubmit={save}
            onCancel={() => setModal(null)}
          />
        </Modal>
      )}
    </>
  )
}