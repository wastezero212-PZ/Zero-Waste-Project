/** Shopping cart — TH2026GR2-63 (dodawanie), 64 (przeglądanie), 65 (zmiana ilości), 66 (usuwanie). */
import { clearAuthToken, getAuthToken } from './auth.js';

const CART_API = '/api/cart';
const CART_HASH = '#cart';
const money = new Intl.NumberFormat('pl-PL', { style: 'currency', currency: 'PLN' });
const escapeText = (value) => String(value ?? '').replace(/[&<>"']/g, (char) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
})[char]);
const numberId = (value) => /^[1-9]\d*$/.test(String(value ?? '')) ? String(value) : null;

const productName = (item) => item.productTitle || 'Produkt bez nazwy';

const ERROR_TRANSLATIONS = {
    'Not enough quantity of product in stock.': 'Brak wystarczającej ilości produktu w magazynie.',
    'Cannot add your own product to cart.': 'Nie możesz dodać do koszyka własnego produktu.'
};

let cart = null;
let requestSignIn = async () => null;
let currentUserId = null;
let toastTimer;

class AuthRequiredError extends Error {
    constructor() {
        super('Zaloguj się, aby korzystać z koszyka.');
        this.name = 'AuthRequiredError';
    }
}

function translateError(message) {
    if (!message) return null;
    if (ERROR_TRANSLATIONS[message]) return ERROR_TRANSLATIONS[message];
    if (/^Product not found/.test(message)) return 'Ten produkt nie jest już dostępny.';
    if (/^Cart item not found/.test(message)) return 'Tej pozycji nie ma już w koszyku.';
    return message;
}

function formatPrice(value) {
    const price = Number(value);
    return value != null && Number.isFinite(price) ? money.format(price) : '—';
}

async function cartRequest(method, path = '', payload) {
    const token = getAuthToken();
    if (!token) throw new AuthRequiredError();
    const response = await fetch(`${CART_API}${path}`, {
        method,
        headers: {
            Authorization: `Bearer ${token}`,
            ...(payload ? { 'Content-Type': 'application/json' } : {})
        },
        body: payload ? JSON.stringify(payload) : undefined
    });
    if (response.status === 401 || response.status === 403) {
        clearAuthToken();
        setCart(null);
        throw new AuthRequiredError();
    }
    const text = await response.text();
    let body = null;
    if (text) {
        try { body = JSON.parse(text); } catch { /* non-JSON body */ }
    }
    if (!response.ok) {
        const raw = typeof body?.errors === 'string' ? body.errors
            : Array.isArray(body?.errors) ? body.errors.join(' ') : null;
        throw new Error(translateError(raw) || `Operacja na koszyku nie powiodła się (HTTP ${response.status}).`);
    }
    return body;
}

async function submitOrders() {
    const token = getAuthToken();

    if (!token) {
        throw new AuthRequiredError();
    }

    const response = await fetch('/api/orders', {
        method: 'POST',
        headers: {
            Authorization: `Bearer ${token}`
        }
    });

    const body = await response.json().catch(() => null);

    if (!response.ok) {
        const message = typeof body?.errors === 'string'
            ? body.errors
            : Array.isArray(body?.errors)
                ? body.errors.join(' ')
                : body?.message;

        throw new Error(
            translateError(message)
            || `Nie udało się złożyć zamówienia (HTTP ${response.status}).`
        );
    }

    if (!Array.isArray(body)) {
        throw new Error('Nieprawidłowa odpowiedź serwera.');
    }

    return body;
}

function sortedItems(value) {
    return [...(value?.cartItems || [])].sort((a, b) => Number(a.id) - Number(b.id));
}

function cartTotal(value) {
    // Sum the lines so the summary stays correct even if the stored total is stale.
    const items = sortedItems(value);
    if (!items.length) return 0;
    return items.reduce((sum, item) => sum + (Number(item.totalPrice) || 0), 0);
}

function productsLabel(count) {
    const lastTwo = count % 100;
    const last = count % 10;
    if (count === 1) return 'produkt';
    if (last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14)) return 'produkty';
    return 'produktów';
}

function itemCount(value) {
    return sortedItems(value).reduce((sum, item) => sum + (Number(item.quantity) || 0), 0);
}

function setCart(value) {
    cart = value;
    document.dispatchEvent(new CustomEvent('cart:changed', { detail: { cart } }));
}

export function getCartItemCount() {
    return itemCount(cart);
}

export function setCurrentUser(user) {
    currentUserId = user?.id != null ? String(user.id) : null;
}

export function getCurrentUserId() {
    return currentUserId;
}

