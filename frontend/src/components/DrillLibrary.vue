<script setup>
import { computed, ref } from 'vue'
import DrillCard from './DrillCard.vue'
const props = defineProps({ bookmarks: Array })
defineEmits(['use', 'forget'])
const drillFilter = ref('')
const matchingDrills = computed(() =>
  props.bookmarks.filter((b) =>
    [b.entry.drill.name, b.entry.phase, b.credit.coach, b.entry.drill.instructions]
      .join(' ')
      .toLowerCase()
      .includes(drillFilter.value.toLowerCase()),
  ),
)
</script>
<template>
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
        <button class="primary" @click="$emit('use', b)">Use in new session</button>
        <button class="danger" @click="$emit('forget', b)">Remove from library</button>
      </div>
    </DrillCard>
  </div>
</template>
