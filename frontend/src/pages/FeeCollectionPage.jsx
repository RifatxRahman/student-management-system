import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, apiBlob } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { useInstitutionName } from '../hooks/useInstitution.js'
import { saveBlob } from '../utils/download.js'
import { BkashPaymentModal } from '../components/BkashPaymentModal.jsx'
import { FormActions, Pagination } from '../components/extra.jsx'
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
  Table,
  Td,
  TextField,
} from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { formatDate, formatDateTime, plain } from '../utils/format.js'

/** PERF-02: ইনভয়েস তালিকা এক পাতায় কতটি। */
const INVOICE_PAGE_SIZE = 50
const WAIVER_PAGE_SIZE = 50

const PAYMENT_METHODS = [
  { value: 'CASH', label: 'নগদ (Cash)' },
  { value: 'BKASH', label: 'বিকাশ (bKash)' },
  { value: 'NAGAD', label: 'নগদ (Nagad)' },
  { value: 'ROCKET', label: 'রকেট (Rocket)' },
  { value: 'BANK', label: 'ব্যাংক জমা (Bank Deposit)' },
  { value: 'CARD', label: 'কার্ড (Card)' },
]

function getStatusBadge(status) {
  switch (status) {
    case 'PAID':
      return <Badge tone="green">পরিশোধিত</Badge>
    case 'PARTIAL':
      return <Badge tone="amber">আংশিক প্রদেয়</Badge>
    case 'UNPAID':
      return <Badge tone="red">বকেয়া</Badge>
    case 'CANCELLED':
      return <Badge tone="gray">বাতিল</Badge>
    default:
      return <Badge tone="gray">{status}</Badge>
  }
}

// ----------------- Modal: Collect Payment -----------------
function PaymentModal({ invoice, onDone, onClose }) {
  const [values, setValues] = useState({
    amount: invoice?.dueAmount != null ? String(invoice.dueAmount) : '',
    paymentMethod: 'CASH',
    transactionId: '',
    notes: '',
  })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [receipt, setReceipt] = useState(null)
  const institutionName = useInstitutionName()

  async function submit(e) {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      const body = {
        invoiceId: invoice.id,
        amount: Number(values.amount),
        paymentMethod: values.paymentMethod,
        transactionId: values.transactionId || null,
        notes: values.notes || null,
      }
      const res = await api('/api/fee-payments', { method: 'POST', body })
      setReceipt(res)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  if (receipt) {
    return (
      <Modal title="টাকা জমার রসিদ (Money Receipt)" onClose={onDone}>
        <div className="space-y-4 print:p-0">
          <div className="rounded-xl border border-[var(--border-hairline)] bg-[var(--surface-subtle)] p-5 text-center">
            <h2 className="text-xl font-bold text-[var(--ink-primary)]">
              {institutionName || 'School Management System'}
            </h2>
            <p className="text-xs text-[var(--ink-tertiary)]">অফিসিয়াল ফি আদায় রসিদ</p>
            <div className="mt-3 inline-block rounded-full bg-subtle border border-hairline px-3 py-1 text-xs font-semibold text-primary font-mono">
              রসিদ নং: {receipt.receiptNumber}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 text-sm">
            <div>
              <p className="text-xs text-[var(--ink-secondary)]">শিক্ষার্থী</p>
              <p className="font-semibold text-[var(--ink-primary)]">{receipt.studentName}</p>
              <p className="text-xs text-[var(--ink-secondary)] font-mono">{receipt.studentCode}</p>
            </div>
            <div className="text-right">
              <p className="text-xs text-[var(--ink-secondary)]">শ্রেণি ও সেকশন</p>
              <p className="font-semibold text-[var(--ink-primary)]">{receipt.className} - {receipt.sectionName}</p>
              <p className="text-xs text-[var(--ink-secondary)]">বিলিং মাস: {receipt.billingMonth}</p>
            </div>
          </div>

          <div className="rounded-lg border border-[var(--border-hairline)] p-4 space-y-2 text-sm bg-[var(--surface-subtle)]">
            <div className="flex justify-between border-b border-[var(--border-hairline)] pb-2">
              <span className="text-[var(--ink-secondary)]">ইনভয়েস শিরোনাম:</span>
              <span className="font-medium text-[var(--ink-primary)]">{receipt.invoiceTitle}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-[var(--ink-secondary)]">পেমেন্ট মাধ্যম:</span>
              <span className="font-medium text-[var(--ink-primary)]">{receipt.paymentMethodBangla}</span>
            </div>
            {receipt.transactionId && (
              <div className="flex justify-between">
                <span className="text-[var(--ink-secondary)]">ট্রানজ্যাকশন আইডি / স্লিপ:</span>
                <span className="font-mono text-[var(--ink-primary)]">{receipt.transactionId}</span>
              </div>
            )}
            <div className="flex justify-between pt-2 border-t border-[var(--border-hairline)]">
              <span className="font-semibold text-[var(--ink-primary)]">এইমাত্র পরিশোধিত টাকা:</span>
              <span className="text-lg font-bold text-[var(--semantic-success)]">৳ {plain(receipt.amount)}</span>
            </div>
            <div className="flex justify-between text-xs text-[var(--ink-secondary)]">
              <span>অবশিষ্ট বকেয়া:</span>
              <span className="font-semibold text-[var(--semantic-danger)]">৳ {plain(receipt.remainingDueAmount)}</span>
            </div>
          </div>

          <div className="flex justify-between text-xs text-gray-400">
            <span>আদায়কারী: {receipt.collectedBy}</span>
            <span>তারিখ: {new Date(receipt.paymentDate).toLocaleString('bn-BD')}</span>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Link
              to={`/documents/invoices/${invoice.id}/receipt`}
              className="inline-flex min-h-11 items-center rounded-xl border border-hairline bg-subtle px-4 py-2 text-sm font-medium text-primary hover:bg-strong"
            >
              অফিশিয়াল রসিদ প্রিন্ট
            </Link>
            <Button onClick={onDone}>
              সম্পন্ন
            </Button>
          </div>
        </div>
      </Modal>
    )
  }

  return (
    <Modal title="ফি পেমেন্ট গ্রহণ" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}

        <div className="rounded-lg bg-[var(--surface-subtle)] border border-[var(--border-hairline)] p-3 text-sm">
          <p className="font-semibold text-[var(--ink-primary)]">{invoice.studentName} ({invoice.studentCode})</p>
          <p className="text-xs text-[var(--ink-secondary)]">{invoice.className} - {invoice.sectionName} | {invoice.title}</p>
          <div className="mt-2 flex justify-between text-xs text-[var(--ink-secondary)]">
            <span>মোট নিট ফি: ৳ {plain(invoice.netAmount)}</span>
            <span className="font-bold text-[var(--semantic-danger)]">বর্তমান বকেয়া: ৳ {plain(invoice.dueAmount)}</span>
          </div>
        </div>

        <TextField
          label="পরিশোধিত টাকার পরিমাণ (৳)"
          type="number"
          step="0.01"
          min="1"
          max={invoice.dueAmount}
          value={values.amount}
          onChange={(e) => setValues({ ...values, amount: e.target.value })}
          required
        />

        <SelectField
          label="পেমেন্ট মাধ্যম"
          value={values.paymentMethod}
          onChange={(e) => setValues({ ...values, paymentMethod: e.target.value })}
          required
        >
          {PAYMENT_METHODS.map((m) => (
            <option key={m.value} value={m.value}>
              {m.label}
            </option>
          ))}
        </SelectField>

        <TextField
          label="ট্রানজ্যাকশন আইডি / ব্যাংক ডিপোজিট স্লিপ নং (ঐচ্ছিক)"
          value={values.transactionId}
          onChange={(e) => setValues({ ...values, transactionId: e.target.value })}
          placeholder="যেমন: bKash TrxID বা Bank Slip #"
        />

        <TextField
          label="মন্তব্য (ঐচ্ছিক)"
          value={values.notes}
          onChange={(e) => setValues({ ...values, notes: e.target.value })}
        />

        <FormActions busy={busy} onCancel={onClose} submitLabel="পেমেন্ট নিশ্চিত করুন" />
      </form>
    </Modal>
  )
}

