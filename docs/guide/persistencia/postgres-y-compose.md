# PostgreSQL y `docker-compose.yml`

> **Objetivo de esta página:** levantar una base de datos PostgreSQL local con Docker, conectarle la aplicación con el perfil `postgres` y comprobar con datos reales que los pedidos sobreviven a reiniciar la aplicación.

## Qué es Docker Compose

Hasta ahora la aplicación guardaba los pedidos en memoria o en una H2 que muere con ella. Para tener persistencia de verdad hace falta una base de datos **que siga viva cuando la aplicación se apaga**. Instalar PostgreSQL a mano es engorroso; con **Docker** se arranca en un contenedor, y con **Docker Compose** esa configuración se escribe en un fichero para que sea repetible.

::: tip Si vienes de TypeScript
Es como un `package.json` con los scripts y las dependencias de infraestructura: en vez de explicar en un README "instala Postgres 16, crea la base de datos `orders`, un usuario…", lo dejas escrito en un fichero y se ejecuta con un comando.
:::

## El fichero, línea a línea

<<< @/../docker-compose.yml#L4-L20{4,5,6,7,9,10,11,13,15,17,18,19,20}

- **L4** — `services:`: la clave que lista los contenedores que Compose debe gestionar. Aquí empezó siendo uno solo; en el [capítulo 9](../integracion/compose) se añaden tres más.
- **L5** — `postgres:`: el nombre de nuestro servicio.
- **L6** — `image: postgres:16-alpine`: la imagen oficial de PostgreSQL versión 16, en su variante *alpine* (basada en una distribución mínima de Linux, mucho más pequeña).
- **L7** — `container_name: orders-postgres`: un nombre fijo para el contenedor. Sin él, Compose inventaría uno; así podemos escribir `docker exec orders-postgres ...`.
- **L8-L11** — `environment`: variables de entorno que la imagen de Postgres lee **al inicializarse**. `POSTGRES_DB` crea la base de datos `orders` (L9); `POSTGRES_USER` y `POSTGRES_PASSWORD` crean el usuario y su contraseña (L10-L11). Solo se aplican la **primera vez**, con el almacén de datos vacío.
- **L12-L13** — `ports: - "5432:5432"`: publica el puerto del contenedor en tu máquina, con la forma `puerto-de-tu-máquina:puerto-del-contenedor`. Gracias a ello, la aplicación se conecta a `localhost:5432`. Va entre comillas a propósito: YAML podría interpretar `a:b` como un número en base 60.
- **L14-L15** — `volumes: - orders-data:/var/lib/postgresql/data`: monta el **volumen** `orders-data` en la carpeta donde Postgres guarda sus datos. Es lo que hace que **los datos sobrevivan** aunque borres el contenedor.
- **L16-L20** — `healthcheck`: cómo saber si el servicio está **sano**. Cada 5 segundos (L18) se ejecuta dentro del contenedor `pg_isready -U orders -d orders` (L17), un comando que dice si Postgres acepta conexiones; si tarda más de 3 segundos (L19) cuenta como fallo, y tras 10 fallos seguidos (L20) se declara no sano. Permite que `docker compose up --wait` espere hasta que la base de datos esté lista.

<<< @/../docker-compose.yml#L51-L52{51,52}

- **L51-L52** — El `volumes:` de nivel superior (al final del fichero) **declara** el volumen con nombre `orders-data` que se usó en L15.

## Conectar la aplicación

La conexión está en `application-postgres.properties` (la vimos en la página de configuración): URL `jdbc:postgresql://localhost:5432/orders`, usuario `orders` y contraseña `orders`, los mismos valores que declara el compose. Con el grupo de perfiles `postgres → jpa`, activar uno solo basta.

## Probarlo de punta a punta

Desde la raíz del repositorio:

```bash
docker compose up -d --wait
```

```text
 Container orders-postgres  Waiting
 Container orders-postgres  Healthy
```

`--wait` espera al `healthcheck` de la L16-L20: la salida termina cuando el contenedor está `Healthy`. Después, desde `backend/`:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

En el arranque, Spring confirma los perfiles activos: `following 2 profiles are active: "postgres", "jpa"`. Una vez arrancada, se crea un pedido con dos líneas y se confirma (como en la página de requisitos). Y ahora se mira **directamente la base de datos**:

