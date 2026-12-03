# Qué construimos

> **Objetivo de esta página:** entender qué hace el proyecto y cómo está organizado, antes de leer una sola línea de código.

Imagina una tienda online. Alguien **crea un pedido**, le **añade productos**, lo **confirma** y, más tarde, se **envía**… o se **cancela**. Eso es *Order Manager*: una API REST que gestiona pedidos.

Es un proyecto pequeño a propósito. Cabe en la cabeza, pero esconde problemas reales de cualquier backend: reglas de negocio que no se pueden romper, dinero (que no se calcula con decimales normales), una máquina de estados y persistencia en base de datos.

## Qué hace

| Método | Ruta | Qué hace |
|---|---|---|
| `POST` | `/orders` | Crea un pedido vacío (responde `201 Created`) |
| `GET` | `/orders` | Lista todos los pedidos |
| `GET` | `/orders/{id}` | Devuelve un pedido con sus líneas y su total |
| `POST` | `/orders/{id}/lines` | Añade una línea (producto, cantidad, precio) |
| `POST` | `/orders/{id}/confirm` | Confirma el pedido |
| `POST` | `/orders/{id}/cancel` | Cancela el pedido |
| `GET` | `/orders/{id}/risk` | Pregunta a un servicio Python el riesgo del pedido (`LOW`, `MEDIUM`, `HIGH`) |

::: info Un detalle honesto
El dominio también sabe **enviar** un pedido (`ship()`), pero todavía no hay ningún endpoint que lo use. Lo verás cuando lleguemos al código: es un buen ejemplo de que el dominio puede ir por delante de la API.
:::

## Las reglas de negocio (el corazón)

Todo el proyecto gira en torno a estas reglas, y todas viven en el **dominio**:

- Un pedido tiene **una sola moneda**: todas sus líneas deben estar en ella.
- Un pedido admite **como máximo 20 líneas**.
- **No se repite** un producto en el mismo pedido.
- Solo se puede **editar** (añadir o quitar líneas) mientras está en `CREATED`.
- **No se puede confirmar** un pedido vacío.
- Los estados siguen un camino fijo:

```mermaid
stateDiagram-v2
  [*] --> CREATED
  CREATED --> CONFIRMED: confirm()
  CREATED --> CANCELLED: cancel()
  CONFIRMED --> SHIPPED: ship()
  CONFIRMED --> CANCELLED: cancel()
  SHIPPED --> [*]
  CANCELLED --> [*]
```

`SHIPPED` y `CANCELLED` son **estados finales**: de ahí no se sale.

## Con qué lo construimos

| Pieza | Para qué |
|---|---|
| **Java 21** | El lenguaje |
| **Spring Boot 4.1** | El framework: servidor web, inyección de dependencias, configuración |
| **Maven** (con *wrapper*) | Compilar, ejecutar tests y gestionar dependencias (el `package.json` de Java) |
| **JUnit, AssertJ, Mockito** | Tests, aserciones legibles y dobles de prueba |
| **JPA + H2 / PostgreSQL** | Persistencia: H2 en memoria para desarrollo, Postgres para "de verdad" |
| **Testcontainers** | Levantar un Postgres real dentro de los tests |
| **FastAPI + pytest** | El servicio Python de riesgo y sus tests |
| **Angular 22 + Vitest** | El frontend y sus tests |
| **JaCoCo** | Medir qué parte del código ejecutan los tests |
| **springdoc** | Documentación OpenAPI y Swagger UI automática |

## La idea central: tres capas

Si te quedas con una sola idea de esta guía, que sea esta. El código se reparte en tres capas y **las dependencias solo apuntan hacia dentro**:

```mermaid
flowchart TB
  web["web<br/>controller y DTOs"]:::infra
  uc["casos de uso<br/>CreateOrder, ConfirmOrder…"]:::app
  port["OrderRepository<br/>(puerto)"]:::app
  order["domain<br/>Order, Money, OrderStatus…"]:::dom
  jpa["adaptador JPA"]:::infra
  mem["adaptador en memoria"]:::infra
  web --> uc
  uc --> order
  uc --> port
  jpa -.->|implementa| port
  mem -.->|implementa| port
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef dom fill:#b45309,stroke:#92400e,color:#fff
```

