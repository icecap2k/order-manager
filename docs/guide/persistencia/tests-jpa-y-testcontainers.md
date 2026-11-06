# Tests de persistencia y Testcontainers

> **Objetivo de esta página:** entender cómo se prueba el adaptador JPA con una base de datos de verdad, primero contra H2 y luego contra un PostgreSQL real que levanta Testcontainers, y cómo la herencia permite escribir cada escenario **una sola vez**.

## El reto: probar contra una base de datos real

El adaptador JPA no se puede probar con mocks: lo que importa es que el SQL que genera Hibernate funcione de verdad. Necesitamos una base de datos. Hay tres niveles, y los tres existen en el proyecto:

| Nivel | Base de datos | Clase de test |
|---|---|---|
| Solo la persistencia | H2 en memoria | `JpaOrderRepositoryTest` |
| Toda la API con JPA | H2 en memoria | `JpaOrderApiIntegrationTest` |
| Persistencia y API | **PostgreSQL real** en un contenedor | `PostgresJpaOrderRepositoryTest`, `PostgresOrderApiIntegrationTest` |

La idea que lo hace manejable: los tests de Postgres **no escriben ningún escenario nuevo**. **Heredan** los de H2 y solo cambian *dónde* se ejecutan.

```mermaid
flowchart TB
  A["JpaOrderRepositoryTest<br/>@DataJpaTest · H2 · 6 tests"]:::h2 -->|hereda| B["PostgresJpaOrderRepositoryTest<br/>Postgres real · 6 heredados + 1"]:::pg
  C["OrderApiIntegrationTest<br/>perfil memory · 4 tests"]:::mem -->|hereda| D["JpaOrderApiIntegrationTest<br/>perfil jpa · H2 · 4 + 1"]:::h2
  C -->|hereda| E["PostgresOrderApiIntegrationTest<br/>perfil jpa · Postgres real · 4 + 1"]:::pg
  classDef mem fill:#047857,stroke:#065f46,color:#fff
  classDef h2 fill:#2563eb,stroke:#1e40af,color:#fff
  classDef pg fill:#7c3aed,stroke:#5b21b6,color:#fff
```

Es el contrato del puerto `OrderRepository` hecho test: cualquier adaptador debe pasar **los mismos** escenarios.

## `JpaOrderRepositoryTest`: la persistencia contra H2

### La estructura

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L21-L41{21,22,24,26,27,29,30,32,34,35,36,39,40}

- **L21** — **`@DataJpaTest`**: carga solo la parte de persistencia de la aplicación: las entidades, los repositorios de Spring Data y una base de datos H2 embebida (sustituye a la real). Cada test se ejecuta dentro de una **transacción que se deshace al terminar**, así que ningún test deja datos que afecten a otro.
- **L22** — La clase de test.
- **L24** — La moneda de los tests.
- **L26-L27** — Spring inyecta el `SpringDataOrderRepository`, el real, el que genera Spring Data.
- **L29-L30** — `TestEntityManager em`: un envoltorio del `EntityManager` de JPA con utilidades para tests (vaciar, limpiar, persistir).
- **L32** — El adaptador que se prueba. No lleva `@Autowired`: lo construimos a mano.
- **L34-L36** — `@BeforeEach`: antes de cada test crea `new JpaOrderRepository(springData)`. Se hace a mano porque el adaptador no es un componente escaneable (lo registra `OrdersConfig`, que este test no carga). Al no pasar por Spring, no va envuelto en proxy ni abre transacciones propias; basta con la del test.
- **L39-L40** — `line(...)`: la función auxiliar que construye una `OrderLine` en euros.

### Una ayuda para preparar datos

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L49-L56{49,50,51,52,54,55}

- **L49** — `savedOrderWithLines(int lineCount)`: crea y guarda un pedido con el número de líneas pedido.
- **L50** — Un pedido nuevo en euros.
- **L51-L53** — Un bucle que añade tantas líneas como se pida: producto `SKU-0`, `SKU-1`…, con cantidad `i + 1` y precio 10,50 €.
- **L54** — Lo guarda con el adaptador.
- **L55** — Devuelve el pedido **del dominio**, para que el test pueda compararlo luego con lo que lea de la base de datos.

### Ida y vuelta

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L58-L73{60,61,62,63,65,67,68,69,70,71,72}

- **L60** — Guarda un pedido con 3 líneas.
- **L61-L62** — Lo **confirma** y lo guarda otra vez: una actualización.
- **L63** — `flushAndClear()`: manda el SQL a la base de datos y vacía la caché de Hibernate, para que la siguiente lectura sea **de verdad** de la base de datos.
- **L65** — Lo lee de nuevo con `findById`.
- **L67** — `isNotSameAs(order)`: lo leído es un objeto **distinto** al original. Lo que se devuelve es un pedido reconstruido a partir de filas, no el mismo en memoria (justo la diferencia con el repositorio en memoria).
- **L68-L70** — Conserva el `id`, la moneda y el estado `CONFIRMED`.
- **L71** — `containsExactlyElementsOf(order.lines())`: las líneas son las mismas **y en el mismo orden**. Esto comprueba también la columna `position`.
- **L72** — Y el total coincide.

