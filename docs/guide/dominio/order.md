# `Order` y `DomainException`: el agregado

> **Objetivo de esta página:** leer la clase más importante del proyecto, `Order`, y entender por qué es un *agregado* con una *raíz*, y cómo garantiza que ninguna regla de negocio se pueda saltar.

## La idea: una sola puerta de entrada

Un pedido está formado por varias piezas: sus líneas, su moneda, su estado. Si cualquiera pudiera modificar esas piezas por separado, nadie podría garantizar que se cumplen las reglas ("máximo 20 líneas", "sin duplicados"…).

La solución de DDD es el **agregado**: un grupo de objetos que se tratan como una unidad, con **una única raíz** (aquí, `Order`) por la que pasa *todo* cambio. Desde fuera no se tocan las líneas directamente: se le pide a `Order` que las modifique, y `Order` comprueba las reglas.

```mermaid
classDiagram
  class Order {
    UUID id
    Currency currency
    OrderStatus status
    addLine()
    removeLine()
    confirm()
    ship()
    cancel()
    total() Money
  }
  class OrderLine {
    String productId
    int quantity
    Money unitPrice
    subtotal() Money
  }
  class Money {
    BigDecimal amount
    Currency currency
  }
  class OrderStatus {
    <<enumeration>>
    CREATED
    CONFIRMED
    SHIPPED
    CANCELLED
  }
  Order "1" *-- "0..20" OrderLine : líneas
  Order --> OrderStatus
  OrderLine --> Money
```

`Order` es una **entidad**: se identifica por su `id`, no por sus datos. Dos pedidos con las mismas líneas siguen siendo pedidos distintos. Por eso no tiene `equals` propio, a diferencia de `Money` y `OrderLine`, que son value objects.

::: tip Si vienes de TypeScript
Es una clase con campos `private`, una lista que nunca se expone tal cual y métodos públicos que validan antes de cambiar nada. Si alguna vez has evitado devolver el array interno de una clase para que nadie lo modifique, es la misma idea llevada hasta el final.
:::

## Primero, `DomainException`

Antes de `Order` hace falta conocer la excepción que lanza cuando se viola una regla.

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/shared/DomainException.java#L4-L9{4,6,7}

- **L4** — `public class DomainException extends RuntimeException`: hereda de `RuntimeException`, lo que la hace **no comprobada** (*unchecked*). En Java, las excepciones comprobadas obligan al compilador a exigir un `try/catch` o declararlas; las `RuntimeException` no. Aquí se eligió esta última para no ensuciar cada firma: quien la quiera tratar (la capa web, más adelante) lo hará, y el resto la dejará subir.
- **L6** — El constructor recibe un mensaje de texto.
- **L7** — `super(message)` llama al constructor de la clase padre pasándole el mensaje, de modo que luego se pueda leer con `getMessage()`.

### Dos excepciones para dos situaciones

| Excepción | Cuándo | Ejemplo |
|---|---|---|
| `IllegalArgumentException` | El **dato** está mal formado | Un importe negativo, una cantidad de 0 |
| `DomainException` | El dato está bien, pero **el estado actual no lo permite** | Añadir una línea a un pedido ya confirmado |

Esta distinción es la que la capa web traducirá, más adelante, a códigos HTTP distintos (400 para lo primero, 409 para lo segundo).

## `Order`, por tramos

### Los campos

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L13-L20{13,15,17,18,19,20}

- **L13** — `public class Order`: una **clase** normal, no un `record`. Es la decisión que separa los dos tipos de objeto del dominio: los value objects (`Money`, `OrderLine`) son `record` porque no cambian; `Order` es una entidad con identidad y con estado que **evoluciona** (cambia de línea y de estado), y un `record` es inmutable por definición.
- **L15** — `public static final int MAX_LINES = 20;`: una **constante** de clase. `static` significa que pertenece a la clase, no a cada pedido (`Order.MAX_LINES`); `final`, que no se puede reasignar. En TypeScript sería `public static readonly MAX_LINES = 20`.
- **L17** — `private final UUID id;`: la identidad del pedido. Es `final`: una vez asignada en el constructor, **nunca cambia**.
- **L18** — `private final Currency currency;`: la moneda, también fija.
- **L19** — `private final List<OrderLine> lines = new ArrayList<>();`: la lista de líneas. Es `private` (nadie de fuera la ve) y `final` (la *referencia* no se reasigna, pero la lista sí puede cambiar por dentro: `final` no significa inmutable). `List` es la interfaz y `ArrayList` la implementación; `<>` deja que Java deduzca el tipo de los elementos. Se inicializa aquí mismo, por eso el constructor no la toca.
- **L20** — `private OrderStatus status = OrderStatus.CREATED;`: el estado. **No** es `final`, porque cambia a lo largo de la vida del pedido, y empieza siempre en `CREATED`.

