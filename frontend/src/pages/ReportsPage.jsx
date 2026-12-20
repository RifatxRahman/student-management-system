import { useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { Button, Card, PageHeader, SelectField } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

export default function ReportsPage() {
  const { user } = useAuth()
  const role = user?.role || ''

  const canExamDocs = role === 'ADMIN' || role === 'TEACHER'

  const sessions = useQuery('/api/lookups/sessions')
  const classes = useQuery('/api/lookups/classes')
  const exams = useQuery(canExamDocs ? '/api/exams' : null)
  const institutions = useQuery('/api/institutions')

  const [sessionId, setSessionId] = useState('')
  const [classId, setClassId] = useState('')
  const [sectionId, setSectionId] = useState('')
  const [examId, setExamId] = useState('')
  const [institutionId, setInstitutionId] = useState('')
  const [year, setYear] = useState(String(new Date().getFullYear()))
  const [month, setMonth] = useState(String(new Date().getMonth() + 1))

  const sections = useQuery(classId ? `/api/lookups/classes/${classId}/sections` : null)

  const effSessionId = sessionId || (sessions.data?.[0]?.id ? String(sessions.data[0].id) : '')
  const effClassId = classId || (classes.data?.[0]?.id ? String(classes.data[0].id) : '')
  const effExamId = examId || (exams.data?.[0]?.id ? String(exams.data[0].id) : '')

  const canIdCards = role === 'ADMIN' || role === 'TEACHER' || role === 'STAFF'
  const canFeeDocs = role === 'ADMIN' || role === 'ACCOUNTANT' || role === 'STAFF'
  const canCerts = role === 'ADMIN' || role === 'STAFF'
  const isAdmin = role === 'ADMIN'

  function qs(obj) {
    const p = new URLSearchParams()
    Object.entries(obj).forEach(([k, v]) => {
      if (v) p.set(k, v)
    })
    const str = p.toString()
    return str ? `?${str}` : ''
  }

  const cards = [
    ...(canExamDocs
      ? [
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'মার্কশিট (Marks Sheet)',
            desc: 'শ্রেণি/সেকশনের সব শিক্ষার্থীর নম্বরপত্র প্রিন্ট',
            to: effExamId
              ? `/exams/${effExamId}/marksheets${qs({ sectionId, institutionId })}`
              : null,
          },
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'কম্বাইন্ড মার্কশিট (Grand Final)',
            desc: 'একাধিক পরীক্ষার নম্বর একসাথে যোগ করে গড় মার্কশিট',
            to:
              effSessionId && effClassId
                ? `/documents/combined-marksheet${qs({ sessionId: effSessionId, classId: effClassId, sectionId, institutionId })}`
                : null,
          },
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'রেজাল্ট / ট্যাবুলেশন শিট',
            desc: 'শ্রেণির সব শিক্ষার্থী ও বিষয়ের কলামভিত্তিক ফলাফল',
            to: effExamId
              ? `/exams/${effExamId}/result-sheet${qs({ sectionId, institutionId })}`
              : null,
          },
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'ফলাফল সামারি (Boys/Girls)',
            desc: 'শ্রেণি ও লিঙ্গভিত্তিক A+ থেকে F গ্রেড পরিসংখ্যান',
            to: effSessionId
              ? `/documents/result-summary${qs({ sessionId: effSessionId, institutionId })}`
              : null,
          },
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'প্রবেশপত্র (Admit Card)',
            desc: 'পরীক্ষার্থীদের ছবি ও বিষয় তালিকাসহ প্রবেশপত্র',
            to: effExamId
              ? `/exams/${effExamId}/admit-cards${qs({ sectionId, institutionId })}`
              : null,
          },
          {
            group: 'পরীক্ষা ও ফলাফল',
            title: 'আসন বিন্যাস (Seat Plan)',
            desc: 'রুম ও বেঞ্চ নম্বরসহ A4 গ্রিড সিট প্ল্যান',
            to: effExamId
              ? `/exams/${effExamId}/seat-plans${qs({ sectionId, institutionId })}`
              : null,
          },
        ]
      : []),
    ...(canIdCards
      ? [
          {
            group: 'শিক্ষার্থী ডকুমেন্ট',
            title: 'শিক্ষার্থী আইডি কার্ড (A4 / 8-10)',
            desc: 'ছবি ও QR কোডসহ A4 পাতায় ৮ বা ১০টি করে আইডি কার্ড প্রিন্ট',
            to:
              effSessionId && effClassId
                ? `/documents/id-cards${qs({ sessionId: effSessionId, classId: effClassId, sectionId, institutionId })}`
                : '/documents/id-cards',
          },
        ]
      : []),
    ...(canCerts
      ? [
          {
            group: 'শিক্ষার্থী ডকুমেন্ট',
            title: 'সার্টিফিকেট ও প্রশংসাপত্র',
            desc: 'Testimonial, ছাড়পত্র (TC), প্রত্যয়নপত্র ও QR ভেরিফিকেশন',
            to: '/certificates',
          },
        ]
      : []),
    ...(canFeeDocs
      ? [
          {
            group: 'হিসাব ও বকেয়া',
            title: '১২ মাসের বকেয়া তালিকা (Due List)',
            desc: 'জানুয়ারি–ডিসেম্বর মাসের শ্রেণিভিত্তিক বকেয়া ম্যাট্রিক্স',
            to:
              effSessionId && effClassId
                ? `/documents/due-list${qs({ sessionId: effSessionId, classId: effClassId, sectionId, institutionId })}`
                : null,
          },
        ]
      : []),
    ...(isAdmin
      ? [
          {
            group: 'প্রশাসন ও শিক্ষক',
            title: 'শিক্ষক মাসিক হাজিরা রিপোর্ট',
            desc: 'Present, Absent, Late, Early Out ও Payable Days রিপোর্ট',
            to: `/documents/teacher-attendance-report${qs({ year, month, institutionId })}`,
          },
        ]
      : []),
  ]

  return (
    <div className="space-y-6">
      <PageHeader
        title="রিপোর্ট ও প্রিন্ট সেন্টার"
        subtitle="সকল মার্কশিট, প্রবেশপত্র, আইডি কার্ড, বকেয়া ও হাজিরা রিপোর্ট এক জায়গা থেকে প্রিন্ট করুন"
      />

      <Card className="p-4">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <SelectField label="শিক্ষাবর্ষ" value={effSessionId} onChange={(e) => setSessionId(e.target.value)}>
            {(sessions.data ?? []).map((s) => (
              <option key={s.id} value={String(s.id)} className="bg-surface text-primary">
                {s.name}
              </option>
            ))}
          </SelectField>

          <SelectField
            label="শ্রেণি"
            value={effClassId}
            onChange={(e) => {
              setClassId(e.target.value)
              setSectionId('')
            }}
          >
            {(classes.data ?? []).map((c) => (
              <option key={c.id} value={String(c.id)} className="bg-surface text-primary">
                {c.name}
              </option>
            ))}
          </SelectField>

          <SelectField label="সেকশন" value={sectionId} onChange={(e) => setSectionId(e.target.value)}>
            <option value="" className="bg-surface text-primary">সব সেকশন</option>
            {(sections.data ?? []).map((sec) => (
              <option key={sec.id} value={String(sec.id)} className="bg-surface text-primary">
                {sec.name}
              </option>
            ))}
          </SelectField>

          {canExamDocs && (
            <SelectField label="পরীক্ষা" value={effExamId} onChange={(e) => setExamId(e.target.value)}>
              {(exams.data ?? []).map((ex) => (
                <option key={ex.id} value={String(ex.id)} className="bg-surface text-primary">
                  {ex.name} ({ex.className})
                </option>
              ))}
            </SelectField>
          )}

          <SelectField label="মাস ও বছর (শিক্ষক হাজিরা)" value={month} onChange={(e) => setMonth(e.target.value)}>
            {[
              [1, 'জানুয়ারি'],
              [2, 'ফেব্রুয়ারি'],
              [3, 'মার্চ'],
              [4, 'এপ্রিল'],
              [5, 'মে'],
              [6, 'জুন'],
              [7, 'জুলাই'],
              [8, 'আগস্ট'],
              [9, 'সেপ্টেম্বর'],
              [10, 'অক্টোবর'],
              [11, 'নভেম্বর'],
              [12, 'ডিসেম্বর'],
            ].map(([m, name]) => (
              <option key={m} value={String(m)} className="bg-surface text-primary">
                {name} {year}
              </option>
            ))}
          </SelectField>

          <SelectField
            label="স্কুল / ব্রাঞ্চ"
            value={institutionId}
            onChange={(e) => setInstitutionId(e.target.value)}
          >
            <option value="" className="bg-surface text-primary">ডিফল্ট</option>
            {(institutions.data ?? []).map((inst) => (
              <option key={inst.id} value={String(inst.id)} className="bg-surface text-primary">
                {inst.name}
              </option>
            ))}
          </SelectField>
        </div>
        <div className="mt-2 flex items-center gap-2 text-xs text-muted">
          <span>বছর:</span>
          <input
            type="number"
            value={year}
            onChange={(e) => setYear(e.target.value)}
            className="w-20 rounded-lg border border-hairline bg-subtle px-2 py-1 text-primary outline-none focus-ring tabular-nums"
          />
        </div>
      </Card>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {cards.map((c) => (
          <Card key={c.title} className="flex flex-col justify-between p-5">
            <div>
              <span className="text-[11px] font-medium text-muted">{c.group}</span>
              <h3 className="mt-1 text-base font-bold text-primary font-display">{c.title}</h3>
              <p className="mt-1 text-xs text-muted leading-relaxed">{c.desc}</p>
            </div>
            <div className="mt-4">
              {c.to ? (
                <Link to={c.to}>
                  <Button size="sm" className="w-full">
                    খুলুন ও প্রিন্ট করুন
                  </Button>
                </Link>
              ) : (
                <Button size="sm" variant="secondary" disabled className="w-full">
                  উপর থেকে তথ্য বাছুন
                </Button>
              )}
            </div>
          </Card>
        ))}
      </div>
    </div>
  )
}
