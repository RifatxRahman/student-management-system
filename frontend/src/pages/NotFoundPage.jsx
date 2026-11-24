import { Link } from 'react-router'

export default function NotFoundPage() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4 text-center">
      <p className="text-5xl font-bold text-muted font-display tabular-nums">404</p>
      <h1 className="mt-4 text-xl font-bold text-primary font-display">পাতাটি পাওয়া যায়নি</h1>
      <Link to="/" className="mt-4 text-sm font-semibold text-primary hover:underline">
        ← ড্যাশবোর্ডে ফিরুন
      </Link>
    </div>
  )
}