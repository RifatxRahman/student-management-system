import { useMemo, useState } from 'react'
import { api } from '../api/client.js'
import AdmitCard from '../components/print/AdmitCard.jsx'
import CombinedMarksheet from '../components/print/CombinedMarksheet.jsx'
import Marksheet from '../components/print/Marksheet.jsx'
import SeatPlanCard from '../components/print/SeatPlan.jsx'
import StudentIdCardPrint from '../components/print/StudentIdCardPrint.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  LoadState,
  Modal,
  PageHeader,
  SelectField,
  TextField,
} from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

const DOC_TYPES = [
  { value: 'MARKSHEET', label: 'মার্কশিট (Marks Sheet)' },
  { value: 'COMBINED_MARKSHEET', label: 'কম্বাইন্ড মার্কশিট (Grand Final)' },
  { value: 'RESULT_SHEET', label: 'রেজাল্ট শিট (Result Sheet)' },
  { value: 'RESULT_SUMMARY', label: 'ফলাফল সামারি (Boys/Girls)' },
  { value: 'ADMIT_CARD', label: 'প্রবেশপত্র (Admit Card)' },
  { value: 'SEAT_PLAN', label: 'আসন বিন্যাস (Seat Plan)' },
  { value: 'FEE_RECEIPT', label: 'ফি রসিদ (Money Receipt)' },
  { value: 'DUE_LIST', label: '১২ মাসের বকেয়া তালিকা (Due List)' },
  { value: 'TEACHER_ATTENDANCE_REPORT', label: 'শিক্ষক মাসিক হাজিরা রিপোর্ট' },
  { value: 'TESTIMONIAL', label: 'প্রশংসাপত্র (Testimonial)' },
  { value: 'TRANSFER_CERTIFICATE', label: 'ছাড়পত্র (Transfer Certificate)' },
  { value: 'BONAFIDE_CERTIFICATE', label: 'প্রত্যয়নপত্র (Bonafide / Studentship)' },
  { value: 'STUDENT_ID_CARD', label: 'শিক্ষার্থী আইডি কার্ড (ID Card)' },
]

const ASSET_SLOTS = [
  { kind: 'LOGO', key: 'logo', hasField: 'hasLogo', label: 'লোগো (Logo)' },
  { kind: 'WATERMARK', key: 'watermark', hasField: 'hasWatermark', label: 'ওয়াটারমার্ক / জলছাপ' },
  { kind: 'SIGNATURE', key: 'signature', hasField: 'hasSignature', label: 'অধ্যক্ষের স্বাক্ষর' },
  { kind: 'SEAL', key: 'seal', hasField: 'hasSeal', label: 'প্রতিষ্ঠানের সিল' },
]

const COLOR_PRESETS = [
  { hex: '#212121', label: 'মনোক্রোম' },
  { hex: '#0E3B2E', label: 'বটল গ্রিন' },
  { hex: '#1E3A8A', label: 'নেভি ব্লু' },
  { hex: '#B45309', label: 'গোল্ড' },
  { hex: '#374151', label: 'স্লেট' },
]

const APP_THEME_PRESETS = [
  { hex: '', label: 'ডিফল্ট', note: 'সবুজ' },
  { hex: '#0C7075', label: 'টিল', note: '#0C7075' },
  { hex: '#1E3A8A', label: 'নেভি ব্লু', note: '#1E3A8A' },
  { hex: '#0E3B2E', label: 'বটল গ্রিন', note: '#0E3B2E' },
  { hex: '#B45309', label: 'গোল্ড', note: '#B45309' },
  { hex: '#7C2D12', label: 'মেরুন', note: '#7C2D12' },
]

const SAMPLE_GRADE_SCALE = [
  { fromPercent: 80, toPercent: 100, toInclusive: true, grade: 'A+', gradePoint: 5 },
  { fromPercent: 70, toPercent: 79, toInclusive: true, grade: 'A', gradePoint: 4 },
  { fromPercent: 60, toPercent: 69, toInclusive: true, grade: 'A-', gradePoint: 3.5 },
  { fromPercent: 50, toPercent: 59, toInclusive: true, grade: 'B', gradePoint: 3 },
  { fromPercent: 40, toPercent: 49, toInclusive: true, grade: 'C', gradePoint: 2 },
  { fromPercent: 33, toPercent: 39, toInclusive: true, grade: 'D', gradePoint: 1 },
  { fromPercent: 0, toPercent: 32, toInclusive: true, grade: 'F', gradePoint: 0 },
]

const SAMPLE_EXAM = {
  id: 1,
  name: 'Annual Exam - 2025',
  type: 'FINAL',
  className: 'Class 7',
  sessionName: '2025',
  publishedAt: new Date().toISOString(),
}

