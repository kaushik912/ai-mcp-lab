import httpx
import pytest

from app import tools


def _reply(status: int, body: dict):
    request = httpx.Request("GET", tools.API_URL)
    return lambda *args, **kwargs: httpx.Response(status, json=body, request=request)


def test_converts_with_the_api_rate(monkeypatch):
    body = {"date": "2026-12-22", "rates": {"INR": 90.5}}
    monkeypatch.setattr(tools.httpx, "get", _reply(200, body))

    result = tools.convert_currency(250, "usd", "inr")

    assert result["converted_amount"] == 22625.0
    assert result["rate"] == 90.5
    assert result["rate_date"] == "2026-12-22"


@pytest.mark.parametrize("amount", [0, -5])
def test_rejects_non_positive_amount(amount):
    assert tools.convert_currency(amount, "USD", "INR")["status"] == "error"


def test_unknown_currency(monkeypatch):
    monkeypatch.setattr(tools.httpx, "get", _reply(404, {"message": "not found"}))

    result = tools.convert_currency(10, "XYZ", "INR")

    assert "Unsupported currency" in result["error_message"]


def test_api_unreachable(monkeypatch):
    def fail(*args, **kwargs):
        raise httpx.ConnectTimeout("timed out")

    monkeypatch.setattr(tools.httpx, "get", fail)

    result = tools.convert_currency(10, "USD", "INR")

    assert "unavailable" in result["error_message"]
