"""Currency conversion using the free Frankfurter API (daily reference rates)."""

import httpx

API_URL = "https://api.frankfurter.dev/v1/latest"


def convert_currency(amount: float, from_currency: str, to_currency: str) -> dict:
    """Converts an amount from one currency to another.

    Args:
        amount: The amount to convert. Must be greater than zero.
        from_currency: Three-letter ISO 4217 code to convert from, e.g. "USD".
        to_currency: Three-letter ISO 4217 code to convert to, e.g. "INR".

    Returns:
        On success: status "success", converted_amount, rate and rate_date.
        On failure: status "error" and error_message.
    """
    base = from_currency.strip().upper()
    target = to_currency.strip().upper()
    if amount <= 0:
        return _error("The amount must be greater than zero.")
    if base == target:
        return _error("The source and target currencies are the same.")

    try:
        response = httpx.get(
            API_URL, params={"base": base, "symbols": target}, timeout=10
        )
        if response.status_code in (404, 422):
            return _error(f"Unsupported currency code: {base} or {target}.")
        response.raise_for_status()
        data = response.json()
        rate = data["rates"][target]
    except KeyError:
        return _error(f"Unsupported currency code: {target}.")
    except (httpx.HTTPError, ValueError):
        return _error("The exchange rate service is unavailable. Try again later.")

    return {
        "status": "success",
        "amount": amount,
        "from_currency": base,
        "to_currency": target,
        "converted_amount": round(amount * rate, 2),
        "rate": rate,
        "rate_date": data["date"],
    }


def _error(message: str) -> dict:
    return {"status": "error", "error_message": message}
