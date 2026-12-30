import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, apiUpload } from '../api/client.js'
import GuardianPicker from '../components/GuardianPicker.jsx'
import { useInstitutionAssets } from '../components/print/printUtils.js'
import { Alert, Button } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

const INITIAL_FORM = {
  sessionId: '',
  classId: '',
  sectionId: '',
  rollNumber: '',
  shift: 'প্রভাতী',
  academicGroup: 'প্রযোজ্য নয়',
  admissionType: 'নতুন ভর্তি',
  admissionDate: new Date().toISOString().slice(0, 10),

  fullName: '',
  fullNameEn: '',
  dateOfBirth: '',
  birthRegNo: '',
  gender: 'MALE',
  religion: 'ইসলাম',
  bloodGroup: '',
  nationality: 'বাংলাদেশি',
  specialNeeds: 'না',

  fatherName: '',
  fatherNameEn: '',
  fatherNid: '',
  fatherOccupation: '',
  fatherPhone: '',
  fatherAnnualIncome: '',

  motherName: '',
  motherNameEn: '',
  motherNid: '',
  motherOccupation: '',
  motherPhone: '',

  localGuardianName: '',
  localGuardianRelation: '',
  emergencyMobile: '',
  smsMobile: '',

  presentHouse: '',
  presentVillage: '',
  presentPost: '',
  presentUpazila: '',
  presentDistrict: '',

  sameAddress: false,
  permHouse: '',
  permVillage: '',
  permPost: '',
  permUpazila: '',
  permDistrict: '',

  previousSchool: '',
  prevClass: '',
  prevPassYear: '',
  prevRoll: '',
  prevGpa: '',
  tcNumber: '',
  tcDate: '',
  boardName: '',
  boardRegNo: '',

  residentialStatus: 'অনাবাসিক',
  transportNeed: 'না',
  pickupPoint: '',
  medicalInfo: '',

  docPhoto: false,
  docBirthCert: false,
  docParentsNid: false,
  docMarksheet: false,
  docTc: false,
  docGuardianPhoto: false,
  declaration: false,
  primarySmsRole: 'FATHER',
  emergencyContact: true,
}

