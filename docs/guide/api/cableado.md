# El cableado: `OrdersConfig`

> **Objetivo de esta página:** entender cómo Spring construye y conecta los objetos (el *contenedor de inyección de dependencias*), y leer `OrdersConfig`, la única clase que decide qué adaptador usa cada puerto.

## El problema: ¿quién crea los objetos?

Hasta ahora, cada clase **recibe** sus dependencias por constructor: `ConfirmOrder` recibe un `OrderRepository`, `OrderController` recibe los casos de uso. Pero alguien tiene que escribir `new ConfirmOrder(new InMemoryOrderRepository())` en algún sitio, y en el orden correcto.

Spring hace ese trabajo con un **contenedor de inyección de dependencias**: un registro de objetos, llamados **beans**, que Spring crea y conecta por ti. Tú le explicas **qué objetos existen y de qué dependen**, y él resuelve el resto.

::: tip Si vienes de Angular
Es el sistema de inyección de dependencias de Angular: los `providers` de un módulo le dicen al inyector qué clases puede crear, y los constructores piden lo que necesitan por tipo. Aquí, `OrdersConfig` hace de lista de `providers`.
:::

```mermaid
flowchart TB
  ctrl["OrderController"]:::infra --> cu["CreateOrder · AddLineToOrder · ConfirmOrder<br/>CancelOrder · GetOrder · ListOrders"]:::app
  cu --> repo["OrderRepository"]:::app
  mem["InMemoryOrderRepository<br/>perfil memory"]:::infra -.->|implementa| repo
  jpa["JpaOrderRepository<br/>perfil jpa"]:::infra -.->|implementa| repo
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
```

En el diagrama, `OrdersConfig` es quien conecta todo: crea los casos de uso y elige **cuál** de los dos repositorios hay detrás del puerto, según el perfil activo.

## `OrdersConfig`

Se le llama **composition root** ("raíz de composición"): el único lugar del programa que conoce a la vez los casos de uso y los adaptadores concretos. Todo lo demás solo conoce interfaces.

### La clase y los dos repositorios

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/config/OrdersConfig.java#L28-L41{28,29,31,32,33,34,37,38,39,40}

#### Línea a línea

- **L28** — `@Configuration`: esta clase **define beans**. Spring la lee al arrancar y ejecuta sus métodos `@Bean`.
- **L29** — `public class OrdersConfig`: una clase normal.
- **L31** — `@Bean`: este método **fabrica un objeto que Spring debe registrar y gestionar**. El nombre del método (`inMemoryOrderRepository`) es el nombre del bean.
- **L32** — `@Profile("memory")`: este bean **solo existe si el perfil `memory` está activo**. Es el interruptor que explicamos en la página de configuración.
- **L33** — `OrderRepository inMemoryOrderRepository()`: el tipo de retorno es la **interfaz** (el puerto), no la clase concreta. Así, cualquiera que pida un `OrderRepository` recibirá este objeto.
- **L34** — Lo que fabrica: `new InMemoryOrderRepository()`.
- **L37-L38** — El mismo patrón para el perfil `jpa`: otro bean de tipo `OrderRepository`, activo solo con ese perfil.
- **L39** — Este método recibe un **parámetro**: `SpringDataOrderRepository jpa`. Es una dependencia: Spring la busca entre sus beans y se la pasa al método. (Este objeto lo genera Spring Data, lo verás en el capítulo de persistencia.)
- **L40** — Construye el adaptador JPA con esa dependencia.

Con un solo perfil activo, **solo existe uno** de los dos beans `OrderRepository`. Si estuvieran los dos activos, Spring tendría dos candidatos para el mismo tipo y no sabría cuál elegir: la aplicación fallaría al arrancar.

### Los seis casos de uso

<<< @/../backend/src/main/java/com/plainconcepts/orders/infrastructure/config/OrdersConfig.java#L43-L71{43,44,45,48,49,50,53,54,55,58,59,60,63,64,65,68,69,70}

Seis métodos idénticos en estructura (la épica 7 añade dos más al final del fichero: el cliente Python y el séptimo caso de uso; los verás en el [capítulo 7](../servicio-python/cliente-java)). Cada uno:

- **L43-L45** — `createOrder`: `@Bean` + el método recibe `OrderRepository repository` y devuelve `new CreateOrder(repository)`. El parámetro es lo que Spring **inyecta**: busca un bean de tipo `OrderRepository` (el de memoria o el de JPA, según el perfil) y se lo pasa.
- **L48-L50** — `addLineToOrder`: igual, con `AddLineToOrder`.
- **L53-L55** — `confirmOrder`: igual, con `ConfirmOrder`.
- **L58-L60** — `cancelOrder`: igual, con `CancelOrder`.
- **L63-L65** — `getOrder`: igual, con `GetOrder`.
- **L68-L70** — `listOrders`: igual, con `ListOrders`.

Los casos de uso no saben qué repositorio tienen detrás. Aquí es donde se decide.

## Cómo construye Spring el controller

Al arrancar, esto es lo que ocurre, en orden:

1. Spring ve que `OrderController` necesita sus casos de uso.
2. Busca cómo fabricar un `CreateOrder`: encuentra el método `createOrder` de `OrdersConfig`.
3. Ese método pide un `OrderRepository`. Spring busca el bean de ese tipo: encuentra el del perfil activo.
4. Fabrica el repositorio, luego los casos de uso (cada uno con ese mismo repositorio) y por último el controller.

Spring resuelve el grafo completo en el orden necesario. Nadie escribe `new` para conectarlos.

## ¿Por qué así?

### Por qué los casos de uso se registran aquí y no con `@Service`

La forma más habitual en Spring es anotar cada clase con `@Service`. Aquí lo evitamos a propósito: **la capa `application` no lleva ninguna anotación de Spring**, y `OrdersConfig` los registra desde fuera. Así esa capa podría usarse sin Spring, y sabes que todo el cableado vive en un solo fichero. Es una decisión de pureza, y en muchos proyectos reales se usa `@Service` directamente: es una discusión legítima para llevar al equipo.

### Cambiar de adaptador es tocar un solo sitio

Añadir un nuevo adaptador (otra base de datos, un servicio externo) significa añadir un método `@Bean` con su `@Profile`. Ningún caso de uso ni el controller cambian. Es la promesa de la arquitectura de puertos y adaptadores, cumplida.

::: warning Si falta un bean, la aplicación no arranca
Si olvidas registrar un caso de uso, Spring no puede construir el controller y falla **al arrancar**, no cuando llega una petición. En la página de tests lo comprobamos quitando el bean de `ListOrders`: la aplicación no arranca y los tests que levantan el contexto fallan.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Qué es un *bean*?
Un objeto cuyo ciclo de vida gestiona Spring: él lo crea, lo conserva y se lo entrega a quien lo pide. Se declara con un método `@Bean` o con anotaciones como `@Service`.
:::

::: details 2. Si no hay ningún perfil activo, ¿qué `OrderRepository` se crea?
El de memoria: `application.properties` define `spring.profiles.default=memory`, y el bean `inMemoryOrderRepository` está marcado con `@Profile("memory")`.
:::

::: details 3. ¿Por qué el método `createOrder` recibe un `OrderRepository` como parámetro?
Porque `CreateOrder` lo necesita. Spring ve ese parámetro, busca un bean de ese tipo y se lo pasa. Así los casos de uso nunca crean su propio repositorio.
:::

::: details 4. ¿Qué pasaría si estuvieran activos a la vez los perfiles `memory` y `jpa`?
Habría dos beans de tipo `OrderRepository`. Spring no sabría cuál inyectar y la aplicación fallaría al arrancar.
:::
