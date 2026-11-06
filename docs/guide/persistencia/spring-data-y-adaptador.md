# Spring Data y el adaptador JPA

> **Objetivo de esta página:** leer el adaptador que cumple el puerto `OrderRepository` con JPA: `SpringDataOrderRepository`, que Spring genera solo, y `JpaOrderRepository`, que traduce entre el dominio y las entidades. Verás SQL real y cómo reaccionan los tests cuando rompemos cada pieza.

## Dos clases con nombre parecido

| Clase | Qué es | Quién la escribe |
|---|---|---|
| `SpringDataOrderRepository` | Una **interfaz** que habla en entidades (`OrderEntity`) | Nosotros declaramos la interfaz; **Spring Data escribe la implementación** |
| `JpaOrderRepository` | La **clase** que implementa el puerto del dominio (`OrderRepository`) y habla en `Order` | Nosotros |

La segunda usa la primera por dentro. Es un patrón muy común: Spring Data se encarga del SQL, y nuestro adaptador de traducir.

## `SpringDataOrderRepository`: una interfaz sin implementación

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/SpringDataOrderRepository.java#L10-L18{10,12,13,14,16,17,18}

::: tip Si vienes de TypeScript
Es como el cliente de Prisma o el `Repository<T>` de TypeORM: declaras qué quieres y la librería genera el código que habla con la base de datos. Aquí ni siquiera escribes la clase.
:::

### Línea a línea

- **L10** — `public interface SpringDataOrderRepository extends JpaRepository<OrderEntity, UUID>`: hereda de `JpaRepository`, que ya trae métodos como `save`, `findById`, `findAll`, `delete` o `count`. Los dos tipos entre `<>` dicen **de qué entidad** es (`OrderEntity`) y de qué tipo es **su clave** (`UUID`). Al arrancar, Spring Data **genera la implementación** y la registra: no hay ninguna clase que la implemente en nuestro código.
- **L12-L14** — Vuelve a declarar `findById` (`@Override` indica que sobrescribe el heredado) para añadirle una anotación: **`@EntityGraph(attributePaths = "lines")`** le dice a Hibernate "cuando cargues un pedido, **tráete también sus líneas en la misma consulta**". Qué problema evita lo explica la [página del N+1](./n-mas-1).
- **L16-L18** — Lo mismo para `findAll`.

## `JpaOrderRepository`: el adaptador

### La clase

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepository.java#L14-L21{14,15,17,19,20}

- **L14** — **`@Transactional`**: cada método público se ejecuta dentro de una **transacción**: o todo lo que hace tiene éxito, o se deshace por completo. Si `save` falla a medias, no queda nada escrito.
- **L15** — `public class JpaOrderRepository implements OrderRepository`: cumple el **puerto** que vimos en el capítulo 3. Fíjate en que no lleva `@Repository` ni `@Service`: lo registra `OrdersConfig`, igual que los casos de uso.
- **L17** — Guarda el `SpringDataOrderRepository` que va a usar.
- **L19-L20** — El constructor lo recibe y lo asigna. Es inyección por constructor, como siempre.

::: info Un detalle que verás en los tests
Como la clase lleva `@Transactional`, Spring no entrega el objeto tal cual, sino **envuelto en un proxy** que abre y cierra la transacción alrededor de cada llamada. Por eso los tests usan `AopUtils.getTargetClass(...)` para saber qué clase hay realmente detrás.
:::

### Guardar

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepository.java#L23-L31{24,25,26,27,28,29,30}

- **L24** — `save(Order order)`: recibe un pedido **del dominio**.
- **L25** — Busca si ya existe la entidad de ese pedido: `jpa.findById(order.id())`. Si no existe, `.orElseGet(() -> new OrderEntity(...))` crea una nueva con el `id` y la moneda. Gracias a esto, **crear y actualizar son la misma operación**, igual que en el repositorio en memoria. La lambda solo se ejecuta si hace falta.
- **L26** — Copia el estado del pedido a la entidad.
- **L27** — `entity.getLines().clear()`: vacía las líneas de la entidad. Con `orphanRemoval`, esto **borra** las filas antiguas.
- **L28-L29** — Vuelve a añadir **una `OrderLineEntity` por cada línea del pedido**, copiando producto, cantidad e importe (`l.unitPrice().amount()`, solo el número: la moneda no se guarda). La instrucción ocupa dos líneas, pero es una sola.
- **L30** — `jpa.save(entity)`: persiste la entidad y, por la cascada, sus líneas.

El patrón es "**reemplazar todas las líneas** en cada guardado". Es simple y correcto, pero tiene un coste visible. Esto es lo que ejecutó Hibernate (real, con `show-sql`) al guardar tres pedidos nuevos de dos líneas cada uno:

```sql
-- por cada pedido (3 veces):
select ... from orders oe1_0 left join order_lines l1_0 on oe1_0.id=l1_0.order_id where oe1_0.id=?   -- la del findById del adaptador
select ... from orders oe1_0 left join order_lines l1_0 on oe1_0.id=l1_0.order_id where oe1_0.id=?   -- la del save de Spring Data
insert into orders (currency,status,id) values (?,?,?)
insert into order_lines (position,order_id,product_id,quantity,unit_price,id) values (?,?,?,?,?,default)   -- una por línea
insert into order_lines (position,order_id,product_id,quantity,unit_price,id) values (?,?,?,?,?,default)

-- y al vaciar (flush), una por cada línea (6 en total):
update order_lines set order_id=?,position=? where id=?
```

Tres cosas que se ven ahí:

