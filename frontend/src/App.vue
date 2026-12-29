<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import AccountPanel from './components/AccountPanel.vue'
import LiveTimer from './components/LiveTimer.vue'
import { useDrafts } from './useDrafts.js'
import { loadOffline } from './local.js'
import { renderPdf } from './export.js'
import DrillCard from './components/DrillCard.vue'
import { api } from './api.js'
import { blank, newDrill, cloneEntry, fromLegacy, validate, duration, warnings } from './plans.js'

const user = ref(null),
  name = ref(''),
  password = ref(''),
  register = ref(false)
const view = ref('loading'),
  library = ref('mine'),
  items = ref([]),
  search = ref('')
const current = ref(null),
  plan = ref(blank()),
  baseline = ref(''),
  sources = ref({}),
  credits = ref({})
const busy = ref(false),
  error = ref(''),
  notice = ref(''),
  newName = ref('')
const copying = ref(null),
  target = ref(''),
  destinations = ref([]),
  editing = ref(false)
const offline = ref(null),
  offlineName = ref(''),
  offlinePassword = ref(''),
  resetCode = ref('')
const bookmarks = ref([]),
  selectedBookmark = ref(''),
  drillFilter = ref('')
const matchingDrills = computed(() =>
  bookmarks.value.filter((b) =>
    [b.entry.drill.name, b.entry.phase, b.credit.coach, b.entry.drill.instructions]
      .join(' ')
      .toLowerCase()
      .includes(drillFilter.value.toLowerCase()),
  ),
)
const pdfFile = ref(null)
async function preparePdf() {
  pdfFile.value = await renderPdf(plan.value, credits.value, current.value?.owner || user.value)
}
const filePicker = ref(null)
async function importFile(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file) return
  await run(async () => {
    if (file.size > 1048576) throw new Error('Choose a JSON file smaller than 1 MB.')
    const plan = fromLegacy(JSON.parse(await file.text()))
    const item = await api('sessions', 'POST', { plan })
    open(item, true)
    notice.value = 'Imported as a private session.'
  })
}
const shared = new URLSearchParams(location.search).get('share')
const issues = computed(() => warnings(plan.value))
const dirty = computed(() => editing.value && JSON.stringify(plan.value) !== baseline.value)
const local = useDrafts({ user, editing, dirty, plan, current, sources, credits })
const { saved: recovery, status: draftStatus } = local
const filtered = computed(() =>
  items.value.filter((s) =>
    [s.title, s.objective, s.owner]
      .join(' ')
      .toLowerCase()
      .includes(search.value.trim().toLowerCase()),
  ),
)
const shareLink = computed(
  () => location.origin + location.pathname + '?share=' + current.value?.id,
)
const path = (id) => 'sessions/' + id
watch(
  dirty,
  (changed) => {
    if (changed) notice.value = ''
  },
  { flush: 'sync' },
)
const leave = () =>
  !dirty.value ||
  window.confirm('Leave this session? Unsaved changes are kept only as a draft on this device.')
window.addEventListener('beforeunload', (e) => {
  if (dirty.value && draftStatus.value !== 'Draft saved on this device') {
    e.preventDefault()
    e.returnValue = true
  }
})

