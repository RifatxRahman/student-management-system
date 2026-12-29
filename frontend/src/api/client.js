let accessToken = null
let unauthorizedHandler = () => {}
let refreshPromise = null

export class ApiError extends Error {
  constructor(status, message, fieldErrors) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors || {}
  }
}

// Session বাতিলের কারণ login পাতায় বোঝাতে ব্যবহার হয়
function sessionEndInfo(serverMessage) {
  if (serverMessage === 'অ্যাকাউন্ট সক্রিয় নয়') {
    return {
      message: 'আপনার অ্যাকাউন্ট নিষ্ক্রিয় করা হয়েছে। তাই আপনাকে লগআউট করা হয়েছে।',
      type: 'error',
    }
  }
  if (serverMessage === 'আবার লগইন করুন') {
    return {
      message: 'আপনার পাসওয়ার্ড রিসেট হয়েছে বা সেশন বাতিল হয়েছে। নতুন পাসওয়ার্ড দিয়ে আবার লগইন করুন।',
      type: 'info',
    }
  }
  return { message: 'সেশন শেষ হয়েছে। আবার লগইন করুন।', type: 'info' }
}

function canRetryWithRefresh(path) {
  if (!path.startsWith('/api/auth/')) return true
  return path === '/api/auth/me' || path === '/api/auth/me/phone'
}

export function setAccessToken(token) {
  accessToken = token
}

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

async function parseError(res) {
  let body = null
  try {
    body = await res.json()
  } catch {
    // উত্তরে কোনো লেখা নেই
  }
  const fieldSummary = body?.fieldErrors
    ? Object.entries(body.fieldErrors)
        .map(([k, v]) => `${k}: ${v}`)
        .join(', ')
    : ''
  const message =
    (body?.message && body.message !== 'Validation failed' ? body.message : '') ||
    fieldSummary ||
    (res.status >= 500
      ? `সার্ভার ত্রুটি (HTTP ${res.status}) — ব্যাকএন্ড চালু আছে কি না ও লগ দেখুন`
      : `অনুরোধ ব্যর্থ হয়েছে (HTTP ${res.status})`)
  return new ApiError(res.status, message, body?.fieldErrors)
}

async function doRefresh() {
  const res = await fetch('/api/auth/refresh', {
    method: 'POST',
    credentials: 'same-origin',
  })
  if (!res.ok) {
    throw await parseError(res)
  }
  const data = await res.json()
  accessToken = data.accessToken
  return data
}

// একসাথে দুবার ডাকা হলেও আসল অনুরোধ যায় একটাই
// (নইলে Backend-এর "পুরনো চাবি আবার এসেছে" সুরক্ষা ভুল করে লগআউট করে দিত)
export function refreshSession() {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

// খোলা tab-এ session এখনো বৈধ কি না দেখে (হালকা ২০৪ endpoint); বৈধ না হলে কারণসহ তথ্য দেয়
export async function checkSessionAlive() {
  const headers = {}
  if (accessToken) {
    headers.Authorization = `Bearer ${accessToken}`
  }
  const res = await fetch('/api/auth/session', { headers, credentials: 'same-origin' })
  if (res.ok || res.status !== 401) {
    return null
  }
  let serverMessage = ''
  try {
    const body = await res.clone().json()
    serverMessage = body?.message || ''
  } catch {
    // উত্তরে কোনো লেখা নেই
  }
  try {
    await refreshSession()
    return null
  } catch {
    return sessionEndInfo(serverMessage)
  }
}

// সব অনুরোধ এই এক জায়গা দিয়ে যায়
//   form = true  : body হলো FormData (ছবি আপলোড)
//   as = 'blob'  : উত্তর ফাইল হিসেবে আনা (ছবি দেখা)
async function request(path, { method = 'GET', body, form = false, as = 'json', auth = true, retry = true } = {}) {
  const headers = {}
  let payload
  if (body !== undefined) {
    if (form) {
      payload = body // FormData: ব্রাউজার নিজে Content-Type (boundary-সহ) বসায়
    } else {
      headers['Content-Type'] = 'application/json'
      payload = JSON.stringify(body)
    }
  }
  if (auth && accessToken) {
    headers.Authorization = `Bearer ${accessToken}`
  }

  const res = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    body: payload,
  })

  // টোকেনের মেয়াদ শেষ হলে একবার নতুন টোকেন এনে আবার চেষ্টা
  if (res.status === 401 && auth && retry && canRetryWithRefresh(path)) {
    let serverMessage = ''
    try {
      const errorBody = await res.clone().json()
      serverMessage = errorBody?.message || ''
    } catch {
      // উত্তরে কোনো লেখা নেই
    }
    try {
      await refreshSession()
    } catch {
      accessToken = null
      const ended = sessionEndInfo(serverMessage)
      unauthorizedHandler(ended)
      throw new ApiError(401, ended.message)
    }
    return request(path, { method, body, form, as, auth, retry: false })
  }

  if (!res.ok) {
    throw await parseError(res)
  }
  if (res.status === 204) {
    return null
  }
  return as === 'blob' ? res.blob() : res.json()
}

export function api(path, options) {
  return request(path, options)
}

export function apiUpload(path, formData) {
  return request(path, { method: 'POST', body: formData, form: true })
}

export function apiBlob(path) {
  return request(path, { as: 'blob' })
}