# GitHub Actions: el fichero de CI/CD

> **Objetivo de esta página:** entender, línea a línea, `.github/workflows/ci.yml`: qué pasa en GitHub cada vez que subes código, cómo se prueban en paralelo los cuatro proyectos y cómo se publican las imágenes Docker.

::: warning Este fichero todavía no se ha ejecutado en GitHub
El repositorio es solo local, sin remoto. Lo que sí se comprobó en la máquina: que el YAML se parsea y tiene los seis jobs con sus dependencias, y que los comandos de los jobs de Python y Angular funcionan (18 tests de `pytest`; los tipos generados están al día). Las versiones de las *actions* (`@v4`, `@v5`, `@v6`) y los pasos de Docker solo se confirmarán en la primera ejecución real.
:::

## Qué son CI y CD

- **CI (integración continua):** cada vez que alguien sube código, una máquina limpia lo **construye y lo prueba** automáticamente. Si algo se rompe, te enteras en minutos y no cuando alguien lo despliega.
- **CD (entrega continua):** el paso siguiente: si todo está verde, el resultado (aquí, las imágenes Docker) se **publica** solo.

**GitHub Actions** es el sistema de GitHub para esto: un fichero YAML en `.github/workflows/` describe qué ejecutar y cuándo.

::: tip Si vienes de TypeScript
Es como los scripts de `package.json` (`test`, `build`), pero ejecutados en un servidor de GitHub, en una máquina virtual nueva cada vez, y disparados por eventos de git en lugar de por ti.
:::

| Palabra | Significa |
|---|---|
| **workflow** | El fichero completo (`ci.yml`) |
| **job** | Un grupo de pasos que corre en **su propia máquina virtual**; por defecto, en paralelo con los demás |
| **step** | Un paso dentro de un job: un comando (`run:`) o una *action* reutilizable (`uses:`) |
| **action** | Un paso ya hecho por otra persona, p. ej. `actions/checkout` descarga el código |
| **runner** | La máquina que ejecuta un job (`ubuntu-latest`: un Linux con Docker, Java, Node y Python preinstalados) |

El esquema del fichero:

```mermaid
flowchart LR
  push["push a main /<br/>pull request"]:::ext
  be["backend<br/>Java"]:::app
  py["risk-service<br/>Python"]:::app
  fe["frontend<br/>Angular"]:::app
  dc["docs<br/>VitePress"]:::app
  smoke["compose-smoke<br/>4 servicios"]:::infra
  tag["etiqueta v*"]:::ext
  pub["publish-images<br/>ghcr.io"]:::infra
  push --> be & py & fe & dc
  be & py & fe & dc --> smoke
  tag --> smoke
  smoke -->|"solo con etiqueta"| pub
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef ext fill:#7c3aed,stroke:#5b21b6,color:#fff
```

## Cuándo se ejecuta y con qué permisos

<<< @/../.github/workflows/ci.yml#L12-L30{12,14,15,16,17,18,21,22,23,27,28,30}

- **L12** — `name: CI`: el nombre que verás en la pestaña **Actions** de GitHub.
- **L14-L18** — `on:` define los **eventos** que disparan el workflow:
  - **L15-L16** — un `push` a la rama `main`.
  - **L17** — un `push` de una **etiqueta** que empiece por `v` (`v1.0.0`). Es lo que activa la publicación.
  - **L18** — cualquier `pull_request`: así los cambios se prueban **antes** de fusionarlos.
- **L21-L23** — `concurrency`: agrupa las ejecuciones por workflow y rama (`github.ref`). Con `cancel-in-progress: true`, si subes otro commit mientras corre la anterior, **se cancela la vieja**: no tiene sentido probar un commit que ya ha quedado obsoleto, y ahorra minutos.
- **L27-L28** — `permissions: contents: read`: el token automático (`GITHUB_TOKEN`) que GitHub entrega a cada ejecución solo puede **leer** el repositorio. Es el principio de **mínimo privilegio**: si un paso se viera comprometido, no podría escribir nada. El job de publicación pedirá más permisos, y solo él.
- **L30** — `jobs:`: a partir de aquí se listan los jobs. Cada clave (`backend`, `risk-service`...) es el identificador de un job.

