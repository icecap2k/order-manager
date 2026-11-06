# `pom.xml` línea a línea

> **Objetivo de esta página:** leer sin miedo el `pom.xml`: qué declara cada bloque, por qué está ahí y qué habría que tocar para añadir una dependencia.

`pom.xml` (*Project Object Model*) es el fichero que describe el proyecto a Maven. Si vienes de TypeScript, junta lo que en tu mundo se reparte entre `package.json` (dependencias) y `angular.json` o la configuración del bundler (cómo se construye).

::: tip Si vienes de TypeScript
| `package.json` | `pom.xml` |
|---|---|
| `dependencies` / `devDependencies` | `<dependencies>` con `<scope>` |
| `scripts` | Plugins y fases del ciclo de vida |
| `extends` de un preset (p. ej. `tsconfig`) | `<parent>` |
:::

Está escrito en XML, que es verboso: casi todo son pares `<etiqueta>valor</etiqueta>`. Se lee mejor por bloques.

## 1. La cabecera y el padre

<<< @/../backend/pom.xml#L1-L10{5,8}

- **L1** — Declaración XML: versión y codificación de caracteres (UTF-8).
- **L2-L3** — La etiqueta raíz `<project>` y los *namespaces*: dicen a qué esquema XML se ajusta el fichero, lo que permite a tu editor autocompletar y validar.
- **L4** — `modelVersion`: la versión del formato del POM. Siempre es `4.0.0`.
- **L5-L10** — **`<parent>`**: este proyecto *hereda* de `spring-boot-starter-parent` en su versión **4.1.2** (L6-L8). Es la línea más importante del fichero, porque el padre aporta:
  - **Las versiones de cientos de librerías, ya compatibles entre sí.** Por eso la mayoría de dependencias de abajo no llevan `<version>`.
  - Una configuración sensata del compilador y de los plugins.
- **L9** — `<relativePath/>` vacío: no busques el padre en una carpeta superior, descárgalo del repositorio (lo dice el comentario). Es lo habitual con Spring Boot.

::: warning Subir la versión de Spring Boot
Cambiar el `4.1.2` de la línea 8 cambia, de golpe, las versiones de todas las librerías que gestiona el padre. Es la forma correcta de actualizar, pero hay que ejecutar los tests después.
:::

## 2. La identidad del proyecto

<<< @/../backend/pom.xml#L11-L16{11,12,13}

- **L11** — `groupId`: la organización, escrita como un paquete (`com.plainconcepts`).
- **L12** — `artifactId`: el nombre del proyecto (`orders`). Junto con el `groupId` y la versión forma sus **coordenadas**: la dirección única de cualquier artefacto en el mundo Maven.
- **L13** — `version`: `0.0.1-SNAPSHOT`. El sufijo `-SNAPSHOT` significa "versión en desarrollo, puede cambiar"; una versión de verdad sería `1.0.0`.
- **L14** — `name`: nombre legible.
- **L15-L16** — `description` y `url` vacíos (las etiquetas con `/` al final están cerradas y sin contenido).

## 3. Marcadores vacíos que dejó el generador

<<< @/../backend/pom.xml#L17-L28

- **L17-L28** — `licenses`, `developers` y `scm` (dónde está el código fuente) contienen etiquetas vacías. Las genera Spring Initializr como recordatorio. Son inofensivas: en un proyecto publicado se rellenarían, aquí no aportan nada.

## 4. Propiedades

<<< @/../backend/pom.xml#L29-L31{30}

- **L29-L31** — `<properties>` es un diccionario de variables. `java.version` vale `21` (L30): el padre lee esa propiedad y configura el compilador para generar código de **Java 21**.

## 5. Dependencias de la aplicación

Aquí está la lista de librerías. Primero, el concepto:

- Un **starter** es una dependencia "paquete": en vez de añadir quince librerías sueltas, añades un starter que trae las que hacen falta, con versiones compatibles.
- **`<scope>`** dice cuándo hace falta la dependencia: sin `scope` (por defecto, *compile*) para compilar y ejecutar; `runtime` solo al ejecutar; `test` solo en los tests. Es el equivalente de `dependencies` frente a `devDependencies` en `package.json`.

<<< @/../backend/pom.xml#L32-L63{35,39,43,47,51,52,56,57,62}

- **L32** — Abre la lista de dependencias.
- **L33-L36** — `spring-boot-starter-actuator` (L35): endpoints de salud y métricas, como `/actuator/health`.
- **L37-L40** — `spring-boot-starter-validation` (L39): *Bean Validation*, las anotaciones tipo `@NotBlank` o `@Positive` que usamos en los DTOs.
- **L41-L44** — `spring-boot-starter-webmvc` (L43): Spring MVC, para crear controllers REST. Trae el servidor Tomcat embebido y la conversión a JSON.
- **L45-L48** — `spring-boot-starter-data-jpa` (L47): JPA con Hibernate y Spring Data, para la persistencia.
- **L49-L53** — `postgresql` (L51), el *driver* JDBC para hablar con Postgres. Con `scope runtime` (L52): no hace falta para compilar, solo para ejecutar.
- **L54-L58** — `h2` (L56), una base de datos en memoria, también `runtime` (L57). Es la que se usa por defecto en desarrollo y en muchos tests.
- **L59-L63** — `springdoc-openapi-starter-webmvc-ui`: genera la documentación OpenAPI y la Swagger UI. **Es la única con `<version>` explícita (L62)**, porque Spring Boot no gestiona su versión. Todas las demás la heredan del padre.

