# Estructura del proyecto

> **Objetivo de esta página:** saber qué es cada carpeta y cada fichero de "andamiaje" del proyecto, y entender el único fichero Java que no es lógica de negocio: el que arranca la aplicación.

## El mapa

```text
java-py-angular/
├─ backend/                     ← el proyecto Java (Maven)
│  ├─ pom.xml                   ← dependencias y construcción (el package.json de Java)
│  ├─ mvnw, mvnw.cmd            ← Maven Wrapper (macOS/Linux y Windows)
│  ├─ .mvn/wrapper/             ← qué versión de Maven descarga el wrapper
│  ├─ src/
│  │  ├─ main/
│  │  │  ├─ java/com/plainconcepts/orders/   ← el código de la aplicación
│  │  │  └─ resources/                        ← application*.properties
│  │  └─ test/java/com/plainconcepts/orders/ ← los tests (misma estructura)
│  └─ target/                   ← lo que Maven genera (no se versiona)
├─ docs/                        ← esta guía, BACKLOG.md y LEARNING-LOG.md
├─ docker-compose.yml           ← Postgres local
└─ .gitignore
```

## Convenciones que Maven da por hechas

Maven funciona por **convención sobre configuración**: si colocas las cosas donde él espera, no hay que explicarle nada.

| Carpeta | Qué va dentro |
|---|---|
| `src/main/java` | El código de la aplicación |
| `src/main/resources` | Ficheros que no son código pero viajan con él (configuración) |
| `src/test/java` | Los tests |
| `target/` | Todo lo generado: clases compiladas, informes, el `.jar`. Es como el `dist/` de TypeScript |

Los tests tienen **la misma estructura de paquetes** que el código que prueban: `OrderTest` está en `src/test/java/.../domain/order/`, igual que `Order` en `src/main/java/.../domain/order/`. Así, cuando un test necesita acceder a algo visible solo dentro de su paquete, puede hacerlo.

::: tip Cómo reconoce Maven un test
Ejecuta las clases cuyo nombre empieza o termina en `Test` o `Tests` (por eso se llaman `OrderTest` o `OrdersApplicationTests`). Si una clase de test no se llamara así, Maven la ignoraría en silencio.
:::

## Paquetes: las carpetas son parte del lenguaje

En TypeScript, un `import` apunta a una **ruta de fichero**. En Java, apunta a un **paquete**, y el paquete debe coincidir con la carpeta:

```text
src/main/java/com/plainconcepts/orders/domain/order/Order.java
              └────────────┬────────────┘ └────┬────┘
        paquete: com.plainconcepts.orders.domain.order
```

La primera línea de cada fichero declara su paquete (`package com.plainconcepts.orders.domain.order;`), y si no coincide con la carpeta, no compila.

El nombre `com.plainconcepts.orders` sigue la convención de Java: **el dominio de la organización, al revés** (`plainconcepts.com` → `com.plainconcepts`) y después el nombre del proyecto. Evita choques de nombres entre librerías de organizaciones distintas.

::: info Una nota de historia
El proyecto nació con el paquete `com.example`, el nombre de relleno que genera Spring Initializr. Lo cambiamos por uno real cuando ya había código. Lo cuenta con detalle el capítulo sobre el refactor de paquetes.
:::

## El fichero que arranca todo: `OrdersApplication`

Es el único fichero Java sin lógica de negocio. Su trabajo es poner en marcha la aplicación.

<<< @/../backend/src/main/java/com/plainconcepts/orders/OrdersApplication.java#L1-L13{6,7,9,10}

### Línea a línea

- **L1** — `package com.plainconcepts.orders;` declara a qué paquete pertenece el fichero. Es el paquete **raíz** del proyecto, y eso importa (mira L6).
- **L3-L4** — Dos `import`: traen al fichero las clases `SpringApplication` y `SpringBootApplication` de Spring Boot. Sin el `import`, Java no sabría de dónde salen.
- **L6** — `@SpringBootApplication` es una **anotación**, el equivalente de un decorador de TypeScript. Realmente es tres en una:
  - `@SpringBootConfiguration`: esta clase puede definir configuración.
  - `@EnableAutoConfiguration`: Spring Boot configura solo lo que detecta en el classpath (si encuentra `h2`, prepara una base de datos H2).
  - `@ComponentScan`: busca componentes en este paquete **y en todos los de debajo**. Por eso esta clase vive en la raíz: todo lo demás (`domain`, `application`, `infrastructure`) cuelga de ella y se descubre automáticamente.
