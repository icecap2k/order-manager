import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vitepress'
import { sidebar } from './sidebar.mts'

const docsRoot = fileURLToPath(new URL('..', import.meta.url))
const repoRoot = path.resolve(docsRoot, '..')
const LANGUAGES: Record<string, string> = {
  '.java': 'java',
  '.xml': 'xml',
  '.properties': 'properties',
  '.yml': 'yaml',
  '.conf': 'nginx',
  '.yaml': 'yaml',
  '.py': 'python',
  '.ts': 'typescript',
  '.json': 'json',
  '.sh': 'bash',
  '.md': 'markdown'
}

/**
 * Sintaxis propia para enseñar un tramo de un fichero real del repositorio:
 *   <<< @/../backend/src/.../Order.java#L13-L18{14,16-17}
 * Lee el fichero, recorta las líneas 13 a 18, las numera con su número real y resalta las líneas
 * indicadas (también con numeración real). Si el rango se sale del fichero, el build falla:
 * así una guía desactualizada no pasa desapercibida.
 */
const SLICE = /^<<<[ \t]+@\/(\S+?)#L(\d+)(?:-L?(\d+))?(?:\{([\d,\- ]+)\})?[ \t]*$/gm

function expandSlice(rel: string, fromText: string, toText: string | undefined, highlight: string | undefined) {
  const file = path.resolve(docsRoot, rel)
  if (!file.startsWith(repoRoot + path.sep)) throw new Error(`Ruta fuera del repositorio: ${rel}`)
  if (!fs.existsSync(file)) throw new Error(`No existe el fichero incrustado: ${rel}`)
  const lines = fs.readFileSync(file, 'utf8').split('\n')
  if (lines[lines.length - 1] === '') lines.pop()
  const from = Number(fromText)
  const to = toText ? Number(toText) : from
  if (from < 1 || to < from || to > lines.length) {
    throw new Error(`Rango L${from}-L${to} fuera de ${rel} (${lines.length} líneas)`)
  }
  const relative = (highlight ?? '')
    .split(',')
    .map((part) => part.trim())
    .filter(Boolean)
    .map((part) => {
      const [a, b = a] = part.split('-').map(Number)
      if (a < from || b > to) throw new Error(`Resaltado ${part} fuera del rango L${from}-L${to} de ${rel}`)
      return a === b ? `${a - from + 1}` : `${a - from + 1}-${b - from + 1}`
    })
  const language = path.basename(file) === 'Dockerfile' ? 'docker' : (LANGUAGES[path.extname(file)] ?? 'text')
  const marks = relative.length ? ` {${relative.join(',')}}` : ''
  // VitePress solo pinta títulos dentro de grupos de pestañas: la cabecera con fichero y líneas es propia.
  const shown = path.relative(repoRoot, file).replace(/^backend\/src\/(main|test)\/java\/com\/plainconcepts\/orders\//, '$1 · …/orders/')
  const caption = `<p class="code-caption">${shown} · líneas ${from}-${to}</p>`
  return `${caption}\n\n\`\`\`${language}:line-numbers=${from}${marks}\n${lines.slice(from - 1, to).join('\n')}\n\`\`\``
}

export default defineConfig({
  lang: 'es',
  // En GitHub Pages la guía vive en /order-manager/; en local, en la raíz.
  base: process.env.DOCS_BASE ?? '/',
  title: 'Order Manager, paso a paso',
  description: 'Aprende Java, Spring Boot y DDD construyendo un backend real, línea a línea.',
  cleanUrls: true,
  // Los enlaces a localhost solo existen mientras la aplicación (o esta guía) está en marcha.
  ignoreDeadLinks: [/^https?:\/\/localhost(:\d+)?/],
  markdown: {
    lineNumbers: true,
    // Los bloques ```mermaid se dibujan en el navegador con el componente Mermaid.vue
    config(md) {
      md.core.ruler.before('normalize', 'code-slices', (state) => {
        state.src = state.src.replace(SLICE, (_match, rel, from, to, highlight) =>
          expandSlice(rel, from, to, highlight)
        )
      })
      const fence = md.renderer.rules.fence!
      md.renderer.rules.fence = (tokens, idx, options, env, self) => {
        const token = tokens[idx]
        if (token.info.trim() === 'mermaid') {
          return `<Mermaid code="${encodeURIComponent(token.content)}" />`
        }
        return fence(tokens, idx, options, env, self)
      }
    }
  },
  themeConfig: {
    nav: [
      { text: 'Guía', link: '/guide/intro/que-construimos' },
      { text: 'Plan del proyecto', link: '/BACKLOG' }
    ],
    sidebar,
    outline: { label: 'En esta página', level: [2, 3] },
    docFooter: { prev: 'Anterior', next: 'Siguiente' },
    darkModeSwitchLabel: 'Apariencia',
    sidebarMenuLabel: 'Menú',
    returnToTopLabel: 'Volver arriba',
    lightModeSwitchTitle: 'Cambiar a modo claro',
    darkModeSwitchTitle: 'Cambiar a modo oscuro',
    search: {
      provider: 'local',
      options: {
        translations: {
          button: { buttonText: 'Buscar', buttonAriaLabel: 'Buscar' },
          modal: {
            noResultsText: 'Sin resultados para',
            resetButtonTitle: 'Borrar búsqueda',
            footer: { selectText: 'seleccionar', navigateText: 'navegar', closeText: 'cerrar' }
          }
        }
      }
    }
  }
})
