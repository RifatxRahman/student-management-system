import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, checkSessionAlive, refreshSession, setAccessToken, setUnauthorizedHandler } from '../api/client.js'
import { AuthContext } from './AuthContext.js'

// Adaptive polling: নিষ্ক্রিয় visible tab-এ ২ সেকেন্ড থেকে ধীরে ধীরে ৩০ সেকেন্ড পর্যন্ত
const CHECK_DELAYS_MS = [2000, 5000, 10000, 20000, 30000]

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

  // Admin পাসওয়ার্ড রিসেট বা অ্যাকাউন্ট নিষ্ক্রিয় করলে খোলা tab নিজে থেকেই লগআউট হয়।
  // Hidden tab-এ polling বন্ধ থাকে; ফিরলে বা কাজ করলে সঙ্গে সঙ্গে/২ সেকেন্ডে check হয়।
  useEffect(() => {
    if (!userId || mustChangePassword) {
      return undefined
    }
    let cancelled = false
    let inFlight = false
    let checkAgain = false
    let step = 0
    let lastActivityAt = 0
    let timer = null
    let timerDelay = null

    // শেষ ৫ সেকেন্ডে কোনো কাজ হলে tab-টা সক্রিয় ধরা হয়
    function isActive() {
      return Date.now() - lastActivityAt < 5000
    }

    function clearTimer() {
      if (timer !== null) {
        window.clearTimeout(timer)
        timer = null
      }
      timerDelay = null
    }

    function scheduleNext() {
      clearTimer()
      if (cancelled || document.visibilityState !== 'visible') return
      timerDelay = CHECK_DELAYS_MS[isActive() ? 0 : step]
      timer = window.setTimeout(() => {
        timer = null
        timerDelay = null
        if (!isActive()) {
          step = Math.min(step + 1, CHECK_DELAYS_MS.length - 1)
        }
        runCheck()
      }, timerDelay)
    }

    async function runCheck() {
      if (cancelled || document.visibilityState !== 'visible') return
      if (inFlight) {
        checkAgain = true
        return
      }
      inFlight = true
      try {
        const ended = await checkSessionAlive()
        if (!cancelled && ended) {
          clearTimer()
          setAccessToken(null)
          setNotice(ended.message)
          setNoticeType(ended.type)
          setUser(null)
          return
        }
      } catch {
        // নেটওয়ার্ক সমস্যায় session মুছে ফেলা হয় না
      } finally {
        inFlight = false
      }
      if (cancelled) return
      if (checkAgain) {
        checkAgain = false
        runCheck()
        return
      }
      scheduleNext()
    }

    // Tab ফিরলে বা focus পেলে সঙ্গে সঙ্গে check, আবার ২ সেকেন্ডের ছন্দে
    function checkNow() {
      step = 0
      clearTimer()
      if (document.visibilityState !== 'visible') return
      if (inFlight) {
        checkAgain = true
        return
      }
      runCheck()
    }

    // কোনো কাজ (click, key, touch, scroll) হলে আবার ২ সেকেন্ডের দ্রুত check-এ ফেরা
    function onActivity() {
      lastActivityAt = Date.now()
      step = 0
      if (document.visibilityState !== 'visible' || inFlight) return
      // ইতিমধ্যে ২ সেকেন্ডের timer চললে সেটা নষ্ট করা যায় না,
      // নইলে বারবার কাজ করলে check কখনোই হয় না
      if (timer !== null && timerDelay !== null && timerDelay <= CHECK_DELAYS_MS[0]) return
      scheduleNext()
    }

    function onVisibility() {
      if (document.visibilityState === 'visible') {
        checkNow()
      } else {
        clearTimer()
      }
    }

    document.addEventListener('visibilitychange', onVisibility)
    window.addEventListener('focus', checkNow)
    const activityEvents = ['pointerdown', 'keydown', 'touchstart', 'wheel']
    activityEvents.forEach((event) => window.addEventListener(event, onActivity, { passive: true }))
    scheduleNext()
    return () => {
      cancelled = true
      clearTimer()
      document.removeEventListener('visibilitychange', onVisibility)
      window.removeEventListener('focus', checkNow)
      activityEvents.forEach((event) => window.removeEventListener(event, onActivity))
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