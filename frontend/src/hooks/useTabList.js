import { useId, useRef } from 'react'

// পোর্টালের tablist: ArrowLeft/Right/Home/End, roving tabindex ও aria-controls/tabpanel
// active panel-এর id একই থাকে, তাই প্রতিটি tab-এর aria-controls বৈধ।
export function useTabList(tabs, value, onChange, listLabel) {
  const baseId = useId()
  const refs = useRef({})

  function onKeyDown(event, index) {
    let next = null
    if (event.key === 'ArrowRight') next = (index + 1) % tabs.length
    else if (event.key === 'ArrowLeft') next = (index - 1 + tabs.length) % tabs.length
    else if (event.key === 'Home') next = 0
    else if (event.key === 'End') next = tabs.length - 1
    if (next === null) return
    event.preventDefault()
    const nextKey = tabs[next].key
    onChange(nextKey)
    refs.current[nextKey]?.focus()
  }

  const tabListProps = { role: 'tablist', 'aria-label': listLabel }
  const getTabProps = (item, index) => ({
    ref: (el) => {
      refs.current[item.key] = el
    },
    id: `${baseId}-tab-${item.key}`,
    type: 'button',
    role: 'tab',
    'aria-selected': value === item.key,
    'aria-controls': `${baseId}-panel`,
    tabIndex: value === item.key ? 0 : -1,
    onClick: () => onChange(item.key),
    onKeyDown: (event) => onKeyDown(event, index),
    className: `u-tab focus-ring ${value === item.key ? 'active' : ''}`,
  })
  const tabPanelProps = {
    role: 'tabpanel',
    id: `${baseId}-panel`,
    'aria-labelledby': `${baseId}-tab-${value}`,
    tabIndex: 0,
  }

  return { tabListProps, getTabProps, tabPanelProps }
}
