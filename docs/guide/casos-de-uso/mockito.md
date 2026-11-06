# Mockito: probar los casos de uso sin base de datos

> **Objetivo de esta página:** entender qué es un *mock*, cómo se usa Mockito para probar un caso de uso aislado de su repositorio, y qué protege cada test, comprobándolo rompiendo el código a propósito.

## El problema

Quieres probar `ConfirmOrder`. Pero necesita un `OrderRepository`, y el repositorio real implica una base de datos. Montarla para probar una clase que solo **orquesta** sería lento y, sobre todo, mezclaría dos cosas: lo que hace el caso de uso y lo que hace la base de datos.

La solución es sustituir el repositorio por un **doble de prueba**: un objeto falso que se hace pasar por él. Y como `ConfirmOrder` recibe su dependencia por constructor (lo vimos en la página anterior), basta con entregarle el falso.

::: tip Si vienes de TypeScript
Es `jest.fn()` o `jest.mock('./orderRepository')`. Mockito es la librería de Java que hace lo mismo.
:::

## Tres tipos de doble

| Tipo | Qué es | Dónde lo verás |
|---|---|---|
| **Stub** | Responde con valores que tú le dices | `when(repository.findById(id)).thenReturn(...)` |
| **Mock** | Registra cómo lo usaron, para poder comprobarlo después | `verify(repository).save(order)` |
| **Fake** | Una implementación real pero simplificada | `InMemoryOrderRepository` |

En Mockito, el mismo objeto `@Mock` hace de stub y de mock a la vez: le dices qué contestar y luego compruebas qué le pidieron.

## El vocabulario de Mockito, en una tabla

| Pieza | Qué hace | Equivalente en Jest |
|---|---|---|
| `@ExtendWith(MockitoExtension.class)` | Activa Mockito en el test | (automático) |
| `@Mock` | Crea un objeto falso del tipo indicado | `const repo = { save: jest.fn(), ... }` |
| `when(...).thenReturn(...)` | "Cuando te llamen así, responde esto" | `repo.findById.mockReturnValue(...)` |
| `verify(...)` | Comprueba que lo llamaron | `expect(repo.save).toHaveBeenCalledWith(...)` |
| `never()` | Comprueba que **no** lo llamaron | `expect(repo.save).not.toHaveBeenCalled()` |
| `any()` | "Con cualquier argumento" | `expect.anything()` |
| `@Captor` | Una caja para capturar el argumento con el que lo llamaron | `repo.save.mock.calls[0][0]` |

## `CreateOrderTest`: el primer test con Mockito

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/CreateOrderTest.java#L17-L38{17,22,23,25,26,30,32,34,35,36,37}

### Línea a línea

- **L17** — `@ExtendWith(MockitoExtension.class)`: le dice a JUnit que use la extensión de Mockito. Hace dos cosas: prepara los campos `@Mock` antes de cada test, y vigila que no dejes configuraciones sin usar (con `when` que nunca se ejecutan), porque el test falla en ese caso. Es una comprobación de limpieza.
- **L20** — La moneda que usará el test.
- **L22-L23** — `@Mock OrderRepository repository;`: Mockito **crea un objeto que implementa la interfaz** `OrderRepository`. No guarda nada: sus métodos no hacen nada y devuelven valores neutros (`null`, vacío…) hasta que le configures otra cosa.
- **L25-L26** — `@Captor ArgumentCaptor<Order> saved;`: una "caja" para quedarse con el argumento con el que llamen a `save`. Hace falta porque aquí el pedido **no existe antes** de llamar al caso de uso: lo crea el propio `CreateOrder` por dentro, y no tenemos forma de referenciarlo.
- **L28-L29** — `@Test` y el nombre.
- **L30** — **Preparar**: construye el caso de uso pasándole el repositorio falso. Esto es lo que se gana con la inyección por constructor.
- **L32** — **Ejecutar**: llama a `execute` y guarda el pedido que devuelve.
- **L34** — `verify(repository).save(saved.capture());`: comprueba que se llamó a `save` **una vez** y captura el argumento recibido.
- **L35** — `saved.getValue()` es el pedido que se guardó. `isSameAs(result)` comprueba que es **exactamente el mismo objeto** que devolvió el caso de uso (identidad, no solo igualdad).
- **L36-L37** — Y que ese pedido es el esperado: estado `CREATED` y sin líneas.

