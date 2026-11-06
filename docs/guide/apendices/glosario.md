# Glosario Java ↔ TypeScript

> **Para qué sirve:** un diccionario de bolsillo. Cada término de la guía, con su equivalente (o su diferencia) respecto a TypeScript y Angular, y la página donde se explica con código. Está organizado por temas, no alfabéticamente: usa la búsqueda del menú (`Cmd+K`) para saltar a un término.

## El lenguaje

| Término | Qué es | Si vienes de TypeScript | Dónde |
|---|---|---|---|
| `record` | Clase de datos **inmutable**: el compilador genera constructor, accesores, `equals`, `hashCode` y `toString` | Un tipo con todos los campos `readonly`, pero con la igualdad por valor incluida | [Money](/guide/dominio/money) |
| Constructor compacto | El constructor de un `record` sin parámetros declarados: valida o normaliza antes de guardar | Validar dentro del `constructor` de una clase | [Money](/guide/dominio/money) |
| `final` | La variable o el campo no se puede reasignar | `readonly` / `const` (la referencia, no el contenido) | [Order](/guide/dominio/order) |
| `static` | Pertenece a la clase, no a cada objeto | `static` | [Order](/guide/dominio/order) |
| `enum` | Clase con un conjunto **fijo** de instancias; puede tener métodos | Un `enum`, pero con lógica dentro | [OrderStatus](/guide/dominio/order-status) |
| `switch` como expresión | Un `switch` que **devuelve** un valor y, sobre un enum sin `default`, obliga a cubrir todos los casos | Un `switch` con comprobación de exhaustividad con `never` | [OrderStatus](/guide/dominio/order-status) |
| `var` | El compilador infiere el tipo de una variable local | `const x = ...` (pero con tipado estático) | [TDD](/guide/dominio/tdd-en-la-practica) |
| `Optional<T>` | Una caja que puede contener un valor o estar vacía | `T \| undefined` | [Puertos y adaptadores](/guide/casos-de-uso/puertos-y-adaptadores) |
| Lambda | Una función anónima: `x -> x + 1` | `x => x + 1` | [Order](/guide/dominio/order) |
| Referencia a método | Abreviatura de una lambda: `Money::add` | Pasar la función `money.add` directamente | [Order](/guide/dominio/order) |
| *Stream* | Una secuencia sobre la que se encadenan `map`, `filter`, `reduce`, `toList` | Los métodos de `Array`: `.map().filter().reduce()` | [Order](/guide/dominio/order) |
| Genéricos | Tipos parametrizados: `List<Order>` | `Array<Order>` | — |
| `interface` / `implements` | Un contrato de métodos que una clase promete cumplir | `interface` / `implements` | [Puertos y adaptadores](/guide/casos-de-uso/puertos-y-adaptadores) |
| `extends` | Herencia: una clase hereda de otra | `extends` | [Order](/guide/dominio/order) |
| `@Override` | Marca que un método implementa o sustituye a otro; el compilador lo verifica | La palabra `override` | [Repositorio en memoria](/guide/casos-de-uso/repositorio-en-memoria) |
| Excepción *unchecked* | Una excepción (`RuntimeException`) que no obliga a `try/catch` ni a declararla | Todas las excepciones de TS son así | [Order](/guide/dominio/order) |
| `equals()` frente a `==` | `==` compara **identidad** de objetos; `equals` compara **valor** | `===` en objetos compara identidad; no hay un `equals` estándar | [Cómo leer](/guide/intro/como-leer-esta-guia) |
| Paquete / `import` | La carpeta es parte del lenguaje; se importa por paquete | Se importa por ruta de fichero | [Estructura](/guide/proyecto/estructura) |
| Visibilidad de paquete | Sin modificador: visible solo dentro del paquete | No existe en TS | [Refactor](/guide/refactor/paquetes) |
| `BigDecimal` | Decimal exacto, imprescindible para dinero | Una librería como `decimal.js` | [Money](/guide/dominio/money) |
| `UUID` | Identificador único universal de 128 bits | `crypto.randomUUID()` (devuelve un `string`) | [Order](/guide/dominio/order) |

## Spring

