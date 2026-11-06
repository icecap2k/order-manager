# El problema N+1

> **Objetivo de esta página:** entender el error de rendimiento más famoso de los ORM, verlo con las consultas SQL reales que genera Hibernate, y leer los dos tests que lo miden y demuestran que `@EntityGraph` lo arregla.

## La carga perezosa

Cuando JPA carga un pedido, ¿trae también sus líneas? Por defecto, **no**: las marcamos `fetch = FetchType.LAZY`, que significa *"cárgalas solo cuando alguien las mire"*. Tiene sentido: si solo quieres el estado de un pedido, ¿para qué leer sus líneas?

El problema aparece cuando quieres los pedidos **y** sus líneas.

::: tip Si vienes de TypeScript
Es como pedir una lista de pedidos a una API y luego, dentro de un `forEach`, hacer una petición HTTP por cada pedido para traer sus líneas:

```ts
const orders = await api.getOrders()
for (const o of orders) {
  o.lines = await api.getLines(o.id)   // una petición por pedido
}
```
Funciona, pero con 1.000 pedidos hace **1.001 peticiones**. El N+1 es exactamente eso, con consultas a la base de datos.
:::

## El problema, con SQL real

Al listar tres pedidos de dos líneas y recorrer sus líneas (lo que hace `toDomain`), Hibernate ejecutó **cuatro** consultas (SQL real, formateado para leerlo):

```sql
-- 1 consulta para los pedidos:
select oe1_0.id, oe1_0.currency, oe1_0.status from orders oe1_0

-- y luego UNA POR CADA PEDIDO para sus líneas (3 veces):
select l1_0.order_id, l1_0.position, l1_0.id, l1_0.product_id, l1_0.quantity, l1_0.unit_price
  from order_lines l1_0 where l1_0.order_id=?
```

Eso es **1 + N**: una consulta inicial más una por cada pedido. Con tres pedidos son 4; con mil, 1.001.

::: warning Lo que lo hace tan traicionero
**La aplicación funciona perfectamente.** Devuelve los datos correctos. Solo es lenta, y lo es más cuantos más datos hay: con diez pedidos en desarrollo no lo notas, con diez mil en producción te tumba la base de datos. Los tests normales no lo ven.
:::

## La solución: `@EntityGraph`

La anotación de la página anterior (`@EntityGraph(attributePaths = "lines")`) le dice a Hibernate "al cargar los pedidos, tráete **también** sus líneas en la **misma consulta**". Lo hace con un `JOIN`:

```sql
select oe1_0.id, oe1_0.currency, l1_0.order_id, l1_0.position, l1_0.id,
       l1_0.product_id, l1_0.quantity, l1_0.unit_price, oe1_0.status
  from orders oe1_0
  left join order_lines l1_0 on oe1_0.id = l1_0.order_id
```

**Una** consulta, sea cual sea el número de pedidos. (El `left join` hace que aparezcan también los pedidos sin ninguna línea.)

| | Consultas con 3 pedidos | Con 1.000 pedidos |
|---|:---:|:---:|
| Carga perezosa (N+1) | 4 | 1.001 |
| Con `@EntityGraph` | 1 | 1 |

## Cómo se prueba: contando consultas

¿Cómo escribes un test para un problema que no cambia el resultado, solo el número de consultas? **Contándolas.** Hibernate lleva estadísticas internas, y los tests las leen.

### Dos ayudantes previos

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L44-L47{44,45,46}

- **L44** — `flushAndClear()`: una función auxiliar que se ejecuta antes de medir.
- **L45** — `em.flush()` **envía a la base de datos** todo el SQL pendiente (los `insert` de lo que acabas de guardar).
- **L46** — `em.clear()` **vacía la caché de Hibernate**, el llamado *contexto de persistencia*. Esto es crucial: Hibernate guarda en memoria las entidades que ya cargó. Si no la vaciaras, la siguiente lectura saldría de esa caché **sin tocar la base de datos**, y el test mediría cero consultas, sin sentido.

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L136-L141{137,138,139,140}

- **L137** — `em.getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics()`: de la API estándar de JPA se baja a la de Hibernate (`unwrap`) para acceder a sus estadísticas.
- **L138** — `setStatisticsEnabled(true)`: las activa (por defecto están apagadas).
- **L139** — `stats.clear()`: **pone los contadores a cero**, para contar solo lo que ocurra a partir de aquí.
- **L140** — Devuelve el objeto de estadísticas.