## `OrderUseCasesTest`: el resto de casos de uso

Todos los demás casos de uso se prueban en una sola clase, porque siguen el mismo patrón.

### La estructura

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/OrderUseCasesTest.java#L26-L42{26,27,29,31,32,34,35,36,37,40,41}

- **L26-L27** — Misma extensión de Mockito, y la clase.
- **L29** — La moneda.
- **L31-L32** — El repositorio falso, compartido por todos los tests.
- **L34** — `existingOrder()`: una función auxiliar que prepara el escenario "existe un pedido en el repositorio".
- **L35** — Crea un pedido **real** (`Order.create`). Solo el repositorio es falso: el dominio es el verdadero, porque ya está probado y es barato.
- **L36** — `when(repository.findById(order.id())).thenReturn(Optional.of(order));` configura el stub: "cuando te pregunten por el `id` de este pedido, responde con él". Cualquier otro id recibe un `Optional` vacío.
- **L37** — Devuelve el pedido para que el test lo use.
- **L40-L41** — `line(sku)`: otra auxiliar que construye una línea de 10 € con ese producto.

### Los nueve tests

| Test | Qué demuestra |
|---|---|
| `addLineLoadsOrderAddsLineAndSaves` | `AddLineToOrder` carga, añade la línea y guarda |
| `addLineToUnknownOrderFailsWithoutSaving` | Si el pedido no existe: `OrderNotFoundException` y no se guarda |
| `domainRuleViolationPropagatesAndNothingIsSaved` | Si el dominio rechaza la operación, el error sube y no se guarda |
| `confirmChangesStatusAndSaves` | `ConfirmOrder` confirma y guarda |
| `cancelChangesStatusAndSaves` | `CancelOrder` cancela y guarda |
| `cancelUnknownOrderFails` | Cancelar un pedido inexistente falla |
| `getReturnsTheOrder` | `GetOrder` devuelve el pedido encontrado |
| `getUnknownOrderFails` | `GetOrder` falla con un pedido inexistente |
| `listReturnsAllOrders` | `ListOrders` devuelve lo que devuelve el repositorio |

Cuatro merecen lupa.

### Cargar, actuar y guardar

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/OrderUseCasesTest.java#L44-L52{46,48,50,51}

- **L44-L45** — `@Test` y el nombre.
- **L46** — Prepara el escenario: un pedido existente en el repositorio.
- **L48** — Ejecuta `AddLineToOrder` con el `id` del pedido y una línea `"A"`.
- **L50** — Comprueba el resultado: el pedido devuelto tiene exactamente una línea, la `"A"`. `extracting(OrderLine::productId)` extrae el producto de cada línea para comparar solo eso.
- **L51** — `verify(repository).save(order)`: y que se guardó **ese** pedido. Aquí no hace falta `@Captor` porque, a diferencia de `CreateOrderTest`, el pedido ya existía antes de llamar al caso de uso y podemos pasarlo directamente.

### El pedido que no existe

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/OrderUseCasesTest.java#L54-L63{56,57,59,60,61,62}

- **L56** — Un `id` aleatorio que no corresponde a ningún pedido.
- **L57** — `thenReturn(Optional.empty())`: se configura el repositorio para que responda "no existe" a ese `id`.
- **L59** — `assertThatThrownBy(() -> ...)` ejecuta el caso de uso y captura lo que lance.
- **L60-L61** — Debe lanzar `OrderNotFoundException`, y el mensaje debe contener el `id` buscado.
- **L62** — `verify(repository, never()).save(any())`: y el repositorio **nunca** recibió un `save`, con ningún argumento (`any()` significa "cualquiera"). Si no existe, no hay nada que guardar.

