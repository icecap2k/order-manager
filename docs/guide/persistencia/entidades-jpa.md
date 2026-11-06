# Las entidades JPA

> **Objetivo de esta página:** entender cómo se mapea un objeto Java a tablas de una base de datos con JPA, leer `OrderEntity` y `OrderLineEntity` línea a línea, y ver las tablas reales que crean en PostgreSQL.

## Qué es JPA

Una base de datos relacional guarda **filas en tablas**; Java trabaja con **objetos**. Pasar de unos a otros a mano es tedioso, y de eso se encarga un **ORM** (*Object-Relational Mapper*). En Java, el estándar es **JPA** (*Jakarta Persistence*), y su implementación más usada es **Hibernate**: tú marcas tus clases con anotaciones y él genera el SQL.

::: tip Si vienes de TypeScript
Es lo que hacen TypeORM o MikroORM con sus decoradores: `@Entity()`, `@PrimaryColumn()`, `@OneToMany(...)`. Las anotaciones de JPA son los mismos decoradores, con nombres casi idénticos.
:::

## Dos modelos para el mismo pedido

Ya tenemos `Order`, ¿por qué una segunda clase, `OrderEntity`? Porque JPA exige cosas que chocan con un buen dominio: un constructor vacío, campos mutables, una lista que él mismo rellena saltándose `addLine`. Si anotáramos `Order` directamente, las reglas del dominio quedarían a merced del ORM.

| | `Order` (dominio) | `OrderEntity` (persistencia) |
|---|---|---|
| **Sirve para** | Aplicar las reglas de negocio | Guardar y leer filas |
| **Anotaciones JPA** | Ninguna | Todas |
| **Constructor** | Privado, solo por fábricas | Uno vacío que exige JPA |
| **Valida reglas** | Sí | No: es un contenedor de datos |

A cambio hay que **traducir** entre las dos, y de eso se ocupa el adaptador (siguiente página). Es el mismo trato que con los DTOs de la API.

## Las tablas que resultan

Así queda el esquema, tal como lo crea la aplicación en PostgreSQL:

```mermaid
erDiagram
  orders ||--o{ order_lines : "order_id"
  orders {
    uuid id PK
    varchar currency
    varchar status
  }
  order_lines {
    bigint id PK
    uuid order_id FK
    int position
    varchar product_id
    int quantity
    numeric unit_price
  }
```

Un pedido tiene muchas líneas, y cada línea guarda el `order_id` del pedido al que pertenece. Las clases que siguen producen exactamente eso.

## `OrderEntity`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/OrderEntity.java#L20-L37{20,21,24,27,30,31,34,35,36,37}

### Línea a línea

- **L20** — `@Entity`: esta clase representa una tabla. JPA la descubre al arrancar.
- **L21** — `@Table(name = "orders")`: el nombre de la tabla. Es `orders` en plural porque `order` es una **palabra reservada** de SQL (`ORDER BY`), y daría problemas.
- **L22** — `public class OrderEntity`: es `public` porque la interfaz pública del repositorio la usa en su firma.
- **L24-L25** — `@Id private UUID id;`: la **clave primaria**. Fíjate en que **no** lleva `@GeneratedValue`: el identificador no lo genera la base de datos, lo genera el dominio (`Order.create` con `UUID.randomUUID()`) y aquí solo se guarda. En PostgreSQL es una columna de tipo `uuid`.
- **L27-L28** — `@Column(nullable = false, length = 3) private String currency;`: la moneda, como texto de tres caracteres (`"EUR"`). `nullable = false` la convierte en `NOT NULL` en la base de datos, y `length = 3` en `varchar(3)`.
- **L30-L32** — El estado. **`@Enumerated(EnumType.STRING)`** guarda el **nombre** del enum (`"CONFIRMED"`) y no su posición numérica. Es importante: si guardaras la posición (`1`) y algún día reordenaras o insertaras un estado en el enum, todos los datos antiguos pasarían a significar otra cosa. `@Column(nullable = false)` lo hace obligatorio.
- **L34** — `@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)`: la relación con las líneas, con tres opciones que importan:
  - **`cascade = ALL`**: lo que hagas con el pedido (guardar, borrar) se propaga a sus líneas. Guardar el pedido guarda sus líneas.
  - **`orphanRemoval = true`**: si quitas una línea de la lista, **se borra su fila**. Esto es lo que permite que `removeLine` del dominio acabe borrando de verdad.
  - **`fetch = LAZY`**: las líneas **no se cargan** hasta que alguien las toca. Es la raíz del problema N+1 de la página siguiente.
- **L35** — `@JoinColumn(name = "order_id", nullable = false)`: la **clave foránea** vive en la tabla de las líneas, en una columna llamada `order_id`, y es obligatoria.
- **L36** — `@OrderColumn(name = "position")`: guarda en la columna `position` el **índice** de cada línea dentro de la lista, para que vuelvan en el mismo orden en que se añadieron.
- **L37** — `private List<OrderLineEntity> lines = new ArrayList<>();`: la lista, inicializada vacía.

### Los constructores y los accesores

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/OrderEntity.java#L39-L64{39,41,46,50,54,58,62}

