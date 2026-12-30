import { dayLabel, shortTime, WEEK_DAYS } from '../utils/format.js'

// mode: 'section' (কার্ডে শিক্ষকের নাম) অথবা 'teacher' (কার্ডে সেকশনের নাম)
// canEdit = true হলে ফাঁকা ঘরে + আর বসানো ঘর চাপা যায়
export default function RoutineGrid({ entries, slots, mode, canEdit, onCellClick, onEntryClick }) {
  const usedDays = new Set(entries.map((e) => e.dayOfWeek))
  // শুক্রবার (সাপ্তাহিক ছুটি) শুধু তখনই দেখাই যখন সেদিন কিছু বসানো আছে
  const days = WEEK_DAYS.filter((day) => day !== 'FRIDAY' || usedDays.has(day))

  const usedSlots = new Set(entries.map((e) => e.timeSlotId))
  const rows = slots.filter((slot) => slot.active || usedSlots.has(slot.id))
  const byCell = new Map(entries.map((e) => [`${e.dayOfWeek}:${e.timeSlotId}`, e]))

  return (
    <div className="overflow-x-auto rounded-2xl solid-panel">
      <table className="w-full min-w-[640px] border-collapse text-sm">
        <thead>
          <tr className="bg-subtle">
            <th scope="col" className="border border-hairline px-3 py-2 text-left font-semibold text-primary">পিরিয়ড</th>
            {days.map((day) => (
              <th key={day} scope="col" className="border border-hairline px-3 py-2 text-left font-semibold text-primary">
                {dayLabel(day)}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((slot) => (
            <tr key={slot.id}>
              <td className="border border-hairline px-3 py-2 align-top bg-subtle">
                <p className="font-semibold text-primary">{slot.name}</p>
                <p className="text-xs text-muted">
                  {shortTime(slot.startTime)}–{shortTime(slot.endTime)}
                </p>
              </td>
              {slot.breakSlot ? (
                <td
                  colSpan={days.length}
                  className="border border-hairline bg-subtle/60 px-3 py-3 text-center text-xs font-semibold text-muted"
                >
                  টিফিন / বিরতি ({shortTime(slot.startTime)}–{shortTime(slot.endTime)})
                </td>
              ) : (
                days.map((day) => {
                  const entry = byCell.get(`${day}:${slot.id}`)
                  return (
                    <td key={day} className="h-16 border border-hairline p-1 align-top bg-surface">
                      {entry ? (
                        <button
                          type="button"
                          disabled={!canEdit}
                          onClick={() => onEntryClick(entry)}
                          className={`block w-full rounded-xl bg-subtle border border-hairline px-2 py-1.5 text-left ${
                            canEdit ? 'hover:bg-strong transition' : 'cursor-default'
                          }`}
                        >
                          <span className="block text-sm font-semibold text-primary">{entry.subjectName}</span>
                          <span className="block text-xs text-muted">
                            {mode === 'section' ? entry.teacherName : `${entry.className} / ${entry.sectionName}`}
                          </span>
                          {entry.roomName && <span className="block text-xs text-muted">রুম {entry.roomName}</span>}
                        </button>
                      ) : (
                        canEdit && (
                          <button
                            type="button"
                            onClick={() => onCellClick(day, slot)}
                            aria-label={`${dayLabel(day)} ${slot.name} ঘরে ক্লাস বসান`}
                            className="flex h-full min-h-12 w-full items-center justify-center rounded-xl text-lg text-muted hover:bg-subtle hover:text-primary transition"
                          >
                            +
                          </button>
                        )
                      )}
                    </td>
                  )
                })
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}