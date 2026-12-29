import { test } from 'node:test'
import assert from 'node:assert/strict'
import { blank, newDrill, warnings, validate, cloneEntry, fromLegacy } from '../src/plans.js'

test('budget and resource mismatches warn without blocking drafts', () => {
  const p = blank()
  p.title = 'Tuesday'
  p.requirements.availableMinutes = 10
  const d = newDrill('Rondo')
  Object.assign(d.drill, {
    hasPlayerRequirements: true,
    minOutfieldPlayers: 4,
    maxOutfieldPlayers: 6,
    minGoalkeepers: 1,
    requiredMiniGoals: 2,
  })
  p.drills.push(d)
  assert.equal(warnings(p).length, 4)
  assert.equal(validate(p), undefined)
  p.requirements = {
    availableMinutes: 15,
    goalkeepers: 1,
    outfieldPlayers: 6,
    availableMiniGoals: 2,
  }
  assert.deepEqual(warnings(p), [])
  d.drill.maxOutfieldPlayers = 3
  assert.ok(validate(p))
  d.drill.maxOutfieldPlayers = 6
  d.durationMinutes = 0
  assert.ok(validate(p))
})

test('copied diagrams are independent', () => {
  const d = newDrill('Rondo')
  d.drill.diagram = { layout: 'full', elements: [{ x: 1 }] }
  const c = cloneEntry(d, d.drill.id)
  c.drill.diagram.elements[0].x = 2
  assert.equal(d.drill.diagram.elements[0].x, 1)
  assert.notEqual(c.drill.id, d.drill.id)
  assert.equal(c.drill.sourceDrillId, d.drill.id)
})

test('a legacy demo imports with a fresh identity and editable limits', () => {
  const d = newDrill('Rondo')
  const p = fromLegacy({ requirements: { outfieldPlayers: 6 }, drills: [d] })
  assert.equal(p.requirements.availableMinutes, 0)
  assert.equal(p.requirements.outfieldPlayers, 6)
  assert.notEqual(p.drills[0].drill.id, d.drill.id)
  assert.equal(p.title, 'Imported session')
  assert.throws(() => fromLegacy({}))
})
