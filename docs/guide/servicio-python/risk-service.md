# El servicio Python (FastAPI)

> **Objetivo de esta página:** leer un servicio completo en Python y verlo con los ojos de quien ya conoce la arquitectura del backend Java: las mismas capas, otro lenguaje.

El proyecto real que queríamos imitar tiene un servicio Python al que Spring le delega "un cálculo o una clasificación". El nuestro clasifica el **riesgo de un pedido**: recibe sus líneas y devuelve una puntuación de 0 a 100, un nivel (`LOW`, `MEDIUM`, `HIGH`) y los motivos. Las reglas son deterministas a propósito: lo que aprendemos aquí es la **estructura**, no el modelo.

::: tip Si vienes de TypeScript
Python te resultará más cercano de lo que esperas. `FastAPI` es a Python lo que `Express` + `class-validator` serían a Node: rutas con decoradores, y validación automática de la entrada a partir de los **tipos**. Los modelos de `Pydantic` hacen el papel de las clases DTO con `@Valid`, o de un esquema `zod`.
:::

## Estructura

```text
risk-service/
├── pyproject.toml          ← el package.json / pom.xml de Python
├── src/risk_service/
│   ├── domain/risk.py      ← reglas puras (sin FastAPI)
│   ├── api/schemas.py      ← DTOs de entrada y salida (Pydantic)
│   ├── api/routes.py       ← el endpoint
│   └── main.py             ← compone la aplicación
└── tests/                  ← pytest
```

Es la misma idea hexagonal: `domain` no importa nada del framework, `api` traduce HTTP a llamadas al dominio y `main.py` lo monta (como `OrdersConfig`).

## El entorno: `uv`

El Python del sistema era el 3.9; el proyecto fija 3.12 y lo gestiona **`uv`**, que cumple el papel de `npm` + `nvm` a la vez: instala la versión de Python, crea un entorno aislado (`.venv/`) y guarda las dependencias en `pyproject.toml`. Los comandos que usamos:

```bash
uv sync                                            # instala dependencias
uv run pytest                                      # tests y cobertura
uv run uvicorn risk_service.main:app --port 8001   # arranca el servidor
```

## El dominio: reglas puras

<<< @/../risk-service/src/risk_service/domain/risk.py#L6-L19{6,7,8,10,11,12,13,16,17,18,19}

### Línea a línea

- **L6** — `dataclass`: genera constructor, `__eq__` y `__repr__` a partir de los campos. Es el `record` de Java.
- **L7** — `Decimal`: números decimales **exactos**. Es el `BigDecimal` de Java, y por la misma razón que en `Money`: con `float`, `0.1 + 0.2` no da `0.3`.
- **L8** — `StrEnum`: un enum cuyos valores son cadenas, así se serializa tal cual a JSON.
- **L10-L13** — Los umbrales, como constantes con nombre (en Python se escriben en MAYÚSCULAS por convención; no hay `final`).
- **L16-L19** — `RiskLevel`: el enum de niveles.

<<< @/../risk-service/src/risk_service/domain/risk.py#L22-L37{22,23,24,25,26,28,29,30,33,34,35,36,37}

- **L22** — `@dataclass(frozen=True)`: la clase es **inmutable** (asignar un campo lanza error), como un `record`.
- **L23-L26** — `Line` con tres campos tipados. Los tipos son anotaciones: Python no las impone al ejecutar, pero las herramientas y Pydantic sí las usan.
- **L28-L30** — `@property` convierte el método en algo que se lee como un campo (`line.subtotal`), no `line.subtotal()`. Calcula precio por cantidad.
- **L33-L37** — `Assessment`: el resultado. `tuple[str, ...]` es una lista inmutable de cadenas.

<<< @/../risk-service/src/risk_service/domain/risk.py#L40-L69{40,42,43,44,46,47,48,49,50,51,53,54,55,57,58,59,61,64,65,66,67,68,69}