const SAMPLE_MARKSHEET_ROW = {
  studentId: 0,
  studentCode: '2025-00001',
  studentName: 'MD. SAMIR HOSSEN',
  hasPhoto: false,
  fatherName: 'MD. HANNAN MIA',
  motherName: 'KHOHINOR BEGUM',
  sectionName: 'Boys (A)',
  medium: 'Bangla',
  shift: 'Day',
  groupName: 'General',
  rollNumber: 1,
  totalMarks: 266,
  totalFullMarks: 300,
  averageMarks: 88.67,
  gpa: 4.83,
  grade: 'A+',
  passed: true,
  failedSubjects: 0,
  positionInClass: 2,
  positionInSection: 1,
  workingDays: 180,
  presentDays: 172,
  absentDays: 8,
  subjects: [
    { examSubjectId: 1, subjectName: 'Bangla', fullMarks: 100, marks: 86, grade: 'A+', gradePoint: 5, passed: true },
    { examSubjectId: 2, subjectName: 'English', fullMarks: 100, marks: 82, grade: 'A+', gradePoint: 5, passed: true },
    { examSubjectId: 3, subjectName: 'Mathematics', fullMarks: 100, marks: 98, grade: 'A+', gradePoint: 5, passed: true },
  ],
}

const SAMPLE_HIGHEST = { 1: 92, 2: 88, 3: 98 }

const SAMPLE_ADMIT_STUDENT = {
  studentId: 0,
  studentCode: '2025-00001',
  fullName: 'MD. TANVIR KHAN',
  hasPhoto: false,
  fatherName: 'MD. DULAL MIA',
  className: 'Class 6',
  sectionName: 'Padma',
  medium: 'Bangla',
  shift: 'Day',
  groupName: '—',
  rollNumber: 1,
}

const SAMPLE_SUBJECTS = [
  { id: 1, subjectName: 'Bangla 1st', subjectCode: 'BAN1' },
  { id: 2, subjectName: 'English 1st', subjectCode: 'ENG1' },
  { id: 3, subjectName: 'Mathematics', subjectCode: 'MAT' },
  { id: 4, subjectName: 'Science', subjectCode: 'SCI' },
]

const SAMPLE_COMBINED_EXAMS = [
  { id: 1, name: 'Half Yearly' },
  { id: 2, name: 'Final' },
]

const SAMPLE_COMBINED_STUDENT = {
  studentId: 0,
  studentCode: '2025-00315',
  studentName: 'MD. AROSH SHEIKH',
  hasPhoto: false,
  sectionName: 'B',
  shift: 'Day',
  groupName: 'Business Studies',
  rollNumber: 315,
  workingDays: 180,
  presentDays: 170,
  absentDays: 10,
  subjects: [
    {
      subjectId: 1,
      subjectName: 'Accounting',
      fullMarks: 100,
      optional: false,
      perExam: [
        { examId: 1, mcq: 47, cq: 14, ca: 8, prc: 0, totalMarks: 69, counted: true },
        { examId: 2, mcq: 38, cq: 16, ca: 13, prc: 0, totalMarks: 67, counted: true },
      ],
      combinedMcq: 85,
      combinedCq: 30,
      combinedCa: 21,
      combinedPrc: 0,
      combinedTotalMarks: 68,
      grade: 'A-',
      gradePoint: 3.5,
    },
  ],
  examSummaries: [
    { examId: 1, examName: 'Half Yearly', totalMarks: 261, grade: 'A', gpa: 4.17, passed: true, position: 2, failedSubjects: 0 },
    { examId: 2, examName: 'Final', totalMarks: 131, grade: 'A-', gpa: 3.5, passed: true, position: 7, failedSubjects: 0 },
  ],
  grandTotalMarks: 196,
  grandGrade: 'A-',
  grandGpa: 3.84,
  grandPassed: true,
  grandPositionInClass: 4,
  grandFailedSubjects: 0,
}

function emptyInstForm(inst) {
  return {
    code: inst?.code ?? '',
    name: inst?.name ?? '',
    nameEn: inst?.nameEn ?? '',
    address: inst?.address ?? '',
    addressEn: inst?.addressEn ?? '',
    phone: inst?.phone ?? '',
    email: inst?.email ?? '',
    website: inst?.website ?? '',
    eiin: inst?.eiin ?? '',
    estdYear: inst?.estdYear ?? '',
    institutionType: inst?.institutionType ?? 'SCHOOL',
    defaultMedium: inst?.defaultMedium ?? 'বাংলা',
    defaultShift: inst?.defaultShift ?? 'দিবা',
    headTitleBn: inst?.headTitleBn ?? 'প্রধান শিক্ষক / অধ্যক্ষ',
    headTitleEn: inst?.headTitleEn ?? 'Principal / Headmaster',
    themeColor: inst?.themeColor ?? '',
    defaultInstitution: inst?.defaultInstitution ?? false,
    active: inst?.active ?? true,
  }
}

