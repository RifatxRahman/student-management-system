import { useState } from 'react'
import { api } from '../api/client.js'
import { useQuery } from '../hooks/useQuery.js'
import { EXAM_TYPE_OPTIONS } from '../utils/format.js'
import EntityForm from './EntityForm.jsx'
import { FormActions } from './extra.jsx'
import { Alert, Modal, SelectField, TextField } from './ui.jsx'

// ---------- নতুন পরীক্ষা ----------
export function ExamCreateModal({ onDone, onClose }) {
  const sessions = useQuery('/api/sessions')
  const classes = useQuery('/api/classes')
  const [values, setValues] = useState({
    sessionId: '',
    classId: '',
    name: '',
    type: 'MIDTERM',
    copySubjects: true,
    startDate: '',
    endDate: '',
  })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const sessionList = sessions.data ?? []
  const activeSession = sessionList.find((s) => s.active)
  // কিছু না বাছলে সক্রিয় সেশনটাই ধরা হয়
  const sessionId = values.sessionId || (activeSession ? String(activeSession.id) : '')

  const sessionOptions = [
    { value: '', label: 'বাছুন' },
    ...sessionList.map((s) => ({ value: String(s.id), label: s.active ? `${s.name} (সক্রিয়)` : s.name })),
  ]
  const classOptions = [
    { value: '', label: 'বাছুন' },
    ...(classes.data ?? []).filter((c) => c.active).map((c) => ({ value: String(c.id), label: c.name })),
  ]

  function change(name) {
    return (event) => setValues((current) => ({ ...current, [name]: event.target.value }))
  }

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const detail = await api('/api/exams', {
        method: 'POST',
        body: {
          sessionId: Number(sessionId),
          classId: Number(values.classId),
          name: values.name.trim(),
          type: values.type,
          copySubjects: values.copySubjects,
          startDate: values.startDate || null,
          endDate: values.endDate || null,
        },
      })
      onDone(detail)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="নতুন পরীক্ষা" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <SelectField label="সেশন" options={sessionOptions} value={sessionId} onChange={change('sessionId')} required />
        <SelectField label="ক্লাস" options={classOptions} value={values.classId} onChange={change('classId')} required />
        <TextField
          label="পরীক্ষার নাম"
          hint="যেমন: অর্ধবার্ষিক পরীক্ষা"
          maxLength={100}
          value={values.name}
          onChange={change('name')}
          required
        />
        <SelectField label="ধরন" options={EXAM_TYPE_OPTIONS} value={values.type} onChange={change('type')} />
        <div className="grid gap-3 sm:grid-cols-2">
          <TextField label="শুরুর তারিখ (ঐচ্ছিক)" type="date" value={values.startDate} onChange={change('startDate')} />
          <TextField label="শেষের তারিখ (ঐচ্ছিক)" type="date" value={values.endDate} onChange={change('endDate')} />
        </div>
        <label className="flex items-start gap-2 text-sm text-[var(--ink-secondary)] cursor-pointer">
          <input
            type="checkbox"
            className="mt-1 rounded border-hairline text-primary focus-ring"
            checked={values.copySubjects}
            onChange={(event) => setValues((current) => ({ ...current, copySubjects: event.target.checked }))}
          />
          <span>
            ক্লাসের সব বিষয় যোগ করুন (প্রতিটা ফুল ১০০, পাস ৩৩)
            <span className="block text-xs text-[var(--ink-tertiary)]">পরে প্রতিটা বিষয়ের মার্কস আলাদাভাবে বদলানো যায়।</span>
          </span>
        </label>
        <FormActions busy={busy} submitLabel="পরীক্ষা তৈরি করুন" onCancel={onClose} />
      </form>
    </Modal>
  )
}

// ---------- নাম ও ধরন বদল ----------
const EDIT_FIELDS = [
  { name: 'name', label: 'পরীক্ষার নাম', required: true },
  { name: 'type', label: 'ধরন', required: true, options: EXAM_TYPE_OPTIONS },
  { name: 'startDate', label: 'শুরুর তারিখ (ঐচ্ছিক)', type: 'date' },
  { name: 'endDate', label: 'শেষের তারিখ (ঐচ্ছিক)', type: 'date' },
]

