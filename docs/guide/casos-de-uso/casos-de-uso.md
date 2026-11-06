# Los seis casos de uso

> **Objetivo de esta página:** entender qué es un caso de uso y leer los seis del proyecto. Verás que todos siguen el mismo patrón, **cargar → actuar → guardar**, y por qué eso es una virtud.

Un **caso de uso** es una acción que el sistema ofrece: "crear un pedido", "confirmar un pedido". No contiene reglas de negocio (esas viven en el dominio): solo **orquesta**. Es el director de orquesta que le dice a cada pieza cuándo tocar.

```mermaid
flowchart LR
  A["1. Cargar<br/>repository.findById"]:::infra --> B["2. Actuar<br/>order.confirm()"]:::dom --> C["3. Guardar<br/>repository.save"]:::infra
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef dom fill:#b45309,stroke:#92400e,color:#fff
```

Hay un caso de uso por clase, con un único método público llamado `execute`.

| Caso de uso | Recibe | Carga | Regla de dominio | Guarda | Devuelve |
|---|---|:---:|---|:---:|---|
| `CreateOrder` | `Currency` | — | `Order.create` | ✓ | `Order` |
| `AddLineToOrder` | `UUID`, `OrderLine` | ✓ | `addLine` | ✓ | `Order` |
| `ConfirmOrder` | `UUID` | ✓ | `confirm` | ✓ | `Order` |
| `CancelOrder` | `UUID` | ✓ | `cancel` | ✓ | `Order` |
| `GetOrder` | `UUID` | ✓ | — | — | `Order` |
| `ListOrders` | nada | (`findAll`) | — | — | `List<Order>` |

::: info Y `ship()`, ¿dónde está?
El dominio sabe enviar un pedido, pero no existe un `ShipOrder` todavía. Añadirlo sería muy sencillo: es una copia de `CancelOrder` llamando a `order.ship()`.
:::

## Empezamos por el más simple: `CreateOrder`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/CreateOrder.java#L7-L19{7,9,11,12,15,16,17,18}

### Línea a línea

- **L7** — `public class CreateOrder`: una clase corriente. **No lleva ninguna anotación de Spring**: la capa de aplicación no depende del framework.
- **L9** — `private final OrderRepository repository;`: la única dependencia, y es la **interfaz** (el puerto), nunca una implementación concreta. `final`: se asigna una vez y no cambia.
- **L11-L12** — El constructor recibe el repositorio y lo guarda en el campo. Es **inyección por constructor**: la clase no crea su dependencia, se la entregan. Quien construya un `CreateOrder` decidirá qué repositorio le da: en producción, uno real (lo conectará el capítulo de la API); en los tests, uno falso.
- **L15** — `public Order execute(Currency currency)`: el único método público. Recibe lo mínimo (la moneda) y devuelve el pedido creado.
- **L16** — `Order.create(currency)`: es el **dominio** quien crea el pedido (y quien genera su `id`).
- **L17** — `repository.save(order);`: lo guarda a través del puerto.
- **L18** — Devuelve el pedido, para que quien llame pueda usarlo (la API lo convertirá en una respuesta).

## El patrón completo: `ConfirmOrder`

Aquí aparecen los tres pasos: cargar, actuar y guardar.

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/ConfirmOrder.java#L7-L20{15,16,17,18,19}

Las líneas L7-L13 son idénticas a las de `CreateOrder` (cambia solo el nombre de la clase). Lo nuevo está en `execute`:

- **L15** — `execute(UUID orderId)`: recibe el identificador del pedido a confirmar.
- **L16** — **Cargar.** `repository.findById(orderId)` devuelve un `Optional<Order>`, y `.orElseThrow(() -> new OrderNotFoundException(orderId))` dice "dame el pedido, o lanza este error si no existe". La parte `() -> ...` es una lambda que **solo se ejecuta si el `Optional` está vacío**: no se construye la excepción si no hace falta. Es como un `??` de TypeScript que, en vez de dar un valor por defecto, lanza un error.
- **L17** — **Actuar.** `order.confirm()` aplica la regla de negocio. Si el pedido está vacío o ya enviado, el dominio lanza `DomainException` y la ejecución **se corta aquí**: la línea siguiente nunca se ejecuta.
- **L18** — **Guardar.** `repository.save(order)`. Es imprescindible: con una base de datos real, el pedido que cargaste es una copia, y si no lo guardas el cambio se pierde.
- **L19** — Devuelve el pedido ya confirmado.

