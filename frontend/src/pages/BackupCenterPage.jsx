import { useState } from 'react'
import { apiBlob, apiUpload } from '../api/client.js'
import { Alert, Badge, Button, Card, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { saveBlob } from '../utils/download.js'

const TABLE_LABELS = {
  institutions: 'প্রতিষ্ঠান / ব্রাঞ্চ',
  documentTemplates: 'ডকুমেন্ট টেমপ্লেট',
  sessions: 'শিক্ষাবর্ষ (সেশন)',
  classes: 'শ্রেণি',
  sections: 'সেকশন',
  subjects: 'বিষয়',
  students: 'শিক্ষার্থী',
  teachers: 'শিক্ষক',
  guardians: 'অভিভাবক',
  enrollments: 'ভর্তি (Enrollment)',
  exams: 'পরীক্ষা',
  feeHeads: 'ফি খাত',
  invoices: 'ইনভয়েস',
  issuedCertificates: 'ইস্যুকৃত সার্টিফিকেট',
}

function formatBytes(bytes) {
  if (!bytes) return '0 B'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

export default function BackupCenterPage() {
  const summary = useQuery('/api/admin/backup/summary')
  const scheduled = useQuery('/api/admin/backup/status')
  const [downloading, setDownloading] = useState(false)
  const [downloadErr, setDownloadErr] = useState('')

  const [fullLoading, setFullLoading] = useState(false)
  const [fullErr, setFullErr] = useState('')

  const [restoreFile, setRestoreFile] = useState(null)
  const [restoreResult, setRestoreResult] = useState(null)
  const [restoreErr, setRestoreErr] = useState('')
  const [restoring, setRestoring] = useState(false)

  const [verifying, setVerifying] = useState(false)
  const [verifyResult, setVerifyResult] = useState(null)
  const [verifyErr, setVerifyErr] = useState('')

  async function handleDownload() {
    setDownloading(true)
    setDownloadErr('')
    try {
      const blob = await apiBlob('/api/admin/backup/export')
      saveBlob(blob, `sms-partial-export-${new Date().toISOString().slice(0, 10)}.zip`)
    } catch (err) {
      setDownloadErr(err.message || 'ব্যাকআপ ডাউনলোড করা যায়নি')
    } finally {
      setDownloading(false)
    }
  }

  async function handleFullDownload() {
    setFullLoading(true)
    setFullErr('')
    try {
      const blob = await apiBlob('/api/admin/backup/full')
      saveBlob(blob, `sms-full-${new Date().toISOString().slice(0, 10)}.sql`)
    } catch (err) {
      setFullErr(err.message || 'পূর্ণ ব্যাকআপ ডাউনলোড করা যায়নি')
    } finally {
      setFullLoading(false)
    }
  }

  async function runRestore(file, dryRun) {
    setRestoring(true)
    setRestoreErr('')
    setRestoreResult(null)
    try {
      const fd = new FormData()
      fd.append('file', file)
      const res = await apiUpload(`/api/admin/backup/restore?dryRun=${dryRun}`, fd)
      setRestoreResult(res)
    } catch (err) {
      setRestoreErr(err.message || 'রিস্টোর অনুরোধ ব্যর্থ হয়েছে')
    } finally {
      setRestoring(false)
    }
  }

  async function handleRestorePick(e) {
    const file = e.target.files?.[0]
    if (!file) return
    setRestoreFile(file)
    await runRestore(file, true)
    e.target.value = ''
  }

  async function handleRestoreConfirm() {
    if (!restoreFile) return
    const ok = window.confirm(
      'সতর্কতা: বর্তমান সব ডেটা মুছে ফেলে ফাইল থেকে ফিরিয়ে আনা হবে।\nআগে বর্তমান অবস্থার safety copy নেওয়া হবে।\n\nচালিয়ে যাবেন?'
    )
    if (!ok) return
    await runRestore(restoreFile, false)
  }

  async function handleVerify(e) {
    const file = e.target.files?.[0]
    if (!file) return
    setVerifying(true)
    setVerifyErr('')
    setVerifyResult(null)
    try {
      const fd = new FormData()
      fd.append('file', file)
      const res = await apiUpload('/api/admin/backup/verify', fd)
      setVerifyResult(res)
    } catch (err) {
      setVerifyErr(err.message || 'ব্যাকআপ ফাইল যাচাই করা যায়নি')
    } finally {
      setVerifying(false)
      e.target.value = ''
    }
  }

  const d = summary.data

  return (
    <div className="space-y-6">
      <PageHeader
        title="ব্যাকআপ ও রিস্টোর সেন্টার"
        subtitle="সব table-সহ পূর্ণ .SQL ব্যাকআপ নিন, পুরনো ব্যাকআপ থেকে রিস্টোর করুন"
        action={
          <div className="flex flex-wrap gap-2">
            <Button onClick={handleFullDownload} disabled={fullLoading}>
              {fullLoading ? 'SQL তৈরি হচ্ছে...' : 'পূর্ণ ব্যাকআপ (.SQL)'}
            </Button>
            <Button variant="secondary" onClick={handleDownload} disabled={downloading}>
              {downloading ? 'তৈরি হচ্ছে...' : 'আংশিক export (.ZIP)'}
            </Button>
          </div>
        }
      />

      <Card className="p-4 space-y-1">
        <p className="text-xs text-muted">শেষ স্বয়ংক্রিয় ব্যাকআপ (প্রতিদিন রাত ১:৩০, ঢাকা সময়)</p>
        {scheduled.data ? (
          scheduled.data.lastRunAt ? (
            <>
              <div className="flex flex-wrap items-center gap-2">
                <Badge tone={scheduled.data.success ? 'green' : 'red'}>
                  {scheduled.data.success ? 'সফল' : 'ব্যর্থ'}
                </Badge>
                <span className="text-sm font-semibold text-primary">
                  {new Date(scheduled.data.lastRunAt).toLocaleString('bn-BD')}
                </span>
              </div>
              <p className="text-[11px] text-muted break-all">
                {scheduled.data.success
                  ? `${scheduled.data.fileName} · ${formatBytes(scheduled.data.bytes)} · পুরনো মোছা: ${scheduled.data.removedFiles}`
                  : scheduled.data.message}
              </p>
            </>
          ) : (
            <p className="text-sm text-muted">{scheduled.data.message}</p>
          )
        ) : (
          <p className="text-sm text-muted">লোড হচ্ছে...</p>
        )}
      </Card>

      {scheduled.data?.lastRunAt && !scheduled.data.success && (
        <Alert type="error">
          শেষ স্বয়ংক্রিয় ব্যাকআপ ব্যর্থ হয়েছে — সার্ভারের লগ ও ডিস্কের জায়গা দেখুন।
        </Alert>
      )}

      {fullErr && <Alert type="error">{fullErr}</Alert>}
      {downloadErr && <Alert type="error">{downloadErr}</Alert>}

      <Alert type="info">
        .ZIP export শুধু মূল ১৪টি table ও ছবি নেয় — attendance, marks, fee payment, user, audit log এর মধ্যে থাকে না।
        ডেটা ফেরানোর জন্য সবসময় পূর্ণ .SQL ব্যাকআপ ব্যবহার করুন।
      </Alert>

      <LoadState loading={summary.loading} error={summary.error}>
        {d && (
          <>
            <div className="grid gap-4 sm:grid-cols-3">
              <Card className="p-4">
                <p className="text-xs text-muted">মোট শিক্ষার্থী ও শিক্ষক</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {(d.tableCounts.students ?? 0) + (d.tableCounts.teachers ?? 0)}
                </p>
                <p className="mt-1 text-[11px] text-muted">
                  শিক্ষার্থী {d.tableCounts.students ?? 0} · শিক্ষক {d.tableCounts.teachers ?? 0}
                </p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">ছবি ও লোগো ফাইল (Photo Storage)</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {d.photoFileCount} টি
                </p>
                <p className="mt-1 text-[11px] text-muted tabular-nums">
                  মোট সাইজ: {formatBytes(d.photoTotalBytes)}
                </p>
              </Card>
              <Card className="p-4">
                <p className="text-xs text-muted">পরীক্ষা, ইনভয়েস ও সার্টিফিকেট</p>
                <p className="mt-1 text-2xl font-bold font-display tabular-nums text-primary">
                  {(d.tableCounts.exams ?? 0) +
                    (d.tableCounts.invoices ?? 0) +
                    (d.tableCounts.issuedCertificates ?? 0)}
                </p>
                <p className="mt-1 text-[11px] text-muted">
                  ইনভয়েস {d.tableCounts.invoices ?? 0} · সার্টিফিকেট {d.tableCounts.issuedCertificates ?? 0}
                </p>
              </Card>
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              <Card className="p-5 space-y-3">
                <h2 className="text-sm font-bold text-primary">ডাটাবেস সারসংক্ষেপ</h2>
                <div className="grid grid-cols-2 gap-2 text-xs">
                  {Object.entries(d.tableCounts).map(([key, count]) => (
                    <div
                      key={key}
                      className="flex items-center justify-between rounded-lg border border-hairline bg-subtle px-3 py-2"
                    >
                      <span className="text-muted">{TABLE_LABELS[key] || key}</span>
                      <span className="font-mono font-bold tabular-nums text-primary">{count}</span>
                    </div>
                  ))}
                </div>
              </Card>

              <div className="space-y-4">
                <Card className="p-5 space-y-3">
                  <h2 className="text-sm font-bold text-primary">ব্যাকআপ ফাইল যাচাই (Verify .ZIP)</h2>
                  <p className="text-xs text-muted">
                    আগে ডাউনলোড করা কোনো <code className="font-mono">sms-backup-*.zip</code> ফাইল অক্ষত আছে কি না পরীক্ষা করুন।
                  </p>
                  <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-hairline bg-subtle px-4 py-2 text-xs font-semibold text-primary hover:bg-strong">
                    <input
                      type="file"
                      accept=".zip"
                      onChange={handleVerify}
                      disabled={verifying}
                      className="hidden"
                    />
                    <span>{verifying ? 'যাচাই চলছে...' : 'ব্যাকআপ .ZIP ফাইল বাছুন'}</span>
                  </label>

                  {verifyErr && <Alert type="error">{verifyErr}</Alert>}

                  {verifyResult && (
                    <div className="rounded-xl border border-hairline bg-subtle p-3 space-y-1.5 text-xs">
                      <div className="flex items-center gap-2">
                        <Badge tone={verifyResult.valid ? 'green' : 'red'}>
                          {verifyResult.valid ? 'বৈধ ব্যাকআপ' : 'ত্রুটিপূর্ণ'}
                        </Badge>
                        <span className="font-semibold text-primary">{verifyResult.message}</span>
                      </div>
                      <p className="text-muted tabular-nums">
                        মোট ফাইল: {verifyResult.totalEntries} · ডাটা JSON: {verifyResult.dataFiles} · ছবি:{' '}
                        {verifyResult.photoFiles}
                      </p>
                    </div>
                  )}
                </Card>

                <Card className="p-5 space-y-3">
                  <h2 className="text-sm font-bold text-primary">SQL ব্যাকআপ থেকে রিস্টোর</h2>
                  <p className="text-xs text-muted">
                    <code className="font-mono">sms-full-*.sql</code> ফাইল বেছে নিলে প্রথমে শুধু যাচাই (dry-run) হবে।
                    কিছুই বদলাবে না। তারপর আলাদা বাটনে আসল রিস্টোর চালু হবে।
                  </p>
                  <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-hairline bg-subtle px-4 py-2 text-xs font-semibold text-primary hover:bg-strong">
                    <input
                      type="file"
                      accept=".sql"
                      onChange={handleRestorePick}
                      disabled={restoring}
                      className="hidden"
                    />
                    <span>{restoring ? 'চলছে...' : 'SQL ব্যাকআপ ফাইল বাছুন (dry-run)'}</span>
                  </label>

                  {restoreErr && <Alert type="error">{restoreErr}</Alert>}

                  {restoreResult && (
                    <div className="rounded-xl border border-hairline bg-subtle p-3 space-y-1.5 text-xs">
                      <div className="flex items-center gap-2">
                        <Badge tone={restoreResult.valid ? 'green' : 'red'}>
                          {restoreResult.dryRun ? 'dry-run' : 'রিস্টোর হয়েছে'}
                        </Badge>
                        <span className="font-semibold text-primary">{restoreResult.message}</span>
                      </div>
                      <p className="text-muted tabular-nums">
                        table: {restoreResult.tableCount} · INSERT statement: {restoreResult.insertStatements}
                      </p>
                      {restoreResult.safetyCopy && (
                        <p className="text-muted">
                          safety copy: <code className="font-mono">{restoreResult.safetyCopy}</code>
                        </p>
                      )}
                    </div>
                  )}

                  {restoreResult?.valid && restoreResult.dryRun && (
                    <Button variant="danger" onClick={handleRestoreConfirm} disabled={restoring}>
                      {restoring ? 'রিস্টোর চলছে...' : 'আসল রিস্টোর চালু করুন'}
                    </Button>
                  )}
                </Card>
              </div>
            </div>
          </>
        )}
      </LoadState>
    </div>
  )
}
