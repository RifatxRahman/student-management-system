import { useEffect, useState } from 'react'
import { apiBlob } from '../../api/client.js'

const EMPTY_ASSETS = { logo: null, watermark: null, signature: null, seal: null }

export function parseTemplateConfig(template, fallback = {}) {
  if (!template?.configJson) return { ...fallback }
  try {
    const parsed = JSON.parse(template.configJson)
    return { ...fallback, ...parsed }
  } catch {
    return { ...fallback }
  }
}

export function useInstitutionAssets(institution, versionKey = '') {
  const [state, setState] = useState({ key: '', assets: EMPTY_ASSETS })

  const instId = institution?.id
  const hasLogo = Boolean(institution?.hasLogo)
  const hasWatermark = Boolean(institution?.hasWatermark)
  const hasSignature = Boolean(institution?.hasSignature)
  const hasSeal = Boolean(institution?.hasSeal)
  const requestKey = instId ? `${instId}:${hasLogo}:${hasWatermark}:${hasSignature}:${hasSeal}:${versionKey}` : ''

  useEffect(() => {
    if (!instId) return undefined
    let cancelled = false
    const urlsToRevoke = []

    const entries = [
      ['logo', hasLogo, 'LOGO'],
      ['watermark', hasWatermark, 'WATERMARK'],
      ['signature', hasSignature, 'SIGNATURE'],
      ['seal', hasSeal, 'SEAL'],
    ]

    Promise.all(
      entries.map(async ([key, enabled, kind]) => {
        if (!enabled) return [key, null]
        try {
          const blob = await apiBlob(`/api/institutions/${instId}/assets/${kind}`)
          const url = URL.createObjectURL(blob)
          urlsToRevoke.push(url)
          return [key, url]
        } catch {
          return [key, null]
        }
      }),
    ).then((pairs) => {
      if (cancelled) {
        urlsToRevoke.forEach((u) => URL.revokeObjectURL(u))
        return
      }
      setState({ key: requestKey, assets: Object.fromEntries(pairs) })
    })

    return () => {
      cancelled = true
      urlsToRevoke.forEach((u) => URL.revokeObjectURL(u))
    }
  }, [instId, hasLogo, hasWatermark, hasSignature, hasSeal, versionKey, requestKey])

  return requestKey && state.key === requestKey ? state.assets : EMPTY_ASSETS
}

export function getBorderWrapperStyle(borderStyle, accentColor = '#212121') {
  switch (borderStyle) {
    case 'ornate':
      return {
        border: `3px double ${accentColor}`,
        outline: `1px solid ${accentColor}`,
        outlineOffset: '4px',
      }
    case 'double':
      return {
        border: `4px double ${accentColor}`,
      }
    case 'classic':
      return {
        border: `1.5px solid ${accentColor}`,
      }
    case 'clean':
    default:
      return {
        border: '1px solid #d1d5db',
      }
  }
}
