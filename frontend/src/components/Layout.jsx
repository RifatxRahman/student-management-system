import { useState } from 'react'
import { Outlet } from 'react-router'
import Sidebar from './Sidebar.jsx'

export default function Layout() {
  const [open, setOpen] = useState(false)

  return (
    <div className="min-h-screen bg-canvas text-primary">
      <Sidebar open={open} onClose={() => setOpen(false)} />

      <div className="lg:pl-[264px]">
        <header className="sticky top-0 z-20 flex items-center gap-3 crisp-panel border-b border-hairline border-x-0 border-t-0 px-4 py-3 lg:hidden">
          <button
            type="button"
            aria-label="মেনু খুলুন"
            className="rounded-xl px-2.5 py-1 text-xl text-primary hover:bg-subtle focus-ring"
            onClick={() => setOpen(true)}
          >
            ☰
          </button>
          <span className="font-bold text-primary font-display">Student Management</span>
        </header>

        <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
          <Outlet />
        </main>
      </div>
    </div>
  )
}