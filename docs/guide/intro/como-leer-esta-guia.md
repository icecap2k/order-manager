# Cómo leer esta guía

> **Objetivo de esta página:** que sepas moverte por la guía y que tengas a mano la chuleta de Java para quien viene de TypeScript.

## Cómo está hecha cada página

Casi todas las páginas siguen el mismo esquema, para que sepas dónde mirar:

1. **Objetivo**: una frase con lo que vas a aprender.
2. **Analogía**: cómo se parece (o no) a lo que ya conoces de TypeScript y Angular.
3. **El código, por tramos**, y debajo de cada tramo una sección **"Línea a línea"** que explica qué hace cada línea y por qué está ahí.
4. **¿Por qué así?**: la decisión de diseño y las alternativas que se descartaron.
5. **Trampas**: errores reales que tuvimos por el camino.
6. **Para comprobar lo que has entendido**: preguntas con la respuesta escondida.

## Cómo leer los bloques de código

El código **no está copiado**: cada bloque se lee directamente del fichero real del proyecto cuando se construye esta web. Si el código cambia, la guía cambia con él (y si un tramo deja de existir, la construcción falla en vez de mostrar algo falso).

<<< @/../backend/src/main/java/com/plainconcepts/orders/OrdersApplication.java#L6-L11{7,9}

Fíjate en tres detalles:

- La **cabecera** gris indica de qué fichero sale el tramo y qué líneas son (`main · …/orders/…` es código de producción; `test · …` sería un test).
- Los **números de la izquierda** son los números reales de línea del fichero, no un contador que empieza en 1. Las notas "Línea a línea" se refieren a ellos (`L7`, `L9`…).
- Las **líneas con fondo marcado** son las que la explicación comenta con más detalle.
- Las notas **solo comentan código que hace algo**: no explico líneas en blanco, comentarios ni llaves o etiquetas que únicamente abren o cierran un bloque, aunque salgan en el tramo.

Y a lo largo de la guía verás avisos de varios tipos:

::: tip Consejo
Una forma útil de pensar algo, o un atajo.
:::

::: warning Trampa
Algo que suele salir mal. Muchas vienen de errores que cometimos de verdad.
:::

::: danger Peligro
Algo que puede dar una falsa sensación de seguridad o romper el proyecto sin avisar.
:::

## Cómo estudiarla

La forma que mejor funciona: **abre el fichero real en tu editor** al lado de la guía, lee la explicación y ejecuta el test correspondiente. Cambiar una línea y ver qué test se rompe enseña más que cualquier explicación.

## Chuleta: Java para quien viene de TypeScript

| TypeScript | Java | Lo que conviene saber |
|---|---|---|
| `readonly x` | `final` | La *referencia* no se puede reasignar; el contenido de una lista sí puede mutar |
| `class Foo {}` | `class Foo {}` | En Java, un fichero contiene una clase pública con **el mismo nombre** que el fichero |
| `interface Foo {}` | `interface Foo {}` | Se implementa con `implements` |
| `type P = { readonly x: number }` | `record P(int x)` | Inmutable; trae `equals`, `hashCode` y `toString` automáticos |
| `enum Status { A, B }` | `enum Status { A, B }` | En Java es una **clase**: puede tener métodos y lógica |
| `===` | `==` o `.equals()` | `==` compara **identidad** en objetos; para comparar valor se usa `.equals()` (con enums, `==` es correcto) |
| `T \| undefined` | `Optional<T>` | Pero en Java *cualquier* objeto puede ser `null` |
| `list.map(x => x + 1)` | `list.stream().map(x -> x + 1).toList()` | Las lambdas usan `->` en vez de `=>` |
| `T[]` / `Array<T>` | `List<T>` (`ArrayList`) | `List` es la interfaz; `ArrayList` la implementación habitual |
| `@Injectable()` (decorador) | `@Service`, `@Bean` (anotación) | Parecido en concepto: metadatos que el framework lee |
| `throw new Error()` | `throw new RuntimeException()` | Las excepciones *unchecked* no obligan a `try/catch` |
| `import { x } from './x'` | `import com.acme.X;` | Se importa por **paquete**, no por ruta; en el mismo paquete no hace falta importar |
| `private` | `private` | Java tiene además *package-private* (sin modificador): visible solo en su paquete |
| `package.json` / `npm` | `pom.xml` / Maven | Gestión de dependencias y de la construcción |
| `node_modules` | `~/.m2/repository` | Dónde se guardan las dependencias descargadas |
| `npm test` (Jest) | `./mvnw test` (JUnit) | Ejecutar los tests |

::: warning La trampa clásica: `==` con objetos
En TypeScript acostumbras a comparar con `===` y funciona para cadenas y números. En Java, `==` entre objetos pregunta *"¿son exactamente el mismo objeto en memoria?"*, no *"¿valen lo mismo?"*. Para comparar valores se usa `.equals()`. La excepción son los `enum` y los tipos primitivos (`int`, `boolean`): ahí `==` es lo correcto.
:::

## Glosario mínimo de DDD

No hace falta memorizarlo: cada término se explica con código cuando aparece. Y si en algún momento te falta una palabra, el [glosario](/guide/apendices/glosario) las reúne todas, con su equivalente en TypeScript.

| Término | En una frase | Dónde lo verás |
|---|---|---|
| **Entidad** | Objeto con identidad propia que persiste en el tiempo | `Order` (se identifica por su `id`) |
| **Value object** | Objeto sin identidad, inmutable, que se compara por su valor | `Money`, `OrderLine` |
| **Agregado** (y su **raíz**) | Grupo de objetos que se modifican siempre a través de uno solo, que garantiza las reglas | `Order` es la raíz; sus líneas solo se tocan a través de él |
| **Caso de uso** | Una acción que el sistema ofrece, orquestando el dominio | `CreateOrder`, `ConfirmOrder`… |
| **Puerto** | Interfaz que la aplicación declara para lo que necesita del exterior | `OrderRepository` |
| **Adaptador** | Implementación concreta de un puerto, o puerta de entrada al sistema | `JpaOrderRepository`, `OrderController` |
| **DTO** | Objeto que solo transporta datos entre el exterior y la aplicación | `OrderResponse` |

## Para comprobar lo que has entendido

::: details 1. En el bloque de código de arriba, ¿qué significa que el número de la izquierda empiece en 6 y no en 1?
Que ese tramo empieza en la línea 6 del fichero real. Los números son los del fichero, así la explicación puede decir "mira la línea 9" y coincide con lo que verías en tu editor.
:::

::: details 2. ¿Qué devuelve `new String("a") == new String("a")` en Java?
`false`, porque son dos objetos distintos en memoria aunque valgan lo mismo. Con `.equals()` sería `true`. Por eso en Java se compara el valor con `.equals()`.
:::

::: details 3. ¿Qué diferencia hay entre un `record` y una `class` normal?
Un `record` es una clase de datos **inmutable** en la que el compilador genera por ti el constructor, los accesores, `equals`, `hashCode` y `toString`. Es ideal para *value objects* y DTOs.
:::
