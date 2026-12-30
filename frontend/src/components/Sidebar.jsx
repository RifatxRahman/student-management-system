import { useEffect, useRef, useState } from 'react'
import { NavLink } from 'react-router'
import { useAuth } from '../auth/useAuth.js'
import { useInstitutionName } from '../hooks/useInstitution.js'
import { useTheme } from '../hooks/useTheme.js'
import { roleLabel } from '../utils/format.js'
import StudentQuickSearch from './StudentQuickSearch.jsx'
import { Badge, Button } from './ui.jsx'

// শিক্ষক শুধু নিজের বরাদ্দ ক্লাসের কাজের পাতাগুলোই দেখবেন
const TEACHER_PATHS = new Set([
  '/',
  '/attendance',
  '/attendance/report',
  '/routine',
  '/calendar',
  '/exams',
  '/exams/marks',
  '/exams/results',
  '/teacher-attendance',
  '/leaves',
])

const GROUPS = [
  {
    title: null,
    items: [
      {
        to: '/',
        label: 'ড্যাশবোর্ড',
        end: true,
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M4 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'শিক্ষার্থী ও হাজিরা',
    items: [
      {
        to: '/students',
        label: 'শিক্ষার্থী',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z" />
          </svg>
        ),
      },
      {
        to: '/guardians',
        label: 'অভিভাবক',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
          </svg>
        ),
      },
      {
        to: '/promotion',
        label: 'সেশন প্রমোশন',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 11l3-3m0 0l3 3m-3-3v8m0-13a9 9 0 110 18 9 9 0 010-18z" />
          </svg>
        ),
      },
      {
        to: '/attendance',
        label: 'হাজিরা',
        end: true,
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
          </svg>
        ),
      },
      {
        to: '/attendance/report',
        label: 'মাসিক রিপোর্ট',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 17v-2m3 2v-4m3 4v-6m2 10H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'একাডেমিক',
    items: [
      {
        to: '/sessions',
        label: 'শিক্ষাবর্ষ (সেশন)',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
          </svg>
        ),
      },
      {
        to: '/classes',
        label: 'ক্লাস ও সেকশন',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4" />
          </svg>
        ),
      },
      {
        to: '/subjects',
        label: 'বিষয়',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
          </svg>
        ),
      },
      {
        to: '/routine',
        label: 'ক্লাস রুটিন',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
          </svg>
        ),
      },
      {
        to: '/calendar',
        label: 'একাডেমিক ক্যালেন্ডার',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
          </svg>
        ),
      },
      {
        to: '/holidays',
        label: 'ছুটির দিন',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'পরীক্ষা ও ফলাফল',
    items: [
      {
        to: '/exams',
        label: 'পরীক্ষা ও ফল',
        roles: ['ADMIN', 'TEACHER'],
        end: true,
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4" />
          </svg>
        ),
      },
      {
        to: '/exam-routine',
        label: 'পরীক্ষার রুটিন',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
          </svg>
        ),
      },
      {
        to: '/exams/admit-cards',
        label: 'প্রবেশপত্র (Admit Card)',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M10 6H5a2 2 0 00-2 2v9a2 2 0 002 2h14a2 2 0 002-2V8a2 2 0 00-2-2h-5m-4 0V5a2 2 0 114 0v1m-4 0a2 2 0 104 0" />
          </svg>
        ),
      },
      {
        to: '/exams/seat-plans',
        label: 'সিট প্ল্যান ও বেঞ্চ স্লিপ',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M4 6a2 2 0 012-2h4a2 2 0 012 2v4a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v4a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h4a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z" />
          </svg>
        ),
      },
      {
        to: '/exams/marks',
        label: 'মার্কস এন্ট্রি',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z" />
          </svg>
        ),
      },
      {
        to: '/exams/results',
        label: 'ফলাফল ও বিশ্লেষণ',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" />
          </svg>
        ),
      },
      {
        to: '/exams/tabulation',
        label: 'ট্যাবুলেশন ও মার্কশিট',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M17 17h2a2 2 0 002-2v-4a2 2 0 00-2-2H5a2 2 0 00-2 2v4a2 2 0 002 2h2m2 4h6a2 2 0 002-2v-4a2 2 0 00-2-2H9a2 2 0 00-2 2v4a2 2 0 002 2zm8-12V5a2 2 0 00-2-2H9a2 2 0 00-2 2v4h10z" />
          </svg>
        ),
      },
      {
        to: '/grade-scale',
        label: 'গ্রেড স্কেল',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M3 6l3 1m0 0l-3 9a5.002 5.002 0 006.001 0M6 7l3 9M6 7l6-2m6 2l3-1m-3 1l-3 9a5.002 5.002 0 006.001 0M18 7l3 9m-3-9l-6-2m0-2v2m0 16V5m0 16H9m3 0h3" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'হিসাব ও ফি',
    items: [
      {
        to: '/fee-structure',
        label: 'ফি সেটআপ ও খাত',
        roles: ['ADMIN', 'ACCOUNTANT'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M7 7h.01M7 3h5c.512 0 1.024.195 1.414.586l7 7a2 2 0 010 2.828l-7 7a2 2 0 01-2.828 0l-7-7A1.994 1.994 0 013 12V7a4 4 0 014-4z" />
          </svg>
        ),
      },
      {
        to: '/fee-collection',
        label: 'ফি আদায় ও ইনভয়েস',
        roles: ['ADMIN', 'ACCOUNTANT', 'STAFF'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M17 9V7a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2m2 4h10a2 2 0 002-2v-6a2 2 0 00-2-2H9a2 2 0 00-2 2v6a2 2 0 002 2zm7-5a2 2 0 11-4 0 2 2 0 014 0z" />
          </svg>
        ),
      },
      {
        to: '/accounts',
        label: 'ব্যয় ও হিসাব বিবরণী',
        roles: ['ADMIN', 'ACCOUNTANT'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 7h6m0 10v-3m-3 3h.01M9 17h.01M9 14h.01M12 14h.01M15 11h.01M12 11h.01M9 11h.01M7 21h10a2 2 0 002-2V5a2 2 0 00-2-2H7a2 2 0 00-2 2v14a2 2 0 002 2z" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'রিপোর্ট ও সার্টিফিকেট',
    items: [
      {
        to: '/documents/due-list',
        label: 'বকেয়া তালিকা (Due List)',
        roles: ['ADMIN', 'ACCOUNTANT', 'STAFF'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9h6m-6 4h6" />
          </svg>
        ),
      },
      {
        to: '/reports',
        label: 'রিপোর্ট ও প্রিন্ট সেন্টার',
        roles: ['ADMIN', 'ACCOUNTANT', 'STAFF'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M17 17h2a2 2 0 002-2v-4a2 2 0 00-2-2H5a2 2 0 00-2 2v4a2 2 0 002 2h2m2 4h6a2 2 0 002-2v-4a2 2 0 00-2-2H9a2 2 0 00-2 2v4a2 2 0 002 2zm8-12V5a2 2 0 00-2-2H9a2 2 0 00-2 2v4h10z" />
          </svg>
        ),
      },
      {
        to: '/documents/id-cards',
        label: 'আইডি কার্ড প্রিন্ট',
        roles: ['ADMIN', 'TEACHER', 'STAFF'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M10 6H5a2 2 0 00-2 2v9a2 2 0 002 2h14a2 2 0 002-2V8a2 2 0 00-2-2h-5m-4 0V5a2 2 0 114 0v1m-4 0a2 2 0 104 0m-5 8a2 2 0 100-4 2 2 0 000 4zm0 0c1.306 0 2.417.835 2.83 2M9 14a3.001 3.001 0 00-2.83 2M15 11h3m-3 4h2" />
          </svg>
        ),
      },
      {
        to: '/certificates',
        label: 'সার্টিফিকেট ও প্রশংসাপত্র',
        roles: ['ADMIN', 'STAFF'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" />
          </svg>
        ),
      },
    ],
  },
  {
    title: 'প্রশাসন ও সেটিংস',
    items: [
      {
        to: '/teachers',
        label: 'শিক্ষক',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z" />
          </svg>
        ),
      },
      {
        to: '/teacher-attendance',
        label: 'শিক্ষক হাজিরা',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01" />
          </svg>
        ),
      },
      {
        to: '/leaves',
        label: 'ছুটির আবেদন',
        roles: ['ADMIN', 'TEACHER'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 7v8a2 2 0 002 2h6M8 7V5a2 2 0 012-2h4.586a1 1 0 01.707.293l4.414 4.414a1 1 0 01.293.707V15a2 2 0 01-2 2h-2M8 7H6a2 2 0 00-2 2v10a2 2 0 002 2h8a2 2 0 002-2v-2" />
          </svg>
        ),
      },
      {
        to: '/notifications',
        label: 'মেসেজ ও নোটিফিকেশন',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z" />
          </svg>
        ),
      },
      {
        to: '/notices',
        label: 'চলমান নোটিশ',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M11 5.882V19.24a1.76 1.76 0 01-3.417.592l-2.147-6.15M18 13a3 3 0 100-6M5.436 13.683A4.001 4.001 0 017 6h1.832c4.1 0 7.625-1.234 9.168-3v14c-1.543-1.766-5.067-3-9.168-3H7a3.988 3.988 0 01-1.564-.317z" />
          </svg>
        ),
      },
      {
        to: '/monitoring',
        label: 'প্রধান শিক্ষক মনিটরিং',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z" />
          </svg>
        ),
      },
      {
        to: '/users',
        label: 'ইউজার',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M5.121 17.804A13.937 13.937 0 0112 16c2.5 0 4.847.655 6.879 1.804M15 10a3 3 0 11-6 0 3 3 0 016 0zm6 2a9 9 0 11-18 0 9 9 0 0118 0z" />
          </svg>
        ),
      },
      {
        to: '/audit-logs',
        label: 'অডিট লগ',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" />
          </svg>
        ),
      },
      {
        to: '/photo-health',
        label: 'ছবি স্বাস্থ্য পরীক্ষা',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z" />
          </svg>
        ),
      },
      {
        to: '/backup-center',
        label: 'ব্যাকআপ ও রিস্টোর',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M4 7v10c0 2.21 3.582 4 8 4s8-1.79 8-4V7M4 7c0 2.21 3.582 4 8 4s8-1.79 8-4M4 7c0-2.21 3.582-4 8-4s8 1.79 8 4m0 5c0 2.21-3.582 4-8 4s-8-1.79-8-4" />
          </svg>
        ),
      },
      {
        to: '/settings/sms',
        label: 'SMS সেটিংস',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z" />
          </svg>
        ),
      },
      {
        to: '/settings/institutions',
        label: 'প্রতিষ্ঠান ও টেমপ্লেট',
        roles: ['ADMIN'],
        icon: (
          <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z" />
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
          </svg>
        ),
      },
    ],
  },
]

