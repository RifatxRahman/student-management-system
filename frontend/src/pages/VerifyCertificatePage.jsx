import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Badge, Button, Card, LoadState, PageHeader, TextField } from '../components/ui.jsx'

export default function VerifyCertificatePage() {
  const { code } = useParams()
  const navigate = useNavigate()
  const [draftCode, setDraftCode] = useState(null)
  const [result, setResult] = useState({ code: null, data: null, error: null })

  const inputCode = draftCode ?? code ?? ''

  useEffect(() => {
    if (!code) return undefined
    let cancelled = false
    fetch(`/api/public/verify/${encodeURIComponent(code)}`)
      .then(async (res) => {
        if (!res.ok) {
          throw new Error('ভেরিফিকেশন তথ্য আনা যায়নি')
        }
        return res.json()
      })
      .then((data) => {
        if (!cancelled) setResult({ code, data, error: null })
      })
      .catch((error) => {
        if (!cancelled) setResult({ code, data: null, error })
      })
    return () => {
      cancelled = true
    }
  }, [code])

  function handleCheck(e) {
    e.preventDefault()
    if (!inputCode.trim()) return
    const normalized = inputCode.trim().toUpperCase()
    setDraftCode(null)
    navigate(`/verify/${encodeURIComponent(normalized)}`)
  }

  const current = result.code === code
  const loading = Boolean(code) && !current
  const error = current ? result.error : null
  const d = current ? result.data : null

  return (
    <div className="min-h-screen bg-canvas px-4 py-10 text-primary">
      <div className="mx-auto max-w-2xl space-y-6">
        <div className="flex items-center justify-between">
          <PageHeader
            title="সার্টিফিকেট ভেরিফিকেশন"
            subtitle="QR কোড বা ভেরিফিকেশন কোড দিয়ে ডকুমেন্টের সত্যতা যাচাই করুন"
          />
          <Link to="/login" className="text-xs font-medium text-muted hover:text-primary underline">
            লগইন পাতা
          </Link>
        </div>

        <Card className="p-5">
          <form onSubmit={handleCheck} className="flex flex-wrap items-end gap-3">
            <div className="flex-1 min-w-[200px]">
              <TextField
                label="ভেরিফিকেশন কোড (Verification Code)"
                hint="যেমন: VER-ABCD1234EF"
                value={inputCode}
                onChange={(e) => setDraftCode(e.target.value)}
                required
              />
            </div>
            <Button type="submit">যাচাই করুন</Button>
          </form>
        </Card>

        {code && (
          <LoadState loading={loading} error={error}>
            {d && (
              <Card className="p-6 space-y-4">
                {!d.found ? (
                  <div className="text-center py-6 space-y-2">
                    <Badge tone="red">অবৈধ কোড / পাওয়া যায়নি</Badge>
                    <p className="text-sm text-muted">
                      <strong>{code}</strong> কোডের কোনো সার্টিফিকেট আমাদের রেকর্ডভুক্ত নেই।
                    </p>
                  </div>
                ) : (
                  <>
                    <div className="flex flex-wrap items-center justify-between gap-2 border-b border-hairline pb-3">
                      <div>
                        <h2 className="text-lg font-bold text-primary font-display">{d.institutionName}</h2>
                        {d.institutionAddress && <p className="text-xs text-muted">{d.institutionAddress}</p>}
                      </div>
                      {d.valid ? (
                        <Badge tone="green">যাচাইকৃত ও বৈধ (Verified)</Badge>
                      ) : (
                        <Badge tone="red">বাতিলকৃত (Revoked)</Badge>
                      )}
                    </div>

                    {d.revoked && d.revokedReason && (
                      <p className="text-xs font-medium text-primary">বাতিলের কারণ: {d.revokedReason}</p>
                    )}

                    <div className="grid gap-3 sm:grid-cols-2 text-sm">
                      <div>
                        <span className="text-xs text-muted block">সার্টিফিকেটের ধরন</span>
                        <span className="font-semibold">{d.certificateTypeLabel}</span>
                      </div>
                      <div>
                        <span className="text-xs text-muted block">সিরিয়াল নম্বর ও তারিখ</span>
                        <span className="font-mono font-semibold tabular-nums">
                          {d.serialNumber} · {d.issueDate}
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted block">শিক্ষার্থীর নাম ও আইডি</span>
                        <span className="font-semibold">
                          {d.studentName} ({d.studentCode})
                        </span>
                      </div>
                      <div>
                        <span className="text-xs text-muted block">শ্রেণি ও রোল</span>
                        <span>
                          {d.className || '—'} {d.rollNumber != null ? `· রোল ${d.rollNumber}` : ''}
                        </span>
                      </div>
                      {d.examName && (
                        <div>
                          <span className="text-xs text-muted block">পরীক্ষা ও ফলাফল</span>
                          <span className="font-semibold">
                            {d.examName} — GPA {d.gpa} ({d.grade})
                          </span>
                        </div>
                      )}
                      <div>
                        <span className="text-xs text-muted block">বকেয়া অবস্থা</span>
                        <span>{d.duesCleared ? 'সকল বকেয়া পরিশোধিত' : 'বকেয়া রেকর্ড রয়েছে'}</span>
                      </div>
                    </div>
                  </>
                )}
              </Card>
            )}
          </LoadState>
        )}
      </div>
    </div>
  )
}