```bash
docker exec orders-postgres psql -U orders -d orders -c 'select id, currency, status from orders'
```

```text
                  id                  | currency |  status
--------------------------------------+----------+-----------
 758fda9f-1276-4457-9ea5-8ba3b99981f8 | EUR      | CONFIRMED
(1 row)
```

```bash
docker exec orders-postgres psql -U orders -d orders -c 'select id, order_id, position, product_id, quantity, unit_price from order_lines order by position'
```

```text
 id |               order_id               | position | product_id | quantity | unit_price
----+--------------------------------------+----------+------------+----------+------------
  4 | 758fda9f-1276-4457-9ea5-8ba3b99981f8 |        0 | SKU-1      |        2 |       9.99
  5 | 758fda9f-1276-4457-9ea5-8ba3b99981f8 |        1 | SKU-2      |        1 |       5.00
(2 rows)
```

Es la salida real de esa ejecución. Fíjate en tres cosas:

- Los datos son los de la API: un pedido `CONFIRMED` y dos líneas con su `position` (0 y 1), que conserva el orden.
- Los **identificadores de las líneas son 4 y 5**, no 1 y 2, por lo que explicamos en la página del adaptador: cada guardado reemplaza las líneas.
- La estructura de las tablas es la que vimos en la página de entidades.

### Los datos sobreviven al reinicio

La prueba que justifica todo esto: se crea y confirma un pedido, se **para la aplicación**, se vuelve a arrancar y se consulta por su `id`. En la ejecución real, tras reiniciar, la API devolvió el pedido con estado `CONFIRMED`, total 19,98 € y su línea. Con el perfil `memory` se habría perdido todo.

## Parar y limpiar

```bash
docker compose down -v
```

```text
 Volume java-py-angular_orders-data  Removed
 Network java-py-angular_default  Removed
```

`down` para y elimina el contenedor; la opción **`-v`** elimina además el **volumen**, es decir, **borra los datos**. Sin `-v`, el volumen permanece y la próxima vez que levantes Postgres los pedidos seguirán ahí.

## Tres formas de ejecutar la aplicación

| Cómo | Perfiles | Adaptador | Datos |
|---|---|---|---|
| `./mvnw spring-boot:run` | `memory` (por defecto) | `InMemoryOrderRepository` | Se pierden al parar |
| Con el perfil `jpa` | `jpa` | `JpaOrderRepository` | En una H2 en memoria: se pierden al parar |
| Con el perfil `postgres` | `postgres` + `jpa` | `JpaOrderRepository` | En PostgreSQL: **persisten** |

## Cuidado con…

::: warning `ddl-auto=update` y las migraciones
En `application-postgres.properties`, `ddl-auto=update` deja que Hibernate cree y modifique las tablas solo. Es cómodo para aprender, pero no deja historial ni se puede revertir. Un sistema real usa **migraciones** versionadas (Flyway o Liquibase), de forma que cada cambio del esquema es un fichero revisable.
:::

::: danger Credenciales y puertos
`orders`/`orders` son credenciales **solo para desarrollo local**. En un entorno real las contraseñas nunca van en un fichero versionado. Y el puerto `5432` debe estar libre: si ya tienes un PostgreSQL local, el contenedor no podrá publicarlo.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Qué diferencia hay entre `docker compose down` y `docker compose down -v`?
`down` elimina el contenedor, pero conserva el **volumen** y, con él, los datos. `down -v` borra también el volumen, y por tanto la base de datos.
:::

::: details 2. ¿Para qué sirve el `healthcheck`?
Para saber si el servicio está realmente listo (aquí, si Postgres acepta conexiones), no solo arrancado. Permite que `docker compose up --wait` espere hasta que la base de datos esté sana.
:::

::: details 3. ¿Por qué el puerto está entre comillas (`"5432:5432"`)?
Porque YAML puede interpretar `5432:5432` como un número en base 60. Con comillas es una cadena, que es lo que espera Compose.
:::

::: details 4. Cambias `POSTGRES_PASSWORD` en el compose y vuelves a levantar el contenedor, pero la contraseña antigua sigue funcionando. ¿Por qué?
Porque las variables `POSTGRES_*` solo se aplican cuando el almacén de datos está **vacío**, la primera vez. Como el volumen conserva los datos de antes, el usuario ya existe con su contraseña original. Habría que borrar el volumen con `down -v`.
:::
