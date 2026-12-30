import { useEffect, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { useInstitutionName } from '../hooks/useInstitution.js'
import { Alert, Button, Modal, TextField } from './ui.jsx'
import Sidebar from './Sidebar.jsx'

// যেসব ভূমিকার মোবাইল নম্বর users টেবিলেই থাকে (শিক্ষক/অভিভাবকের নম্বর তাঁদের প্রোফাইলে থাকে)
const PHONE_BANNER_ROLES = ['ADMIN', 'ACCOUNTANT', 'STAFF', 'STUDENT']

function PhoneSetupModal({ onClose }) {
  const { updatePhone } = useAuth()
  const [phone, setPhone] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function save(event) {
    event.preventDefault()
    setError('')
    setSaving(true)
    try {
      await updatePhone(phone)
      onClose()
    } catch (err) {
      setError(err.message)
      setSaving(false)
    }
  }

  return (
    <Modal title="মোবাইল নম্বর বসান" onClose={onClose}>
      <form onSubmit={save} className="space-y-4">
        {error && <Alert>{error}</Alert>}
        <p className="text-sm text-[var(--ink-secondary)]">
          পাসওয়ার্ড ভুলে গেলে লগইন পাতার “পাসওয়ার্ড ভুলে গেছেন?” দিয়ে নিজেই রিসেট করতে পারবেন।
          রিসেটের ৬ সংখ্যার কোড এই নম্বরে SMS-এ যাবে।
        </p>
        <TextField
          label="মোবাইল নম্বর"
          value={phone}
          onChange={(event) => setPhone(event.target.value)}
          placeholder="01XXXXXXXXX"
          hint="১১ সংখ্যার বাংলাদেশি নম্বর, যেমন: 01712345678"
          autoFocus
          required
        />
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={saving}>
            পরে দেব
          </Button>
          <Button type="submit" disabled={saving || !phone.trim()}>
            {saving ? 'সংরক্ষণ হচ্ছে...' : 'সংরক্ষণ করুন'}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

function PhoneSetupBanner() {
  const { user } = useAuth()
  const [open, setOpen] = useState(false)

  if (!user || user.phone || !PHONE_BANNER_ROLES.includes(user.role)) {
    return null
  }

  return (
    <>
      <div className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-[10px] border border-hairline bg-subtle px-4 py-3 print:hidden">
        <p className="text-sm text-primary">
          পাসওয়ার্ড ভুলে গেলে নিজে রিসেট করতে আপনার মোবাইল নম্বর দরকার — এখনো বসানো হয়নি।
        </p>
        <Button size="sm" onClick={() => setOpen(true)}>
          মোবাইল নম্বর বসান
        </Button>
      </div>
      {open && <PhoneSetupModal onClose={() => setOpen(false)} />}
    </>
  )
}

export default function Layout() {
  const [open, setOpen] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const location = useLocation()
  const institutionName = useInstitutionName()
  const menuButtonRef = useRef(null)

  // মোবাইল মেনু Escape দিয়ে বন্ধ হয়, focus হ্যামবার্গার বোতামে ফেরে
  useEffect(() => {
    if (!open) return undefined
    function onKey(event) {
      if (event.key === 'Escape') {
        setOpen(false)
        menuButtonRef.current?.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open])

  return (
    <div className="min-h-screen bg-canvas text-primary">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 focus:rounded-lg focus:bg-surface focus:px-3 focus:py-2 focus:text-sm focus:font-semibold focus:text-primary focus-ring"
      >
        মূল কন্টেন্টে যান
      </a>
      <Sidebar
        open={open}
        onClose={() => setOpen(false)}
        collapsed={collapsed}
        onToggleCollapse={() => setCollapsed((c) => !c)}
      />

      <div className={`${collapsed ? 'lg:pl-[68px]' : 'lg:pl-[256px]'} transition-[padding-left] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)]`}>
        <header className="sticky top-0 z-20 flex items-center justify-between gap-3 bg-surface border-b border-hairline px-4 py-3 lg:hidden print:hidden">
          <div className="flex items-center gap-3">
            <button
              ref={menuButtonRef}
              type="button"
              aria-label="মেনু খুলুন"
              aria-expanded={open}
              aria-controls="app-sidebar"
              className="rounded-[7px] border border-hairline px-2.5 py-1 text-lg text-primary transition-colors duration-200 hover:bg-subtle focus-ring"
              onClick={() => setOpen(true)}
            >
              ☰
            </button>
            <span className="font-bold text-primary font-display text-sm">
              {institutionName || 'School Management'}
            </span>
          </div>
        </header>

        <main id="main-content" tabIndex={-1} className="mx-auto max-w-6xl px-5 py-7 sm:px-8 lg:px-10 outline-none">
          <div key={location.pathname} className="sms-page-enter">
            <PhoneSetupBanner />
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}