### El constructor privado y la fábrica

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L22-L29{22,23,24,27,28}

- **L22** — `private Order(UUID id, Currency currency)`: un constructor **privado**. Nadie desde fuera puede escribir `new Order(...)`: la única forma de obtener un pedido es pasar por los métodos estáticos de la clase.
- **L23-L24** — Asigna los campos con `this.id = ...`. `this.` distingue el campo del parámetro del mismo nombre. `Objects.requireNonNull` devuelve el valor si no es nulo (y lanza una excepción si lo es), así que comprobar y asignar caben en una línea.
- **L27-L28** — `create(Currency currency)` es una **fábrica estática**: el único dato que recibe es la moneda. El `id` lo genera la propia clase con `UUID.randomUUID()`. Así **nadie puede crear un pedido con un identificador arbitrario**.

### Reconstruir un pedido existente

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L35-L40{36,37,38}

- **L35** — `restore(...)` es la segunda fábrica: reconstruye un pedido que ya existía (por ejemplo, leído de la base de datos), con su `id`, líneas y estado.
- **L36** — Crea el pedido con el constructor privado. Desde dentro de la clase, sí puede.
- **L37** — `lines.forEach(order::addLine)`: para cada línea, llama a `order.addLine(línea)`. `order::addLine` es una **referencia a método**, abreviatura de `l -> order.addLine(l)`. Pasar por `addLine` hace que los datos guardados cumplan las mismas reglas que los nuevos.
- **L38** — Asigna el estado **al final**. Si se hiciera antes, un pedido `SHIPPED` rechazaría las líneas (no es editable). `order.status` accede a un campo privado de otra instancia de la misma clase, algo permitido.

::: warning Un límite de `restore`
`restore` revalida las **líneas** (moneda, duplicados, máximo), pero no cada regla de **estado**. Por ejemplo, aceptaría un pedido `CONFIRMED` sin líneas, porque la regla "no se confirma vacío" vive en `confirm()`, que `restore` no llama. No hay ningún test que lo impida.
:::

### Los accesores y el total

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L42-L60{42,46,50,54,55,58,59}

- **L42, L46, L50** — `id()`, `currency()` y `status()` devuelven los campos. Sin prefijo `get`: se sigue el estilo de los `record`. Devolver el enum o el `UUID` es seguro, porque son inmutables.
- **L54-L56** — `lines()` **no devuelve la lista real**, sino `Collections.unmodifiableList(lines)`: una **vista de solo lectura**. No es una copia: refleja los cambios del pedido, pero cualquier intento de modificarla (`add`, `clear`…) lanza `UnsupportedOperationException`. Sin esto, `order.lines().add(...)` se saltaría todas las reglas.
- **L58-L60** — `total()` calcula el total. Lee así: `lines.stream()` convierte la lista en un flujo; `.map(OrderLine::subtotal)` transforma cada línea en su subtotal; `.reduce(Money.zero(currency), Money::add)` los suma empezando por cero. Es el `lines.map(l => l.subtotal()).reduce((a, b) => a.add(b), Money.zero(currency))` de TypeScript. Se calcula en cada llamada para que nunca quede desfasado, y un pedido vacío da cero.

### Añadir una línea

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L62-L74{63,64,67,70,73}

- **L62** — `addLine(OrderLine line)`: no devuelve nada; modifica el pedido o lanza una excepción.
- **L63** — Primero comprueba que el pedido es editable (el método está al final de la clase).
- **L64-L66** — La línea debe estar en la misma moneda que el pedido. `line.unitPrice().currency().equals(currency)` recorre línea → precio → moneda y las compara con `.equals()`. Si no coinciden, `DomainException`.
- **L67-L69** — Sin duplicados. `lines.stream().anyMatch(l -> l.productId().equals(line.productId()))` es el `lines.some(l => l.productId === line.productId)` de TypeScript: pregunta si alguna línea existente tiene el mismo producto. Compara solo el `productId`, no toda la línea, porque lo que no se puede repetir es el **producto**.
- **L70-L72** — Máximo 20 líneas. Se comprueba con `>=` **antes** de añadir: con 20 ya dentro, no cabe otra.
- **L73** — Solo si **todas** las comprobaciones pasaron, se añade. Es un patrón de *cláusulas de guarda*: se validan todas las condiciones primero y, si una falla, se lanza la excepción **sin haber modificado nada**. El pedido nunca queda a medias.

### Quitar una línea

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L76-L82{77,78,79}

