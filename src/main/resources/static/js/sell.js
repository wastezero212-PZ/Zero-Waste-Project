/** New product form — TH2026GR2-111. */
import { clearAuthToken, getAuthToken } from './auth.js';
import { showToast } from './cart.js';

const API = '/api';
const SELL_HASH = '#sell';

class AuthRequiredError extends Error {}

const guestMarkup = `<section class="sell" aria-labelledby="sell-heading">
    <div class="catalogue-heading"><h2 id="sell-heading">Wystaw produkt</h2></div>
    <p class="cart-empty">Zaloguj się, aby wystawić produkt.</p>
    <div class="cart-empty-actions">
        <button type="button" class="filter-button" data-sell-sign-in>Zaloguj się</button>
        <a class="text-button" href="#products">Przeglądaj produkty</a>
    </div>
</section>`;

// Length limits match the VARCHAR(255) columns in the products table.
const formMarkup = `<section class="sell" aria-labelledby="sell-heading">
    <div class="catalogue-heading"><h2 id="sell-heading">Wystaw produkt</h2></div>
    <form class="sell-form">
        <label class="sell-field">Nazwa produktu
            <input name="title" type="text" maxlength="255" autocomplete="off" required>
        </label>
        <label class="sell-field">Opis (opcjonalnie)
            <textarea name="description" rows="4" maxlength="255"></textarea>
        </label>
        <div class="sell-row">
            <label class="sell-field">Cena (zł)
                <input name="price" type="text" inputmode="decimal" autocomplete="off" placeholder="np. 49,99" required>
            </label>
            <label class="sell-field">Liczba sztuk
                <input name="quantity" type="number" min="1" max="999999" step="1" value="1" inputmode="numeric" required>
            </label>
        </div>
        <div class="sell-location">
            <label class="sell-field">Lokalizacja (szerokość, długość geograficzna)
                <input name="location" type="text" autocomplete="off" placeholder="np. 52.230, 21.012" required>
            </label>
            <button class="text-button" type="button" data-sell-locate>Użyj mojej lokalizacji</button>
            <p class="sell-hint" data-sell-location-hint role="status">Możesz też wkleić współrzędne skopiowane z Map Google.</p>
        </div>
        <fieldset class="sell-categories">
            <legend>Kategorie (opcjonalnie)</legend>
            <div data-sell-categories>Ładowanie kategorii…</div>
        </fieldset>
        <p class="sell-error" data-sell-error role="alert" hidden></p>
        <div class="sell-actions">
            <button class="filter-button" type="submit">Wystaw produkt</button>
            <a class="reset-link" href="#products">Anuluj</a>
        </div>
    </form>
</section>`;

/** Accepts both "49,99" and "49.99"; returns null when the value is not a valid price. */
function parsePrice(value) {
    const text = String(value ?? '').replace(/\s/g, '').replace(',', '.');
    return /^\d{1,9}(\.\d{1,2})?$/.test(text) ? Number(text) : null;
}

/** Parses "52.2297, 21.0122" (Google Maps format). Decimals are required, so "52,23" is not read as two numbers. */
function parseLocation(value) {
    const match = /^\s*(-?\d{1,2}\.\d+)\s*[,;\s]\s*(-?\d{1,3}\.\d+)\s*$/.exec(String(value ?? ''));
    if (!match) return null;
    const latitude = Number(match[1]);
    const longitude = Number(match[2]);
    return Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180 ? { latitude, longitude } : null;
}

async function fetchCategories() {
    const response = await fetch(`${API}/categories?size=100&sort=name,asc`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return (await response.json()).content || [];
}

async function createProduct(product) {
    const token = getAuthToken();
    if (!token) throw new AuthRequiredError();
    const response = await fetch(`${API}/products`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
        body: JSON.stringify(product)
    });
    if (response.status === 401 || response.status === 403) {
        clearAuthToken();
        throw new AuthRequiredError();
    }
    const body = await response.json().catch(() => null);
    if (!response.ok) {
        const details = Array.isArray(body?.errors) ? body.errors.join(', ') : body?.errors;
        throw new Error(`Nie udało się wystawić produktu (${details || `HTTP ${response.status}`}).`);
    }
    return body;
}