- **L40** — `assess` recibe una lista de `Line` y devuelve un `Assessment`. Es una función suelta: no hace falta una clase para algo sin estado.
- **L42** — Suma los subtotales. `sum(..., Decimal("0"))` indica que el valor inicial es un `Decimal` (con el `0` por defecto mezclaría `int` y `Decimal`).
- **L43-L44** — Puntuación y lista de motivos, vacías.
- **L46-L51** — Regla del importe: desde 10000 suma 50; si no, desde 1000 suma 25. El `elif` hace que no se acumulen las dos.
- **L53-L55** — Regla de la cantidad: `any(...)` es `Array.some` de JS. Suma 20 si alguna línea tiene 100 unidades o más.
- **L57-L59** — Regla del número de líneas: 10 o más suma 15.
- **L61** — Devuelve el resultado; `tuple(reasons)` congela la lista.
- **L64-L69** — `_level_for` (el guion bajo inicial significa "privado por convención"): 60 o más es `HIGH`, 30 o más `MEDIUM`, y el resto `LOW`.

## La API: Pydantic valida por nosotros

<<< @/../risk-service/src/risk_service/api/schemas.py#L3-L30{3,5,6,8,11,13,16,17,18,19,22,23,24,27,28,29,30}

- **L5-L6** — `BaseModel` es la clase base de Pydantic; `to_camel` convierte `product_id` en `productId`.
- **L8** — Importa `RiskLevel` del dominio: la API **depende del dominio**, nunca al revés.
- **L11** — `CamelModel`: una clase base propia.
- **L13** — `alias_generator=to_camel` hace que el JSON use `camelCase` (como la API Java) mientras que el código Python usa `snake_case`. `populate_by_name=True` permite crear el objeto con cualquiera de los dos nombres (útil en tests).
- **L16-L19** — `LineRequest`: tres campos con sus reglas. `Field(min_length=1)` exige texto no vacío; `gt=0` significa "mayor que 0"; `ge=0`, "mayor o igual que 0". Son las anotaciones `@NotBlank`, `@Positive` y `@PositiveOrZero` de Java.
- **L22-L24** — `AssessRequest`: moneda de tres letras mayúsculas (expresión regular, como en el DTO Java) y entre 1 y 20 líneas (20 es `Order.MAX_LINES`).
- **L27-L30** — `AssessResponse`: lo que se devuelve.

::: warning Dos validaciones, un solo contrato
Las reglas están **duplicadas a propósito**: Java valida antes de llamar y Python valida lo que recibe. Cada servicio debe defenderse solo, no fiarse de quien lo llama. El coste es que si una regla cambia hay que tocar los dos sitios; el contrato OpenAPI compartido de la [épica 7](../integracion/contrato) cubre la API Java ↔ Angular, pero **esta duplicación Java ↔ Python sigue sin vigilarse automáticamente**.
:::

<<< @/../risk-service/src/risk_service/api/routes.py#L1-L13{1,3,4,6,9,10,11,12,13}

- **L1** — `APIRouter`: un grupo de rutas, como un `Router` de Express.
- **L3-L4** — Importa los DTOs y el dominio.
- **L6** — Todas las rutas de este router cuelgan de `/risk`.
- **L9** — `@router.post("/assess", ...)`: el decorador registra la función como `POST /risk/assess`. `response_model=AssessResponse` documenta y filtra la salida; `response_model_by_alias=True` responde en camelCase.
- **L10** — El parámetro `request: AssessRequest` es todo: FastAPI lee el JSON, lo valida y se lo pasa ya convertido. Si algo no cumple, responde **422** sin ejecutar la función.
- **L11** — Convierte los DTOs en objetos del dominio.
- **L12** — Llama al dominio. La ruta no contiene ninguna regla de negocio.
- **L13** — Convierte el resultado en el DTO de respuesta.

<<< @/../risk-service/src/risk_service/main.py#L1-L17{1,3,6,7,8,10,11,12,14,17}

