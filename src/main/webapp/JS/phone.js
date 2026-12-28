/*
 * Contact number with a country picker. The number is saved as "+91 9876543210",
 * which fits the database column (15 characters).
 */
(function () {
    const countries = [
        ["+91", "India"], ["+1", "USA / Canada"], ["+44", "United Kingdom"], ["+61", "Australia"],
        ["+971", "UAE"], ["+966", "Saudi Arabia"], ["+65", "Singapore"], ["+60", "Malaysia"],
        ["+977", "Nepal"], ["+880", "Bangladesh"], ["+94", "Sri Lanka"], ["+92", "Pakistan"],
        ["+49", "Germany"], ["+33", "France"], ["+39", "Italy"], ["+81", "Japan"],
        ["+86", "China"], ["+27", "South Africa"], ["+55", "Brazil"], ["+64", "New Zealand"]
    ];
    const select = document.getElementById("selCountry");
    const input = document.getElementById("txtMobile");
    countries.forEach(([code, name]) => select.add(new Option(name + " (" + code + ")", code)));

    function limit() {
        input.maxLength = 14 - select.value.length;
    }

    // Splits "+971501234567" or "+91 98765 43210" into the country and the rest
    function show(value) {
        let number = String(value || "").trim();
        let code = "+91";
        if (number.startsWith("+")) {
            const match = countries.map(c => c[0]).sort((a, b) => b.length - a.length).find(c => number.startsWith(c));
            if (match) {
                code = match;
                number = number.slice(match.length);
            }
        }
        select.value = code;
        select.dispatchEvent(new Event("sync"));
        input.value = number.replace(/\D/g, "");
        limit();
    }

    select.addEventListener("change", () => { limit(); input.focus(); });
    // digits only; a pasted number that starts with + also picks its country
    input.addEventListener("input", () => { input.value = input.value.replace(/\D/g, ""); });
    input.addEventListener("paste", event => {
        const text = event.clipboardData.getData("text").trim();
        if (text.startsWith("+")) {
            event.preventDefault();
            show(text);
        }
    });
    limit();

    window.contactNumber = {
        show: show,
        // "" when left empty, null when too short or too long to be a phone number
        read: function () {
            const digits = input.value.replace(/\D/g, "");
            if (!digits) return "";
            return digits.length >= 6 && digits.length <= input.maxLength ? select.value + " " + digits : null;
        }
    };
})();