::: danger El `save` que "no hace falta"
Con el repositorio en memoria, el programa funcionaría **aunque olvidaras la línea 18**: `findById` devuelve la misma instancia que está guardada, así que al modificarla ya cambió "en el almacén". Con una base de datos, `findById` devuelve un objeto **nuevo** reconstruido desde las filas, y sin `save` el cambio se pierde. Es un fallo traicionero: todo parece bien en memoria y falla al pasar a la base de datos. Por eso los tests comprueban el `save` (lo verás en la página de Mockito).
:::

## Los otros cuatro

Siguen el mismo esquema. Solo te señalo lo que cambia.

### `AddLineToOrder`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/AddLineToOrder.java#L8-L21{16,17,18,19,20}

- **L16** — Recibe **dos** parámetros: el pedido al que añadir y la línea.
- **L17** — Carga el pedido, como en `ConfirmOrder`.
- **L18** — `order.addLine(line)`: aquí el dominio aplica sus reglas (moneda, duplicados, máximo, estado editable) y puede lanzar `DomainException`.
- **L19-L20** — Guarda y devuelve.

### `CancelOrder`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/CancelOrder.java#L7-L20{15,16,17,18,19}

Idéntico a `ConfirmOrder`, pero en **L17** llama a `order.cancel()`. Es el ejemplo perfecto de por qué un caso de uso es tan fino: toda la diferencia entre confirmar y cancelar es una palabra.

### `GetOrder`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/GetOrder.java#L7-L18{15,16}

- **L15** — Recibe el identificador.
- **L16** — **No guarda**: solo lee. Devuelve directamente el resultado de `findById(...).orElseThrow(...)`. Lanza `OrderNotFoundException` si no existe.

### `ListOrders`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/ListOrders.java#L7-L18{15,16}

- **L15** — No recibe nada.
- **L16** — Devuelve `repository.findAll()`, sin más.

## ¿Por qué así?

- **Una clase por caso de uso**, en lugar de un `OrderService` con seis métodos. Cada clase tiene **una sola razón para cambiar** y depende solo de lo que usa. Y la API dependerá siempre de casos de uso, nunca del repositorio directamente. La consistencia pesa más que ahorrar un fichero: `GetOrder` y `ListOrders` son casi triviales y aun así tienen su clase.
- **Sin anotaciones de Spring.** La capa de aplicación no sabe que Spring existe. Alguien tendrá que crear estas clases y pasarles el repositorio: de eso se encarga la configuración, en el capítulo de la API.
- **Devuelven el objeto de dominio** (`Order`), no un DTO. Traducirlo a JSON es trabajo de la capa web.
- **Cada llamada al repositorio es independiente.** Los casos de uso no tienen transacción propia: si dos peticiones modifican el mismo pedido a la vez, gana la última. No hay control de concurrencia, una limitación asumida en un proyecto de aprendizaje.

## Para comprobar lo que has entendido

::: details 1. ¿Qué tres pasos siguen casi todos los casos de uso?
**Cargar** el pedido del repositorio, **actuar** (llamar a un método del dominio) y **guardar** el resultado.
:::

::: details 2. En `ConfirmOrder`, si `order.confirm()` lanza una excepción, ¿se llega a ejecutar `repository.save(order)`?
No. La excepción corta la ejecución del método en esa línea, así que nada se guarda. Por eso un pedido que viola una regla nunca queda persistido a medias.
:::

::: details 3. ¿Por qué `GetOrder` y `ListOrders` no llaman a `save`?
Porque solo leen: no modifican nada, así que no hay nada que guardar.
:::

::: details 4. ¿Qué pasa si quitas la línea `repository.save(order)` de `ConfirmOrder` y usas el repositorio en memoria?
Sorprendentemente, el programa parece funcionar, porque el repositorio en memoria devuelve la misma instancia que guarda. Con una base de datos, la confirmación se perdería. Es justo el tipo de error que los tests de este capítulo detectan.
:::
