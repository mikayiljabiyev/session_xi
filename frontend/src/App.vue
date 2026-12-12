<script setup>
import { ref, computed } from 'vue'

import PitchDiagram from './components/PitchDiagram.vue'

// session data
const title = ref('')
const objective = ref('')
const sessionRequirements = ref({outfieldPlayers: 0, goalkeepers: 0, availableMiniGoals: 0})
const drills = ref([])

// form and request state
const newDrillName = ref('')
const loadStatus = ref('')
const saveStatus = ref('')
const backendStatus = ref('Not checked')
const editorVersion = ref(0)

// session summary
const totalDurationMinutes = computed(() => {
  let total = 0
  for (const drill of drills.value) {
    const durationMinutes = drill.durationMinutes
    if (Number.isInteger(durationMinutes) && durationMinutes > 0) {
      total += durationMinutes
    }
  }
  return total
})


// session and drill editing
const newSession = () => {
  title.value = ""
  objective.value = ""
  drills.value = []
  newDrillName.value = ""
  sessionRequirements.value = {outfieldPlayers: 0, goalkeepers: 0, availableMiniGoals: 0}
  loadStatus.value = ""
  saveStatus.value = ""
}

const addDrill = () => {
  const name = newDrillName.value.trim()
  if (name === '') {
    return
  }
  drills.value.push({ 
    id: crypto.randomUUID(), 
    name: name, 
    durationMinutes: 15, 
    instructions: '', 
    phase: 'Main part', 
    hasPlayerRequirements: false, 
    requiredMiniGoals: 0, 
    sourceDrillId: null, 
    diagram: null
  })
  newDrillName.value = ""
}

const removeDrill = (id) => {
  drills.value = drills.value.filter(drill => drill.id !== id)
}

const moveDrill = (fromIndex, toIndex) => {
  if(
    fromIndex < 0 ||
    fromIndex >= drills.value.length ||
    toIndex < 0 ||
    toIndex >= drills.value.length
  ) {
    return
  }
  const removed = drills.value.splice(fromIndex, 1)
  drills.value.splice(toIndex, 0, removed[0])
}

// optional diagrams
const addDiagram = (drill) => {
  drill.diagram = { layout: 'full', elements: []}
}

const removeDiagram = (drill) => {
  drill.diagram = null
}

// validation and API data
const validateSession = () => {
  if (
    !Number.isInteger(sessionRequirements.value.outfieldPlayers) ||
    sessionRequirements.value.outfieldPlayers < 0 ||
    !Number.isInteger(sessionRequirements.value.goalkeepers) ||
    sessionRequirements.value.goalkeepers < 0 ||
    !Number.isInteger(sessionRequirements.value.availableMiniGoals)
    || sessionRequirements.value.availableMiniGoals < 0
  ) {
    return "Player and equipment counts must be whole numbers of zero or more."
  }
  for (const entry of drills.value) {
    if (!Number.isInteger(entry.durationMinutes) || entry.durationMinutes <= 0) {
      return entry.name + " needs a positive whole-number duration."
    }
    if (entry.name.trim() === '') {
      return 'Every drill needs a name.'
    }
  }
  return ""
}

const buildSessionData = () => {
  const plannedDrills = []

  // rebuild the backend's nested planned-drill structure from the editor's flat entries
  for (const entry of drills.value) {
    const { phase, durationMinutes, ...drillData } = entry
    plannedDrills.push({
      phase: phase,
      durationMinutes: durationMinutes,
      drill: drillData
    })
  }
  return {title: title.value, objective: objective.value, requirements: sessionRequirements.value, drills: plannedDrills}
}

// save and load
const saveSession = async () => {
  const validationStatus = validateSession()
  if (validationStatus != "") {
    saveStatus.value = validationStatus
    return
  }
  saveStatus.value = "Saving..."
  try {
    const response = await fetch('/api/sessions', {
      method: 'POST', 
      headers: {'Content-Type': 'application/json'},
      body: JSON.stringify(buildSessionData())
    })
    const message = await response.text()
    if (!response.ok) throw new Error(message)
    saveStatus.value = message
  } catch (error) {
    saveStatus.value = error.message
  }
}

const loadSession = async (url) => {
  loadStatus.value = "Loading..."
  try {
    const response = await fetch(url)
    if (!response.ok) throw new Error(await response.text())
    const session = await response.json()
    sessionRequirements.value = session.requirements
    title.value = session.title
    objective.value = session.objective
    const loadedDrills = []
    // combine reusable drill data with its phase and duration for editing
    for (const entry of session.drills) {
      loadedDrills.push({
        ...entry.drill,
        durationMinutes: entry.durationMinutes,
        phase: entry.phase
      })
    }
    drills.value = loadedDrills
    editorVersion.value++
    loadStatus.value = "Session loaded"
  } catch (error) {
    loadStatus.value = error.message
  }
}

// development tools
const checkBackend = async () => {
  backendStatus.value = "Checking..."
  try {
    const response = await fetch('/api/health')
    if (!response.ok) throw new Error('Backend request failed')
    backendStatus.value = await response.text()
  } catch {
    backendStatus.value = "Could not reach the backend"
  }
}
</script>

