# Risk Service (Épica 5)

Servicio FastAPI que clasifica el riesgo de un pedido (LOW / MEDIUM / HIGH). Lo consumirá el backend Java (épica 7).

```bash
uv sync                                   # instala dependencias
uv run pytest                             # tests + cobertura
uv run uvicorn risk_service.main:app --port 8001   # arranca; docs en /docs
```

Estructura: `domain/` (reglas puras) · `api/` (Pydantic + rutas) · `main.py` (composición).
