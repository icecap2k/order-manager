# Docker Compose: todo con un comando

> **Objetivo de esta página:** levantar los **cuatro servicios** (PostgreSQL, Java, Python y Angular) con `docker compose up --build`, entender cada `Dockerfile` y comprobar con peticiones reales que la cadena completa funciona.

Hasta ahora arrancábamos cuatro cosas a mano, en cuatro terminales (`spring-boot:run`, `uvicorn`, `ng serve`, y la base de datos con Compose). Ahora un solo comando lo construye y lo arranca todo:

```mermaid
flowchart LR
  browser["Navegador"]:::ext
  fe["frontend<br/>nginx :4200"]:::infra
  be["backend<br/>Spring :8080"]:::infra
  py["risk-service<br/>FastAPI :8001"]:::app
  db[("postgres<br/>:5432")]:::app
  browser --> fe
  fe -->|"/orders"| be
  be -->|"POST /risk/assess"| py
  be --> db
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef ext fill:#7c3aed,stroke:#5b21b6,color:#fff
```

Dentro de la red de Compose, cada servicio se encuentra por **su nombre**: el backend llama a `http://risk-service:8001`, no a `localhost`.

## Los servicios nuevos, línea a línea

La parte de PostgreSQL ya se explicó en la [página de Postgres](../persistencia/postgres-y-compose). Estos son los tres servicios añadidos:

<<< @/../docker-compose.yml#L22-L49{22,23,24,25,26,27,28,30,31,32,33,34,35,36,37,38,39,40,41,42,44,45,46,47,48,49}

- **L22-L23** — `risk-service` se **construye** (`build`) desde la carpeta `./risk-service`, usando su `Dockerfile`, en vez de descargar una imagen ya hecha.
- **L24-L28** — `healthcheck`: cada 5 s ejecuta, dentro del contenedor, una pequeña llamada Python a `/health`. Sin `curl` en la imagen, se usa el propio Python. Cuando responde, el servicio pasa a `healthy`.
- **L30-L31** — `backend`, construido desde `./backend`.
- **L32-L35** — `environment`: **sobrescribe la configuración** sin tocar el código. Spring convierte las variables de entorno en propiedades: `SPRING_PROFILES_ACTIVE` activa el perfil `postgres` (que activa `jpa`); `SPRING_DATASOURCE_URL` apunta a `postgres` (el nombre del servicio) en lugar de `localhost`; `RISK_SERVICE_BASE_URL` es la propiedad `risk.service.base-url` y apunta a `risk-service`. Por eso **no hubo que cambiar ni una línea de Java** para este despliegue.
- **L36-L37** — Publica el puerto 8080 en tu máquina.
- **L38-L42** — `depends_on` con `condition: service_healthy`: el backend **no arranca** hasta que Postgres y el servicio Python estén sanos. Sin esto, Spring intentaría conectarse a una base de datos que aún no existe y fallaría al arrancar.
- **L44-L46** — `frontend`, construido desde `./frontend`.
- **L47** — Publica el puerto 80 del contenedor (nginx) como el 4200 de tu máquina.
- **L48-L49** — Depende del backend (sin condición de salud: nginx arranca aunque el backend aún no responda y resuelve su nombre al recibir la petición).

## Las imágenes: un `Dockerfile` por servicio

### Backend: compilar en una etapa, ejecutar en otra

<<< @/../backend/Dockerfile#L2-L15{2,3,4,5,6,7,8,11,12,13,14,15}

- **L2** — Primera etapa (`build`): una imagen con el **JDK** completo, necesario para compilar.
- **L3-L5** — Directorio de trabajo y copia **solo** del wrapper de Maven y el `pom.xml`.
- **L6** — Descarga todas las dependencias. Al copiar antes solo el `pom.xml`, esta capa se **cachea**: mientras no cambies las dependencias, no se vuelven a bajar aunque cambies el código.
- **L7-L8** — Ahora sí copia el código y empaqueta el `.jar` (sin ejecutar los tests: esos se ejecutan con `./mvnw verify`, no al construir la imagen).
- **L11** — Segunda etapa: una imagen con solo el **JRE**, más pequeña.
- **L12-L13** — Copia **únicamente el `.jar`** de la etapa anterior; el JDK, Maven y el código fuente no viajan a la imagen final.
- **L14-L15** — Documenta el puerto y define el comando de arranque.

### Servicio Python

<<< @/../risk-service/Dockerfile#L1-L10{1,2,3,5,6,7,8,9,10}

