// Comprueba la guía contra el código real.
//   1. Todo `<<< @/ruta#Lx-Ly` apunta a un fichero existente y a un rango que cabe en él.
//   2. Informa de qué parte del código del proyecto aparece ya en alguna página.
// Uso: npm run docs:check            -> valida y muestra la cobertura (falla solo si hay errores)
//      npm run docs:check -- --strict -> además falla si falta código de producción por mostrar (y lista los huecos)
//      npm run docs:check -- --verbose -> lista los huecos también de los tests (que se explican por método)
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const docsRoot = path.resolve(fileURLToPath(new URL('..', import.meta.url)))
const repoRoot = path.resolve(docsRoot, '..')
const strict = process.argv.includes('--strict')
const verbose = process.argv.includes('--verbose')

const DIRECTIVE = /^<<<[ \t]+@\/(\S+?)(?:#L(\d+)(?:-L?(\d+))?)?(?:\{[\d,\- ]+\})?[ \t]*$/

function walk(dir, accept, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['node_modules', 'target', '.git', 'dist', 'cache'].includes(entry.name)) continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(full, accept, out)
    else if (accept(full)) out.push(full)
  }
  return out
}

const lineCount = (file) => {
  const lines = fs.readFileSync(file, 'utf8').split('\n')
  if (lines.at(-1) === '') lines.pop()
  return lines
}

// --- 1. Directivas de las páginas ---
const errors = []
const shown = new Map() // fichero absoluto -> Set de líneas (1-based) que se muestran
const pages = walk(docsRoot, (f) => f.endsWith('.md'))
for (const page of pages) {
  let inFence = false
  fs.readFileSync(page, 'utf8').split('\n').forEach((text, i) => {
    const where = `${path.relative(docsRoot, page)}:${i + 1}`
    if (/^\s*```/.test(text)) inFence = !inFence
    // Vue interpreta {{ ... }} en el texto de la página (y en el código en línea): la deja en blanco al renderizar.
    if (!inFence && !page.includes('node_modules') && /\{\{/.test(text) && !text.includes('v-pre')) {
      errors.push(`${where} contiene "{{": Vue lo interpreta y la página sale vacía; reescríbelo sin llaves dobles`)
    }
    const m = DIRECTIVE.exec(text)
    if (!m) return
    const file = path.resolve(docsRoot, m[1])
    if (!file.startsWith(repoRoot + path.sep)) return errors.push(`${where} ruta fuera del repositorio: ${m[1]}`)
    if (!fs.existsSync(file)) return errors.push(`${where} no existe el fichero: ${m[1]}`)
    const total = lineCount(file).length
    const from = m[2] ? Number(m[2]) : 1
    const to = m[2] ? Number(m[3] ?? m[2]) : total
    if (from < 1 || to < from || to > total) {
      return errors.push(`${where} rango L${from}-L${to} fuera de ${path.relative(repoRoot, file)} (${total} líneas)`)
    }
    const set = shown.get(file) ?? new Set()
    for (let n = from; n <= to; n++) set.add(n)
    shown.set(file, set)
  })
}

// --- 2. Cobertura de código mostrado ---
// Líneas que la guía no necesita comentar: en blanco, llaves o etiquetas que solo cierran, comentarios.
const isTrivial = (line, ext) =>
  /^\s*[})\];,]*\s*$/.test(line) ||
  /^\s*<\/[\w.:-]+>\s*$/.test(line) ||
  /^\s*(\/\/|\/\*|\*|#|<!--)/.test(line) ||
  (ext === '.java' && /^\s*(package|import)\s/.test(line)) ||
  (ext === '.ts' && /^\s*import\s/.test(line)) ||
  (ext === '.py' && /^\s*(from|import)\s/.test(line))

const groups = [
  {
    name: 'Producción',
    required: true,
    files: [
      ...walk(path.join(repoRoot, 'backend/src/main'), (f) => /\.(java|properties)$/.test(f)),
      path.join(repoRoot, 'backend/pom.xml'),
      path.join(repoRoot, 'docker-compose.yml'),
      path.join(repoRoot, '.github/workflows/ci.yml'),
      ...walk(path.join(repoRoot, 'risk-service/src'), (f) => f.endsWith('.py') && fs.statSync(f).size > 0),
      ...walk(path.join(repoRoot, 'frontend/src'), (f) => f.endsWith('.ts') && !/\.spec\.ts$|testing\.ts$|\.d\.ts$/.test(f)),
      path.join(repoRoot, 'frontend/proxy.conf.js'),
      path.join(repoRoot, 'frontend/nginx.conf'),
      path.join(repoRoot, 'backend/Dockerfile'),
      path.join(repoRoot, 'risk-service/Dockerfile'),
      path.join(repoRoot, 'frontend/Dockerfile')
    ]
  },
  {
    name: 'Tests',
    required: false,
    files: [
      ...walk(path.join(repoRoot, 'backend/src/test'), (f) => f.endsWith('.java')),
      ...walk(path.join(repoRoot, 'risk-service/tests'), (f) => f.endsWith('.py') && fs.statSync(f).size > 0),
      ...walk(path.join(repoRoot, 'frontend/src'), (f) => /\.spec\.ts$|testing\.ts$/.test(f))
    ]
  }
]

let missingProduction = 0
for (const group of groups) {
  let relevant = 0
  let covered = 0
  const gaps = []
  for (const file of group.files.sort()) {
    const ext = path.extname(file)
    const set = shown.get(file) ?? new Set()
    const lines = lineCount(file)
    const missing = []
    let inDoc = false
    lines.forEach((text, i) => {
      if (ext === '.py') {
        const quotes = (text.match(/"""/g) ?? []).length
        const wasIn = inDoc
        if (quotes % 2 === 1) inDoc = !inDoc
        if (wasIn || quotes > 0) return
      }
      if (isTrivial(text, ext)) return
      relevant++
      if (set.has(i + 1)) covered++
      else missing.push(i + 1)
    })
    if (missing.length) gaps.push(`  ${path.relative(repoRoot, file)}: ${missing.length} líneas sin mostrar (${missing.slice(0, 6).join(', ')}${missing.length > 6 ? '…' : ''})`)
  }
  const pct = relevant ? Math.round((100 * covered) / relevant) : 100
  console.log(`${group.name}: ${covered}/${relevant} líneas de código mostradas (${pct} %) en ${group.files.length} ficheros`)
  if (gaps.length && (verbose || (strict && group.required))) console.log(gaps.join('\n'))
  if (group.required) missingProduction = relevant - covered
}

if (errors.length) {
  console.error(`\n${errors.length} directiva(s) rota(s):\n` + errors.map((e) => `  ✗ ${e}`).join('\n'))
  process.exit(1)
}
console.log(`\n✓ ${[...shown.values()].length} ficheros incrustados, todas las directivas son válidas.`)
if (strict && missingProduction > 0) {
  console.error(`✗ --strict: faltan ${missingProduction} líneas de código de producción por mostrar.`)
  process.exit(1)
}
