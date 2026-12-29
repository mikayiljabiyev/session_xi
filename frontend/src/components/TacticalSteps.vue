<script setup>
import { computed, ref, watch } from 'vue'
import PitchDiagram from './PitchDiagram.vue'
const diagram = defineModel({ required: true })
const props = defineProps({ preview: Boolean })
const index = ref(0),
  version = ref(0)
const frames = computed(() => [diagram.value, ...(diagram.value.steps || [])])
const frame = computed(() => frames.value[index.value])
watch(
  () => props.preview,
  () => (index.value = 0),
)
function replace(all, active) {
  const [first, ...steps] = all.map(({ layout, elements, caption }) => ({
    layout,
    elements,
    caption,
  }))
  diagram.value = { ...first, steps }
  index.value = active
  version.value++
}
function add() {
  const all = [...frames.value]
  const { layout, elements } = frame.value
  all.splice(index.value + 1, 0, { layout, elements: structuredCloneSafe(elements), caption: '' })
  replace(all, index.value + 1)
}
function structuredCloneSafe(elements) {
  return elements.map((e) => ({ ...e }))
}
function move(step) {
  const all = [...frames.value]
  all.splice(index.value + step, 0, all.splice(index.value, 1)[0])
  replace(all, index.value + step)
}
function remove() {
  if (!window.confirm('Remove this diagram step?')) return
  const remaining = frames.value.filter((_, i) => i !== index.value)
  replace(remaining, Math.min(index.value, remaining.length - 1))
}
</script>
<template>
  <section class="stack tactics">
    <div v-if="!preview || frames.length > 1" class="actions">
      <strong class="grow">Step {{ index + 1 }} of {{ frames.length }}</strong>
      <button :disabled="!index" @click="index--">Previous step</button>
      <button :disabled="index === frames.length - 1" @click="index++">Next step</button>
    </div>
    <div v-if="!preview" class="actions">
      <button :disabled="frames.length >= 20" @click="add">+ Copy as next step</button>
      <template v-if="frames.length > 1">
        <button :disabled="!index" @click="move(-1)">Earlier</button>
        <button :disabled="index === frames.length - 1" @click="move(1)">Later</button>
        <button class="quiet danger" @click="remove">Remove step</button>
      </template>
    </div>
    <PitchDiagram
      :key="version + '-' + index"
      :readonly="preview"
      v-model:layout="frame.layout"
      v-model:elements="frame.elements"
    />
    <p v-if="preview && frame.caption" class="prose">{{ frame.caption }}</p>
    <label v-if="!preview" class="field"
      >Step note<input maxlength="500" placeholder="What happens next?" v-model="frame.caption"
    /></label>
  </section>
</template>
