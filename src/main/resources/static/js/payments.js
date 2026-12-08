
import { getAuthToken } from "./auth.js";

async function paymentRequest(orderId, method = "GET") {
    const token = getAuthToken();

    if (!token) {
        throw new Error(
            "Musisz się zalogować, aby korzystać z płatności."
        );
    }

    const url = method === "POST"
        ? `/api/payments/${orderId}/pay`
        : `/api/payments/${orderId}`;

    const response = await fetch(url, {
        method,
        headers: {
            Authorization: `Bearer ${token}`
        }
    });

    if (method === "GET" && response.status === 404) {
        return null;
    }

    const body = await response.json().catch(() => null);

    if (!response.ok) {
        if (response.status === 409) {
            throw new Error(
                "To zamówienie zostało już opłacone."
            );
        }

        const message = typeof body?.errors === "string"
            ? body.errors
            : Array.isArray(body?.errors)
                ? body.errors.join(" ")
                : body?.message;

        throw new Error(
            message || `Błąd płatności (HTTP ${response.status}).`
        );
    }

    if (!body) {
        throw new Error(
            "Serwer nie zwrócił danych płatności."
        );
    }

    return body;
}

export function getOrderPayment(orderId) {
    return paymentRequest(orderId);
}

export function payForOrder(orderId) {
    return paymentRequest(orderId, "POST");
}