- **L77** — También exige que el pedido sea editable.
- **L78** — `lines.removeIf(l -> ...)` elimina **todos** los elementos que cumplan la condición y devuelve `true` si borró alguno. Es como un `filter` que modifica la lista original.
- **L79-L81** — Si no borró nada, el producto no estaba, y se lanza `DomainException` en vez de ignorarlo en silencio. Recibe un `String productId` y no una `OrderLine` entera, para que quien llama no tenga que construir una línea solo para borrarla.

### Confirmar, enviar y cancelar

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L84-L97{85,88,92,96}

- **L85-L87** — `confirm()`: no se puede confirmar un pedido vacío. Esta regla vive aquí, y no en el enum de estados, porque depende de las **líneas**, que son datos de `Order`.
- **L88** — Si hay líneas, pide la transición a `CONFIRMED`.
- **L91-L93** — `ship()` pide la transición a `SHIPPED`.
- **L95-L97** — `cancel()` pide la transición a `CANCELLED`.

`ship` y `cancel` son de una línea: toda la lógica de "¿se puede?" está en el enum (`OrderStatus.canTransitionTo`).

### Los dos métodos de apoyo

<<< @/../backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java#L99-L110{100,101,103,107,108}

- **L99** — `transitionTo(OrderStatus target)`: método privado que centraliza todos los cambios de estado.
- **L100-L102** — Le pregunta al estado actual si la transición es legal (`status.canTransitionTo(target)`). Si no, `DomainException` con un mensaje del tipo "cannot go from CREATED to SHIPPED" (el enum se convierte en texto al concatenarlo).
- **L103** — `status = target;`: el único sitio, junto a `restore`, donde se asigna el estado. Una sola puerta.
- **L106** — `requireEditable()` pregunta si el estado actual permite editar.
- **L107-L109** — Si no, `DomainException`. Es lo que usan `addLine` y `removeLine`.

## Resumen: qué regla se garantiza dónde

| Regla de negocio | Dónde se aplica | Test que la protege |
|---|---|---|
| Una sola moneda | L64-L66 | `cannotAddLineInDifferentCurrency` |
| Sin productos duplicados | L67-L69 | `cannotAddTheSameProductTwice` |
| Máximo 20 líneas | L70-L72 | `cannotExceedMaxLines` |
| Solo editable en `CREATED` | L63, L77 (vía L106-L109) | `cannotModifyAfterConfirm` |
| No confirmar un pedido vacío | L85-L87 | `confirmRequiresAtLeastOneLine` |
| Solo transiciones válidas | L99-L102 | `cannotShipUnconfirmedOrder`, `canCancelCreatedAndConfirmedButNotShipped` |
| Las líneas no se tocan desde fuera | L55 | `linesViewIsImmutable` |

## ¿Por qué así?

- **Constructor privado + fábricas** (`create` y `restore`): controlas **cómo nace** un pedido. Nadie puede inventarse un `id`, y los datos recuperados de la base de datos pasan por las mismas reglas.
- **La lista es privada y `lines()` devuelve una vista de solo lectura**: la única forma de modificar las líneas es a través de `addLine` y `removeLine`, que validan.
- **Se valida todo antes de modificar**: el pedido nunca queda en un estado intermedio inválido.
- **`total()` se calcula, no se guarda**: no puede desincronizarse de las líneas.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué el constructor de `Order` es privado?
Para que nadie pueda crear un pedido saltándose las fábricas. Con `create`, el `id` lo genera la clase; con `restore`, los datos pasan por las reglas. Un constructor público permitiría crear pedidos con identificadores o estados arbitrarios.
:::

::: details 2. Si `lines()` devolviera directamente la lista interna, ¿qué problema habría?
Que cualquiera podría hacer `order.lines().add(...)` y saltarse todas las reglas (máximo, duplicados, moneda, estado). `Collections.unmodifiableList` lo impide.
:::

::: details 3. ¿Por qué `addLine` comprueba todo antes de ejecutar `lines.add(line)`?
Para no modificar nada si alguna regla falla. Así el pedido nunca queda a medias: o se añade la línea, o se lanza la excepción y el pedido sigue igual.
:::

::: details 4. ¿En qué se diferencian `IllegalArgumentException` y `DomainException`?
La primera indica un **dato mal formado** (cantidad 0, importe negativo). La segunda, una operación **no permitida en el estado actual** (añadir líneas a un pedido confirmado). La capa web las traducirá a códigos HTTP distintos.
:::

::: details 5. ¿Por qué `confirm()` comprueba que no esté vacío él mismo y no lo hace el enum?
Porque esa regla depende de las líneas, que son datos de `Order`. El enum solo sabe de estados, no de líneas.
:::
