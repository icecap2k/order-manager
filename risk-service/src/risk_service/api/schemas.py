"""Contrato HTTP (DTOs). Pydantic valida la entrada, como `@Valid` en Java."""

from decimal import Decimal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

from risk_service.domain.risk import RiskLevel


class CamelModel(BaseModel):
    # El JSON usa camelCase (igual que la API Java); en Python usamos snake_case.
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class LineRequest(CamelModel):
    product_id: str = Field(min_length=1)
    quantity: int = Field(gt=0)
    unit_price: Decimal = Field(ge=0)


class AssessRequest(CamelModel):
    currency: str = Field(pattern=r"^[A-Z]{3}$")
    lines: list[LineRequest] = Field(min_length=1, max_length=20)


class AssessResponse(CamelModel):
    score: int
    level: RiskLevel
    reasons: list[str]
