import { getAuthToken } from "./auth.js";
import { getOrderPayment, payForOrder } from "./payments.js";

export async function getMyOrders(page = 0, size = 10) {
    const token = getAuthToken();

    if (!token) {
        throw new Error(
            "Musisz się zalogować, aby zobaczyć historię zamówień."
        );
    }

    const params = new URLSearchParams({
        page: String(page),
        size: String(size)
    });

    const response = await fetch(`/api/orders?${params}`, {
        headers: {
            Authorization: `Bearer ${token}`
        }
    });

    if (!response.ok) {
        const body = await response.json().catch(() => null);

        const message = typeof body?.errors === "string"
            ? body.errors
            : body?.message
            || `Nie udało się pobrać zamówień (HTTP ${response.status}).`;

        throw new Error(message);
    }

    return response.json();
}

const money = new Intl.NumberFormat("pl-PL", {
    style: "currency",
    currency: "PLN"
});

/** Show per-order payment status and allow retries without creating another order. */
async function mountOrderPayment(container, orderId, isActive) {
    if (!isActive() || !container.isConnected) return;
    container.textContent = "Sprawdzanie statusu płatności…";

    function setStatus(payment, error = null) {
        if (!isActive() || !container.isConnected) return;
        container.replaceChildren();
        const status = document.createElement("span");
        status.className = "order-payment-status";
        const succeeded = payment?.status === "SUCCESS";
        const failed = payment?.status === "FAILED";
        status.dataset.state = succeeded ? "success" : failed ? "error" : "pending";
        status.textContent = succeeded
            ? "Opłacone (testowo)"
            : failed ? "Płatność testowa nieudana"
                : payment?.status === "PENDING" ? "Płatność oczekuje"
                    : !error ? "Nieopłacone" : "Nieznany status płatności";
        container.append(status);

        if (error) {
            const problem = document.createElement("p");
            problem.className = "order-payment-error";
            problem.setAttribute("role", "alert");
            problem.textContent = error.message || "Nie można sprawdzić płatności.";
            container.append(problem);
        }

        if (succeeded) return;

        const button = document.createElement("button");
        button.type = "button";
        button.className = "checkout-secondary-button";
        button.textContent = error ? "Sprawdź ponownie" : "Zapłać testowo";
        button.addEventListener("click", async () => {
            button.disabled = true;
            button.textContent = error ? "Sprawdzanie…" : "Przetwarzanie…";
            try {
                const next = error ? await getOrderPayment(orderId) : await payForOrder(orderId);
                setStatus(next);
            } catch (problem) {
                setStatus(null, problem);
            }
        });
        container.append(button);
    }

    try {
        setStatus(await getOrderPayment(orderId));
    } catch (error) {
        setStatus(null, error);
    }
}

const sellerNames = new Map();

async function getSellerName(sellerId) {
    if (sellerNames.has(sellerId)) return sellerNames.get(sellerId);

    try {
        const response = await fetch(`/api/users/${sellerId}`);
        if (!response.ok) return null;

        const user = await response.json();
        const name = [user.firstName, user.lastName].filter(Boolean).join(" ");

        if (name) sellerNames.set(sellerId, name);
        return name || null;
    } catch {
        return null;
    }
}

function createOrderItemRow(item) {
    const row = document.createElement("li");

    if (item.productId != null) {
        const link = document.createElement("a");
        link.className = "product-link";
        link.href = `#product/${item.productId}`;
        link.textContent = item.productTitle || "Produkt bez nazwy";
        row.append(link);
    } else {
        row.append("Produkt niedostępny");
    }

    row.append(` — Ilość: ${item.quantity}`);

    if (item.priceTotal != null) {
        row.append(` — ${money.format(Number(item.priceTotal))}`);
    }

    return row;
}

