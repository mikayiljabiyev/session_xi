export function interpolate(from, to, progress) {
  const t = Math.max(0, Math.min(1, progress))
  if (t === 0) return from
  if (t === 1) return to
  const blend = t * t * (3 - 2 * t)
  if (from.layout !== to.layout) {
    const frame = t < 0.5 ? from : to
    return {
      ...frame,
      elements: frame.elements.map((e) => ({ ...e, opacity: Math.abs(2 * t - 1) })),
    }
  }
  const prior = new Map(from.elements.map((e) => [e.id, e]))
  const elements = to.elements.map((next) => {
    const prev = prior.get(next.id)
    if (!prev) return { ...next, opacity: blend }
    prior.delete(next.id)
    const value = { ...(t < 0.5 ? prev : next) }
    for (const field of ['x', 'y', 'dx', 'dy']) {
      if (Number.isFinite(prev[field]) && Number.isFinite(next[field]))
        value[field] = prev[field] + (next[field] - prev[field]) * blend
    }
    return value
  })
  for (const old of prior.values()) elements.push({ ...old, opacity: 1 - blend })
  return { layout: from.layout, elements, caption: t < 0.5 ? from.caption : to.caption }
}