function InstitutionFormModal({ initial, onSaved, onClose }) {
  const [form, setForm] = useState(() => emptyInstForm(initial))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  function set(key, value) {
    setForm((prev) => ({ ...prev, [key]: value }))
  }

  async function submit(e) {
    e.preventDefault()
    setSaving(true)
    setError('')
    try {
      if (initial?.id) {
        await api(`/api/institutions/${initial.id}`, { method: 'PUT', body: form })
      } else {
        await api('/api/institutions', { method: 'POST', body: form })
      }
      onSaved()
    } catch (err) {
      setError(err.message)
      setSaving(false)
    }
  }

  return (
    <Modal title={initial?.id ? 'প্রতিষ্ঠান / ব্রাঞ্চ সম্পাদনা' : 'নতুন স্কুল / ব্রাঞ্চ যোগ'} onClose={onClose}>
      <form onSubmit={submit} className="space-y-3 max-h-[75vh] overflow-y-auto pr-1">
        {error && <Alert>{error}</Alert>}

        <div className="grid gap-3 sm:grid-cols-2">
          <TextField
            label="ব্রাঞ্চ কোড"
            hint="যেমন: MAIN, GIRLS, MADRASAH"
            value={form.code}
            onChange={(e) => set('code', e.target.value)}
            required
          />
          <SelectField
            label="প্রতিষ্ঠানের ধরন"
            value={form.institutionType}
            onChange={(e) => set('institutionType', e.target.value)}
            options={[
              { value: 'SCHOOL', label: 'স্কুল (School)' },
              { value: 'MADRASAH', label: 'মাদ্রাসা (Madrasah)' },
              { value: 'COLLEGE', label: 'স্কুল ও কলেজ' },
            ]}
          />
          <TextField
            label="প্রতিষ্ঠানের নাম (বাংলা)"
            value={form.name}
            onChange={(e) => set('name', e.target.value)}
            required
          />
          <TextField
            label="Institution Name (English)"
            value={form.nameEn}
            onChange={(e) => set('nameEn', e.target.value)}
          />
          <TextField
            label="ঠিকানা (বাংলা)"
            value={form.address}
            onChange={(e) => set('address', e.target.value)}
          />
          <TextField
            label="Address (English)"
            value={form.addressEn}
            onChange={(e) => set('addressEn', e.target.value)}
          />
          <TextField label="ফোন" value={form.phone} onChange={(e) => set('phone', e.target.value)} />
          <TextField label="ইমেইল" type="email" value={form.email} onChange={(e) => set('email', e.target.value)} />
          <TextField label="EIIN নম্বর" value={form.eiin} onChange={(e) => set('eiin', e.target.value)} />
          <TextField label="স্থাপিত সাল (Estd.)" value={form.estdYear} onChange={(e) => set('estdYear', e.target.value)} />
          <TextField label="ডিফল্ট মাধ্যম (Medium)" value={form.defaultMedium} onChange={(e) => set('defaultMedium', e.target.value)} />
          <TextField label="ডিফল্ট শিফট (Shift)" value={form.defaultShift} onChange={(e) => set('defaultShift', e.target.value)} />
          <TextField label="প্রতিষ্ঠান প্রধান (বাংলা পদবী)" value={form.headTitleBn} onChange={(e) => set('headTitleBn', e.target.value)} />
          <TextField label="Head Title (English)" value={form.headTitleEn} onChange={(e) => set('headTitleEn', e.target.value)} />
          <SelectField
            label="অ্যাপের থিম রঙ (Theme colour)"
            hint="সেভ করার পর পাতা রিফ্রেশ করলে পুরো অ্যাপে এই রঙ দেখাবে"
            value={form.themeColor}
            onChange={(e) => set('themeColor', e.target.value)}
            options={APP_THEME_PRESETS.map((c) => ({
              value: c.hex,
              label: c.hex ? `${c.label} — ${c.hex}` : `${c.label} (${c.note})`,
            }))}
          />
        </div>

        <label className="flex items-center gap-2 text-sm text-primary pt-1">
          <input
            type="checkbox"
            checked={form.defaultInstitution}
            onChange={(e) => set('defaultInstitution', e.target.checked)}
            className="h-4 w-4 rounded border-hairline accent-[var(--accent-solid)]"
          />
          এটিকে প্রধান (ডিফল্ট) স্কুল / ব্রাঞ্চ হিসেবে সেট করুন
        </label>

        <div className="flex justify-end gap-2 pt-3 border-t border-hairline">
          <Button variant="secondary" onClick={onClose}>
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

function InstitutionBranchCard({ inst, onEdit, onChanged }) {
  const [assetVersion, setAssetVersion] = useState(0)
  const [busyKind, setBusyKind] = useState('')
  const [error, setError] = useState('')
  const assets = useInstitutionAssets(inst, assetVersion)

  async function uploadAsset(kind, file) {
    if (!file) return
    setBusyKind(kind)
    setError('')
    try {
      const formData = new FormData()
      formData.append('file', file)
      await api(`/api/institutions/${inst.id}/assets/${kind}`, { method: 'POST', body: formData, form: true })
      setAssetVersion((v) => v + 1)
      onChanged()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusyKind('')
    }
  }

  async function removeAsset(kind) {
    setBusyKind(kind)
    setError('')
    try {
      await api(`/api/institutions/${inst.id}/assets/${kind}`, { method: 'DELETE' })
      setAssetVersion((v) => v + 1)
      onChanged()
    } catch (err) {
      setError(err.message)
    } finally {
      setBusyKind('')
    }
  }

  async function makeDefault() {
    setError('')
    try {
      await api(`/api/institutions/${inst.id}/set-default`, { method: 'POST' })
      onChanged()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <Card className="p-5 space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="text-lg font-bold text-primary font-display">{inst.name}</h3>
            <Badge tone="gray">{inst.code}</Badge>
            {inst.defaultInstitution && <Badge tone="green">ডিফল্ট ব্রাঞ্চ</Badge>}
          </div>
          {inst.nameEn && <p className="text-sm text-muted">{inst.nameEn}</p>}
          <p className="mt-1 text-xs text-muted">
            {inst.address || 'ঠিকানা যুক্ত হয়নি'}
            {inst.phone ? ` · ফোন: ${inst.phone}` : ''}
            {inst.eiin ? ` · EIIN: ${inst.eiin}` : ''}
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          {!inst.defaultInstitution && (
            <Button variant="secondary" size="sm" onClick={makeDefault}>
              ডিফল্ট করুন
            </Button>
          )}
          <Button variant="secondary" size="sm" onClick={() => onEdit(inst)}>
            তথ্য সম্পাদনা
          </Button>
        </div>
      </div>

      {error && <Alert>{error}</Alert>}

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {ASSET_SLOTS.map((slot) => {
          const previewUrl = assets[slot.key]
          const hasSaved = Boolean(inst[slot.hasField])
          return (
            <div key={slot.kind} className="rounded-xl border border-hairline bg-subtle p-3 space-y-2">
              <div className="flex items-center justify-between text-xs font-semibold text-primary">
                <span>{slot.label}</span>
                {hasSaved && (
                  <button
                    type="button"
                    disabled={busyKind === slot.kind}
                    onClick={() => removeAsset(slot.kind)}
                    className="text-muted hover:text-primary underline"
                  >
                    মুছুন
                  </button>
                )}
              </div>

              <div className="flex h-20 items-center justify-center rounded-lg border border-dashed border-hairline bg-surface p-2">
                {previewUrl ? (
                  <img src={previewUrl} alt={slot.label} className="max-h-full max-w-full object-contain" />
                ) : (
                  <span className="text-[11px] text-muted">ছবি নেই</span>
                )}
              </div>

              <label className="block">
                <span className="sr-only">{slot.label} আপলোড</span>
                <input
                  type="file"
                  accept="image/png,image/jpeg"
                  disabled={busyKind === slot.kind}
                  onChange={(e) => {
                    const file = e.target.files?.[0]
                    if (file) uploadAsset(slot.kind, file)
                    e.target.value = ''
                  }}
                  className="block w-full text-[11px] text-muted file:mr-2 file:rounded-lg file:border file:border-hairline file:bg-surface file:px-2.5 file:py-1 file:text-[11px] file:font-medium file:text-primary hover:file:bg-strong"
                />
              </label>
            </div>
          )
        })}
      </div>
    </Card>
  )
}

function TemplateStudioTab({ institutions }) {
  const [instId, setInstId] = useState('')
  const [docType, setDocType] = useState('MARKSHEET')
  const [selectedTplId, setSelectedTplId] = useState('')
  const [draft, setDraft] = useState({ key: '', tplName: null, cfg: null })
  const [saving, setSaving] = useState(false)
  const [statusMsg, setStatusMsg] = useState('')
  const [error, setError] = useState('')

  const activeInst = institutions.find((i) => String(i.id) === instId) || institutions[0]
  const activeInstId = activeInst?.id ? String(activeInst.id) : ''

  const templates = useQuery(
    activeInstId ? `/api/document-templates?institutionId=${activeInstId}&docType=${docType}` : null,
  )
  const assets = useInstitutionAssets(activeInst)

  const list = templates.data ?? []
  const currentTpl = list.find((t) => String(t.id) === selectedTplId) || list[0] || null
  const draftKey = currentTpl ? `${currentTpl.id}:${currentTpl.configJson?.length ?? 0}` : ''

  const parsedCurrentCfg = useMemo(() => {
    if (!currentTpl?.configJson) return {}
    try {
      return JSON.parse(currentTpl.configJson)
    } catch {
      return {}
    }
  }, [currentTpl])

  const tplName = draft.key === draftKey && draft.tplName !== null ? draft.tplName : currentTpl?.name || ''
  const cfg = draft.key === draftKey && draft.cfg !== null ? draft.cfg : parsedCurrentCfg
  const isDefault = Boolean(currentTpl?.defaultTemplate)

  function setTplName(val) {
    setDraft((prev) => ({
      key: draftKey,
      tplName: val,
      cfg: prev.key === draftKey ? prev.cfg : null,
    }))
  }

  function setCfgVal(key, val) {
    setDraft((prev) => {
      const baseCfg = prev.key === draftKey && prev.cfg !== null ? prev.cfg : parsedCurrentCfg
      return {
        key: draftKey,
        tplName: prev.key === draftKey ? prev.tplName : null,
        cfg: { ...baseCfg, [key]: val },
      }
    })
  }

  async function saveExisting(asNew = false) {
    if (!activeInstId) return
    setSaving(true)
    setError('')
    setStatusMsg('')
    try {
      const payload = {
        institutionId: Number(activeInstId),
        docType,
        name: asNew ? `${tplName || 'নতুন টেমপ্লেট'} (কপি)` : tplName || 'কাস্টম টেমপ্লেট',
        presetKey: 'CUSTOM',
        defaultTemplate: asNew ? false : isDefault,
        active: true,
        configJson: JSON.stringify(cfg),
      }
      let saved
      if (!asNew && currentTpl?.id) {
        saved = await api(`/api/document-templates/${currentTpl.id}`, { method: 'PUT', body: payload })
      } else {
        saved = await api('/api/document-templates', { method: 'POST', body: payload })
      }
      setSelectedTplId(String(saved.id))
      setDraft({ key: '', tplName: null, cfg: null })
      setStatusMsg('টেমপ্লেট সফলভাবে সংরক্ষিত হয়েছে।')
      templates.reload()
    } catch (err) {
      setError(err.message)
    } finally {
      setSaving(false)
    }
  }

  async function makeDefault() {
    if (!currentTpl?.id) return
    setError('')
    try {
      await api(`/api/document-templates/${currentTpl.id}/set-default`, { method: 'POST' })
      setStatusMsg('এই টেমপ্লেটটি ডিফল্ট হিসেবে সেট করা হয়েছে।')
      templates.reload()
    } catch (err) {
      setError(err.message)
    }
  }

  async function deleteTemplate() {
    if (!currentTpl?.id) return
    if (!window.confirm('আপনি কি এই টেমপ্লেটটি মুছে ফেলতে চান?')) return
    setError('')
    try {
      await api(`/api/document-templates/${currentTpl.id}`, { method: 'DELETE' })
      setSelectedTplId('')
      setStatusMsg('টেমপ্লেট মুছে ফেলা হয়েছে।')
      templates.reload()
    } catch (err) {
      setError(err.message)
    }
  }

  const previewTemplateObj = { configJson: JSON.stringify(cfg) }

  return (
    <div className="space-y-4">
      <Card className="p-4">
        <div className="grid gap-3 sm:grid-cols-3">
          <SelectField
            label="স্কুল / ব্রাঞ্চ"
            value={activeInstId}
            onChange={(e) => {
              setInstId(e.target.value)
              setSelectedTplId('')
            }}
            options={institutions.map((i) => ({ value: String(i.id), label: `${i.name} (${i.code})` }))}
          />
          <SelectField
            label="ডকুমেন্টের ধরন"
            value={docType}
            onChange={(e) => {
              setDocType(e.target.value)
              setSelectedTplId('')
            }}
            options={DOC_TYPES}
          />
          <SelectField
            label="সেভ করা টেমপ্লেট"
            value={currentTpl ? String(currentTpl.id) : ''}
            onChange={(e) => setSelectedTplId(e.target.value)}
            options={
              list.length > 0
                ? list.map((t) => ({
                    value: String(t.id),
                    label: `${t.name}${t.defaultTemplate ? ' (ডিফল্ট)' : ''}`,
                  }))
                : [{ value: '', label: 'কোনো টেমপ্লেট নেই' }]
            }
          />
        </div>
      </Card>

      {error && <Alert>{error}</Alert>}
      {statusMsg && <Alert type="success">{statusMsg}</Alert>}

      <div className="grid gap-5 lg:grid-cols-12">
        {/* বাম পাশ: কাস্টমাইজেশন কন্ট্রোল */}
        <Card className="lg:col-span-5 p-4 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-hairline pb-3">
            <h3 className="font-semibold text-primary">টেমপ্লেট কাস্টমাইজেশন</h3>
            <div className="flex flex-wrap gap-1.5">
              {currentTpl && !currentTpl.defaultTemplate && (
                <>
                  <Button variant="secondary" size="sm" onClick={makeDefault}>
                    ডিফল্ট করুন
                  </Button>
                  <Button variant="ghost" size="sm" onClick={deleteTemplate}>
                    মুছুন
                  </Button>
                </>
              )}
              <Button variant="secondary" size="sm" onClick={() => saveExisting(true)} disabled={saving}>
                নতুন কপি বানান
              </Button>
            </div>
          </div>

          <TextField
            label="টেমপ্লেটের নাম"
            value={tplName}
            onChange={(e) => setTplName(e.target.value)}
          />

          <div className="grid gap-3 sm:grid-cols-2">
            <SelectField
              label="ভাষা (Language)"
              value={cfg.language || 'BILINGUAL'}
              onChange={(e) => setCfgVal('language', e.target.value)}
              options={[
                { value: 'BILINGUAL', label: 'বাংলা + English' },
                { value: 'BN', label: 'শুধু বাংলা' },
                { value: 'EN', label: 'English Only' },
              ]}
            />
            <SelectField
              label="বর্ডার স্টাইল (Frame)"
              value={cfg.borderStyle || 'classic'}
              onChange={(e) => setCfgVal('borderStyle', e.target.value)}
              options={[
                { value: 'classic', label: 'ক্ল্যাসিক বর্ডার' },
                { value: 'ornate', label: 'ডাবল ফ্রেম (Ornate)' },
                { value: 'double', label: 'ডাবল লাইন' },
                { value: 'clean', label: 'সিম্পল / মিনিমাল' },
              ]}
            />
          </div>

          <div>
            <label className="block text-[13px] font-semibold text-primary mb-1.5">
              প্রিন্ট ব্যানার ও বর্ডার রঙ
            </label>
            <div className="flex flex-wrap items-center gap-2">
              {COLOR_PRESETS.map((c) => (
                <button
                  key={c.hex}
                  type="button"
                  onClick={() => setCfgVal('accentColor', c.hex)}
                  className={`flex items-center gap-1.5 rounded-lg border px-2.5 py-1 text-xs transition ${
                    cfg.accentColor === c.hex ? 'border-line bg-strong font-semibold' : 'border-hairline bg-subtle'
                  }`}
                >
                  <span className="h-3 w-3 rounded-full border border-hairline" style={{ backgroundColor: c.hex }} />
                  {c.label}
                </button>
              ))}
              <input
                type="color"
                value={cfg.accentColor || '#212121'}
                onChange={(e) => setCfgVal('accentColor', e.target.value)}
                className="h-8 w-10 cursor-pointer rounded border border-hairline bg-transparent"
                title="ইচ্ছামতো রঙ বাছুন"
              />
            </div>
          </div>

          <TextField
            label="শিরোনাম / ব্যানার টেক্সট"
            value={cfg.titleText || ''}
            onChange={(e) => setCfgVal('titleText', e.target.value)}
          />

          <div className="space-y-2 rounded-xl border border-hairline bg-subtle p-3">
            <p className="text-xs font-semibold text-primary">কোন কোন তথ্য দেখাবে:</p>
            <div className="grid grid-cols-2 gap-2 text-xs text-primary">
              {[
                ['showLogo', 'স্কুল লোগো'],
                ['showWatermark', 'ওয়াটারমার্ক জলছাপ'],
                ['showStudentPhoto', 'শিক্ষার্থীর ছবি'],
                ['showFatherMother', 'পিতা ও মাতার নাম'],
                ['showDigitalSignature', 'অধ্যক্ষের ডিজিটাল স্বাক্ষর'],
                ...(docType === 'MARKSHEET' || docType === 'COMBINED_MARKSHEET'
                  ? [
                      ['showGradeScaleTop', 'উপরে গ্রেড স্কেল'],
                      ...(docType === 'MARKSHEET' ? [['showHighestMarks', 'সর্বোচ্চ নম্বর কলাম']] : []),
                      ['showAttendance', 'উপস্থিতি সামারি'],
                      ['showComments', 'মন্তব্য বক্স'],
                    ]
                  : []),
                ...(docType === 'ADMIT_CARD'
                  ? [
                      ['showSubjects', 'বিষয় তালিকা'],
                      ['showInstructions', 'পরীক্ষার নির্দেশাবলী'],
                    ]
                  : []),
                ...(docType === 'DUE_LIST' || docType === 'STUDENT_ID_CARD'
                  ? [['showPhone', 'অভিভাবকের মোবাইল নম্বর']]
                  : []),
                ...(docType === 'TESTIMONIAL' ||
                docType === 'TRANSFER_CERTIFICATE' ||
                docType === 'BONAFIDE_CERTIFICATE' ||
                docType === 'STUDENT_ID_CARD' ||
                docType === 'MARKSHEET'
                  ? [['showQr', 'QR ভেরিফিকেশন কোড']]
                  : []),
              ].map(([key, label]) => (
                <label key={key} className="flex items-center gap-2 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={Boolean(cfg[key])}
                    onChange={(e) => setCfgVal(key, e.target.checked)}
                    className="h-4 w-4 rounded border-hairline accent-[var(--accent-solid)]"
                  />
                  <span>{label}</span>
                </label>
              ))}
            </div>
          </div>

          {(docType === 'MARKSHEET' ||
            docType === 'COMBINED_MARKSHEET' ||
            docType === 'RESULT_SHEET' ||
            docType === 'RESULT_SUMMARY' ||
            docType === 'FEE_RECEIPT' ||
            docType === 'TEACHER_ATTENDANCE_REPORT' ||
            docType === 'ADMIT_CARD') && (
            <div className="grid gap-2 sm:grid-cols-2">
              <TextField
                label="বাম স্বাক্ষর লেবেল"
                value={cfg.leftSignatureLabel || ''}
                onChange={(e) => setCfgVal('leftSignatureLabel', e.target.value)}
              />
              {docType !== 'ADMIT_CARD' &&
                docType !== 'RESULT_SUMMARY' &&
                docType !== 'FEE_RECEIPT' &&
                docType !== 'TEACHER_ATTENDANCE_REPORT' && (
                <TextField
                  label="মাঝের স্বাক্ষর লেবেল"
                  value={cfg.centerSignatureLabel || ''}
                  onChange={(e) => setCfgVal('centerSignatureLabel', e.target.value)}
                />
              )}
              <TextField
                label="ডান স্বাক্ষর লেবেল"
                value={cfg.rightSignatureLabel || ''}
                onChange={(e) => setCfgVal('rightSignatureLabel', e.target.value)}
              />
            </div>
          )}

          {docType === 'ADMIT_CARD' && (
            <div>
              <label className="block text-[13px] font-semibold text-primary mb-1.5">
                পরীক্ষার্থীদের নির্দেশাবলী (প্রতি লাইনে একটি)
              </label>
              <textarea
                rows={3}
                value={cfg.instructionsText || ''}
                onChange={(e) => setCfgVal('instructionsText', e.target.value)}
                className="block w-full rounded-xl border border-hairline bg-subtle p-3 text-xs text-primary outline-none focus-ring"
              />
            </div>
          )}

          {(docType === 'TESTIMONIAL' ||
            docType === 'TRANSFER_CERTIFICATE' ||
            docType === 'BONAFIDE_CERTIFICATE') && (
            <div>
              <label className="block text-[13px] font-semibold text-primary mb-1.5">
                সার্টিফিকেটের মূল বক্তব্য (Placeholder ট্যাগসহ)
              </label>
              <textarea
                rows={6}
                value={cfg.bodyTemplate || ''}
                onChange={(e) => setCfgVal('bodyTemplate', e.target.value)}
                className="block w-full rounded-xl border border-hairline bg-subtle p-3 text-xs text-primary outline-none focus-ring"
              />
              <p className="mt-1 text-[11px] text-muted">
                ব্যবহারযোগ্য ট্যাগ: {'{{student_name}}'}, {'{{father_name}}'}, {'{{mother_name}}'}, {'{{student_code}}'},{' '}
                {'{{class_name}}'}, {'{{roll_number}}'}, {'{{gpa}}'}, {'{{grade}}'}, {'{{dob}}'}, {'{{dues_statement}}'}
              </p>
            </div>
          )}

          <div className="pt-2">
            <Button onClick={() => saveExisting(false)} disabled={saving} className="w-full">
              {saving ? 'সংরক্ষণ হচ্ছে...' : 'পরিবর্তন সংরক্ষণ করুন'}
            </Button>
          </div>
        </Card>

        {/* ডান পাশ: লাইভ প্রিভিউ */}
        <div className="lg:col-span-7 space-y-2">
          <div className="flex items-center justify-between">
            <h3 className="text-sm font-semibold text-primary">লাইভ প্রিন্ট প্রিভিউ (Live Preview)</h3>
            <span className="text-xs text-muted">{activeInst?.name}</span>
          </div>
          <div className="overflow-auto rounded-2xl border border-hairline bg-[var(--canvas)] p-4 max-h-[820px]">
            {docType === 'MARKSHEET' && (
              <div className="origin-top-left scale-[0.82] w-[190mm]">
                <Marksheet
                  institution={activeInst}
                  exam={SAMPLE_EXAM}
                  row={SAMPLE_MARKSHEET_ROW}
                  gradeScale={SAMPLE_GRADE_SCALE}
                  highestMarksBySubject={SAMPLE_HIGHEST}
                  template={previewTemplateObj}
                  assets={assets}
                />
              </div>
            )}
            {docType === 'ADMIT_CARD' && (
              <AdmitCard
                institution={activeInst}
                exam={SAMPLE_EXAM}
                student={SAMPLE_ADMIT_STUDENT}
                subjects={SAMPLE_SUBJECTS}
                template={previewTemplateObj}
                assets={assets}
              />
            )}
            {docType === 'SEAT_PLAN' && (
              <div className="grid grid-cols-2 gap-3">
                <SeatPlanCard
                  institution={activeInst}
                  exam={SAMPLE_EXAM}
                  student={SAMPLE_ADMIT_STUDENT}
                  roomNumber="১০১"
                  template={previewTemplateObj}
                  assets={assets}
                />
                <SeatPlanCard
                  institution={activeInst}
                  exam={SAMPLE_EXAM}
                  student={{ ...SAMPLE_ADMIT_STUDENT, rollNumber: 2, fullName: 'MD. ARIF HOSSEN' }}
                  roomNumber="১০১"
                  template={previewTemplateObj}
                  assets={assets}
                />
              </div>
            )}
            {(docType === 'TESTIMONIAL' ||
            docType === 'TRANSFER_CERTIFICATE' ||
            docType === 'BONAFIDE_CERTIFICATE') && (
              <div
                style={{
                  border:
                    cfg.borderStyle === 'ornate'
                      ? `3px double ${cfg.accentColor || '#1E3A8A'}`
                      : `1.5px solid ${cfg.accentColor || '#212121'}`,
                }}
                className="relative bg-white p-8 text-gray-900 shadow-xs"
              >
                {cfg.showWatermark && (assets.watermark || assets.logo) && (
                  <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-[0.07]">
                    <img src={assets.watermark || assets.logo} alt="" className="max-h-56 object-contain" />
                  </div>
                )}
                <div className="relative z-10 text-center">
                  <h2 className="text-xl font-bold">{activeInst?.nameEn || activeInst?.name}</h2>
                  <p className="text-xs text-gray-600">{activeInst?.addressEn || activeInst?.address}</p>
                  {cfg.showLogo && assets.logo && (
                    <img src={assets.logo} alt="" className="mx-auto my-2 h-14 w-14 object-contain" />
                  )}
                  <span
                    style={{ backgroundColor: cfg.accentColor || '#1E3A8A' }}
                    className="mt-1 inline-block rounded px-5 py-1 text-xs font-bold text-white"
                  >
                    {cfg.titleText || docType}
                  </span>
                </div>
                <div className="relative z-10 mt-6 whitespace-pre-line text-sm leading-relaxed text-gray-800">
                  {cfg.bodyTemplate || ''}
                </div>
              </div>
            )}
            {(docType === 'RESULT_SHEET' ||
              docType === 'RESULT_SUMMARY' ||
              docType === 'FEE_RECEIPT' ||
              docType === 'DUE_LIST' ||
              docType === 'TEACHER_ATTENDANCE_REPORT') && (
              <div className="bg-white p-6 text-gray-900 border border-gray-300 text-xs">
                <div className="text-center border-b border-gray-400 pb-2 mb-3">
                  {cfg.showLogo && assets.logo && (
                    <img src={assets.logo} alt="" className="mx-auto mb-1 h-10 w-10 object-contain" />
                  )}
                  <h2 className="text-base font-bold">{activeInst?.name}</h2>
                  <span
                    style={{ backgroundColor: cfg.accentColor || '#212121' }}
                    className="mt-1 inline-block rounded px-3 py-0.5 text-[11px] font-bold text-white"
                  >
                    {cfg.titleText || docType}
                  </span>
                </div>
                <p className="text-center text-gray-500 py-6">
                  {docType === 'RESULT_SUMMARY'
                    ? 'শ্রেণিভিত্তিক Boys/Girls গ্রেড সামারি প্রিভিউ — প্রিন্ট পাতায় সব ক্লাসের পরিসংখ্যান দেখাবে।'
                    : docType === 'FEE_RECEIPT'
                      ? 'অফিশিয়াল ফি রসিদ প্রিভিউ — শিক্ষার্থীর ছবি, পেমেন্ট হিস্ট্রি ও ফি খাতসহ প্রিন্ট হবে।'
                      : docType === 'DUE_LIST'
                        ? '১২ মাসের বকেয়া ম্যাট্রিক্স (Jan–Dec) প্রিভিউ।'
                        : docType === 'TEACHER_ATTENDANCE_REPORT'
                          ? 'শিক্ষকদের মাসিক উপস্থিতি, Early Out ও Payable Days রিপোর্ট প্রিভিউ।'
                          : 'ট্যাবুলেশন শিট প্রিভিউ — প্রিন্ট করার সময় শ্রেণির সব শিক্ষার্থী ও বিষয় কলাম আকারে দেখাবে।'}
                </p>
              </div>
            )}
            {docType === 'COMBINED_MARKSHEET' && (
              <div className="origin-top-left scale-[0.66] w-[275mm]">
                <CombinedMarksheet
                  institution={activeInst}
                  sessionName="2025"
                  className="Nine"
                  exams={SAMPLE_COMBINED_EXAMS}
                  gradeScale={SAMPLE_GRADE_SCALE}
                  student={SAMPLE_COMBINED_STUDENT}
                  template={previewTemplateObj}
                  assets={assets}
                />
              </div>
            )}
            {docType === 'STUDENT_ID_CARD' && (
              <div className="max-w-sm mx-auto">
                <StudentIdCardPrint
                  institution={activeInst}
                  sessionName="2025"
                  student={{
                    ...SAMPLE_ADMIT_STUDENT,
                    phone: '01711-000000',
                    qrSize: 0,
                    qrPathData: '',
                  }}
                  template={previewTemplateObj}
                  assets={assets}
                />
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}

export default function InstitutionSettingsPage() {
  const [tab, setTab] = useState('branches')
  const [modalInst, setModalInst] = useState(null)
  const institutions = useQuery('/api/institutions')

  return (
    <>
      <PageHeader
        title="প্রতিষ্ঠান ও টেমপ্লেট সেটিংস"
        subtitle="একাধিক স্কুল/ব্রাঞ্চের প্রোফাইল, লোগো-স্বাক্ষর ও নিজস্ব ডকুমেন্ট টেমপ্লেট কাস্টমাইজ করুন"
        action={
          tab === 'branches' && (
            <Button onClick={() => setModalInst({})}>+ নতুন স্কুল / ব্রাঞ্চ</Button>
          )
        }
      />

      <div className="mb-5 flex flex-wrap gap-2 border-b border-hairline pb-3">
        <Button
          variant={tab === 'branches' ? 'primary' : 'secondary'}
          size="sm"
          onClick={() => setTab('branches')}
        >
          স্কুল / ব্রাঞ্চসমূহ ({institutions.data?.length ?? 0})
        </Button>
        <Button
          variant={tab === 'templates' ? 'primary' : 'secondary'}
          size="sm"
          onClick={() => setTab('templates')}
        >
          ডকুমেন্ট টেমপ্লেট স্টুডিও
        </Button>
      </div>

      <LoadState loading={institutions.loading} error={institutions.error}>
        {tab === 'branches' && (
          <div className="space-y-4">
            {(institutions.data ?? []).length === 0 ? (
              <Card>
                <EmptyState>এখনো কোনো স্কুল প্রোফাইল তৈরি হয়নি।</EmptyState>
              </Card>
            ) : (
              institutions.data.map((inst) => (
                <InstitutionBranchCard
                  key={inst.id}
                  inst={inst}
                  onEdit={(item) => setModalInst(item)}
                  onChanged={institutions.reload}
                />
              ))
            )}
          </div>
        )}

        {tab === 'templates' && (institutions.data ?? []).length > 0 && (
          <TemplateStudioTab institutions={institutions.data} />
        )}
      </LoadState>

      {modalInst && (
        <InstitutionFormModal
          initial={modalInst}
          onClose={() => setModalInst(null)}
          onSaved={() => {
            setModalInst(null)
            institutions.reload()
          }}
        />
      )}
    </>
  )
}
