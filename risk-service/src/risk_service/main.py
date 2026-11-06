from fastapi import FastAPI

from risk_service.api.routes import router


def create_app() -> FastAPI:
    app = FastAPI(title="Risk Service", version="0.1.0")
    app.include_router(router)

    @app.get("/health", tags=["ops"])
    def health() -> dict[str, str]:
        return {"status": "UP"}

    return app


app = create_app()
