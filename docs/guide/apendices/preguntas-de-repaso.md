# Preguntas de repaso

> **Para qué sirve esta página:** un examen final, por capítulos. Son preguntas **de conjunto**: no se contestan con una frase de una sola página, sino conectando varias. Intenta responderlas **antes** de abrir la respuesta.

Una parte de ellas son las mismas que se trabajaron mientras se construía el proyecto, con sus respuestas. Otra parte son nuevas, para unir los capítulos.

::: tip Cómo usarla
Tapa la respuesta, contesta con tus palabras (mejor por escrito) y compara. Si dudas en alguna, vuelve a la página que se indica: es mejor releer ese trozo que memorizar la respuesta.
:::

## Capítulos 1 y 2: el proyecto y el dominio

::: details 1. Arrancas con `--spring.profiles.active=postgres`. ¿Qué perfiles hay activos y por qué?
Dos: `postgres` y `jpa`. El grupo declarado en `application.properties` (`spring.profiles.group.postgres=jpa`) añade `jpa` automáticamente. El `default=memory` se ignora, porque `default` solo se aplica cuando **no hay ningún perfil activo**. *(Configuración y perfiles)*
:::

::: details 2. ¿Por qué `./mvnw test` no avisa de que la cobertura es baja pero `./mvnw verify` sí?
Porque la comprobación de JaCoCo está atada a la fase `verify`, y `test` termina antes. El informe se genera en `test`, pero la regla del 90 % solo se aplica en `verify`. *(pom.xml, JaCoCo)*
:::

::: details 3. ¿Por qué `Money` normaliza el importe a dos decimales en el constructor?
Porque `BigDecimal.equals` compara también la escala: `1.0` y `1.00` no son iguales. Como el `equals` del `record` usa el de `BigDecimal`, sin normalizar dos `Money` iguales de verdad no lo serían. *(Money)*
:::

::: details 4. Añades un quinto estado a `OrderStatus` y no tocas `canTransitionTo`. ¿Qué pasa?
No compila: el `switch` no tiene `default`, así que el compilador exige cubrir todas las constantes del enum. Es una red de seguridad deliberada. *(OrderStatus)*
:::

::: details 5. ¿Por qué `Order.restore` añade las líneas **antes** de asignar el estado?
Porque `addLine` exige que el pedido sea editable (`CREATED`). Si el estado se asignara primero, un pedido `SHIPPED` rechazaría las líneas y no se podría reconstruir. *(Order y DomainException)*
:::

::: details 6. ¿En qué se diferencian `IllegalArgumentException` y `DomainException`, y qué código HTTP acaba teniendo cada una?
La primera indica un **dato mal formado** (un importe negativo): acaba en **400**. La segunda, una **operación no permitida en el estado actual** (confirmar un pedido vacío): acaba en **409**. *(Order y DomainException; Validación y errores)*
:::

::: details 7. Un test pasa a la primera. ¿Qué haces antes de fiarte de él?
Romper el código a propósito y comprobar que el test falla. Un test que nunca has visto fallar no demuestra que compruebe algo. *(Tests del dominio)*
:::

## Capítulo 3: casos de uso y puertos

::: details 1. ¿Qué ventaja tiene que `CreateOrder` reciba un `OrderRepository` por el constructor en vez de crear un `InMemoryOrderRepository`?
Que no está atado a ninguna tecnología: da igual si detrás hay memoria, JPA o Postgres, mientras cumpla la interfaz. Y además se puede sustituir por un mock en los tests, sin base de datos. *(Casos de uso, Mockito)*
:::

::: details 2. ¿Dónde está la interfaz `OrderRepository` y dónde sus implementaciones? ¿Por qué no están juntas?
La interfaz (el puerto) está en `application/port`; las implementaciones (los adaptadores) en `infrastructure`. Quien **define** el contrato es quien lo **necesita** (la aplicación). Si estuvieran juntas, la aplicación tendría que importar de `infrastructure` y las dependencias apuntarían hacia fuera. *(Puertos y adaptadores)*
:::

