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

function addPaymentControls(card, orderId) {
    const paymentSection = document.createElement("div");
    paymentSection.className = "order-payment";

    const statusText = document.createElement("p");
    statusText.className = "order-payment-status";
    statusText.textContent = "Sprawdzanie statusu płatności...";

    const payButton = document.createElement("button");
    payButton.type = "button";
    payButton.className = "filter-button";
    payButton.textContent = "Zapłać";
    payButton.hidden = true;

    paymentSection.append(statusText, payButton);
    card.append(paymentSection);

    function updateStatus(payment) {
        const status = payment?.status;

        if (status === "SUCCESS") {
            statusText.textContent = "Status płatności: Opłacone";
            payButton.hidden = true;
        } else if (status === "FAILED") {
            statusText.textContent = "Status płatności: Nieudana";
            payButton.textContent = "Ponów płatność";
            payButton.hidden = false;
        } else if (status === "PENDING") {
            statusText.textContent = "Status płatności: Oczekująca";
            payButton.textContent = "Zapłać";
            payButton.hidden = false;
        } else {
            statusText.textContent = "Status płatności: Nieopłacone";
            payButton.textContent = "Zapłać";
            payButton.hidden = false;
        }
    }

    payButton.addEventListener("click", async () => {
        if (payButton.disabled) return;

        payButton.disabled = true;
        payButton.textContent = "Przetwarzanie płatności...";
        statusText.textContent = "Trwa przetwarzanie płatności testowej...";

        try {
            const payment = await payForOrder(orderId);

            if (!card.isConnected) return;

            updateStatus(payment);
        } catch (error) {
            if (!card.isConnected) return;

            statusText.textContent =
                error.message || "Nie udało się wykonać płatności.";

            try {
                const payment = await getOrderPayment(orderId);
                if (card.isConnected) {
                    updateStatus(payment);
                }
            } catch {
                payButton.textContent = "Spróbuj ponownie";
                payButton.hidden = false;
            }
        } finally {
            payButton.disabled = false;
        }
    });

    getOrderPayment(orderId)
        .then((payment) => {
            if (card.isConnected) {
                updateStatus(payment);
            }
        })
        .catch((error) => {
            if (card.isConnected) {
                statusText.textContent =
                    `Nie udało się sprawdzić płatności: ${error.message}`;
                payButton.hidden = true;
            }
        });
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

            if (orders.length === 0) {
                const empty = document.createElement("p");
                empty.textContent = "Nie masz jeszcze żadnych zamówień.";
                section.append(empty);
            }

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
                seller.textContent = `Sprzedawca #${order.sellerId}`;

                const itemsHeading = document.createElement("h4");
                itemsHeading.textContent = "Zakupione produkty";

                const itemsList = document.createElement("ul");

                for (const item of order.items || []) {
                    const row = document.createElement("li");

                    row.textContent =
                        `Pozycja #${item.id} — Ilość: ${item.quantity}`;

                    itemsList.append(row);
                }

                const total = document.createElement("p");
                total.className = "order-total";
                total.textContent =
                    `Łącznie: ${money.format(Number(order.totalPrice))}`;

                card.append(
                    title,
                    date,
                    seller,
                    itemsHeading,
                    itemsList,
                    total
                );

                section.append(card);
                addPaymentControls(card, order.id);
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