- Hay **dos `select`** antes de insertar. El segundo lo provoca `jpa.save`: como el `id` lo asignamos nosotros y no la base de datos, Spring Data no sabe si la entidad es nueva, y hace un `merge`, que comprueba antes si existe.
- Cada línea cuesta **un `insert` y un `update`**.
- Y reescribir las líneas en cada guardado tiene una consecuencia que se ve en los datos reales. Tras añadir **dos** líneas a un pedido y confirmarlo, los identificadores de las líneas en PostgreSQL eran **4 y 5**, no 1 y 2: cada `save` borró las anteriores y creó filas nuevas, avanzando la secuencia de identificadores.

::: warning Un diseño simple, no el más eficiente
Reemplazar las líneas en cada guardado funciona y es fácil de razonar, pero escribe más de lo necesario y desperdicia identificadores. Tampoco hay control de concurrencia: si dos peticiones modifican el mismo pedido a la vez, gana la última. Una versión de producción añadiría una columna `@Version` (bloqueo optimista) y compararía líneas en vez de reemplazarlas.
:::

### Leer

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepository.java#L33-L43{34,35,36,40,41,42}

- **L34** — `@Transactional(readOnly = true)`: una transacción **de solo lectura**. Le avisa a la base de datos y a Hibernate de que no se va a modificar nada, lo que les permite optimizar.
- **L35-L36** — `findById`: `jpa.findById(id)` devuelve un `Optional<OrderEntity>`, y `.map(JpaOrderRepository::toDomain)` lo convierte a `Optional<Order>`: si hay entidad, la traduce; si no, sigue vacío.
- **L40-L42** — `findAll`: lee todas las entidades, traduce cada una con `toDomain` y devuelve una lista inmutable.

### Traducir una entidad a un pedido

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepository.java#L45-L51{45,46,47,48,49,50}

- **L45** — `private static Order toDomain(OrderEntity entity)`: la traducción inversa.
- **L46** — Convierte el texto `"EUR"` en un objeto `Currency`.
- **L47-L49** — Convierte cada `OrderLineEntity` en una `OrderLine`. Como la línea no guarda moneda, le asigna la **del pedido** al construir el `Money`. Al ser constructores del dominio, **validan otra vez**.
- **L50** — `Order.restore(...)`: reconstruye el pedido con su `id`, moneda, líneas y estado guardados. Es el método que vimos en el capítulo del dominio, y por qué existe es lo que explica esta línea: un pedido leído de la base de datos tiene que conservar su identidad, no recibir una nueva.

## Rompe el código para ver qué salta

Cuatro cambios reales, ejecutando los tests de persistencia y los de la API (con la memoria y con JPA):

| Cambio | Qué ocurre |
|---|---|
| Quitar el `@EntityGraph` de `findAll` | Falla **solo** `findAllLoadsOrdersAndTheirLinesInASingleQuery` (`expected: 1 but was: 4`). Los otros 14 tests siguen en verde |
| `save`: olvidar `entity.setStatus(...)` (L26) | **Revienta**: 5 errores en los tests del repositorio y 4 en los de la API con JPA (`la columna STATUS no permite valores nulos`). Los de la API con memoria pasan |
| `save`: quitar `entity.getLines().clear()` (L27) | Se **duplican las líneas** en la base de datos; al releerlas, `restore` las rechaza (`product already in order: SKU-0`). Fallan 2 tests del repositorio y 2 de la API con JPA |
| `ConfirmOrder`: quitar `repository.save(order)` | Con **memoria**, los 4 tests de la API siguen en verde. Con **JPA**, fallan 2: el `GET` devuelve `CREATED` en vez de `CONFIRMED`, y se puede añadir una línea a un pedido que debería estar confirmado |

Lo que enseña cada fila:

1. **Un error de rendimiento (el N+1) es invisible para los tests funcionales.** Solo lo detecta un test que *cuenta consultas*. Todos los demás siguen en verde porque la API responde correctamente, solo que más lenta.
2. **Olvidar copiar un campo no pierde datos en silencio**: la restricción `NOT NULL` de la base de datos hace saltar el error. Las restricciones del esquema son una red de seguridad extra.
3. **Cuando se rompe `clear()`, un dato corrupto llega hasta el cliente como un error 409.** `Order.restore` lanza `DomainException` al ver líneas duplicadas, y `ApiExceptionHandler` convierte cualquier `DomainException` en 409 "Business rule violated". Pero esto no es una regla de negocio incumplida por el cliente, sino un fallo de **nuestros datos**, que merecería un 500. Es un defecto real del diseño actual.
4. **El `save` olvidado confirma lo que dijimos en los capítulos anteriores**: con memoria funciona (misma instancia), con JPA se pierde. Solo los tests con JPA lo detectan.

## Para comprobar lo que has entendido

::: details 1. ¿Quién escribe la implementación de `SpringDataOrderRepository`?
Spring Data, automáticamente al arrancar, a partir de la interfaz. En nuestro código no hay ninguna clase que la implemente.
:::

::: details 2. ¿Por qué `save` busca primero la entidad con `findById`?
Para reutilizar la fila si el pedido ya existe (actualizar) o crear una nueva si no (insertar). Así una sola operación sirve para crear y actualizar.
:::

::: details 3. ¿Por qué los identificadores de las líneas en PostgreSQL eran 4 y 5 tras añadir solo dos líneas?
Porque cada `save` vacía las líneas del pedido y vuelve a insertarlas como filas nuevas, así que la secuencia de identificadores avanza en cada guardado.
:::

::: details 4. ¿Qué diferencia hay entre `toDomain` y el constructor de `Order`?
`toDomain` usa `Order.restore`, que **conserva el id y el estado guardados**; `Order.create` generaría un id nuevo y empezaría en `CREATED`. Un pedido leído de la base de datos tiene que ser el mismo pedido.
:::
