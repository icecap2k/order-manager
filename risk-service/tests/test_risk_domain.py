from decimal import Decimal

import pytest

from risk_service.domain.risk import Line, RiskLevel, assess


def line(qty: int = 1, price: str = "10", product: str = "p") -> Line:
    return Line(product, qty, Decimal(price))


def test_small_order_is_low_risk():
    result = assess([line()])
    assert (result.score, result.level, result.reasons) == (0, RiskLevel.LOW, ())


def test_total_over_1000_adds_25_points():
    result = assess([line(qty=2, price="500")])
    assert result.score == 25
    assert result.level is RiskLevel.LOW


def test_total_over_10000_adds_50_points_and_is_medium():
    result = assess([line(qty=1, price="10000")])
    assert result.score == 50
    assert result.level is RiskLevel.MEDIUM


def test_bulk_quantity_adds_20_points():
    result = assess([line(qty=100, price="1")])
    assert result.score == 20


def test_many_lines_adds_15_points():
    result = assess([line(product=f"p{i}") for i in range(10)])
    assert result.score == 15


def test_all_rules_together_is_high_risk():
    lines = [line(qty=100, price="20", product=f"p{i}") for i in range(10)]
    result = assess(lines)
    assert result.score == 85
    assert result.level is RiskLevel.HIGH
    assert len(result.reasons) == 3


@pytest.mark.parametrize(
    ("price", "expected"),
    [("999.99", 0), ("1000", 25), ("9999.99", 25), ("10000", 50)],
)
def test_total_thresholds_are_inclusive(price: str, expected: int):
    assert assess([line(price=price)]).score == expected


def test_money_is_exact_decimal_not_float():
    # 3 x 333.33 = 999.99 exacto; con float podría desviarse del umbral.
    assert assess([line(qty=3, price="333.33")]).score == 0