<template>
  <main class="session-editor">
    <header class="editor-header">
      <h1>Session XI</h1>
      <p>Plan your next training session.</p>
    </header>
    <!-- session actions and feedback -->
    <div class="session-actions">
      <button type="button" class="button" @click="newSession()">New session</button>
      <button type="button" class="button" @click="loadSession('/api/sessions/saved')">Load saved session</button>
      <button type="button" class="button button-primary" @click="saveSession()">Save session</button>
    </div>

    <p role="status">{{ loadStatus }}</p>
    <p role="status">{{ saveStatus }}</p>

    <!-- session details -->
    <section class="card session-details">
      <h2>Session details</h2>

      <div class="field">
        <label for="session-title">Session title</label>
        <input id="session-title" v-model="title" type="text"/>
      </div>

      <div class="field">
        <label for="session-objective">Session objective</label>
        <textarea id="session-objective" v-model="objective" rows="3"></textarea>
      </div>

      <div class="field">
        <label for="outfield-players">Outfield Players</label>
        <input id="outfield-players" v-model.number="sessionRequirements.outfieldPlayers" type="number" min="0" step="1"/>
      </div>

      <div class="field">
        <label for="goalkeepers">Goalkeepers</label>
        <input id="goalkeepers" v-model.number="sessionRequirements.goalkeepers" type="number" min="0" step="1"/>
      </div>

      <div class="field">
        <label for="available-minigoals">Available Mini-Goals</label>
        <input id="available-minigoals" v-model.number="sessionRequirements.availableMiniGoals" type="number" min="0" step="1"/>
      </div>
    </section>

    <h2>Drills</h2>

    <!-- add a drill -->
    <form class="add-drill" @submit.prevent="addDrill()">
      <div class="field">
        <label for="new-drill-name">New drill</label>
        <input id="new-drill-name" v-model="newDrillName" placeholder="New drill">
      </div>
      <button type="submit" class="button">Add drill</button>
    </form>

    <!-- ordered drill cards -->
    <ol class="drill-list">
      <li v-for="(drill, index) in drills" :key="drill.id" class="card drill-card">
        <h3>{{ index + 1 }}. {{ drill.name }}</h3>
        <div class="field">
          <label :for="'drill-name-' + drill.id">Drill name</label>
          <input :id="'drill-name-' + drill.id" v-model.trim="drill.name">
        </div>

        <button class="button" v-if="!drill.diagram" @click="addDiagram(drill)">Add diagram</button>
        <div v-else class="diagram-editor">
          <PitchDiagram v-model:layout="drill.diagram.layout" :key="drill.id + '-' + editorVersion" v-model:elements="drill.diagram.elements" />
          <button class="button" @click="removeDiagram(drill)">Remove diagram</button>
        </div>
      
        <div class="field">
          <label :for="'duration-' + drill.id">Duration</label>
          <input :id="'duration-' + drill.id" type="number" min="1" step="1" v-model.number="drill.durationMinutes">
        </div>

        <div class="field">
          <label :for="'instructions-' + drill.id">Instructions</label>
          <textarea :id="'instructions-' + drill.id" v-model="drill.instructions" rows="3"></textarea>
        </div>

        <div class="drill-actions">
          <button type="button" class="button" @click="removeDrill(drill.id)">Remove</button>
          <button type="button" class="button" @click="moveDrill(index, index - 1)" :disabled="index === 0">Move up</button>
          <button type="button" class="button" @click="moveDrill(index, index + 1)" :disabled="index === drills.length - 1">Move down</button>
        </div>
      </li>
    </ol>
    <p>Total duration: {{ totalDurationMinutes }} minutes</p>

    <!-- development tools -->
    <details class="development-tools">
      <summary>Development tools</summary>
      <p>{{ backendStatus }}</p>
      <button type="button" class="button" @click="checkBackend()">Check backend</button>
      <button type="button" class="button" @click="loadSession('/api/sessions/example')">Load example session</button>
    </details>
  </main>
</template>

<style scoped>
.session-editor {
  width: 100%;
  max-width: var(--content-width);
  margin-inline: auto;
  padding: var(--space-6) var(--space-4);
}

.session-details {
  display: grid;
  gap: var(--space-4);
  margin-block: var(--space-6);
}

.session-details h2 {
  margin: 0;
}

.drill-list {
  display: grid;
  gap: var(--space-4);
  padding: 0;
  list-style: none;
}

.drill-card {
  display: grid;
  gap: var(--space-4);
}

.drill-card h3 {
  margin: 0;
}

.drill-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.add-drill {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-3);
}

.add-drill .field {
  flex: 1 1 16rem;
  min-width: 0;
}

.editor-header h1 {
  margin: 0;
}

.editor-header p {
  color: var(--color-text-muted);
}

.session-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.development-tools {
  margin-top: var(--space-8);
}

.diagram-editor {
  display: grid;
  gap: var(--space-4);
}
</style>