function renderSignedOutState(container) {
    const section = document.createElement("section");
    section.className = "orders-view orders-guest";

    const heading = document.createElement("h2");
    heading.textContent = "Moje zamówienia";

    const description = document.createElement("p");
    description.textContent =
        "Zaloguj się, aby zobaczyć historię swoich zamówień.";

    const actions = document.createElement("div");
    actions.className = "orders-guest-actions";

    const signInButton = document.createElement("button");
    signInButton.type = "button";
    signInButton.className = "filter-button";
    signInButton.textContent = "Zaloguj się";

    signInButton.addEventListener("click", () => {
        const signInLink = document.querySelector(
            ".site-nav [data-auth-open]"
        );

        signInLink?.click();
    });

    const browseLink = document.createElement("a");
    browseLink.href = "#products";
    browseLink.className = "secondary-button";
    browseLink.textContent = "Przeglądaj produkty";

    actions.append(signInButton, browseLink);
    section.append(heading, description, actions);

    container.replaceChildren(section);
}

export function mountOrders(container) {
    let active = true;
    let currentPage = 0;

    async function render() {
        if (!active) return;

        if (!getAuthToken()) {
            renderSignedOutState(container);
            return;
        }

        const loading = document.createElement("p");
        loading.textContent = "Ładowanie historii zamówień...";
        container.replaceChildren(loading);

        try {
            const result = await getMyOrders(currentPage, 10);

            if (!active) return;

            const section = document.createElement("section");
            section.className = "orders-view";

            const heading = document.createElement("h2");
            heading.textContent = "Moje zamówienia";
            section.append(heading);

            const orders = result.content || [];
            const sellerIds = [...new Set(orders.map((order) => order.sellerId))];
            const names = new Map(await Promise.all(
                sellerIds.map(async (id) => [id, await getSellerName(id)])
            ));

            if (!active) return;

            if (orders.length === 0) {
                const empty = document.createElement("p");
                empty.textContent = "Nie masz jeszcze żadnych zamówień.";
                section.append(empty);
            }

            const paymentViews = [];
            for (const order of orders) {
                const card = document.createElement("article");
                card.className = "order-card";

                const title = document.createElement("h3");
                title.textContent = `Zamówienie #${order.id}`;

                const date = document.createElement("p");
                date.textContent = order.orderDate
                    ? `Data: ${new Date(order.orderDate).toLocaleString("pl-PL")}`
                    : "Data niedostępna";

                const seller = document.createElement("p");
                seller.textContent = `Sprzedawca: ${names.get(order.sellerId) || "brak danych"}`;

                const itemsHeading = document.createElement("h4");
                itemsHeading.textContent = "Zakupione produkty";

                const itemsList = document.createElement("ul");

                for (const item of order.items || []) {
                    itemsList.append(createOrderItemRow(item));
                }

                const total = document.createElement("p");
                total.className = "order-total";
                total.textContent =
                    `Łącznie: ${money.format(Number(order.totalPrice))}`;

                const payment = document.createElement("div");
                payment.className = "order-payment";
                payment.setAttribute("aria-live", "polite");

                card.append(
                    title,
                    date,
                    seller,
                    itemsHeading,
                    itemsList,
                    total,
                    payment
                );

                paymentViews.push({ container: payment, orderId: order.id });
                section.append(card);
            }

            if (result.totalPages > 1) {
                const pagination = document.createElement("div");
                pagination.className = "orders-pagination";

                const previous = document.createElement("button");
                previous.type = "button";
                previous.textContent = "Poprzednia";
                previous.disabled = currentPage === 0;

                previous.addEventListener("click", () => {
                    if (currentPage > 0) {
                        currentPage--;
                        render();
                    }
                });

                const pageInfo = document.createElement("span");
                pageInfo.textContent =
                    `Strona ${currentPage + 1} z ${result.totalPages}`;

                const next = document.createElement("button");
                next.type = "button";
                next.textContent = "Następna";
                next.disabled = currentPage >= result.totalPages - 1;

                next.addEventListener("click", () => {
                    if (currentPage < result.totalPages - 1) {
                        currentPage++;
                        render();
                    }
                });

                pagination.append(previous, pageInfo, next);
                section.append(pagination);
            }

            container.replaceChildren(section);
            for (const view of paymentViews) {
                mountOrderPayment(view.container, view.orderId, () => active);
            }
        } catch (error) {
            if (!active) return;

            const message = document.createElement("p");
            message.setAttribute("role", "alert");
            message.textContent =
                error.message || "Nie udało się pobrać historii zamówień.";

            container.replaceChildren(message);
        }
    }

    render();

    return {
        refresh: render,
        destroy() {
            active = false;
        }
    };
}