import { useEffect } from 'react'
import { useQuery } from './useQuery.js'

const CACHE_KEY = 'sms.institutionName'

/**
 * UX-03: লগইন করা অবস্থায় `/api/institution` থেকে প্রতিষ্ঠানের নাম আনে,
 * আর পরের লগইন পাতায় দেখানোর জন্য cache-এ রেখে দেয়।
 */
export function useInstitutionName() {
  const { data } = useQuery('/api/institution')
  const name = data?.name || ''

  useEffect(() => {
    if (!name) return
    try {
      window.localStorage.setItem(CACHE_KEY, name)
    } catch {
      // localStorage বন্ধ থাকলেও কিছু ভাঙবে না
    }
  }, [name])

  return name
}

/** লগইনের আগে API ডাকা যায় না, তাই শেষ দেখা প্রতিষ্ঠানের নামটাই cache থেকে নেওয়া হয়। */
export function cachedInstitutionName() {
  try {
    return window.localStorage.getItem(CACHE_KEY) || ''
  } catch {
    return ''
  }
}
