<script setup lang="ts">
import { ref } from "vue";

const count = ref(0);
const result = ref("Call a Kotlin function below");

async function callPing() {
  const bridge = (window as any).saucer;
  result.value = String(await bridge.exposed.ping());
}

async function callAdd() {
  const bridge = (window as any).saucer;
  result.value = String(await bridge.exposed.add(20, 22));
}
</script>

<template>
  <main>
    <h1>Vite + Vue + saucer</h1>
    <p>
      The production build of this Vue app is embedded into the Kotlin
      Multiplatform launcher and served to saucer's webview.
    </p>
    <button type="button" @click="count++">
      Clicked {{ count }} {{ count === 1 ? "time" : "times" }}
    </button>

    <h2>Kotlin bridge</h2>
    <p class="result">{{ result }}</p>
    <div class="actions">
      <button type="button" @click="callPing">Call ping()</button>
      <button type="button" @click="callAdd">Call add(20, 22)</button>
    </div>
  </main>
</template>
