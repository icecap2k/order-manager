# Incidentes y lecciones

> **Para qué sirve esta página:** reunir los problemas **reales** que aparecieron construyendo este proyecto. Ninguno está inventado. Cada uno sigue el mismo esquema (síntoma, causa, arreglo, lección), porque aprender a depurar es tan importante como aprender la sintaxis.

La mayoría se pueden resumir en una frase: **la herramienta hacía algo razonable, pero distinto de lo que yo suponía.** Si guardas una sola idea de esta página, que sea esa.

## 1. Un `BUILD SUCCESS` que no había probado nada

**Síntoma.** Al ejecutar los tests por primera vez con Testcontainers, el build terminó en verde... con `Skipped: 11`.

**Causa.** Los tests de Postgres llevan `@Testcontainers(disabledWithoutDocker = true)`, que los **salta** si no encuentra Docker. Testcontainers busca el *socket* de Docker en `/var/run/docker.sock`, pero **Rancher Desktop** lo deja en `~/.rd/docker.sock`. No encontró nada y se saltó todo, sin error.

**Arreglo.** Indicarle dónde está, con **dos** variables (con solo `DOCKER_HOST` se siguieron saltando los 12 tests):

```bash
export DOCKER_HOST=unix://$HOME/.rd/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

**Lección.** Un verde con tests saltados es una falsa seguridad. **Mira siempre la línea `Tests run: N, ..., Skipped: M`**, no solo `BUILD SUCCESS`. En un sistema de integración continua conviene que la ausencia de Docker haga *fallar* el build.

## 2. Rancher Desktop no arrancaba: `vz driver is running but host agent is not`

**Síntoma.** Al abrir Rancher Desktop salía `Error Starting Rancher Desktop` y `limactl exited with code 1`. La API de estado decía `{"vmState":"ERROR"}` y el socket de Docker no existía.

**Causa.** Un archivo de estado **obsoleto**. En `~/Library/Application Support/rancher-desktop/lima/0/` había un `vz.pid` del 13 de noviembre de 2025, con el número de proceso `2679`. Tras reiniciar el Mac, ese número lo había reutilizado un proceso del sistema sin relación (`SoftwareUpdateSubscriber`, del usuario `_rmd`). Lima veía "un proceso vivo con ese número" y concluía que la máquina virtual existía, cuando ya no.

**Arreglo.** Comprobar con `ps -p 2679` que el número ya no era de Lima, cerrar Rancher del todo (`rdctl shutdown`), borrar **solo ese archivo** y reabrir. Arrancó a la primera (`vmState: STARTED`).

**Lección.** Los archivos de PID quedan huérfanos si algo se cierra mal, y los números se reutilizan. Cierra Rancher con `rdctl shutdown` en vez de apagar el Mac sin más, y **verifica qué es algo antes de borrarlo**.

## 3. `Connection refused` justo después de arrancar el contenedor

**Síntoma.** Con Docker ya encontrado, los tests de Postgres fallaban con `Connection to localhost:32769 refused`, aunque el contenedor estaba en marcha.

**Causa (tras descartar otra).** La primera sospecha fue que `localhost` se resolviera a IPv6 (`::1`); se probó forzando `127.0.0.1` y **no era eso**. Midiendo con un contenedor suelto se vio la causa real: **Rancher Desktop reenvía los puertos a tu Mac con un retraso de unos 3 segundos**. Testcontainers daba Postgres por listo en cuanto aparecía su mensaje en el log, y conectaba antes de que el puerto estuviera accesible.

**Arreglo.** Esperar a que el puerto **responda desde fuera**: `Wait.forListeningPort()`.

**Lección.** "El servicio dice que está listo" y "puedo conectarme" son cosas distintas. Y **formula una hipótesis, pruébala y descártala con datos** antes de cambiar código.

## 4. La JVM de los tests tardaba 30 segundos de más en cerrarse

**Síntoma.** Con los tests de Postgres, el build añadía `Surefire is going to kill self fork JVM. The exit has elapsed 30 seconds after System.exit(0)`. La ejecución pasaba de unos 15 s a unos 44 s.

**Causa (tras descartar otra).** La primera sospecha fue Ryuk (el contenedor "limpiador" de Testcontainers); se midió **con y sin** él y daba lo mismo (44 s y 42 s). La pista definitiva fue el número: **30 segundos es justo el tiempo máximo de conexión por defecto de Hikari**, el pool de conexiones. Con `ddl-auto=create-drop`, Hibernate intentaba **borrar las tablas** al cerrar el contexto, pero el contenedor ya se había parado, y Hikari esperaba 30 s a una conexión que nunca llegaba.

**Arreglo.** Cambiar a `ddl-auto=create`: crea las tablas al empezar y no las borra al acabar. Bajó a unos 15 s.

**Lección.** Cuando una espera tiene una duración "redonda" (30 s, 60 s), suele ser un *timeout* por defecto. Búscalo.

## 5. La página de la guía en blanco por el plugin de Mermaid

**Síntoma.** Al abrir la primera página con un diagrama, la pantalla se quedaba en blanco. La consola decía `The requested module '/node_modules/fastdom/fastdom.js' does not provide an export named 'default'`, y el servidor avisaba de `Failed to resolve dependency: debug, present in 'optimizeDeps.include'`.

**Causa.** El plugin `vitepress-plugin-mermaid` (su última versión es de septiembre de 2024) arrastra dependencias que ya no encajan con Mermaid 11 en el servidor de desarrollo.

**Arreglo.** Se quitó el plugin y se escribió un pequeño componente Vue que carga Mermaid directamente y sigue el modo claro/oscuro. Un segundo problema apareció después: el texto de las cajas salía **cortado**, porque Mermaid 11 pinta las etiquetas como `<p>` y las reglas de párrafo de VitePress (márgenes y altura de línea de 28 px) las agrandaban por encima de lo que Mermaid había medido. Se resolvió reseteando esos estilos y esperando a que carguen las tipografías antes de dibujar.

**Lección.** Una dependencia sin mantenimiento es una deuda. Y cuando algo sale cortado o desplazado, sospecha de **estilos heredados** del contexto.

## 6. `<<< fichero{1-3}` no recorta: solo resalta

**Síntoma.** Al incrustar un tramo de código con la sintaxis de VitePress, salía el **fichero entero**, con esas líneas resaltadas.

**Causa.** Yo había supuesto que `{1-3}` seleccionaba un rango de líneas. En VitePress, los números entre llaves indican qué líneas **resaltar**, no cuáles mostrar.

**Arreglo.** Una extensión propia con la sintaxis `<<< @/ruta/Fichero.java#L13-L18{14,16}`, que recorta el rango, conserva los números reales de línea y **hace fallar la construcción** si el rango ya no cabe en el fichero.