| Término | Qué es | Si vienes de TypeScript | Dónde |
|---|---|---|---|
| *Bean* | Un objeto cuyo ciclo de vida gestiona Spring | Un *provider* registrado en el inyector | [Cableado](/guide/api/cableado) |
| Contenedor de inyección de dependencias | El registro que crea los beans y los conecta | El inyector de Angular | [Cableado](/guide/api/cableado) |
| Inyección por constructor | Una clase recibe sus dependencias como parámetros del constructor | `constructor(private repo: Repo)` en Angular | [Casos de uso](/guide/casos-de-uso/casos-de-uso) |
| `@Configuration` / `@Bean` | Una clase que define beans, y cada método que fabrica uno | Los `providers` de un módulo | [Cableado](/guide/api/cableado) |
| `@Profile` | El bean solo existe si el perfil está activo | Los *environments* de Angular, pero capaces de apagar componentes | [Configuración](/guide/proyecto/configuracion) |
| Perfil / grupo de perfiles | Un interruptor con nombre; un grupo activa varios a la vez | — | [Configuración](/guide/proyecto/configuracion) |
| *Starter* | Una dependencia "paquete" que trae las librerías necesarias | Un meta-paquete de npm | [pom.xml](/guide/proyecto/pom-xml) |
| `@RestController` | Una clase cuyos métodos atienden peticiones HTTP y devuelven JSON | `@Controller()` de NestJS | [Controller](/guide/api/controller) |
| `@GetMapping`, `@PostMapping` | Asocian un método a un verbo y una ruta | `@Get()`, `@Post()` | [Controller](/guide/api/controller) |
| `@PathVariable` / `@RequestBody` | Un trozo de la URL / el cuerpo JSON, convertidos a Java | `@Param()` / `@Body()` | [Controller](/guide/api/controller) |
| `ResponseEntity` | Una respuesta con control del código HTTP y las cabeceras | El objeto `res` de Express | [Controller](/guide/api/controller) |
| *Bean Validation* / `@Valid` | Anotaciones (`@NotBlank`, `@Positive`) que validan un DTO | `class-validator` | [Validación y errores](/guide/api/validacion-y-errores) |
| `@RestControllerAdvice` | Un manejador global de excepciones | Un *exception filter* de NestJS | [Validación y errores](/guide/api/validacion-y-errores) |
| `ProblemDetail` | El formato estándar (RFC 9457) de un error en JSON | — | [Validación y errores](/guide/api/validacion-y-errores) |
| OpenAPI / Swagger UI | La especificación de la API y su interfaz web | `@nestjs/swagger` | [OpenAPI](/guide/api/openapi) |
| Actuator | Endpoints de salud y métricas (`/actuator/health`) | — | [Requisitos](/guide/intro/requisitos-y-arranque) |

## Persistencia

| Término | Qué es | Si vienes de TypeScript | Dónde |
|---|---|---|---|
| ORM / JPA / Hibernate | Convierte objetos en filas y al revés. JPA es el estándar; Hibernate, la implementación | TypeORM, MikroORM | [Entidades](/guide/persistencia/entidades-jpa) |
| `@Entity`, `@Id` | Marcan una clase como tabla y un campo como su clave primaria | `@Entity()`, `@PrimaryColumn()` | [Entidades](/guide/persistencia/entidades-jpa) |
| `@OneToMany`, `cascade`, `orphanRemoval` | Una relación uno-a-muchos; qué se propaga; si se borran los huérfanos | `@OneToMany` de TypeORM | [Entidades](/guide/persistencia/entidades-jpa) |
| Carga perezosa (*lazy*) | Los datos relacionados no se leen hasta que se tocan | `lazy: true` de TypeORM | [N+1](/guide/persistencia/n-mas-1) |
| N+1 | Una consulta de lista más una por cada elemento para sus datos relacionados | Hacer una petición HTTP por elemento dentro de un bucle | [N+1](/guide/persistencia/n-mas-1) |
| `@EntityGraph` | Pide cargar relaciones en la misma consulta (un `JOIN`) | `relations: [...]` en TypeORM | [N+1](/guide/persistencia/n-mas-1) |
| Contexto de persistencia | La caché de entidades que Hibernate guarda durante una transacción | — | [N+1](/guide/persistencia/n-mas-1) |
| Spring Data | Genera la implementación de un repositorio a partir de una interfaz | El cliente de Prisma | [Adaptador](/guide/persistencia/spring-data-y-adaptador) |
| `@Transactional` | Todo lo que hace el método ocurre en una transacción: o todo, o nada | `queryRunner.startTransaction()` | [Adaptador](/guide/persistencia/spring-data-y-adaptador) |
| `ddl-auto` | Qué hace Hibernate con las tablas al arrancar | `synchronize: true` de TypeORM | [Configuración](/guide/proyecto/configuracion) |
| Migración | Un cambio de esquema versionado y reversible (Flyway, Liquibase) | Las migraciones de TypeORM o Prisma | [Postgres](/guide/persistencia/postgres-y-compose) |
| H2 | Una base de datos en memoria para desarrollo y tests | SQLite en memoria | [Tests](/guide/persistencia/tests-jpa-y-testcontainers) |
| Docker Compose / volumen / `healthcheck` | Un fichero que describe contenedores; dónde persisten sus datos; cómo saber si están listos | — | [Postgres](/guide/persistencia/postgres-y-compose) |

## Tests

