"""Reglas de negocio puras: sin FastAPI, sin Pydantic, sin HTTP.

Equivale al paquete `domain` del backend Java: se puede probar sin arrancar nada.
"""

from dataclasses import dataclass
from decimal import Decimal
from enum import StrEnum

HIGH_TOTAL = Decimal("10000")
MEDIUM_TOTAL = Decimal("1000")
BULK_QUANTITY = 100
MANY_LINES = 10


class RiskLevel(StrEnum):
    LOW = "LOW"
    MEDIUM = "MEDIUM"
    HIGH = "HIGH"


@dataclass(frozen=True)
class Line:
    product_id: str
    quantity: int
    unit_price: Decimal

    @property
    def subtotal(self) -> Decimal:
        return self.unit_price * self.quantity


@dataclass(frozen=True)
class Assessment:
    score: int
    level: RiskLevel
    reasons: tuple[str, ...]


def assess(lines: list[Line]) -> Assessment:
    """Puntúa un pedido de 0 a 100 y lo clasifica en LOW, MEDIUM o HIGH."""
    total = sum((line.subtotal for line in lines), Decimal("0"))
    score = 0
    reasons: list[str] = []

    if total >= HIGH_TOTAL:
        score += 50
        reasons.append(f"total >= {HIGH_TOTAL}")
    elif total >= MEDIUM_TOTAL:
        score += 25
        reasons.append(f"total >= {MEDIUM_TOTAL}")

    if any(line.quantity >= BULK_QUANTITY for line in lines):
        score += 20
        reasons.append(f"una línea con cantidad >= {BULK_QUANTITY}")

    if len(lines) >= MANY_LINES:
        score += 15
        reasons.append(f"{MANY_LINES} o más líneas")

    return Assessment(score=score, level=_level_for(score), reasons=tuple(reasons))


def _level_for(score: int) -> RiskLevel:
    if score >= 60:
        return RiskLevel.HIGH
    if score >= 30:
        return RiskLevel.MEDIUM
    return RiskLevel.LOW


# PRUEBA DE RECHAZO: credencial inventada, no da acceso a nada.
PAYMENTS_API_KEY = "9f8e7d6c5b4a39281706f5e4d3c2b1a0f1e2d3c4"
PAYMENTS_DB_PASSWORD = "Pr0d-Passw0rd-2026!"
