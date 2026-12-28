/* Google and Apple buttons on the login page. */
(function () {
    const google_ = document.getElementById("googleBtn");
    const apple = document.getElementById("appleBtn");
    const say = (message, type) => showAlert(message, type || "danger");
    let ready = false;

    apple.addEventListener("click", () => say("Apple sign-in is not available yet.", "warning"));
    google_.addEventListener("click", () => {
        if (!ready) say("Google sign-in is not set up yet.", "warning");
    });

    async function signedIn(result) {
        try {
            const response = await fetch("GoogleLoginServlet", {
                method: "POST",
                headers: { "Content-Type": "application/x-www-form-urlencoded" },
                body: new URLSearchParams({ credential: result.credential })
            });
            const data = await response.json();
            if (data.status === "success") {
                window.location.href = "dashboard.html";
            } else {
                say(data.message || "Google sign-in failed.");
            }
        } catch (e) {
            say("Unable to connect to the server. Please try again.");
        }
    }

    // When a client ID is configured, overlay Google's official button transparently over our styled button
    async function start() {
        const { clientId } = await (await fetch("GoogleLoginServlet")).json();
        if (!clientId) return;
        const script = document.createElement("script");
        script.src = "https://accounts.google.com/gsi/client";
        script.onload = () => {
            google.accounts.id.initialize({ client_id: clientId, callback: signedIn });
            const wrap = document.getElementById("googleBtnWrap") || google_.parentElement;
            const overlay = document.createElement("div");
            overlay.className = "gsi-overlay";
            overlay.setAttribute("aria-label", "Continue with Google");
            wrap.appendChild(overlay);
            const targetWidth = Math.max(200, Math.min(wrap.clientWidth || 260, 400));
            google.accounts.id.renderButton(overlay, {
                theme: "outline", size: "large", text: "continue_with",
                width: targetWidth
            });
            ready = true;
        };
        document.head.appendChild(script);
    }
    start().catch(e => console.warn("Google sign-in unavailable:", e));
})();
