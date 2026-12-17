import { useState } from 'react'
import { Outlet, useLocation } from 'react-router'
import { useInstitutionName } from '../hooks/useInstitution.js'
import Sidebar from './Sidebar.jsx'

export default function Layout() {
  const [open, setOpen] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const location = useLocation()
  const institutionName = useInstitutionName()

  return (
    <div className="min-h-screen bg-canvas text-primary">
      <Sidebar
        open={open}
        onClose={() => setOpen(false)}
        collapsed={collapsed}
        onToggleCollapse={() => setCollapsed((c) => !c)}
      />

      <div className={`${collapsed ? 'lg:pl-[68px]' : 'lg:pl-[256px]'} transition-[padding-left] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)]`}>
        <header className="sticky top-0 z-20 flex items-center justify-between gap-3 bg-surface border-b border-hairline px-4 py-3 lg:hidden print:hidden">
          <div className="flex items-center gap-3">
            <button
              type="button"
              aria-label="মেনু খুলুন"
              className="rounded-[7px] border border-hairline px-2.5 py-1 text-lg text-primary transition-colors duration-200 hover:bg-subtle focus-ring"
              onClick={() => setOpen(true)}
            >
              ☰
            </button>
            <span className="font-bold text-primary font-display text-sm">
              {institutionName || 'School Management'}
            </span>
          </div>
        </header>

        <main className="mx-auto max-w-6xl px-5 py-7 sm:px-8 lg:px-10">
          <div key={location.pathname} className="sms-page-enter">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}