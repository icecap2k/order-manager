# Configuración y perfiles

> **Objetivo de esta página:** entender los dos ficheros `application*.properties` y, sobre todo, el concepto de **perfil**, que es lo que nos permite cambiar de adaptador (memoria, JPA, Postgres) sin tocar el código.

## El concepto: un perfil es un interruptor con nombre

Un **perfil** (*profile*) es una etiqueta que activas al arrancar la aplicación. Con ella puedes:

- Cargar un fichero de configuración extra (`application-<perfil>.properties`).
- Activar o desactivar partes del código (las clases o `@Bean` marcados con `@Profile("<perfil>")`).

Si vienes de Angular, es parecido a los *environments* (`environment.ts` y `environment.prod.ts`), con la diferencia de que además puede encender y apagar **componentes enteros**, no solo cambiar valores.

## `application.properties`: la configuración base

Se carga siempre.

<<< @/../backend/src/main/resources/application.properties#L1-L7{3,7}

### Línea a línea

- **L1** — `spring.application.name=orders`: el nombre de la aplicación. Aparece en los logs y en herramientas de monitorización.
- **L2** — Un comentario (empiezan por `#`) que recuerda para qué sirve la línea siguiente.
- **L3** — `spring.profiles.default=memory`: el perfil que se activa **si no se activa ninguno**. Así, un simple `./mvnw spring-boot:run` usa el repositorio en memoria.
- **L4** — Línea en blanco: solo separa visualmente.
- **L5** — `springdoc.swagger-ui.path=/swagger-ui`: la URL donde se sirve la Swagger UI. Sin esta línea sería `/swagger-ui.html`.
- **L6** — Otro comentario.
- **L7** — `spring.profiles.group.postgres=jpa`: un **grupo de perfiles**. Significa "al activar `postgres`, activa también `jpa`". Así basta un solo interruptor para tener a la vez el adaptador de JPA y la conexión a Postgres.

::: warning `default` no es lo mismo que `active`
`spring.profiles.default` solo se aplica cuando **no hay ningún perfil activo**. En cuanto activas uno (`spring.profiles.active=jpa`), el `default` se ignora por completo. Es una confusión muy habitual.
:::

## `application-postgres.properties`: solo con el perfil `postgres`

El nombre importa: `application-` + nombre del perfil. Spring lo carga **únicamente** cuando ese perfil está activo, y sus valores pisan a los del fichero base.

<<< @/../backend/src/main/resources/application-postgres.properties#L1-L6{2,3,4,6}

### Línea a línea

- **L1** — Comentario: estos valores coinciden con el `docker-compose.yml` de la raíz, y se pueden sobrescribir con variables de entorno `SPRING_DATASOURCE_*`.
- **L2** — `spring.datasource.url`: la dirección de la base de datos en formato JDBC: `jdbc:postgresql://<máquina>:<puerto>/<base>`. Aquí, Postgres en tu propia máquina, puerto 5432, base de datos `orders`.
- **L3** — `spring.datasource.username`: el usuario.
- **L4** — `spring.datasource.password`: la contraseña.
- **L5** — Comentario sobre la línea siguiente.
- **L6** — `spring.jpa.hibernate.ddl-auto=update`: le dice a Hibernate qué hacer con las **tablas** al arrancar.

| Valor de `ddl-auto` | Qué hace Hibernate |
|---|---|
| `none` | No toca el esquema |
| `validate` | Comprueba que las tablas coinciden con las entidades y falla si no |
| `update` | Crea o modifica tablas para que encajen (el que usamos aquí) |
| `create` | Borra y recrea el esquema al arrancar |
| `create-drop` | Como `create`, y además lo borra al cerrar |

::: danger Contraseñas en el repositorio
`orders`/`orders` es una credencial **solo para desarrollo local**: es la que crea `docker-compose.yml` en tu máquina. Una contraseña real nunca debe estar en un fichero versionado: se pasa por variable de entorno o con un gestor de secretos.
:::

::: warning `update` vale para aprender, no para producción
Dejar que Hibernate modifique el esquema por su cuenta es cómodo, pero no queda registro de qué cambió ni se puede revertir. Un sistema real usa **migraciones** versionadas (Flyway o Liquibase). Es un buen tema para plantear en el equipo.
:::

## Qué ocurre según el perfil

| Cómo arrancas | Perfiles activos | Qué repositorio usa | Base de datos |
|---|---|---|---|
| `./mvnw spring-boot:run` | `memory` (por defecto) | `InMemoryOrderRepository` | Ninguna (un mapa en memoria) |
| con perfil `jpa` | `jpa` | `JpaOrderRepository` | H2 en memoria (la autoconfigura Spring Boot) |
| con perfil `postgres` | `postgres` + `jpa` (por el grupo) | `JpaOrderRepository` | PostgreSQL |

Para activar un perfil hay tres formas equivalentes:

| Forma | Ejemplo |
|---|---|
| Al ejecutar con Maven | `./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres` |
| Variable de entorno | `SPRING_PROFILES_ACTIVE=postgres` |
| Propiedad en un fichero | `spring.profiles.active=postgres` |

::: tip Cada valor se puede sobrescribir desde fuera
Spring lee la configuración de varias fuentes y gana la más "externa": primero la línea de comandos, luego las variables de entorno y por último los ficheros. Por eso `SPRING_DATASOURCE_URL=...` pisa lo que diga `application-postgres.properties`.
:::

Dónde se usan estos perfiles en el código (la anotación `@Profile`) lo verás en el capítulo de la API, cuando lleguemos a `OrdersConfig`.

## Para comprobar lo que has entendido

::: details 1. Arrancas con `--spring.profiles.active=jpa` (sin `postgres`). ¿Qué base de datos se usa?
H2 en memoria. El perfil `jpa` activa el adaptador JPA, pero no se carga `application-postgres.properties`, así que no hay URL de datasource y Spring Boot autoconfigura la H2 que encuentra en el classpath.
:::

::: details 2. Arrancas con `--spring.profiles.active=postgres`. ¿Qué perfiles hay activos?
Dos: `postgres` y `jpa`. El grupo declarado en la línea 7 de `application.properties` añade `jpa` automáticamente. El `default=memory` se ignora, porque ya hay un perfil activo.
:::

::: details 3. ¿Por qué `ddl-auto=update` es cómodo pero arriesgado?
Porque Hibernate modifica el esquema de la base de datos por su cuenta, sin dejar un historial de cambios revisable ni forma de revertirlos. En un sistema real se usan migraciones versionadas.
:::