| Término | Qué es | Si vienes de TypeScript | Dónde |
|---|---|---|---|
| TDD | Rojo (test que falla), verde (código mínimo), refactor | Lo mismo, con Jest | [TDD](/guide/dominio/tdd-en-la-practica) |
| JUnit | El motor que ejecuta los tests | Jest | [TDD](/guide/dominio/tdd-en-la-practica) |
| AssertJ | Aserciones con forma de frase: `assertThat(x).isEqualTo(y)` | `expect(x).toBe(y)` | [TDD](/guide/dominio/tdd-en-la-practica) |
| `@ParameterizedTest` / `@CsvSource` | El mismo test para varios datos | `it.each` | [Money](/guide/dominio/money) |
| Mockito: `@Mock`, `when`, `verify`, `@Captor` | Dobles de prueba: configurar, comprobar y capturar | `jest.fn()`, `mockReturnValue`, `toHaveBeenCalledWith` | [Mockito](/guide/casos-de-uso/mockito) |
| Stub / mock / fake | Responde a lo que dices / registra cómo lo usan / implementación simplificada | Los mismos conceptos | [Mockito](/guide/casos-de-uso/mockito) |
| `@WebMvcTest` | Solo la capa web, con los casos de uso simulados | Un test de componente con servicios *mockeados* | [Tests web](/guide/api/tests-web) |
| `@SpringBootTest` | La aplicación entera | Un test de integración que monta los módulos reales | [Tests web](/guide/api/tests-web) |
| `@DataJpaTest` | Solo la persistencia, con H2 | — | [Tests JPA](/guide/persistencia/tests-jpa-y-testcontainers) |
| `MockMvc` | Simula peticiones HTTP en memoria, sin abrir un puerto | `supertest` | [Tests web](/guide/api/tests-web) |
| `@MockitoBean` | Un mock registrado dentro del contexto de Spring | `useValue` en `TestBed` | [Tests web](/guide/api/tests-web) |
| Testcontainers | Levanta contenedores Docker desechables durante los tests | — | [Tests JPA](/guide/persistencia/tests-jpa-y-testcontainers) |
| Cobertura (JaCoCo) | El porcentaje de líneas y ramas ejecutadas por los tests | `jest --coverage` | [JaCoCo](/guide/persistencia/jacoco) |
| *Mutation testing* | Romper el código a propósito para ver si algún test lo detecta | StrykerJS | [JaCoCo](/guide/persistencia/jacoco) |

## Arquitectura y DDD

| Término | Qué es | Dónde |
|---|---|---|
| Entidad | Un objeto con identidad propia que persiste en el tiempo (`Order`) | [Order](/guide/dominio/order) |
| *Value object* | Un objeto sin identidad, inmutable, comparado por valor (`Money`) | [Money](/guide/dominio/money) |
| Agregado y raíz | Un grupo de objetos que se modifica siempre a través de uno solo, que garantiza las reglas | [Order](/guide/dominio/order) |
| Caso de uso | Una acción que el sistema ofrece, orquestando el dominio | [Casos de uso](/guide/casos-de-uso/casos-de-uso) |
| Puerto | Una interfaz que la aplicación declara para lo que necesita del exterior | [Puertos y adaptadores](/guide/casos-de-uso/puertos-y-adaptadores) |
| Adaptador | La implementación concreta de un puerto, o una puerta de entrada al sistema | [Puertos y adaptadores](/guide/casos-de-uso/puertos-y-adaptadores) |
| Arquitectura hexagonal | Dominio en el centro; todo lo demás se conecta por puertos y adaptadores | [Qué construimos](/guide/intro/que-construimos) |
| Inversión de dependencias | Las dependencias apuntan hacia el dominio, no hacia fuera | [Puertos y adaptadores](/guide/casos-de-uso/puertos-y-adaptadores) |
| DTO | Un objeto que solo transporta datos entre el exterior y la aplicación | [DTOs y mapper](/guide/api/dtos-y-mapper) |
| *Composition root* | El único lugar que conoce las implementaciones concretas y las conecta | [Cableado](/guide/api/cableado) |

## Herramientas

| Término | Qué es | Si vienes de TypeScript | Dónde |
|---|---|---|---|
| Maven / `pom.xml` | La herramienta de construcción y el fichero que describe el proyecto | `npm` / `package.json` | [pom.xml](/guide/proyecto/pom-xml) |
| Maven Wrapper (`mvnw`) | Un script que descarga la versión correcta de Maven | `npx` | [Estructura](/guide/proyecto/estructura) |
| Fases del ciclo de vida | `compile`, `test`, `package`, `verify`… | Los *scripts* encadenados de npm | [pom.xml](/guide/proyecto/pom-xml) |
| `target/` | Todo lo que Maven genera | `dist/` | [Estructura](/guide/proyecto/estructura) |
| `JAVA_HOME` | Indica con qué JDK trabaja Maven | `nvm` / la versión de Node | [Requisitos](/guide/intro/requisitos-y-arranque) |
