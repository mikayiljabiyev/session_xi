// Resolve from elapsed wall time so suspended tabs catch up across drill boundaries.
export function timeline(drills) {
  let time = 0
  return drills.map(({ durationMinutes }) => {
    const start = time
    time += durationMinutes * 60000
    return { start, end: time }
  })
}
export function position(schedule, elapsed) {
  const index = schedule.findIndex((item) => elapsed < item.end)
  return index === -1 ? { index: -1, left: 0 } : { index, left: schedule[index].end - elapsed }
}
export function clock(ms) {
  const seconds = Math.ceil(Math.max(0, ms) / 1000)
  return [Math.floor(seconds / 60), seconds % 60].map((n) => String(n).padStart(2, '0')).join(':')
}