::: details 3. ¿Qué comprueba y por qué importa `verify(repository, never()).save(any())` en `domainRuleViolationPropagatesAndNothingIsSaved`?
Comprueba que, si el dominio rechaza la operación, **no se guardó nada**. Importa porque, si alguien moviera `save` antes de `confirm()`, el test del camino feliz seguiría en verde y solo este lo detectaría. *(Mockito)*
:::

::: details 4. ¿Dónde está probada la regla "no se confirma un pedido vacío" y por qué no en los tests de los casos de uso?
En `OrderTest` (dominio). Es una regla de negocio y vive donde vive la regla: probarla una sola vez ahí es mejor que repetirla en cada sitio que la usa. Los casos de uso solo orquestan. *(Tests del dominio, Mockito)*
:::

::: details 5. ¿Por qué `findAll` del repositorio en memoria devuelve `List.copyOf(store.values())`?
Porque `store.values()` es una vista viva del mapa: quien la recibiera podría modificar el almacén o verla cambiar mientras la recorre. `List.copyOf` es una foto inmutable. Es una **copia**, distinto de la **vista** de solo lectura de `Order.lines()`. *(Repositorio en memoria)*
:::

::: details 6. Con el repositorio en memoria, el programa funciona aunque olvides `save` en un caso de uso. ¿Por qué no con JPA?
Porque el repositorio en memoria devuelve **la misma instancia** que guarda, así que modificarla ya cambia el almacén. JPA devuelve un objeto **nuevo** reconstruido desde las filas: sin `save`, el cambio se pierde. Por eso los casos de uso siempre guardan. *(Casos de uso; Spring Data y el adaptador)*
:::

## Capítulo 4: la API REST

::: details 1. Quieres renombrar `total` a `grandTotal` en el JSON. ¿Qué ficheros tocas y cuáles no?
Solo `OrderResponse` (el nombre del componente) y los tests web que comprueban `$.total`. El mapper no cambia (construye por posición), ni el dominio, ni los casos de uso, ni el controller. Es la ventaja de separar el DTO del dominio. *(DTOs y mapper)*
:::

::: details 2. ¿Por qué `OrdersConfig` es la única clase que conoce a la vez los casos de uso y el repositorio concreto?
Porque es la **raíz de composición**: el único sitio donde se decide qué adaptador usa cada puerto. Así cambiar de memoria a JPA es tocar un solo lugar. *(Cableado)*
:::

::: details 3. Un cliente envía `quantity: 0` y otro envía `quantity: 1` a un pedido ya confirmado. ¿Qué código recibe cada uno y por qué son distintos?
El primero recibe **400**: el dato está mal formado y lo rechaza la validación del DTO antes de entrar al controller. El segundo recibe **409**: la petición es válida, pero el dominio no permite añadir líneas en el estado actual (`DomainException`). *(Validación y errores)*
:::

::: details 4. ¿Por qué existen `@Positive` en `AddLineRequest` **y** `quantity <= 0` en `OrderLine`?
La del DTO da **mensajes claros por campo** al cliente. La del dominio garantiza que **nunca existe** una línea inválida, venga de la API, de un test o de un futuro proceso. Se complementan. *(Validación y errores)*
:::

::: details 5. ¿Qué detecta `OrderApiIntegrationTest` que `OrderControllerTest` no puede?
Los **errores de cableado** (un bean que falta: la aplicación no arranca), que el dominio realmente lance el error y no un mock, que el repositorio recuerde entre peticiones y la serialización real. El primero comprueba que las piezas *encajan*; el segundo, que cada una *traduce* bien. *(Tests web)*
:::

::: details 6. Quitas `@Valid` de `create` y la API sigue devolviendo 400 para una moneda inválida. ¿Cómo lo detectan los tests?
`createWithBadCurrencyReturns400WithFieldErrors` comprueba el **título** `"Validation failed"` y el error del campo, no solo el 400. Sin `@Valid`, el 400 lo genera otro manejador con el título `"Bad request"`. Afirmar solo el código de estado no habría bastado. *(Tests web)*
:::

## Capítulo 5: persistencia

::: details 1. ¿Qué ventaja tiene tener `Order` y `OrderEntity` por separado, y qué coste?
Ventaja: el dominio queda libre de anotaciones y de las exigencias de JPA (constructor vacío, campos mutables), y se puede cambiar la persistencia sin tocarlo. Coste: hay que escribir y mantener la traducción entre las dos. *(Entidades JPA)*
:::

