/** Shopping cart — TH2026GR2-63 (dodawanie), 64 (przeglądanie), 65 (zmiana ilości), 66 (usuwanie). */
import { clearAuthToken, getAuthToken } from './auth.js';
import { payForOrder } from './payments.js';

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
    let checkoutProcessing = false;
    let checkoutOrders = null;
    let checkoutOwnerToken = null;
    let paymentChoice = 'card';
    let paymentWasRetried = false;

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
                <button type="button" class="filter-button" data-open-checkout>Przejdź do płatności</button>
            </div>
        </section>`;
    }

    /** Checkout appears before POST /api/orders; no card fields are sent to any API. */
    function renderCheckout(value) {
        const items = sortedItems(value);
        if (!items.length) {
            renderCart(value);
            return;
        }
        container.innerHTML = `<section class="cart checkout-view" aria-labelledby="checkout-heading">
            <div class="catalogue-heading">
                <div>
                    <p class="checkout-eyebrow">Krok 2 z 2 · Zamówienie</p>
                    <h2 id="checkout-heading">Finalizacja zamówienia</h2>
                </div>
                <span class="catalogue-count">${itemCount(value)} ${productsLabel(itemCount(value))}</span>
            </div>
            <div class="checkout-layout">
                <form class="checkout-form" data-checkout-form autocomplete="off">
                    <fieldset class="checkout-methods">
                        <legend>Wybierz sposób płatności</legend>
                        <label class="checkout-option">
                            <input type="radio" name="paymentMethod" value="card" ${paymentChoice === 'card' ? 'checked' : ''}>
                            <span><strong>Karta testowa</strong><small>Natychmiastowa symulacja płatności</small></span>
                        </label>
                        <label class="checkout-option">
                            <input type="radio" name="paymentMethod" value="later" ${paymentChoice === 'later' ? 'checked' : ''}>
                            <span><strong>Zapłacę później</strong><small>Złóż zamówienie bez uruchamiania płatności</small></span>
                        </label>
                    </fieldset>
                    <div class="checkout-card-fields" data-card-fields ${paymentChoice !== 'card' ? 'hidden' : ''}>
                        <h3>Dane karty testowej</h3>
                        <p class="checkout-notice">Wyłącznie symulacja. Użyj podanych fikcyjnych danych. Nigdy nie wpisuj prawdziwego numeru karty ani CVV. Dane z formularza nie są przesyłane ani zapisywane.</p>
                        <label>Numer karty testowej
                            <input name="cardNumber" type="text" inputmode="numeric" autocomplete="off"
                                placeholder="4242 4242 4242 4242" maxlength="19" required
                                pattern="4242[ ]?4242[ ]?4242[ ]?4242" title="Wpisz testowy numer 4242 4242 4242 4242">
                        </label>
                        <div class="checkout-card-row">
                            <label>Ważna do (test)
                                <input name="expiry" type="text" inputmode="numeric" autocomplete="off"
                                    placeholder="12/30" maxlength="5" required pattern="12/30" title="Wpisz testową datę 12/30">
                            </label>
                            <label>CVV (test)
                                <input name="cvv" type="text" inputmode="numeric" autocomplete="off"
                                    placeholder="123" maxlength="3" required pattern="123" title="Wpisz testowy kod 123">
                            </label>
                        </div>
                        <p class="checkout-test-values">Dane do demonstracji: <strong>4242 4242 4242 4242</strong> · <strong>12/30</strong> · <strong>123</strong></p>
                    </div>
                    <p class="checkout-error" data-checkout-error role="alert" hidden></p>
                    <div class="checkout-actions">
                        <button type="button" class="checkout-secondary-button" data-checkout-back>← Wróć do koszyka</button>
                        <button type="submit" class="filter-button" data-checkout-confirm>${paymentChoice === 'card' ? 'Zamów i zapłać testowo' : 'Potwierdź zamówienie'}</button>
                    </div>
                    <p class="checkout-footnote">Utworzenie zamówienia zmniejsza stan magazynowy i opróżnia koszyk. Płatność testowa jest osobnym krokiem.</p>
                </form>
                <aside class="checkout-summary" aria-label="Podsumowanie koszyka">
                    <h3>Twoje zamówienie</h3>
                    <ul>${items.map(item => `<li><span>${escapeText(item.productTitle || `Produkt #${item.productId}`)} <small>× ${Number(item.quantity) || 1}</small></span><strong>${formatPrice(item.totalPrice)}</strong></li>`).join('')}</ul>
                    <div class="checkout-summary-total"><span>Łącznie</span><strong>${formatPrice(cartTotal(value))}</strong></div>
                </aside>
            </div>
        </section>`;
        updateMethodFields(container.querySelector('[data-checkout-form]'));
        container.querySelector('input[name="paymentMethod"]:checked')?.focus();
    }

    function updateMethodFields(form) {
        const isCard = form.elements.paymentMethod.value === 'card';
        const fields = form.querySelector('[data-card-fields]');
        fields.hidden = !isCard;
        fields.querySelectorAll('input').forEach(input => { input.disabled = !isCard; });
        form.querySelector('[data-checkout-confirm]').textContent = isCard
            ? 'Zamów i zapłać testowo' : 'Potwierdź zamówienie';
    }

    function showCheckoutError(form, message) {
        const error = form.querySelector('[data-checkout-error]');
        error.textContent = message;
        error.hidden = false;
    }

    const paymentDescriptions = {
        SUCCESS: ['Opłacono testowo', 'success'],
        FAILED: ['Płatność testowa odrzucona', 'error'],
        ERROR: ['Nie udało się potwierdzić płatności', 'error'],
        PENDING: ['Trwa sprawdzanie płatności…', 'pending'],
        LATER: ['Nieopłacone — płatność później', 'pending']
    };

    function renderCheckoutResult() {
        if (!checkoutOrders || location.hash !== CART_HASH || getAuthToken() !== checkoutOwnerToken) return;
        const paid = checkoutOrders.filter(order => order.status === 'SUCCESS').length;
        const complete = checkoutOrders.every(order => !order.processing);
        const allPaid = checkoutOrders.every(order => order.status === 'SUCCESS');
        container.innerHTML = `<section class="cart checkout-result" aria-labelledby="checkout-result-heading">
            <p class="checkout-eyebrow">Podsumowanie zakupu</p>
            <h2 id="checkout-result-heading">${allPaid ? (checkoutOrders.length === 1 ? 'Zamówienie opłacone' : 'Zamówienia opłacone') : (checkoutOrders.length === 1 ? 'Zamówienie zostało utworzone' : 'Zamówienia zostały utworzone')}</h2>
            <p class="checkout-result-intro">${paymentWasRetried ? 'Zaktualizowano status płatności dla istniejącego zamówienia.' : `Utworzono ${checkoutOrders.length} ${checkoutOrders.length === 1 ? 'zamówienie' : 'zamówień'}.`} ${allPaid ? 'Wszystkie płatności testowe zakończyły się powodzeniem.' : 'Sprawdź status każdej płatności poniżej.'}</p>
            <ul class="checkout-result-list">${checkoutOrders.map(order => {
                const [label, kind] = paymentDescriptions[order.status] || paymentDescriptions.ERROR;
                return `<li>
                    <div><strong>Zamówienie #${escapeText(order.id)}</strong><small>${formatPrice(order.totalPrice)}</small></div>
                    <div class="checkout-result-payment"><span class="checkout-payment-status" data-status="${kind}">${label}</span>
                    ${order.error ? `<p class="checkout-error-inline">${escapeText(order.error)}</p>` : ''}
                    ${['ERROR','FAILED','LATER'].includes(order.status) && !checkoutProcessing ? `<button type="button" class="checkout-secondary-button" data-retry-payment="${escapeText(order.id)}">Zapłać testowo / ponów</button>` : ''}
                    </div>
                </li>`;
            }).join('')}</ul>
            ${!complete ? '<p class="checkout-notice" role="status">Przetwarzanie płatności testowych…</p>' : ''}
            ${paid && paid !== checkoutOrders.length ? `<p class="checkout-footnote">Opłacono ${paid} z ${checkoutOrders.length} zamówień. Ponowienie dotyczy tylko nieopłaconego zamówienia.</p>` : ''}
            <div class="checkout-actions">
                <a class="filter-button checkout-link-button" href="#orders">Moje zamówienia</a>
                <button type="button" class="checkout-secondary-button" data-checkout-done ${checkoutProcessing ? 'disabled' : ''}>Wróć do koszyka</button>
            </div>
        </section>`;
    }

    async function processPayment(order) {
        if (checkoutOwnerToken !== getAuthToken()) return;
        order.processing = true;
        order.status = 'PENDING';
        order.error = '';
        renderCheckoutResult();
        try {
            const result = await payForOrder(order.id);
            order.status = result.status;
            if (result.status !== 'SUCCESS') {
                order.error = 'Symulator odrzucił płatność. Możesz ponowić próbę później.';
            }
        } catch (error) {
            order.status = 'ERROR';
            order.error = error.message || 'Błąd komunikacji z serwerem płatności.';
        } finally {
            order.processing = false;
            renderCheckoutResult();
        }
    }

    async function confirmCheckout(form) {
        if (checkoutProcessing || checkoutOrders) return;
        const method = form.elements.paymentMethod.value;
        if (method === 'card') {
            // Fixed demo values only. They are never put in a request body or browser storage.
            const digits = form.elements.cardNumber.value.replace(/\s/g, '');
            if (digits !== '4242424242424242'
                || form.elements.expiry.value !== '12/30'
                || form.elements.cvv.value !== '123') {
                showCheckoutError(form, 'Użyj wyłącznie przykładowych danych karty podanych w formularzu.');
                return;
            }
        }
        checkoutProcessing = true;
        form.querySelectorAll('button, input').forEach(control => { control.disabled = true; });
        form.querySelector('[data-checkout-confirm]').textContent = 'Tworzenie zamówienia…';
        try {
            const orders = await submitOrders();
            if (!orders.length || orders.some(order => !numberId(order.id))) {
                throw new Error('Serwer zwrócił nieprawidłową listę zamówień.');
            }
            checkoutOwnerToken = getAuthToken();
            paymentWasRetried = false;
            checkoutOrders = orders.map(order => ({
                id: order.id,
                totalPrice: order.totalPrice,
                status: method === 'later' ? 'LATER' : 'PENDING',
                processing: method === 'card',
                error: ''
            }));
            // Orders consumed the cart on the server; update the navigation badge now.
            setCart(null);
            // Clear card fields from the DOM before interacting with the payment API.
            form.reset();
            renderCheckoutResult();
            if (method === 'card') {
                for (const order of checkoutOrders) await processPayment(order);
            }
            // Don't re-create orders on payment failure: retry via /api/payments/{id}/pay.
        } catch (error) {
            if (!checkoutOrders) {
                showCheckoutError(form, `${error.message || 'Nie udało się utworzyć zamówienia.'} Sprawdź historię zakupów przed ponowieniem.`);
                form.querySelectorAll('button, input').forEach(control => { control.disabled = false; });
                updateMethodFields(form);
            }
        } finally {
            checkoutProcessing = false;
            if (checkoutOrders) renderCheckoutResult();
            else {
                const button = form.querySelector('[data-checkout-confirm]');
                if (button) button.textContent = method === 'card' ? 'Zamów i zapłać testowo' : 'Potwierdź zamówienie';
            }
        }
    }

    async function render() {
        const current = ++renderNumber;
        if (!getAuthToken() || (checkoutOrders && checkoutOwnerToken !== getAuthToken())) {
            checkoutOrders = null;
            checkoutOwnerToken = null;
            checkoutProcessing = false;
        }
        if (!getAuthToken()) {
            renderSignedOut();
            return;
        }
        if (checkoutOrders) {
            renderCheckoutResult();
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

        if (event.target.closest('[data-open-checkout]')) {
            if (checkoutProcessing || checkoutOrders) return;
            renderCheckout(cart);
            return;
        }

        if (event.target.closest('[data-checkout-back]')) {
            if (!checkoutProcessing && !checkoutOrders) renderCart(cart);
            return;
        }

        if (event.target.closest('[data-checkout-done]')) {
            if (checkoutProcessing) return;
            checkoutOrders = null;
            paymentWasRetried = false;
            await render();
            return;
        }

        const retryButton = event.target.closest('[data-retry-payment]');
        if (retryButton && !checkoutProcessing && checkoutOrders) {
            const order = checkoutOrders.find(item => String(item.id) === retryButton.dataset.retryPayment);
            if (order && order.status !== 'SUCCESS') {
                paymentWasRetried = true;
                checkoutProcessing = true;
                try { await processPayment(order); }
                finally { checkoutProcessing = false; renderCheckoutResult(); }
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

    container.addEventListener('submit', (event) => {
        const form = event.target.closest('[data-checkout-form]');
        if (!form || location.hash !== CART_HASH) return;
        event.preventDefault();
        if (!form.reportValidity()) return;
        confirmCheckout(form);
    });

    container.addEventListener('change', (event) => {
        if (location.hash !== CART_HASH) return;
        if (event.target.matches('[data-checkout-form] input[name="paymentMethod"]')) {
            paymentChoice = event.target.value;
            updateMethodFields(event.target.form);
            return;
        }
        if (!event.target.matches('.cart-qty-input')) return;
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
