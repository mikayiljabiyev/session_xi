import 'fake-indexeddb/auto'
import { webcrypto } from 'node:crypto'
import { afterEach, expect, test, vi } from 'vitest'
import { mount, flushPromises, enableAutoUnmount } from '@vue/test-utils'
import { api } from '../src/api.js'
import { erase, draftKey, put, seal, encodeDraft, drafts } from '../src/local.js'
import App from '../src/App.vue'
import Team from '../src/components/TeamManager.vue'
import Timeline from '../src/components/SessionTimeline.vue'
import Steps from '../src/components/TacticalSteps.vue'
import { interpolate } from '../src/tactics.js'
import { mergeDrafts } from '../src/useDrafts.js'
vi.mock('../src/api.js', () => ({ api: vi.fn() }))
enableAutoUnmount(afterEach)
vi.stubGlobal('crypto', webcrypto)
vi.stubGlobal('scrollTo', vi.fn())
const click = (w, text) =>
  w
    .findAll('button')
    .find((b) => b.text() === text)
    .trigger('click')
test('navigate away, then recover encrypted draft on a fresh device', async () => {
  const rows = new Map()
  api.mockImplementation(async (path, method, body) => {
    if (path === 'me') return 'coach'
    if (path === 'vault') return 'ab'.repeat(32)
    if (path === 'drafts') return [...rows.values()]
    if (method === 'PUT' && path.startsWith('drafts/')) {
      const id = path.split('/')[1]
      rows.set(id, { id, ...body })
      return
    }
    return []
  })
  const app = mount(App)
  await vi.waitFor(() => expect(app.text()).toContain('+ New session'))
  await click(app, '+ New session')
  const title = '[placeholder="Tuesday training"]'
  await app.get(title).setValue('Private exercise')
  await click(app, 'My sessions')
  await vi.waitFor(() => expect(app.text()).toContain('Recovery drafts'))
  expect(rows.size).toBe(1)
  const [row] = rows.values()
  expect(row.payload).not.toContain('Private exercise')
  app.unmount()
  await erase('draft:coach:' + row.id)
  const fresh = mount(App)
  await vi.waitFor(() => expect(fresh.text()).toContain('Private exercise'))
  await click(fresh, 'Restore')
  await flushPromises()
  expect(fresh.get(title).element.value).toBe('Private exercise')
})
test('conflicting draft edits are both retained', () => {
  const a = { id: '1', version: 'a' },
    b = { id: '1', version: 'b', synced: true }
  expect(mergeDrafts([a], [b])).toEqual([
    { ...a, conflict: true },
    { ...b, remote: true },
  ])
})
test('save attendance with the roster and session', async () => {
  api.mockImplementation(async (_, method, body) =>
    method === 'POST' ? { ...body, id: '1', revision: 1 } : [],
  )
  const w = mount(Team, { props: { sessions: [{ id: 'match', title: 'Sunday' }] } })
  await flushPromises()
  await w.get('[placeholder="Training squad"]').setValue('U16')
  await w.get('[placeholder="Name or nickname"]').setValue('Alex')
  await w.get('form').trigger('submit')
  await click(w, 'Open attendance sheet')
  await click(w, 'Mark all active players present')
  await click(w, 'Save team')
  const { data } = api.mock.calls.at(-1)[2]
  expect(data.practices[0]).toMatchObject({
    session: 'match',
    attendance: { [data.players[0].id]: 'Present' },
  })
})
test('timeline keyboard movement and durations', async () => {
  const drills = [10, 20].map((n) => ({
    durationMinutes: n,
    drill: { id: String(n), name: 'Block ' + n },
  }))
  const w = mount(Timeline, { props: { plan: { drills }, editable: true } })
  expect(w.text()).toContain('30 min')
  await w.get('.grip').trigger('keydown', { key: 'ArrowDown' })
  expect(w.emitted('move')).toEqual([[0, 1]])
})
test('fullscreen steps render numbers and annotations and interpolate without mutation', async () => {
  const player = { id: '1', type: 'player', number: 9, x: 10, y: 10, color: 'red' }
  const next = { layout: 'full', elements: [{ ...player, x: 30 }], caption: 'Finish' }
  const initial = {
    layout: 'full',
    elements: [player, { id: '2', type: 'text', label: 'Press', x: 20, y: 20 }],
    steps: [next],
  }
  const w = mount(Steps, { props: { modelValue: initial } })
  await click(w, 'Fullscreen')
  expect(w.text()).toContain('Exit fullscreen')
  expect(w.get('svg').text()).toContain('Press')
  expect(w.get('svg').text()).toContain('9')
  expect(interpolate(initial, next, 0.5).elements[0].x).toBe(20)
  await click(w, 'Next step')
  expect(w.text()).toContain('Step 2 of 2')
  expect(player.x).toBe(10)
})

test('timeline pointer drop moves a drill across multiple rows', async () => {
  const drills = [5, 10, 15].map((n) => ({
    durationMinutes: n,
    drill: { id: String(n), name: 'Block ' + n },
  }))
  const w = mount(Timeline, { props: { plan: { drills }, editable: true } })
  const grip = w.get('.grip')
  grip.element.setPointerCapture = vi.fn()
  document.elementFromPoint = () => w.findAll('[data-order]')[2].element
  try {
    await grip.trigger('pointerdown', { isPrimary: true, button: 0, pointerId: 1 })
    await grip.trigger('pointermove', { clientX: 10, clientY: 80 })
    await grip.trigger('pointerup')
    expect(w.emitted('move')).toEqual([[0, 2]])
  } finally {
    delete document.elementFromPoint
  }
})

test('opening a server edit cannot overwrite the conflicting local draft', async () => {
  const key = await draftKey('ab'.repeat(32))
  const uuid = crypto.randomUUID()
  const id = 'draft:sam:' + uuid
  const data = {
    id,
    time: 10,
    credits: {},
    sources: {},
    plan: { title: 'Offline edit', drills: [], requirements: {} },
  }
  await put({ ...(await seal(key, id, data)), version: 'old' })
  const row = {
    id: uuid,
    version: 'new',
    payload: encodeDraft(
      await seal(key, id, { ...data, plan: { ...data.plan, title: 'Server edit' }, time: 20 }),
    ),
  }
  api.mockImplementation(
    async (path) => ({ me: 'sam', vault: 'ab'.repeat(32), drafts: [row] })[path] || [],
  )
  const w = mount(App)
  await vi.waitFor(() => expect(w.text()).toContain('Local conflict copy'))
  expect(w.text()).toContain('Server edit')
  await click(w, 'Restore')
  await flushPromises()
  expect(w.get('[placeholder="Tuesday training"]').element.value).toBe('Server edit')
  const [copy] = await drafts('sam', key)
  expect(copy.plan.title).toBe('Offline edit')
  expect(copy.id).not.toBe(id)
})
