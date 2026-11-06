# TDD en la práctica

> **Objetivo de esta página:** entender el ciclo de TDD y la anatomía de un test (JUnit + AssertJ), usando un ejemplo real del proyecto. Con esto podrás leer cualquier test de la guía.

La mayoría de las clases del dominio nacieron así: **primero se escribe el test, que falla, y después el código**. Suena al revés, pero tiene una ventaja enorme: el test te obliga a pensar *cómo quieres usar* la clase antes de escribirla.

## El ciclo: rojo, verde, refactor

```mermaid
flowchart LR
  R["Rojo<br/>escribe un test que falla"]:::rojo --> V["Verde<br/>el código mínimo para que pase"]:::verde
  V --> A["Refactor<br/>limpia sin romper nada"]:::azul
  A --> R
  classDef rojo fill:#b91c1c,stroke:#7f1d1d,color:#fff
  classDef verde fill:#047857,stroke:#065f46,color:#fff
  classDef azul fill:#2563eb,stroke:#1e40af,color:#fff
```

1. **Rojo:** escribes un test de algo que aún no existe. Falla (o ni compila). Eso es bueno: prueba que el test *puede* fallar.
2. **Verde:** escribes el código **más simple** que hace pasar el test. Nada más.
3. **Refactor:** con la red de seguridad del test en verde, mejoras el código (nombres, duplicación) y compruebas que sigue en verde.

::: tip Si vienes de TypeScript
Es exactamente lo que haces con Jest, pero escribiendo primero el `it(...)`. La diferencia con "escribir tests después" es sutil y importante: un test escrito después tiende a confirmar lo que el código ya hace; uno escrito antes define lo que debería hacer.
:::

## Jest y JUnit, lado a lado

| Jest (TypeScript) | JUnit + AssertJ (Java) |
|---|---|
| `describe('Order', …)` | La clase `OrderTest` |
| `it('suma los subtotales', () => {…})` | `@Test void totalSumsAllLineSubtotals() {…}` |
| `beforeEach(() => {…})` | `@BeforeEach void setUp() {…}` |
| `expect(a).toEqual(b)` | `assertThat(a).isEqualTo(b)` |
| `expect(() => f()).toThrow(Error)` | `assertThatThrownBy(() -> f()).isInstanceOf(Error.class)` |
| `it.each([...])` | `@ParameterizedTest` con `@CsvSource` |
| `jest.fn()` (mocks) | Mockito (lo verás en el capítulo de casos de uso) |

JUnit es el motor que ejecuta los tests y AssertJ aporta las aserciones con forma de frase (`assertThat(x).isEqualTo(y)`), que se leen casi como español.

## Un ciclo real: `Order.restore`

En la persistencia necesitamos reconstruir un pedido que **ya existía** (con su `id`, sus líneas y su estado) a partir de la base de datos. `Order.create` no vale: siempre genera un `id` nuevo. Hacía falta un método nuevo, y se hizo con TDD.

### Rojo: el test primero

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L143-L153{145,147,149,152}

Al escribirlo, `Order.restore` **no existía todavía**. El compilador respondió que el método no estaba definido: ese era el rojo.

- **L143** — `@Test`: la anotación que marca el método como test. Es lo que Maven y JUnit buscan para ejecutarlo.
- **L144** — El nombre es una **frase** que dice qué comportamiento se comprueba: "restore reconstruye un pedido con su id, líneas y estado guardados". Los nombres de test largos y descriptivos son una convención deliberada.
- **L145** — `var id = java.util.UUID.randomUUID();` crea un identificador cualquiera. `var` deja que Java **infiera el tipo** (como `const` en TypeScript, pero con tipado estático: sigue siendo un `UUID`). Se escribe el nombre completo `java.util.UUID` en vez de importarlo; funciona igual.
- **L147** — La llamada que aún no existía: `Order.restore(id, EUR, lista, SHIPPED)`. La lista se crea con `java.util.List.of(...)`, una lista inmutable de un solo elemento: una línea de 2 unidades a 10,00 €.
- **L149-L152** — Cuatro comprobaciones: que el pedido conserva su `id` (L149), su moneda (L150), su estado `SHIPPED` (L151) y que el total es 20,00 € (L152), lo que demuestra que las líneas se cargaron.

### Verde: el código mínimo

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L35-L40{36,37,38}

- **L35** — La firma que el test exigía: recibe `id`, `currency`, `lines` y `status`, y devuelve un `Order`.
- **L36** — Crea el pedido con el constructor privado (desde dentro de la clase sí se puede).
- **L37** — Añade cada línea con `addLine`, así los datos guardados pasan por las **mismas reglas** que los nuevos.
- **L38** — Fija el estado **al final**: si se pusiera antes, `addLine` rechazaría añadir líneas a un pedido ya `SHIPPED`.
- **L39** — Devuelve el pedido.

Los detalles de este método se explican en la [página de `Order`](./order). Ahora, el test pasa a verde, y después viene el refactor: en este caso no hizo falta, porque el código ya era mínimo.

::: warning Un test que pasa a la primera es sospechoso
Si nunca has visto un test fallar, no sabes si realmente comprueba algo. Por eso, en la [página de tests del dominio](./tests-del-dominio) rompemos el código a propósito para ver qué test salta.
:::

## La anatomía de un test: preparar, ejecutar, comprobar

Casi todos los tests tienen tres partes. Mira un ejemplo más sencillo:

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L36-L42{38,39,41}

- **L36** — `@Test`: es un test.
- **L37** — Nombre-frase: "el total suma los subtotales de todas las líneas".
- **L38-L39** — **Preparar**: se añaden dos líneas (2 × 10,00 y 1 × 0,99). `line(...)` es una función auxiliar del propio test que construye una `OrderLine`; la verás en la página de tests del dominio.
- **L41** — **Comprobar**: el total debe ser 20,99 € (2 × 10,00 + 0,99). Es una sola aserción, con una sola razón para fallar.

Este test no tiene una fase "ejecutar" separada porque `total()` se llama dentro de la propia comprobación; en otros tests sí verás las tres partes separadas por una línea en blanco.

## Cómo ejecutar tests concretos

Desde `backend/`:

```bash
./mvnw test -Dtest=OrderTest
```

```bash
./mvnw test -Dtest=OrderTest#totalSumsAllLineSubtotals
```

El primero ejecuta una clase entera; el segundo, un solo método (con `#`). Es lo que usarás mientras haces TDD: el ciclo es mucho más rápido que lanzar los 99 tests.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué se escribe el test antes que el código?
Para que el test defina el comportamiento deseado en vez de limitarse a confirmar lo que el código ya hace, y para comprobar que el test es capaz de fallar. Además te obliga a pensar cómo quieres *usar* la clase antes de escribirla.
:::

::: details 2. ¿Qué significa que un test esté "en rojo"?
Que falla, o ni siquiera compila porque lo que prueba aún no existe. Es el punto de partida del ciclo, no un problema.
:::

::: details 3. ¿Qué hace `var id = java.util.UUID.randomUUID();`? ¿Pierde el tipo?
Crea un identificador aleatorio y `var` hace que el compilador **infiera** el tipo (`UUID`). No lo pierde: Java sigue siendo estáticamente tipado, solo te ahorras escribirlo.
:::
