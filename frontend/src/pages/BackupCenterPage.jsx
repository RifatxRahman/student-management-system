import { useState } from 'react'
import { apiBlob, apiUpload } from '../api/client.js'
import { Alert, Badge, Button, Card, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'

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
  const [downloading, setDownloading] = useState(false)
  const [downloadErr, setDownloadErr] = useState('')

  const [verifying, setVerifying] = useState(false)
  const [verifyResult, setVerifyResult] = useState(null)
  const [verifyErr, setVerifyErr] = useState('')

  async function handleDownload() {
    setDownloading(true)
    setDownloadErr('')
    try {
      const blob = await apiBlob('/api/admin/backup/export')
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `sms-backup-${new Date().toISOString().slice(0, 10)}.zip`
      document.body.appendChild(a)
      a.click()
      a.remove()
      URL.revokeObjectURL(url)
    } catch (err) {
      setDownloadErr(err.message || 'ব্যাকআপ ডাউনলোড করা যায়নি')
    } finally {
      setDownloading(false)
    }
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
        subtitle="সিস্টেমের সকল তথ্য ও ছবি নিরাপদে .ZIP ফরম্যাটে ব্যাকআপ নিন এবং পূর্বের ব্যাকআপ যাচাই করুন"
        action={
          <Button onClick={handleDownload} disabled={downloading}>
            {downloading ? 'ব্যাকআপ তৈরি হচ্ছে...' : 'সম্পূর্ণ ব্যাকআপ ডাউনলোড (.ZIP)'}
          </Button>
        }
      />

      {downloadErr && <Alert tone="red">{downloadErr}</Alert>}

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

                  {verifyErr && <Alert tone="red">{verifyErr}</Alert>}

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

                <Card className="p-5 space-y-2">
                  <h2 className="text-sm font-bold text-primary">পূর্ণ MySQL ডাটাবেস ব্যাকআপ কমান্ড</h2>
                  <p className="text-xs text-muted">
                    সার্ভার থেকে পূর্ণ SQL ডাম্প নিতে টার্মিনালে নিচের কমান্ড ব্যবহার করুন:
                  </p>
                  <pre className="overflow-x-auto rounded-lg border border-hairline bg-subtle p-3 text-[11px] font-mono text-primary">
                    mysqldump -u root -p --single-transaction student_management &gt; sms_full_backup.sql
                  </pre>
                </Card>
              </div>
            </div>
          </>
        )}
      </LoadState>
    </div>
  )
}