### Guardar de nuevo reemplaza

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L80-L94{82,83,85,86,87,88,89,91,92,93}

- **L82-L83** — Guarda un pedido con dos líneas (`SKU-0` y `SKU-1`) y limpia la caché.
- **L85** — Lo lee.
- **L86-L87** — Con el dominio: quita `SKU-0` y añade una línea `NEW`.
- **L88-L89** — Lo guarda y limpia la caché.
- **L91-L92** — Lo vuelve a leer: sus líneas son exactamente `SKU-1` y `NEW`, **en ese orden**.
- **L93** — Y `findAll()` sigue devolviendo **un solo pedido**: guardar de nuevo actualizó el existente y no creó otro.

### Los seis tests

| Test | Qué demuestra |
|---|---|
| `roundTripKeepsIdLinesStatusAndTotal` | Lo que se guarda es lo que se lee: id, moneda, estado, líneas en orden y total |
| `unknownIdIsEmpty` | Un id inexistente da un `Optional` vacío |
| `savingAgainReplacesLinesInsteadOfDuplicatingThem` | Guardar de nuevo actualiza y reemplaza las líneas |
| `findAllReturnsEveryOrder` | `findAll` devuelve todos los pedidos con sus líneas |
| `naiveQueryHitsTheDatabaseOnceForEachOrderToLoadItsLines` | El problema N+1 (consulta ingenua), ver [la página del N+1](./n-mas-1) |
| `findAllLoadsOrdersAndTheirLinesInASingleQuery` | `findAll` hace una sola consulta (`@EntityGraph`) |

## Contra PostgreSQL de verdad: `PostgresJpaOrderRepositoryTest`

H2 es cómodo, pero **no es PostgreSQL**: el SQL que genera Hibernate depende del motor (vimos que el estado es un `enum` nativo en H2 y un `varchar` con `CHECK` en Postgres). Para probar contra el motor real hay **Testcontainers**: una librería que **levanta un contenedor Docker desechable** durante el test y lo destruye al acabar.

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/PostgresJpaOrderRepositoryTest.java#L20-L37{20,21,22,23,25,26,27,29,30,32,33,34,35}

- **L20** — `@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create")`: la misma anotación, con una propiedad extra. Con una base de datos real, Spring no crea las tablas por defecto, así que se le pide que lo haga (`create`). Se usa `create` y no `create-drop` por un motivo que costó descubrir (más abajo).
- **L21** — `@AutoConfigureTestDatabase(replace = NONE)`: **no reemplaces** la base de datos por una H2 embebida. Usa la que te doy.
- **L22** — `@Testcontainers(disabledWithoutDocker = true)`: activa la extensión de Testcontainers para JUnit, y **si no hay Docker, salta estos tests** en vez de fallar.
- **L23** — `class PostgresJpaOrderRepositoryTest extends JpaOrderRepositoryTest`: **hereda los seis tests**. No escribe ni uno nuevo de persistencia.
- **L25-L27** — El contenedor, con tres piezas: `@Container` (Testcontainers lo arranca antes de los tests y lo para al final), `static` (uno para toda la clase, no uno por test) y **`@ServiceConnection`**, que le dice a Spring Boot "configura la conexión a la base de datos a partir de este contenedor": URL, usuario y contraseña, sin escribir ninguna.
- **L29-L30** — Inyecta el `DataSource`.
- **L32-L37** — Un test propio que pregunta a la conexión cómo se llama la base de datos y exige `"PostgreSQL"`. Sirve de **guardia**: si la configuración fallara en silencio y los tests heredados corrieran contra H2, pasarían en verde sin probar nada de Postgres.

### El contenedor, definido una sola vez

<<< @/../backend/src/test/java/com/plainconcepts/orders/support/PostgresContainers.java#L7-L15{7,9,11,14}

- **L7** — `public final class PostgresContainers`: una clase de utilidades.
- **L9** — Constructor privado: no se instancia.
- **L11** — `newPostgres()`: devuelve un contenedor nuevo; lo usan los dos tests de Postgres para no duplicar la definición.
- **L14** — `new PostgreSQLContainer("postgres:16-alpine")` es la imagen oficial de Postgres 16. `.waitingFor(Wait.forListeningPort())` es la pieza delicada: espera a que el puerto **responda desde tu máquina**, no solo a que Postgres anuncie en su log que está listo. En Docker con reenvío de puertos lento (Rancher Desktop tardaba unos 3 segundos) la primera conexión se rechazaba.

