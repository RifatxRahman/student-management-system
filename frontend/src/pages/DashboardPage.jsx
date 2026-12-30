import { useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { Badge, Card, LoadState, PageHeader } from '../components/ui.jsx'
import { useQuery } from '../hooks/useQuery.js'
import { bnNumber, formatDate, formatInstantDate } from '../utils/format.js'
import ParentPortalPage from './ParentPortalPage.jsx'
import StudentPortalPage from './StudentPortalPage.jsx'

function StatCard({ title, value, subtitle, icon, to }) {
  // If value is non-numeric status string (e.g. 'নেওয়া হয়নি' or 'আজ ছুটি'), size down gracefully
  const isStatusText = typeof value === 'string' && (value.includes('নেওয়া হয়নি') || value.includes('আজ ছুটি'))

  const content = (
    <Card className="relative overflow-hidden p-5 transition-[box-shadow,border-color] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] hover:shadow-md focus-ring">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <p className="text-[13px] font-medium text-muted">{title}</p>
          <div className="mt-2">
            {isStatusText ? (
              <div className="flex items-center gap-2">
                <span className="h-2 w-2 rounded-full bg-status-warn" aria-hidden="true" />
                <span className="text-base font-semibold text-muted font-display">
                  {value}
                </span>
              </div>
            ) : (
              <p className="text-3xl font-bold tracking-tight text-primary font-display tabular-nums">
                {value}
              </p>
            )}
          </div>
          {subtitle && (
            <p className="mt-1.5 text-xs text-muted font-normal truncate">{subtitle}</p>
          )}
        </div>
        <div className="text-muted shrink-0 pt-0.5" aria-hidden="true">
          {icon}
        </div>
      </div>
    </Card>
  )

  return to ? (
    <Link to={to} className="block rounded-2xl focus-ring">
      {content}
    </Link>
  ) : (
    content
  )
}

function AttendanceChart({ data }) {
  if (!data || data.length === 0) {
    return <p className="py-8 text-center text-sm text-muted">হাজিরার তথ্য পাওয়া যায়নি।</p>
  }

  return (
    <div className="space-y-4">
      {/* Chart Canvas with Hairline Baseline */}
      <div className="flex items-end justify-between gap-2 pt-6 pb-2 border-b border-hairline min-h-[160px]">
        {data.map((item, idx) => {
          const pct = item.percentage != null ? Number(item.percentage) : 0
          const hasData = item.percentage != null && pct > 0
          const heightPercent = hasData ? Math.max(pct, 6) : 0
          const isGood = pct >= 80

          return (
            <div key={idx} className="group relative flex flex-1 flex-col items-center gap-2">
              {/* Tooltip on hover */}
              <div className="absolute -top-10 hidden rounded-lg solid-panel px-2.5 py-1 text-xs font-mono text-primary group-hover:block z-20 whitespace-nowrap shadow-md">
                {item.date}: {pct.toFixed(1)}% (উপস্থিত: {item.present}, অনুপস্থিত: {item.absent})
              </div>

              {/* Bar Container */}
              <div className="flex h-36 w-full max-w-[2.25rem] items-end rounded-t bg-subtle">
                {hasData ? (
                  <div
                    style={{ height: `${heightPercent}%` }}
                    className={`w-full rounded-t transition-[height] duration-500 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                      isGood ? 'bg-primary' : 'bg-primary/40'
                    }`}
                  />
                ) : (
                  /* Designed Quiet Baseline for 0 or empty values */
                  <div className="w-full h-[2px] bg-hairline" />
                )}
              </div>

              {/* Day Label & Value */}
              <span className="text-[13px] font-medium text-muted">{item.dayName}</span>
              <span className="text-[11px] text-muted font-mono tabular-nums">
                {item.percentage != null ? `${Math.round(pct)}%` : '—'}
              </span>
            </div>
          )
        })}
      </div>

      {/* Legend with plain hairline */}
      <div className="flex items-center justify-between text-xs text-muted pt-1">
        <span className="flex items-center gap-2 font-medium">
          <span className="h-2.5 w-2.5 rounded-full bg-primary" aria-hidden="true" /> ৮০%+ উপস্থিতি
        </span>
        <span className="flex items-center gap-2 font-medium">
          <span className="h-2.5 w-2.5 rounded-full bg-primary/40" aria-hidden="true" /> ৮০% এর কম
        </span>
      </div>
    </div>
  )
}

const MONTH_SHORT_BN = ['জানু', 'ফেব', 'মার্চ', 'এপ্রি', 'মে', 'জুন', 'জুলা', 'আগ', 'সেপ্ট', 'অক্টো', 'নভে', 'ডিসে']

function monthShort(yearMonth) {
  const month = Number(String(yearMonth ?? '').slice(5, 7))
  return MONTH_SHORT_BN[month - 1] ?? yearMonth
}

// ছোট বার চার্ট (ভর্তি ও ফি আদায়ের মাসিক ধারা দেখানোর জন্য)
function TrendBars({ title, subtitle, rows, valueKey, formatValue, emptyText }) {
  const max = Math.max(...rows.map((row) => Number(row[valueKey] || 0)), 1)
  return (
    <Card className="p-6">
      <div className="border-b border-hairline pb-4">
        <h3 className="text-base font-bold text-primary font-display">{title}</h3>
        <p className="text-xs text-muted mt-0.5">{subtitle}</p>
      </div>
      {rows.length === 0 ? (
        <p className="py-8 text-center text-sm text-muted">{emptyText}</p>
      ) : (
        <div className="flex items-end justify-between gap-2 pt-6 pb-2 border-b border-hairline min-h-[160px]">
          {rows.map((row) => {
            const value = Number(row[valueKey] || 0)
            const heightPercent = value > 0 ? Math.max((value / max) * 100, 6) : 0
            return (
              <div key={row.month} className="group relative flex flex-1 flex-col items-center gap-2">
                <div className="absolute -top-9 hidden rounded-lg solid-panel px-2.5 py-1 text-xs font-mono text-primary group-hover:block z-20 whitespace-nowrap shadow-md">
                  {formatValue(value)}
                </div>
                <div className="flex h-36 w-full max-w-[2.5rem] items-end rounded-t bg-subtle">
                  {value > 0 ? (
                    <div
                      style={{ height: `${heightPercent}%` }}
                      className="w-full rounded-t bg-primary transition-[height] duration-500 ease-[cubic-bezier(0.22,1,0.36,1)]"
                    />
                  ) : (
                    <div className="w-full h-[2px] bg-hairline" />
                  )}
                </div>
                <span className="text-[13px] font-medium text-muted">{monthShort(row.month)}</span>
                <span className="text-[11px] text-muted font-mono tabular-nums">{formatValue(value)}</span>
              </div>
            )
          })}
        </div>
      )}
    </Card>
  )
}

const STAFF_LINKS = {
  STAFF: [
    { to: '/documents/due-list', title: 'বকেয়া তালিকা (Due List)', desc: 'শ্রেণি ও সেশন অনুযায়ী বকেয়া দেখুন ও প্রিন্ট করুন' },
    { to: '/documents/id-cards', title: 'শিক্ষার্থী আইডি কার্ড', desc: 'শিক্ষার্থীদের আইডি কার্ড প্রিন্ট করুন' },
    { to: '/certificates', title: 'সার্টিফিকেট ও প্রশংসাপত্র', desc: 'সার্টিফিকেট তৈরি ও প্রিন্ট করুন' },
  ],
  ACCOUNTANT: [
    { to: '/documents/due-list', title: 'বকেয়া তালিকা (Due List)', desc: 'শ্রেণি ও সেশন অনুযায়ী বকেয়া দেখুন ও প্রিন্ট করুন' },
  ],
}

function StaffHome({ user }) {
  const notices = useQuery('/api/notices/active')
  const sessions = useQuery('/api/lookups/sessions')
  const activeNotices = notices.data ?? []
  const activeSession = (sessions.data ?? []).find((s) => s.active)
  const links = STAFF_LINKS[user.role] ?? []
  const roleLabel = user.role === 'ACCOUNTANT' ? 'হিসাবরক্ষক' : 'অফিস সহকারী'

  return (
    <div className="space-y-6">
      <PageHeader
        title={`স্বাগতম, ${user.fullName}`}
        subtitle={`${roleLabel} · সেশন: ${activeSession?.name ?? (sessions.loading ? '...' : 'কোনো সক্রিয় সেশন নেই')}`}
      />

      {activeNotices.length > 0 && (
        <div className="flex items-center gap-3 overflow-hidden rounded-xl border border-hairline bg-surface px-3 py-2 text-xs">
          <span className="shrink-0 rounded-md bg-accent px-2 py-0.5 text-[11px] font-semibold text-accent-contrast">
            নোটিশ
          </span>
          <div className="sms-marquee-wrap min-w-0 flex-1 overflow-hidden">
            <div className="sms-marquee-track notice-content gap-12 text-primary font-medium">
              <span>{activeNotices.map((n) => n.title).join('   ★   ')}</span>
              <span aria-hidden="true">{activeNotices.map((n) => n.title).join('   ★   ')}</span>
            </div>
          </div>
        </div>
      )}

      <Card className="p-6">
        <h3 className="border-b border-hairline pb-4 text-base font-bold text-primary font-display">
          কুইক অ্যাকশন
        </h3>
        <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {links.map((item) => (
            <Link
              key={item.to}
              to={item.to}
              className="rounded-xl border border-hairline bg-subtle px-4 py-3.5 transition-colors hover:bg-surface-hover focus-ring"
            >
              <p className="text-sm font-semibold text-primary">{item.title}</p>
              <p className="mt-1 text-xs text-muted">{item.desc}</p>
            </Link>
          ))}
        </div>
      </Card>
    </div>
  )
}

export default function DashboardPage() {
  const { user } = useAuth()
  if (user?.role === 'GUARDIAN') {
    return <ParentPortalPage />
  }
  if (user?.role === 'STUDENT') {
    return <StudentPortalPage />
  }
  if (user?.role === 'STAFF' || user?.role === 'ACCOUNTANT') {
    return <StaffHome user={user} />
  }
  return <StaffDashboard user={user} />
}

function StaffDashboard({ user }) {
  const isAdmin = user?.role === 'ADMIN'
  const [institutionId, setInstitutionId] = useState('')
  const institutions = useQuery(isAdmin ? '/api/institutions' : null)
  const { data, loading, error } = useQuery(
    `/api/dashboard/summary${institutionId ? `?institutionId=${institutionId}` : ''}`,
  )
  const notices = useQuery('/api/notices/active')
  const myAssignments = useQuery(user?.role === 'TEACHER' ? '/api/teachers/me/assignments' : null)
  const branchOptions = institutions.data ?? []
  const selectedBranch = branchOptions.find((b) => String(b.id) === institutionId)

  const stats = data?.stats
  const trend = data?.attendanceTrend ?? []
  const activities = data?.recentActivities ?? []
  const holidays = data?.upcomingHolidays ?? []
  const activeNotices = notices.data ?? []
  const assignments = myAssignments.data ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title={`স্বাগতম, ${user.fullName}`}
        subtitle={
          isAdmin
            ? `সেশন: ${stats?.currentSessionName ?? '...'} · ${selectedBranch ? `শাখা: ${selectedBranch.name}` : 'আজকের সম্পূর্ণ চিত্র'}`
            : `সেশন: ${stats?.currentSessionName ?? '...'} · আপনার বরাদ্দ ক্লাসের চিত্র`
        }
        action={
          isAdmin && branchOptions.length > 1 ? (
            <label className="flex items-center gap-2 text-xs text-muted">
              শাখা:
              <select
                aria-label="শাখা বাছুন"
                value={institutionId}
                onChange={(event) => setInstitutionId(event.target.value)}
                className="rounded-xl border border-hairline bg-surface px-3 py-2 text-sm text-primary focus-ring"
              >
                <option value="">সব শাখা</option>
                {branchOptions.map((b) => (
                  <option key={b.id} value={String(b.id)}>
                    {b.name}
                  </option>
                ))}
              </select>
            </label>
          ) : null
        }
      />

      {activeNotices.length > 0 && (
        <div className="flex items-center gap-3 overflow-hidden rounded-xl border border-hairline bg-surface px-3 py-2 text-xs">
          <span className="shrink-0 rounded-md bg-accent px-2 py-0.5 text-[11px] font-semibold text-accent-contrast">
            নোটিশ
          </span>
          <div className="sms-marquee-wrap min-w-0 flex-1 overflow-hidden">
            <div className="sms-marquee-track notice-content gap-12 text-primary font-medium">
              <span>{activeNotices.map((n) => n.title).join('   ★   ')}</span>
              <span aria-hidden="true">{activeNotices.map((n) => n.title).join('   ★   ')}</span>
            </div>
          </div>
          {user.role === 'ADMIN' && (
            <Link to="/notices" className="shrink-0 rounded text-[11px] font-semibold text-muted hover:text-primary transition-colors focus-ring">
              পরিচালনা →
            </Link>
          )}
        </div>
      )}

      {user?.role === 'TEACHER' && (
        <Card className="p-5">
          <div className="flex items-center justify-between border-b border-hairline pb-3">
            <div>
              <h3 className="text-base font-bold text-primary font-display">আপনার ক্লাস ও বিষয়</h3>
              <p className="text-xs text-muted mt-0.5">Admin আপনার জন্য যে ক্লাস, সেকশন ও বিষয় বরাদ্দ করেছেন</p>
            </div>
            <Link to="/attendance" className="rounded text-xs font-semibold text-muted hover:text-primary transition-colors focus-ring">
              হাজিরা নিন →
            </Link>
          </div>
          {myAssignments.loading ? (
            <p className="py-4 text-sm text-muted">লোড হচ্ছে...</p>
          ) : assignments.length === 0 ? (
            <p className="py-4 text-sm text-muted">
              আপনার জন্য কোনো ক্লাস বরাদ্দ নেই। Admin-এর সাথে যোগাযোগ করুন।
            </p>
          ) : (
            <ul className="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
              {assignments.map((a) => (
                <li
                  key={a.id}
                  className="rounded-xl border border-hairline bg-subtle px-3.5 py-2.5 text-sm"
                >
                  <p className="font-semibold text-primary">
                    {a.className} / {a.sectionName}
                  </p>
                  <p className="mt-0.5 text-xs text-muted">
                    {a.subjectName} · {a.sessionName}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </Card>
      )}

      <LoadState loading={loading} error={error}>
        {data && (
          <>
            {/* ১. স্ট্যাটাস কার্ডস (৪টি সুষম কার্ড, নম্বর হিরো, ক্লিন লাইন আইকন) */}
            <div className={`grid gap-4 sm:grid-cols-2 ${isAdmin ? 'lg:grid-cols-4' : 'lg:grid-cols-3'}`}>
              <StatCard
                title={isAdmin ? 'মোট শিক্ষার্থী' : 'আমার শিক্ষার্থী'}
                value={stats.totalStudents}
                subtitle={isAdmin ? 'সকল শ্রেণিতে নিবন্ধিত' : 'আপনার বরাদ্দ ক্লাসের শিক্ষার্থী'}
                to={isAdmin ? '/students' : '/attendance'}
                icon={
                  <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
                  </svg>
                }
              />

              {isAdmin && (
                <StatCard
                  title="মোট শিক্ষক"
                  value={stats.totalTeachers}
                  subtitle="সক্রিয় শিক্ষক ও কর্মী"
                  to="/teachers"
                  icon={
                    <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M21 13.255A23.931 23.931 0 0112 15c-3.183 0-6.22-.62-9-1.745M16 6V4a2 2 0 00-2-2h-4a2 2 0 00-2 2v2m4 6h.01M5 20h14a2 2 0 002-2V8a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
                    </svg>
                  }
                />
              )}

              <StatCard
                title="আজকের উপস্থিতি"
                value={
                  stats.isHolidayToday
                    ? 'আজ ছুটি'
                    : stats.todayAttendancePercent != null
                      ? `${Number(stats.todayAttendancePercent).toFixed(1)}%`
                      : 'নেওয়া হয়নি'
                }
                subtitle={
                  stats.isHolidayToday
                    ? 'সাপ্তাহিক বা সরকারি ছুটি'
                    : `উপস্থিত: ${stats.todayPresent} · অনুপস্থিত: ${stats.todayAbsent}`
                }
                to="/attendance"
                icon={
                  <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                  </svg>
                }
              />

              <StatCard
                title={isAdmin ? 'মোট শ্রেণি ও সেকশন' : 'আমার সেকশন'}
                value={stats.totalClasses}
                subtitle={isAdmin ? 'চলমান অ্যাকাডেমিক ক্লাস' : 'আপনার বরাদ্দ সেকশন'}
                to={isAdmin ? '/classes' : '/attendance'}
                icon={
                  <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
                  </svg>
                }
              />
            </div>

            {/* ২. মাঝের সেকশন: চার্ট ও কুইক অ্যাকশন */}
            <div className="grid gap-6 lg:grid-cols-3">
              {/* ৭ দিনের উপস্থিতি ট্রেন্ড চার্ট */}
              <Card className="p-6 lg:col-span-2">
                <div className="flex items-center justify-between border-b border-hairline pb-4">
                  <div>
                    <h3 className="text-base font-bold text-primary font-display">
                      গত ৭ দিনের উপস্থিতির ট্রেন্ড
                    </h3>
                    <p className="text-xs text-muted mt-0.5">কর্মদিবসগুলোর গড় উপস্থিতির শতকরা হার</p>
                  </div>
                  <Link
                    to="/attendance/report"
                    className="rounded text-xs font-semibold text-muted hover:text-primary transition-colors focus-ring"
                  >
                    মাসিক রিপোর্ট →
                  </Link>
                </div>
                <AttendanceChart data={trend} />
              </Card>

              {/* কুইক অ্যাকশন গ্রুপড লিস্ট */}
              <Card className="flex flex-col justify-between p-6">
                <div>
                  <h3 className="text-base font-bold text-primary font-display border-b border-hairline pb-4">
                    কুইক অ্যাকশন
                  </h3>

                  <div className="mt-4 divide-y divide-hairline rounded-xl border border-hairline overflow-hidden">
                    <Link
                      to="/attendance"
                      className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                    >
                      <span className="flex items-center gap-3">
                        <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
                        </svg>
                        আজকের হাজিরা নিন
                      </span>
                      <span className="text-muted text-xs font-bold">→</span>
                    </Link>

                    {isAdmin ? (
                      <>
                        <Link
                          to="/students/new"
                          className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                        >
                          <span className="flex items-center gap-3">
                            <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z" />
                            </svg>
                            নতুন শিক্ষার্থী ভর্তি
                          </span>
                          <span className="text-muted text-xs font-bold">→</span>
                        </Link>

                        <Link
                          to="/notifications"
                          className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                        >
                          <span className="flex items-center gap-3">
                            <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z" />
                            </svg>
                            অভিভাবকের বার্তা পাঠান
                          </span>
                          <span className="text-muted text-xs font-bold">→</span>
                        </Link>
                      </>
                    ) : (
                      <>
                        <Link
                          to="/exams/marks"
                          className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                        >
                          <span className="flex items-center gap-3">
                            <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z" />
                            </svg>
                            মার্কস এন্ট্রি
                          </span>
                          <span className="text-muted text-xs font-bold">→</span>
                        </Link>

                        <Link
                          to="/exams/results"
                          className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                        >
                          <span className="flex items-center gap-3">
                            <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" />
                            </svg>
                            ফলাফল দেখুন
                          </span>
                          <span className="text-muted text-xs font-bold">→</span>
                        </Link>
                      </>
                    )}

                    <Link
                      to="/routine"
                      className="flex items-center justify-between px-3.5 py-3 text-sm font-medium text-primary hover:bg-subtle transition-colors focus-ring"
                    >
                      <span className="flex items-center gap-3">
                        <svg className="h-[18px] w-[18px] text-muted" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
                        </svg>
                        ক্লাস রুটিন দেখুন
                      </span>
                      <span className="text-muted text-xs font-bold">→</span>
                    </Link>
                  </div>
                </div>

                {/* শান্ত ইনসেট সহায়িকা ব্লক */}
                <div className="mt-5 rounded-xl border border-hairline bg-subtle p-3.5 text-xs text-muted">
                  <p className="font-semibold text-primary">সহায়িকা</p>
                  <p className="mt-1 leading-relaxed">
                    হাজিরা জমা (ফাইনাল) করার পর পরিবর্তনের জন্য Admin-এর অনুমোদনের প্রয়োজন হবে। মার্কস জমা দেওয়ার পরও বদলাতে Admin-কে পুনরায় খুলতে বলুন।
                  </p>
                </div>
              </Card>
            </div>

            {/* ২ক. অ্যাডমিনের জন্য মাসিক ভর্তি ও ফি আদায়ের ছোট চার্ট */}
            {isAdmin && (
              <div className="grid gap-6 lg:grid-cols-2">
                <TrendBars
                  title="মাসিক ভর্তি (শেষ ৬ মাস)"
                  subtitle="ভর্তির শুরুর তারিখ অনুযায়ী নতুন শিক্ষার্থীর সংখ্যা"
                  rows={data.admissionTrend ?? []}
                  valueKey="count"
                  formatValue={(value) => `${bnNumber(value, 0, 0)} জন`}
                  emptyText="ভর্তির তথ্য পাওয়া যায়নি।"
                />
                <TrendBars
                  title="মাসিক ফি আদায় (শেষ ৬ মাস)"
                  subtitle="বাতিল/রিফান্ড করা রসিদ বাদে মোট আদায়"
                  rows={data.collectionTrend ?? []}
                  valueKey="amount"
                  formatValue={(value) => `৳ ${bnNumber(value, 0, 0)}`}
                  emptyText="আদায়ের তথ্য পাওয়া যায়নি।"
                />
              </div>
            )}

            {/* ৩. নিচের সেকশন: সাম্প্রতিক কার্যক্রম ও আসছে ছুটি */}
            <div className="grid gap-6 lg:grid-cols-2">
              {/* সাম্প্রতিক অডিট কার্যক্রম */}
              <Card className="p-6">
                <div className="flex items-center justify-between border-b border-hairline pb-3.5">
                  <h3 className="text-base font-bold text-primary font-display">
                    সাম্প্রতিক কার্যক্রম
                  </h3>
                  {isAdmin && (
                    <Link
                      to="/audit-logs"
                      className="rounded text-xs font-semibold text-muted hover:text-primary transition-colors focus-ring"
                    >
                      সব অডিট লগ →
                    </Link>
                  )}
                </div>

                {activities.length === 0 ? (
                  <p className="py-8 text-center text-sm text-muted">কোনো সাম্প্রতিক কার্যক্রম পাওয়া যায়নি।</p>
                ) : (
                  <ul className="mt-3 divide-y divide-hairline text-sm">
                    {activities.map((act) => (
                      <li key={act.id} className="py-3">
                        <div className="flex items-center justify-between">
                          <Badge tone="gray">{act.action}</Badge>
                          <span className="text-xs text-muted font-mono">{formatInstantDate(act.createdAt)}</span>
                        </div>
                        <p className="mt-1.5 text-xs text-muted line-clamp-2 leading-relaxed">
                          {act.details}
                        </p>
                      </li>
                    ))}
                  </ul>
                )}
              </Card>

              {/* আসছে ছুটির তালিকা */}
              <Card className="p-6">
                <div className="flex items-center justify-between border-b border-hairline pb-3.5">
                  <h3 className="text-base font-bold text-primary font-display">
                    আসন্ন ছুটির দিন
                  </h3>
                  <Link
                    to={isAdmin ? '/holidays' : '/calendar'}
                    className="rounded text-xs font-semibold text-muted hover:text-primary transition-colors focus-ring"
                  >
                    ছুটির ক্যালেন্ডার →
                  </Link>
                </div>

                {holidays.length === 0 ? (
                  <p className="py-8 text-center text-sm text-muted">সামনে কোনো নির্ধারিত ছুটি নেই।</p>
                ) : (
                  <ul className="mt-3 divide-y divide-hairline text-sm">
                    {holidays.map((h) => (
                      <li key={h.id} className="flex items-center justify-between py-3">
                        <div>
                          <p className="font-semibold text-primary text-sm">{h.name}</p>
                          <p className="text-xs text-muted mt-0.5 font-mono">{formatDate(h.holidayDate)}</p>
                        </div>
                        <Badge tone="amber">ছুটি</Badge>
                      </li>
                    ))}
                  </ul>
                )}
              </Card>
            </div>
          </>
        )}
      </LoadState>
    </div>
  )
}
