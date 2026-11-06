<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useData } from 'vitepress'

const props = defineProps<{ code: string }>()
const { isDark } = useData()
const svg = ref('')
const failed = ref(false)
let counter = 0

async function draw() {
  try {
    const { default: mermaid } = await import('mermaid')
    // Mermaid mide el texto al dibujar: hay que esperar a las tipografías y usar la misma que la página.
    await document.fonts?.ready
    mermaid.initialize({
      startOnLoad: false,
      theme: isDark.value ? 'dark' : 'neutral',
      fontFamily: getComputedStyle(document.body).fontFamily
    })
    const { svg: out } = await mermaid.render(`mermaid-${Date.now()}-${counter++}`, decodeURIComponent(props.code))
    svg.value = out
    failed.value = false
  } catch (error) {
    console.error('Mermaid no pudo dibujar el diagrama', error)
    failed.value = true
  }
}

onMounted(draw)
watch(isDark, draw)
</script>

<template>
  <div class="mermaid-diagram">
    <div v-if="svg" v-html="svg" />
    <pre v-else-if="failed"><code>{{ decodeURIComponent(props.code) }}</code></pre>
    <p v-else class="mermaid-loading">Dibujando diagrama…</p>
  </div>
</template>

<style scoped>
/* Las etiquetas de Mermaid son <p>: sin esto heredan márgenes y altura de línea de los párrafos de VitePress. */
.mermaid-diagram :deep(p) {
  margin: 0;
  line-height: 1.4;
}
.mermaid-diagram {
  margin: 16px 0;
  padding: 16px;
  overflow-x: auto;
  text-align: center;
  border: 1px solid var(--vp-c-divider);
  border-radius: 8px;
  background: var(--vp-c-bg-soft);
}
.mermaid-loading {
  color: var(--vp-c-text-3);
  margin: 0;
}
</style>