export default function Sidebar({ open, onClose, collapsed = false, onToggleCollapse }) {
  const { user, logout } = useAuth()
  const institutionName = useInstitutionName()
  const { theme, toggleTheme } = useTheme()
  const [quickSearchOpen, setQuickSearchOpen] = useState(false)
  const asideRef = useRef(null)

  // মোবাইলে সাইডবার খুললে প্রথম লিংকে focus যায়, যাতে keyboard ব্যবহারকারী সরাসরি মেনুতে ঢোকেন
  useEffect(() => {
    if (!open) return
    const first = asideRef.current?.querySelector('nav a, nav button')
    if (first) first.focus()
  }, [open])

  // সার্বজনীন শর্টকাট: যেকোনো পাতায় Ctrl/Cmd+K চাপলে শিক্ষার্থী খোঁজার বাক্স খোলে
  useEffect(() => {
    if (user.role !== 'ADMIN') return undefined
    function onKey(event) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setQuickSearchOpen(true)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [user.role])

  const visibleGroups = user.role === 'STUDENT'
    ? [
        {
          title: 'শিক্ষার্থী পোর্টাল',
          items: [
            {
              to: '/',
              label: 'আমার হাজিরা, ফল ও রুটিন',
              end: true,
              icon: (
                <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
                </svg>
              ),
            },
          ],
        },
      ]
    : user.role === 'GUARDIAN'
    ? [
        {
          title: 'অভিভাবক পোর্টাল',
          items: [
            {
              to: '/',
              label: 'আমার সন্তান ও ড্যাশবোর্ড',
              end: true,
              icon: (
                <svg className="h-[18px] w-[18px] shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.75} d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6" />
                </svg>
              ),
            },
          ],
        },
      ]
    : GROUPS.map((g) => ({
        ...g,
        items: g.items.filter(
          (link) =>
            (!link.roles || link.roles.includes(user.role)) &&
            (user.role !== 'TEACHER' || TEACHER_PATHS.has(link.to)),
        ),
      })).filter((g) => g.items.length > 0)

  return (
    <>
      <div
        aria-hidden={!open}
        className={`fixed inset-0 z-30 bg-black/40 lg:hidden transition-opacity duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
          open ? 'opacity-100' : 'pointer-events-none opacity-0'
        }`}
        onClick={onClose}
      />

      <aside
        ref={asideRef}
        id="app-sidebar"
        aria-label="সাইডবার"
        className={`fixed inset-y-0 left-0 z-40 flex flex-col bg-sidebar border-r border-hairline text-primary transition-[translate,width] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] will-change-transform lg:translate-x-0 lg:visible print:hidden ${
          collapsed ? 'w-[68px]' : 'w-[256px]'
        } ${open ? 'translate-x-0' : '-translate-x-full invisible'}`}
      >
        {/* Header with Institutional Teal Emblem & Collapse Toggle */}
        <div className="flex h-14 items-center justify-between gap-2 border-b border-hairline px-3.5 shrink-0">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-md bg-accent text-accent-contrast">
              <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor">
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  strokeWidth={1.8}
                  d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"
                />
              </svg>
            </div>
            {!collapsed && (
              <div className="min-w-0">
                <p className="truncate text-[13.5px] font-bold text-primary leading-tight font-display">
                  {institutionName || 'School Management'}
                </p>
                <p className="truncate text-[11px] text-muted leading-tight mt-0.5">স্কুল পরিচালনা ব্যবস্থা</p>
              </div>
            )}
          </div>
          {onToggleCollapse && (
            <button
              type="button"
              onClick={onToggleCollapse}
              aria-label="সাইডবার ছোট বা বড় করুন"
              className="hidden lg:flex h-7 w-7 shrink-0 items-center justify-center rounded-md text-muted hover:text-primary hover:bg-[var(--surface-hover)] focus-ring"
            >
              <svg className="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.6} d="M4 5h16M4 19h16M9 5v14" />
              </svg>
            </button>
          )}
        </div>

        {/* Quick Search Trigger — /students শুধু ADMIN দেখতে পারে (UX-02) */}
        {!collapsed && user.role === 'ADMIN' && (
          <div className="p-3 pb-1 shrink-0">
            <button
              type="button"
              onClick={() => {
                onClose()
                setQuickSearchOpen(true)
              }}
              aria-label="শিক্ষার্থী খুঁজুন (নাম, আইডি, রোল বা মোবাইল নম্বর)"
              className="w-full rounded-[7px] border border-hairline bg-surface px-2.5 py-1.5 flex items-center justify-between gap-2 text-xs text-muted hover:border-line transition-colors focus-ring"
            >
              <span className="inline-flex items-center gap-2 truncate">
                <svg className="h-3.5 w-3.5 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.7} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                </svg>
                <span>শিক্ষার্থী খুঁজুন...</span>
              </span>
              <kbd className="num text-[10.5px] px-1.5 py-0.5 rounded bg-subtle border border-hairline text-muted">⌘K</kbd>
            </button>
          </div>
        )}

        {/* Categorized Navigation with Curved 1px Tree-Lines */}
        <nav aria-label="প্রধান নেভিগেশন" className="flex-1 space-y-2 overflow-y-auto px-2.5 py-3 sidebar-scroll text-[13.5px]">
          {visibleGroups.map((group, idx) => (
            <div key={group.title || idx} className={group.title ? 'pt-2' : ''}>
              {group.title && !collapsed && (
                <p className="px-2.5 pb-1 text-[11px] font-semibold text-muted">
                  {group.title}
                </p>
              )}
              <div className={group.title && !collapsed ? 'tree-children space-y-0.5' : 'space-y-0.5'}>
                {group.items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    onClick={onClose}
                    title={collapsed ? item.label : undefined}
                    className={({ isActive }) =>
                      `${group.title && !collapsed ? 'tree-item' : 'rounded-[7px] border border-transparent'} group flex min-h-9 items-center ${collapsed ? 'gap-0' : 'gap-2.5'} px-2.5 py-1.5 transition-colors duration-200 focus-ring ${
                        collapsed ? 'justify-center px-0' : ''
                      } ${
                        isActive
                          ? group.title && !collapsed
                            ? 'active'
                            : 'bg-surface text-[var(--accent)] border-hairline font-semibold'
                          : 'text-muted hover:bg-[var(--surface-hover)] hover:text-primary font-normal'
                      }`
                    }
                  >
                    {({ isActive }) => (
                      <>
                        <span className={`shrink-0 transition-colors ${isActive ? 'text-[var(--accent)]' : 'text-muted group-hover:text-primary'}`}>
                          {item.icon}
                        </span>
                        <span
                          className={`overflow-hidden whitespace-nowrap transition-[max-width,opacity] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${
                            collapsed ? 'max-w-0 opacity-0' : 'min-w-0 max-w-[220px] flex-1 truncate opacity-100'
                          }`}
                        >
                          {item.label}
                        </span>
                      </>
                    )}
                  </NavLink>
                ))}
              </div>
            </div>
          ))}
        </nav>

        {/* Footer with Theme Toggle & Monogram */}
        <div className="space-y-2.5 border-t border-hairline p-3 shrink-0">
          <button
            type="button"
            onClick={toggleTheme}
            aria-label="থিম পরিবর্তন"
            className={`w-full flex items-center ${collapsed ? 'justify-center' : 'justify-between'} rounded-[7px] px-2.5 py-1.5 text-xs text-muted hover:bg-[var(--surface-hover)] hover:text-primary transition-colors focus-ring`}
          >
            <span className="flex items-center gap-2">
              {theme === 'dark' ? (
                <svg className="h-4 w-4 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.6} d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z" />
                </svg>
              ) : (
                <svg className="h-4 w-4 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.6} d="M20.354 15.354A9 9 0 018.646 3.646 9.003 9.003 0 0012 21a9.003 9.003 0 008.354-5.646z" />
                </svg>
              )}
              {!collapsed && <span>{theme === 'dark' ? 'লাইট মোড' : 'ডার্ক মোড'}</span>}
            </span>
          </button>

          {!collapsed && (
            <>
              <div className="pt-2 border-t border-hairline flex items-center gap-2.5 px-1">
                <span className="monogram w-7 h-7 rounded-full text-[11px] num">
                  {(user.fullName || user.username || 'U').slice(0, 2).toUpperCase()}
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-xs font-semibold text-primary leading-tight">{user.fullName}</p>
                  <div className="mt-0.5 flex items-center gap-1.5">
                    <Badge tone="gray">{roleLabel(user.role)}</Badge>
                  </div>
                </div>
              </div>
              <div className="flex items-center justify-between gap-2 pt-1">
                <NavLink
                  to="/change-password"
                  onClick={onClose}
                  className="rounded-[4px] text-xs text-muted hover:text-primary transition-colors focus-ring"
                >
                  পাসওয়ার্ড বদলান
                </NavLink>
                <Button variant="secondary" size="sm" onClick={logout}>
                  লগআউট
                </Button>
              </div>
            </>
          )}
        </div>
      </aside>

      {quickSearchOpen && <StudentQuickSearch onClose={() => setQuickSearchOpen(false)} />}
    </>
  )
}
