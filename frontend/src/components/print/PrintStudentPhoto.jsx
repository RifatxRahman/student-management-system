import { useEffect, useState } from 'react'
import { apiBlob } from '../../api/client.js'

export default function PrintStudentPhoto({
  studentId,
  hasPhoto,
  name,
  className = 'h-20 w-16',
  placeholderText = 'ছবি',
}) {
  const [loaded, setLoaded] = useState({ studentId: null, url: null })

  useEffect(() => {
    if (!studentId || !hasPhoto) return undefined
    let cancelled = false
    let objUrl = null
    apiBlob(`/api/documents/students/${studentId}/photo`)
      .then((blob) => {
        if (cancelled) return
        objUrl = URL.createObjectURL(blob)
        setLoaded({ studentId, url: objUrl })
      })
      .catch(() => {
        if (!cancelled) setLoaded({ studentId, url: null })
      })
    return () => {
      cancelled = true
      if (objUrl) URL.revokeObjectURL(objUrl)
    }
  }, [studentId, hasPhoto])

  const activeUrl = hasPhoto && loaded.studentId === studentId ? loaded.url : null

  if (activeUrl) {
    return (
      <img
        src={activeUrl}
        alt={name || 'শিক্ষার্থীর ছবি'}
        className={`${className} border border-gray-400 object-cover bg-white`}
      />
    )
  }

  return (
    <div
      className={`${className} flex flex-col items-center justify-center border border-dashed border-gray-400 bg-gray-50 text-[9px] text-gray-400 text-center leading-tight`}
    >
      <span>{placeholderText}</span>
    </div>
  )
}
