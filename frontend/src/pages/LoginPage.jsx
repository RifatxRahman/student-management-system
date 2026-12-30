import { useState } from 'react'
import { Navigate, useLocation } from 'react-router'
import { api } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { Alert, Button, Card, TextField } from '../components/ui.jsx'
import { cachedInstitutionName } from '../hooks/useInstitution.js'

export default function LoginPage() {
  const { user, login, notice, noticeType, clearNotice } = useAuth()
  const location = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [capsLock, setCapsLock] = useState(false)

  // পাসওয়ার্ড ভুলে গেলে: ইউজারনেম → SMS কোড → নতুন পাসওয়ার্ড
  const [mode, setMode] = useState('login') // 'login' | 'forgot'
  const [forgotStep, setForgotStep] = useState(1) // 1 = ইউজারনেম, 2 = কোড ও নতুন পাসওয়ার্ড
  const [forgotUsername, setForgotUsername] = useState('')
  const [forgotInfo, setForgotInfo] = useState('')
  const [forgotDemo, setForgotDemo] = useState(false)
  const [otp, setOtp] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [forgotError, setForgotError] = useState('')
  const [forgotBusy, setForgotBusy] = useState(false)
  const [resetDone, setResetDone] = useState('')

  // লগইন হয়ে গেলে নিজে থেকে ঠিক জায়গায় পাঠিয়ে দেয়
  if (user) {
    const fromPath = location.state?.from?.pathname
    const target = fromPath && fromPath !== '/change-password' ? fromPath : '/'
    return <Navigate to={user.mustChangePassword ? '/change-password' : target} replace />
  }

  // Caps Lock চালু থাকলে পাসওয়ার্ড ঘরে ছোট সতর্কতা দেখাই
  function checkCapsLock(event) {
    setCapsLock(typeof event.getModifierState === 'function' && event.getModifierState('CapsLock'))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    clearNotice()
    setError('')
    setSubmitting(true)
    try {
      await login(username.trim(), password)
    } catch (err) {
      setError(err.message)
      setSubmitting(false)
    }
  }

  function openForgot() {
    setMode('forgot')
    setForgotStep(1)
    setForgotUsername(username.trim())
    setForgotInfo('')
    setForgotDemo(false)
    setForgotError('')
    setResetDone('')
    setOtp('')
    setNewPassword('')
    setConfirmPassword('')
    setError('')
  }

  function backToLogin() {
    setMode('login')
    setForgotError('')
    setForgotInfo('')
    setForgotStep(1)
    setOtp('')
    setNewPassword('')
    setConfirmPassword('')
  }

  async function requestCode(event) {
    event.preventDefault()
    setForgotError('')
    setForgotBusy(true)
    try {
      const res = await api('/api/auth/forgot-password', {
        method: 'POST',
        body: { username: forgotUsername.trim() },
        auth: false,
      })
      setForgotInfo(res.message)
      setForgotDemo(Boolean(res.demoMode))
      setForgotStep(2)
    } catch (err) {
      setForgotError(err.message)
    } finally {
      setForgotBusy(false)
    }
  }

  async function submitReset(event) {
    event.preventDefault()
    setForgotError('')
    if (!/^[0-9]{6}$/.test(otp.trim())) {
      setForgotError('৬ সংখ্যার কোড দিন')
      return
    }
    if (newPassword !== confirmPassword) {
      setForgotError('দুই জায়গায় একই নতুন পাসওয়ার্ড লিখুন')
      return
    }
    setForgotBusy(true)
    try {
      await api('/api/auth/reset-password', {
        method: 'POST',
        body: {
          username: forgotUsername.trim(),
          otp: otp.trim(),
          newPassword,
        },
        auth: false,
      })
      setUsername(forgotUsername.trim())
      setPassword('')
      setMode('login')
      setForgotStep(1)
      setOtp('')
      setNewPassword('')
      setConfirmPassword('')
      setResetDone('পাসওয়ার্ড রিসেট হয়েছে। নতুন পাসওয়ার্ড দিয়ে লগইন করুন।')
    } catch (err) {
      setForgotError(err.message)
    } finally {
      setForgotBusy(false)
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
      <div className="w-full max-w-sm">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-10 w-10 items-center justify-center rounded-lg bg-accent text-accent-contrast">
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.8} d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
            </svg>
          </div>
          <h1 className="text-2xl font-bold text-primary font-display">
            {cachedInstitutionName() || 'Student Management'}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {mode === 'forgot' ? 'নিজে পাসওয়ার্ড রিসেট করুন' : 'আপনার অ্যাকাউন্টে লগইন করুন'}
          </p>
        </div>

        <Card className="p-7 rounded-xl">
          {mode === 'forgot' ? (
            forgotStep === 1 ? (
              <form onSubmit={requestCode} className="space-y-4">
                {forgotError && <Alert>{forgotError}</Alert>}
                <p className="text-sm text-[var(--ink-secondary)]">
                  আপনার ইউজারনেম লিখুন। অ্যাকাউন্টে নিবন্ধিত মোবাইল নম্বরে ৬ সংখ্যার কোড পাঠানো হবে।
                </p>
                <TextField
                  label="ইউজারনেম"
                  value={forgotUsername}
                  onChange={(event) => setForgotUsername(event.target.value)}
                  autoComplete="username"
                  autoFocus
                  required
                />
                <Button type="submit" className="w-full" disabled={forgotBusy || !forgotUsername.trim()}>
                  {forgotBusy ? 'অপেক্ষা করুন...' : 'কোড পাঠান'}
                </Button>
                <Button type="button" variant="secondary" className="w-full" onClick={backToLogin}>
                  লগইনে ফিরে যান
                </Button>
              </form>
            ) : (
              <form onSubmit={submitReset} className="space-y-4">
                {forgotInfo && <Alert type="info">{forgotInfo}</Alert>}
                {forgotDemo && (
                  <Alert type="info">
                    ডেমো মোড: আসল SMS যায়নি। কোড সার্ভারের লগে লেখা আছে।
                  </Alert>
                )}
                {forgotError && <Alert>{forgotError}</Alert>}
                <TextField
                  label="SMS কোড"
                  value={otp}
                  onChange={(event) => setOtp(event.target.value.replace(/[^0-9]/g, '').slice(0, 6))}
                  hint="মোবাইলে আসা ৬ সংখ্যার কোড"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  autoFocus
                  required
                />
                <TextField
                  label="নতুন পাসওয়ার্ড"
                  type="password"
                  value={newPassword}
                  onChange={(event) => setNewPassword(event.target.value)}
                  hint="কমপক্ষে ১০ অক্ষর, একটি অক্ষর ও একটি সংখ্যা"
                  autoComplete="new-password"
                  required
                />
                <TextField
                  label="নতুন পাসওয়ার্ড আবার লিখুন"
                  type="password"
                  value={confirmPassword}
                  onChange={(event) => setConfirmPassword(event.target.value)}
                  autoComplete="new-password"
                  required
                />
                <Button type="submit" className="w-full" disabled={forgotBusy}>
                  {forgotBusy ? 'অপেক্ষা করুন...' : 'পাসওয়ার্ড রিসেট করুন'}
                </Button>
                <div className="flex items-center justify-between gap-2">
                  <Button type="button" variant="secondary" onClick={backToLogin} disabled={forgotBusy}>
                    লগইনে ফিরে যান
                  </Button>
                  <Button type="button" variant="ghost" onClick={requestCode} disabled={forgotBusy}>
                    আবার কোড পাঠান
                  </Button>
                </div>
              </form>
            )
          ) : (
            <form onSubmit={handleSubmit} className="space-y-4">
              {notice && <Alert type={noticeType}>{notice}</Alert>}
              {resetDone && <Alert type="success">{resetDone}</Alert>}
              {error && <Alert>{error}</Alert>}

              <TextField
                label="ইউজারনেম"
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                autoComplete="username"
                autoFocus
                required
              />
              <TextField
                label="পাসওয়ার্ড"
                type="password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                onKeyUp={checkCapsLock}
                onKeyDown={checkCapsLock}
                onBlur={() => setCapsLock(false)}
                autoComplete="current-password"
                required
              />
              {capsLock && (
                <p role="status" className="text-xs font-medium text-status-warn">
                  ক্যাপস লক (Caps Lock) চালু আছে
                </p>
              )}

              <Button type="submit" className="w-full" disabled={submitting}>
                {submitting ? 'অপেক্ষা করুন...' : 'লগইন'}
              </Button>
              <button
                type="button"
                onClick={openForgot}
                className="block w-full text-center text-sm text-[var(--ink-secondary)] hover:text-primary underline-offset-2 hover:underline"
              >
                পাসওয়ার্ড ভুলে গেছেন?
              </button>
            </form>
          )}
        </Card>
      </div>
    </div>
  )
}
