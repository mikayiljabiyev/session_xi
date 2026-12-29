export function blank() {
  return {
    title: '',
    objective: '',
    drills: [],
    requirements: {
      outfieldPlayers: 0,
      goalkeepers: 0,
      availableMiniGoals: 0,
      availableMinutes: 0,
    },
  }
}

export function newDrill(name) {
  return {
    durationMinutes: 15,
    phase: 'Main part',
    drill: {
      id: crypto.randomUUID(),
      name,
      instructions: '',
      requiredMiniGoals: 0,
      hasPlayerRequirements: false,
      minOutfieldPlayers: 0,
      maxOutfieldPlayers: 0,
      minGoalkeepers: 0,
    },
  }
}

export function cloneEntry(entry, source) {
  const copy = JSON.parse(JSON.stringify(entry))
  copy.drill.id = crypto.randomUUID()
  copy.drill.sourceDrillId = source
  return copy
}

export function duration(plan) {
  return plan.drills.reduce((sum, entry) => sum + (Number(entry.durationMinutes) || 0), 0)
}

export function warnings(plan) {
  const r = plan.requirements
  const issues = []
  if (r.availableMinutes && duration(plan) > r.availableMinutes)
    issues.push(`Over the time limit by ${duration(plan) - r.availableMinutes} min.`)
  plan.drills.forEach(({ drill: d }, index) => {
    const warn = (message) => issues.push(`${index + 1}. ${d.name} — ${message}`)
    if (d.requiredMiniGoals > r.availableMiniGoals) warn(`needs ${d.requiredMiniGoals} mini-goals.`)
    if (!d.hasPlayerRequirements) return
    if (r.outfieldPlayers < d.minOutfieldPlayers || r.outfieldPlayers > d.maxOutfieldPlayers)
      warn(`designed for ${d.minOutfieldPlayers}–${d.maxOutfieldPlayers} outfield players.`)
    if (r.goalkeepers < d.minGoalkeepers) warn(`needs at least ${d.minGoalkeepers} goalkeepers.`)
    if (d.maxGoalkeepers != null && d.maxGoalkeepers !== '' && r.goalkeepers > d.maxGoalkeepers)
      warn(`allows at most ${d.maxGoalkeepers} goalkeepers.`)
  })
  return issues
}

export function validate(plan) {
  const count = (n) => Number.isInteger(n) && n >= 0
  if (!plan.title.trim()) return 'Give your session a title.'
  if (!Object.values(plan.requirements).every(count))
    return 'Enter whole numbers of zero or more for session limits.'
  for (const { drill: d, durationMinutes } of plan.drills) {
    if (!d.name.trim()) return 'Every drill needs a name.'
    if (!count(durationMinutes) || !durationMinutes)
      return `${d.name} needs a positive whole-number duration.`
    if (!count(d.requiredMiniGoals)) return `Check mini-goals for ${d.name}.`
    if (
      d.hasPlayerRequirements &&
      (![d.minOutfieldPlayers, d.maxOutfieldPlayers, d.minGoalkeepers].every(count) ||
        d.minOutfieldPlayers > d.maxOutfieldPlayers ||
        (d.maxGoalkeepers != null &&
          d.maxGoalkeepers !== '' &&
          (!count(d.maxGoalkeepers) || d.minGoalkeepers > d.maxGoalkeepers)))
    )
      return `Check player ranges for ${d.name}.`
  }
}

// The original demo saved a single TrainingPlan without ownership metadata.
export function fromLegacy(raw) {
  if (!raw?.requirements || !Array.isArray(raw.drills))
    throw new Error('Choose a Session XI session-demo.json file.')
  const plan = blank()
  plan.title = raw.title?.trim() || 'Imported session'
  plan.objective = raw.objective || ''
  for (const key of Object.keys(plan.requirements))
    plan.requirements[key] = raw.requirements[key] ?? 0
  plan.drills = raw.drills.map((entry) => {
    if (!entry?.drill?.name) throw new Error('A drill is missing its name.')
    const copy = cloneEntry(entry)
    return { ...copy, drill: { ...newDrill(copy.drill.name).drill, ...copy.drill } }
  })
  const problem = validate(plan)
  if (problem) throw new Error(problem)
  return plan
}
