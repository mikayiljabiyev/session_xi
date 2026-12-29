import { test } from 'node:test'
import assert from 'node:assert/strict'
import { draftKey, seal, unseal } from '../src/local.js'
import { timeline, position, clock } from '../src/timer.js'
import { blank, newDrill, cloneEntry } from '../src/plans.js'
import { definition } from '../src/export.js'
import pdf from 'pdfmake/build/pdfmake.js'
import fonts from 'pdfmake/build/vfs_fonts.js'

test('wall clock advances across suspended timer boundaries', () => {
  const schedule = timeline([1, 2, 4].map((durationMinutes) => ({ durationMinutes })))
  assert.deepEqual(position(schedule, 59999), { index: 0, left: 1 })
  assert.deepEqual(position(schedule, 60000), { index: 1, left: 120000 })
  assert.deepEqual(position(schedule, 240000), { index: 2, left: 180000 })
  assert.equal(clock(59999), '01:00')
  assert.equal(clock(1), '00:01')
  assert.deepEqual(position(schedule, 420000), { index: -1, left: 0 })
})

test('draft records are authenticated and isolated between accounts', async () => {
  const key = await draftKey('ab'.repeat(32))
  const plan = { title: 'Sensitive training notes' }
  const record = await seal(key, 'draft:coach:1', plan)
  assert.deepEqual(await unseal(key, record), plan)
  await assert.rejects(unseal(await draftKey('cd'.repeat(32)), record))
  await assert.rejects(unseal(key, { ...record, id: 'draft:other:1' }))
})

test('independent multi-step copies and offline PDF with every frame', async () => {
  const p = blank()
  p.title = 'Transition'
  const entry = newDrill('4v2')
  entry.drill.diagram = {
    layout: 'full',
    elements: [],
    steps: [
      {
        layout: 'half',
        elements: [{ type: 'player', x: 12, y: 13, color: 'blue' }],
        caption: 'Switch',
      },
    ],
  }
  const copy = cloneEntry(entry, entry.drill.id)
  copy.drill.diagram.steps[0].elements[0].x = 7
  assert.equal(entry.drill.diagram.steps[0].elements[0].x, 12)
  p.drills.push(entry)
  const doc = definition(p)
  assert.equal(doc.content.flatMap((c) => c.stack || []).filter((item) => item.canvas).length, 2)
  pdf.addVirtualFileSystem(fonts)
  const file = await pdf.createPdf(doc).getBuffer()
  assert.equal(file.slice(0, 5).toString(), '%PDF-')
})

test('export provides a downloadable PDF blob with no server', async () => {
  const { renderPdf } = await import('../src/export.js')
  const p = blank()
  p.title = 'Saturday'
  p.drills.push(newDrill('Press'))
  const file = await renderPdf(p, {}, 'coach')
  try {
    assert.equal(file.name, 'Saturday.pdf')
    const response = await fetch(file.url)
    assert.equal(response.headers.get('content-type'), 'application/pdf')
    assert.equal((await response.text()).slice(0, 5), '%PDF-')
  } finally {
    URL.revokeObjectURL(file.url)
  }
})
