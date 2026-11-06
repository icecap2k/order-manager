# El repositorio en memoria

> **Objetivo de esta página:** leer el primer adaptador del proyecto, `InMemoryOrderRepository`, y entender cuatro piezas de Java muy habituales: `implements`, `@Override`, `Map` y `Optional.ofNullable`.

Es la implementación más sencilla posible del puerto `OrderRepository`: guarda los pedidos en un mapa, en la memoria del programa. No hay base de datos; al apagar la aplicación, todo se pierde. Es perfecta para desarrollar, para los tests y para entender el contrato antes de complicarlo con JPA.

## El código

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/memory/InMemoryOrderRepository.java#L12-L29{12,14,16,17,18,21,22,23,26,27,28}

### Línea a línea

- **L12** — `public class InMemoryOrderRepository implements OrderRepository`: la palabra clave **`implements`** declara que esta clase cumple el contrato del puerto. Si faltara alguno de los tres métodos, el código **no compilaría**.
- **L14** — `private final Map<UUID, Order> store = new ConcurrentHashMap<>();`: el almacén. Un `Map` es un diccionario (clave → valor); aquí, de `UUID` a `Order`. Es como un `Map<string, Order>` de TypeScript. Se usa `ConcurrentHashMap` porque un servidor web atiende varias peticiones a la vez, y un `HashMap` normal podría corromperse con accesos simultáneos.
- **L16** — `@Override`: una anotación que dice "este método implementa uno de la interfaz". Es una **red de seguridad**: si te equivocas en el nombre o en los parámetros, el compilador falla en vez de crear un método distinto sin avisar.
- **L17-L18** — `save`: `store.put(order.id(), order)` guarda el pedido bajo su identificador. `put` **inserta o reemplaza**: si ya había uno con esa clave, lo sustituye. Por eso crear y actualizar son la misma operación, y guardar dos veces el mismo pedido no lo duplica.
- **L21-L23** — `findById`: `store.get(id)` devuelve el pedido o **`null`** si no existe (así funciona `Map.get`). `Optional.ofNullable(...)` convierte ese posible `null` en un `Optional`: vacío si era nulo, con el pedido si no. Es la **frontera** entre el mundo antiguo de Java (`null`) y el moderno (`Optional`).
- **L26-L28** — `findAll`: `store.values()` son los pedidos guardados, y `List.copyOf(...)` hace una **copia inmutable** de ellos. Devolver `store.values()` tal cual sería una vista "viva" del mapa: quien la recibiera podría modificar el almacén, o verla cambiar mientras la recorre.

::: tip Vista frente a copia
`Order.lines()` (capítulo 2) devuelve una **vista** de solo lectura (`unmodifiableList`): barata, y refleja los cambios. Aquí se usa una **copia** (`List.copyOf`): es una foto fija del momento. Una vista es mejor si el contenido es pequeño y quieres que se mantenga actualizado; una copia, si quieres aislar a quien la recibe.
:::

## ¿Por qué así?

### Guarda la misma instancia

`save` guarda **el mismo objeto** que recibe, y `findById` lo devuelve tal cual. Eso hace que modificar un pedido recuperado "cambie" el almacén sin llamar a `save`. Es cómodo, pero **engañoso**: una base de datos real devuelve siempre un objeto nuevo. Por eso los casos de uso llaman siempre a `save`, aunque aquí no haga falta.

### Es un adaptador intercambiable

Este repositorio y el de JPA (capítulo de persistencia) implementan **la misma interfaz**. Los casos de uso no saben cuál tienen detrás. Cambiar de uno a otro es cambiar una línea de configuración.

## Sus tests

Es un repositorio de verdad, no un mock: el test usa **la clase real** y comprueba que cumple el contrato.

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/memory/InMemoryOrderRepositoryTest.java#L10-L28{14,16,18,20,22,27}

- **L14** — `private final InMemoryOrderRepository repository = new InMemoryOrderRepository();`: la clase real, sin mocks. JUnit crea una instancia nueva de la clase de test por cada test, así que cada uno parte de un repositorio vacío.
- **L16-L17** — `@Test` y el nombre: "un pedido guardado se puede encontrar por su id".
- **L18** — Prepara un pedido.
- **L20** — Lo guarda.
- **L22** — `assertThat(repository.findById(order.id())).containsSame(order)`: AssertJ sabe comprobar `Optional`: `containsSame` exige que la caja contenga **exactamente esa instancia** (identidad, no solo igualdad).
- **L25-L28** — El segundo test, `unknownIdIsEmpty`: **L27** busca un identificador aleatorio y comprueba con `.isEmpty()` que el `Optional` está vacío.

Los otros dos tests completan el contrato:

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/memory/InMemoryOrderRepositoryTest.java#L30-L48{34,35,37,44,45,47}

- **L34-L35** — Guarda el **mismo** pedido dos veces.
- **L37** — `containsExactly(order)`: la lista debe tener exactamente un elemento. Demuestra que guardar dos veces **reemplaza** en vez de duplicar.
- **L42-L45** — En `findAllReturnsEverySavedOrder`, guarda dos pedidos distintos.
- **L47** — `containsExactlyInAnyOrder(a, b)`: deben estar los dos, **sin importar el orden**, porque un mapa no garantiza ninguno.

::: info Estos cuatro tests son el contrato del puerto
Describen lo que **cualquier** implementación de `OrderRepository` debe cumplir. Cuando llegue la implementación con JPA, volveremos a ejecutar el mismo tipo de comprobaciones contra ella.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Para qué sirve `@Override`?
Para decirle al compilador que ese método implementa uno de la interfaz. Si el nombre o los parámetros no coinciden, el compilador da un error en vez de crear un método nuevo sin avisar.
:::

::: details 2. `store.get(id)` devuelve `null` si no existe. ¿Cómo se convierte en un `Optional`?
Con `Optional.ofNullable(...)`: devuelve un `Optional` vacío si el valor es `null`, y uno con el valor en caso contrario.
:::

::: details 3. ¿Por qué `findAll` devuelve `List.copyOf(...)` y no `store.values()`?
Porque `store.values()` es una vista viva del mapa: quien la recibiera podría modificar el almacén o verla cambiar mientras la recorre. La copia es una foto inmutable.
:::

::: details 4. ¿Por qué se usa `ConcurrentHashMap` en vez de `HashMap`?
Porque un servidor web atiende peticiones en paralelo, y un `HashMap` no es seguro si varios hilos lo usan a la vez.
:::
