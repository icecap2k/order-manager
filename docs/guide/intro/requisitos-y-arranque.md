# Requisitos y cómo ejecutarlo

> **Objetivo de esta página:** que puedas ejecutar el proyecto en tu máquina: los tests, la API y esta misma guía.

## Qué necesitas instalado

| Herramienta | Para qué | Obligatoria |
|---|---|---|
| **JDK 21** | Compilar y ejecutar Java | Sí |
| **Docker** (p. ej. Rancher Desktop) | Postgres local y tests con Testcontainers | No: sin Docker todo funciona con H2 en memoria |
| **Node.js 22.22.3+** | El frontend Angular 22 y esta guía (VitePress) | No (con `nvm`: `nvm install 22`) |
| **uv** | El servicio Python (instala Python 3.12 y las dependencias) | No |

No necesitas instalar Maven: el proyecto trae el **Maven Wrapper** (`mvnw`), un script que descarga la versión de Maven adecuada la primera vez. Es el equivalente a usar `npx` en vez de una herramienta global.

### Apuntar a Java 21

En macOS con Homebrew, el JDK 21 queda en una ruta que hay que indicar a mano en cada terminal nueva:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
```

::: tip Hazlo permanente
Añade esa línea a tu `~/.zshrc` y no tendrás que repetirla. Maven usa `JAVA_HOME` para saber con qué JDK compilar.
:::

## Los comandos de cada día

Todos desde la carpeta `backend/`:

| Comando | Qué hace |
|---|---|
| `./mvnw test` | Compila y ejecuta los tests |
| `./mvnw verify` | Lo anterior **más** la comprobación de cobertura de JaCoCo (falla si baja del 90 %) |
| `./mvnw clean verify` | Igual, pero borrando antes `target/` para partir de cero |
| `./mvnw spring-boot:run` | Arranca la API en <http://localhost:8080> |

Tras `verify`, el informe de cobertura queda en `backend/target/site/jacoco/index.html`.

## Probar la API

Con la aplicación arrancada (perfil `memory` por defecto, sin base de datos), en otra terminal:

```bash
ID=$(curl -s -X POST localhost:8080/orders -H 'Content-Type: application/json' -d '{"currency":"EUR"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
curl -s -X POST localhost:8080/orders/$ID/lines -H 'Content-Type: application/json' -d '{"productId":"A","quantity":2,"unitPrice":9.99,"currency":"EUR"}'
curl -s -X POST localhost:8080/orders/$ID/confirm
```

Hace tres cosas: crea un pedido en euros, le añade 2 unidades del producto `A` a 9,99 € y lo confirma. La primera línea guarda el `id` que devuelve el servidor para usarlo en las siguientes.

Otras direcciones útiles:

| URL | Qué es |
|---|---|
| <http://localhost:8080/swagger-ui> | Documentación interactiva de la API |
| <http://localhost:8080/v3/api-docs> | La misma documentación en JSON (OpenAPI) |
| <http://localhost:8080/actuator/health> | Estado de la aplicación |

## Con Postgres de verdad

Desde la **raíz del repositorio** (donde está `docker-compose.yml`) se levanta la base de datos, y desde `backend/` se arranca la aplicación con el perfil `postgres`:

```bash
docker compose up -d --wait postgres
```

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Los datos sobreviven a reiniciar la aplicación. (`docker compose up --build` sin nombrar servicios arranca **los cuatro**; ver el [capítulo 9](/guide/integracion/compose).) Para borrar la base de datos y empezar limpio:

```bash
docker compose down -v
```

## Los tests con Testcontainers

Los tests que usan Postgres levantan un contenedor propio. Si usas **Rancher Desktop**, hay que decirle a Testcontainers dónde está Docker, con **las dos** variables:

```bash
export DOCKER_HOST=unix://$HOME/.rd/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```

::: danger Un verde que no ha probado nada
Si Testcontainers no encuentra Docker, esos tests **se saltan** y el build termina en `BUILD SUCCESS`. Mira siempre la línea final: `Tests run: 99, Failures: 0, Errors: 0, Skipped: 0`. Si dice `Skipped: 12`, los tests de Postgres no se han ejecutado.
:::

## Esta guía

Desde la carpeta `docs/`:

```bash
npm install
npm run docs:dev
```

Se abre en <http://localhost:5173>. `npm run docs:check` comprueba que todo el código que muestra la guía sigue existiendo en el proyecto.

## Si algo falla

| Síntoma | Causa probable | Qué hacer |
|---|---|---|
| `release version 21 not supported` | Maven está usando otro JDK | Revisa `JAVA_HOME` |
| `Port 8080 was already in use` | Hay otra aplicación escuchando | Páralo o cambia el puerto con `--server.port=8081` |
| `Skipped: 12` en los tests | Testcontainers no encuentra Docker | Arranca Docker y exporta las dos variables de arriba |
| La API arranca pero `curl` da conexión rechazada | Aún estaba arrancando | Espera al mensaje `Started OrdersApplication` |

## Para comprobar lo que has entendido

::: details 1. ¿Qué diferencia hay entre `./mvnw test` y `./mvnw verify`?
`verify` ejecuta todo lo que hace `test` y además las fases posteriores, entre ellas la comprobación de cobertura de JaCoCo: si el código ejecutado por los tests baja del 90 % de líneas, el build falla.
:::

::: details 2. Ejecutas los tests y ves `BUILD SUCCESS` con `Skipped: 12`. ¿Está todo probado?
No. Los 12 tests de Postgres se han saltado porque Testcontainers no encontró Docker. El resto sí se ejecutó, pero Postgres no se ha probado.
:::