async function run(task) {
  if (busy.value) return
  busy.value = true
  error.value = notice.value = ''
  try {
    await task()
  } catch (e) {
    error.value = e.message
    window.scrollTo(0, 0)
  } finally {
    busy.value = false
  }
}
function show(page) {
  if (pdfFile.value) URL.revokeObjectURL(pdfFile.value.url)
  pdfFile.value = null
  view.value = page
  copying.value = null
  error.value = notice.value = ''
  window.scrollTo(0, 0)
}
async function list(page) {
  if (dirty.value) await local.write()
  const result = await api(page === 'discover' ? 'discover' : 'sessions')
  if (page === 'mine') await local.refresh()
  if (page === 'drills') {
    bookmarks.value = await api('library')
    drillFilter.value = ''
  }
  offline.value = null
  items.value = result
  search.value = ''
  library.value = page
  editing.value = false
  current.value = null
  plan.value = blank()
  history.replaceState(null, '', location.pathname)
  show(page)
}
function navigate(page) {
  if (busy.value || !leave()) return
  if (['auth', 'offline', 'reset'].includes(page)) {
    password.value = offlinePassword.value = resetCode.value = ''
    if (dirty.value) local.write()
    offline.value = null
    if (page === 'offline') current.value = null
    editing.value = false
    show(page)
  } else run(() => list(page))
}
function open(item, edit = false) {
  local.begin()
  selectedBookmark.value = ''
  current.value = item
  plan.value = item?.document.plan ?? blank()
  credits.value = item?.document.credits ?? {}
  sources.value = {}
  baseline.value = JSON.stringify(plan.value)
  newName.value = ''
  editing.value = edit
  history.replaceState(
    null,
    '',
    item?.published && !edit && !offline.value
      ? location.pathname + '?share=' + item.id
      : location.pathname,
  )
  show(edit ? 'edit' : 'preview')
}
async function start() {
  try {
    user.value = await api('me')
  } catch {
    show('offline')
    error.value = 'Server unavailable. Unlock a downloaded pack or reconnect.'
    return
  }
  if (user.value) await connectCoach()
  if (shared) {
    library.value = 'discover'
    show('unavailable')
    open(await api(path(encodeURIComponent(shared))))
  } else if (user.value) await list('mine')
  else show('auth')
}
onMounted(() => run(start))
async function authenticate() {
  user.value = await api(register.value ? 'register' : 'login', 'POST', {
    name: name.value,
    password: password.value,
  })
  password.value = ''
  await connectCoach()
  if (current.value?.published) open(await api(path(current.value.id)))
  else await list('mine')
}
async function logout() {
  if (!leave()) return
  if (dirty.value) await local.write()
  await api('logout', 'POST', {})
  editing.value = false
  location.replace(location.pathname)
}
function add() {
  if (!newName.value.trim()) return
  plan.value.drills.push(newDrill(newName.value.trim()))
  newName.value = ''
}
function move(index, step) {
  const drills = plan.value.drills
  drills.splice(index + step, 0, drills.splice(index, 1)[0])
}
function duplicateDrill(entry, index) {
  const id = entry.drill.id
  const source = sources.value[id]
  const copy = cloneEntry(
    entry,
    source ? entry.drill.sourceDrillId : credits.value[id] ? id : undefined,
  )
  if (credits.value[id]) {
    sources.value[copy.drill.id] = source || current.value.id
    credits.value[copy.drill.id] = credits.value[id]
  }
  plan.value.drills.splice(index + 1, 0, copy)
}
async function save() {
  const problem = validate(plan.value)
  if (problem) throw new Error(problem)
  const snapshot = JSON.stringify(plan.value)
  const data = JSON.parse(snapshot)
  for (const { drill } of data.drills) {
    if (!drill.hasPlayerRequirements) {
      drill.minOutfieldPlayers = drill.maxOutfieldPlayers = drill.minGoalkeepers = 0
      drill.maxGoalkeepers = null
    } else if (drill.maxGoalkeepers === '') drill.maxGoalkeepers = null
  }
  const item = current.value
  const saved = await api(item ? path(item.id) : 'sessions', item ? 'PUT' : 'POST', {
    plan: data,
    revision: item?.revision,
    sources: sources.value,
  })
  current.value = saved
  baseline.value = snapshot
  sources.value = {}
  credits.value = saved.document.credits
  try {
    await local.clear()
  } catch {
    notice.value = 'Session saved. Unable to remove the device draft.'
    return
  }
  notice.value = saved.published ? 'Published session updated.' : 'Session saved.'
}
async function visibility() {
  const item = current.value
  if (
    !item.published &&
    !window.confirm(
      'Publish this session to Discover? Anyone with the link can view it and copy drills. Future saves will be public.',
    )
  )
    return
  current.value = await api(path(item.id) + '/visibility', 'PUT', {
    revision: item.revision,
    published: !item.published,
  })
  notice.value = item.published ? 'Session is private.' : 'Published to Discover.'
}
async function remove(item) {
  if (!window.confirm('Delete “' + item.title + '”? This cannot be undone.')) return
  await api(path(item.id), 'DELETE')
  for (const draft of recovery.value.filter((d) => d.meta?.id === item.id))
    await local.clear(draft.id)
  items.value = items.value.filter((other) => other.id !== item.id)
}
async function duplicateSession(id) {
  const item = await api(path(id))
  const data = item.document.plan
  data.title += ' (copy)'
  const links = {}
  data.drills = data.drills.map((entry) => {
    const copy = cloneEntry(entry, entry.drill.id)
    links[copy.drill.id] = id
    return copy
  })
  open(await api('sessions', 'POST', { plan: data, sources: links }), true)
  notice.value = 'Private copy saved.'
}
async function choose(entry) {
  destinations.value = await api('sessions')
  copying.value = entry.drill.id
  target.value = ''
}
async function copyTo(entry) {
  const origin = current.value
  const item = target.value ? await api(path(target.value)) : null
  const copy = cloneEntry(entry, entry.drill.id)
  open(item, true)
  if (!item) {
    plan.value.title = entry.drill.name + ' practice'
    plan.value.requirements = { ...origin.document.plan.requirements }
  }
  plan.value.drills.push(copy)
  sources.value[copy.drill.id] = origin.id
  credits.value[copy.drill.id] = origin.document.credits[entry.drill.id] || { coach: origin.owner }
  library.value = 'mine'
  notice.value = 'Drill added. Save the session to keep this copy.'
}
async function share() {
  await navigator.clipboard.writeText(shareLink.value)
  notice.value = 'Link copied.'
}
async function connectCoach() {
  bookmarks.value = await api('library')
  try {
    await local.connect()
  } catch {
    draftStatus.value = 'Draft recovery unavailable.'
  }
}
async function restore(draft) {
  // Never silently overwrite a newer server revision with a local draft.
  let item = null
  if (draft.meta) {
    item = await api(path(draft.meta.id))
    if (item.revision !== draft.meta.revision) {
      if (
        !window.confirm(
          'The saved version has changed. Restore this draft as a new private session?',
        )
      )
        return
      for (const { drill } of draft.plan.drills) {
        if (draft.credits[drill.id] && !draft.sources[drill.id]) {
          draft.sources[drill.id] = item.id
          drill.sourceDrillId = drill.id
        }
      }
      item = null
    }
  }
  open(item, true)
  local.begin(draft.id)
  plan.value = draft.plan
  sources.value = draft.sources
  credits.value = draft.credits
  notice.value = 'Draft restored. Review your changes before saving.'
}
async function unlock() {
  try {
    offline.value = await loadOffline(offlineName.value, offlinePassword.value)
  } finally {
    offlinePassword.value = ''
  }
  library.value = 'offline'
  show('offline')
}
function lock() {
  offline.value = null
  current.value = null
  plan.value = blank()
  credits.value = {}
  show('offline')
}
async function resetPassword() {
  await api('reset', 'POST', {
    name: name.value,
    password: password.value,
    code: resetCode.value.trim(),
  })
  resetCode.value = password.value = ''
  register.value = false
  show('auth')
  notice.value = 'Password reset. Sign in and generate a new recovery code.'
}
async function bookmark(entry) {
  const item = await api('library/' + current.value.id + '/' + entry.drill.id, 'POST', {})
  bookmarks.value.unshift(item)
  notice.value = 'Saved in My drills.'
}
async function forget(item) {
  if (!window.confirm('Remove this drill from your library? Saved sessions keep their copies.'))
    return
  await api('library/' + item.id, 'DELETE')
  bookmarks.value = bookmarks.value.filter((b) => b.id !== item.id)
}
function insert(item) {
  const copy = cloneEntry(item.entry, item.entry.drill.id)
  plan.value.drills.push(copy)
  sources.value[copy.drill.id] = 'library:' + item.id
  credits.value[copy.drill.id] = item.credit
  selectedBookmark.value = ''
}
function useBookmark(item) {
  newSession()
  plan.value.title = item.entry.drill.name + ' practice'
  insert(item)
}
function cancelReset() {
  password.value = resetCode.value = ''
  navigate('auth')
}
function toggleRegister() {
  register.value = !register.value
  error.value = ''
  password.value = ''
}
function newSession() {
  library.value = 'mine'
  open(null, true)
}
function editSession() {
  editing.value = true
  show('edit')
}
</script>

