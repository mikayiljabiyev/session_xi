<script setup>
import Tactics from './TacticalSteps.vue'
const entry = defineModel({ required: true })
defineProps({ index: Number, last: Boolean, credit: String, preview: Boolean })
const emit = defineEmits(['remove', 'move', 'duplicate'])
function removeDiagram() {
  if (window.confirm('Remove the entire diagram and all steps?')) entry.value.drill.diagram = null
}
function removeDrill() {
  if (window.confirm('Remove this drill from the session?')) emit('remove')
}
</script>

<template>
  <article class="card stack drill">
    <div class="row">
      <span class="number">{{ String(index + 1).padStart(2, '0') }}</span>
      <div class="grow">
        <small>{{ entry.phase }}</small>
        <h2>{{ entry.drill.name || 'Untitled drill' }}</h2>
      </div>
      <strong class="badge">{{ entry.durationMinutes }} min</strong>
    </div>
    <small v-if="credit">Adapted from @{{ credit }}</small>
    <template v-if="preview">
      <Tactics v-if="entry.drill.diagram" preview v-model="entry.drill.diagram" />
      <p v-if="entry.drill.instructions" class="prose">{{ entry.drill.instructions }}</p>
      <div class="actions">
        <span v-if="entry.drill.hasPlayerRequirements"
          >{{ entry.drill.minOutfieldPlayers }}–{{ entry.drill.maxOutfieldPlayers }} outfield ·
          {{ entry.drill.minGoalkeepers
          }}{{
            entry.drill.maxGoalkeepers == null ? '+' : '–' + entry.drill.maxGoalkeepers
          }}
          keepers</span
        >
        <span v-if="entry.drill.requiredMiniGoals"
          >{{ entry.drill.requiredMiniGoals }} mini-goals</span
        >
      </div>
      <slot />
    </template>
    <template v-else>
      <label class="field">Drill name<input v-model.trim="entry.drill.name" /></label>
      <div class="grid">
        <label class="field"
          >Phase<select v-model="entry.phase">
            <option>Warm-up</option>
            <option>Main part</option>
            <option>Game</option>
            <option>Cool-down</option>
          </select></label
        >
        <label class="field"
          >Minutes<input type="number" min="1" v-model.number="entry.durationMinutes"
        /></label>
      </div>
      <label class="field"
        >Instructions<textarea
          rows="3"
          v-model="entry.drill.instructions"
          placeholder="Setup, rules and coaching points"
        ></textarea>
      </label>
      <details>
        <summary>Players &amp; equipment</summary>
        <div class="stack inset">
          <label class="field"
            >Mini-goals required<input
              type="number"
              min="0"
              v-model.number="entry.drill.requiredMiniGoals"
          /></label>
          <label
            ><input type="checkbox" v-model="entry.drill.hasPlayerRequirements" /> Set player
            limits</label
          >
          <div class="grid" v-if="entry.drill.hasPlayerRequirements">
            <label class="field"
              >Min outfield<input
                type="number"
                min="0"
                v-model.number="entry.drill.minOutfieldPlayers"
            /></label>
            <label class="field"
              >Max outfield<input
                type="number"
                min="0"
                v-model.number="entry.drill.maxOutfieldPlayers"
            /></label>
            <label class="field"
              >Min keepers<input type="number" min="0" v-model.number="entry.drill.minGoalkeepers"
            /></label>
            <label class="field"
              >Max keepers<input
                type="number"
                min="0"
                placeholder="Unlimited"
                v-model.number="entry.drill.maxGoalkeepers"
            /></label>
          </div>
        </div>
      </details>
      <button
        v-if="!entry.drill.diagram"
        @click="entry.drill.diagram = { layout: 'full', elements: [] }"
      >
        + Add diagram
      </button>
      <template v-else>
        <Tactics v-model="entry.drill.diagram" />
        <button class="quiet danger" @click="removeDiagram">Remove diagram</button>
      </template>
      <div class="actions divider">
        <button title="Move up" aria-label="Move up" :disabled="!index" @click="$emit('move', -1)">
          ↑
        </button>
        <button title="Move down" aria-label="Move down" :disabled="last" @click="$emit('move', 1)">
          ↓
        </button>
        <button @click="$emit('duplicate')">Duplicate</button>
        <button class="quiet danger" @click="removeDrill">Remove</button>
      </div>
    </template>
  </article>
</template>