- **L7** — `public class OrdersApplication`: la clase. Es `public` y se llama igual que el fichero, como exige Java.
- **L9** — `public static void main(String[] args)`: el **punto de entrada** de cualquier programa Java, el que la JVM busca para empezar. `static` significa que se puede llamar sin crear antes un objeto; `void`, que no devuelve nada; `String[] args`, los argumentos de la línea de comandos.
- **L10** — `SpringApplication.run(OrdersApplication.class, args);` arranca Spring: crea el contenedor de objetos, lee la configuración y levanta el servidor web embebido (Tomcat). `OrdersApplication.class` le dice cuál es la clase de configuración principal.
- **L11 y L13** — Cierran el método y la clase.

::: tip El fichero usa tabuladores
Si lo abres verás sangrado con tabuladores: lo generó Spring Initializr. El resto del código que escribimos nosotros usa 4 espacios. Es solo estética, pero explica la diferencia.
:::

## Los ficheros de andamiaje

### `.gitattributes`: finales de línea

<<< @/../backend/.gitattributes#L1-L2

- **L1** — `mvnw` (el script de macOS/Linux) debe tener siempre finales de línea `LF`, o el sistema no sabría ejecutarlo.
- **L2** — Los `.cmd` (scripts de Windows) deben llevar `CRLF`. Es lo que verás en el aviso de Git `LF will be replaced by CRLF` al tocar `mvnw.cmd`: es inocuo.

### `maven-wrapper.properties`: qué Maven usar

<<< @/../backend/.mvn/wrapper/maven-wrapper.properties#L1-L3

- **L1** — Versión del propio wrapper.
- **L2** — `only-script`: el wrapper es un script, sin un `.jar` extra.
- **L3** — De dónde descarga Maven (aquí, la 3.10.0). Así **todo el equipo usa la misma versión**, sin importar lo que tenga instalado cada uno.

`mvnw` y `mvnw.cmd` son scripts estándar de Maven (cientos de líneas) que no se tocan: leen ese `.properties` y descargan lo necesario.

### `.gitignore`: lo que Git no versiona

<<< @/../backend/.gitignore#L1-L5

- **L1** — `HELP.md`: un fichero que genera Spring Initializr con enlaces de ayuda; no aporta nada.
- **L2** — `target/`: todo lo generado. Se puede recrear con un build, así que no se guarda.
- **L3** — El `.jar` del wrapper. Con la configuración `only-script` de arriba ni siquiera se usa, pero Spring Initializr lo ignora por defecto.
- **L4-L5** — Excepciones (`!`) para no ignorar por error carpetas `target` dentro de `src`.

El resto del fichero (más de 25 líneas) son entradas por IDE: STS, IntelliJ, NetBeans y VS Code. Y en la raíz del repositorio hay otro `.gitignore` para la parte de la guía:

<<< @/../.gitignore#L1-L4

Aquí se ignoran `node_modules/` (las dependencias de la guía), la caché y la salida de VitePress, y `.DS_Store` (basura de macOS).

## Para comprobar lo que has entendido

::: details 1. Mueves `OrdersApplication.java` a una subcarpeta `config/`. ¿Qué pasa?
Dejaría de descubrir casi todo. `@ComponentScan` busca en el paquete de la clase **y en los de debajo**; `domain`, `application` e `infrastructure` quedarían como paquetes "hermanos", fuera del escaneo. Además habría que cambiar la línea `package` para que coincida con la nueva carpeta.
:::

::: details 2. ¿Por qué `target/` no se sube a Git?
Porque es generado: contiene clases compiladas e informes que se recrean en cada build. Versionarlo mete ruido en el historial y causa conflictos sin aportar nada.
:::

::: details 3. ¿Para qué sirve el Maven Wrapper si ya tienes Maven instalado?
Para que **todo el equipo** (y la integración continua) use exactamente la misma versión de Maven, sin depender de la que tenga cada máquina.
:::
