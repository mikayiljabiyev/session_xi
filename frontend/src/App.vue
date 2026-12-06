<script setup>
import { ref, computed } from 'vue'

const title = ref('V1 Thursday training')
const objective = ref('Build out under pressure')
const drills = ref([{id: 'drill-1', name: 'Keeper rotation', durationMinutes: 15, instructions: ''}, {id: 'drill-2', name: 'Build out against a press', durationMinutes: 20, instructions: ''}])
const newDrillName = ref('')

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

const removeDrill = (id) => {
  drills.value = drills.value.filter(drill => drill.id !== id)
}

const addDrill = () => {
  const name = newDrillName.value.trim()
  if (name === '') {
    return
  }
  drills.value.push({ id: crypto.randomUUID(), name: name, durationMinutes: 15, instructions: '' })
  newDrillName.value = ""
}

const moveDrill = (fromIndex, toIndex) => {
  if(fromIndex < 0 || fromIndex >= drills.value.length || toIndex < 0 || toIndex >= drills.value.length) {
    return
  }
  const removed = drills.value.splice(fromIndex, 1)
  drills.value.splice(toIndex, 0, removed[0])
}
</script>

<template>
  <h1>Session XI</h1>

  <label for="session-title">Session title</label>
  <input id="session-title" v-model="title" type="text" />
  <label for="session-objective">Session objective</label>
  <textarea id="session-objective" v-model="objective" rows="3"></textarea>

  <h2>{{ title }}</h2>
  <p>{{ objective }}</p>
  <label for="new-drill-name">New drill</label>
  <input id="new-drill-name" v-model="newDrillName" placeholder="New drill">
  <button type="button" @click="addDrill()">Add</button>
  <ol>
    <li v-for="(drill, index) in drills" :key="drill.id">
      <p>{{ drill.name }}</p>
      <label :for="'duration-' + drill.id">Duration</label>
      <input :id="'duration-' + drill.id" type="number" min="1" step="1" v-model.number="drill.durationMinutes">
      <button type="button" @click="removeDrill(drill.id)">Remove</button>
      <button type="button" @click="moveDrill(index, index - 1)" :disabled="index === 0">Move up</button>
      <button type="button" @click="moveDrill(index, index + 1)" :disabled="index === drills.length - 1">Move down</button>
      <label :for="'instructions-' + drill.id">Instructions</label>
      <textarea :id="'instructions-' + drill.id" v-model="drill.instructions" rows="3"></textarea>
    </li>
  </ol>
  <p>Total duration: {{ totalDurationMinutes }} minutes</p>
</template>

<style scoped></style>
