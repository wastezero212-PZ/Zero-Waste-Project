import { mountProducts } from "./products.js";
import { mountOrders } from "./orders.js";
import { isSellRoute, mountSell } from "./sell.js";
import { mountLocations } from "./locations.js";
import {
    clearAuthToken,
    getAuthToken,
    openAuthDialog
} from "./auth.js";
import {
    initCart,
    loadCart,
    resetCart,
    setCurrentUser
} from "./cart.js";

const contentContainer = document.querySelector("#content-container");
const siteNav = document.querySelector(".site-nav");
const themeToggle = document.querySelector(".theme-toggle");

function applyTheme(theme) {
    const isDark = theme === "dark";
    document.documentElement.dataset.theme = theme;
    document.querySelector("#theme-color")?.setAttribute(
        "content",
        isDark ? "#172019" : "#f5f7f1"
    );
    themeToggle.setAttribute("aria-label", `Switch to ${isDark ? "light" : "dark"} mode`);
    themeToggle.setAttribute("title", `Switch to ${isDark ? "light" : "dark"} mode`);
}

applyTheme(document.documentElement.dataset.theme);
themeToggle.addEventListener("click", () => {
    let theme = document.documentElement.dataset.theme === "dark" ? "light" : "dark";
    localStorage.setItem("theme", theme);
    applyTheme(theme);
});

function renderSignedOutNavigation() {
    const signInLink = document.createElement("a");
    signInLink.className = "nav-action";
    signInLink.href = "#sign-in";
    signInLink.dataset.authOpen = "";
    signInLink.textContent = "Sign in";
    signInLink.addEventListener("click", openSignInDialog);
    siteNav.querySelector(".nav-action")?.replaceWith(signInLink);
}

function renderSignedInNavigation(user) {
    const profileLink = document.createElement("a");
    profileLink.className = "nav-action";
    profileLink.href = "#profile";
    profileLink.textContent = `Hi, ${user.firstName}`;
    profileLink.title = `Signed in as ${user.email}`;
    siteNav.querySelector(".nav-action")?.replaceWith(profileLink);
}

function renderMessage(message, isError = false) {
    contentContainer.replaceChildren();
    const paragraph = document.createElement("p");
    paragraph.className = "content-message";
    paragraph.textContent = message;
    if (isError) {
        paragraph.setAttribute("role", "alert");
    }
    contentContainer.append(paragraph);
}

function renderAccount(user) {
    const card = document.createElement("section");
    card.className = "account-card";
    const details = document.createElement("div");
    const heading = document.createElement("h2");
    heading.textContent = `Welcome back, ${user.firstName}`;
    const email = document.createElement("p");
    email.textContent = `Signed in as ${user.email}`;
    const signOut = document.createElement("button");
    signOut.className = "text-button";
    signOut.type = "button";
    signOut.textContent = "Sign out";
    signOut.addEventListener("click", () => {
        clearAuthToken();
        resetCart();
        renderSignedOutNavigation();

        if (location.hash === "#cart") {
            cartView.render();
        } else if (location.hash === "#orders") {
            ordersView?.refresh();
        } else if (isSellRoute()) {
            sellView?.refresh();
        } else {
            productView?.refresh();
        }
    });
    details.append(heading, email);
    card.append(details, signOut);
    contentContainer.querySelector(".account-card")?.remove();
    contentContainer.prepend(card);
    renderSignedInNavigation(user);
}

async function loadAccount(token) {
    const response = await fetch("/api/users", {
        headers: { Authorization: `Bearer ${token}` }
    });
    if (!response.ok) {
        const body = await response.json().catch(() => null);
        const message = typeof body?.errors === "string"
            ? body.errors
            : `Unable to load your account (${response.status}).`;
        throw new Error(message);
    }
    const user = await response.json();
    setCurrentUser(user);
    sellView?.refresh();
    renderAccount(user);
    loadCart().catch(() => {});

    if (location.hash === "#orders") {
        ordersView?.refresh();
    }
}

function promptSignIn() {
    return new Promise((resolve) => {
        const { dialog } = openAuthDialog({
            mode: "both",
            onAuthenticated: async (token) => {
                try {
                    await loadAccount(token);
                    resolve(token);
                } catch (error) {
                    renderMessage(
                        `${error.message} Your sign-in is saved; you can try again without signing in again.`,
                        true
                    );
                    throw error;
                }
            }
        });
        dialog.addEventListener("close", () => resolve(getAuthToken()), { once: true });
    });
}

function openSignInDialog(event) {
    event.preventDefault();
    promptSignIn();
}


renderSignedOutNavigation();

let productView = null;
let ordersView = null;
let sellView = null;
let locationView = null;

const cartView = initCart({
    container: contentContainer,
    cartLink: document.querySelector("[data-cart-link]"),
    signIn: promptSignIn
});

function renderRoute() {
    if (!isSellRoute()) {
        sellView?.destroy();
        sellView = null;
    }

    if (isSellRoute()) {
        productView?.destroy();
        productView = null;
        ordersView?.destroy();
        ordersView = null;
        locationView?.destroy();
        locationView = null;

        if (!sellView) {
            sellView = mountSell(contentContainer, { signIn: promptSignIn });
        }
    } else if (location.hash === "#orders") {
        productView?.destroy();
        productView = null;
        locationView?.destroy();
        locationView = null;

        if (!ordersView) {
            ordersView = mountOrders(contentContainer);
        }
    } else if (location.hash === "#locations") {
        productView?.destroy();
        productView = null;
        ordersView?.destroy();
        ordersView = null;

        if (!locationView) {
            locationView = mountLocations(contentContainer);
        }
    } else {
        ordersView?.destroy();
        ordersView = null;
        locationView?.destroy();
        locationView = null;

        if (location.hash !== "#cart" && !productView) {
            productView = mountProducts(contentContainer);
        }
    }
}

window.addEventListener("hashchange", renderRoute);
renderRoute();

const existingToken = getAuthToken();
if (existingToken) {
    loadAccount(existingToken).catch(() => {
        clearAuthToken();
        resetCart();
        renderSignedOutNavigation();
        if (location.hash === "#cart") {
            cartView.render();
        }
        sellView?.refresh();
    });
}