## La API completa con JPA: `JpaOrderApiIntegrationTest`

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/JpaOrderApiIntegrationTest.java#L13-L22{13,14,16,17,19,20,21}

- **L13** — **`@ActiveProfiles("jpa")`**: activa el perfil `jpa` para este test, así `OrdersConfig` crea el adaptador JPA en vez del de memoria.
- **L14** — `extends OrderApiIntegrationTest`: hereda los cuatro escenarios de la API que ya vimos (ciclo de vida, rechazo de líneas, etc.).
- **L16-L17** — Inyecta el `OrderRepository`, el puerto.
- **L19-L21** — Un test que comprueba **qué adaptador hay detrás**. Como el bean está envuelto en un proxy por el `@Transactional`, `AopUtils.getTargetClass(...)` saca la clase real, que debe ser `JpaOrderRepository`. Es la misma idea de guardia: asegurarse de que los tests heredados corren contra lo que creemos.

`PostgresOrderApiIntegrationTest` combina las dos ideas (perfil `jpa` y contenedor):

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/PostgresOrderApiIntegrationTest.java#L19-L35{19,20,21,22,24,25,26,28,29,31,32,33,34}

- **L19-L20** — Perfil `jpa` y `@SpringBootTest` con `ddl-auto=create` para que Hibernate cree las tablas en el contenedor.
- **L21** — Testcontainers, saltándose los tests si no hay Docker.
- **L22** — Hereda los cuatro escenarios de la API.
- **L24-L26** — El contenedor, con `@Container` y `@ServiceConnection`, igual que antes.
- **L28-L29** — El `OrderRepository` inyectado.
- **L31-L34** — La guardia: el adaptador es el JPA **y** el contenedor está en marcha.

## Cuántos tests hay realmente

| Clase | Tests |
|---|:---:|
| `JpaOrderRepositoryTest` | 6 |
| `PostgresJpaOrderRepositoryTest` | 7 (6 heredados + 1) |
| `OrderApiIntegrationTest` | 4 |
| `JpaOrderApiIntegrationTest` | 5 (4 heredados + 1) |
| `PostgresOrderApiIntegrationTest` | 5 (4 heredados + 1) |

Los dos tests de Postgres suman **12**. Con Docker, la suite completa da `Tests run: 99, Skipped: 0`. Sin él, esos 12 se saltan y el resultado es `Skipped: 12`.

## Tres lecciones que costó aprender

::: danger 1. Un verde con tests saltados no ha probado nada
Con `disabledWithoutDocker = true`, si Testcontainers no encuentra Docker, el build termina en `BUILD SUCCESS` con `Skipped: 12`. Mira siempre esa línea. Con **Rancher Desktop**, Testcontainers solo encuentra Docker si se le indican **las dos** variables (con una sola se siguieron saltando los 12):

```bash
export DOCKER_HOST=unix://$HOME/.rd/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
```
:::

::: warning 2. "Postgres está listo" no significa "puedo conectarme"
La espera por defecto de Testcontainers se basa en el log de Postgres. En un Docker que reenvía los puertos con retraso, los tests fallaban con `Connection refused`. La solución fue esperar a que el puerto responda desde fuera (`Wait.forListeningPort()`).
:::

::: warning 3. `create-drop` colgaba la JVM 30 segundos
Con `ddl-auto=create-drop`, Hibernate intenta **borrar las tablas** al cerrar el contexto de Spring, al final de todos los tests. Pero el contenedor ya se había parado, y Hikari esperaba su tiempo máximo de conexión (30 s, por defecto) antes de rendirse: los tests de Postgres pasaban de unos 15 s a unos 44 s. Con `create` (que crea las tablas al empezar y no las borra al acabar) desapareció. Funciona porque el contenedor es nuevo cada vez.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Para qué sirve que `PostgresJpaOrderRepositoryTest` herede de `JpaOrderRepositoryTest`?
Para ejecutar los **mismos seis escenarios** contra un PostgreSQL real sin reescribirlos. Cualquier adaptador del puerto debe cumplir el mismo contrato.
:::

::: details 2. ¿Qué hace `@ServiceConnection`?
Le dice a Spring Boot que configure automáticamente la conexión a la base de datos (URL, usuario, contraseña) a partir del contenedor de Testcontainers, sin escribir esos valores a mano.
:::

::: details 3. ¿Por qué `runsAgainstPostgresNotH2` es un test necesario?
Porque si la configuración fallara y la subclase se ejecutara contra H2, los seis tests heredados pasarían en verde sin probar nada de Postgres. Este test comprueba el nombre del motor y evita ese engaño.
:::

::: details 4. Ves `BUILD SUCCESS` con `Tests run: 99, Skipped: 12`. ¿Qué ha pasado?
Que no se encontró Docker, y los 12 tests de Postgres se saltaron. El build es verde pero PostgreSQL no se ha probado.
:::
