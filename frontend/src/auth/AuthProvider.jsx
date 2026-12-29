import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, checkSessionAlive, refreshSession, setAccessToken, setUnauthorizedHandler } from '../api/client.js'
import { AuthContext } from './AuthContext.js'

const SESSION_CHECK_MS = 2000

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [notice, setNotice] = useState('')
  const [noticeType, setNoticeType] = useState('success')

  // অ্যাপ খোলার সময়: কুকি দিয়ে আগের লগইন ফিরিয়ে আনার চেষ্টা
  useEffect(() => {
    setUnauthorizedHandler((info) => {
      setAccessToken(null)
      setNotice(info?.message || 'সেশন শেষ হয়েছে। আবার লগইন করুন।')
      setNoticeType(info?.type || 'info')
      setUser(null)
    })
    refreshSession()
      .then((data) => setUser(data.user))
      .catch(() => setUser(null))
      .finally(() => setLoading(false))
  }, [])

  const userId = user?.id
  const mustChangePassword = user?.mustChangePassword

  // Admin পাসওয়ার্ড রিসেট বা অ্যাকাউন্ট নিষ্ক্রিয় করলে খোলা tab নিজে থেকেই লগআউট হয়
  useEffect(() => {
    if (!userId || mustChangePassword) {
      return undefined
    }
    let cancelled = false
    let inFlight = false

    async function check() {
      if (cancelled || inFlight) return
      inFlight = true
      try {
        const ended = await checkSessionAlive()
        if (!cancelled && ended) {
          setAccessToken(null)
          setNotice(ended.message)
          setNoticeType(ended.type)
          setUser(null)
        }
      } catch {
        // নেটওয়ার্ক সমস্যায় session মুছে ফেলা হয় না
      } finally {
        inFlight = false
      }
    }

    const timer = window.setInterval(check, SESSION_CHECK_MS)
    const onVisible = () => {
      if (document.visibilityState === 'visible') check()
    }
    document.addEventListener('visibilitychange', onVisible)
    window.addEventListener('focus', check)
    return () => {
      cancelled = true
      window.clearInterval(timer)
      document.removeEventListener('visibilitychange', onVisible)
      window.removeEventListener('focus', check)
    }
  }, [userId, mustChangePassword])

  const login = useCallback(async (username, password) => {
    const data = await api('/api/auth/login', {
      method: 'POST',
      body: { username, password },
      auth: false,
    })
    setAccessToken(data.accessToken)
    setUser(data.user)
    return data.user
  }, [])

  const logout = useCallback(async () => {
    try {
      await api('/api/auth/logout', { method: 'POST', auth: false })
    } finally {
      setAccessToken(null)
      setUser(null)
    }
  }, [])

  const changePassword = useCallback(async (currentPassword, newPassword) => {
    await api('/api/auth/change-password', {
      method: 'POST',
      body: { currentPassword, newPassword },
    })
    // পাসওয়ার্ড বদলালে Backend সব পুরনো লগইন বাতিল করে, তাই নতুন করে ঢুকতে হবে
    setAccessToken(null)
    setNotice('পাসওয়ার্ড বদলেছে। নতুন পাসওয়ার্ড দিয়ে আবার লগইন করুন।')
    setNoticeType('success')
    setUser(null)
  }, [])

  const clearNotice = useCallback(() => {
    setNotice('')
    setNoticeType('success')
  }, [])

  // লগইন করা অবস্থায় নিজের মোবাইল নম্বর বসানো (নিজে পাসওয়ার্ড রিসেটের SMS-এর জন্য)
  const updatePhone = useCallback(async (phone) => {
    const data = await api('/api/auth/me/phone', { method: 'PUT', body: { phone } })
    setUser(data)
    return data
  }, [])

  const value = useMemo(
    () => ({ user, loading, notice, noticeType, login, logout, changePassword, clearNotice, updatePhone }),
    [user, loading, notice, noticeType, login, logout, changePassword, clearNotice, updatePhone],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}