export async function loadCart() {
    if (!getAuthToken()) {
        setCart(null);
        return null;
    }
    const value = await cartRequest('GET');
    setCart(value);
    return value;
}

export function resetCart() {
    currentUserId = null;
    setCart(null);
}

async function withSignIn(action) {
    try {
        return await action();
    } catch (error) {
        if (!(error instanceof AuthRequiredError)) throw error;
        const token = await requestSignIn();
        if (!token) return null;
        return action();
    }
}

/** TH2026GR2-63: add a product to the cart (asks the user to sign in first if needed). */
export async function addToCart(productId, quantity = 1) {
    const id = numberId(productId);
    const amount = Number.parseInt(quantity, 10);
    if (!id) throw new Error('Nieprawidłowy identyfikator produktu.');
    if (!Number.isInteger(amount) || amount < 1) throw new Error('Podaj ilość co najmniej 1.');
    return withSignIn(async () => {
        const value = await cartRequest('POST', '/items', { productId: Number(id), quantity: amount });
        setCart(value);
        return value;
    });
}

/** TH2026GR2-65: change the quantity of a cart line. */
export async function updateCartItem(item, quantity) {
    const value = await cartRequest('PUT', `/items/${numberId(item.id)}`, {
        productId: item.productId,
        quantity
    });
    setCart(value);
    return value;
}

/** TH2026GR2-66: remove a line from the cart. */
export async function removeCartItem(item) {
    await cartRequest('DELETE', `/items/${numberId(item.id)}`);
    return loadCart();
}

export function showToast(message, { isError = false, actionLabel, actionHref, onAction } = {}) {
    let toast = document.querySelector('.cart-toast');
    if (!toast) {
        toast = document.createElement('div');
        toast.className = 'cart-toast';
        toast.setAttribute('role', 'status');
        toast.setAttribute('aria-live', 'polite');
        document.body.append(toast);
    }
    toast.replaceChildren();
    toast.dataset.state = isError ? 'error' : 'success';
    const text = document.createElement('span');
    text.textContent = message;
    toast.append(text);
    if (actionLabel) {
        const action = document.createElement(actionHref ? 'a' : 'button');
        action.className = 'cart-toast-action';
        action.textContent = actionLabel;
        if (actionHref) action.href = actionHref;
        else action.type = 'button';
        action.addEventListener('click', () => {
            toast.hidden = true;
            onAction?.();
        });
        toast.append(action);
    }
    toast.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { toast.hidden = true; }, 5000);
}

/**
 * TH2026GR2-63: handles "Dodaj do koszyka" buttons and forms rendered by the product views.
 * Markup contract: <button data-add-to-cart="ID"> or <form data-add-to-cart-form="ID"> with a "quantity" field.
 */
export function bindAddToCart(root) {
    async function handleAdd(productId, quantity, controls) {
        controls.forEach((control) => { control.disabled = true; });
        try {
            const value = await addToCart(productId, quantity);
            if (value) {
                showToast(`Dodano do koszyka (${quantity} szt.).`, { actionLabel: 'Zobacz koszyk →', actionHref: CART_HASH });
            }
        } catch (error) {
            showToast(error.message || 'Nie udało się dodać produktu do koszyka.', { isError: true });
        } finally {
            controls.forEach((control) => { control.disabled = false; });
        }
    }

    root.addEventListener('click', (event) => {
        const button = event.target.closest('button[data-add-to-cart]');
        if (!button || !root.contains(button)) return;
        event.preventDefault();
        handleAdd(button.dataset.addToCart, 1, [button]);
    });

    root.addEventListener('submit', (event) => {
        const form = event.target.closest('form[data-add-to-cart-form]');
        if (!form) return;
        event.preventDefault();
        const field = form.elements.quantity;
        if (field && !field.reportValidity()) return;
        const quantity = Number.parseInt(field?.value ?? '1', 10);
        handleAdd(form.dataset.addToCartForm, quantity, [...form.elements]);
    });
}

