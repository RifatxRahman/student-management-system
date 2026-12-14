import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api/client.js'
import GuardianFormModal from '../components/GuardianFormModal.jsx'
import { Alert, Badge, Button, Card, EmptyState, LoadState, Modal, PageHeader, Table, Td } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { formatInstantDate, relationLabel } from '../utils/format.js'

export default function GuardianDetailPage() {
  const { id } = useParams()
  const { data, error, loading, reload } = useQuery(`/api/guardians/${id}`)
  const [editOpen, setEditOpen] = useState(false)
  const [smsOpen, setSmsOpen] = useState(false)
  const [smsMsg, setSmsMsg] = useState('')
  const [smsBusy, setSmsBusy] = useState(false)
  const [smsErr, setSmsErr] = useState('')
  const [portalBusy, setPortalBusy] = useState(false)
  const [portalErr, setPortalErr] = useState('')
  const [creds, setCreds] = useState(null)
  const [copied, setCopied] = useState(false)

  const g = data?.guardian
  const children = data?.children ?? []
  const logs = data?.communications ?? []
  const portal = data?.portalAccount ?? null

  async function sendSms(e) {
    e.preventDefault()
    if (!smsMsg.trim()) return
    setSmsBusy(true)
    setSmsErr('')
    try {
      await api(`/api/guardians/${id}/send-sms`, {
        method: 'POST',
        body: { message: smsMsg.trim() },
      })
      setSmsMsg('')
      setSmsOpen(false)
      reload()
    } catch (err) {
      setSmsErr(err.message || 'SMS পাঠানো যায়নি')
    } finally {
      setSmsBusy(false)
    }
  }

  async function createPortal() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      const res = await api(`/api/guardians/${id}/portal-account`, {
        method: 'POST',
        body: {},
      })
      // SEC-10: response-এ পাসওয়ার্ড নেই; one-time token দিয়ে একবার দেখানো হয়
      const revealed = await api(`/api/guardians/portal-credentials/${res.revealToken}`, { method: 'POST' })
      setCopied(false)
      setCreds({ ...res, temporaryPassword: revealed.temporaryPassword })
      reload()
    } catch (err) {
      setPortalErr(err.message || 'পোর্টাল অ্যাকাউন্ট তৈরি করা যায়নি')
    } finally {
      setPortalBusy(false)
    }
  }

  async function resetPortalPassword() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      const res = await api(`/api/guardians/${id}/portal-account/reset-password`, {
        method: 'POST',
      })
      // SEC-10: response-এ পাসওয়ার্ড নেই; one-time token দিয়ে একবার দেখানো হয়
      const revealed = await api(`/api/guardians/portal-credentials/${res.revealToken}`, { method: 'POST' })
      setCopied(false)
      setCreds({ ...res, temporaryPassword: revealed.temporaryPassword })
    } catch (err) {
      setPortalErr(err.message || 'পাসওয়ার্ড রিসেট করা যায়নি')
    } finally {
      setPortalBusy(false)
    }
  }

  async function togglePortalStatus() {
    setPortalBusy(true)
    setPortalErr('')
    try {
      await api(`/api/guardians/${id}/portal-account/toggle-status`, {
        method: 'POST',
      })
      reload()
    } catch (err) {
      setPortalErr(err.message || 'অবস্থা পরিবর্তন করা যায়নি')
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

  return (
    <>
      <nav className="mb-4 flex flex-wrap items-center gap-2 text-xs text-muted" aria-label="Breadcrumb">
        <Link to="/guardians" className="hover:text-primary hover:underline underline-offset-4 transition-colors">
          অভিভাবক তালিকা
        </Link>
        {g && (
          <>
            <span className="num">/</span>
            <span className="text-primary font-medium">{g.fullName}</span>
          </>
        )}
      </nav>

      <LoadState loading={loading} error={error}>
        {g && (
          <div className="space-y-6">
            <PageHeader
              title={g.fullName}
              subtitle={`মোবাইল: ${g.phone}${g.occupation ? ` · ${g.occupation}` : ''}`}
              action={
                <div className="flex flex-wrap gap-2">
                  <Button variant="secondary" onClick={() => setSmsOpen(true)}>
                    SMS পাঠান
                  </Button>
                  <Button onClick={() => setEditOpen(true)}>সম্পাদনা</Button>
                </div>
              }
            />

            {/* 2x4 Metadata Summary Panel (Oneleet pattern) */}
            <div className="bg-subtle border border-hairline rounded-xl p-5 grid grid-cols-2 lg:grid-cols-4 gap-x-6 gap-y-5">
              <div>
                <div className="text-[11px] font-semibold text-muted">প্রাইমারি মোবাইল</div>
                <div className="num text-sm font-semibold text-primary mt-1">{g.phone}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">বিকল্প মোবাইল</div>
                <div className="num text-sm font-semibold text-primary mt-1">{g.altPhone || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">এনআইডি (NID)</div>
                <div className="num text-sm font-semibold text-primary mt-1">{g.nid || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">পেশা</div>
                <div className="text-sm font-semibold text-primary mt-1">{g.occupation || '—'}</div>
              </div>

              <div>
                <div className="text-[11px] font-semibold text-muted">ইংরেজি নাম</div>
                <div className="text-sm font-semibold text-primary mt-1">{g.fullNameEn || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">ইমেইল</div>
                <div className="text-sm font-semibold text-primary mt-1">{g.email || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">বর্তমান ঠিকানা</div>
                <div className="text-sm font-semibold text-primary mt-1">{g.address || '—'}</div>
              </div>
              <div>
                <div className="text-[11px] font-semibold text-muted">স্থায়ী ঠিকানা</div>
                <div className="text-sm font-semibold text-primary mt-1">{g.permanentAddress || '—'}</div>
              </div>
            </div>

            {/* পোর্টাল অ্যাক্সেস */}
            <Card className="p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="text-base font-bold text-primary">প্যারেন্ট পোর্টাল অ্যাক্সেস</h2>
                  <p className="text-xs text-muted">
                    অভিভাবক লগইন করে সন্তানের হাজিরা, প্রকাশিত ফলাফল ও বকেয়া ফি দেখতে পারবেন।
                  </p>
                </div>
                {portal ? (
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={portal.status === 'ACTIVE' ? 'green' : 'red'}>
                      {portal.status === 'ACTIVE' ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                    </Badge>
                    <Button size="sm" variant="secondary" disabled={portalBusy} onClick={resetPortalPassword}>
                      পাসওয়ার্ড রিসেট
                    </Button>
                    <Button size="sm" variant="secondary" disabled={portalBusy} onClick={togglePortalStatus}>
                      {portal.status === 'ACTIVE' ? 'নিষ্ক্রিয় করুন' : 'সক্রিয় করুন'}
                    </Button>
                  </div>
                ) : (
                  <Button size="sm" disabled={portalBusy} onClick={createPortal}>
                    {portalBusy ? 'তৈরি হচ্ছে...' : 'পোর্টাল অ্যাকাউন্ট তৈরি করুন'}
                  </Button>
                )}
              </div>
              {portal && (
                <p className="text-xs text-muted">
                  ইউজারনেম: <strong className="num text-primary">{portal.username}</strong>
                </p>
              )}
              {portalErr && <Alert tone="red">{portalErr}</Alert>}
            </Card>

            {/* সন্তানদের তালিকা */}
            <section className="space-y-3">
              <h2 className="text-base font-bold text-primary">
                অধীনস্থ শিক্ষার্থী ({children.length} জন)
              </h2>
              {children.length === 0 ? (
                <Card className="p-5">
                  <EmptyState>এই অভিভাবকের সাথে এখনো কোনো শিক্ষার্থী যুক্ত নেই।</EmptyState>
                </Card>
              ) : (
                <div className="grid gap-4 sm:grid-cols-2">
                  {children.map((ch) => (
                    <Card key={ch.studentId} className="p-4 space-y-2">
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <Link
                            to={`/students/${ch.studentId}`}
                            className="text-base font-bold text-primary hover:underline"
                          >
                            {ch.fullName}
                          </Link>
                          <p className="text-xs text-muted num">
                            ID: {ch.studentCode} · {relationLabel(ch.relation)}
                          </p>
                        </div>
                        <div className="flex flex-wrap gap-1">
                          {ch.primary && <Badge tone="green">প্রধান SMS</Badge>}
                          {ch.emergency && <Badge tone="amber">জরুরি যোগাযোগ</Badge>}
                        </div>
                      </div>
                      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-hairline pt-2 text-xs">
                        <span>
                          শ্রেণি:{' '}
                          <strong>
                            {ch.className ? `${ch.className} (${ch.sectionName})` : 'ভর্তি নেই'}
                          </strong>
                          {ch.rollNumber != null && (
                            <span className="num"> · রোল {ch.rollNumber}</span>
                          )}
                        </span>
                        <span className="num font-semibold">
                          বকেয়া: ৳ {Number(ch.outstandingDue || 0).toLocaleString('en-US')}
                        </span>
                      </div>
                    </Card>
                  ))}
                </div>
              )}
            </section>

            {/* Communication Log */}
            <section className="space-y-3">
              <h2 className="text-base font-bold text-primary">যোগাযোগের ইতিহাস (SMS Log)</h2>
              <Card>
                {logs.length === 0 ? (
                  <EmptyState>এই অভিভাবককে এখনো কোনো SMS পাঠানো হয়নি।</EmptyState>
                ) : (
                  <Table headers={['তারিখ', 'শিক্ষার্থী', 'ধরন', 'বার্তা', 'অবস্থা']}>
                    {logs.map((l) => (
                      <tr key={l.id}>
                        <Td className="num text-xs">{formatInstantDate(l.createdAt)}</Td>
                        <Td className="text-xs font-medium">{l.studentName || '—'}</Td>
                        <Td className="text-xs">{l.typeLabel}</Td>
                        <Td className="text-xs max-w-md">{l.message}</Td>
                        <Td>
                          <Badge
                            tone={l.status === 'SENT' ? 'green' : l.status === 'FAILED' ? 'red' : 'amber'}
                          >
                            {l.status}
                          </Badge>
                        </Td>
                      </tr>
                    ))}
                  </Table>
                )}
              </Card>
            </section>
          </div>
        )}
      </LoadState>

      {editOpen && g && (
        <GuardianFormModal
          guardian={g}
          onSaved={() => {
            setEditOpen(false)
            reload()
          }}
          onClose={() => setEditOpen(false)}
        />
      )}

      {smsOpen && g && (
        <Modal title={`${g.fullName}-কে SMS পাঠান`} onClose={() => setSmsOpen(false)}>
          <form onSubmit={sendSms} className="space-y-4">
            <p className="text-xs text-muted">
              প্রাপক নম্বর: <strong className="num text-primary">{g.phone}</strong>
            </p>
            <div>
              <label className="block text-xs font-semibold text-primary mb-1">বার্তা</label>
              <textarea
                rows={4}
                required
                maxLength={500}
                value={smsMsg}
                onChange={(e) => setSmsMsg(e.target.value)}
                placeholder="প্রয়োজনীয় বার্তা লিখুন..."
                className="w-full rounded-xl border border-hairline bg-subtle p-3 text-sm text-primary outline-none focus-ring"
              />
            </div>
            {smsErr && <Alert tone="red">{smsErr}</Alert>}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="secondary" onClick={() => setSmsOpen(false)}>
                বাতিল
              </Button>
              <Button type="submit" disabled={smsBusy}>
                {smsBusy ? 'পাঠানো হচ্ছে...' : 'SMS পাঠান'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {creds && (
        <Modal title="অভিভাবক পোর্টাল লগইন তথ্য" onClose={() => setCreds(null)} dismissible={false}>
          <div className="space-y-4">
            <Alert type="info">
              এই অস্থায়ী পাসওয়ার্ডটি শুধু একবারই দেখা যাবে। অভিভাবককে দিন; প্রথম লগইনেই পাসওয়ার্ড পরিবর্তন করতে হবে।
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
                {copied ? 'কপি হয়েছে ✓' : 'কপি করুন'}
              </Button>
              <Button onClick={() => setCreds(null)}>বন্ধ করুন</Button>
            </div>
          </div>
        </Modal>
      )}
    </>
  )
}