- **L1-L3** — Imports.
- **L6** — `create_app()`: una **función fábrica**. Así cada test puede crear su propia aplicación.
- **L7** — Crea la aplicación; el título aparecerá en la documentación automática.
- **L8** — Registra el router de `/risk`.
- **L10-L12** — Un endpoint `/health` definido en línea, que devuelve `{"status": "UP"}`; el equivalente a `/actuator/health` de Spring.
- **L14** — Devuelve la aplicación.
- **L17** — `app = create_app()`: la instancia que busca `uvicorn` (`risk_service.main:app`).

::: info Documentación gratis
FastAPI genera la especificación OpenAPI y una interfaz Swagger **sin escribir nada**: con el servidor arrancado, `/docs` y `/openapi.json`. Comprobamos que la especificación lista `/risk/assess` y `/health`. En Java tuvimos que añadir springdoc y una clase de configuración para lo mismo.
:::

## Probarlo con una petición real

Con el servidor arrancado, un pedido de 150 unidades a 120,50 € (total 18075 €):

```bash
curl -s -X POST localhost:8001/risk/assess -H 'Content-Type: application/json' \
  -d '{"currency":"EUR","lines":[{"productId":"a","quantity":150,"unitPrice":120.50}]}'
```

Respuesta real (50 puntos por el importe y 20 por la cantidad):

```json
{"score":70,"level":"HIGH","reasons":["total >= 10000","una línea con cantidad >= 100"]}
```

Y con la lista de líneas vacía, FastAPI contesta **422** antes de llegar al dominio: `List should have at least 1 item after validation, not 0`.

## Los tests (pytest)

Hay **18**: 11 del dominio (`tests/test_risk_domain.py`) y 7 de la API (`tests/test_api.py`). Cobertura medida: **100 %**.

- **Dominio:** sin servidor ni red, igual que los tests de `Order`. Incluyen un `@pytest.mark.parametrize` que prueba los umbrales exactos (999,99 → 0 puntos; 1000 → 25; 9999,99 → 25; 10000 → 50), el equivalente de un `@CsvSource` de JUnit, y uno que demuestra que el dinero es `Decimal` exacto: 3 × 333,33 = 999,99 no cruza el umbral.
- **API:** usan `TestClient`, que llama a la aplicación **en memoria**, sin abrir ningún puerto (el equivalente de `MockMvc`). Comprueban el contrato camelCase, que `unitPrice` acepte un número JSON como en Java, y los cuatro casos de 422: líneas vacías, cantidad 0, moneda `euro` y 21 líneas.

::: warning Un aviso que no hemos resuelto
Al ejecutar `pytest` sale `StarletteDeprecationWarning: Using httpx with starlette.testclient is deprecated; install httpx2 instead`. Los tests pasan y no afecta al resultado, pero la herramienta de test de la versión instalada ya recomienda otra librería. No lo hemos cambiado; queda anotado.
:::

## Para comprobar lo que has entendido

::: details 1. ¿Por qué `assess` está en `domain/` y no dentro de la ruta?
Porque son reglas de negocio y se pueden probar **sin FastAPI**: son once tests de funciones normales, sin servidor. Si estuvieran en la ruta, solo se podrían probar haciendo peticiones.
:::

::: details 2. ¿Qué devuelve el servicio si le mandas una cantidad de 0?
Un **422**, y la función de la ruta ni siquiera se ejecuta: Pydantic rechaza la entrada al validar `quantity: int = Field(gt=0)`.
:::

::: details 3. ¿Por qué `Decimal` y no `float`?
Por la misma razón que `Money` usa `BigDecimal`: el `float` es binario y no representa exactamente decimales como 0,1. Con dinero, un umbral como "total ≥ 1000" no puede depender de errores de redondeo.
:::

Siguiente: [el cliente Java](./cliente-java), la pieza que conecta los dos servicios.
