# `OrderStatus`: un enum con lógica

> **Objetivo de esta página:** entender que un `enum` de Java no es una simple lista de nombres como en TypeScript, sino una clase con métodos, y ver cómo codifica la máquina de estados del pedido con un `switch` que el compilador vigila.

## Qué es un enum en Java

En TypeScript, un `enum` es un conjunto de nombres con valores. En Java es **una clase cuyas instancias están fijadas de antemano**: `CREATED`, `CONFIRMED`, `SHIPPED` y `CANCELLED` son los **únicos cuatro objetos** `OrderStatus` que existirán. Nadie puede crear otro con `new`.

Como es una clase, puede tener métodos. Eso nos permite poner la **lógica de los estados dentro del propio estado**, en vez de repartir comprobaciones por el código.

::: tip Si vienes de TypeScript
Imagina un `enum Status { CREATED, ... }` al que además le puedes colgar métodos, como `Status.CREATED.canTransitionTo(Status.CONFIRMED)`. En TS tendrías que escribir una función suelta aparte; en Java vive dentro del enum.
:::

## Las constantes

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/OrderStatus.java#L3-L7{3,4,5,6,7}

- **L3** — `public enum OrderStatus`: declara el enum. Es público para que lo use el resto del proyecto.
- **L4-L7** — Las cuatro constantes. Cada una es **la única instancia** de su valor. El punto y coma tras la última (L7) es obligatorio cuando el enum, además de constantes, tiene miembros (métodos), como aquí.

## Qué transiciones están permitidas

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/OrderStatus.java#L10-L16{10,11,12,13,14}

- **L10** — `canTransitionTo(OrderStatus target)` es un método **de instancia** del enum: se llama sobre una constante, como `CREATED.canTransitionTo(CONFIRMED)`. Dentro, **`this`** es esa constante (aquí, `CREATED`). Devuelve un `boolean`.
- **L11** — `return switch (this) {`: un **`switch` como expresión**, sintaxis moderna de Java. A diferencia del `switch` clásico, **devuelve un valor**, por eso lleva `return` delante. Y no tiene `default`: eso es deliberado.
- **L12** — `case CREATED -> target == CONFIRMED || target == CANCELLED;`: desde `CREATED` solo se puede ir a `CONFIRMED` o `CANCELLED`. La flecha `->` evita el `break` del `switch` clásico: cada caso es independiente y no "cae" al siguiente. Se compara con `==`, que en los enums es lo correcto porque solo existe una instancia de cada constante.
- **L13** — `case CONFIRMED -> target == SHIPPED || target == CANCELLED;`: desde `CONFIRMED` se puede enviar o cancelar.
- **L14** — `case SHIPPED, CANCELLED -> false;`: dos constantes comparten resultado. Son los **estados finales**: de ahí no se sale a ningún sitio.

Como tabla, para tenerlo claro:

| Desde ↓ / Hacia → | `CREATED` | `CONFIRMED` | `SHIPPED` | `CANCELLED` |
|---|:---:|:---:|:---:|:---:|
| **`CREATED`** | ✗ | ✓ | ✗ | ✓ |
| **`CONFIRMED`** | ✗ | ✗ | ✓ | ✓ |
| **`SHIPPED`** | ✗ | ✗ | ✗ | ✗ |
| **`CANCELLED`** | ✗ | ✗ | ✗ | ✗ |

## Qué estados permiten editar

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/OrderStatus.java#L18-L20{18,19}

- **L18** — `isEditable()`: ¿se pueden añadir o quitar líneas en este estado?
- **L19** — `return this == CREATED;`: solo en `CREATED`. Una vez confirmado, el pedido ya no se toca.

## ¿Por qué así?

### La lógica vive en el enum, no en `Order`

`Order` no sabe qué transiciones son legales: **se lo pregunta al estado** (`status.canTransitionTo(target)`). Si mañana cambia una regla, se toca un solo sitio. Sin esto, tendrías `if (status == CREATED && ...)` repartidos por todo `Order`.

### El `switch` sin `default` es una red de seguridad

::: tip La exhaustividad
Al no haber `default`, el compilador **obliga a cubrir todas las constantes**. Si añades un quinto estado (por ejemplo, `RETURNED`) y no actualizas este `switch`, **el código no compila**. Te avisa de exactamente dónde hay que decidir qué hacer con el nuevo estado. En TypeScript puedes lograr algo parecido con un `default` que asigna a `never`, pero hay que acordarse de escribirlo; aquí es automático.
:::

::: warning Si pones un `default`, pierdes la red
Añadir un `default -> false` "por si acaso" desactiva esa comprobación: un estado nuevo caería en el `default` sin que nadie te avise. En un `switch` sobre un enum, mejor no ponerlo.
:::

## Sus tests

`OrderStatusTest` tiene solo dos métodos, pero son parametrizados y cubren 14 casos:

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderStatusTest.java#L11-L26{11,12,24,25}

- **L11** — `@ParameterizedTest`: el mismo test se ejecuta una vez por cada fila.
- **L12-L23** — `@CsvSource({...})`: cada cadena es un caso con tres valores `desde,hacia,permitido`. Cuatro filas son las transiciones legales (`CREATED→CONFIRMED`, `CREATED→CANCELLED`, `CONFIRMED→SHIPPED`, `CONFIRMED→CANCELLED`) y esperan `true`; las otras seis, intercaladas, son ejemplos de transiciones ilegales (como `CREATED→SHIPPED`) y esperan `false`.
- **L24** — La firma recibe `OrderStatus from, OrderStatus to, boolean allowed`. JUnit **convierte automáticamente** el texto `"CREATED"` en la constante `OrderStatus.CREATED` y `"true"` en un `boolean`.
- **L25** — Comprueba que lo que devuelve `from.canTransitionTo(to)` coincide con lo esperado.

El segundo test (L28-L32) hace lo mismo para `isEditable()`: cuatro filas, y solo `CREATED` espera `true`.

::: info Un hueco honesto
Las diez filas no cubren las 16 combinaciones posibles: por ejemplo, no hay ninguna que pruebe `SHIPPED → SHIPPED`. Aun así, la cobertura de líneas y ramas del enum es total, porque cada `case` se ejecuta. Es un ejemplo de que cobertura completa no es lo mismo que "probado todo".
:::

## Para comprobar lo que has entendido

::: details 1. ¿Qué significa que `OrderStatus` sea "una clase con instancias fijas"?
Que solo existen cuatro objetos, uno por constante, y no se pueden crear más con `new`. Por eso se comparan con `==`.
:::

::: details 2. Añades `RETURNED` al enum y no tocas el `switch`. ¿Qué pasa?
No compila: al no haber `default`, el compilador exige que el `switch` cubra todas las constantes del enum.
:::

::: details 3. ¿Se puede pasar de `CREATED` directamente a `SHIPPED`?
No. `canTransitionTo` devuelve `false`: desde `CREATED` solo se llega a `CONFIRMED` o `CANCELLED`. Hay que confirmar antes de enviar.
:::

::: details 4. ¿Por qué `Order` pregunta al estado en vez de comprobar las transiciones él mismo?
Para tener las reglas de transición en un solo lugar. Si cambian, se modifica el enum y `Order` no se entera.
:::
