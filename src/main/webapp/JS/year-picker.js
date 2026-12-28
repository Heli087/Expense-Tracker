/*
 * Draws the Financial Year (and month) <select> as a tidier dropdown, with "Active" as a small grey tag.
 * A native <select> cannot style part of an option, so the select stays hidden as the
 * source of truth and the page's own code keeps working with it unchanged.
 */
(function () {
    const style = document.createElement("style");
    style.textContent = `
        .fy-picker-btn { min-width: 180px; height: 38px; display: flex; align-items: center; justify-content: space-between; gap: 0.75rem;
            border: 1px solid var(--input-border); border-radius: 50rem; padding: 0 1rem; background: transparent;
            color: var(--text-main); font-size: 0.9rem; font-weight: 600; white-space: nowrap; }
        .fy-picker-btn:hover, .fy-picker-btn.show { color: var(--text-main); border-color: var(--app-primary); }
        .fy-picker-btn > i { font-size: 0.7rem; color: var(--text-muted); }
        .fy-tag { margin-left: 0.5rem; padding: 0.1rem 0.45rem; border-radius: 50rem; font-size: 0.68rem; font-weight: 500;
            color: var(--text-muted); background: rgba(158, 153, 198, 0.16); }
    `;
    document.head.appendChild(style);

    // "2026-2027 (Active)" -> year text plus a separate grey tag
    function label(option) {
        const holder = document.createElement("span");
        const active = / \(Active\)$/.test(option.textContent);
        holder.textContent = option.textContent.replace(/ \(Active\)$/, "");
        if (active) {
            const tag = document.createElement("span");
            tag.className = "fy-tag";
            tag.textContent = "Active";
            holder.appendChild(tag);
        }
        return holder;
    }

    function enhance(select) {
        const wrap = document.createElement("div");
        wrap.className = "dropdown";
        wrap.innerHTML = `
            <button type="button" class="btn fy-picker-btn" data-bs-toggle="dropdown" aria-expanded="false">
                <span></span><i class="fa-solid fa-chevron-down"></i>
            </button>
            <ul class="dropdown-menu border-0 rounded-3 shadow w-100"></ul>`;
        const current = wrap.querySelector("button > span");
        const menu = wrap.querySelector("ul");
        const name = select.getAttribute("aria-label") || "Financial Year";
        wrap.querySelector("button").setAttribute("aria-label", name);
        select.classList.add("d-none");
        select.after(wrap);

        function draw() {
            const chosen = select.options[select.selectedIndex];
            current.replaceChildren(chosen ? label(chosen) : "");
            menu.replaceChildren(...Array.from(select.options).map(option => {
                const item = document.createElement("li");
                const button = document.createElement("button");
                button.type = "button";
                button.className = "dropdown-item py-2 small" + (option === chosen ? " active" : "");
                button.appendChild(label(option));
                button.addEventListener("click", () => {
                    if (select.value === option.value) return;
                    select.value = option.value;
                    select.dispatchEvent(new Event("change"));
                    draw();
                });
                item.appendChild(button);
                return item;
            }));
        }

        new MutationObserver(draw).observe(select, { childList: true, subtree: true });
        select.addEventListener("change", draw);
        select.addEventListener("sync", draw); // value set from code
        draw();
    }

    document.querySelectorAll("#reportFySelect, #budgetFySelect, #budgetMonthSelect, #selCurrency, #selCountry, #dashFySelect, #searchFy, #filterType, #filterYear, #filterSort").forEach(enhance);
})();