### La regla de negocio que se viola

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/OrderUseCasesTest.java#L65-L72{67,69,70,71}

- **L67** — El pedido existente está **vacío**.
- **L69-L70** — Intentar confirmarlo lanza `DomainException` (un pedido vacío no se confirma): el error del dominio **sube** hasta aquí sin que el caso de uso lo esconda.
- **L71** — Y, otra vez, nunca se llamó a `save`. Este test comprueba **dos cosas a la vez**: que el error se propaga y que no se guarda nada a medias.

### El camino feliz

<<< @/../backend/src/test/java/com/plainconcepts/orders/application/OrderUseCasesTest.java#L74-L83{76,77,79,81,82}

- **L76-L77** — Un pedido existente al que se le añade una línea (para que se pueda confirmar).
- **L79** — Ejecuta `ConfirmOrder`.
- **L81** — El pedido devuelto está en estado `CONFIRMED`.
- **L82** — Y se guardó.

## Rompe el código para ver qué salta

Igual que en el capítulo del dominio, la prueba definitiva es romper los casos de uso a propósito. Este es el resultado real de cuatro cambios, ejecutando `OrderUseCasesTest`:

| Cambio | Test que falla |
|---|---|
| `ConfirmOrder`: quitar `repository.save(order)` (L18) | `confirmChangesStatusAndSaves` |
| `ConfirmOrder`: guardar **antes** de confirmar | `domainRuleViolationPropagatesAndNothingIsSaved` (y solo ese) |
| `AddLineToOrder`: quitar `repository.save(order)` (L19) | `addLineLoadsOrderAddsLineAndSaves` |
| `GetOrder`: cambiar `orElseThrow(...)` por `orElse(null)` (L16) | `getUnknownOrderFails` |

::: warning La segunda fila es la más importante
Guardar **antes** de confirmar deja un error muy sutil: si la confirmación falla, el pedido ya se guardó. Fíjate en que `confirmChangesStatusAndSaves` **sigue en verde** (el `save` se llama igualmente) y solo lo detecta el test del `never()`. Sin ese test, el fallo pasaría desapercibido. Por eso las comprobaciones negativas (`never()`) importan tanto como las positivas.
:::

## Lo que Mockito no puede decirte

::: danger Un mock solo comprueba las interacciones
Estos tests demuestran que los casos de uso **llaman bien** al repositorio, pero un repositorio falso nunca falla. Si el repositorio real tuviera un error (no guardara bien, o devolviera datos mal), estos tests seguirían en verde. Por eso hacen falta también el test del repositorio en memoria (que viste en la página anterior) y, más adelante, tests de integración que usen piezas reales. Cada tipo de test cubre lo que los otros no pueden.
:::

También conviene saber que `verify(repository).save(order)` ata un poco el test a la implementación ("se llama a `save`"). Aquí es justo lo que queremos: guardar **es** la parte del contrato que no se puede olvidar.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué en `CreateOrderTest` hace falta `@Captor` y en `confirmChangesStatusAndSaves` no?
Porque en `CreateOrder` el pedido lo crea el propio caso de uso por dentro, así que el test no tiene cómo referenciarlo antes: hay que capturarlo. En `ConfirmOrder` el pedido ya existía y el test puede pasarlo directamente a `verify`.
:::

::: details 2. ¿Qué diferencia hay entre `when(...).thenReturn(...)` y `verify(...)`?
`when/thenReturn` **configura** lo que el repositorio falso responde (antes de ejecutar). `verify` **comprueba** cómo lo usaron (después de ejecutar).
:::

::: details 3. ¿Qué detecta `verify(repository, never()).save(any())` que no detecta el test del camino feliz?
Que no se guarde nada cuando algo falla. Si se guardara antes de aplicar la regla de negocio, el test feliz seguiría pasando, pero el de `never()` fallaría.
:::

::: details 4. ¿Por qué en estos tests el pedido es real y solo el repositorio es falso?
Porque el dominio ya está probado por sus propios tests y es rápido y sin dependencias. Solo hace falta sustituir lo que sí sería lento o externo: el repositorio.
:::