### El test que demuestra el problema

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L105-L120{106,107,108,109,111,112,114,115,116,117,119}

- **L106** — El nombre lo dice: "la consulta ingenua accede a la base de datos una vez por cada pedido para cargar sus líneas".
- **L107** — Tres pedidos.
- **L108-L110** — Guarda tres pedidos de **dos líneas** cada uno (`savedOrderWithLines(2)`).
- **L111** — `flushAndClear()`: manda el SQL pendiente y vacía la caché.
- **L112** — Pone las estadísticas a cero.
- **L114-L116** — Ejecuta una consulta **escrita a mano** en JPQL (el lenguaje de consultas de JPA, que habla de entidades y no de tablas): `select o from OrderEntity o`. Es deliberadamente la versión **ingenua**: no usa el `@EntityGraph`, y devuelve los pedidos sin sus líneas.
- **L117** — `entities.forEach(o -> o.getLines().size())`: toca la colección perezosa de cada pedido. Eso dispara **una consulta por pedido**.
- **L119** — `getPrepareStatementCount()` cuenta las sentencias SQL ejecutadas, y se espera `1 + orders` = 4. Es el N+1 **demostrado en un test**.

### El test que demuestra la solución

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/persistence/jpa/JpaOrderRepositoryTest.java#L122-L134{123,124,125,127,128,130,132,133}

- **L124-L126** — Guarda tres pedidos de dos líneas.
- **L127-L128** — Vacía la caché y pone las estadísticas a cero.
- **L130** — Esta vez usa **`repository.findAll()`**, el método real, con su `@EntityGraph`.
- **L132** — Comprueba que devolvió **tres pedidos y que cada uno tiene dos líneas** (`allSatisfy` aplica la comprobación a cada elemento). Es la prueba de que las líneas se cargaron de verdad.
- **L133** — Y que el número de consultas es **exactamente 1**.

## ¿Funciona el test de verdad?

Es la pregunta que hay que hacerse siempre. Quitamos el `@EntityGraph` de `findAll` y ejecutamos los tests:

```text
JpaOrderRepositoryTest.findAllLoadsOrdersAndTheirLinesInASingleQuery:133
  expected: 1L
   but was: 4L
```

Falló **solo ese test**, con el número exacto del problema (4 consultas en vez de 1). Los otros 14 tests de esa ejecución —los de persistencia y los de la API, con memoria y con JPA— siguieron en verde, porque **funcionalmente todo era correcto**. Este es el único test que detecta el error, y por eso existe.

## Otras formas de arreglarlo

| Técnica | Idea |
|---|---|
| **`@EntityGraph`** (la nuestra) | Declarativa: se anota el método y Hibernate añade el `JOIN` |
| **`JOIN FETCH` en JPQL** | Escribir el `join` a mano en la consulta: `select o from OrderEntity o join fetch o.lines` |
| **Carga por lotes** | Cargar las líneas de varios pedidos en una sola consulta con `IN (...)`, en lugar de una por pedido |
| **Proyecciones** | No cargar entidades: pedir solo las columnas que hacen falta |

Elegimos `@EntityGraph` porque es la más limpia: la consulta sigue siendo un método normal del repositorio.

## Para comprobar lo que has entendido

::: details 1. Cargas 50 pedidos y recorres sus líneas, con carga perezosa. ¿Cuántas consultas se ejecutan?
51: una para los pedidos y una por cada uno de los 50 para sus líneas (1 + N).
:::

::: details 2. ¿Por qué es peligroso el N+1 aunque la aplicación "funcione"?
Porque devuelve los datos correctos, así que no se nota con pocos datos. El número de consultas crece con los datos, y con volúmenes reales hunde el rendimiento.
:::

::: details 3. ¿Para qué sirve `em.clear()` antes de medir las consultas?
Para vaciar la caché de Hibernate. Sin ello, las entidades que acabas de guardar se servirían desde memoria sin tocar la base de datos, y el test mediría cero consultas.
:::

::: details 4. ¿Por qué ningún test funcional detecta que falta el `@EntityGraph`?
Porque sin él, `findAll` devuelve exactamente los mismos datos, solo con más consultas. Hace falta un test que **cuente** las sentencias SQL.
:::