::: details 2. Explica con tus palabras el problema N+1 y qué hace `@EntityGraph`.
Al listar N pedidos con carga perezosa y recorrer sus líneas, se ejecuta 1 consulta para los pedidos y 1 por cada pedido para sus líneas: 1 + N. `@EntityGraph` hace que las líneas se carguen en la **misma consulta** (con un `JOIN`), así que siempre es 1. *(El problema N+1)*
:::

::: details 3. ¿Por qué ningún test funcional detecta que falta el `@EntityGraph`?
Porque sin él `findAll` devuelve exactamente los mismos datos, solo con más consultas. Solo un test que **cuente** las sentencias SQL lo detecta. *(El problema N+1)*
:::

::: details 4. `PostgresJpaOrderRepositoryTest` hereda de `JpaOrderRepositoryTest` y casi no añade tests. ¿Por qué es suficiente?
Porque los tests heredados son el **contrato** del repositorio y no dependen de la base de datos. La herencia los ejecuta contra PostgreSQL real. El único test propio comprueba que de verdad se usa PostgreSQL y no H2. *(Tests y Testcontainers)*
:::

::: details 5. Ves `BUILD SUCCESS` con `Tests run: 99, Skipped: 12`. ¿Qué ha pasado y qué haces?
Los 12 tests de Postgres se han saltado porque Testcontainers no encontró Docker. Compruebas que Docker responde, exportas `DOCKER_HOST` y `TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE` si usas Rancher Desktop, y repites exigiendo `Skipped: 0`. *(Tests y Testcontainers; Incidentes)*
:::

::: details 6. Rompes `JpaOrderRepository.save` quitando `entity.getLines().clear()`. ¿Qué ocurre y por qué es un problema de diseño que llegue como un 409?
Las líneas se duplican en la base de datos; al releerlas, `Order.restore` lanza `DomainException` ("product already in order"), y `ApiExceptionHandler` la traduce a 409. Pero es un fallo de **nuestros datos**, no una regla incumplida por el cliente: merecería un 500. *(Spring Data y el adaptador)*
:::

## Preguntas que unen varios capítulos

::: details 1. Quieres cambiar de PostgreSQL a MongoDB. ¿Qué capas tocarías y cuáles no?
Solo `infrastructure`: un nuevo adaptador del puerto `OrderRepository`, su registro en `OrdersConfig` con su perfil, y su configuración. No tocarías el dominio, ni los casos de uso, ni el controller, ni los DTOs. Y los tests heredados servirían de contrato. *(Puertos y adaptadores; Cableado; Tests y Testcontainers)*
:::

::: details 2. Añades la regla "un pedido admite como máximo 5 unidades por línea". ¿Dónde la implementas y qué tests escribes?
En el dominio (por ejemplo, en `OrderLine`), no en el controller. Un test del dominio que falle primero (TDD), y quizá un test de la API que compruebe que se traduce a 409. Los casos de uso no cambian. Si la validaras solo en el DTO, el dominio dejaría de garantizarla. *(TDD; Order; Validación y errores)*
:::

::: details 3. Un compañero dice: "tengo 100 % de cobertura, así que está todo probado". ¿Qué le respondes?
Que cobertura significa que cada línea se **ejecutó**, no que se **comprobara**. En este proyecto hay ejemplos: un N+1, un `save` olvidado con el repositorio en memoria, un `requireNonNull` al que ningún test pasa `null`. La forma de comprobar tests es romper el código a propósito. *(JaCoCo; Tests del dominio)*
:::

::: details 4. ¿Qué tres tipos de test comprobarían que el endpoint `POST /orders/{id}/confirm` funciona, y qué aporta cada uno?
`OrderUseCasesTest` (Mockito): que `ConfirmOrder` carga, confirma y guarda. `OrderControllerTest` (`@WebMvcTest`): que el HTTP se traduce bien (200, 404, 409). `OrderApiIntegrationTest` (`@SpringBootTest`): que todas las piezas encajan y el cambio persiste, y su versión con JPA/Postgres, que funciona con una base de datos real. *(Mockito; Tests web; Tests y Testcontainers)*
:::