function cartItemRow(item) {
    const productId = numberId(item.productId);
    const title = escapeText(productName(item));
    const quantity = Number(item.quantity) || 1;
    const max = Number.isInteger(item.availableQuantity) && item.availableQuantity > 0 ? item.availableQuantity : null;
    const overStock = max != null && quantity > max;
    return `<li class="cart-item" data-item-id="${escapeText(item.id)}">
        <div class="product-art cart-item-art" aria-hidden="true">♻</div>
        <div class="cart-item-info">
            <h3>${productId ? `<a href="#product/${productId}">${title}</a>` : title}</h3>
            <p class="cart-item-unit">${formatPrice(item.productPrice)} / szt.</p>
            ${max != null ? `<p class="cart-item-stock">Dostępne: ${max} szt.</p>` : ''}
            ${overStock ? '<p class="cart-item-error" role="alert">W magazynie jest mniej sztuk niż w koszyku. Zmniejsz ilość.</p>' : ''}
            ${productId ? `<a class="product-link" href="#product/${productId}" aria-label="Zobacz produkt: ${title}">Zobacz produkt →</a>` : ''}
            <p class="cart-item-error" data-item-error role="alert" hidden></p>
        </div>
        <div class="cart-qty" role="group" aria-label="Ilość: ${title}">
            <button type="button" class="cart-qty-button" data-qty-step="-1" aria-label="Zmniejsz ilość" ${quantity <= 1 ? 'disabled' : ''}>−</button>
            <input class="cart-qty-input" type="number" name="quantity" inputmode="numeric" min="1" ${max != null ? `max="${max}"` : ''} step="1" value="${quantity}" aria-label="Ilość">
            <button type="button" class="cart-qty-button" data-qty-step="1" aria-label="Zwiększ ilość" ${max != null && quantity >= max ? 'disabled' : ''}>+</button>
        </div>
        <strong class="cart-item-total">${formatPrice(item.totalPrice)}</strong>
        <button type="button" class="cart-remove" data-remove-item aria-label="Usuń ${title} z koszyka">Usuń</button>
    </li>`;
}

