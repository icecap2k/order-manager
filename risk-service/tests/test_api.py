from fastapi.testclient import TestClient

from risk_service.main import create_app

client = TestClient(create_app())


def body(lines):
    return {"currency": "EUR", "lines": lines}


def test_health():
    assert client.get("/health").json() == {"status": "UP"}


def test_assess_returns_camel_case_contract():
    response = client.post(
        "/risk/assess",
        json=body([{"productId": "sku-1", "quantity": 2, "unitPrice": "600.00"}]),
    )
    assert response.status_code == 200
    assert response.json() == {"score": 25, "level": "LOW", "reasons": ["total >= 1000"]}


def test_unit_price_accepts_json_numbers_like_the_java_api():
    response = client.post(
        "/risk/assess",
        json=body([{"productId": "sku-1", "quantity": 1, "unitPrice": 12000.5}]),
    )
    assert response.json()["level"] == "MEDIUM"


def test_empty_lines_is_rejected_with_422():
    assert client.post("/risk/assess", json=body([])).status_code == 422


def test_invalid_quantity_is_rejected_with_422():
    response = client.post(
        "/risk/assess",
        json=body([{"productId": "x", "quantity": 0, "unitPrice": 1}]),
    )
    assert response.status_code == 422


def test_invalid_currency_is_rejected_with_422():
    response = client.post(
        "/risk/assess",
        json={"currency": "euro", "lines": [{"productId": "x", "quantity": 1, "unitPrice": 1}]},
    )
    assert response.status_code == 422


def test_more_than_20_lines_is_rejected_with_422():
    lines = [{"productId": f"p{i}", "quantity": 1, "unitPrice": 1} for i in range(21)]
    assert client.post("/risk/assess", json=body(lines)).status_code == 422
