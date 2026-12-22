import { saveBlob } from './download.js'

// CSV ঘর: দরকার হলে উদ্ধৃতি দিই, আর Excel-এ সূত্র (formula) চালু হওয়া আটকাই
export function csvField(value) {
  if (value === null || value === undefined) return ''
  let text = String(value)
  if (text.length > 0) {
    const first = text.charAt(0)
    if (
      first === '=' ||
      first === '+' ||
      first === '-' ||
      first === '@' ||
      first === '\t' ||
      first === '\r'
    ) {
      text = `'${text}`
    }
  }
  if (text.includes(',') || text.includes('"') || text.includes('\n') || text.includes('\r')) {
    text = `"${text.replace(/"/g, '""')}"`
  }
  return text
}

// BOM-সহ UTF-8 CSV নামাই, যাতে Excel-এ বাংলা ঠিক দেখায়
export function downloadCsv(headers, rows, filename) {
  const lines = [headers, ...rows].map((cells) => cells.map(csvField).join(','))
  const csv = `\uFEFF${lines.join('\r\n')}\r\n`
  saveBlob(new Blob([csv], { type: 'text/csv;charset=utf-8' }), filename)
}
