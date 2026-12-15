const API = "/api/products";
const money = new Intl.NumberFormat("pl-PL", { style: "currency", currency: "PLN" });
const coordinateFormat = new Intl.NumberFormat("pl-PL", {
    maximumFractionDigits: 5
});
const escapeText = (value) => String(value ?? "").replace(/[&<>"']/g, (char) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
})[char]);

function formatPrice(value) {
    const price = Number(value);
    return value != null && Number.isFinite(price) ? money.format(price) : "Cena niepodana";
}

function formatDistance(value) {
    const distance = Number(value);
    if (value == null || !Number.isFinite(distance)) return "";
    return distance < 1000
        ? `${Math.round(distance)} m`
        : `${(distance / 1000).toLocaleString("pl-PL", { maximumFractionDigits: 1 })} km`;
}

function locationLink(latitude, longitude) {
    const url = new URL("https://www.openstreetmap.org/");
    url.searchParams.set("mlat", latitude);
    url.searchParams.set("mlon", longitude);
    url.hash = `map=16/${latitude}/${longitude}`;
    return url.href;
}

function renderResults(results, isNearby) {
    if (!results.length) return '<p class="location-empty">Nie znaleziono produktów w tym obszarze.</p>';

    return `<div class="location-results-grid">${results.map((product) => {
        const latitude = Number(product.latitude);
        const longitude = Number(product.longitude);
        const hasCoordinates = Number.isFinite(latitude) && Number.isFinite(longitude);
        const productId = /^[1-9]\d*$/.test(String(product.id ?? "")) ? String(product.id) : null;
        const distance = isNearby ? formatDistance(product.distanceMeters) : "";

        return `<article class="location-result-card">
            <div class="location-result-heading">
                <h3>${productId
                    ? `<a href="#product/${productId}">${escapeText(product.title || "Produkt bez nazwy")}</a>`
                    : escapeText(product.title || "Produkt bez nazwy")}</h3>
                <strong>${formatPrice(product.price)}</strong>
            </div>
            <p class="location-result-meta">${Number(product.quantity) || 0} szt. dostępne${distance ? ` · ${escapeText(distance)}` : ""}</p>
            ${hasCoordinates
                ? `<a class="location-map-link" href="${escapeText(locationLink(latitude, longitude))}" target="_blank" rel="noopener noreferrer">
                    ${coordinateFormat.format(latitude)}, ${coordinateFormat.format(longitude)} · Otwórz mapę
                </a>`
                : '<span class="location-result-meta">Brak współrzędnych</span>'}
        </article>`;
    }).join("")}</div>`;
}