## 6. Dependencias de test

La línea 64 está en blanco: separa lo que va en producción de lo que solo existe para probar.

<<< @/../backend/pom.xml#L65-L99{67,72,77,82,87,92,97}

- **L65-L69** — `spring-boot-testcontainers` (L67): integra Testcontainers con Spring (la anotación `@ServiceConnection`).
- **L70-L74** — `testcontainers-junit-jupiter` (L72): las anotaciones `@Testcontainers` y `@Container` para JUnit.
- **L75-L79** — `testcontainers-postgresql` (L77): la clase que levanta un Postgres en Docker.
- **L80-L84** — `spring-boot-starter-data-jpa-test` (L82): lo necesario para `@DataJpaTest`, el test de la capa de persistencia.
- **L85-L89, L90-L94, L95-L99** — Los equivalentes `-test` de actuator, validation y webmvc. Este último (L97) aporta `MockMvc` y `@WebMvcTest` para probar controllers. Estos starters traen también **JUnit, AssertJ y Mockito**, por eso no aparecen sueltos.
- Todas con `<scope>test</scope>`: no viajan con la aplicación.

::: info Por qué un `-test` por cada starter
Spring Boot 4 separó el soporte de test de cada módulo en su propio starter. Así solo traes herramientas de test de lo que realmente usas.
:::

## 7. La construcción

<<< @/../backend/pom.xml#L102-L107{104,105,106}

- **L102-L103** — `<build>` agrupa cómo se construye el proyecto; `<plugins>` lista los plugins.
- **L104-L107** — `spring-boot-maven-plugin` (L106). Es lo que permite hacer `./mvnw spring-boot:run` y empaquetar la aplicación en **un único `.jar` ejecutable** (como un *bundle* de Node con todo dentro). No lleva versión: también la gestiona el padre.

## 8. JaCoCo: medir la cobertura

<<< @/../backend/pom.xml#L108-L151{110,111,115,120,127,134,137,138,139}

Un plugin de Maven se engancha a **fases** del ciclo de vida. Conviene tenerlas presentes:

| Fase (en orden) | Qué ocurre |
|---|---|
| `validate` → `compile` | Se comprueba y compila el código |
| `test` | Se ejecutan los tests |
| `package` | Se empaqueta el `.jar` |
| `verify` | Comprobaciones finales (aquí, la cobertura) |

`./mvnw test` llega hasta `test`; `./mvnw verify` recorre todas hasta `verify`.

- **L108-L111** — El plugin JaCoCo (L110) con su versión explícita `0.8.16` (L111), porque no lo gestiona el padre.
- **L112** — `<executions>`: la lista de momentos en los que el plugin entra en acción.
- **L113-L117** — Primera ejecución, objetivo `prepare-agent` (L115): engancha un agente a la JVM **antes de los tests** para observar qué líneas se ejecutan. Sin fase explícita, usa la suya por defecto.
- **L118-L124** — Segunda ejecución, `report`, en la fase `test` (L120): al terminar los tests genera el informe HTML en `target/site/jacoco/`.
- **L125-L145** — Tercera ejecución, `check`, en la fase `verify` (L127): comprueba una regla y **falla el build si no se cumple**.
- **L132-L143** — La regla: sobre `BUNDLE` (todo el proyecto, L134), contando `LINE` (líneas, L137), la ratio de líneas cubiertas (`COVEREDRATIO`, L138) debe ser como mínimo `0.90` (L139), es decir, un **90 %**.
- **L147-L151** — Se cierran el plugin, `plugins`, `build` y el `project`.

::: warning Cobertura alta no significa tests buenos
Que una línea esté "cubierta" solo dice que un test la **ejecutó**, no que comprobara su resultado. La regla del 90 % es una red de seguridad contra olvidos, no una garantía de calidad.
:::

## Para comprobar lo que has entendido

::: details 1. Quieres usar una librería que Spring Boot gestiona (p. ej. Jackson). ¿Pones `<version>`?
No. El `<parent>` ya fija una versión compatible. Solo se indica la versión cuando la librería no está gestionada, como `springdoc`.
:::

::: details 2. ¿Qué cambia si pones `<scope>test</scope>` a la dependencia de H2?
H2 solo estaría disponible durante los tests. La aplicación en ejecución (`spring-boot:run`) ya no tendría base de datos en memoria y fallaría al arrancar con el perfil por defecto.
:::

::: details 3. ¿Por qué `./mvnw test` no te avisa si la cobertura baja del 90 %, pero `./mvnw verify` sí?
Porque la comprobación `check` está atada a la fase `verify`, y `test` termina antes de llegar a ella. El informe se genera en `test`, pero la regla solo se aplica en `verify`.
:::