**Lección.** Prueba la herramienta con un caso mínimo antes de construir sobre una suposición. Un *spike* de diez minutos me ahorró reescribir páginas.

## 7. `curl` devolvía `415 Unsupported Media Type` sin motivo aparente

**Síntoma.** Al capturar respuestas reales de la API, casi todas las peticiones daban `415`.

**Causa.** En `zsh`, una variable sin comillas **no se divide en palabras**, a diferencia de `bash`. Yo había guardado `J='-H Content-Type:application/json'` y escribía `curl $J ...`: `zsh` pasaba `-H Content-Type:application/json` como **un solo argumento**, y `curl` lo interpretaba mal.

**Arreglo.** Usar una función (`postj() { curl -si -X POST "$1" -H 'Content-Type: application/json' -d "$2"; }`) en lugar de una variable con varios argumentos.

**Lección.** `bash` y `zsh` se comportan distinto con las variables. Si algo funciona "en todas partes menos en mi terminal", mira qué *shell* es.

## 8. El correo de Git no era el de la cuenta

**Síntoma.** Antes del primer *commit*, `git config user.email` devolvía `javier.valor@nestle.com`, no `xavi.valor@plainconcepts.com`.

**Causa.** La configuración global de Git tenía un correo de otro dominio (`nestle.com`), distinto del de la cuenta con la que se trabaja aquí.

**Arreglo.** Fijar el correo **solo para este repositorio**, sin tocar la configuración global: `git config user.email "xavi.valor@plainconcepts.com"`.

**Lección.** Comprueba tu identidad de Git **antes** del primer commit: corregir el autor de commits ya hechos es mucho más incómodo.

## 9. SDKMAN no funcionaba en macOS

**Síntoma.** SDKMAN, el gestor de versiones de Java habitual, no se podía usar.

**Causa.** SDKMAN no soporta el `bash` 3.2 que trae macOS de serie.

**Arreglo.** Instalar el JDK con Homebrew (`openjdk@21`) y apuntar `JAVA_HOME` a él.

**Lección.** Las herramientas de línea de comandos dependen del *shell* y de la versión del sistema; si una no funciona, existe casi siempre una alternativa.

## 10. Los ejemplos de internet no compilaban: Spring Boot 4 movió los paquetes

**Síntoma.** Los `import` de las anotaciones de test que se encuentran en tutoriales (`@WebMvcTest`, `@DataJpaTest`…) no existían.

**Causa.** Spring Boot 4 reorganizó sus módulos de test. Por ejemplo, `WebMvcTest` pasó a `org.springframework.boot.webmvc.test.autoconfigure`.

**Arreglo.** En vez de adivinar, se **listó el contenido de los `.jar`** descargados para ver dónde estaba cada clase.

