/** blob থেকে ফাইল নামায় — download কোড এক জায়গায় থাকে। */
export function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  a.remove()
  // পরের tick-এ ছাড়ি: সঙ্গে সঙ্গে revoke করলে কিছু ব্রাউজারে download বাতিল হয়ে যায়
  setTimeout(() => URL.revokeObjectURL(url), 0)
}
