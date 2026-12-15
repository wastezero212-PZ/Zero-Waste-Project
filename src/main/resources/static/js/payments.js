/** Test payment API. The backend accepts only an order ID, never card details. */
import { getAuthToken } from './auth.js';

function orderId(value) {
    const id = String(value ?? '');
    if (!/^[1-9]\d*$/.test(id)) throw new Error('Nieprawidłowy numer zamówienia.');
    return id;
}

export class PaymentApiError extends Error {
    constructor(message, status) {
        super(message);
        this.name = 'PaymentApiError';
        this.status = status;
    }
}

async function requestPayment(method, id, { allowMissing = false } = {}) {
    const token = getAuthToken();
    if (!token) throw new PaymentApiError('Zaloguj się, aby zarządzać płatnościami.', 401);

    const response = await fetch(`/api/payments/${orderId(id)}${method === 'POST' ? '/pay' : ''}`, {
        method,
        headers: { Authorization: `Bearer ${token}` }
    });
    const body = await response.json().catch(() => null);
    const message = typeof body?.errors === 'string'
        ? body.errors
        : Array.isArray(body?.errors) ? body.errors.join(' ') : body?.message;

    // No payment record exists yet for a new or deferred order.
    if (allowMissing && response.status === 404 && /^Payment not found for order:/.test(message || '')) {
        return null;
    }
    if (!response.ok) {
        throw new PaymentApiError(message || `Błąd płatności (HTTP ${response.status}).`, response.status);
    }
    if (!body || !['PENDING', 'SUCCESS', 'FAILED'].includes(body.status)) {
        throw new Error('Serwer zwrócił nieprawidłowy status płatności.');
    }
    return body;
}

export function getOrderPayment(id) {
    return requestPayment('GET', id, { allowMissing: true });
}

/** A retry never creates a new order. First check whether payment already succeeded. */
export async function payForOrder(id) {
    const previous = await getOrderPayment(id);
    if (previous?.status === 'SUCCESS') return previous;

    try {
        return await requestPayment('POST', id);
    } catch (error) {
        // A previous attempt can succeed even if its HTTP response was lost.
        if (error instanceof PaymentApiError && error.status === 409) {
            const current = await getOrderPayment(id);
            if (current?.status === 'SUCCESS') return current;
        }
        throw error;
    }
}
