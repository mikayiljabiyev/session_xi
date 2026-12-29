<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { api } from '../api.js'
const props = defineProps({ sessions: Array })
const teams = ref([]),
  team = ref(null),
  baseline = ref(''),
  busy = ref(false),
  error = ref(''),
  message = ref('')
const practiceId = ref(''),
  newName = ref(''),
  position = ref('Midfielder'),
  number = ref(null)
const date = ref(
  new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10),
)
const session = ref(props.sessions[0]?.id || '')
const positions = ['Goalkeeper', 'Defender', 'Midfielder', 'Forward', 'Other']
const current = computed(() => team.value?.data.practices.find((p) => p.id === practiceId.value))
const roster = computed(() => team.value?.data.players.filter((p) => !p.archived) || [])
const present = computed(
  () =>
    Object.values(current.value?.attendance || {}).filter((s) => s === 'Present' || s === 'Late')
      .length,
)
const dirty = computed(
  () => !!team.value && (JSON.stringify(team.value) !== baseline.value || !!newName.value.trim()),
)
function canLeave() {
  return !dirty.value || window.confirm('Discard unsaved team or attendance changes?')
}
defineExpose({ canLeave })
function beforeUnload(e) {
  if (dirty.value) {
    e.preventDefault()
    e.returnValue = true
  }
}
onMounted(async () => {
  window.addEventListener('beforeunload', beforeUnload)
  try {
    teams.value = await api('teams')
    select(teams.value[0])
  } catch (e) {
    error.value = e.message
  }
})
onUnmounted(() => window.removeEventListener('beforeunload', beforeUnload))
function select(item) {
  if (!canLeave()) return
  message.value = error.value = newName.value = ''
  team.value = item
    ? JSON.parse(JSON.stringify(item))
    : { revision: 0, data: { name: '', players: [], practices: [] } }
  baseline.value = JSON.stringify(team.value)
  practiceId.value = team.value.data.practices[0]?.id || ''
}
function add() {
  if (!newName.value.trim()) return
  team.value.data.players.push({
    id: crypto.randomUUID(),
    name: newName.value.trim(),
    number: number.value === '' ? null : number.value,
    position: position.value,
    archived: false,
  })
  newName.value = ''
  number.value = null
}
function sheet() {
  if (!session.value || !date.value) return
  let event = team.value.data.practices.find(
    (p) => p.session === session.value && p.date === date.value,
  )
  if (!event) {
    event = { id: crypto.randomUUID(), date: date.value, session: session.value, attendance: {} }
    team.value.data.practices.unshift(event)
  }
  practiceId.value = event.id
}
function title(id) {
  return props.sessions.find((s) => s.id === id)?.title || 'Removed session'
}
async function save() {
  if (newName.value.trim()) add()
  for (const p of team.value.data.players) if (p.number === '') p.number = null
  busy.value = true
  error.value = message.value = ''
  try {
    const saved = await api('teams', 'POST', team.value)
    teams.value = [saved, ...teams.value.filter((t) => t.id !== saved.id)]
    team.value = JSON.parse(JSON.stringify(saved))
    baseline.value = JSON.stringify(team.value)
    message.value = 'Team and attendance saved.'
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
async function remove() {
  const id = team.value.id
  if (!window.confirm('Delete this team and all its attendance records permanently?')) return
  busy.value = true
  try {
    await api('teams/' + id, 'DELETE')
    teams.value = teams.value.filter((t) => t.id !== id)
    team.value = null
    select(teams.value[0])
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="stack" :inert="busy">
    <div class="row">
      <div class="grow">
        <small>Private workspace</small>
        <h1>Teams</h1>
      </div>
      <button @click="select()">+ New team</button>
    </div>
    <div class="actions" v-if="teams.length">
      <button
        v-for="t in teams"
        :key="t.id"
        :class="{ primary: t.id === team?.id }"
        @click="select(t)"
      >
        {{ t.data.name }}
      </button>
    </div>
    <p v-if="error" role="alert" class="warning">{{ error }}</p>
    <template v-if="team">
      <div class="row card save-row">
        <label class="field grow"
          >Team name<input v-model="team.data.name" maxlength="100" placeholder="Training squad"
        /></label>
        <small aria-live="polite">{{ dirty ? 'Unsaved changes' : message }}</small>
        <button class="primary" :disabled="!team.data.name.trim()" @click="save">Save team</button>
      </div>
      <div class="grid">
        <section class="card stack">
          <div class="row">
            <h2 class="grow">Roster</h2>
            <b class="badge">{{ roster.length }} active</b>
          </div>
          <form class="stack" @submit.prevent="add">
            <label class="field"
              >Player name<input
                v-model="newName"
                maxlength="100"
                required
                placeholder="Name or nickname"
            /></label>
            <div class="grid">
              <label class="field"
                >Position<select v-model="position">
                  <option v-for="p in positions" :key="p">{{ p }}</option>
                </select></label
              >
              <label class="field"
                >Shirt number<input type="number" min="0" max="99" v-model.number="number"
              /></label>
            </div>
            <button>+ Add player</button>
          </form>
          <details v-for="p in team.data.players" :key="p.id" class="divider">
            <summary>
              {{ p.number ?? '–' }} · {{ p.name }} · {{ p.position }}
              {{ p.archived ? '(Archived)' : '' }}
            </summary>
            <div class="stack">
              <label class="field">Name<input v-model="p.name" maxlength="100" /></label>
              <label class="field"
                >Position<select v-model="p.position">
                  <option v-for="pos in positions" :key="pos">{{ pos }}</option>
                </select></label
              >
              <label class="field"
                >Number<input type="number" min="0" max="99" v-model.number="p.number"
              /></label>
              <button @click="p.archived = !p.archived">
                {{ p.archived ? 'Reactivate' : 'Archive player' }}
              </button>
            </div>
          </details>
        </section>
        <section class="card stack">
          <h2>Attendance</h2>
          <p v-if="!sessions.length">Save a session to take attendance.</p>
          <template v-else>
            <label class="field"
              >Session<select v-model="session">
                <option v-for="s in sessions" :value="s.id" :key="s.id">{{ s.title }}</option>
              </select></label
            >
            <label class="field">Training date<input type="date" v-model="date" /></label>
            <button @click="sheet" :disabled="!date || !roster.length">
              Open attendance sheet
            </button>
          </template>
          <template v-if="current">
            <label class="field divider"
              >Attendance sheets<select v-model="practiceId">
                <option v-for="p in team.data.practices" :key="p.id" :value="p.id">
                  {{ p.date }} · {{ title(p.session) }}
                </option>
              </select></label
            >
            <strong>{{ present }} attended, including late arrivals</strong>
            <button @click="roster.forEach((p) => (current.attendance[p.id] = 'Present'))">
              Mark all active players present
            </button>
            <div
              v-for="p in team.data.players.filter((p) => !p.archived || current.attendance[p.id])"
              :key="p.id"
              class="row"
            >
              <strong class="grow">{{ p.name }}</strong>
              <label class="field"
                ><select
                  :aria-label="'Attendance for ' + p.name"
                  :value="current.attendance[p.id] || ''"
                  @change="
                    $event.target.value
                      ? (current.attendance[p.id] = $event.target.value)
                      : delete current.attendance[p.id]
                  "
                >
                  <option value="">Unmarked</option>
                  <option>Present</option>
                  <option>Absent</option>
                  <option>Late</option>
                  <option>Excused</option>
                </select></label
              >
            </div>
          </template>
        </section>
      </div>
      <button v-if="team.id" class="quiet danger" @click="remove">Delete team</button>
    </template>
  </section>
</template>
<style scoped>
.save-row {
  position: sticky;
  top: 0;
  z-index: 2;
  align-items: end;
}
@media (max-width: 750px) {
  .grid {
    grid-template-columns: minmax(0, 1fr);
  }
  .save-row {
    position: static;
  }
}
</style>
