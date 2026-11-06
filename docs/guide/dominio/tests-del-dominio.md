# Los tests del dominio

> **Objetivo de esta página:** leer `OrderTest` con detalle, ver qué protege cada test y comprobar, rompiendo el código a propósito, que de verdad lo protege.

El dominio tiene **47 tests**: 14 de `Money`, 3 de `OrderLine`, 14 de `OrderStatus` y 16 de `Order`. Los de `Money`, `OrderLine` y `OrderStatus` ya los viste en sus páginas. Aquí nos centramos en el más grande, `OrderTest`.

## La estructura de `OrderTest`

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L12-L25{14,16,18,19,20,23,24}

- **L12** — La clase de test. No lleva `public`: JUnit no lo necesita.
- **L14** — `private static final Currency EUR`: una constante compartida por todos los tests, para no repetir `Currency.getInstance("EUR")`.
- **L16** — `private Order order;`: un campo que cada test usará como su pedido de partida.
- **L18-L19** — `@BeforeEach` marca `setUp()` para que se ejecute **antes de cada test**. Es el `beforeEach` de Jest.
- **L20** — Crea un pedido nuevo y vacío en EUR. Así cada test empieza con un pedido limpio y **ningún test depende de otro**. (JUnit, además, crea una instancia nueva de la clase de test por cada método, por lo que el campo `order` nunca arrastra datos entre tests.)
- **L23-L24** — `line(sku, qty, price)` es una **función auxiliar** estática del propio test: construye una `OrderLine` en euros. Convierte `new OrderLine("A", 1, Money.of("1", "EUR"))` en `line("A", 1, "1")`, y los tests se leen mucho mejor.

## Los 16 tests, de un vistazo

| Test | Qué demuestra |
|---|---|
| `newOrderIsCreatedAndEmpty` | Un pedido nuevo tiene `id`, moneda, estado `CREATED`, sin líneas y total cero |
| `totalSumsAllLineSubtotals` | El total es la suma de los subtotales |
| `cannotAddTheSameProductTwice` | No se repite un producto |
| `cannotAddLineInDifferentCurrency` | Una línea en otra moneda se rechaza |
| `cannotExceedMaxLines` | El pedido no admite más de 20 líneas |
| `removesLineByProductId` | Se puede quitar una línea por su producto |
| `removingUnknownLineFails` | Quitar un producto que no está, falla |
| `linesViewIsImmutable` | La lista que devuelve `lines()` no se puede modificar |
| `confirmRequiresAtLeastOneLine` | No se confirma un pedido vacío |
| `confirmShipFlow` | El camino feliz: confirmar y luego enviar |
| `cannotShipUnconfirmedOrder` | No se envía sin confirmar |
| `cannotModifyAfterConfirm` | Confirmado, no se añade ni se quita nada |
| `canCancelCreatedAndConfirmedButNotShipped` | Se cancela desde `CREATED` y `CONFIRMED`, no desde `SHIPPED` |
| `restoreRebuildsAnOrderWithItsStoredIdLinesAndStatus` | `restore` conserva `id`, moneda, estado y líneas |
| `restoredOrderStillEnforcesTheRules` | Un pedido restaurado sigue obedeciendo las reglas |
| `restoreRejectsInconsistentData` | `restore` rechaza líneas duplicadas o en otra moneda |

## Cuatro tests con lupa

### Un caso de error con mensaje

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L44-L51{46,48,49,50}

- **L44-L45** — `@Test` y el nombre: "no se puede añadir el mismo producto dos veces".
- **L46** — **Preparar**: se añade la línea `"A"`.
- **L48** — **Ejecutar y comprobar a la vez**: `assertThatThrownBy(() -> order.addLine(...))` ejecuta el código dentro de la lambda y captura la excepción que lance. Se intenta añadir otra línea con el mismo producto `"A"` (aunque con cantidad distinta).
- **L49** — `.isInstanceOf(DomainException.class)`: la excepción debe ser de este tipo concreto.
- **L50** — `.hasMessageContaining("A")`: y el mensaje debe mencionar el producto. Comprobar el mensaje evita aceptar una `DomainException` por una causa equivocada.

### Un caso de borde con un bucle

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L60-L68{62,63,66}

- **L61** — El nombre: "no se pueden superar las líneas máximas".
- **L62** — Un `for` clásico que se repite `Order.MAX_LINES` veces (20). `i` va de 0 a 19.
- **L63** — En cada vuelta añade una línea con un producto distinto (`"SKU-" + i` concatena el número). Así se llega **exactamente** al límite sin duplicar productos.
- **L66-L67** — Ahora, la línea 21 (`"EXTRA"`) debe ser rechazada con `DomainException`. Probar justo en el borde (20 sí, 21 no) es la mejor forma de cazar un error de "uno más o uno menos".