export function ExamEditModal({ exam, onDone, onClose }) {
  async function save(values) {
    await api(`/api/exams/${exam.id}`, {
      method: 'PUT',
      body: {
        name: values.name.trim(),
        type: values.type,
        startDate: values.startDate || null,
        endDate: values.endDate || null,
      },
    })
    onDone()
  }

  return (
    <Modal title="পরীক্ষা সম্পাদনা" onClose={onClose}>
      <EntityForm
        fields={EDIT_FIELDS}
        initial={{
          name: exam.name,
          type: exam.type,
          startDate: exam.startDate || '',
          endDate: exam.endDate || '',
        }}
        submitLabel="সংরক্ষণ করুন"
        onSubmit={save}
        onCancel={onClose}
      />
    </Modal>
  )
}

// ---------- বিষয় যোগ ----------
export function SubjectAddModal({ exam, existingSubjectIds, onDone, onClose }) {
  const classSubjects = useQuery(`/api/classes/${exam.classId}/subjects`)
  const [values, setValues] = useState({
    subjectId: '',
    fullMarks: '100',
    passMarks: '33',
    optional: false,
    hasComponents: false,
    mcqFull: '30',
    cqFull: '70',
    caFull: '0',
    practicalFull: '0',
    subjectOrder: '0',
    examDate: '',
    examTime: '',
  })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const subjectOptions = [
    { value: '', label: 'বাছুন' },
    ...(classSubjects.data ?? [])
      .filter((s) => s.active !== false && !existingSubjectIds.includes(s.id))
      .map((s) => ({ value: String(s.id), label: s.code ? `${s.name} (${s.code})` : s.name })),
  ]

  function change(name) {
    return (event) => {
      const nextVal = event.target.value
      setValues((current) => {
        const next = { ...current, [name]: nextVal }
        if (current.hasComponents && ['mcqFull', 'cqFull', 'caFull', 'practicalFull'].includes(name)) {
          const sum =
            (Number(next.mcqFull) || 0) +
            (Number(next.cqFull) || 0) +
            (Number(next.caFull) || 0) +
            (Number(next.practicalFull) || 0)
          next.fullMarks = String(sum)
        }
        return next
      })
    }
  }

  function toggleComponents(checked) {
    setValues((current) => {
      const next = { ...current, hasComponents: checked }
      if (checked) {
        const sum =
          (Number(current.mcqFull) || 0) +
          (Number(current.cqFull) || 0) +
          (Number(current.caFull) || 0) +
          (Number(current.practicalFull) || 0)
        if (sum > 0) next.fullMarks = String(sum)
      }
      return next
    })
  }

  async function submit(event) {
    event.preventDefault()
    const full = Number(values.fullMarks)
    const pass = Number(values.passMarks)
    if (!(full > 0)) {
      setError('ফুল মার্কস ০-র বেশি হতে হবে')
      return
    }
    if (Number.isNaN(pass) || pass < 0 || pass > full) {
      setError('পাস মার্কস ০ থেকে ফুল মার্কসের মধ্যে হতে হবে')
      return
    }
    setBusy(true)
    setError('')
    try {
      await api(`/api/exams/${exam.id}/subjects`, {
        method: 'POST',
        body: {
          subjectId: Number(values.subjectId),
          fullMarks: full,
          passMarks: pass,
          optional: values.optional,
          hasComponents: values.hasComponents,
          mcqFull: values.hasComponents ? Number(values.mcqFull || 0) : null,
          cqFull: values.hasComponents ? Number(values.cqFull || 0) : null,
          caFull: values.hasComponents ? Number(values.caFull || 0) : null,
          practicalFull: values.hasComponents ? Number(values.practicalFull || 0) : null,
          subjectOrder: values.subjectOrder !== '' ? Number(values.subjectOrder) : 0,
          examDate: values.examDate || null,
          examTime: values.examTime.trim() || null,
        },
      })
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="বিষয় যোগ করুন" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <SelectField
          label="বিষয়"
          options={subjectOptions}
          value={values.subjectId}
          onChange={change('subjectId')}
          required
        />
        <p className="-mt-2 text-xs text-muted">শুধু এই ক্লাসের বিষয় আসে। না পেলে আগে ক্লাস পাতা থেকে বিষয় যোগ করুন।</p>

        <label className="flex items-center gap-2 text-sm text-primary cursor-pointer">
          <input
            type="checkbox"
            className="rounded border-hairline accent-[var(--accent-solid)]"
            checked={values.hasComponents}
            onChange={(event) => toggleComponents(event.target.checked)}
          />
          <span>কম্পোনেন্ট ভিত্তিক নম্বর (MCQ / CQ / CA / Practical)</span>
        </label>

        {values.hasComponents && (
          <div className="grid grid-cols-2 gap-2.5 rounded-xl border border-hairline bg-subtle p-3 sm:grid-cols-4">
            <TextField label="MCQ" type="number" min="0" step="0.01" value={values.mcqFull} onChange={change('mcqFull')} />
            <TextField label="CQ" type="number" min="0" step="0.01" value={values.cqFull} onChange={change('cqFull')} />
            <TextField label="CA" type="number" min="0" step="0.01" value={values.caFull} onChange={change('caFull')} />
            <TextField label="Practical" type="number" min="0" step="0.01" value={values.practicalFull} onChange={change('practicalFull')} />
          </div>
        )}

        <div className="grid gap-3 sm:grid-cols-2">
          <TextField label="ফুল মার্কস" type="number" min="0.01" step="0.01" value={values.fullMarks} onChange={change('fullMarks')} required />
          <TextField label="পাস মার্কস" type="number" min="0" step="0.01" value={values.passMarks} onChange={change('passMarks')} required />
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          <TextField label="ক্রম (Subject Order)" type="number" min="0" value={values.subjectOrder} onChange={change('subjectOrder')} />
          <TextField label="পরীক্ষার তারিখ (ঐচ্ছিক)" type="date" value={values.examDate} onChange={change('examDate')} />
          <TextField label="সময় (ঐচ্ছিক)" placeholder="১০:০০–০১:০০" value={values.examTime} onChange={change('examTime')} />
        </div>
        <label className="flex items-center gap-2 text-sm text-[var(--ink-secondary)] cursor-pointer">
          <input
            type="checkbox"
            className="rounded border-hairline text-primary focus-ring"
            checked={values.optional}
            onChange={(event) => setValues((current) => ({ ...current, optional: event.target.checked }))}
          />
          ঐচ্ছিক বিষয় (পাস না করলে ফেল ধরা হয় না, ভালো করলে GPA-তে বোনাস)
        </label>
        <FormActions busy={busy} submitLabel="যোগ করুন" onCancel={onClose} />
      </form>
    </Modal>
  )
}

// ---------- বিষয়ের মার্কস বদল ----------
export function SubjectEditModal({ subject, onDone, onClose }) {
  const [values, setValues] = useState({
    fullMarks: String(Number(subject.fullMarks)),
    passMarks: String(Number(subject.passMarks)),
    optional: subject.optional,
    hasComponents: Boolean(subject.hasComponents),
    mcqFull: String(Number(subject.mcqFull ?? 30)),
    cqFull: String(Number(subject.cqFull ?? 70)),
    caFull: String(Number(subject.caFull ?? 0)),
    practicalFull: String(Number(subject.practicalFull ?? 0)),
    subjectOrder: String(subject.subjectOrder ?? 0),
    examDate: subject.examDate || '',
    examTime: subject.examTime || '',
  })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  function change(name) {
    return (event) => {
      const nextVal = event.target.value
      setValues((current) => {
        const next = { ...current, [name]: nextVal }
        if (current.hasComponents && ['mcqFull', 'cqFull', 'caFull', 'practicalFull'].includes(name)) {
          const sum =
            (Number(next.mcqFull) || 0) +
            (Number(next.cqFull) || 0) +
            (Number(next.caFull) || 0) +
            (Number(next.practicalFull) || 0)
          next.fullMarks = String(sum)
        }
        return next
      })
    }
  }

  async function submit(event) {
    event.preventDefault()
    const full = Number(values.fullMarks)
    const pass = Number(values.passMarks)
    if (!(full > 0)) {
      setError('ফুল মার্কস ০-র বেশি হতে হবে')
      return
    }
    if (Number.isNaN(pass) || pass < 0 || pass > full) {
      setError('পাস মার্কস ০ থেকে ফুল মার্কসের মধ্যে হতে হবে')
      return
    }
    setBusy(true)
    setError('')
    try {
      await api(`/api/exams/subjects/${subject.id}`, {
        method: 'PUT',
        body: {
          fullMarks: full,
          passMarks: pass,
          optional: values.optional,
          hasComponents: values.hasComponents,
          mcqFull: values.hasComponents ? Number(values.mcqFull || 0) : null,
          cqFull: values.hasComponents ? Number(values.cqFull || 0) : null,
          caFull: values.hasComponents ? Number(values.caFull || 0) : null,
          practicalFull: values.hasComponents ? Number(values.practicalFull || 0) : null,
          subjectOrder: values.subjectOrder !== '' ? Number(values.subjectOrder) : 0,
          examDate: values.examDate || null,
          examTime: values.examTime.trim() || null,
        },
      })
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={`${subject.subjectName}: মার্কস বদল`} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <label className="flex items-center gap-2 text-sm text-primary cursor-pointer">
          <input
            type="checkbox"
            className="rounded border-hairline accent-[var(--accent-solid)]"
            checked={values.hasComponents}
            onChange={(event) => setValues((current) => ({ ...current, hasComponents: event.target.checked }))}
          />
          <span>কম্পোনেন্ট ভিত্তিক নম্বর (MCQ / CQ / CA / Practical)</span>
        </label>
        {values.hasComponents && (
          <div className="grid grid-cols-2 gap-2.5 rounded-xl border border-hairline bg-subtle p-3 sm:grid-cols-4">
            <TextField label="MCQ" type="number" min="0" step="0.01" value={values.mcqFull} onChange={change('mcqFull')} />
            <TextField label="CQ" type="number" min="0" step="0.01" value={values.cqFull} onChange={change('cqFull')} />
            <TextField label="CA" type="number" min="0" step="0.01" value={values.caFull} onChange={change('caFull')} />
            <TextField label="Practical" type="number" min="0" step="0.01" value={values.practicalFull} onChange={change('practicalFull')} />
          </div>
        )}
        <div className="grid gap-3 sm:grid-cols-2">
          <TextField label="ফুল মার্কস" type="number" min="0.01" step="0.01" value={values.fullMarks} onChange={change('fullMarks')} required />
          <TextField label="পাস মার্কস" type="number" min="0" step="0.01" value={values.passMarks} onChange={change('passMarks')} required />
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          <TextField label="ক্রম (Subject Order)" type="number" min="0" value={values.subjectOrder} onChange={change('subjectOrder')} />
          <TextField label="পরীক্ষার তারিখ (ঐচ্ছিক)" type="date" value={values.examDate} onChange={change('examDate')} />
          <TextField label="সময় (ঐচ্ছিক)" placeholder="১০:০০–০১:০০" value={values.examTime} onChange={change('examTime')} />
        </div>
        <label className="flex items-center gap-2 text-sm text-[var(--ink-secondary)] cursor-pointer">
          <input
            type="checkbox"
            className="rounded border-hairline text-primary focus-ring"
            checked={values.optional}
            onChange={(event) => setValues((current) => ({ ...current, optional: event.target.checked }))}
          />
          ঐচ্ছিক বিষয়
        </label>
        <p className="text-xs text-[var(--ink-tertiary)]">
          এই বিষয়ে ইতিমধ্যে মার্কস এন্ট্রি হয়ে থাকলে ফুল মার্কস তার সর্বোচ্চ নম্বরের কম করা যায় না।
        </p>
        <FormActions busy={busy} submitLabel="সংরক্ষণ করুন" onCancel={onClose} />
      </form>
    </Modal>
  )
}