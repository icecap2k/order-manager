# El contrato OpenAPI compartido

> **Objetivo de esta página:** convertir la documentación OpenAPI en un **contrato**: un fichero versionado que el backend se obliga a cumplir y del que el frontend genera sus tipos, de modo que un cambio incompatible se detecta al compilar o al testear, no en producción.

## El problema

En los capítulos anteriores, el frontend tenía sus interfaces TypeScript **escritas a mano** leyendo los DTOs de Java. Si alguien renombraba un campo en Java, nada avisaba: la aplicación fallaba en ejecución, con un `undefined` en pantalla. Cada lado tenía su propia copia de la verdad.

La solución es tener **una sola fuente de la verdad** y que los dos lados dependan de ella:

```mermaid
flowchart LR
  java["Backend Java<br/>controllers + DTOs"]:::infra
  spec["contract/openapi.json<br/>(versionado en git)"]:::app
  ts["Tipos de Angular<br/>schema.d.ts (generado)"]:::ext
  java -->|"test: lo publicado = el fichero"| spec
  spec -->|"npm run gen:api"| ts
  classDef app fill:#047857,stroke:#065f46,color:#fff
  classDef infra fill:#2563eb,stroke:#1e40af,color:#fff
  classDef ext fill:#7c3aed,stroke:#5b21b6,color:#fff
```

::: tip Si vienes de TypeScript
Es la misma idea que generar un cliente tipado desde un esquema (`openapi-typescript`, `orval`, GraphQL Code Generator): el esquema manda y los tipos se derivan. La novedad es que aquí el esquema lo produce el código Java, y un **test** garantiza que el fichero committeado no se queda atrás.
:::

## Paso 1: que la especificación diga la verdad

Antes de fijarla había que corregirla (detalle en la [página de OpenAPI](../api/openapi)): `POST /orders` figuraba como `200` en lugar de `201`, no había ningún error documentado y todos los campos de las respuestas salían como opcionales. Se arregló con `@ApiResponse` en el [controller](../api/controller#documentar-las-respuestas), `@Schema(allowableValues = ...)` en los estados, y un `OpenApiCustomizer` que marca como obligatorios los campos de las respuestas.

## Paso 2: el test que protege el contrato

<<< @/../backend/src/test/java/com/plainconcepts/orders/infrastructure/web/OpenApiDocsTest.java#L37-L56{37,38,39,41,42,43,44,45,46,47,48,50,51,54,55}

- **L37-L40** — Un comentario que explica el test y **cómo regenerar** el fichero a propósito.
- **L41-L42** — `@Test` y el nombre: "lo que el código publica coincide con el fichero committeado".
- **L43-L45** — Un `JsonMapper` (Jackson) con salida indentada: así el fichero es legible y los cambios se ven bien en un `git diff`.
- **L46-L47** — Pide `GET /v3/api-docs` con `MockMvc` y lo lee como árbol JSON.
- **L48** — La ruta del fichero: `../contract/openapi.json` (los tests de Maven corren desde `backend/`).
- **L50-L52** — Solo si se ejecuta con `-Dcontract.update=true`, **sobrescribe** el fichero con lo publicado. Es el único modo de cambiar el contrato, y es explícito.
- **L54** — Lee el fichero committeado.
- **L55** — Compara los dos árboles JSON. Si el código cambió y el fichero no, **falla**.

El flujo de trabajo, entonces, es: cambias un DTO → el test falla → regeneras con `-Dcontract.update=true` → `git diff` te enseña **exactamente** qué cambia en el contrato → regeneras los tipos de Angular.

```bash
cd backend
./mvnw test -Dtest=OpenApiDocsTest -Dcontract.update=true   # actualiza ../contract/openapi.json
cd ../frontend
npm run gen:api                                              # actualiza src/app/api/schema.d.ts
```

### Comprobado rompiéndolo

Se renombró en `OrderResponse` el campo `lines` por `items` y se ejecutó `OpenApiDocsTest`: **falló** `publishedContractMatchesTheCommittedFile` (y el otro test, que no mira el contenido, siguió pasando). Se restauró el campo después.

## Paso 3: generar los tipos de Angular

En `frontend/package.json` se añadió un script:

```bash
npm run gen:api
```

que ejecuta `openapi-typescript ../contract/openapi.json -o src/app/api/schema.d.ts`. El resultado, tal cual lo generó la herramienta, para el pedido:

```ts
OrderResponse: {
    /** Format: uuid */
    id: string;
    currency: string;
    /** @enum {string} */
    status: "CREATED" | "CONFIRMED" | "SHIPPED" | "CANCELLED";
    lines: components["schemas"]["LineResponse"][];
    total: components["schemas"]["MoneyResponse"];
};
```

Fíjate en dos cosas que **no salían** antes de las anotaciones: los campos no llevan `?` (son obligatorios) y `status` es una unión de cadenas, no un `string` cualquiera. Cómo se usan estos tipos en la aplicación está en la [página de tipos del frontend](../angular/proyecto-y-api#los-tipos-generados-desde-el-contrato). Tras sustituir las interfaces escritas a mano por los tipos generados, `ng build` compila y los **23 tests del frontend siguen pasando**.

::: danger Incidente: instalar la herramienta rompió los tests
`npm i -D openapi-typescript` falló con `ERESOLVE`: la herramienta declara que necesita TypeScript 5 y el proyecto usa TypeScript 6. El primer atajo fue `--legacy-peer-deps`, que instaló la herramienta... y **dejó sin `vite`** a Vitest (`The vitest package was not found`), porque ese modo no instala las dependencias de pares que antes sí se resolvían. La solución limpia fue un bloque `overrides` en `package.json` que le dice a la herramienta que use el TypeScript del proyecto, y un `npm install` normal. Detalle en [incidentes](../apendices/incidentes#_13-instalar-openapi-typescript-rompio-vitest).
:::

## Lo que NO cubre

- **Es un contrato Java ↔ Angular.** La llamada de Java a Python **no** está cubierta: el servicio Python publica su propio `/openapi.json`, pero no hay ningún test que lo compare con lo que `HttpRiskAssessor` envía y espera. Sigue siendo una comprobación manual.
- **El `servers` del contrato es `http://localhost`**, el valor del contexto de test. No sirve para configurar un cliente real; sirve para los tipos.
- **Los tipos solo describen la forma**, no la validación (`quantity > 0`, moneda de tres letras): eso lo sigue aplicando el backend.

## Para comprobar lo que has entendido

::: details 1. Si añado un campo a `OrderResponse` en Java y no toco nada más, ¿qué ocurre?
Falla `publishedContractMatchesTheCommittedFile`, porque lo publicado ya no coincide con `contract/openapi.json`. Hay que regenerar el contrato a propósito y luego los tipos de Angular.
:::

::: details 2. ¿Por qué se versiona `schema.d.ts` si se puede generar?
Para que el frontend compile y pase sus tests **sin necesitar Java**. Si el contrato cambia, el `git diff` del fichero generado muestra el impacto en el frontend.
:::

::: details 3. ¿Qué pasaría si Java renombra `lines` y alguien actualiza el contrato y regenera los tipos?
Al regenerar, cada uso de `order.lines` en Angular deja de compilar. El error aparece en la compilación, antes de llegar a producción.
:::

Siguiente: [Docker Compose: todo con un comando](./compose).
