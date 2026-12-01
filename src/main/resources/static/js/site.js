import { mountProducts } from "./products.js";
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
        } else {
            productView.refresh();
        }
    });
    details.append(heading, email);
    card.append(details, signOut);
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
    renderAccount(user);
    loadCart().catch(() => {});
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
const productView = mountProducts(contentContainer);
const cartView = initCart({
    container: contentContainer,
    cartLink: document.querySelector("[data-cart-link]"),
    signIn: promptSignIn
});

const existingToken = getAuthToken();
if (existingToken) {
    loadAccount(existingToken).catch(() => {
        clearAuthToken();
        resetCart();
        renderSignedOutNavigation();
        if (location.hash === "#cart") {
            cartView.render();
        }
    });
}