### Una referencia a método como argumento

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L93-L96{95}

- **L94** — El nombre: "confirmar exige al menos una línea".
- **L95** — `assertThatThrownBy(order::confirm)`: aquí no hace falta una lambda. `order::confirm` es una **referencia a método**, la forma abreviada de `() -> order.confirm()`. El pedido está vacío (viene de `setUp`), así que `confirm()` debe lanzar `DomainException`.

### Un test que vigila una protección

<<< @/../backend/src/test/java/com/plainconcepts/orders/domain/order/OrderTest.java#L85-L91{87,89,90}

- **L86** — El nombre: "la vista de las líneas es inmutable".
- **L87** — Se añade una línea, para que la lista no esté vacía.
- **L89-L90** — Se intenta vaciar la lista que devuelve `lines()` con `clear()`. Debe lanzar `UnsupportedOperationException`: lo que lanza una vista de solo lectura. Este test es el que impide que alguien "simplifique" `lines()` devolviendo la lista real.

## Rompe el código para ver qué salta

Un test que nunca has visto fallar es un test del que no sabes si sirve. La prueba definitiva es **romper el código a propósito** y comprobar que un test salta. Lo hicimos con cuatro cambios sobre `Order.java`, y este es el resultado real:

| Cambio en `Order.java` | Test que falla |
|---|---|
| L70: cambiar `>=` por `>` en el máximo de líneas | `cannotExceedMaxLines` |
| L63: quitar `requireEditable()` de `addLine` | `cannotModifyAfterConfirm` y también `restoredOrderStillEnforcesTheRules` |
| L85-L87: quitar la comprobación de pedido vacío | `confirmRequiresAtLeastOneLine` |
| L55: devolver `lines` en vez de la vista de solo lectura | `linesViewIsImmutable` |

Dos lecciones de la tabla:

1. **Cada regla tiene un test que se queja** cuando la rompes: justo lo que se espera de unos buenos tests.
2. **Quitar `requireEditable()` rompe dos tests, no uno.** El segundo, `restoredOrderStillEnforcesTheRules`, lo pensamos para `restore`, pero también depende de que un pedido confirmado no admita líneas. Es normal que una regla importante esté vigilada desde varios sitios.

::: tip Pruébalo tú
Edita `Order.java` con uno de esos cambios, ejecuta `./mvnw test -Dtest=OrderTest` desde `backend/` y mira cuál falla. Después restaura el fichero con `git checkout -- backend/src/main/java/com/plainconcepts/orders/domain/order/Order.java`. Es la mejor forma de entender qué protege cada test.
:::

## Cobertura: qué dice y qué no

JaCoCo mide el dominio al **100 %**: todas las líneas (64 de 64 en `domain.order` y 19 de 19 en `domain.shared`) y todas las ramas (31 de 31 y 6 de 6) se ejecutan en algún test. Es una buena señal, pero no significa "probado todo":

::: warning Cobertura no es comprobación
Cubierto quiere decir que un test **ejecutó** la línea, no que comprobara su resultado. Por ejemplo, ningún test pasa `null` como `id` o como moneda: la llamada a `Objects.requireNonNull` del constructor se ejecuta siempre, pero nunca falla, así que nada demuestra que proteja. Y `restore` no impide un pedido `CONFIRMED` sin líneas. Los huecos reales se encuentran pensando en qué puede ir mal, no mirando el porcentaje.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Para qué sirve `@BeforeEach`?
Para ejecutar código antes de **cada** test. Aquí crea un pedido nuevo y vacío, de modo que ningún test depende del estado que dejó otro.
:::

::: details 2. ¿Por qué `cannotExceedMaxLines` añade 20 líneas y luego intenta una más?
Para probar justo en el borde: con 20 líneas el pedido está lleno y la 21 debe fallar. Si la regla estuviera mal por una unidad (`>` en vez de `>=`), este test lo detectaría.
:::

::: details 3. ¿Qué diferencia hay entre `assertThatThrownBy(() -> order.confirm())` y `assertThatThrownBy(order::confirm)`?
Ninguna en comportamiento: `order::confirm` es una referencia a método, la abreviatura de la lambda `() -> order.confirm()`.
:::

::: details 4. Cambias `>=` por `>` en la línea 70 de `Order`. ¿Qué ocurre?
Falla `cannotExceedMaxLines`: con `>`, un pedido de 20 líneas aún aceptaría una más, y el test espera que la rechace.
:::

::: details 5. Un informe dice 100 % de cobertura. ¿Está todo probado?
No. Solo significa que cada línea se ejecutó en algún test, no que se comprobara su resultado. Puede haber ramas que nunca fallan (como un `requireNonNull` al que ningún test pasa `null`).
:::
