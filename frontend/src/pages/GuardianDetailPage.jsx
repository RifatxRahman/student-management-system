import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api/client.js'
import GuardianFormModal from '../components/GuardianFormModal.jsx'
import { InfoRow } from '../components/extra.jsx'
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

  const g = data?.guardian
  const children = data?.children ?? []
  const logs = data?.communications ?? []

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

  return (
    <>
      <div className="mb-3">
        <Link to="/guardians" className="text-sm text-muted hover:text-primary transition-colors">
          ← সব অভিভাবক
        </Link>
      </div>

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

            {/* ব্যক্তিগত তথ্য */}
            <Card className="p-5">
              <h2 className="mb-3 text-base font-bold text-primary">ব্যক্তিগত তথ্য</h2>
              <dl className="divide-y divide-hairline">
                <InfoRow label="নাম (বাংলা / ইংরেজি)">
                  {g.fullName} {g.fullNameEn ? `(${g.fullNameEn})` : ''}
                </InfoRow>
                <InfoRow label="প্রাইমারি মোবাইল">
                  <span className="num font-semibold">{g.phone}</span>
                </InfoRow>
                <InfoRow label="বিকল্প মোবাইল">
                  <span className="num">{g.altPhone || '—'}</span>
                </InfoRow>
                <InfoRow label="এনআইডি (NID)">
                  <span className="num">{g.nid || '—'}</span>
                </InfoRow>
                <InfoRow label="পেশা">{g.occupation || '—'}</InfoRow>
                <InfoRow label="ইমেইল">{g.email || '—'}</InfoRow>
                <InfoRow label="বর্তমান ঠিকানা">{g.address || '—'}</InfoRow>
                <InfoRow label="স্থায়ী ঠিকানা">{g.permanentAddress || '—'}</InfoRow>
              </dl>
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
    </>
  )
}