// ----------------- Modal: Apply Late Fine -----------------
function LateFineModal({ invoice, onDone, onClose }) {
  const [fineAmount, setFineAmount] = useState('50.00')
  const [reason, setReason] = useState('বিলম্ব ফি / Late Payment Fine')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e) {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      await api(`/api/invoices/${invoice.id}/fine`, {
        method: 'POST',
        body: { fineAmount: Number(fineAmount), reason },
      })
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="বিলম্ব ফি (Late Fine) আরোপ" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <p className="text-sm text-[var(--ink-secondary)]">
          ইনভয়েস: <strong className="text-[var(--ink-primary)]">{invoice.invoiceNumber}</strong> ({invoice.studentName})
        </p>
        <TextField
          label="জরিমানা / বিলম্ব ফি এর পরিমাণ (৳)"
          type="number"
          step="0.01"
          min="0"
          value={fineAmount}
          onChange={(e) => setFineAmount(e.target.value)}
          required
        />
        <TextField
          label="কারণ"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          required
        />
        <FormActions busy={busy} onCancel={onClose} submitLabel="ফাইন যোগ করুন" />
      </form>
    </Modal>
  )
}

// ----------------- Modal: Invoice Detail -----------------
function InvoiceDetailModal({ invoiceId, canManage, onClose }) {
  const { data: inv, loading, error, reload } = useQuery(`/api/invoices/${invoiceId}`)
  const [cancelError, setCancelError] = useState('')
  const [cancellingId, setCancellingId] = useState(null)

  // রসিদ বাতিল/রিফান্ড: কারণ নিয়ে backend-এ পাঠাই, তারপর ইনভয়েস আবার লোড করি
  async function handleCancelPayment(p) {
    const reason = window.prompt(
      `${p.receiptNumber} রসিদটি বাতিল/রিফান্ড করবেন? কারণ লিখুন:`,
      'ভুল রসিদ / রিফান্ড',
    )
    if (!reason || !reason.trim()) return
    setCancelError('')
    setCancellingId(p.paymentId)
    try {
      await api(`/api/fee-payments/${p.paymentId}/cancel`, {
        method: 'POST',
        body: { reason: reason.trim() },
      })
      reload()
    } catch (err) {
      setCancelError(err.message)
    } finally {
      setCancellingId(null)
    }
  }

  return (
    <Modal title="ইনভয়েস ও রসিদ বিবরণী" onClose={onClose}>
      <LoadState loading={loading} error={error}>
        {inv && (
          <div className="space-y-4 text-sm">
            <div className="rounded-lg bg-[var(--surface-subtle)] p-4 border border-[var(--border-hairline)]">
              <div className="flex justify-between items-start">
                <div>
                  <h4 className="font-bold text-[var(--ink-primary)] text-base">{inv.title}</h4>
                  <p className="text-xs text-[var(--ink-secondary)] font-mono">ইনভয়েস নং: {inv.invoiceNumber}</p>
                  <p className="mt-1 text-sm text-primary font-semibold">
                    {inv.studentName} ({inv.studentCode}) — {inv.className} ({inv.sectionName})
                  </p>
                </div>
                <div>{getStatusBadge(inv.status)}</div>
              </div>
              <div className="mt-3 grid grid-cols-2 gap-2 text-xs text-[var(--ink-secondary)]">
                <p>ইস্যু তারিখ: {inv.issueDate}</p>
                <p>পরিশোধের শেষ তারিখ: {inv.dueDate}</p>
              </div>
            </div>

            {/* Item Breakdown */}
            <div>
              <h5 className="font-semibold text-[var(--ink-primary)] mb-2">খাতভিত্তিক ফি বিভাজন</h5>
              <div className="rounded-lg border border-[var(--border-hairline)] overflow-hidden">
                <table className="w-full text-left text-xs">
                  <thead className="bg-[var(--surface-subtle)] text-[var(--ink-secondary)]">
                    <tr>
                      <th className="p-2.5">ফি খাত</th>
                      <th className="p-2.5 text-right">মূল ফি</th>
                      <th className="p-2.5 text-right">ছাড়/ওয়েভার</th>
                      <th className="p-2.5 text-right">নিট ফি</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--border-hairline)]">
                    {inv.items?.map((it) => (
                      <tr key={it.id}>
                        <td className="p-2.5 font-medium text-[var(--ink-primary)]">{it.feeHeadName}</td>
                        <td className="p-2.5 text-right">৳ {plain(it.amount)}</td>
                        <td className="p-2.5 text-right text-[var(--semantic-success)]">
                          {Number(it.waiverAmount) > 0 ? `-৳ ${plain(it.waiverAmount)}` : '—'}
                        </td>
                        <td className="p-2.5 text-right font-semibold text-[var(--ink-primary)]">৳ {plain(it.netAmount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            {/* Financial Summary */}
            <div className="rounded-lg bg-[var(--surface-subtle)] p-3 space-y-1.5 text-xs text-[var(--ink-secondary)] border border-[var(--border-hairline)]">
              <div className="flex justify-between">
                <span>সাবটোটাল:</span>
                <span>৳ {plain(inv.subtotalAmount)}</span>
              </div>
              {Number(inv.waiverAmount) > 0 && (
                <div className="flex justify-between text-[var(--semantic-success)]">
                  <span>মোট ছাড় / ওয়েভার:</span>
                  <span>- ৳ {plain(inv.waiverAmount)}</span>
                </div>
              )}
              {Number(inv.fineAmount) > 0 && (
                <div className="flex justify-between text-[var(--semantic-danger)]">
                  <span>বিলম্ব জরিমানা:</span>
                  <span>+ ৳ {plain(inv.fineAmount)}</span>
                </div>
              )}
              <div className="flex justify-between font-bold text-sm text-[var(--ink-primary)] pt-1 border-t border-[var(--border-hairline)]">
                <span>মোট নিট প্রদেয়:</span>
                <span>৳ {plain(inv.netAmount)}</span>
              </div>
              <div className="flex justify-between text-[var(--semantic-success)] font-medium">
                <span>মোট পরিশোধিত:</span>
                <span>৳ {plain(inv.paidAmount)}</span>
              </div>
              <div className="flex justify-between font-bold text-[var(--semantic-danger)]">
                <span>অবশিষ্ট বকেয়া:</span>
                <span>৳ {plain(inv.dueAmount)}</span>
              </div>
            </div>

            {/* Payment Receipts History */}
            {cancelError && <Alert>{cancelError}</Alert>}
            {inv.payments && inv.payments.length > 0 && (
              <div>
                <h5 className="font-semibold text-[var(--ink-primary)] mb-2">পরিশোধের ইতিহাস ({inv.payments.length})</h5>
                <div className="space-y-2">
                  {inv.payments.map((p) => {
                    const cancelled = Boolean(p.cancelledAt)
                    return (
                      <div
                        key={p.paymentId}
                        className={`flex flex-wrap justify-between items-center gap-2 rounded-lg border border-[var(--border-hairline)] bg-[var(--surface-subtle)] p-2.5 text-xs ${cancelled ? 'opacity-70' : ''}`}
                      >
                        <div>
                          <p className="font-semibold text-[var(--ink-primary)] flex flex-wrap items-center gap-1.5">
                            ৳ {plain(p.amount)} ({p.paymentMethodBangla})
                            {cancelled && <Badge tone="gray">বাতিল / রিফান্ড</Badge>}
                          </p>
                          <p className="text-[var(--ink-secondary)] font-mono">রসিদ: {p.receiptNumber}</p>
                          {cancelled && (
                            <p className="mt-1 text-[11px] text-[var(--ink-secondary)]">
                              বাতিল: {formatDateTime(p.cancelledAt)}
                              {p.cancelledBy ? ` — ${p.cancelledBy}` : ''}
                              {p.cancelReason ? ` | কারণ: ${p.cancelReason}` : ''}
                            </p>
                          )}
                        </div>
                        <div className="flex items-center gap-2 text-right text-[var(--ink-secondary)]">
                          <div>
                            <p>{new Date(p.paymentDate).toLocaleDateString('bn-BD')}</p>
                            <p>আদায়কারী: {p.collectedBy}</p>
                          </div>
                          {canManage && !cancelled && (
                            <Button
                              variant="ghost"
                              size="sm"
                              disabled={cancellingId === p.paymentId}
                              onClick={() => handleCancelPayment(p)}
                            >
                              {cancellingId === p.paymentId ? 'বাতিল হচ্ছে...' : 'বাতিল / রিফান্ড'}
                            </Button>
                          )}
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
            )}
            <div className="flex justify-end pt-2 border-t border-hairline">
              <Link
                to={`/documents/invoices/${inv.id}/receipt`}
                className="inline-flex min-h-9 items-center rounded-xl bg-accent px-4 py-1.5 text-xs font-medium text-accent-contrast hover:opacity-90"
              >
                অফিশিয়াল রসিদ প্রিন্ট / PDF
              </Link>
            </div>
          </div>
        )}
      </LoadState>
    </Modal>
  )
}

// ----------------- Modal: Student Waiver -----------------
function StudentWaiverModal({ sessions, students, feeHeads, onDone, onClose }) {
  const studentList = Array.isArray(students) ? students : (students?.items || [])
  const [values, setValues] = useState({
    studentId: studentList[0]?.id ? String(studentList[0].id) : '',
    sessionId: sessions?.find((s) => s.active)?.id ? String(sessions.find((s) => s.active).id) : (sessions?.[0]?.id ? String(sessions[0].id) : ''),
    feeHeadId: feeHeads?.[0]?.id ? String(feeHeads[0].id) : '',
    discountType: 'PERCENTAGE',
    discountValue: '50.00',
    reason: 'দরিদ্র ও মেধাবী শিক্ষার্থী বৃত্তি',
  })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e) {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      const body = {
        studentId: Number(values.studentId),
        sessionId: Number(values.sessionId),
        feeHeadId: Number(values.feeHeadId),
        discountType: values.discountType,
        discountValue: Number(values.discountValue),
        reason: values.reason,
        active: true,
      }
      await api('/api/fee-waivers', { method: 'POST', body })
      onDone()
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <Modal title="শিক্ষার্থী ওয়েভার / বিশেষ ছাড় অনুমোদন" onClose={onClose}>
      <form onSubmit={submit} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <SelectField
          label="শিক্ষার্থী নির্বাচন"
          value={values.studentId}
          onChange={(e) => setValues({ ...values, studentId: e.target.value })}
          required
        >
          {studentList.map((s) => (
            <option key={s.id} value={s.id}>
              {s.fullName} ({s.studentCode})
            </option>
          ))}
        </SelectField>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <SelectField
            label="শিক্ষাবর্ষ (সেশন)"
            value={values.sessionId}
            onChange={(e) => setValues({ ...values, sessionId: e.target.value })}
            required
          >
            {sessions.map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </SelectField>

          <SelectField
            label="ফি খাত"
            value={values.feeHeadId}
            onChange={(e) => setValues({ ...values, feeHeadId: e.target.value })}
            required
          >
            {feeHeads.map((h) => (
              <option key={h.id} value={h.id}>
                {h.name}
              </option>
            ))}
          </SelectField>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <SelectField
            label="ছাড়ের ধরন"
            value={values.discountType}
            onChange={(e) => setValues({ ...values, discountType: e.target.value })}
            required
          >
            <option value="PERCENTAGE">শতকরা হার (%)</option>
            <option value="FIXED_AMOUNT">নির্দিষ্ট টাকা (৳)</option>
          </SelectField>

          <TextField
            label={values.discountType === 'PERCENTAGE' ? 'শতকরা মান (%)' : 'টাকার পরিমাণ (৳)'}
            type="number"
            step="0.01"
            min="0"
            max={values.discountType === 'PERCENTAGE' ? '100' : undefined}
            value={values.discountValue}
            onChange={(e) => setValues({ ...values, discountValue: e.target.value })}
            required
          />
        </div>

        <TextField
          label="ছাড়ের কারণ বা অনুমোদনের রেফারেন্স"
          value={values.reason}
          onChange={(e) => setValues({ ...values, reason: e.target.value })}
          required
        />

        <FormActions busy={busy} onCancel={onClose} submitLabel="ওয়েভার যুক্ত করুন" />
      </form>
    </Modal>
  )
}

// ----------------- Main Page Component -----------------
export default function FeeCollectionPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const canManage = ['ADMIN', 'ACCOUNTANT', 'STAFF'].includes(user.role)

  const [activeTab, setActiveTab] = useState('invoices') // 'invoices' | 'summary' | 'bulk' | 'waivers'

  // Master Data
  const { data: sessions } = useQuery('/api/lookups/sessions')
  const { data: classes } = useQuery('/api/lookups/classes')
  const { data: feeHeads } = useQuery('/api/fee-heads')
  const { data: students } = useQuery('/api/students?size=200')

  const activeSession = sessions?.find((s) => s.active) || sessions?.[0]

  // Filters for Invoices Tab
  const [filterSessionId, setFilterSessionId] = useState('')
  const [filterClassId, setFilterClassId] = useState('')
  const [filterStatus, setFilterStatus] = useState('')
  const [filterMonth, setFilterMonth] = useState('')
  const [invoicePage, setInvoicePage] = useState(0)
  const [waiverPage, setWaiverPage] = useState(0)

  const effectiveSessionId = filterSessionId || (activeSession?.id ? String(activeSession.id) : '')

  const invoiceQueryUrl = effectiveSessionId
    ? `/api/invoices?sessionId=${effectiveSessionId}&page=${invoicePage}&size=${INVOICE_PAGE_SIZE}${
        filterClassId ? `&classId=${filterClassId}` : ''
      }${filterStatus ? `&status=${filterStatus}` : ''}${filterMonth ? `&billingMonth=${filterMonth}` : ''}`
    : null

  const { data: invoices, loading: invLoading, error: invError, reload: reloadInvoices } = useQuery(invoiceQueryUrl)
  const invoiceItems = invoices?.items ?? []
  const invoiceTotal = invoices?.totalElements ?? 0
  const { data: waivers, loading: wLoading, reload: reloadWaivers } = useQuery(
    `/api/fee-waivers?page=${waiverPage}&size=${WAIVER_PAGE_SIZE}`,
  )
  const waiverItems = waivers?.items ?? []
  const summary = useQuery('/api/fee-payments/summary')
  const cancelled = useQuery('/api/fee-payments/cancelled')
  const summaryData = summary.data
  const dailyRows = summaryData?.dailyRows ?? []
  const dueAges = summaryData?.dueAges

  // Modals state
  const [payModal, setPayModal] = useState({ open: false, invoice: null })
  const [bkashModal, setBkashModal] = useState({ open: false, invoice: null })
  const [fineModal, setFineModal] = useState({ open: false, invoice: null })
  const [detailModal, setDetailModal] = useState({ open: false, invoiceId: null })
  const [waiverModal, setWaiverModal] = useState(false)
  const [exporting, setExporting] = useState(false)

  const handleExportInvoices = async () => {
    try {
      setExporting(true)
      const params = new URLSearchParams()
      if (effectiveSessionId) params.set('sessionId', effectiveSessionId)
      if (filterClassId) params.set('classId', filterClassId)
      if (filterStatus) params.set('status', filterStatus)
      if (filterMonth) params.set('billingMonth', filterMonth)

      const blob = await apiBlob(`/api/invoices/export?${params.toString()}`)
      saveBlob(blob, `invoices_report_${new Date().toISOString().slice(0, 10)}.xlsx`)
    } catch (err) {
      alert(err.message || 'এক্সপোর্ট করতে সমস্যা হয়েছে')
    } finally {
      setExporting(false)
    }
  }

  // Bulk Invoice Form State
  const todayStr = new Date().toISOString().split('T')[0]
  const currentMonthStr = todayStr.substring(0, 7) // '2026-11'
  const [bulkSessionId, setBulkSessionId] = useState('')
  const [bulkClassId, setBulkClassId] = useState('')
  const [bulkMonth, setBulkMonth] = useState(currentMonthStr)
  const [bulkTitle, setBulkTitle] = useState('মাসিক টিউশন ফি')
  const [bulkDueDate, setBulkDueDate] = useState('')
  const [bulkBusy, setBulkBusy] = useState(false)
  const [bulkResult, setBulkResult] = useState(null)
  const [bulkError, setBulkError] = useState('')

  async function handleBulkGenerate(e) {
    e.preventDefault()
    setBulkBusy(true)
    setBulkError('')
    setBulkResult(null)
    try {
      const body = {
        sessionId: Number(bulkSessionId || effectiveSessionId),
        classId: Number(bulkClassId || classes?.[0]?.id),
        billingMonth: bulkMonth,
        title: bulkTitle,
        issueDate: todayStr,
        dueDate: bulkDueDate || todayStr,
      }
      const res = await api('/api/invoices/bulk', { method: 'POST', body })
      setBulkResult(res)
      reloadInvoices()
    } catch (err) {
      setBulkError(err.message)
    } finally {
      setBulkBusy(false)
    }
  }

  async function deleteWaiver(id) {
    if (!window.confirm('আপনি কি এই ওয়েভারটি বাতিল করতে চান?')) return
    try {
      await api(`/api/fee-waivers/${id}`, { method: 'DELETE' })
      reloadWaivers()
    } catch (err) {
      alert(err.message)
    }
  }

  // Financial KPI totals
  let totalBilled = 0
  let totalCollected = 0
  let totalDue = 0
  // হিসাব শুধু এই পাতার ইনভয়েস থেকে — তাই ক্যাপশনে "এই পাতায়" লেখা আছে
  for (let i = 0; i < invoiceItems.length; i++) {
    totalBilled += Number(invoiceItems[i].netAmount || 0)
    totalCollected += Number(invoiceItems[i].paidAmount || 0)
    totalDue += Number(invoiceItems[i].dueAmount || 0)
  }

  return (
    <>
      <PageHeader
        title="ফি আদায় ও শিক্ষার্থী ইনভয়েস"
        subtitle="মাসিক ও সাময়িক ইনভয়েস তৈরি, ফি আদায়, রশিদ প্রিন্ট এবং ওয়েভার পলিসি"
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => setActiveTab('summary')}>
              আজকের / মাসের আদায়
            </Button>
            <Button variant="secondary" onClick={() => navigate('/documents/due-list')}>
              ১২ মাসের বকেয়া তালিকা (Due List)
            </Button>
            {canManage && (
              <>
                <Button variant="secondary" onClick={() => setWaiverModal(true)}>
                  + বিশেষ ওয়েভার
                </Button>
                <Button onClick={() => setActiveTab('bulk')}>
                  + বাল্ক ইনভয়েস তৈরি
                </Button>
              </>
            )}
          </div>
        }
      />

      {/* Tabs */}
      <div className="mb-6 flex border-b border-hairline">
        <button
          type="button"
          onClick={() => setActiveTab('invoices')}
          className={`border-b-2 px-5 py-2.5 text-sm font-semibold transition ${
            activeTab === 'invoices'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:border-hairline hover:text-primary'
          }`}
        >
          ইনভয়েস ও ফি আদায় ({invoiceTotal})
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('summary')}
          className={`border-b-2 px-5 py-2.5 text-sm font-semibold transition ${
            activeTab === 'summary'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:border-hairline hover:text-primary'
          }`}
        >
          আদায় সারসংক্ষেপ ও বকেয়ার বয়স
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('bulk')}
          className={`border-b-2 px-5 py-2.5 text-sm font-semibold transition ${
            activeTab === 'bulk'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:border-hairline hover:text-primary'
          }`}
        >
          বাল্ক ইনভয়েস জেনারেটর
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('waivers')}
          className={`border-b-2 px-5 py-2.5 text-sm font-semibold transition ${
            activeTab === 'waivers'
              ? 'border-primary text-primary'
              : 'border-transparent text-muted hover:border-hairline hover:text-primary'
          }`}
        >
          শিক্ষার্থী ওয়েভার / বৃত্তি ({waivers?.totalElements || 0})
        </button>
      </div>

      {/* TAB 1: Invoices & Payment Collection */}
      {activeTab === 'invoices' && (
        <div className="space-y-6">
          {/* Filter Bar */}
          <Card className="p-4 bg-subtle">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-5 items-end">
              <div>
                <label className="block text-xs font-semibold text-muted mb-1">শিক্ষাবর্ষ</label>
                <select
                  value={effectiveSessionId}
                  onChange={(e) => {
                    setFilterSessionId(e.target.value)
                    setInvoicePage(0)
                  }}
                  className="w-full rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring outline-none"
                >
                  {sessions?.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-muted mb-1">শ্রেণি (ক্লাস)</label>
                <select
                  value={filterClassId}
                  onChange={(e) => {
                    setFilterClassId(e.target.value)
                    setInvoicePage(0)
                  }}
                  className="w-full rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring outline-none"
                >
                  <option value="">সব শ্রেণি</option>
                  {classes?.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-muted mb-1">পরিশোধের অবস্থা</label>
                <select
                  value={filterStatus}
                  onChange={(e) => {
                    setFilterStatus(e.target.value)
                    setInvoicePage(0)
                  }}
                  className="w-full rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring outline-none"
                >
                  <option value="">সকল অবস্থা</option>
                  <option value="UNPAID">বকেয়া (Unpaid)</option>
                  <option value="PARTIAL">আংশিক প্রদেয় (Partial)</option>
                  <option value="PAID">পরিশোধিত (Paid)</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-muted mb-1">বিলিং মাস</label>
                <input
                  type="month"
                  value={filterMonth}
                  onChange={(e) => {
                    setFilterMonth(e.target.value)
                    setInvoicePage(0)
                  }}
                  className="w-full rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring outline-none"
                />
              </div>

              <div className="flex gap-2">
                <Button
                  variant="secondary"
                  className="flex-1"
                  onClick={() => {
                    setFilterClassId('')
                    setFilterStatus('')
                    setFilterMonth('')
                    setInvoicePage(0)
                    reloadInvoices()
                  }}
                >
                  রিসেট
                </Button>
                <Button
                  variant="secondary"
                  className="flex-1"
                  onClick={handleExportInvoices}
                  disabled={exporting}
                >
                  {exporting ? 'তৈরি...' : '📥 এক্সেল'}
                </Button>
              </div>
            </div>
          </Card>

          {/* Financial KPIs */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div className="solid-panel rounded-2xl p-4">
              <p className="text-[11px] font-medium uppercase tracking-wider text-muted">মোট দাবি / বিলিং</p>
              <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">৳ {plain(totalBilled)}</p>
              <p className="mt-1 text-xs text-muted">{invoiceTotal} টি ইনভয়েস · এই পাতায় {invoiceItems.length} টি</p>
            </div>

            <div className="solid-panel rounded-2xl p-4">
              <p className="text-[11px] font-medium uppercase tracking-wider text-muted flex items-center gap-1.5">
                <svg className="h-3.5 w-3.5 text-status-ok shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M5 13l4 4L19 7" />
                </svg>
                মোট সংগৃহীত ফি
              </p>
              <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">৳ {plain(totalCollected)}</p>
              <p className="mt-1 text-xs text-muted">এই পাতার ইনভয়েস অনুযায়ী</p>
            </div>

            <div className="solid-panel rounded-2xl p-4">
              <p className="text-[11px] font-medium uppercase tracking-wider text-muted flex items-center gap-1.5">
                <svg className="h-3.5 w-3.5 text-status-bad shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
                </svg>
                মোট বকেয়া ফি
              </p>
              <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">৳ {plain(totalDue)}</p>
              <p className="mt-1 text-xs text-muted">এই পাতার ইনভয়েস অনুযায়ী</p>
            </div>
          </div>

          {/* Invoices Table */}
          <Card>
            <LoadState loading={invLoading} error={invError}>
              {invoiceItems.length === 0 ? (
                <EmptyState>কোনো ইনভয়েস পাওয়া যায়নি। &quot;+ বাল্ক ইনভয়েস তৈরি&quot; ট্যাবে গিয়ে ইনভয়েস জেনারেট করুন।</EmptyState>
              ) : (
                <Table headers={['ইনভয়েস নং', 'শিক্ষার্থী ও শ্রেণি', 'শিরোনাম ও মাস', 'নিট ফি', 'পরিশোধিত', 'বকেয়া', 'স্ট্যাটাস', 'অ্যাকশন']}>
                  {invoiceItems.map((inv) => (
                    <tr key={inv.id}>
                      <Td className="font-mono text-xs font-semibold text-primary">
                        <button
                          type="button"
                          onClick={() => setDetailModal({ open: true, invoiceId: inv.id })}
                          className="hover:text-primary underline font-bold"
                        >
                          {inv.invoiceNumber}
                        </button>
                      </Td>
                      <Td>
                        <p className="font-semibold text-primary">{inv.studentName}</p>
                        <p className="text-xs text-muted font-mono">
                          {inv.studentCode} | {inv.className} ({inv.sectionName})
                        </p>
                      </Td>
                      <Td>
                        <p className="text-primary">{inv.title}</p>
                        <p className="text-xs text-muted">মাস: {inv.billingMonth}</p>
                      </Td>
                      <Td className="font-semibold text-primary tabular-nums">৳ {plain(inv.netAmount)}</Td>
                      <Td className="text-primary font-medium tabular-nums">৳ {plain(inv.paidAmount)}</Td>
                      <Td className="text-primary font-bold tabular-nums">৳ {plain(inv.dueAmount)}</Td>
                      <Td>{getStatusBadge(inv.status)}</Td>
                      <Td>
                        <div className="flex gap-1.5">
                          {inv.status !== 'PAID' && canManage && (
                            <>
                              <Button
                                size="sm"
                                onClick={() => setPayModal({ open: true, invoice: inv })}
                              >
                                পেমেন্ট
                              </Button>
                              <button
                                type="button"
                                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-xs font-semibold bg-[#e2136e] hover:bg-[#c20f5e] text-white shadow-sm transition-colors"
                                onClick={() => setBkashModal({ open: true, invoice: inv })}
                                title="বিকাশ অনলাইন পেমেন্ট গেটওয়ে"
                              >
                                বিকাশ পে
                              </button>
                              <Button
                                variant="secondary"
                                size="sm"
                                onClick={() => setFineModal({ open: true, invoice: inv })}
                              >
                                ফাইন
                              </Button>
                            </>
                          )}
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => setDetailModal({ open: true, invoiceId: inv.id })}
                          >
                            রসিদ
                          </Button>
                        </div>
                      </Td>
                    </tr>
                  ))}
                </Table>
              )}
              {invoices && (
                <Pagination
                  page={invoices.page}
                  totalPages={invoices.totalPages}
                  totalElements={invoices.totalElements}
                  unit="টি ইনভয়েস"
                  onChange={setInvoicePage}
                />
              )}
            </LoadState>
          </Card>
        </div>
      )}

      {/* TAB: Collection Summary, Due Aging & Cancelled Receipts */}
      {activeTab === 'summary' && (
        <div className="space-y-6">
          <LoadState loading={summary.loading} error={summary.error}>
            {summaryData && (
              <>
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <Card className="p-4">
                    <p className="text-xs font-semibold text-muted">আজকের আদায় (সব শ্রেণি)</p>
                    <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">
                      ৳ {plain(summaryData.todayAmount)}
                    </p>
                    <p className="mt-1 text-xs text-muted">
                      {summaryData.today} · <span className="num">{summaryData.todayCount}</span> টি রসিদ
                    </p>
                  </Card>
                  <Card className="p-4">
                    <p className="text-xs font-semibold text-muted">
                      এই মাসের আদায় ({summaryData.monthLabel})
                    </p>
                    <p className="mt-1 text-2xl font-bold text-primary font-display tabular-nums">
                      ৳ {plain(summaryData.monthAmount)}
                    </p>
                    <p className="mt-1 text-xs text-muted">
                      <span className="num">{summaryData.monthCount}</span> টি রসিদ (বাতিল বাদে)
                    </p>
                  </Card>
                </div>

                {dueAges && (
                  <Card className="p-4">
                    <h3 className="font-semibold text-primary">বকেয়ার বয়স (Aging)</h3>
                    <p className="mt-1 text-xs text-muted">
                      ইনভয়েসের পরিশোধের শেষ তারিখ (Due Date) পেরোনোর দিন অনুযায়ী সব বকেয়ার ভাগ।
                    </p>
                    <div className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
                      {[
                        { label: 'মেয়াদ শেষ হয়নি', value: dueAges.notDue },
                        { label: '০–৩০ দিন', value: dueAges.days0to30 },
                        { label: '৩১–৬০ দিন', value: dueAges.days31to60 },
                        { label: '৬০+ দিন', value: dueAges.days60plus },
                        { label: 'মোট বকেয়া', value: dueAges.total },
                      ].map((item) => (
                        <div
                          key={item.label}
                          className="rounded-xl border border-hairline bg-subtle p-3"
                        >
                          <p className="text-[11px] font-semibold text-muted">{item.label}</p>
                          <p className="mt-1 text-lg font-bold text-primary tabular-nums">
                            ৳ {plain(item.value ?? 0)}
                          </p>
                        </div>
                      ))}
                    </div>
                  </Card>
                )}

                <Card>
                  <div className="border-b border-hairline px-4 py-3">
                    <h3 className="font-semibold text-primary">দৈনিক আদায় ({summaryData.monthLabel})</h3>
                  </div>
                  {dailyRows.length === 0 ? (
                    <EmptyState>এই মাসে এখনো কোনো আদায় হয়নি।</EmptyState>
                  ) : (
                    <Table headers={['তারিখ', 'রসিদ সংখ্যা', 'আদায়ের টাকা']}>
                      {dailyRows.map((row) => (
                        <tr key={row.date}>
                          <Td>{formatDate(row.date)}</Td>
                          <Td className="tabular-nums">{row.count}</Td>
                          <Td className="font-semibold tabular-nums">৳ {plain(row.amount)}</Td>
                        </tr>
                      ))}
                    </Table>
                  )}
                </Card>
              </>
            )}
          </LoadState>

          <Card>
            <div className="border-b border-hairline px-4 py-3">
              <h3 className="font-semibold text-primary">বাতিল / রিফান্ড করা রসিদ</h3>
              <p className="mt-1 text-xs text-muted">
                ইনভয়েস বিবরণীর পরিশোধের ইতিহাস থেকে রসিদ বাতিল/রিফান্ড করা যায়।
              </p>
            </div>
            <LoadState loading={cancelled.loading} error={cancelled.error}>
              {(cancelled.data ?? []).length === 0 ? (
                <EmptyState>কোনো বাতিল বা রিফান্ড করা রসিদ নেই।</EmptyState>
              ) : (
                <Table headers={['রসিদ নং', 'শিক্ষার্থী', 'ইনভয়েস', 'টাকা', 'বাতিলের সময়', 'বাতিলকারী', 'কারণ']}>
                  {(cancelled.data ?? []).map((p) => (
                    <tr key={p.paymentId}>
                      <Td className="font-mono text-xs">{p.receiptNumber}</Td>
                      <Td>
                        <p className="font-medium text-primary">{p.studentName}</p>
                        <p className="font-mono text-xs text-muted">{p.studentCode}</p>
                      </Td>
                      <Td className="font-mono text-xs">{p.invoiceNumber}</Td>
                      <Td className="font-semibold tabular-nums">৳ {plain(p.amount)}</Td>
                      <Td className="text-xs">{formatDateTime(p.cancelledAt)}</Td>
                      <Td className="text-xs">{p.cancelledBy ?? '—'}</Td>
                      <Td className="text-xs">{p.cancelReason ?? '—'}</Td>
                    </tr>
                  ))}
                </Table>
              )}
            </LoadState>
          </Card>
        </div>
      )}

      {/* TAB 2: Bulk Invoice Generator */}
      {activeTab === 'bulk' && (
        <Card className="max-w-2xl p-6">
          <h3 className="text-lg font-semibold text-[var(--ink-primary)] mb-2">বাল্ক ইনভয়েস জেনারেটর (Bulk Fee Invoicing)</h3>
          <p className="text-sm text-[var(--ink-secondary)] mb-6">
            একটি ক্লাসের সকল সক্রিয় শিক্ষার্থীর জন্য এক ক্লিকে মাসিক টিউশন ফি ও অন্যান্য নিয়মিত ফি ইনভয়েস তৈরি করুন।
            সিস্টেম স্বয়ংক্রিয়ভাবে শিক্ষার্থীর জন্য নির্ধারিত বৃত্তি ও ওয়েভার হিসাব করে নিট বিল প্রস্তুত করবে।
          </p>

          {bulkError && (
            <div className="mb-4">
              <Alert>{bulkError}</Alert>
            </div>
          )}

          {bulkResult && (
            <div className="mb-4">
              <Alert type="success">
                সফলভাবে সম্পন্ন হয়েছে! মোট শিক্ষার্থী: {bulkResult.totalEligibleStudents} জন, নতুন ইনভয়েস তৈরি: {bulkResult.generatedInvoicesCount} টি,
                আগে তৈরি থাকায় স্কিপ: {bulkResult.skippedCount} টি, মোট বিলিং: ৳ {plain(bulkResult.totalBilledAmount)}।
              </Alert>
            </div>
          )}

          <form onSubmit={handleBulkGenerate} className="space-y-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <SelectField
                label="শিক্ষাবর্ষ (সেশন)"
                value={bulkSessionId || effectiveSessionId}
                onChange={(e) => setBulkSessionId(e.target.value)}
                required
              >
                {sessions?.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name}
                  </option>
                ))}
              </SelectField>

              <SelectField
                label="শ্রেণি (ক্লাস)"
                value={bulkClassId || classes?.[0]?.id}
                onChange={(e) => setBulkClassId(e.target.value)}
                required
              >
                {classes?.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </SelectField>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <TextField
                label="বিলিং মাস (YYYY-MM)"
                type="month"
                value={bulkMonth}
                onChange={(e) => setBulkMonth(e.target.value)}
                required
              />

              <TextField
                label="ইনভয়েস শিরোনাম"
                value={bulkTitle}
                onChange={(e) => setBulkTitle(e.target.value)}
                required
              />
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <TextField
                label="পরিশোধের শেষ তারিখ (Due Date)"
                type="date"
                value={bulkDueDate}
                onChange={(e) => setBulkDueDate(e.target.value)}
                required
              />
            </div>

            <div className="pt-4">
              <Button type="submit" disabled={bulkBusy}>
                {bulkBusy ? 'ইনভয়েস তৈরি হচ্ছে...' : 'ইনভয়েস জেনারেট করুন'}
              </Button>
            </div>
          </form>
        </Card>
      )}

      {/* TAB 3: Student Waivers */}
      {activeTab === 'waivers' && (
        <Card>
          <LoadState loading={wLoading}>
            {waiverItems.length === 0 ? (
              <EmptyState>কোনো শিক্ষার্থীর জন্য বিশেষ ছাড় বা বৃত্তি যুক্ত করা হয়নি।</EmptyState>
            ) : (
              <Table headers={['শিক্ষার্থী', 'শিক্ষাবর্ষ', 'ফি খাত', 'ছাড়ের ধরন ও মান', 'অনুমোদনের কারণ', 'স্ট্যাটাস', 'অ্যাকশন']}>
                {waiverItems.map((w) => (
                  <tr key={w.id}>
                    <Td>
                      <p className="font-semibold text-[var(--ink-primary)]">{w.studentName}</p>
                      <p className="text-xs text-[var(--ink-secondary)] font-mono">{w.studentCode}</p>
                    </Td>
                    <Td className="text-[var(--ink-primary)]">{w.sessionName}</Td>
                    <Td className="font-medium text-[var(--ink-primary)]">{w.feeHeadName}</Td>
                    <Td className="font-bold text-primary tabular-nums">
                      {w.discountType === 'PERCENTAGE' ? `${plain(w.discountValue)}%` : `৳ ${plain(w.discountValue)}`}
                    </Td>
                    <Td className="text-[var(--ink-secondary)]">{w.reason || '—'}</Td>
                    <Td>
                      <Badge tone={w.active ? 'green' : 'gray'}>
                        {w.active ? 'সক্রিয়' : 'নিষ্ক্রিয়'}
                      </Badge>
                    </Td>
                    <Td>
                      {canManage && (
                        <Button
                          variant="ghost"
                          size="sm"
                          className="text-[var(--semantic-danger)] hover:underline"
                          onClick={() => deleteWaiver(w.id)}
                        >
                          মুছুন
                        </Button>
                      )}
                    </Td>
                  </tr>
                ))}
              </Table>
            )}
          </LoadState>
          {waivers && (
            <Pagination
              page={waivers.page}
              totalPages={waivers.totalPages}
              totalElements={waivers.totalElements}
              unit="টি ওয়েভার"
              onChange={setWaiverPage}
            />
          )}
        </Card>
      )}

      {/* Modals */}
      {payModal.open && (
        <PaymentModal
          invoice={payModal.invoice}
          onDone={() => {
            setPayModal({ open: false, invoice: null })
            reloadInvoices()
          }}
          onClose={() => setPayModal({ open: false, invoice: null })}
        />
      )}

      {bkashModal.open && (
        <BkashPaymentModal
          invoice={bkashModal.invoice}
          onDone={() => {
            setBkashModal({ open: false, invoice: null })
            reloadInvoices()
          }}
          onClose={() => setBkashModal({ open: false, invoice: null })}
        />
      )}

      {fineModal.open && (
        <LateFineModal
          invoice={fineModal.invoice}
          onDone={() => {
            setFineModal({ open: false, invoice: null })
            reloadInvoices()
          }}
          onClose={() => setFineModal({ open: false, invoice: null })}
        />
      )}

      {detailModal.open && (
        <InvoiceDetailModal
          invoiceId={detailModal.invoiceId}
          canManage={canManage}
          onClose={() => {
            setDetailModal({ open: false, invoiceId: null })
            reloadInvoices()
            summary.reload()
            cancelled.reload()
          }}
        />
      )}

      {waiverModal && sessions && students && feeHeads && (
        <StudentWaiverModal
          sessions={sessions}
          students={students}
          feeHeads={feeHeads}
          onDone={() => {
            setWaiverModal(false)
            reloadWaivers()
          }}
          onClose={() => setWaiverModal(false)}
        />
      )}
    </>
  )
}