- **L1** — Imagen base de Python 3.12 en su variante `slim`.
- **L2** — Copia el ejecutable de `uv` desde su imagen oficial (misma versión que usamos en local).
- **L5-L7** — Copia `pyproject.toml` y `uv.lock`, y `uv sync --frozen --no-dev` instala **exactamente** las versiones del `uv.lock`, sin las dependencias de desarrollo (pytest, httpx). `--frozen` hace que falle si el lock no coincide, en vez de resolver versiones nuevas.
- **L8** — Pone el entorno virtual en el `PATH` para poder ejecutar `uvicorn` directamente.
- **L9-L10** — Documenta el puerto y arranca el servidor escuchando en `0.0.0.0`: dentro del contenedor, escuchar solo en `127.0.0.1` lo haría inalcanzable desde otros contenedores.

### Frontend: compilar con Node, servir con nginx

<<< @/../frontend/Dockerfile#L1-L11{1,2,3,4,5,6,8,9,10,11}

- **L1-L6** — Etapa de compilación con Node 22: instala dependencias con `npm ci` (versiones exactas del lock), copia el código y ejecuta `ng build`.
- **L8** — Etapa final con **nginx**, un servidor web pequeño: el resultado de Angular son ficheros estáticos, no hace falta Node para servirlos.
- **L9-L10** — Copia la configuración de nginx y los ficheros compilados (`dist/frontend/browser`).
- **L11** — Documenta el puerto.

### nginx: el mismo truco que el proxy de desarrollo

<<< @/../frontend/nginx.conf#L2-L21{2,3,4,8,9,11,12,13,15,18,19}

- **L2-L5** — Define una variable `$wants_page` que vale `1` si la cabecera `Accept` de la petición contiene `text/html` (una navegación del navegador) y `0` si no (una llamada de la API).
- **L8-L9** — Escucha en el 80 y sirve los ficheros de Angular.
- **L11** — Para las rutas que empiezan por `/orders`...
- **L12-L13** — ...si es una navegación del navegador, **sirve `index.html`**: así `/orders/<id>` abre la aplicación Angular al recargar o pegar la URL.
- **L15** — Si no, reenvía la petición al backend (`backend` es el nombre del servicio en la red de Compose).
- **L18-L19** — Cualquier otra ruta devuelve el fichero si existe o, si no, `index.html` (necesario para las rutas internas de Angular).

Es **exactamente** el problema que ya vimos con el proxy de desarrollo: `/orders` es a la vez una ruta de la API y una ruta de la aplicación, y solo la cabecera `Accept` las distingue. La solución duradera sería prefijar la API (`/api/orders`).

## Probado de verdad

Con Rancher Desktop en marcha, desde la raíz:

```bash
docker compose up -d --build
```

Los cuatro contenedores arrancaron (el backend esperó a que Postgres y Python estuvieran sanos). Se creó un pedido **a través de nginx** (puerto 4200, no el 8080), se le añadió una línea de 150 unidades a 120,50 € y se pidió su riesgo:

```text
{"score":70,"level":"HIGH","reasons":["total >= 10000","una línea con cantidad >= 100"]}
```

La cadena completa funciona: nginx → Java → Python y Java → Postgres. Más comprobaciones reales:

- Una petición con `Accept: text/html` a `/orders/<id>` devolvió `200` con `text/html` (la aplicación Angular), no el JSON.
- Con `docker compose stop risk-service`, `GET /orders/<id>/risk` devolvió **503**, como en el desarrollo local.
- Tamaño de las imágenes: backend 405 MB, servicio Python 214 MB, frontend 50 MB.

Para apagarlo todo: `docker compose down` (añade `-v` si también quieres borrar los datos de Postgres).

## Lo que no hace esto

- **No es una configuración de producción.** Las credenciales (`orders`/`orders`) están en el fichero, el esquema se crea con `ddl-auto=update` en vez de migraciones y no hay HTTPS.
- **El backend y el frontend no tienen `healthcheck`**: la imagen del JRE no trae `curl`, y no se añadió uno.
- **La imagen del backend se construye saltando los tests.** La garantía de calidad está en `./mvnw verify` (108 tests, cobertura mínima del 90 %), no en `docker build`.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué el backend usa `postgres` y `risk-service` en vez de `localhost`?
Porque cada contenedor tiene su propio `localhost`. Dentro de la red de Compose, los servicios se resuelven por nombre.
:::

::: details 2. ¿Cómo cambia el backend su configuración sin modificar el código?
Con variables de entorno en `environment`: Spring las convierte en propiedades (`SPRING_DATASOURCE_URL` → `spring.datasource.url`).
:::

::: details 3. ¿Para qué sirven dos etapas (`FROM ... AS build` y `FROM ...`) en un Dockerfile?
La primera tiene las herramientas pesadas para compilar (JDK, Maven, Node) y la última solo lo necesario para ejecutar. Solo la última acaba en la imagen final, que es más pequeña.
:::
