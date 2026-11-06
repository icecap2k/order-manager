# Puertos y adaptadores

> **Objetivo de esta página:** entender la idea de *puerto* y *adaptador* (la arquitectura hexagonal) a través de la interfaz `OrderRepository`, y por qué esa interfaz vive en la capa de aplicación.

## El problema

Los casos de uso necesitan guardar y buscar pedidos. Pero **dónde** se guardan es un detalle que puede cambiar: memoria, una base de datos H2, PostgreSQL, un fichero. Si el caso de uso escribiera directamente `new JpaOrderRepository()`, quedaría atado a esa tecnología: no podrías probarlo sin base de datos ni cambiarla sin reescribirlo.

La solución es separar **qué se necesita** de **cómo se hace**:

- El **puerto** es una interfaz que dice *qué* necesita la aplicación: "algo que sepa guardar y buscar pedidos".
- El **adaptador** es una clase concreta que implementa ese puerto con una tecnología: JPA, memoria…

```mermaid
flowchart LR
  uc["CreateOrder, ConfirmOrder…<br/>casos de uso"]:::app -->|usa| port["OrderRepository<br/>puerto (interfaz)"]:::app
  mem["InMemoryOrderRepository"]:::infra -.->|implementa| port
  jpa["JpaOrderRepository"]:::infra -.->|implementa| port
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
```

Fíjate en la dirección de las flechas: los adaptadores (azul) apuntan **hacia** el puerto, que pertenece a la aplicación (verde). La aplicación no conoce a nadie de fuera: son ellos quienes se adaptan a ella. A eso se le llama **inversión de dependencias**.

::: tip Si vienes de TypeScript
Es como una `interface OrderRepository` (o una `abstract class` usada como *token* de inyección en Angular) de la que dependen tus servicios, mientras que las clases concretas (`HttpOrderRepository`, `InMemoryOrderRepository`…) la implementan. El servicio pide el contrato y el contenedor le entrega la implementación que toque.
:::

## El puerto: `OrderRepository`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/port/OrderRepository.java#L9-L15{9,11,13,15}

### Línea a línea

- **L9** — `public interface OrderRepository`: una **interfaz** es un contrato: solo declara qué métodos existen, sin cuerpo. Las clases que la cumplen lo declaran con `implements`. Los métodos de una interfaz son públicos automáticamente.
- **L11** — `void save(Order order);`: guarda un pedido. No distingue entre "crear" y "actualizar": guardar un pedido nuevo o uno modificado se hace igual.
- **L13** — `Optional<Order> findById(UUID id);`: busca un pedido por su identificador. Devuelve un **`Optional`**: una caja que puede contener un pedido o estar vacía, y que **obliga a quien llama a decidir** qué hacer si no existe.
- **L15** — `List<Order> findAll();`: devuelve todos los pedidos.

### `Optional`: la alternativa a devolver `null`

En TypeScript escribirías `Order | undefined`. En Java, devolver `null` sería válido pero peligroso: el compilador no obliga a comprobarlo y acabas con un `NullPointerException` lejos del origen. `Optional<T>` lo hace explícito en el tipo.

| Operación | Qué hace | Dónde la verás |
|---|---|---|
| `Optional.of(x)` | Una caja con `x` (que no puede ser nulo) | En los tests |
| `Optional.empty()` | Una caja vacía | En los tests |
| `Optional.ofNullable(x)` | Caja con `x`, o vacía si `x` es `null` | En el repositorio en memoria |
| `.orElseThrow(() -> error)` | Dame el valor o lanza este error | En los casos de uso |

## El error "no existe": `OrderNotFoundException`

<<< @/../backend/src/main/java/com/plainconcepts/orders/application/OrderNotFoundException.java#L5-L10{5,7,8}

- **L5** — `extends RuntimeException`: igual que `DomainException`, es una excepción *no comprobada*, que no obliga a `try/catch` en cada firma.
- **L7** — El constructor recibe el `UUID` del pedido que no se encontró.
- **L8** — `super("order not found: " + id)` construye el mensaje a partir del identificador, así el error siempre dice **qué** pedido faltaba.

Vive en `application` y no en `domain` porque "no encontrado" no es una regla del pedido: es un resultado posible de **buscarlo** en el repositorio. Más adelante, la capa web lo traducirá a una respuesta HTTP 404.

## ¿Por qué así?

### El puerto está en `application`, no en `infrastructure`

Quien **define** el contrato es quien lo **necesita**: la aplicación. La infraestructura se adapta a él. Si la interfaz estuviera junto a sus implementaciones, la aplicación tendría que importar de `infrastructure`, y las dependencias apuntarían hacia fuera, justo al revés de lo que queremos.

::: info Una variante habitual
El DDD clásico pone la interfaz del repositorio en la capa `domain`, y el estilo hexagonal la pone en `application`, como aquí. Ambas son válidas; lo que importa es que la dependencia apunte hacia dentro. Es una convención de equipo: conviene preguntar cuál se usa.
:::

### El puerto habla el idioma del dominio

Fíjate en que `OrderRepository` solo menciona `Order`, `UUID` y `Optional`. No hay `ResultSet`, ni `EntityManager`, ni nada de bases de datos. Si el puerto filtrara detalles de la tecnología, dejaría de ser reemplazable.

## Para comprobar lo que has entendido

::: details 1. ¿Por qué el caso de uso depende de la interfaz y no de `JpaOrderRepository`?
Para poder cambiar de tecnología (memoria, JPA, Postgres) sin tocarlo, y para poder probarlo con un repositorio falso, sin base de datos.
:::

::: details 2. ¿Qué ventaja tiene `Optional<Order>` frente a devolver `null`?
Que el "puede no existir" queda **escrito en el tipo** y obliga a quien llama a decidir qué hacer. Con `null`, es fácil olvidarse y acabar con un `NullPointerException`.
:::

::: details 3. ¿Por qué la interfaz `OrderRepository` está en `application` y no en `infrastructure`?
Porque la define quien la necesita. Si estuviera en `infrastructure`, la aplicación tendría que depender de esa capa, y las dependencias apuntarían hacia fuera.
:::
