<script setup>
import { duration } from '../plans.js'
const plan = defineModel({ required: true })
</script>
<template>
  <section class="card stack">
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
        >Goalkeepers<input type="number" min="0" v-model.number="plan.requirements.goalkeepers"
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
</template>