export default function StudentNewPage() {
  const navigate = useNavigate()
  const institutions = useQuery('/api/institutions')
  const sessions = useQuery('/api/sessions')
  const classes = useQuery('/api/classes')

  const [selectedInstId, setSelectedInstId] = useState('')
  const [form, setForm] = useState(INITIAL_FORM)
  const [photoFile, setPhotoFile] = useState(null)
  const [photoPreview, setPhotoPreview] = useState('')
  const [existingGuardian, setExistingGuardian] = useState(null)
  const [showGuardianSearch, setShowGuardianSearch] = useState(false)

  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [createdDetail, setCreatedDetail] = useState(null)
  const [pendingStep, setPendingStep] = useState(null)

  const sections = useQuery(form.classId ? `/api/sections?classId=${form.classId}` : null)

  const activeInst =
    (institutions.data ?? []).find((i) => String(i.id) === String(selectedInstId)) ||
    (institutions.data ?? []).find((i) => i.defaultInstitution) ||
    institutions.data?.[0] ||
    null
  const assets = useInstitutionAssets(activeInst)

  const effSessionId =
    form.sessionId ||
    String((sessions.data ?? []).find((s) => s.active)?.id || sessions.data?.[0]?.id || '')

  const selectedClassName =
    (classes.data ?? []).find((c) => String(c.id) === String(form.classId))?.name || ''
  const isSeniorClass = /নবম|দশম|একাদশ|দ্বাদশ|9|10|11|12|Nine|Ten/i.test(selectedClassName)

  function setVal(key, val) {
    setForm((prev) => {
      const next = { ...prev, [key]: val }
      if (prev.sameAddress && key.startsWith('present')) {
        const suffix = key.slice('present'.length)
        next[`perm${suffix}`] = val
      }
      return next
    })
  }

  function toggleSameAddress(checked) {
    setForm((prev) => ({
      ...prev,
      sameAddress: checked,
      ...(checked
        ? {
            permHouse: prev.presentHouse,
            permVillage: prev.presentVillage,
            permPost: prev.presentPost,
            permUpazila: prev.presentUpazila,
            permDistrict: prev.presentDistrict,
          }
        : {}),
    }))
  }

  function handlePhotoSelect(e) {
    const file = e.target.files?.[0]
    if (!file) return
    setPhotoFile(file)
    const reader = new FileReader()
    reader.onload = (ev) => setPhotoPreview(String(ev.target?.result || ''))
    reader.readAsDataURL(file)
  }

  function fillSample() {
    setForm((prev) => ({
      ...prev,
      fullName: 'তানভীর আহমেদ',
      fullNameEn: 'TANVIR AHMED',
      dateOfBirth: '2011-05-14',
      birthRegNo: '20113318645219874',
      gender: 'MALE',
      religion: 'ইসলাম',
      bloodGroup: 'O+',
      nationality: 'বাংলাদেশি',
      fatherName: 'মো. শফিকুল ইসলাম',
      fatherNameEn: 'MD. SHAFIQUL ISLAM',
      fatherNid: '19783318645102938',
      fatherOccupation: 'ব্যবসা',
      fatherPhone: '01712345678',
      fatherAnnualIncome: '540000',
      motherName: 'নাসরিন আক্তার',
      motherNameEn: 'NASRIN AKTER',
      motherNid: '19843318645108821',
      motherOccupation: 'গৃহিণী',
      motherPhone: '01819283746',
      emergencyMobile: '01712345678',
      smsMobile: '01712345678',
      presentHouse: 'বাড়ি ১৪, কলেজ রোড',
      presentVillage: 'জয়দেবপুর উত্তরপাড়া',
      presentPost: 'জয়দেবপুর, ১৭০০',
      presentUpazila: 'গাজীপুর সদর',
      presentDistrict: 'গাজীপুর',
      sameAddress: true,
      permHouse: 'বাড়ি ১৪, কলেজ রোড',
      permVillage: 'জয়দেবপুর উত্তরপাড়া',
      permPost: 'জয়দেবপুর, ১৭০০',
      permUpazila: 'গাজীপুর সদর',
      permDistrict: 'গাজীপুর',
      previousSchool: 'জয়দেবপুর সরকারি উচ্চ বিদ্যালয়',
      prevClass: 'অষ্টম শ্রেণি',
      prevPassYear: '2025',
      prevRoll: '04',
      prevGpa: '4.92 (A+)',
      docPhoto: true,
      docBirthCert: true,
      docParentsNid: true,
      declaration: true,
    }))
    setError('')
  }

  function resetAll() {
    setForm(INITIAL_FORM)
    setPhotoFile(null)
    setPhotoPreview('')
    setExistingGuardian(null)
    setError('')
    setCreatedDetail(null)
    setPendingStep(null)
  }

  function enrollmentRequestBody() {
    return {
      sessionId: Number(effSessionId),
      classId: Number(form.classId),
      sectionId: Number(form.sectionId),
      rollNumber: form.rollNumber ? Number(form.rollNumber) : null,
      startDate: form.admissionDate || null,
    }
  }

  async function retryPendingStep() {
    if (!pendingStep) return
    setSubmitting(true)
    setError('')
    try {
      if (pendingStep.step === 'enrollment') {
        await api(`/api/students/${pendingStep.studentId}/enroll`, {
          method: 'POST',
          body: pendingStep.enrollmentBody,
        })
        if (pendingStep.photoFile) {
          const fd = new FormData()
          fd.append('file', pendingStep.photoFile)
          try {
            await apiUpload(`/api/students/${pendingStep.studentId}/photo`, fd)
          } catch (err) {
            setPendingStep({ ...pendingStep, step: 'photo' })
            throw err
          }
        }
      } else if (pendingStep.step === 'photo' && pendingStep.photoFile) {
        const fd = new FormData()
        fd.append('file', pendingStep.photoFile)
        await apiUpload(`/api/students/${pendingStep.studentId}/photo`, fd)
      }
      setPendingStep(null)
      setError('')
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (err) {
      setError(err.message || 'বাকি কাজটি সম্পন্ন করা যায়নি। আবার চেষ্টা করুন।')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleSubmit(e) {
    e.preventDefault()
    setError('')
    if (createdDetail) {
      setError('শিক্ষার্থী ইতিমধ্যে তৈরি হয়েছে। নতুন ভর্তি করতে ফর্ম খালি করুন।')
      return
    }
    if (!effSessionId || !form.classId || !form.sectionId) {
      setError('ভর্তি সম্পন্ন করতে শিক্ষাবর্ষ, শ্রেণি এবং শাখা বাছুন।')
      return
    }
    if (form.rollNumber && (!Number.isSafeInteger(Number(form.rollNumber)) || Number(form.rollNumber) < 1)) {
      setError('রোল নম্বর ধনাত্মক পূর্ণসংখ্যা হতে হবে।')
      return
    }

    if (!form.fullName.trim() || !form.dateOfBirth) {
      setError('অনুগ্রহ করে শিক্ষার্থীর নাম এবং জন্ম তারিখ দিন।')
      return
    }
    if (!existingGuardian && (!form.fatherName.trim() || !form.fatherPhone.trim())) {
      setError('পিতার নাম ও মোবাইল নম্বর দিন (অথবা তালিকা থেকে অভিভাবক বাছুন)।')
      return
    }
    if (!form.declaration) {
      setError('অনুগ্রহ করে অঙ্গীকারনামায় টিক দিন।')
      return
    }

    const presentAddress = [
      form.presentHouse,
      form.presentVillage,
      form.presentPost,
      form.presentUpazila,
      form.presentDistrict,
    ]
      .filter((x) => x && x.trim())
      .join(', ')

    const extraObj = {
      shift: form.shift,
      academicGroup: isSeniorClass ? form.academicGroup : 'প্রযোজ্য নয়',
      nationality: form.nationality,
      specialNeeds: form.specialNeeds,
      fatherNameEn: form.fatherNameEn,
      fatherAnnualIncome: form.fatherAnnualIncome,
      motherNameEn: form.motherNameEn,
      localGuardianName: form.localGuardianName,
      localGuardianRelation: form.localGuardianRelation,
      emergencyMobile: form.emergencyMobile,
      permanentAddress: {
        house: form.permHouse,
        village: form.permVillage,
        post: form.permPost,
        upazila: form.permUpazila,
        district: form.permDistrict,
      },
      prevClass: form.prevClass,
      prevPassYear: form.prevPassYear,
      prevRoll: form.prevRoll,
      prevGpa: form.prevGpa,
      tcDate: form.tcDate,
      boardName: form.boardName,
      boardRegNo: form.boardRegNo,
      residentialStatus: form.residentialStatus,
      transportNeed: form.transportNeed,
      pickupPoint: form.pickupPoint,
      medicalInfo: form.medicalInfo,
    }

    const primaryGuardianName =
      form.primarySmsRole === 'MOTHER'
        ? form.motherName.trim() || form.fatherName.trim()
        : form.primarySmsRole === 'OTHER'
          ? form.localGuardianName.trim() || form.fatherName.trim()
          : form.fatherName.trim() || form.motherName.trim()

    const primaryGuardianPhone =
      form.primarySmsRole === 'MOTHER'
        ? form.motherPhone.trim() || form.smsMobile.trim() || form.fatherPhone.trim()
        : form.primarySmsRole === 'OTHER'
          ? form.emergencyMobile.trim() || form.smsMobile.trim() || form.fatherPhone.trim()
          : form.fatherPhone.trim() || form.smsMobile.trim() || form.motherPhone.trim()

    setSubmitting(true)
    try {
      const payload = {
        fullName: form.fullName.trim(),
        dateOfBirth: form.dateOfBirth,
        gender: form.gender,
        phone: form.smsMobile || primaryGuardianPhone || form.emergencyMobile || null,
        address: presentAddress || null,
        admissionDate: form.admissionDate || null,
        guardianId: existingGuardian ? existingGuardian.id : null,
        guardianRelation: form.primarySmsRole || 'FATHER',
        guardianName: primaryGuardianName,
        guardianPhone: primaryGuardianPhone,
        emergencyContact: Boolean(form.emergencyContact),
        fullNameEn: form.fullNameEn.trim() || null,
        birthRegNo: form.birthRegNo.trim() || null,
        religion: form.religion || null,
        bloodGroup: form.bloodGroup || null,
        fatherName: form.fatherName.trim() || null,
        fatherNid: form.fatherNid.trim() || null,
        fatherOccupation: form.fatherOccupation.trim() || null,
        fatherPhone: form.fatherPhone.trim() || null,
        motherName: form.motherName.trim() || null,
        motherNid: form.motherNid.trim() || null,
        motherOccupation: form.motherOccupation.trim() || null,
        motherPhone: form.motherPhone.trim() || null,
        admissionType: form.admissionType || null,
        previousSchool: form.previousSchool.trim() || null,
        tcNumber: form.tcNumber.trim() || null,
        extraJson: JSON.stringify(extraObj),
      }

      const detail = await api('/api/students', { method: 'POST', body: payload })
      const studentId = detail.student.id
      setCreatedDetail(detail)
      const admissionPending = {
        studentId,
        detail,
        enrollmentBody: enrollmentRequestBody(),
        photoFile,
      }

      try {
        await api(`/api/students/${studentId}/enroll`, {
          method: 'POST',
          body: admissionPending.enrollmentBody,
        })
      } catch (err) {
        setPendingStep({ ...admissionPending, step: 'enrollment' })
        setError(`শিক্ষার্থী তৈরি হয়েছে, কিন্তু শ্রেণিতে ভর্তি সম্পন্ন হয়নি। একই ফর্ম আবার জমা দেবেন না। ${err.message || ''}`.trim())
        return
      }

      if (photoFile) {
        const fd = new FormData()
        fd.append('file', admissionPending.photoFile)
        try {
          await apiUpload(`/api/students/${studentId}/photo`, fd)
        } catch (err) {
          setPendingStep({ ...admissionPending, step: 'photo' })
          setError(`শ্রেণিতে ভর্তি সম্পন্ন হয়েছে, কিন্তু ছবি আপলোড হয়নি। একই ফর্ম আবার জমা দেবেন না। ${err.message || ''}`.trim())
          return
        }
      }

      window.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (err) {
      setError(err.message || 'ভর্তি সংরক্ষণ করা যায়নি')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="space-y-4">
      {/* উপরের অ্যাকশন বার (প্রিন্টে লুকানো থাকবে) */}
      <div className="no-print flex flex-wrap items-center justify-between gap-3 rounded-xl border border-hairline bg-surface p-3">
        <div className="flex items-center gap-3">
          <Link to="/students" className="text-xs font-semibold text-muted hover:text-primary">
            ← শিক্ষার্থী তালিকা
          </Link>
          {(institutions.data ?? []).length > 1 && (
            <select
              value={activeInst?.id ? String(activeInst.id) : ''}
              onChange={(e) => setSelectedInstId(e.target.value)}
              className="rounded-lg border border-hairline bg-subtle px-2.5 py-1.5 text-xs text-primary outline-none focus-ring"
            >
              {(institutions.data ?? []).map((inst) => (
                <option key={inst.id} value={String(inst.id)} className="bg-surface text-primary">
                  {inst.name}
                </option>
              ))}
            </select>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button type="button" size="sm" variant="secondary" onClick={fillSample}>
            নমুনা তথ্য বসান
          </Button>
          <Button type="button" size="sm" variant="secondary" onClick={resetAll}>
            ফর্ম খালি করুন
          </Button>
          <Button type="button" size="sm" variant="secondary" onClick={() => window.print()}>
            প্রিন্ট / PDF
          </Button>
        </div>
      </div>

      {error && (
        <div className="space-y-2">
          <Alert tone="red">{error}</Alert>
          {pendingStep && (
            <Button type="button" size="sm" onClick={retryPendingStep} disabled={submitting}>
              {submitting ? 'সম্পন্ন হচ্ছে…' : 'বাকি কাজটি আবার চেষ্টা করুন'}
            </Button>
          )}
        </div>
      )}

      {createdDetail && (
        <div className="no-print rounded-xl border border-status-ok bg-surface p-4 flex flex-wrap items-center justify-between gap-3">
          <div className="text-sm text-primary">
            ভর্তি সফলভাবে সম্পন্ন হয়েছে! শিক্ষার্থী আইডি:{' '}
            <strong className="num">{createdDetail.student.studentCode}</strong> (
            {createdDetail.student.fullName})
          </div>
          <div className="flex gap-2">
            <Button size="sm" variant="secondary" onClick={() => window.print()}>
              ফর্ম প্রিন্ট করুন
            </Button>
            <Button size="sm" onClick={() => navigate(`/students/${createdDetail.student.id}`)}>
              প্রোফাইল দেখুন
            </Button>
          </div>
        </div>
      )}

      {/* মূল A4 ভর্তি আবেদন ফর্ম */}
      <div className="mx-auto max-w-[920px] bg-white text-[#111414] border border-[#D5DCDC] p-4 sm:p-6 shadow-xs print:border-none print:shadow-none print:p-0">
        <div className="border-2 border-[#111414] p-1">
          <div className="border border-[#111414] p-5 sm:p-7">
            {/* হেডার: লোগো + প্রতিষ্ঠানের নাম + পাসপোর্ট ছবি */}
            <div className="flex flex-col sm:flex-row items-center sm:items-start justify-between gap-5 pb-5 border-b-2 border-[#111414]">
              <div className="shrink-0">
                {assets.logo ? (
                  <img src={assets.logo} alt="লোগো" className="h-16 w-16 object-contain" />
                ) : (
                  <div className="h-16 w-16 flex items-center justify-center border border-[#111414] text-xs font-bold">
                    LOGO
                  </div>
                )}
              </div>

              <div className="flex-1 text-center space-y-1">
                <h1 className="text-2xl font-bold text-[#111414]">
                  {activeInst?.name || 'প্রতিষ্ঠানের নাম'}
                </h1>
                <p className="text-xs sm:text-sm text-[#4B5556]">
                  {activeInst?.estdYear ? `স্থাপিত: ${activeInst.estdYear} | ` : ''}
                  {activeInst?.eiin ? <span className="num font-semibold text-[#111414]">EIIN: {activeInst.eiin} | </span> : ''}
                  {activeInst?.address || ''}
                </p>
                {activeInst?.phone && (
                  <p className="text-xs text-[#4B5556]">
                    যোগাযোগ: <span className="num">{activeInst.phone}</span>
                  </p>
                )}
                <div className="pt-2">
                  <span className="inline-block border border-[#111414] bg-[#F4F6F6] px-5 py-1 text-sm font-bold text-[#111414]">
                    শিক্ষার্থী ভর্তি আবেদন ফর্ম
                  </span>
                </div>
                <div className="pt-1 flex flex-wrap items-center justify-center gap-4 text-xs text-[#4B5556]">
                  <span>
                    ফর্ম নং:{' '}
                    <strong className="num text-[#111414]">
                      {createdDetail ? createdDetail.student.studentCode : 'ADM-NEW'}
                    </strong>
                  </span>
                  <span>
                    তারিখ: <strong className="num text-[#111414]">{form.admissionDate}</strong>
                  </span>
                </div>
              </div>

              <label className="w-[108px] h-[136px] border border-dashed border-[#111414] bg-[#F4F6F6] flex flex-col items-center justify-center text-center p-2 cursor-pointer shrink-0 overflow-hidden">
                {photoPreview ? (
                  <img src={photoPreview} alt="ছবি" className="w-full h-full object-cover" />
                ) : (
                  <span className="text-[11px] text-[#4B5556] leading-snug">
                    শিক্ষার্থীর পাসপোর্ট ছবি (ক্লিক করুন)
                  </span>
                )}
                <input type="file" accept="image/*" onChange={handlePhotoSelect} className="hidden" />
              </label>
            </div>

            <form onSubmit={handleSubmit} className="mt-6 space-y-6" noValidate>
              {/* ১. ভর্তির প্রাথমিক তথ্য */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ১. ভর্তির প্রাথমিক তথ্য
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">শিক্ষাবর্ষ *</label>
                    <select
                      value={effSessionId}
                      onChange={(e) => setVal('sessionId', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    >
                      {(sessions.data ?? []).map((s) => (
                        <option key={s.id} value={String(s.id)}>{s.name}</option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ভর্তির শ্রেণি</label>
                    <select
                      value={form.classId}
                      onChange={(e) => {
                        setVal('classId', e.target.value)
                        setVal('sectionId', '')
                      }}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    >
                      <option value="">শ্রেণি বাছুন</option>
                      {(classes.data ?? []).map((c) => (
                        <option key={c.id} value={String(c.id)}>{c.name}</option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">শাখা (সেকশন)</label>
                    <select
                      value={form.sectionId}
                      onChange={(e) => setVal('sectionId', e.target.value)}
                      disabled={!form.classId}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    >
                      <option value="">শাখা বাছুন</option>
                      {(sections.data ?? []).map((sec) => (
                        <option key={sec.id} value={String(sec.id)}>{sec.name}</option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">রোল নং (ঐচ্ছিক)</label>
                    <input
                      type="number"
                      min="1"
                      value={form.rollNumber}
                      onChange={(e) => setVal('rollNumber', e.target.value)}
                      placeholder="অটো"
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">বিভাগ</label>
                    <select
                      value={isSeniorClass ? form.academicGroup : 'প্রযোজ্য নয়'}
                      onChange={(e) => setVal('academicGroup', e.target.value)}
                      disabled={!isSeniorClass}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    >
                      <option value="প্রযোজ্য নয়">প্রযোজ্য নয়</option>
                      <option value="বিজ্ঞান">বিজ্ঞান</option>
                      <option value="মানবিক">মানবিক</option>
                      <option value="ব্যবসায় শিক্ষা">ব্যবসায় শিক্ষা</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ভর্তির ধরন</label>
                    <select
                      value={form.admissionType}
                      onChange={(e) => setVal('admissionType', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    >
                      <option value="নতুন ভর্তি">নতুন ভর্তি</option>
                      <option value="পুনঃভর্তি">পুনঃভর্তি</option>
                      <option value="বদলি হয়ে আগত">বদলি হয়ে আগত</option>
                    </select>
                  </div>
                </div>
              </section>

              {/* ২. শিক্ষার্থীর ব্যক্তিগত তথ্য */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ২. শিক্ষার্থীর ব্যক্তিগত তথ্য
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">শিক্ষার্থীর নাম (বাংলায়) *</label>
                    <input
                      type="text"
                      required
                      value={form.fullName}
                      onChange={(e) => setVal('fullName', e.target.value)}
                      placeholder="যেমন: তানভীর আহমেদ"
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">শিক্ষার্থীর নাম (ইংরেজিতে)</label>
                    <input
                      type="text"
                      value={form.fullNameEn}
                      onChange={(e) => setVal('fullNameEn', e.target.value.toUpperCase())}
                      placeholder="TANVIR AHMED"
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">জন্ম তারিখ *</label>
                    <input
                      type="date"
                      required
                      value={form.dateOfBirth}
                      onChange={(e) => setVal('dateOfBirth', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">জন্ম নিবন্ধন নম্বর (১৭ ডিজিট)</label>
                    <input
                      type="text"
                      maxLength={17}
                      value={form.birthRegNo}
                      onChange={(e) => setVal('birthRegNo', e.target.value.replace(/[^0-9]/g, ''))}
                      placeholder="20123318612345678"
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">লিঙ্গ *</label>
                    <select
                      value={form.gender}
                      onChange={(e) => setVal('gender', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    >
                      <option value="MALE">ছাত্র (Male)</option>
                      <option value="FEMALE">ছাত্রী (Female)</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ধর্ম</label>
                    <select
                      value={form.religion}
                      onChange={(e) => setVal('religion', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    >
                      <option value="ইসলাম">ইসলাম</option>
                      <option value="হিন্দু">হিন্দু</option>
                      <option value="বৌদ্ধ">বৌদ্ধ</option>
                      <option value="খ্রিস্টান">খ্রিস্টান</option>
                      <option value="অন্যান্য">অন্যান্য</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">রক্তের গ্রুপ</label>
                    <select
                      value={form.bloodGroup}
                      onChange={(e) => setVal('bloodGroup', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    >
                      <option value="">জানা নেই</option>
                      {['A+', 'A-', 'B+', 'B-', 'O+', 'O-', 'AB+', 'AB-'].map((bg) => (
                        <option key={bg} value={bg}>{bg}</option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">জাতীয়তা</label>
                    <input
                      type="text"
                      value={form.nationality}
                      onChange={(e) => setVal('nationality', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ভর্তির তারিখ</label>
                    <input
                      type="date"
                      value={form.admissionDate}
                      onChange={(e) => setVal('admissionDate', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-2 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                </div>
              </section>

              {/* ৩. পিতা ও মাতার তথ্য (অভিভাবক অটো-লিংক হবে) */}
              <section className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2 px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC]">
                  <span className="text-sm font-bold">৩. পিতা ও মাতার তথ্য</span>
                  <button
                    type="button"
                    onClick={() => setShowGuardianSearch((v) => !v)}
                    className="no-print text-xs font-semibold text-[#0C7075] underline cursor-pointer"
                  >
                    {showGuardianSearch ? 'নতুন করে তথ্য দিন' : 'আগের নিবন্ধিত অভিভাবক খুঁজুন'}
                  </button>
                </div>

                {showGuardianSearch && (
                  <div className="no-print rounded border border-[#D5DCDC] bg-[#F4F6F6] p-3">
                    {existingGuardian ? (
                      <div className="flex items-center justify-between text-xs">
                        <span>
                          নির্বাচিত অভিভাবক: <strong>{existingGuardian.fullName}</strong> ({existingGuardian.phone})
                        </span>
                        <button
                          type="button"
                          onClick={() => setExistingGuardian(null)}
                          className="underline font-semibold"
                        >
                          বাদ দিন
                        </button>
                      </div>
                    ) : (
                      <GuardianPicker onSelect={setExistingGuardian} />
                    )}
                  </div>
                )}

                <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                  <div className="border border-[#D5DCDC] rounded p-3.5 space-y-3">
                    <h3 className="text-xs font-bold border-b border-[#D5DCDC] pb-1.5">পিতার তথ্য</h3>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পিতার নাম (বাংলায়) *</label>
                        <input
                          type="text"
                          value={form.fatherName}
                          onChange={(e) => setVal('fatherName', e.target.value)}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পিতার নাম (ইংরেজিতে)</label>
                        <input
                          type="text"
                          value={form.fatherNameEn}
                          onChange={(e) => setVal('fatherNameEn', e.target.value.toUpperCase())}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পিতার এনআইডি (NID)</label>
                        <input
                          type="text"
                          value={form.fatherNid}
                          onChange={(e) => setVal('fatherNid', e.target.value.replace(/[^0-9]/g, ''))}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পেশা</label>
                        <input
                          type="text"
                          value={form.fatherOccupation}
                          onChange={(e) => setVal('fatherOccupation', e.target.value)}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পিতার মোবাইল নম্বর *</label>
                        <input
                          type="tel"
                          maxLength={11}
                          value={form.fatherPhone}
                          onChange={(e) => setVal('fatherPhone', e.target.value.replace(/[^0-9]/g, ''))}
                          placeholder="017XXXXXXXX"
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">বাৎসরিক আয় (টাকা)</label>
                        <input
                          type="number"
                          value={form.fatherAnnualIncome}
                          onChange={(e) => setVal('fatherAnnualIncome', e.target.value)}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                    </div>
                  </div>

                  <div className="border border-[#D5DCDC] rounded p-3.5 space-y-3">
                    <h3 className="text-xs font-bold border-b border-[#D5DCDC] pb-1.5">মাতার তথ্য</h3>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">মাতার নাম (বাংলায়)</label>
                        <input
                          type="text"
                          value={form.motherName}
                          onChange={(e) => setVal('motherName', e.target.value)}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">মাতার নাম (ইংরেজিতে)</label>
                        <input
                          type="text"
                          value={form.motherNameEn}
                          onChange={(e) => setVal('motherNameEn', e.target.value.toUpperCase())}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">মাতার এনআইডি (NID)</label>
                        <input
                          type="text"
                          value={form.motherNid}
                          onChange={(e) => setVal('motherNid', e.target.value.replace(/[^0-9]/g, ''))}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">পেশা</label>
                        <input
                          type="text"
                          value={form.motherOccupation}
                          onChange={(e) => setVal('motherOccupation', e.target.value)}
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                        />
                      </div>
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-semibold text-[#4B5556] mb-1">মাতার মোবাইল নম্বর</label>
                        <input
                          type="tel"
                          maxLength={11}
                          value={form.motherPhone}
                          onChange={(e) => setVal('motherPhone', e.target.value.replace(/[^0-9]/g, ''))}
                          placeholder="018XXXXXXXX"
                          className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                        />
                      </div>
                    </div>
                  </div>
                </div>
              </section>

              {/* ৪. স্থানীয় অভিভাবক ও জরুরি যোগাযোগ */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৪. স্থানীয় অভিভাবক ও জরুরি যোগাযোগ
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">স্থানীয় অভিভাবকের নাম</label>
                    <input
                      type="text"
                      value={form.localGuardianName}
                      onChange={(e) => setVal('localGuardianName', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">সম্পর্ক</label>
                    <input
                      type="text"
                      value={form.localGuardianRelation}
                      onChange={(e) => setVal('localGuardianRelation', e.target.value)}
                      placeholder="চাচা / মামা"
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">জরুরি মোবাইল নম্বর</label>
                    <input
                      type="tel"
                      maxLength={11}
                      value={form.emergencyMobile}
                      onChange={(e) => setVal('emergencyMobile', e.target.value.replace(/[^0-9]/g, ''))}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">SMS নোটিশ মোবাইল নম্বর</label>
                    <input
                      type="tel"
                      maxLength={11}
                      value={form.smsMobile}
                      onChange={(e) => setVal('smsMobile', e.target.value.replace(/[^0-9]/g, ''))}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                </div>

                <div className="no-print flex flex-wrap items-center justify-between gap-4 rounded border border-[#D5DCDC] bg-[#F4F6F6] p-3 text-xs">
                  <div className="flex flex-wrap items-center gap-4">
                    <span className="font-bold text-[#111414]">প্রাইমারি SMS যোগাযোগ (Primary SMS Contact):</span>
                    {[
                      ['FATHER', 'পিতা'],
                      ['MOTHER', 'মাতা'],
                      ['OTHER', 'স্থানীয় অভিভাবক'],
                    ].map(([val, label]) => (
                      <label key={val} className="inline-flex items-center gap-1.5 cursor-pointer">
                        <input
                          type="radio"
                          name="primarySmsRole"
                          value={val}
                          checked={form.primarySmsRole === val}
                          onChange={(e) => setVal('primarySmsRole', e.target.value)}
                          className="accent-[#0C7075]"
                        />
                        <span>{label}</span>
                      </label>
                    ))}
                  </div>
                  <label className="inline-flex items-center gap-2 font-semibold text-[#111414] cursor-pointer">
                    <input
                      type="checkbox"
                      checked={Boolean(form.emergencyContact)}
                      onChange={(e) => setVal('emergencyContact', e.target.checked)}
                      className="accent-[#0C7075]"
                    />
                    <span>জরুরি যোগাযোগ হিসেবে সংরক্ষণ করুন (Emergency Contact)</span>
                  </label>
                </div>
              </section>

              {/* ৫. বর্তমান ও স্থায়ী ঠিকানা */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৫. বর্তমান ও স্থায়ী ঠিকানা
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">বাসা / হোল্ডিং নং</label>
                    <input
                      type="text"
                      value={form.presentHouse}
                      onChange={(e) => setVal('presentHouse', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">গ্রাম / মহল্লা</label>
                    <input
                      type="text"
                      value={form.presentVillage}
                      onChange={(e) => setVal('presentVillage', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ডাকঘর</label>
                    <input
                      type="text"
                      value={form.presentPost}
                      onChange={(e) => setVal('presentPost', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">উপজেলা / থানা</label>
                    <input
                      type="text"
                      value={form.presentUpazila}
                      onChange={(e) => setVal('presentUpazila', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">জেলা</label>
                    <input
                      type="text"
                      value={form.presentDistrict}
                      onChange={(e) => setVal('presentDistrict', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                </div>

                <div className="pt-2 border-t border-[#D5DCDC]">
                  <div className="flex items-center justify-between mb-2">
                    <span className="text-xs font-bold">স্থায়ী ঠিকানা</span>
                    <label className="inline-flex items-center gap-2 text-xs cursor-pointer">
                      <input
                        type="checkbox"
                        checked={form.sameAddress}
                        onChange={(e) => toggleSameAddress(e.target.checked)}
                        className="accent-[#0C7075]"
                      />
                      <span>বর্তমান ঠিকানার অনুরূপ</span>
                    </label>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
                    <input
                      type="text"
                      placeholder="বাসা / হোল্ডিং নং"
                      disabled={form.sameAddress}
                      value={form.permHouse}
                      onChange={(e) => setVal('permHouse', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                    <input
                      type="text"
                      placeholder="গ্রাম / মহল্লা"
                      disabled={form.sameAddress}
                      value={form.permVillage}
                      onChange={(e) => setVal('permVillage', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                    <input
                      type="text"
                      placeholder="ডাকঘর"
                      disabled={form.sameAddress}
                      value={form.permPost}
                      onChange={(e) => setVal('permPost', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                    <input
                      type="text"
                      placeholder="উপজেলা / থানা"
                      disabled={form.sameAddress}
                      value={form.permUpazila}
                      onChange={(e) => setVal('permUpazila', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                    <input
                      type="text"
                      placeholder="জেলা"
                      disabled={form.sameAddress}
                      value={form.permDistrict}
                      onChange={(e) => setVal('permDistrict', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                  </div>
                </div>
              </section>

              {/* ৬. পূর্ববর্তী শিক্ষাপ্রতিষ্ঠান ও পরীক্ষার তথ্য */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৬. পূর্ববর্তী শিক্ষাপ্রতিষ্ঠান ও পরীক্ষার তথ্য
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
                  <div className="sm:col-span-2">
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">পূর্ববর্তী প্রতিষ্ঠানের নাম</label>
                    <input
                      type="text"
                      value={form.previousSchool}
                      onChange={(e) => setVal('previousSchool', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">সর্বশেষ উত্তীর্ণ শ্রেণি</label>
                    <input
                      type="text"
                      value={form.prevClass}
                      onChange={(e) => setVal('prevClass', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">পাসের সন</label>
                    <input
                      type="text"
                      value={form.prevPassYear}
                      onChange={(e) => setVal('prevPassYear', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">পূর্ববর্তী রোল</label>
                    <input
                      type="text"
                      value={form.prevRoll}
                      onChange={(e) => setVal('prevRoll', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">প্রাপ্ত জিপিএ</label>
                    <input
                      type="text"
                      value={form.prevGpa}
                      onChange={(e) => setVal('prevGpa', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ছাড়পত্র (TC) নম্বর</label>
                    <input
                      type="text"
                      value={form.tcNumber}
                      onChange={(e) => setVal('tcNumber', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">ছাড়পত্রের তারিখ</label>
                    <input
                      type="date"
                      value={form.tcDate}
                      onChange={(e) => setVal('tcDate', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm num bg-white text-[#111414]"
                    />
                  </div>
                </div>
              </section>

              {/* ৭. আবাসিক, পরিবহন ও স্বাস্থ্যগত তথ্য */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৭. আবাসিক, পরিবহন ও স্বাস্থ্যগত তথ্য
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">আবাসিক ধরন</label>
                    <select
                      value={form.residentialStatus}
                      onChange={(e) => setVal('residentialStatus', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    >
                      <option value="অনাবাসিক">অনাবাসিক</option>
                      <option value="আবাসিক">আবাসিক</option>
                      <option value="ডে-কেয়ার">ডে-কেয়ার</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">স্কুল পরিবহন প্রয়োজন</label>
                    <select
                      value={form.transportNeed}
                      onChange={(e) => setVal('transportNeed', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414]"
                    >
                      <option value="না">না</option>
                      <option value="হ্যাঁ">হ্যাঁ</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-[#4B5556] mb-1">পিক-আপ পয়েন্ট</label>
                    <input
                      type="text"
                      disabled={form.transportNeed !== 'হ্যাঁ'}
                      value={form.pickupPoint}
                      onChange={(e) => setVal('pickupPoint', e.target.value)}
                      className="w-full border border-[#D5DCDC] rounded px-2.5 py-1.5 text-sm bg-white text-[#111414] disabled:bg-[#F4F6F6]"
                    />
                  </div>
                </div>
              </section>

              {/* ৮. সংযুক্ত কাগজপত্রের চেকলিস্ট */}
              <section className="space-y-3">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৮. সংযুক্ত কাগজপত্রের চেকলিস্ট
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 text-xs">
                  {[
                    ['docPhoto', 'শিক্ষার্থীর পাসপোর্ট সাইজ রঙিন ছবি (২ কপি)'],
                    ['docBirthCert', 'অনলাইন জন্ম নিবন্ধন সনদের ফটোকপি'],
                    ['docParentsNid', 'পিতা ও মাতার এনআইডি ফটোকপি'],
                    ['docMarksheet', 'পূর্ববর্তী শ্রেণির নম্বরপত্র / প্রশংসাপত্র'],
                    ['docTc', 'মূল ছাড়পত্র বা TC (প্রযোজ্য ক্ষেত্রে)'],
                    ['docGuardianPhoto', 'অভিভাবকের পাসপোর্ট সাইজ ছবি (১ কপি)'],
                  ].map(([key, label]) => (
                    <label key={key} className="flex items-center gap-2 border border-[#D5DCDC] rounded p-2 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={Boolean(form[key])}
                        onChange={(e) => setVal(key, e.target.checked)}
                        className="accent-[#0C7075]"
                      />
                      <span>{label}</span>
                    </label>
                  ))}
                </div>
              </section>

              {/* ৯. অঙ্গীকারনামা ও স্বাক্ষর */}
              <section className="space-y-4">
                <div className="px-3 py-1.5 bg-[#F4F6F6] border-l-3 border-[#0C7075] border border-[#D5DCDC] text-sm font-bold">
                  ৯. অঙ্গীকারনামা ও স্বাক্ষর
                </div>
                <label className="flex items-start gap-2 text-xs cursor-pointer">
                  <input
                    type="checkbox"
                    checked={form.declaration}
                    onChange={(e) => setVal('declaration', e.target.checked)}
                    className="mt-0.5 accent-[#0C7075]"
                  />
                  <span>
                    আমি এতদ্বারা অঙ্গীকার করছি যে, উপরে প্রদত্ত সকল তথ্য সম্পূর্ণ সত্য ও নির্ভুল। কোনো তথ্য অসত্য প্রমাণিত হলে ভর্তি বাতিল বলে গণ্য হবে এবং আমি{' '}
                    <strong>{activeInst?.name || 'প্রতিষ্ঠানের'}</strong> সকল নিয়ম-কানুন ও শৃঙ্খলা মেনে চলব।
                  </span>
                </label>
                <div className="grid grid-cols-2 lg:grid-cols-4 gap-6 pt-10 text-center text-xs">
                  <div className="border-t border-[#111414] pt-1.5 font-medium">শিক্ষার্থীর স্বাক্ষর</div>
                  <div className="border-t border-[#111414] pt-1.5 font-medium">পিতা/মাতা বা অভিভাবকের স্বাক্ষর</div>
                  <div className="border-t border-[#111414] pt-1.5 font-medium">ভর্তি কমিটির প্রধান</div>
                  <div className="border-t border-[#111414] pt-1.5 font-medium">
                    {activeInst?.headTitleBn || 'প্রধান শিক্ষক / অধ্যক্ষ'}
                  </div>
                </div>
              </section>

              {/* ১০. অফিস ব্যবহারের জন্য */}
              <section className="border border-[#111414] bg-[#F4F6F6] p-3.5 space-y-3">
                <h3 className="text-xs font-bold border-b border-[#D5DCDC] pb-1.5">
                  ১০. অফিস ব্যবহারের জন্য (কেবলমাত্র প্রতিষ্ঠান কর্তৃক পূরণীয়)
                </h3>
                <table className="w-full border-collapse bg-white text-xs">
                  <tbody>
                    <tr>
                      <td className="border border-[#D5DCDC] p-2 font-semibold w-[22%]">ভর্তি ক্রমিক নং</td>
                      <td className="border border-[#D5DCDC] p-2 w-[28%] num">
                        {createdDetail?.student?.studentCode || ''}
                      </td>
                      <td className="border border-[#D5DCDC] p-2 font-semibold w-[22%]">রসিদ নং</td>
                      <td className="border border-[#D5DCDC] p-2 w-[28%] num"></td>
                    </tr>
                    <tr>
                      <td className="border border-[#D5DCDC] p-2 font-semibold">আদায়কৃত ভর্তি ফি (৳)</td>
                      <td className="border border-[#D5DCDC] p-2 num"></td>
                      <td className="border border-[#D5DCDC] p-2 font-semibold">বরাদ্দকৃত শ্রেণি ও শাখা</td>
                      <td className="border border-[#D5DCDC] p-2">{selectedClassName}</td>
                    </tr>
                  </tbody>
                </table>
              </section>

              <div className="no-print flex flex-wrap justify-end gap-3 pt-2 border-t border-[#D5DCDC]">
                <Button type="button" variant="secondary" onClick={() => navigate('/students')}>
                  বাতিল
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'সংরক্ষণ হচ্ছে...' : 'ভর্তি সম্পন্ন ও সংরক্ষণ করুন'}
                </Button>
              </div>
            </form>
          </div>
        </div>
      </div>
    </div>
  )
}
