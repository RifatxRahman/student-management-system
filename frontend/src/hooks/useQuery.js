import { useCallback, useEffect, useState } from 'react'
import { api } from '../api/client.js'

// সব মাউন্ট হওয়া query একসাথে আবার চালায় — LoadState-এর "আবার চেষ্টা করুন" বোতাম এটা ডাকে
const reloaders = new Set()

export function reloadAllQueries() {
  for (const reload of reloaders) reload()
}

// path = null হলে কিছু আনে না (loading = false, data = null)
export function useQuery(path) {
  const [result, setResult] = useState({ path: null, data: null, error: null })
  const [tick, setTick] = useState(0)

  useEffect(() => {
    if (!path) return undefined
    let cancelled = false
    api(path)
      .then((data) => {
        if (!cancelled) setResult({ path, data, error: null })
      })
      .catch((error) => {
        if (!cancelled) setResult({ path, data: null, error })
      })
    return () => {
      cancelled = true
    }
  }, [path, tick])

  const reload = useCallback(() => setTick((t) => t + 1), [])

  useEffect(() => {
    reloaders.add(reload)
    return () => {
      reloaders.delete(reload)
    }
  }, [reload])

  // result অন্য ঠিকানার হলে সেটা দেখাই না
  const current = result.path === path
  return {
    data: current ? result.data : null,
    error: current ? result.error : null,
    loading: Boolean(path) && !current,
    reload,
  }
}