function readProduct(form) {
    const { title, price, quantity, location: place } = form.elements;
    const name = title.value.trim();
    const amount = parsePrice(price.value);
    const position = parseLocation(place.value);
    title.setCustomValidity(name ? '' : 'Podaj nazwę produktu.');
    price.setCustomValidity(amount == null ? 'Podaj cenę, np. 49,99.' : '');
    place.setCustomValidity(position ? '' : 'Podaj współrzędne, np. 52.230, 21.012.');
    if (!form.reportValidity()) return null;
    return {
        title: name,
        description: form.elements.description.value.trim(),
        price: amount,
        quantity: Number(quantity.value),
        ...position,
        categoryIds: new FormData(form).getAll('category').map(Number)
    };
}

/** Fills in the browser position, rounded to about 100 m so the exact address is not revealed. */
function bindLocate(form) {
    const button = form.querySelector('[data-sell-locate]');
    const hint = form.querySelector('[data-sell-location-hint]');
    const field = form.elements.location;

    button.addEventListener('click', () => {
        if (!navigator.geolocation) {
            hint.textContent = 'Przeglądarka nie udostępnia lokalizacji. Wpisz współrzędne ręcznie.';
            return;
        }
        button.disabled = true;
        hint.textContent = 'Pobieranie lokalizacji…';
        navigator.geolocation.getCurrentPosition(({ coords }) => {
            field.value = `${coords.latitude.toFixed(3)}, ${coords.longitude.toFixed(3)}`;
            field.setCustomValidity('');
            hint.textContent = 'Wpisano przybliżoną lokalizację (ok. 100 m).';
            button.disabled = false;
        }, () => {
            hint.textContent = 'Nie udało się pobrać lokalizacji. Wpisz współrzędne ręcznie.';
            button.disabled = false;
        }, { timeout: 10000 });
    });
}

export function mountSell(container, { signIn }) {
    let active = true;
    let shownSignedIn = null;

    function renderGuest() {
        container.innerHTML = guestMarkup;
        container.querySelector('[data-sell-sign-in]').addEventListener('click', signIn);
    }

    async function renderCategories(target) {
        try {
            const categories = await fetchCategories();
            if (!categories.length) {
                target.textContent = 'Brak dostępnych kategorii.';
                return;
            }
            target.replaceChildren(...categories.map((category) => {
                const label = document.createElement('label');
                const checkbox = document.createElement('input');
                checkbox.type = 'checkbox';
                checkbox.name = 'category';
                checkbox.value = category.id;
                label.append(checkbox, category.name);
                return label;
            }));
        } catch {
            target.textContent = 'Nie udało się załadować kategorii. Możesz wystawić produkt bez nich.';
        }
    }

    function renderForm() {
        container.innerHTML = formMarkup;
        const form = container.querySelector('.sell-form');
        const error = form.querySelector('[data-sell-error]');
        const submitButton = form.querySelector('[type="submit"]');
        bindLocate(form);
        renderCategories(form.querySelector('[data-sell-categories]'));

        function showError(message) {
            error.textContent = message;
            error.hidden = !message;
        }

        // A custom error blocks the next submit until it is cleared.
        form.addEventListener('input', (event) => event.target.setCustomValidity(''));

        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (submitButton.disabled) return;
            const product = readProduct(form);
            if (!product) return;
            showError('');
            submitButton.disabled = true;
            try {
                let created;
                try {
                    created = await createProduct(product);
                } catch (failure) {
                    // The session expired: sign in again without losing the filled-in form.
                    if (!(failure instanceof AuthRequiredError) || !await signIn()) throw failure;
                    created = await createProduct(product);
                }
                showToast(`Wystawiono „${created.title}”.`, active ? {} : {
                    actionLabel: 'Zobacz produkt →',
                    actionHref: `#product/${created.id}`
                });
                if (active) location.hash = `#product/${created.id}`;
            } catch (failure) {
                const message = failure instanceof AuthRequiredError
                    ? 'Zaloguj się, aby wystawić produkt.'
                    : failure instanceof TypeError
                        ? 'Brak połączenia z serwerem. Spróbuj ponownie.'
                        : failure.message;
                if (active) showError(message);
                else showToast(message, { isError: true });
            } finally {
                submitButton.disabled = false;
            }
        });
    }

    /** Re-renders only when the sign-in state changed, so a filled-in form is not lost. */
    function refresh() {
        const signedIn = Boolean(getAuthToken());
        if (!active || signedIn === shownSignedIn) return;
        shownSignedIn = signedIn;
        if (signedIn) renderForm();
        else renderGuest();
    }

    refresh();
    return { refresh, destroy() { active = false; } };
}

export function isSellRoute() {
    return location.hash === SELL_HASH;
}
