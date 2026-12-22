import { useState } from 'react'
import { Navigate, useLocation } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { Alert, Button, Card, TextField } from '../components/ui.jsx'
import { cachedInstitutionName } from '../hooks/useInstitution.js'

export default function LoginPage() {
  const { user, login, notice, clearNotice } = useAuth()
  const location = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [capsLock, setCapsLock] = useState(false)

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

  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas px-4">
      <div className="w-full max-w-sm">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-10 w-10 items-center justify-center rounded-lg bg-accent text-white">
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.8} d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
            </svg>
          </div>
          <h1 className="text-2xl font-bold text-primary font-display">
            {cachedInstitutionName() || 'Student Management'}
          </h1>
          <p className="mt-1 text-sm text-muted">আপনার অ্যাকাউন্টে লগইন করুন</p>
        </div>

        <Card className="p-7 rounded-xl">
          <form onSubmit={handleSubmit} className="space-y-4">
            {notice && <Alert type="success">{notice}</Alert>}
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
          </form>
        </Card>
      </div>
    </div>
  )
}