- **L39** — `protected OrderEntity() {}`: el constructor **vacío**, obligatorio para JPA, que crea los objetos por reflexión al leer filas. Es `protected` para que el resto del código no lo use por error.
- **L41-L44** — El constructor que usa el adaptador, para crear una entidad nueva con su `id` y su moneda. Sin `public`: solo es visible dentro de su paquete.
- **L46-L52** — `getId()` y `getCurrency()`: devuelven esos campos. También con visibilidad de paquete: solo el adaptador los necesita.
- **L54-L56** — `getStatus()`.
- **L58-L60** — `setStatus(...)`: el **único setter**. Solo el estado cambia a lo largo de la vida de un pedido: el `id` y la moneda son fijos desde que se crea, igual que en el dominio.
- **L62-L64** — `getLines()` devuelve la lista **real** (no una vista de solo lectura, como en `Order`): el adaptador la modifica directamente. No hay riesgo, porque la entidad es un detalle interno del paquete.

## `OrderLineEntity`

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/OrderLineEntity.java#L12-L27{12,13,16,17,18,20,21,23,24,26,27}

- **L12-L14** — `@Entity`, `@Table(name = "order_lines")` y la clase: otra tabla.
- **L16-L18** — `@Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;`: aquí **sí** genera el identificador la base de datos (`IDENTITY` = una columna autoincremental). A diferencia de `Order`, una línea no tiene identidad en el dominio (es un *value object*), así que necesita una clave técnica que se invente la base de datos.
- **L20-L21** — `@Column(name = "product_id", nullable = false)`: el campo Java `productId` (camelCase) se guarda en la columna `product_id` (snake_case), la convención de SQL.
- **L23-L24** — `quantity`, un entero obligatorio.
- **L26-L27** — `@Column(name = "unit_price", nullable = false, precision = 19, scale = 2) private BigDecimal unitPrice;`: el precio, como `numeric(19,2)`: hasta 19 dígitos en total y **exactamente 2 decimales**, coherente con la normalización de `Money`. Observa lo que **no** hay: ninguna columna de moneda. Una línea siempre está en la moneda de su pedido, así que guardarla otra vez sería redundante (y permitiría incoherencias).

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/persistence/jpa/OrderLineEntity.java#L29-L47{29,31,37,41,45}

- **L29** — El constructor vacío para JPA, protegido.
- **L31-L35** — El constructor que usa el adaptador: producto, cantidad y precio.
- **L37, L41, L45** — Los tres accesores (`getProductId`, `getQuantity`, `getUnitPrice`). Sin setters: una línea no se modifica; si cambia, se reemplaza.

## El esquema real en PostgreSQL

Esto es lo que muestra `psql` tras arrancar la aplicación con el perfil `postgres` (versión 16.15):

```text
                      Table "public.orders"
  Column  |          Type          | Nullable
----------+------------------------+----------
 id       | uuid                   | not null
 currency | character varying(3)   | not null
 status   | character varying(255) | not null
Indexes:
    "orders_pkey" PRIMARY KEY, btree (id)
Check constraints:
    "orders_status_check" CHECK (status IN ('CREATED','CONFIRMED','SHIPPED','CANCELLED'))

                 Table "public.order_lines"
   Column   |          Type          | Nullable |             Default
------------+------------------------+----------+----------------------------------
 id         | bigint                 | not null | generated by default as identity
 product_id | character varying(255) | not null |
 quantity   | integer                | not null |
 unit_price | numeric(19,2)          | not null |
 order_id   | uuid                   | not null |
 position   | integer                |          |
Foreign-key constraints:
    "fk1smc0s578t2oih21yn9hw6usr" FOREIGN KEY (order_id) REFERENCES orders(id)
```

*(Abreviado: quité la columna `Collation` y escribí la restricción `CHECK` de forma equivalente y más corta; la real es `status::text = ANY (ARRAY['CREATED'::character varying, ...])`. Los tipos, las columnas y la clave foránea son los reales.)* Cada anotación tiene su reflejo en la tabla:

| Anotación | Resultado en PostgreSQL |
|---|---|
| `@Id UUID id` | `id uuid` con clave primaria |
| `@Column(nullable = false, length = 3)` | `varchar(3) not null` |
| `@Enumerated(STRING)` | `varchar(255)` **más una restricción `CHECK`** con los cuatro valores válidos |
| `@GeneratedValue(IDENTITY)` | `bigint generated by default as identity` |
| `precision = 19, scale = 2` | `numeric(19,2)` |
| `@JoinColumn(name = "order_id")` | Columna `order_id` y clave foránea hacia `orders` |
| `@OrderColumn(name = "position")` | Columna `position` (la comprobación `position >= 0` la añade Hibernate) |

::: info La misma entidad, otro SQL
Con H2 (el perfil `jpa` sin Postgres) el estado se crea como un tipo `enum` nativo de H2, no como `varchar` con `CHECK`. Es el motivo por el que se prueba también contra PostgreSQL real: el SQL que genera Hibernate **depende de la base de datos**.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué hay una `OrderEntity` además de `Order`?
Porque JPA exige constructor vacío, campos mutables y una lista que rellena por su cuenta, cosas que chocan con un dominio que protege sus reglas. Dos clases aíslan el dominio del ORM, a cambio de traducir entre ellas.
:::

::: details 2. ¿Qué pasaría si guardaras el estado con `EnumType.ORDINAL` y luego insertaras un estado nuevo en medio del enum?
Los datos antiguos cambiarían de significado: el número que antes era `CONFIRMED` pasaría a ser otro estado. Con `STRING` se guarda el nombre y no hay ese riesgo.
:::

::: details 3. ¿Para qué sirve `orphanRemoval = true`?
Para que, al quitar una línea de la lista de la entidad, se borre también su fila de la base de datos. Sin él, la fila quedaría huérfana.
:::

::: details 4. ¿Por qué `OrderLineEntity` no guarda la moneda?
Porque una línea siempre está en la moneda de su pedido (lo garantiza el dominio). Guardarla otra vez sería redundante y permitiría datos incoherentes.
:::