<template>
  <header>
    <nav class="row wrap">
      <strong class="brand"><span class="logo" aria-hidden="true"></span>Session <b>XI</b></strong>
      <button v-if="user" :class="{ active: view === 'mine' }" @click="navigate('mine')">
        My sessions
      </button>
      <button v-if="user" :class="{ active: view === 'drills' }" @click="navigate('drills')">
        My drills
      </button>
      <button :class="{ active: view === 'discover' }" @click="navigate('discover')">
        Discover
      </button>
      <button @click="navigate('offline')">Offline</button>
      <span class="grow"></span>
      <button v-if="user" @click="navigate('account')">Account</button>
      <button v-if="user" @click="run(logout)">Sign out</button>
      <button v-else-if="view !== 'auth'" @click="navigate('auth')">Sign in</button>
    </nav>
  </header>
  <main class="wrap stack" :aria-busy="busy" :inert="busy">
    <p v-if="error" role="alert" class="warning">{{ error }}</p>
    <p v-if="notice" role="status" class="success">{{ notice }}</p>
    <button v-if="view === 'loading' && error" @click="run(start)">Retry</button>
    <p v-if="view === 'loading' && !error">Opening Session XI…</p>
    <AccountPanel v-if="view === 'account'" :coach="user" :items="items" />
    <form v-if="view === 'reset'" class="card stack narrow" @submit.prevent="run(resetPassword)">
      <h2>Reset password</h2>
      <label class="field"
        >Username<input required autocomplete="username" v-model.trim="name"
      /></label>
      <label class="field"
        >One-time recovery code<input required autocomplete="off" v-model="resetCode"
      /></label>
      <label class="field"
        >New password<input
          type="password"
          required
          minlength="12"
          maxlength="256"
          autocomplete="new-password"
          v-model="password"
      /></label>
      <button class="primary">Reset password</button>
      <button type="button" @click="cancelReset">Cancel</button>
    </form>
    <template v-if="view === 'offline'">
      <form v-if="!offline" class="card stack narrow" @submit.prevent="run(unlock)">
        <h2>Offline sessions</h2>
        <p>Use your offline passphrase to open the pack saved here in Account.</p>
        <label class="field"
          >Coach username<input required v-model.trim="offlineName" autocomplete="off"
        /></label>
        <label class="field"
          >Offline passphrase<input
            type="password"
            v-model="offlinePassword"
            required
            autocomplete="off"
        /></label>
        <button class="primary">Unlock offline pack</button>
        <button type="button" @click="run(start)">Reconnect</button>
      </form>
      <template v-else>
        <div class="row">
          <h1 class="grow">Offline sessions</h1>
          <button @click="lock">Lock pack</button>
        </div>
        <p>Saved {{ new Date(offline.time).toLocaleString() }} · Read-only</p>
        <article v-for="item in offline.items" :key="item.id" class="card row">
          <h2 class="grow">{{ item.document.plan.title }}</h2>
          <button @click="open(item)">Preview</button>
        </article>
      </template>
    </template>
    <template v-if="view === 'drills'">
      <h1>My drills</h1>
      <label class="field"
        >Search drills<input
          type="search"
          v-model="drillFilter"
          placeholder="Drill, instructions, phase or coach"
      /></label>
      <p v-if="!bookmarks.length" class="card">
        Open a saved session in Preview and choose Save to My drills.
      </p>
      <p v-else-if="!matchingDrills.length">No matching drills.</p>
      <div class="library">
        <DrillCard
          v-for="(b, i) in matchingDrills"
          :key="b.id"
          :index="i"
          :model-value="b.entry"
          preview
          :credit="b.credit.coach"
        >
          <div class="actions">
            <button class="primary" @click="useBookmark(b)">Use in new session</button>
            <button class="danger" @click="run(() => forget(b))">Remove from library</button>
          </div>
        </DrillCard>
      </div>
    </template>
    <LiveTimer v-if="view === 'timer'" :plan="plan" :credits="credits" @finish="show('preview')" />
    <section v-if="view === 'auth'" class="welcome">
      <div class="intro stack">
        <small>Football session planner</small>
        <h1>Plan your next<br />training session.</h1>
        <p>Draw drills, organise your practice and take the session to the pitch.</p>
        <svg viewBox="0 0 360 144" aria-hidden="true">
          <g fill="none" stroke="#b7dfc6" stroke-width="1.5">
            <rect x="2" y="2" width="356" height="140" rx="4" />
            <path d="M180 2V142M2 30H53V114H2M358 30H307V114H358M2 52H20V92H2M358 52H340V92H358" />
            <circle cx="180" cy="72" r="36" />
            <path d="M96 106L163 44L247 86" stroke-dasharray="5 4" />
            <path d="M241 77L248 87L236 88" />
          </g>
          <g fill="#caff72">
            <circle cx="92" cy="110" r="7" />
            <circle cx="164" cy="43" r="7" />
            <circle cx="258" cy="92" r="7" />
          </g>
          <g fill="white">
            <circle cx="130" cy="95" r="6" />
            <circle cx="219" cy="51" r="6" />
          </g>
        </svg>
      </div>
      <form class="stack account" @submit.prevent="run(authenticate)">
        <h2>{{ register ? 'Create coach account' : 'Sign in' }}</h2>
        <label class="field"
          >Username<input
            v-model.trim="name"
            autocomplete="username"
            required
            pattern="[a-zA-Z0-9_\-]{3,32}"
            placeholder="coach_name"
        /></label>
        <small v-if="register"
          >3–32 letters, numbers, underscores or hyphens. Your username is public on shared
          sessions.</small
        >
        <label class="field"
          >Password<input
            v-model="password"
            type="password"
            :autocomplete="register ? 'new-password' : 'current-password'"
            required
            minlength="12"
            maxlength="256"
            placeholder="At least 12 characters"
        /></label>
        <button class="primary" :disabled="busy">
          {{ register ? 'Create account' : 'Sign in' }}
        </button>
        <button v-if="!register" type="button" class="quiet" @click="navigate('reset')">
          Use recovery code
        </button>
        <button type="button" class="quiet" @click="toggleRegister">
          {{ register ? 'Already registered? Sign in' : 'Create coach account' }}
        </button>
      </form>
    </section>
    <template v-if="view === 'mine' || view === 'discover'">
      <div class="row">
        <div class="grow">
          <small>{{ view === 'mine' ? 'Training library' : 'Community' }}</small>
          <h1>{{ view === 'mine' ? 'My sessions' : 'Discover sessions' }}</h1>
        </div>
        <template v-if="view === 'mine'">
          <input ref="filePicker" type="file" hidden accept=".json" @change="importFile" />
          <button @click="filePicker.click()">Import JSON</button>
        </template>
        <button class="primary" v-if="user" @click="newSession">+ New session</button>
      </div>
      <section v-if="view === 'mine' && recovery.length" class="card stack">
        <h2>Drafts on this device</h2>
        <div v-for="draft in recovery" :key="draft.id" class="row">
          <div class="grow">
            <strong>{{ draft.plan.title || 'Untitled session' }}</strong
            ><br /><small>{{ new Date(draft.time).toLocaleString() }}</small>
          </div>
          <button @click="run(() => restore(draft))">Restore</button>
          <button class="danger" @click="run(() => local.clear(draft.id))">Discard draft</button>
        </div>
      </section>
      <label v-if="items.length" class="field"
        ><input
          type="search"
          v-model="search"
          placeholder="Search title, objective or coach"
          aria-label="Search sessions"
      /></label>
      <section v-if="!filtered.length" class="card empty">
        <h2>
          {{
            items.length
              ? 'No matches'
              : view === 'mine'
                ? 'Build your first session'
                : 'No published sessions yet'
          }}
        </h2>
        <p>
          {{
            items.length
              ? 'Try a different search.'
              : view === 'mine'
                ? 'Start a new session or find drills in Discover.'
                : 'Public training plans will appear here.'
          }}
        </p>
      </section>
      <div class="library">
        <article v-for="s in filtered" :key="s.id" class="card stack tile">
          <div class="row">
            <small class="grow">@{{ s.owner }}</small
            ><span class="badge">{{ s.published ? 'Published' : 'Private' }}</span>
          </div>
          <h2>{{ s.title }}</h2>
          <p class="grow">{{ s.objective }}</p>
          <strong
            >{{ s.minutes }} min · {{ s.count }} {{ s.count === 1 ? 'drill' : 'drills' }}</strong
          >
          <small>Updated {{ new Date(s.updated).toLocaleDateString() }}</small>
          <div class="actions divider">
            <button class="primary" @click="run(async () => open(await api(path(s.id))))">
              Preview
            </button>
            <template v-if="view === 'mine'">
              <button @click="run(async () => open(await api(path(s.id)), true))">Edit</button>
              <button @click="run(() => duplicateSession(s.id))">Duplicate</button>
              <button class="danger quiet" @click="run(() => remove(s))">Delete</button>
            </template>
          </div>
        </article>
      </div>
    </template>
    <template v-if="view === 'edit' || view === 'preview'">
      <div class="row">
        <button class="quiet" @click="offline ? show('offline') : navigate(library)">
          ← {{ offline ? 'Offline sessions' : library === 'mine' ? 'My sessions' : 'Discover' }}
        </button>
        <span class="grow"></span>
        <span class="badge">{{ current?.published ? 'Published' : 'Private' }}</span>
        <template v-if="view === 'edit'">
          <small v-if="dirty">{{ draftStatus || 'Unsaved changes' }}</small>
          <button @click="show('preview')">Preview</button>
          <button class="primary" :disabled="busy" @click="run(save)">
            {{ current?.published ? 'Save publicly' : 'Save session' }}
          </button>
        </template>
        <button v-else-if="!offline && (editing || current?.owner === user)" @click="editSession">
          Edit session
        </button>
      </div>
      <div v-if="view === 'preview'" class="actions">
        <button
          class="primary"
          v-if="plan.drills.length"
          :disabled="
            plan.drills.some((e) => !Number.isInteger(e.durationMinutes) || e.durationMinutes <= 0)
          "
          @click="show('timer')"
        >
          Live timer
        </button>
        <button v-if="!pdfFile" @click="run(preparePdf)">Export PDF</button>
        <a v-else class="button" :href="pdfFile.url" :download="pdfFile.name">Download PDF ↓</a>
        <button v-if="offline" @click="lock">Lock pack</button>
      </div>
      <div
        v-if="!offline && current && (current.published || current.owner === user)"
        class="actions"
      >
        <button
          v-if="current.owner === user"
          :disabled="busy || (!current.published && dirty)"
          @click="run(visibility)"
        >
          {{ current.published ? 'Unpublish' : 'Publish' }}
        </button>
        <template v-if="current.published">
          <a :href="shareLink" target="_blank" rel="noopener">Public link ↗</a>
          <button @click="run(share)">Copy link</button>
        </template>
        <small v-else-if="dirty">Save changes before publishing.</small>
      </div>
      <section v-if="view === 'preview'" class="hero stack">
        <small>{{ current ? '@' + current.owner : 'Session preview' }}</small>
        <h1>{{ plan.title || 'Untitled session' }}</h1>
        <p class="prose" v-if="plan.objective">{{ plan.objective }}</p>
        <strong
          >{{ duration(plan) }} min · {{ plan.drills.length }}
          {{ plan.drills.length === 1 ? 'drill' : 'drills' }}</strong
        >
        <span
          >{{ plan.requirements.outfieldPlayers }} outfield ·
          {{ plan.requirements.goalkeepers }} keepers ·
          {{ plan.requirements.availableMiniGoals }} mini-goals</span
        >
      </section>
      <div :class="view === 'edit' ? 'workspace' : 'stack'">
        <aside v-if="view === 'edit' || issues.length" class="stack">
          <section v-if="view === 'edit'" class="card stack">
            <h2>Session details</h2>
            <label class="field"
              >Session title<input placeholder="Tuesday training" v-model="plan.title"
            /></label>
            <label class="field"
              >Objective<textarea
                v-model="plan.objective"
                rows="3"
                placeholder="What should players learn?"
              ></textarea>
            </label>
            <div class="grid">
              <label class="field"
                >Outfield players<input
                  type="number"
                  min="0"
                  v-model.number="plan.requirements.outfieldPlayers"
              /></label>
              <label class="field"
                >Goalkeepers<input
                  type="number"
                  min="0"
                  v-model.number="plan.requirements.goalkeepers"
              /></label>
              <label class="field"
                >Mini-goals<input
                  type="number"
                  min="0"
                  v-model.number="plan.requirements.availableMiniGoals"
              /></label>
              <label class="field"
                >Time limit (min)<input
                  type="number"
                  min="0"
                  v-model.number="plan.requirements.availableMinutes"
              /></label>
            </div>
            <small>Set time to 0 for no limit.</small>
            <strong>Total duration · {{ duration(plan) }} min</strong>
          </section>
          <section v-if="issues.length" class="warning" aria-live="polite">
            <strong>Check your plan</strong>
            <p v-for="issue in issues" :key="issue">{{ issue }}</p>
          </section>
        </aside>
        <section class="stack">
          <form v-if="view === 'edit'" class="actions" @submit.prevent="add">
            <label class="field grow"
              >New drill<input v-model="newName" placeholder="e.g. 4v2 rondo"
            /></label>
            <button class="primary">+ Add drill</button>
          </form>
          <div class="actions" v-if="view === 'edit' && bookmarks.length">
            <label class="field grow"
              >My drills<select v-model="selectedBookmark">
                <option value="">Select a saved drill</option>
                <option v-for="b in bookmarks" :key="b.id" :value="b">
                  {{ b.entry.drill.name }} · {{ b.entry.durationMinutes }} min · @{{
                    b.credit.coach
                  }}
                </option>
              </select></label
            >
            <button :disabled="!selectedBookmark" @click="insert(selectedBookmark)">
              Insert drill
            </button>
          </div>
          <div v-if="!plan.drills.length" class="card empty">No drills yet.</div>
          <DrillCard
            v-for="(entry, i) in plan.drills"
            :key="entry.drill.id"
            v-model="plan.drills[i]"
            :index="i"
            :last="i === plan.drills.length - 1"
            :credit="credits[entry.drill.id]?.coach"
            :preview="view === 'preview'"
            @move="move(i, $event)"
            @remove="plan.drills.splice(i, 1)"
            @duplicate="duplicateDrill(entry, i)"
          >
            <template v-if="!offline && current && !dirty">
              <button v-if="user" @click="run(() => bookmark(entry))">Save to My drills</button>
              <button v-if="!user" @click="navigate('auth')">Sign in to copy drill</button>
              <div v-else-if="copying === entry.drill.id" class="actions">
                <label class="field grow"
                  >Copy to<select v-model="target">
                    <option value="">New session</option>
                    <option v-for="dest in destinations" :key="dest.id" :value="dest.id">
                      {{ dest.title }}{{ dest.published ? ' (public)' : '' }}
                    </option>
                  </select></label
                >
                <button class="primary" @click="run(() => copyTo(entry))">Add to session</button>
                <button @click="copying = null">Cancel</button>
              </div>
              <button v-else @click="run(() => choose(entry))">Copy drill</button>
            </template>
          </DrillCard>
        </section>
      </div>
    </template>
  </main>
</template>