En el diagrama, **azul** es `infrastructure`, **verde** es `application` y **naranja** es `domain`. Las flechas continuas son "usa a" y las punteadas, "implementa". Fíjate en que **ninguna flecha sale del dominio**, y en que los adaptadores (JPA y memoria) apuntan al *puerto*, no al revés.

| Capa | Qué contiene | Qué sabe de las demás |
|---|---|---|
| `domain` | Las reglas de negocio puras | **Nada.** Ni Spring, ni HTTP, ni base de datos |
| `application` | Los casos de uso ("crear pedido", "confirmar pedido") y el *puerto* `OrderRepository` | Solo del dominio |
| `infrastructure` | Todo lo que toca el mundo exterior: HTTP, JPA, configuración | Conoce a las demás, y las conecta |

::: tip Si vienes de TypeScript
Piensa en el `domain` como una **librería TypeScript pura**, sin un solo `import` de Angular, Express o NestJS. Los casos de uso serían tus servicios, y `infrastructure` sería tu controlador HTTP y tu acceso a datos. La disciplina es la misma que mantener la lógica de negocio fuera de los componentes de Angular.
:::

¿Para qué tanto orden? Por dos ganancias muy concretas, que comprobaremos más adelante con código real:

1. **Cambiar la base de datos sin tocar las reglas.** Pasar de memoria a JPA y a Postgres no modificó ningún caso de uso, ni el controller.
2. **Probar las reglas sin arrancar nada.** Los tests del dominio se ejecutan en milisegundos, sin Spring ni base de datos.

## Cómo lo construimos: TDD

La mayoría de las clases nacieron con **TDD** (*Test-Driven Development*): primero se escribe un test que falla (rojo), luego el código mínimo para que pase (verde) y por último se limpia. Lo verás repetido en cada capítulo, y es la razón de que el proyecto tenga 107 tests en Java y 18 en Python.

## Qué vas a ver en esta guía

Seguimos el orden en que se construyó el proyecto:

0. **Introducción** (estás aquí).
1. [**El proyecto**](/guide/proyecto/estructura): carpetas, `pom.xml` y configuración.
2. [**Dominio con TDD**](/guide/dominio/tdd-en-la-practica): `Money`, `OrderLine`, `OrderStatus`, `Order`.
3. [**Casos de uso**](/guide/casos-de-uso/puertos-y-adaptadores): puertos, adaptadores y Mockito.
4. [**API REST**](/guide/api/dtos-y-mapper): controller, DTOs, validación y errores.
5. [**Persistencia**](/guide/persistencia/entidades-jpa): JPA, el problema N+1, Postgres y Testcontainers.
6. [**Refactor de paquetes**](/guide/refactor/paquetes): cómo se reorganizó el proyecto sin romperlo.
7. [**Servicio Python**](/guide/servicio-python/risk-service): un servicio FastAPI y el cliente Java que lo llama.
8. [**Frontend Angular**](/guide/angular/proyecto-y-api): lista, detalle, formulario reactivo y sus tests.
9. [**Integración**](/guide/integracion/contrato): el contrato OpenAPI compartido y Docker Compose con los cuatro servicios.
10. [**CI/CD**](/guide/ci/github-actions): el workflow de GitHub Actions, línea a línea.
11. **Apéndices:** el [glosario](/guide/apendices/glosario), los [incidentes y lecciones](/guide/apendices/incidentes) y las [preguntas de repaso](/guide/apendices/preguntas-de-repaso).

## Para comprobar lo que has entendido

::: details 1. ¿Qué capa **no** puede depender de Spring ni de la base de datos?
El **dominio**. Contiene solo las reglas de negocio y no importa nada de Spring, HTTP ni JPA. En este proyecto la capa `application` tampoco lleva anotaciones de Spring.
:::

::: details 2. ¿Por qué las flechas apuntan "hacia dentro"?
Porque lo importante (las reglas) no debe depender de lo que cambia a menudo (el framework web, la base de datos). Así el dominio sobrevive si cambias de tecnología, y se puede probar sin ella.
:::

::: details 3. ¿Se puede enviar un pedido que está en `CREATED`?
No. Desde `CREATED` solo se puede ir a `CONFIRMED` o a `CANCELLED`. Para llegar a `SHIPPED` hay que pasar antes por `CONFIRMED`.
:::