## Job `backend`: Java

<<< @/../.github/workflows/ci.yml#L32-L67{32,33,34,35,36,37,38,39,41,42,43,44,45,50,51,55,56,57,58,59,60,62,63,64,65,66,67}

- **L32-L34** — El job se llama `backend` y corre en `ubuntu-latest`.
- **L35-L37** — `defaults.run.working-directory: backend`: todos los `run:` de este job se ejecutan desde la carpeta `backend/`, como si hicieras `cd backend` antes de cada comando.
- **L38-L39** — `actions/checkout@v4` **descarga el código** del repositorio en la máquina. Sin este paso la máquina está vacía.
- **L41-L45** — `actions/setup-java@v4` instala el JDK: distribución Temurin, versión 21 (la del proyecto). `cache: maven` guarda la carpeta `~/.m2` entre ejecuciones, con el hash del `pom.xml` como clave, para no volver a descargar todas las dependencias cada vez.
- **L50-L51** — `./mvnw -B verify`: el mismo comando que usas en local (`-B` = modo por lotes, sin barras de progreso que ensucian el log). Ejecuta los tests, incluidos los de Postgres con **Testcontainers** (los runners de GitHub traen Docker, así que no se saltan), la puerta de cobertura de JaCoCo (90 %) y el test del [contrato OpenAPI](../integracion/contrato), que falla si el código y `contract/openapi.json` no coinciden.
- **L55-L60** — Un paso propio. Recuerda el [incidente 1](../apendices/incidentes#_1-un-build-success-que-no-habia-probado-nada): un `BUILD SUCCESS` con tests saltados no prueba nada. Surefire escribe un XML por clase de test con el atributo `skipped="N"`; `grep -lE 'skipped="[1-9]'` lista los ficheros donde `N` no es cero. Si encuentra alguno (`then`), imprime un error con el formato `::error::` (GitHub lo muestra destacado) y `exit 1` **falla el job**. En local se comprobó que con la última ejecución de Java este `grep` no encuentra ninguno.
- **L62-L67** — Sube el informe de cobertura como **artefacto** (un fichero descargable desde la página de la ejecución). `if: always()` hace que se suba **también cuando el job falla**, que es justo cuando lo necesitas para investigar.

## Job `risk-service`: Python

<<< @/../.github/workflows/ci.yml#L70-L90{70,71,72,73,74,75,76,77,79,80,81,82,85,86,89,90}

- **L70-L77** — Igual que antes, pero trabajando en `risk-service/`.
- **L79-L82** — `astral-sh/setup-uv` instala `uv` (la herramienta de Python del proyecto). `enable-cache` guarda las dependencias descargadas, con `uv.lock` como clave.
- **L85-L86** — `uv sync --frozen`: instala **exactamente** las versiones de `uv.lock`; si el lock no coincide con `pyproject.toml`, falla en lugar de resolver versiones nuevas. Es el mismo criterio que `npm ci`.
- **L89-L90** — `uv run pytest`: ejecuta los 18 tests. La cobertura ya va configurada en `pyproject.toml`, así que no hace falta añadir nada.

## Job `frontend`: Angular

<<< @/../.github/workflows/ci.yml#L93-L123{93,94,95,96,97,98,99,100,103,104,105,106,107,110,114,115,116,117,119,120,122,123}

- **L103-L107** — `actions/setup-node@v4` instala Node 22. `"22"` coge la última 22.x, que cumple el mínimo que exige Angular 22 (el [incidente 12](../apendices/incidentes#_12-angular-22-no-se-podia-ni-crear-node-demasiado-viejo) fue justo eso). `cache: npm` cachea las descargas; como el `package-lock.json` no está en la raíz, hay que indicarlo con `cache-dependency-path`.
- **L110** — `npm ci`: instala exactamente lo que dice el `package-lock.json` y falla si no coincide con `package.json` (a diferencia de `npm install`, que puede modificar el lock).
- **L114-L117** — Comprueba que los **tipos generados están al día**. Regenera `schema.d.ts` desde el contrato (`npm run gen:api`) y `git diff --exit-code` **falla si el fichero cambió**: significa que alguien actualizó el contrato (o los tipos) sin regenerar el otro. En local se comprobó que, ahora mismo, no hay diferencias.
- **L119-L120** — Los 23 tests. `--watch=false` es imprescindible: sin él, Vitest se quedaría esperando cambios y el job no terminaría nunca.
- **L122-L123** — `ng build`: comprueba que la aplicación compila.

## Job `docs`: la guía

<<< @/../.github/workflows/ci.yml#L126-L149{126,127,128,129,130,131,132,133,135,136,137,138,139,141,144,145,148,149}

- **L135-L141** — Igual que el frontend: Node 22 y `npm ci`, esta vez en `docs/`.
- **L144-L145** — `npm run docs:check -- --strict`: falla si algún rango de línea de la guía apunta a algo que ya no existe o si queda código de producción sin explicar. El `--` separa los argumentos de `npm` de los del script.
- **L148-L149** — `docs:build`: un enlace roto hace fallar la construcción.

Es lo que antes hacías a mano antes de cada commit: ahora lo hace una máquina por ti.

## Job `compose-smoke`: probar el sistema entero

<<< @/../.github/workflows/ci.yml#L152-L184{152,153,154,155,156,157,159,160,164,165,168,169,170,171,172,173,174,175,176,178,179,180,182,183,184}

Los cuatro jobs anteriores prueban cada pieza **por separado**. Este comprueba que **funcionan juntas**: una *prueba de humo* (*smoke test*): "enciendes el aparato y compruebas que no echa humo".

- **L155** — `needs: [...]`: este job **no empieza** hasta que los cuatro anteriores hayan terminado bien. Si uno falla, este se omite. Sin `needs`, todos los jobs corren a la vez.
- **L159-L160** — `docker compose up -d --build --wait`: construye las tres imágenes y arranca los cuatro servicios (el mismo comando que en local). `--wait` espera a que estén sanos, **pero solo los que tienen `healthcheck`** (Postgres y Python).
- **L164-L165** — El backend no tiene `healthcheck`, así que puede seguir arrancando. `curl` pregunta a `/actuator/health` con reintentos: `-s` silencioso, `-f` falla si el código HTTP es de error, `--retry 40 --retry-delay 3` reintenta hasta 40 veces cada 3 s (unos 2 minutos), y `--retry-all-errors` también reintenta cuando la conexión es rechazada porque el puerto aún no está abierto.
- **L168-L176** — Un recorrido real **a través de nginx** (puerto 4200, no el 8080): crea un pedido y extrae su `id` con un `python3 -c` de una línea (L170-L171); le añade una línea de 150 unidades a 120,50 € (L172-L173); pide su riesgo y lo imprime (L174-L175); y `grep -q '"level":"HIGH"'` hace que el paso **falle si la respuesta no dice `HIGH`** (L176). Es la misma prueba manual que hicimos en el [capítulo 9](../integracion/compose), automatizada. Prueba nginx → Java → Python → Postgres de una vez.
- **L178-L180** — `if: failure()`: este paso **solo se ejecuta si algún paso anterior falló**, y muestra los logs de todos los contenedores para saber por qué.
- **L182-L184** — `if: always()`: apaga y borra los contenedores y volúmenes pase lo que pase. En un runner de GitHub no importa dejar basura (la máquina se destruye), pero es buena costumbre.

## Job `publish-images`: el CD

<<< @/../.github/workflows/ci.yml#L188-L219{188,189,190,191,192,193,194,195,196,197,198,199,200,202,203,204,205,206,209,210,211,213,214,215,216,217,218,219}

- **L190** — `if: startsWith(github.ref, 'refs/tags/v')`: el job solo se ejecuta si el evento fue una etiqueta `v*`. En un push normal a `main` o en un pull request, **se omite**.
- **L191** — `needs: [compose-smoke]`: nunca se publica algo que no haya superado la prueba de humo (que a su vez espera a los cuatro jobs de pruebas).
- **L193-L195** — `permissions` a nivel de job: **sustituye** al permiso de solo lectura de L27 y añade `packages: write`, el único permiso extra del workflow, para poder subir imágenes al registro de GitHub.
- **L196-L198** — `strategy.matrix`: un mismo job se ejecuta **tres veces en paralelo**, una por cada valor de `service`. En cada ejecución, `${{ matrix.service }}` vale `backend`, `risk-service` o `frontend`. Es como un `for` o un `.map()`.
- **L202-L206** — `docker/login-action` inicia sesión en `ghcr.io` (GitHub Container Registry) con el usuario que lanzó la ejecución y `secrets.GITHUB_TOKEN`: un token que **GitHub genera solo** para cada ejecución. No hay que crear ni guardar ninguna contraseña.
- **L209-L211** — Calcula el nombre de la imagen: `${GITHUB_REPOSITORY,,}` es el repositorio (`usuario/repo`) **en minúsculas** (el registro no acepta mayúsculas), y se le añade el nombre del servicio. `>> "$GITHUB_OUTPUT"` guarda el resultado para usarlo en pasos siguientes como `steps.image.outputs.name`.
- **L213-L216** — `docker/build-push-action` construye la imagen con la carpeta del servicio como contexto (donde está su `Dockerfile`) y, con `push: true`, la sube.
- **L217-L219** — `tags`: cada imagen recibe dos etiquetas: la de la versión (`v1.0.0`) y `latest`.

Para disparar todo esto, una vez exista el repositorio en GitHub:

```bash
git tag v1.0.0
git push origin v1.0.0
```

## Lo que este workflow no hace

- **No se ha ejecutado todavía** (ver el aviso del principio): puede necesitar ajustes en la primera ejecución real.
- **No despliega en ningún servidor.** Publica imágenes; llevarlas a producción (un servidor, Kubernetes...) sería otro paso.
- **No ejecuta los tests antes de construir las imágenes de publicación** en el mismo job: se apoya en `needs`, es decir, en que los jobs previos ya pasaron **para ese mismo commit**.
- **Las versiones de las actions no están fijadas por hash.** Usar `@v4` acepta cualquier 4.x futura; en entornos exigentes se fija al hash del commit.
- **No hay análisis de seguridad** de dependencias ni escaneo de las imágenes.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué los cuatro primeros jobs no llevan `needs` y `compose-smoke` sí?
Porque son independientes entre sí y es más rápido que corran a la vez. `compose-smoke` solo tiene sentido si las piezas ya pasan sus pruebas, así que espera a todas.
:::

::: details 2. ¿Qué diferencia hay entre `npm install` y `npm ci`, y por qué la CI usa el segundo?
`npm ci` instala exactamente lo que dice el `package-lock.json` y falla si no coincide con `package.json`. En CI interesa que la instalación sea **reproducible**, no que se modifique el lock.
:::

::: details 3. ¿Para qué sirve `if: always()` en el paso que sube el informe de JaCoCo?
Para que se suba aunque el job falle. Un informe de cobertura es más útil precisamente cuando algo ha ido mal.
:::

::: details 4. ¿Cómo se evita publicar imágenes en cada push a `main`?
Con `if: startsWith(github.ref, 'refs/tags/v')` en el job `publish-images`: solo se ejecuta cuando el evento es una etiqueta `v*`.
:::

::: details 5. ¿Por qué el job de publicación declara `packages: write` y el resto del workflow no?
Por el mínimo privilegio: solo el job que necesita escribir en el registro recibe ese permiso. Los demás solo pueden leer el repositorio.
:::