/** TH2026GR2-64: cart page rendered under #cart. */
export function mountCartView(container) {
    let renderNumber = 0;

    function renderSignedOut() {
        container.innerHTML = `<section class="cart" aria-labelledby="cart-heading">
            <div class="catalogue-heading"><h2 id="cart-heading">Koszyk</h2></div>
            <p class="cart-empty">Zaloguj się, aby zobaczyć swój koszyk.</p>
            <div class="cart-empty-actions">
                <button type="button" class="filter-button" data-cart-sign-in>Zaloguj się</button>
                <a class="text-button" href="#products">Przeglądaj produkty</a>
            </div>
        </section>`;
        container.querySelector('[data-cart-sign-in]').addEventListener('click', async () => {
            const token = await requestSignIn();
            if (token && location.hash === CART_HASH) render();
        });
    }

    function renderCart(value) {
        const items = sortedItems(value);
        const count = itemCount(value);
        if (!items.length) {
            container.innerHTML = `<section class="cart" aria-labelledby="cart-heading">
                <div class="catalogue-heading"><h2 id="cart-heading">Koszyk</h2></div>
                <p class="cart-empty">Twój koszyk jest pusty.</p>
                <div class="cart-empty-actions"><a class="filter-button" href="#products">Przeglądaj produkty</a></div>
            </section>`;
            return;
        }
        container.innerHTML = `<section class="cart" aria-labelledby="cart-heading">
            <div class="catalogue-heading"><h2 id="cart-heading">Koszyk</h2>
                <span class="catalogue-count">${count} ${productsLabel(count)}</span></div>
            <ul class="cart-items">${items.map(cartItemRow).join('')}</ul>
            <div class="cart-summary">
                <a class="back-link" href="#products">← Kontynuuj zakupy</a>
                <div class="cart-total">
                    <span>Razem</span>
                    <strong data-cart-total>${formatPrice(cartTotal(value))}</strong>
                </div>
                <button type="button" class="filter-button" data-submit-order>
        Złóż zamówienie
                </button>
            </div>
        </section>`;
    }

    async function render() {
        const current = ++renderNumber;
        if (!getAuthToken()) {
            renderSignedOut();
            return;
        }
        container.innerHTML = '<p class="catalogue-status" role="status">Ładowanie koszyka…</p>';
        try {
            const value = await loadCart();
            if (current !== renderNumber || location.hash !== CART_HASH) return;
            renderCart(value);
        } catch (error) {
            if (current !== renderNumber || location.hash !== CART_HASH) return;
            if (error instanceof AuthRequiredError) {
                renderSignedOut();
                return;
            }
            container.innerHTML = '';
            const message = document.createElement('p');
            message.className = 'catalogue-status';
            message.setAttribute('role', 'alert');
            message.textContent = `${error.message} Spróbuj ponownie.`;
            const retry = document.createElement('button');
            retry.className = 'text-button';
            retry.type = 'button';
            retry.textContent = 'Ponów próbę';
            retry.addEventListener('click', render);
            container.append(message, retry);
        }
    }

    function findItem(row) {
        const id = row?.dataset.itemId;
        return sortedItems(cart).find((item) => String(item.id) === id);
    }

    function setRowBusy(row, busy) {
        row.classList.toggle('is-busy', busy);
        row.querySelectorAll('button, input').forEach((control) => { control.disabled = busy; });
    }

    function showRowError(row, message) {
        const error = row.querySelector('[data-item-error]');
        error.textContent = message;
        error.hidden = false;
    }

    async function changeQuantity(row, quantity) {
        const item = findItem(row);
        if (!item) return;
        const input = row.querySelector('.cart-qty-input');
        const max = Number(input.max) || Infinity;
        if (!Number.isInteger(quantity) || quantity < 1) {
            input.value = item.quantity;
            showRowError(row, 'Ilość musi wynosić co najmniej 1. Aby usunąć produkt, użyj przycisku „Usuń”.');
            return;
        }
        if (quantity > max) {
            input.value = item.quantity;
            showRowError(row, `Maksymalnie możesz zamówić ${max} szt.`);
            return;
        }
        if (quantity === item.quantity) return;
        setRowBusy(row, true);
        try {
            renderCart(await updateCartItem(item, quantity));
            container.querySelector(`[data-item-id="${CSS.escape(String(item.id))}"] .cart-qty-input`)?.focus();
        } catch (error) {
            if (error instanceof AuthRequiredError) { renderSignedOut(); return; }
            setRowBusy(row, false);
            input.value = item.quantity;
            showRowError(row, error.message);
        }
    }

    async function removeItem(row) {
        const item = findItem(row);
        if (!item) return;
        setRowBusy(row, true);
        try {
            const value = await removeCartItem(item);
            renderCart(value);
            showToast(`Usunięto „${productName(item)}” z koszyka.`, {
                actionLabel: 'Cofnij',
                onAction: async () => {
                    try {
                        await addToCart(item.productId, item.quantity);
                        if (location.hash === CART_HASH) renderCart(cart);
                    } catch (error) {
                        showToast(error.message || 'Nie udało się przywrócić produktu.', { isError: true });
                    }
                }
            });
            container.querySelector('.cart-remove, .cart-empty-actions a')?.focus();
        } catch (error) {
            if (error instanceof AuthRequiredError) { renderSignedOut(); return; }
            setRowBusy(row, false);
            showRowError(row, error.message);
        }
    }

    container.addEventListener('click', async (event) => {
        if (location.hash !== CART_HASH) return;

        const orderButton = event.target.closest('[data-submit-order]');

        if (orderButton) {
            if (orderButton.disabled) return;

            orderButton.disabled = true;
            orderButton.textContent = 'Składanie zamówienia...';

            try {
                const orders = await submitOrders();

                showToast(
                    `Zamówienie złożone pomyślnie. Utworzono zamówień: ${orders.length}.`
                );

                await render();
            } catch (error) {
                showToast(
                    error.message || 'Nie udało się złożyć zamówienia.',
                    { isError: true }
                );

                orderButton.disabled = false;
                orderButton.textContent = 'Złóż zamówienie';
            }

            return;
        }

        const row = event.target.closest('.cart-item');
        if (!row) return;

        const step = event.target.closest('[data-qty-step]');

        if (step) {
            const item = findItem(row);
            if (item) changeQuantity(
                row,
                item.quantity + Number(step.dataset.qtyStep)
            );
            return;
        }

        if (event.target.closest('[data-remove-item]')) {
            removeItem(row);
        }
    });

    container.addEventListener('change', (event) => {
        if (location.hash !== CART_HASH || !event.target.matches('.cart-qty-input')) return;
        const raw = event.target.value.trim();
        changeQuantity(event.target.closest('.cart-item'), /^\d+$/.test(raw) ? Number(raw) : NaN);
    });

    return { render };
}

export function isCartRoute() {
    return location.hash === CART_HASH;
}

/** Wires the cart into the page: nav badge, #cart route and add-to-cart buttons. */
export function initCart({ container, cartLink, signIn }) {
    requestSignIn = signIn;
    const view = mountCartView(container);
    bindAddToCart(container);

    const badge = cartLink.querySelector('[data-cart-count]');
    function updateBadge() {
        const count = getCartItemCount();
        badge.textContent = String(count);
        badge.hidden = count === 0;
        cartLink.setAttribute('aria-label', count ? `Koszyk, ${count} szt.` : 'Koszyk');
        cartLink.classList.toggle('is-active', isCartRoute());
    }
    document.addEventListener('cart:changed', updateBadge);
    window.addEventListener('hashchange', () => {
        updateBadge();
        if (isCartRoute()) view.render();
    });
    updateBadge();
    if (isCartRoute()) view.render();
    return view;
}
