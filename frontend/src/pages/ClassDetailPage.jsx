import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import EntityForm from '../components/EntityForm.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, Table, Td } from '../components/ui.jsx'
import { useFetch } from '../hooks/useFetch.js'

const GROUP_LABELS = {
  COMMON: 'সাধারণ (সকলের জন্য)',
  SCIENCE: 'বিজ্ঞান',
  HUMANITIES: 'মানবিক',
  BUSINESS_STUDIES: 'ব্যবসায় শিক্ষা',
}

const TYPE_LABELS = {
  COMPULSORY: 'বাধ্যতামূলক',
  GROUP: 'গ্রুপ বিষয়',
  OPTIONAL: 'ঐচ্ছিক (৪র্থ)',
}

export default function ClassDetailPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'

  const classes = useFetch('/api/classes')
  const sections = useFetch(`/api/classes/${id}/sections`)
  const assigned = useFetch(`/api/classes/${id}/subjects`)
  const allSubjects = useFetch('/api/subjects')
  const institutions = useFetch('/api/institutions')
  const teachers = useFetch('/api/teachers')

  const [modal, setModal] = useState(null) // { type: 'section', section? } অথবা { type: 'subject', subject? }
  const [printOpen, setPrintOpen] = useState(false)
  const [actionError, setActionError] = useState('')

  const schoolClass = classes.data?.find((c) => String(c.id) === id)

  const sectionFields = [
    { name: 'name', label: 'সেকশনের নাম', hint: 'যেমন: A, Padma, Boys', required: true },
    { name: 'shift', label: 'শিফট (ঐচ্ছিক)', hint: 'যেমন: Morning, Day' },
    { name: 'medium', label: 'মাধ্যম (ঐচ্ছিক)', hint: 'যেমন: Bangla, English, Alia' },
    { name: 'groupName', label: 'বিভাগ / গ্রুপ (ঐচ্ছিক)', hint: 'যেমন: Science, Business Studies' },
    { name: 'capacity', label: 'আসন সংখ্যা (ঐচ্ছিক)', type: 'number', hint: 'যেমন: 50' },
    {
      name: 'classTeacherId',
      label: 'শ্রেণি শিক্ষক (ঐচ্ছিক)',
      options: [
        { value: '', label: 'নির্ধারিত নয়' },
        ...(teachers.data ?? [])
          .filter((t) => t.active !== false)
          .map((t) => ({ value: String(t.id), label: t.fullName })),
      ],
    },
    {
      name: 'institutionId',
      label: 'স্কুল / ব্রাঞ্চ (ঐচ্ছিক)',
      options: [
        { value: '', label: 'ডিফল্ট প্রতিষ্ঠান' },
        ...(institutions.data ?? []).map((inst) => ({ value: String(inst.id), label: `${inst.name} (${inst.code})` })),
      ],
    },
  ]

  async function run(action, ...reloaders) {
    setActionError('')
    try {
      await action()
      reloaders.forEach((reload) => reload())
    } catch (err) {
      setActionError(err.message)
    }
  }

  async function saveSection(values) {
    const body = {
      name: values.name,
      shift: values.shift || null,
      medium: values.medium || null,
      groupName: values.groupName || null,
      capacity: values.capacity ? Number(values.capacity) : null,
      classTeacherId: values.classTeacherId ? Number(values.classTeacherId) : null,
      institutionId: values.institutionId ? Number(values.institutionId) : null,
    }
    const section = modal.section
    if (section) {
      await api(`/api/sections/${section.id}`, { method: 'PUT', body })
    } else {
      await api(`/api/classes/${id}/sections`, { method: 'POST', body })
    }
    setModal(null)
    sections.reload()
  }

  async function saveClassSubject(values) {
    const numOrNull = (v) => (v !== '' && v != null ? Number(v) : null)
    const subjectId = modal.subject ? modal.subject.id : Number(values.subjectId)
    const body = {
      subjectId,
      subjectOrder: values.subjectOrder !== '' && values.subjectOrder != null ? Number(values.subjectOrder) : 0,
      subjectGroup: values.subjectGroup || 'COMMON',
      subjectType: values.subjectType || 'COMPULSORY',
      fullMarks: numOrNull(values.fullMarks) ?? 100,
      passMarks: numOrNull(values.passMarks) ?? 33,
      cqFull: numOrNull(values.cqFull),
      cqPass: numOrNull(values.cqPass),
      mcqFull: numOrNull(values.mcqFull),
      mcqPass: numOrNull(values.mcqPass),
      practicalFull: numOrNull(values.practicalFull),
      practicalPass: numOrNull(values.practicalPass),
      combinedPairSubjectId: values.combinedPairSubjectId ? Number(values.combinedPairSubjectId) : null,
    }
    if (modal.subject) {
      await api(`/api/classes/${id}/subjects/${subjectId}`, { method: 'PUT', body })
    } else {
      await api(`/api/classes/${id}/subjects`, { method: 'POST', body })
    }
    setModal(null)
    assigned.reload()
  }

  const availableSubjects =
    allSubjects.data?.filter((s) => s.active && !assigned.data?.some((a) => a.id === s.id)) ?? []

  return (
    <>
      <div className="mb-3">
        <Link to="/classes" className="text-sm text-[var(--ink-secondary)] hover:text-[var(--ink-primary)] transition-colors">
          ← সব ক্লাস
        </Link>
      </div>

      {classes.data && !schoolClass ? (
        <Alert>এই ক্লাসটি পাওয়া যায়নি।</Alert>
      ) : (
        <PageHeader
          title={schoolClass ? schoolClass.name : '...'}
          subtitle={schoolClass && !schoolClass.active ? 'এই ক্লাসটি এখন নিষ্ক্রিয়' : undefined}
        />
      )}

      {actionError && (
        <div className="mb-4">
          <Alert>{actionError}</Alert>
        </div>
      )}

      <div className="space-y-8">
        {/* ---------- সেকশন ---------- */}
        <section>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-lg font-semibold text-[var(--ink-primary)]">সেকশন</h2>
            {isAdmin && schoolClass?.active && (
              <Button size="sm" onClick={() => setModal({ type: 'section' })}>
                নতুন সেকশন
              </Button>
            )}
          </div>
          <Card>
            <LoadState loading={sections.loading} error={sections.error}>
              {sections.data?.length === 0 ? (
                <EmptyState>এই ক্লাসে এখনো কোনো সেকশন নেই।</EmptyState>
              ) : (
                <Table headers={['নাম', 'শিফট / মাধ্যম / বিভাগ', 'আসন / শ্রেণি শিক্ষক', 'অবস্থা', isAdmin ? 'কাজ' : '']}>
                  {sections.data?.map((section) => (
                    <tr key={section.id}>
                      <Td className="font-medium text-[var(--ink-primary)]">
                        {section.name}
                        {section.institutionName && (
                          <span className="block text-[11px] text-muted">{section.institutionName}</span>
                        )}
                      </Td>
                      <Td className="text-xs text-muted">
                        {[section.shift, section.medium, section.groupName].filter(Boolean).join(' · ') || '—'}
                      </Td>
                      <Td className="text-xs text-muted">
                        {section.capacity != null ? <span className="num">{section.capacity} আসন</span> : '—'}
                        {section.classTeacherName && (
                          <span className="block text-primary">{section.classTeacherName}</span>
                        )}
                      </Td>
                      <Td>
                        <Badge tone={section.active ? 'green' : 'gray'}>
                          {section.active ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                        </Badge>
                      </Td>
                      <Td>
                        {isAdmin && (
                          <div className="flex flex-wrap gap-2">
                            <Button
                              variant="secondary"
                              size="sm"
                              onClick={() => setModal({ type: 'section', section })}
                            >
                              সম্পাদনা
                            </Button>
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() =>
                                run(
                                  () =>
                                    api(`/api/sections/${section.id}/${section.active ? 'deactivate' : 'activate'}`, {
                                      method: 'POST',
                                    }),
                                  sections.reload,
                                )
                              }
                            >
                              {section.active ? 'নিষ্ক্রিয় করুন' : 'সক্রিয় করুন'}
                            </Button>
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() =>
                                run(
                                  () => api(`/api/sections/${section.id}`, { method: 'DELETE' }),
                                  sections.reload,
                                )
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
        </section>

        {/* ---------- বিষয় ---------- */}
        <section>
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-lg font-semibold text-[var(--ink-primary)]">এই ক্লাসের বিষয় ও মানবণ্টন</h2>
            <div className="flex flex-wrap gap-2">
              {(assigned.data ?? []).length > 0 && (
                <Button variant="secondary" size="sm" onClick={() => setPrintOpen(true)}>
                  বিষয় তালিকা প্রিন্ট (A4)
                </Button>
              )}
              {isAdmin && schoolClass?.active && (
                <Button size="sm" onClick={() => setModal({ type: 'subject' })}>
                  বিষয় যোগ করুন
                </Button>
              )}
            </div>
          </div>
          <Card>
            <LoadState loading={assigned.loading} error={assigned.error}>
              {assigned.data?.length === 0 ? (
                <EmptyState>এই ক্লাসে এখনো কোনো বিষয় যোগ করা হয়নি।</EmptyState>
              ) : (
                <Table headers={['ক্রম', 'বিষয় (কোড)', 'গ্রুপ / ধরন', 'পূর্ণমান / পাস', 'যৌথ পেয়ার', isAdmin ? 'কাজ' : '']}>
                  {assigned.data?.map((subject) => (
                    <tr key={subject.id}>
                      <Td className="num text-xs">{subject.subjectOrder ?? 0}</Td>
                      <Td className="font-medium text-[var(--ink-primary)]">
                        {subject.name}{' '}
                        <span className="font-mono text-xs text-muted">({subject.code})</span>
                        {subject.nameEn && (
                          <span className="block text-xs text-muted">{subject.nameEn}</span>
                        )}
                      </Td>
                      <Td className="text-xs">
                        <div className="flex flex-wrap gap-1">
                          <Badge tone="gray">{GROUP_LABELS[subject.subjectGroup] ?? subject.subjectGroup}</Badge>
                          <Badge tone={subject.subjectType === 'OPTIONAL' ? 'amber' : 'brand'}>
                            {TYPE_LABELS[subject.subjectType] ?? subject.subjectType}
                          </Badge>
                        </div>
                      </Td>
                      <Td className="num text-xs">
                        <strong>{subject.fullMarks ?? 100}</strong> / পাস {subject.passMarks ?? 33}
                        {(subject.cqFull != null || subject.mcqFull != null || subject.practicalFull != null) && (
                          <span className="block text-[11px] text-muted">
                            {[
                              subject.cqFull != null ? `CQ: ${subject.cqFull}(${subject.cqPass ?? '-'})` : null,
                              subject.mcqFull != null ? `MCQ: ${subject.mcqFull}(${subject.mcqPass ?? '-'})` : null,
                              subject.practicalFull != null ? `Prac: ${subject.practicalFull}(${subject.practicalPass ?? '-'})` : null,
                            ].filter(Boolean).join(' · ')}
                          </span>
                        )}
                      </Td>
                      <Td className="text-xs text-muted">
                        {subject.combinedPairSubjectName || '—'}
                      </Td>
                      <Td>
                        {isAdmin && (
                          <div className="flex flex-wrap gap-2">
                            <Button
                              variant="secondary"
                              size="sm"
                              onClick={() => setModal({ type: 'subject', subject })}
                            >
                              মানবণ্টন
                            </Button>
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() => {
                                if (window.confirm(`"${subject.name}" এই ক্লাস থেকে সরাবেন?`)) {
                                  run(
                                    () => api(`/api/classes/${id}/subjects/${subject.id}`, { method: 'DELETE' }),
                                    assigned.reload,
                                  )
                                }
                              }}
                            >
                              সরান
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
        </section>
      </div>

      {modal?.type === 'section' && (
        <Modal title={modal.section ? 'সেকশন সম্পাদনা' : 'নতুন সেকশন'} onClose={() => setModal(null)}>
          <EntityForm
            fields={sectionFields}
            initial={
              modal.section
                ? {
                    ...modal.section,
                    capacity: modal.section.capacity != null ? String(modal.section.capacity) : '',
                    classTeacherId: modal.section.classTeacherId ? String(modal.section.classTeacherId) : '',
                    institutionId: modal.section.institutionId ? String(modal.section.institutionId) : '',
                  }
                : undefined
            }
            submitLabel="সংরক্ষণ করুন"
            onSubmit={saveSection}
            onCancel={() => setModal(null)}
          />
        </Modal>
      )}

      {modal?.type === 'subject' && (
        <Modal
          title={modal.subject ? `${modal.subject.name} — মানবণ্টন সম্পাদনা` : 'বিষয় যোগ ও মানবণ্টন'}
          onClose={() => setModal(null)}
        >
          {!modal.subject && availableSubjects.length === 0 ? (
            <div className="space-y-4">
              <Alert type="info">যোগ করার মতো কোনো সক্রিয় বিষয় নেই। আগে "বিষয়" পাতায় নতুন বিষয় বানান।</Alert>
              <div className="flex justify-end">
                <Button variant="secondary" onClick={() => setModal(null)}>
                  বন্ধ করুন
                </Button>
              </div>
            </div>
          ) : (
            <EntityForm
              fields={[
                ...(!modal.subject
                  ? [
                      {
                        name: 'subjectId',
                        label: 'বিষয়',
                        required: true,
                        options: [
                          { value: '', label: 'বেছে নিন' },
                          ...availableSubjects.map((s) => ({ value: String(s.id), label: `${s.name} (${s.code})` })),
                        ],
                      },
                    ]
                  : []),
                { name: 'subjectOrder', label: 'প্রিন্ট ক্রম (Subject Order)', type: 'number', defaultValue: 0 },
                {
                  name: 'subjectGroup',
                  label: 'গ্রুপ',
                  defaultValue: 'COMMON',
                  options: Object.entries(GROUP_LABELS).map(([value, label]) => ({ value, label })),
                },
                {
                  name: 'subjectType',
                  label: 'ধরন',
                  defaultValue: 'COMPULSORY',
                  options: Object.entries(TYPE_LABELS).map(([value, label]) => ({ value, label })),
                },
                { name: 'fullMarks', label: 'মোট পূর্ণমান', type: 'number', defaultValue: 100, required: true },
                { name: 'passMarks', label: 'মোট পাস মার্কস', type: 'number', defaultValue: 33, required: true },
                { name: 'cqFull', label: 'লিখিত / CQ পূর্ণমান (ঐচ্ছিক)', type: 'number' },
                { name: 'cqPass', label: 'লিখিত / CQ পাস মার্কস (ঐচ্ছিক)', type: 'number' },
                { name: 'mcqFull', label: 'MCQ পূর্ণমান (ঐচ্ছিক)', type: 'number' },
                { name: 'mcqPass', label: 'MCQ পাস মার্কস (ঐচ্ছিক)', type: 'number' },
                { name: 'practicalFull', label: 'ব্যবহারিক (Practical) পূর্ণমান (ঐচ্ছিক)', type: 'number' },
                { name: 'practicalPass', label: 'ব্যবহারিক পাস মার্কস (ঐচ্ছিক)', type: 'number' },
                {
                  name: 'combinedPairSubjectId',
                  label: 'যৌথ পাস পেয়ার বিষয় (যেমন বাংলা ১ম + ২য়)',
                  options: [
                    { value: '', label: 'নেই (একক পাস)' },
                    ...(assigned.data ?? [])
                      .filter((s) => !modal.subject || s.id !== modal.subject.id)
                      .map((s) => ({ value: String(s.id), label: `${s.name} (${s.code})` })),
                  ],
                },
              ]}
              initial={
                modal.subject
                  ? {
                      subjectOrder: String(modal.subject.subjectOrder ?? 0),
                      subjectGroup: modal.subject.subjectGroup ?? 'COMMON',
                      subjectType: modal.subject.subjectType ?? 'COMPULSORY',
                      fullMarks: String(modal.subject.fullMarks ?? 100),
                      passMarks: String(modal.subject.passMarks ?? 33),
                      cqFull: modal.subject.cqFull != null ? String(modal.subject.cqFull) : '',
                      cqPass: modal.subject.cqPass != null ? String(modal.subject.cqPass) : '',
                      mcqFull: modal.subject.mcqFull != null ? String(modal.subject.mcqFull) : '',
                      mcqPass: modal.subject.mcqPass != null ? String(modal.subject.mcqPass) : '',
                      practicalFull: modal.subject.practicalFull != null ? String(modal.subject.practicalFull) : '',
                      practicalPass: modal.subject.practicalPass != null ? String(modal.subject.practicalPass) : '',
                      combinedPairSubjectId: modal.subject.combinedPairSubjectId
                        ? String(modal.subject.combinedPairSubjectId)
                        : '',
                    }
                  : undefined
              }
              submitLabel={modal.subject ? 'সংরক্ষণ করুন' : 'যোগ করুন'}
              onSubmit={saveClassSubject}
              onCancel={() => setModal(null)}
            />
          )}
        </Modal>
      )}

      {printOpen && schoolClass && (
        <Modal title={`${schoolClass.name} — বিষয় ও মানবণ্টন তালিকা (A4)`} onClose={() => setPrintOpen(false)}>
          <div className="space-y-4">
            <div className="print-area space-y-3">
              <div className="text-center border-b border-hairline pb-2">
                <h3 className="text-base font-bold text-primary">
                  {schoolClass.name} {schoolClass.nameEn ? `(${schoolClass.nameEn})` : ''} — বিষয় ও মানবণ্টন
                </h3>
              </div>
              <table className="w-full border-collapse text-xs">
                <thead>
                  <tr className="border-b border-hairline text-left">
                    <th className="py-1.5 pr-2">ক্রম</th>
                    <th className="py-1.5 pr-2">কোড</th>
                    <th className="py-1.5 pr-2">বিষয়ের নাম</th>
                    <th className="py-1.5 pr-2">গ্রুপ / ধরন</th>
                    <th className="py-1.5 pr-2">পূর্ণমান (পাস)</th>
                    <th className="py-1.5">CQ / MCQ / Prac</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-hairline">
                  {(assigned.data ?? []).map((s, idx) => (
                    <tr key={s.id}>
                      <td className="py-1.5 pr-2 num">{s.subjectOrder || idx + 1}</td>
                      <td className="py-1.5 pr-2 font-mono">{s.code}</td>
                      <td className="py-1.5 pr-2 font-medium">{s.name}</td>
                      <td className="py-1.5 pr-2">
                        {GROUP_LABELS[s.subjectGroup] ?? s.subjectGroup} · {TYPE_LABELS[s.subjectType] ?? s.subjectType}
                      </td>
                      <td className="py-1.5 pr-2 num">
                        {s.fullMarks ?? 100} ({s.passMarks ?? 33})
                      </td>
                      <td className="py-1.5 num">
                        {[
                          s.cqFull != null ? `CQ ${s.cqFull}(${s.cqPass ?? '-'})` : null,
                          s.mcqFull != null ? `MCQ ${s.mcqFull}(${s.mcqPass ?? '-'})` : null,
                          s.practicalFull != null ? `P ${s.practicalFull}(${s.practicalPass ?? '-'})` : null,
                        ].filter(Boolean).join(', ') || '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="flex justify-end gap-2 print:hidden">
              <Button variant="secondary" onClick={() => setPrintOpen(false)}>
                বন্ধ করুন
              </Button>
              <Button onClick={() => window.print()}>প্রিন্ট করুন</Button>
            </div>
          </div>
        </Modal>
      )}
    </>
  )
}