export function mountLocations(container) {
    let controller;
    let requestNumber = 0;
    container.innerHTML = `<section class="location-view" aria-labelledby="location-heading">
        <div class="location-heading">
            <p class="eyebrow">Odkrywaj lokalnie</p>
            <h2 id="location-heading">Produkty w Twojej okolicy</h2>
            <p>Wyszukaj dostępne produkty według odległości albo przeglądaj wybrany obszar.</p>
        </div>
        <form class="location-filters" id="location-filters">
            <label>Sposób wyszukiwania
                <select name="mode">
                    <option value="nearby">W promieniu od lokalizacji</option>
                    <option value="map">W granicach obszaru</option>
                </select>
            </label>
            <label>Szerokość geograficzna
                <input name="lat" type="number" min="-90" max="90" step="any" placeholder="np. 52.2297" required>
            </label>
            <label>Długość geograficzna
                <input name="lon" type="number" min="-180" max="180" step="any" placeholder="np. 21.0122" required>
            </label>
            <label><span data-radius-label>Promień (m)</span>
                <input name="radius" type="number" min="100" max="50000" step="100" value="3000" required>
            </label>
            <div class="location-form-actions">
                <button class="filter-button" type="submit">Szukaj produktów</button>
                <button class="text-button" type="button" data-use-location>Użyj mojej lokalizacji</button>
            </div>
        </form>
        <div class="location-results" data-location-results aria-live="polite">
            <p class="location-status" role="status">Podaj współrzędne lub użyj swojej lokalizacji, aby znaleźć produkty.</p>
        </div>
    </section>`;

    const form = container.querySelector("#location-filters");
    const resultsContainer = container.querySelector("[data-location-results]");
    const modeSelect = form.elements.mode;
    const radiusLabel = form.querySelector("[data-radius-label]");
    const submitButton = form.querySelector('[type="submit"]');
    const geolocationButton = form.querySelector("[data-use-location]");

    function setStatus(message, isError = false) {
        const status = document.createElement("p");
        status.className = "location-status";
        status.setAttribute("role", isError ? "alert" : "status");
        status.textContent = message;
        resultsContainer.replaceChildren(status);
    }

    function updateRadiusLabel() {
        radiusLabel.textContent = modeSelect.value === "map"
            ? "Półszerokość obszaru (m)"
            : "Promień (m)";
    }

    async function search(latitude, longitude, radius, mode) {
        if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90
            || !Number.isFinite(longitude) || longitude < -180 || longitude > 180
            || !Number.isFinite(radius) || radius < 100 || radius > 50000) {
            setStatus("Podaj prawidłowe współrzędne i odległość (100–50000 m).", true);
            return;
        }
        controller?.abort();
        controller = new AbortController();
        const currentRequest = ++requestNumber;
        submitButton.disabled = true;
        setStatus("Wyszukiwanie produktów…");

        const params = new URLSearchParams();
        let endpoint;
        if (mode === "map") {
            const latitudeDelta = radius / 111320;
            const longitudeDelta = radius / (111320 * Math.max(Math.cos(latitude * Math.PI / 180), 0.01));
            params.set("minLat", String(Math.max(-90, latitude - latitudeDelta)));
            params.set("maxLat", String(Math.min(90, latitude + latitudeDelta)));
            params.set("minLon", String(Math.max(-180, longitude - longitudeDelta)));
            params.set("maxLon", String(Math.min(180, longitude + longitudeDelta)));
            endpoint = "map";
        } else {
            params.set("lat", String(latitude));
            params.set("lon", String(longitude));
            params.set("radiusMeters", String(radius));
            endpoint = "nearby";
        }

        try {
            const response = await fetch(`${API}/${endpoint}?${params}`, {
                signal: controller.signal
            });
            if (!response.ok) {
                throw new Error(`Nie udało się pobrać produktów (HTTP ${response.status}).`);
            }
            const products = await response.json();
            if (!Array.isArray(products)) {
                throw new Error("Serwer zwrócił nieprawidłową listę produktów.");
            }
            if (currentRequest !== requestNumber) return;
            resultsContainer.innerHTML = `<div class="location-results-heading">
                <h3>Wyniki wyszukiwania</h3>
                <span>${products.length} ${products.length === 1 ? "produkt" : "produktów"}</span>
            </div>${renderResults(products, mode !== "map")}`;
        } catch (error) {
            if (error.name === "AbortError" || currentRequest !== requestNumber) return;
            setStatus(`${error.message} Spróbuj ponownie.`, true);
        } finally {
            if (currentRequest === requestNumber) submitButton.disabled = false;
        }
    }

    form.addEventListener("submit", (event) => {
        event.preventDefault();
        const latitude = Number(form.elements.lat.value);
        const longitude = Number(form.elements.lon.value);
        const radius = Number(form.elements.radius.value);
        if (!Number.isFinite(latitude) || !Number.isFinite(longitude) || !Number.isFinite(radius)) {
            setStatus("Podaj prawidłowe współrzędne i odległość.", true);
            return;
        }
        search(latitude, longitude, radius, modeSelect.value);
    });

    modeSelect.addEventListener("change", updateRadiusLabel);
    geolocationButton.addEventListener("click", () => {
        if (!form.elements.radius.checkValidity()) {
            form.elements.radius.reportValidity();
            return;
        }
        if (!navigator.geolocation) {
            setStatus("Ta przeglądarka nie udostępnia geolokalizacji.", true);
            return;
        }
        geolocationButton.disabled = true;
        setStatus("Pobieranie Twojej lokalizacji…");
        navigator.geolocation.getCurrentPosition(
            ({ coords }) => {
                form.elements.lat.value = String(coords.latitude);
                form.elements.lon.value = String(coords.longitude);
                geolocationButton.disabled = false;
                search(coords.latitude, coords.longitude, Number(form.elements.radius.value), modeSelect.value);
            },
            (error) => {
                geolocationButton.disabled = false;
                const message = error.code === 1
                    ? "Brak zgody na dostęp do lokalizacji. Możesz wpisać współrzędne ręcznie."
                    : "Nie udało się ustalić lokalizacji. Spróbuj ponownie lub wpisz współrzędne ręcznie.";
                setStatus(message, true);
            },
            { enableHighAccuracy: false, maximumAge: 60000, timeout: 10000 }
        );
    });

    return {
        destroy() {
            controller?.abort();
        }
    };
}
