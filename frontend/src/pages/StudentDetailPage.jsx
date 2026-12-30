import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api, apiUpload } from '../api/client.js'
import EntityForm from '../components/EntityForm.jsx'
import { ConfirmModal, InfoRow } from '../components/extra.jsx'
import {
  EnrollModal,
  LinkGuardianModal,
  StatusModal,
  TransferModal,
  WithdrawModal,
} from '../components/StudentModals.jsx'
import StudentPhoto from '../components/StudentPhoto.jsx'
import StudentResultsCard from '../components/StudentResultsCard.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import {
  blankToNull,
  enrollmentStatusInfo,
  formatDate,
  formatDateOrDash,
  genderLabel,
  relationLabel,
  studentStatusInfo,
} from '../utils/format.js'
import { shrinkImage } from '../utils/image.js'
import { STUDENT_FIELDS } from '../utils/studentFields.js'

const TABS = [
  ['overview', 'সংক্ষিপ্ত তথ্য (Overview)'],
  ['attendance', 'হাজিরা (Attendance)'],
  ['fees', 'ফি ও পেমেন্ট'],
  ['results', 'পরীক্ষা ও ফলাফল'],
  ['certificates', 'সনদ ও কাগজপত্র'],
]

function PhotoCard({ student }) {
  const inputRef = useRef(null)
  const [version, setVersion] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function onPick(event) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setBusy(true)
    setError('')
    try {
      const blob = await shrinkImage(file)
      const form = new FormData()
      form.append('file', blob, 'photo.jpg')
      await apiUpload(`/api/students/${student.id}/photo`, form)
      setVersion((v) => v + 1)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    setBusy(true)
    setError('')
    try {
      await api(`/api/students/${student.id}/photo`, { method: 'DELETE' })
      setVersion((v) => v + 1)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="flex flex-col items-center gap-3">
      <StudentPhoto key={version} studentId={student.id} name={student.fullName} />
      <input
        ref={inputRef}
        type="file"
        accept="image/jpeg,image/png"
        className="hidden"
        onChange={onPick}
      />
      <div className="flex gap-2">
        <Button variant="secondary" size="sm" disabled={busy} onClick={() => inputRef.current.click()}>
          {busy ? 'অপেক্ষা করুন...' : 'ছবি দিন / বদলান'}
        </Button>
        <Button variant="ghost" size="sm" disabled={busy} onClick={remove}>
          সরান
        </Button>
      </div>
      {error && <Alert>{error}</Alert>}
    </div>
  )
}

function StudentAttendanceTab({ enrollments }) {
  const activeOrFirst = enrollments.find((e) => e.status === 'ACTIVE') || enrollments[0]
  const [enrollmentId, setEnrollmentId] = useState(activeOrFirst ? String(activeOrFirst.id) : '')
  const effId = enrollmentId || (activeOrFirst ? String(activeOrFirst.id) : '')

  const today = new Date().toISOString().slice(0, 10)
  const yearStart = `${today.slice(0, 4)}-01-01`
  const history = useQuery(
    effId ? `/api/attendance/reports/student?enrollmentId=${effId}&from=${yearStart}&to=${today}` : null,
  )

  if (enrollments.length === 0) {
    return (
      <Card className="p-6">
        <EmptyState>কোনো শ্রেণিতে ভর্তি না থাকায় হাজিরা পাওয়া যায়নি।</EmptyState>
      </Card>
    )
  }

  const d = history.data

  return (
    <div className="space-y-4">
      {enrollments.length > 1 && (
        <Card className="p-4 flex items-center gap-3 text-sm">
          <span className="font-semibold text-primary">ভর্তি / সেশন:</span>
          <select
            value={effId}
            onChange={(e) => setEnrollmentId(e.target.value)}
            className="rounded-lg border border-hairline bg-subtle px-3 py-1.5 text-primary outline-none focus-ring"
          >
            {enrollments.map((e) => (
              <option key={e.id} value={String(e.id)}>
                {e.sessionName} — {e.className} ({e.sectionName})
              </option>
            ))}
          </select>
        </Card>
      )}

      <LoadState loading={history.loading} error={history.error}>
        {d && (
          <>
            <div className="grid gap-4 sm:grid-cols-4">
              <Card className="p-4">
                <p className="text-xs text-muted">মোট কর্মদিবস</p>
                <p className="mt-1 text-2xl font-bold num text-primary">{d.totalDays ?? d.workingDays ?? 0}</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">উপস্থিত (Present)</p>
                <p className="mt-1 text-2xl font-bold num text-primary">{d.present ?? d.presentDays ?? 0}</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">অনুপস্থিত (Absent)</p>
                <p className="mt-1 text-2xl font-bold num text-primary">{d.absent ?? d.absentDays ?? 0}</p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">উপস্থিতির হার</p>
                <p className="mt-1 text-2xl font-bold num text-primary">
                  {d.percentage != null ? `${Number(d.percentage).toFixed(1)}%` : '—'}
                </p>
              </Card>
            </div>

            {Array.isArray(d.records) && d.records.length > 0 && (
              <Card>
                <Table headers={['তারিখ', 'অবস্থা', 'মন্তব্য']}>
                  {d.records.slice(0, 30).map((r, i) => (
                    <tr key={i}>
                      <Td className="num">{formatDate(r.date)}</Td>
                      <Td>
                        <Badge tone={r.status === 'PRESENT' ? 'green' : r.status === 'LATE' ? 'amber' : 'red'}>
                          {r.status}
                        </Badge>
                      </Td>
                      <Td className="text-xs text-muted">{r.remarks || '—'}</Td>
                    </tr>
                  ))}
                </Table>
              </Card>
            )}
          </>
        )}
      </LoadState>
    </div>
  )
}

function StudentFeesTab({ studentId }) {
  const invoices = useQuery(`/api/invoices/student/${studentId}`)
  const list = invoices.data ?? []

  const totalDue = list.reduce((sum, inv) => sum + Number(inv.dueAmount || 0), 0)
  const totalPaid = list.reduce((sum, inv) => sum + Number(inv.paidAmount || 0), 0)

  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-3">
        <Card className="p-4">
          <p className="text-xs text-muted">মোট ইনভয়েস</p>
          <p className="mt-1 text-2xl font-bold num text-primary">{list.length} টি</p>
        </Card>
        <Card className="p-4">
          <p className="text-xs text-muted">মোট পরিশোধিত</p>
          <p className="mt-1 text-2xl font-bold num text-primary">৳ {totalPaid.toLocaleString('en-US')}</p>
        </Card>
        <Card className="p-4">
          <p className="text-xs text-muted">মোট বকেয়া</p>
          <p className="mt-1 text-2xl font-bold num text-primary">৳ {totalDue.toLocaleString('en-US')}</p>
        </Card>
      </div>

      <Card>
        <LoadState loading={invoices.loading} error={invoices.error}>
          {list.length === 0 ? (
            <EmptyState>এই শিক্ষার্থীর কোনো ফি ইনভয়েস পাওয়া যায়নি।</EmptyState>
          ) : (
            <Table headers={['ইনভয়েস নং', 'শিরোনাম', 'মোট', 'জমা', 'বকেয়া', 'অবস্থা', 'রসিদ']}>
              {list.map((inv) => (
                <tr key={inv.id}>
                  <Td className="num text-xs font-semibold">{inv.invoiceNumber}</Td>
                  <Td>{inv.title}</Td>
                  <Td className="num">৳ {Number(inv.netPayable || inv.totalAmount || 0).toLocaleString('en-US')}</Td>
                  <Td className="num">৳ {Number(inv.paidAmount || 0).toLocaleString('en-US')}</Td>
                  <Td className="num font-semibold">৳ {Number(inv.dueAmount || 0).toLocaleString('en-US')}</Td>
                  <Td>
                    <Badge tone={inv.status === 'PAID' ? 'green' : inv.status === 'PARTIAL' ? 'amber' : 'red'}>
                      {inv.status}
                    </Badge>
                  </Td>
                  <Td>
                    <Link
                      to={`/documents/invoices/${inv.id}/receipt`}
                      className="rounded border border-hairline bg-subtle px-2.5 py-1 text-xs font-medium text-primary hover:bg-strong"
                    >
                      রসিদ প্রিন্ট
                    </Link>
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>
    </div>
  )
}

function StudentCertificatesTab({ student }) {
  const certs = useQuery(`/api/certificates?studentId=${student.id}`)
  const list = certs.data?.items ?? []

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-bold text-primary">ইস্যুকৃত সনদ ও প্রশংসাপত্র</h2>
        <Link to="/certificates">
          <Button size="sm">নতুন সনদ / TC তৈরি করুন</Button>
        </Link>
      </div>

      <Card>
        <LoadState loading={certs.loading} error={certs.error}>
          {list.length === 0 ? (
            <EmptyState>এই শিক্ষার্থীর নামে এখনো কোনো সার্টিফিকেট ইস্যু করা হয়নি।</EmptyState>
          ) : (
            <Table headers={['সিরিয়াল', 'ধরন', 'ইস্যুকারী', 'তারিখ', 'ভেরিফিকেশন কোড', 'অবস্থা', 'প্রিন্ট']}>
              {list.map((c) => (
                <tr key={c.id}>
                  <Td className="num text-xs font-semibold">{c.serialNumber}</Td>
                  <Td>{c.certificateTypeLabel || c.certificateType}</Td>
                  <Td className="text-xs">{c.issuedBy || '—'}</Td>
                  <Td className="num text-xs">{formatDate(c.issueDate)}</Td>
                  <Td className="num text-xs">{c.verificationCode}</Td>
                  <Td>
                    <Badge tone={c.revoked ? 'red' : 'green'}>{c.revoked ? 'বাতিল' : 'বৈধ'}</Badge>
                  </Td>
                  <Td>
                    <Link
                      to={`/documents/certificates/${c.id}`}
                      className="rounded border border-hairline bg-subtle px-2.5 py-1 text-xs font-medium text-primary hover:bg-strong"
                    >
                      প্রিন্ট
                    </Link>
                  </Td>
                </tr>
              ))}
            </Table>
          )}
        </LoadState>
      </Card>
    </div>
  )
}

export default function StudentDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { data, error, loading, reload } = useQuery(`/api/students/${id}`)
  const portalRes = useQuery(`/api/students/${id}/portal-account`)
  const [tab, setTab] = useState('overview')
  const [modal, setModal] = useState(null)
  const [actionError, setActionError] = useState('')
  const [portalBusy, setPortalBusy] = useState(false)
  const [portalErr, setPortalErr] = useState('')
  const [creds, setCreds] = useState(null)
  const [copied, setCopied] = useState(false)

  function close() {
    setModal(null)
  }

  function done() {
    setModal(null)
    reload()
  }

  async function run(action) {
    setActionError('')
    try {
      await action()
      reload()
    } catch (err) {
      setActionError(err.message)
    }
  }

  async function saveEdit(values) {
    await api(`/api/students/${id}`, { method: 'PUT', body: blankToNull(values) })
    done()
  }

  async function deleteStudent() {
    await api(`/api/students/${id}`, { method: 'DELETE' })
    navigate('/students')
  }

  async function unlink() {
    await api(`/api/students/${id}/guardians/${modal.link.guardianId}`, { method: 'DELETE' })
    done()
  }

  async function createStudentPortal() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      const res = await api(`/api/students/${id}/portal-account`, { method: 'POST', body: {} })
      const revealed = await api(`/api/students/portal-credentials/${res.revealToken}`, { method: 'POST' })
      setCopied(false)
      setCreds({ ...res, temporaryPassword: revealed.temporaryPassword })
      portalRes.reload()
    } catch (err) {
      setPortalErr(err.message || 'পোর্টাল অ্যাকাউন্ট তৈরি করা যায়নি')
    } finally {
      setPortalBusy(false)
    }
  }

  async function resetStudentPortalPassword() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      const res = await api(`/api/students/${id}/portal-account/reset-password`, { method: 'POST' })
      const revealed = await api(`/api/students/portal-credentials/${res.revealToken}`, { method: 'POST' })
      setCopied(false)
      setCreds({ ...res, temporaryPassword: revealed.temporaryPassword })
    } catch (err) {
      setPortalErr(err.message || 'পাসওয়ার্ড রিসেট করা যায়নি')
    } finally {
      setPortalBusy(false)
    }
  }

  async function toggleStudentPortal() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      await api(`/api/students/${id}/portal-account/toggle-status`, { method: 'POST' })
      portalRes.reload()
    } catch (err) {
      setPortalErr(err.message || 'অবস্থা পরিবর্তন করা যায়নি')
    } finally {
      setPortalBusy(false)
    }
  }

  async function copyPassword() {
    if (!creds?.temporaryPassword) return
    try {
      await navigator.clipboard.writeText(creds.temporaryPassword)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  const student = data?.student
  const status = student ? studentStatusInfo(student.status) : null
  const activeEnrollment = (data?.enrollments ?? []).find((e) => e.status === 'ACTIVE') ?? data?.enrollments?.[0]
  const primaryGuardian = (data?.guardians ?? []).find((g) => g.primary) ?? data?.guardians?.[0]
  const studentPortal = portalRes.data?.userId ? portalRes.data : null
  const activeTabLabel = TABS.find(([k]) => k === tab)?.[1] ?? 'সারসংক্ষেপ'

  return (
    <>
      <nav className="mb-4 flex flex-wrap items-center gap-2 text-xs text-muted" aria-label="Breadcrumb">
        <Link to="/students" className="hover:text-primary hover:underline underline-offset-4 transition-colors">
          শিক্ষার্থী তালিকা
        </Link>
        {student && (
          <>
            <span className="num">/</span>
            <span className="text-primary font-medium">{student.fullName}</span>
            <span className="num">/</span>
            <span className="text-primary font-medium">{activeTabLabel}</span>
          </>
        )}
      </nav>

      <LoadState loading={loading} error={error}>
        {data && (
          <>
            <PageHeader
              title={student.fullName}
              subtitle={`আইডি: ${student.studentCode}${student.fullNameEn ? ` · ${student.fullNameEn}` : ''}`}
              action={
                <div className="flex flex-wrap gap-2">
                  <Button
                    variant="secondary"
                    onClick={() => navigate(`/documents/id-cards?studentId=${student.id}`)}
                  >
                    আইডি কার্ড
                  </Button>
                  <Button variant="secondary" onClick={() => setModal({ type: 'edit' })}>
                    সম্পাদনা
                  </Button>
                  <Button variant="secondary" onClick={() => setModal({ type: 'status' })}>
                    অবস্থা বদলান
                  </Button>
                  <Button variant="danger" onClick={() => setModal({ type: 'delete' })}>
                    মুছুন
                  </Button>
                </div>
              }
            />

            {actionError && (
              <div className="mb-4">
                <Alert>{actionError}</Alert>
              </div>
            )}

            {/* 2x4 Metadata Summary Panel (Oneleet pattern) */}
            <div className="mb-6 bg-subtle border border-hairline rounded-xl p-5 grid grid-cols-2 lg:grid-cols-4 gap-x-6 gap-y-5">
              <div>
                <div className="text-[11px] font-semibold text-muted">শিক্ষার্থী আইডি</div>
                <div className="num text-sm font-semibold text-primary mt-1">{student.studentCode}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">শ্রেণি ও শাখা</div>
                <div className="text-sm font-semibold text-primary mt-1">
                  {activeEnrollment ? `${activeEnrollment.className} (${activeEnrollment.sectionName})` : 'ভর্তি নেই'}
                </div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">রোল নম্বর</div>
                <div className="num text-sm font-semibold text-primary mt-1">
                  {activeEnrollment?.rollNumber ?? '—'}
                </div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">ভর্তির তারিখ</div>
                <div className="num text-sm font-semibold text-primary mt-1">
                  {formatDateOrDash(student.admissionDate)}
                </div>
              </div>

              <div>
                <div className="text-[11px] font-semibold text-muted">অবস্থা</div>
                <div className="mt-1">
                  <Badge tone={status.tone}>{status.label}</Badge>
                </div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">পিতার নাম</div>
                <div className="text-sm font-semibold text-primary mt-1">{student.fatherName || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">অভিভাবকের মোবাইল</div>
                <div className="num text-sm font-semibold text-primary mt-1">
                  {primaryGuardian?.phone || student.phone || '—'}
                </div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">রক্তের গ্রুপ</div>
                <div className="num text-sm font-semibold text-primary mt-1">{student.bloodGroup || '—'}</div>
              </div>
            </div>

            {/* ৩৬০-ডিগ্রি Underline ট্যাব নেভিগেশন */}
            <div className="mb-6 flex flex-wrap items-center gap-6 border-b border-hairline" role="tablist">
              {TABS.map(([key, label]) => (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  aria-selected={tab === key}
                  onClick={() => setTab(key)}
                  className={`u-tab ${tab === key ? 'active' : ''}`}
                >
                  <span>{label}</span>
                </button>
              ))}
            </div>

            {tab === 'overview' && (
              <div className="space-y-6">
                <Card className="p-5">
                  <div className="flex flex-col gap-6 sm:flex-row">
                    <PhotoCard student={student} />
                    <dl className="flex-1 divide-y divide-[var(--border-hairline)]">
                      <InfoRow label="অবস্থা">
                        <Badge tone={status.tone}>{status.label}</Badge>
                      </InfoRow>
                      <InfoRow label="জন্মতারিখ">{formatDate(student.dateOfBirth)}</InfoRow>
                      <InfoRow label="লিঙ্গ">{genderLabel(student.gender)}</InfoRow>
                      <InfoRow label="ধর্ম / রক্তের গ্রুপ">
                        {student.religion || '—'} / {student.bloodGroup || '—'}
                      </InfoRow>
                      <InfoRow label="জন্ম নিবন্ধন নম্বর">{student.birthRegNo || '—'}</InfoRow>
                      <InfoRow label="ফোন">{student.phone ?? '—'}</InfoRow>
                      <InfoRow label="পিতা / মাতা">
                        {student.fatherName || '—'} / {student.motherName || '—'}
                      </InfoRow>
                      <InfoRow label="ঠিকানা">{student.address ?? '—'}</InfoRow>
                      <InfoRow label="ভর্তির তারিখ">{formatDateOrDash(student.admissionDate)}</InfoRow>
                      {student.previousSchool && (
                        <InfoRow label="পূর্ববর্তী প্রতিষ্ঠান">{student.previousSchool}</InfoRow>
                      )}
                    </dl>
                  </div>
                </Card>

                {/* শিক্ষার্থীর নিজের পোর্টাল */}
                <Card className="space-y-3 p-5">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <h2 className="text-base font-bold text-primary">শিক্ষার্থী পোর্টাল অ্যাক্সেস</h2>
                      <p className="text-xs text-muted">
                        শিক্ষার্থী নিজে লগইন করে হাজিরা, প্রকাশিত ফলাফল, বকেয়া ফি, ক্লাস ও পরীক্ষার রুটিন দেখতে পারবে।
                      </p>
                    </div>
                    {studentPortal ? (
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge tone={studentPortal.status === 'ACTIVE' ? 'green' : 'red'}>
                          {studentPortal.status === 'ACTIVE' ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                        </Badge>
                        <Button size="sm" variant="secondary" disabled={portalBusy} onClick={resetStudentPortalPassword}>
                          পাসওয়ার্ড রিসেট
                        </Button>
                        <Button size="sm" variant="secondary" disabled={portalBusy} onClick={toggleStudentPortal}>
                          {studentPortal.status === 'ACTIVE' ? 'নিষ্ক্রিয় করুন' : 'সক্রিয় করুন'}
                        </Button>
                      </div>
                    ) : (
                      <Button size="sm" disabled={portalBusy} onClick={createStudentPortal}>
                        {portalBusy ? 'তৈরি হচ্ছে...' : 'পোর্টাল অ্যাকাউন্ট তৈরি করুন'}
                      </Button>
                    )}
                  </div>
                  {studentPortal && (
                    <p className="text-xs text-muted">
                      ইউজারনেম: <strong className="num text-primary">{studentPortal.username}</strong>
                    </p>
                  )}
                  {portalErr && <Alert tone="red">{portalErr}</Alert>}
                </Card>

                {/* অভিভাবক */}
                <section>
                  <div className="mb-3 flex items-center justify-between">
                    <h2 className="text-lg font-semibold text-[var(--ink-primary)]">অভিভাবক</h2>
                    <Button size="sm" onClick={() => setModal({ type: 'link' })}>
                      অভিভাবক যোগ করুন
                    </Button>
                  </div>
                  <Card>
                    {data.guardians.length === 0 ? (
                      <EmptyState>কোনো অভিভাবক যুক্ত নেই।</EmptyState>
                    ) : (
                      <Table headers={['নাম', 'ফোন', 'সম্পর্ক', '', 'কাজ']}>
                        {data.guardians.map((link) => (
                          <tr key={link.guardianId}>
                            <Td className="font-medium text-[var(--ink-primary)]">{link.fullName}</Td>
                            <Td className="font-mono num">{link.phone}</Td>
                            <Td>{relationLabel(link.relation)}</Td>
                            <Td>{link.primary && <Badge tone="green">প্রধান</Badge>}</Td>
                            <Td>
                              <div className="flex flex-wrap gap-2">
                                {!link.primary && (
                                  <Button
                                    variant="secondary"
                                    size="sm"
                                    onClick={() =>
                                      run(() =>
                                        api(`/api/students/${id}/guardians/${link.guardianId}/primary`, {
                                          method: 'POST',
                                        }),
                                      )
                                    }
                                  >
                                    প্রধান করুন
                                  </Button>
                                )}
                                <Button variant="ghost" size="sm" onClick={() => setModal({ type: 'unlink', link })}>
                                  সরান
                                </Button>
                              </div>
                            </Td>
                          </tr>
                        ))}
                      </Table>
                    )}
                  </Card>
                </section>

                {/* ভর্তির ইতিহাস */}
                <section>
                  <div className="mb-3 flex items-center justify-between">
                    <h2 className="text-lg font-semibold text-[var(--ink-primary)]">ভর্তির ইতিহাস</h2>
                    <Button size="sm" onClick={() => setModal({ type: 'enroll' })}>
                      নতুন ভর্তি
                    </Button>
                  </div>
                  <Card>
                    {data.enrollments.length === 0 ? (
                      <EmptyState>এখনো কোনো ক্লাসে ভর্তি করানো হয়নি।</EmptyState>
                    ) : (
                      <Table headers={['সেশন', 'ক্লাস / সেকশন', 'রোল', 'অবস্থা', 'সময়কাল', 'কাজ']}>
                        {data.enrollments.map((e) => {
                          const info = enrollmentStatusInfo(e.status)
                          return (
                            <tr key={e.id}>
                              <Td className="font-medium text-[var(--ink-primary)]">{e.sessionName}</Td>
                              <Td>
                                {e.className} / {e.sectionName}
                              </Td>
                              <Td className="num">{e.rollNumber}</Td>
                              <Td>
                                <Badge tone={info.tone}>{info.label}</Badge>
                              </Td>
                              <Td className="text-xs num">
                                {formatDate(e.startDate)}
                                {e.endDate ? ` থেকে ${formatDate(e.endDate)}` : ' থেকে চলছে'}
                              </Td>
                              <Td>
                                {e.status === 'ACTIVE' && (
                                  <div className="flex flex-wrap gap-2">
                                    <Button
                                      variant="secondary"
                                      size="sm"
                                      onClick={() => setModal({ type: 'transfer', enrollment: e })}
                                    >
                                      বদলি
                                    </Button>
                                    <Button
                                      variant="ghost"
                                      size="sm"
                                      onClick={() => setModal({ type: 'withdraw', enrollment: e })}
                                    >
                                      ছাড়পত্র
                                    </Button>
                                  </div>
                                )}
                              </Td>
                            </tr>
                          )
                        })}
                      </Table>
                    )}
                  </Card>
                </section>
              </div>
            )}

            {tab === 'attendance' && <StudentAttendanceTab enrollments={data.enrollments} />}
            {tab === 'fees' && <StudentFeesTab studentId={student.id} />}
            {tab === 'results' && <StudentResultsCard studentId={student.id} />}
            {tab === 'certificates' && <StudentCertificatesTab student={student} />}

            {/* মডালসমূহ */}
            {modal?.type === 'edit' && (
              <Modal title="শিক্ষার্থীর তথ্য সম্পাদনা" onClose={close}>
                <EntityForm
                  fields={STUDENT_FIELDS}
                  initial={student}
                  submitLabel="সংরক্ষণ করুন"
                  onSubmit={saveEdit}
                  onCancel={close}
                />
              </Modal>
            )}
            {modal?.type === 'status' && <StatusModal student={student} onDone={done} onClose={close} />}
            {modal?.type === 'delete' && (
              <ConfirmModal
                title="শিক্ষার্থী মুছুন"
                message={`${student.fullName} (${student.studentCode}) কে মুছবেন? পরে "মোছা শিক্ষার্থী" পাতা থেকে ফিরিয়ে আনা যাবে। চলমান ভর্তি থাকলে আগে ছাড়পত্র দিতে হবে।`}
                confirmLabel="মুছুন"
                danger
                onConfirm={deleteStudent}
                onClose={close}
              />
            )}
            {modal?.type === 'link' && <LinkGuardianModal studentId={student.id} onDone={done} onClose={close} />}
            {modal?.type === 'unlink' && (
              <ConfirmModal
                title="অভিভাবক সরান"
                message={`${modal.link.fullName} কে এই শিক্ষার্থীর অভিভাবকের তালিকা থেকে সরাবেন? (শেষ অভিভাবক বা প্রধান অভিভাবককে সরানো যায় না)`}
                confirmLabel="সরান"
                danger
                onConfirm={unlink}
                onClose={close}
              />
            )}
            {modal?.type === 'enroll' && <EnrollModal studentId={student.id} onDone={done} onClose={close} />}
            {modal?.type === 'transfer' && (
              <TransferModal enrollment={modal.enrollment} onDone={done} onClose={close} />
            )}
            {modal?.type === 'withdraw' && (
              <WithdrawModal enrollment={modal.enrollment} onDone={done} onClose={close} />
            )}
            {creds && (
              <Modal title="শিক্ষার্থী পোর্টাল লগইন তথ্য" onClose={() => setCreds(null)} dismissible={false}>
                <div className="space-y-4">
                  <Alert type="info">
                    এই অস্থায়ী পাসওয়ার্ডটি শুধু একবারই দেখা যাবে। শিক্ষার্থীকে দিন; প্রথম লগইনেই পাসওয়ার্ড পরিবর্তন করতে হবে।
                  </Alert>
                  <div>
                    <p className="text-sm text-muted">
                      ইউজারনেম: <strong className="num text-primary">{creds.username}</strong>
                    </p>
                    <p className="mt-2 select-all rounded-lg border border-hairline bg-subtle px-4 py-3 text-center font-mono text-lg tracking-wider text-primary">
                      {creds.temporaryPassword}
                    </p>
                  </div>
                  <div className="flex justify-end gap-2">
                    <Button variant="secondary" onClick={copyPassword}>
                      {copied ? 'কপি হয়েছে ✓' : 'কপি করুন'}
                    </Button>
                    <Button onClick={() => setCreds(null)}>বন্ধ করুন</Button>
                  </div>
                </div>
              </Modal>
            )}
          </>
        )}
      </LoadState>
    </>
  )
}