**Lección.** Con una versión muy reciente, la documentación de internet puede estar desfasada. La fuente de verdad es el propio código y los artefactos que tienes descargados.

## 11. Un fallo que no pude reproducir

**Síntoma.** Al hacer la comprobación final de la guía, `./mvnw clean verify` terminó en `BUILD FAILURE` **a los 6 segundos**, sin ninguna línea `Tests run`: falló antes de llegar a ejecutar un solo test. Pocos segundos antes, el mismo comando había pasado sin problemas.

**Causa.** **No determinada.** Para ahorrar ruido yo filtraba la salida con `grep`, así que el mensaje del error se perdió. Las cuatro ejecuciones siguientes (una con el log completo guardado y otras dos con un log por ejecución) terminaron todas en verde: 99 tests, 0 saltados, unos 20 segundos.

Hay una hipótesis razonable, **pero sin comprobar**: el editor (el servidor de lenguaje de Java de VS Code) también compila dentro de `target/`, y una carrera con el `clean` de Maven podría hacer fallar el borrado. Hay una pista a favor: antes, en el capítulo del dominio, se vieron mensajes `Unresolved compilation problems`, típicos del compilador del editor y no del de Maven, lo que demuestra que a veces las clases de `target/` las genera el editor. Pero es una pista, no una prueba.

**Arreglo.** Ninguno: no se reprodujo. Si volviera a ocurrir, lo primero sería guardar el log completo, y descartar la hipótesis cerrando el editor o desactivando su compilación automática.

**Lección.** Dos, y son incómodas. La primera: **no filtres la salida cuando algo falla**; guarda el log entero y filtra después. La segunda: un fallo que no se repite no demuestra que no haya un problema, pero tampoco permite afirmar cuál es. Anotarlo como "causa desconocida" es más honesto, y más útil, que inventar una explicación.

## 12. Angular 22 no se podía ni crear: Node demasiado viejo

**Síntoma.** `npx @angular/cli new` terminó con `The Angular CLI requires a minimum Node.js version of v22.22.3 or v24.15.0 or v26.0.0`, tras varios avisos `EBADENGINE`. La máquina tenía la 22.13.1.

**Causa.** La última versión de Angular exige una versión de Node más reciente que la instalada. No es un fallo del proyecto: es un requisito de la herramienta.

**Arreglo.** Node lo gestiona `nvm`, así que bastó `nvm install 22` (quedó la 22.23.4) y `nvm alias default 22`, sin instalar nada global del sistema. Un detalle que despista: `nvm` es una **función de la terminal**, no un programa, y los scripts no la heredan; hay que ejecutar `source ~/.nvm/nvm.sh && nvm use 22` antes de `npm` o `npx`.

**Lección.** Mira los requisitos de versión **antes** de crear el proyecto, y averigua cómo gestiona tu máquina cada herramienta (aquí `nvm`, no Homebrew) antes de instalar otra copia.

## 13. Instalar `openapi-typescript` rompió Vitest

**Síntoma.** `npm i -D openapi-typescript` falló con `ERESOLVE` (la herramienta pide TypeScript 5 y el proyecto usa el 6). Con `--legacy-peer-deps` se instaló, pero después `ng test` dio `The vitest package was not found`.

**Causa.** Ese modo ignora las dependencias de pares, y al reescribir el árbol dejó fuera `vite`, que Vitest necesita. Lo comprobé con `node -e "import('vitest/node')"`: `Cannot find package 'vite'`. El paquete `vitest` sí estaba en `node_modules`, así que el mensaje de Angular despistaba.

**Arreglo.** Restaurar `package-lock.json` desde git, añadir a `package.json` un bloque `overrides` que obliga a la herramienta a usar el TypeScript del proyecto, y ejecutar un `npm install` normal. Resultado: build y 23 tests en verde.

**Lección.** `--legacy-peer-deps` no es un atajo inocuo: cambia lo que se instala. Tras tocar dependencias, **vuelve a ejecutar los tests**, no solo el build.

## El patrón común

| Incidente | La suposición que fallaba |
|---|---|
| Tests saltados | "Si el build está verde, se ha probado todo" |
| `vz.pid` | "Un número de proceso identifica siempre al mismo proceso" |
| `Connection refused` | "Si el servicio dice que está listo, puedo conectarme" |
| 30 s de cierre | "La espera extra es culpa del contenedor limpiador" |
| Mermaid | "Un plugin popular seguirá funcionando con la última versión" |
| `<<<{1-3}` | "Las llaves seleccionan líneas" |
| `curl 415` | "`zsh` divide las variables como `bash`" |
| Fallo intermitente | "Si no se repite, no hay nada que aprender" |
| Node viejo | "La última versión de una herramienta funciona con lo que ya tengo" |

En todos los casos, lo que resolvió el problema no fue saber más Java, sino **medir en vez de suponer**.
