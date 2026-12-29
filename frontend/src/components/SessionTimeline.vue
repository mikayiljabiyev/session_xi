<script setup>
import { computed, ref } from 'vue'
import { duration } from '../plans.js'
const props = defineProps({ plan: Object, editable: Boolean })
const emit = defineEmits(['move'])
const active = ref(-1),
  target = ref(-1)
const palette = {
  'Warm-up': '#217b61',
  'Main part': '#1d6083',
  Game: '#80562b',
  'Cool-down': '#655187',
}
const segments = computed(() => {
  let minute = 0
  return props.plan.drills.map(({ drill, phase, durationMinutes }, index) => {
    const start = minute
    const length = Math.max(0, Number(durationMinutes) || 0)
    minute += length
    return {
      index,
      id: drill.id,
      title: drill.name || 'Untitled drill',
      length,
      start,
      end: minute,
      color: palette[phase] || '#315844',
    }
  })
})
function jump(id) {
  document.getElementById('entry-' + id)?.scrollIntoView({ block: 'start', behavior: 'smooth' })
}
function begin(event, index) {
  if (!event.isPrimary || event.button !== 0) return
  event.currentTarget.setPointerCapture(event.pointerId)
  active.value = target.value = index
}
function drag(event) {
  if (active.value < 0) return
  const row = document.elementFromPoint(event.clientX, event.clientY)?.closest('[data-order]')
  if (row) target.value = Number(row.dataset.order)
}
function cancel() {
  active.value = target.value = -1
}
function drop() {
  if (active.value !== -1 && target.value !== active.value)
    emit('move', active.value, target.value - active.value)
  cancel()
}
</script>
<template>
  <section class="card stack" v-if="segments.length">
    <div class="row">
      <h2 class="grow">Session timeline</h2>
      <span class="badge">{{ duration(plan) }} min</span>
    </div>
    <div class="track">
      <button
        v-for="s in segments"
        :key="s.id"
        :style="{ flexGrow: s.length || 1, background: s.color }"
        :aria-label="'Jump to ' + s.title"
        :title="s.title + ' · ' + s.length + ' min'"
        @click="jump(s.id)"
      >
        {{ s.index + 1 }}
      </button>
    </div>
    <small v-if="editable">Drag a handle to reorder, or focus it and use ↑ and ↓.</small>
    <div class="order">
      <div
        v-for="s in segments"
        :key="s.id"
        class="row"
        :data-order="s.index"
        :class="{ target: target === s.index, dragging: active === s.index }"
      >
        <button
          v-if="editable"
          class="grip"
          :aria-label="'Reorder ' + s.title"
          @pointerdown="begin($event, s.index)"
          @pointermove="drag"
          @pointerup="drop"
          @pointercancel="cancel"
          @lostpointercapture="cancel"
          @keydown.up.prevent="emit('move', s.index, -1)"
          @keydown.down.prevent="emit('move', s.index, 1)"
        >
          ⠿
        </button>
        <span :style="{ background: s.color }" class="swatch"></span>
        <button class="grow quiet jump" @click="jump(s.id)">{{ s.title }}</button>
        <small>{{ s.start }}–{{ s.end }} min</small>
      </div>
    </div>
  </section>
</template>
<style scoped>
.track {
  display: flex;
  gap: 2px;
  overflow: auto;
  border-radius: 0.6rem;
}
.track button {
  flex-basis: 0;
  padding: 0;
  min-width: 1.7rem;
  border: 0;
  border-radius: 0;
  color: white;
}
.grip {
  cursor: grab;
  touch-action: none;
  user-select: none;
  font-size: 1.4rem;
  padding: 0.2rem 0.65rem;
}
.swatch {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
}
.order .row {
  padding: 0.24rem;
  border-radius: 0.6rem;
  flex-wrap: nowrap;
}
.jump {
  text-align: left;
  padding-inline: 0;
  overflow-wrap: anywhere;
}
.target {
  background: #d6efdf;
  outline: 2px dashed #176345;
}
.dragging {
  opacity: 0.55;
}
</style>
