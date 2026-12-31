/**
 * SpendSpace - Shared Layout, Theme, Currency & Session Management
 */

(function () {
    'use strict';

    /* ==========================================================================
       1. Global Currency System & Live Exchange Rates (Base: INR)
       ========================================================================== */
    const DEFAULT_CURRENCY = { code: 'INR', symbol: '₹', rate: 1.0, inrCost: 1.0 };

    const FALLBACK_INR_RATES = {
        INR: 1.0,
        USD: 0.01058, // 1 USD ≈ 94.5 INR
        EUR: 0.00911, // 1 EUR ≈ 109.8 INR
        GBP: 0.00782, // 1 GBP ≈ 127.9 INR
        AED: 0.03884, // 1 AED ≈ 25.7 INR
        CAD: 0.01463, // 1 CAD ≈ 68.4 INR
        AUD: 0.01465, // 1 AUD ≈ 68.2 INR
        JPY: 1.63555, // 1 JPY ≈ 0.61 INR
        SGD: 0.01340, // 1 SGD ≈ 74.6 INR
        CHF: 0.00857, // 1 CHF ≈ 116.7 INR
        SAR: 0.03966, // 1 SAR ≈ 25.2 INR
        KWD: 0.00326  // 1 KWD ≈ 306.4 INR
    };

    const CURRENCY_SYMBOLS = {
        INR: '₹',
        USD: '$',
        EUR: '€',
        GBP: '£',
        AED: 'د.إ',
        CAD: 'C$',
        AUD: 'A$',
        JPY: '¥',
        SGD: 'S$',
        CHF: 'CHF',
        SAR: 'SAR',
        KWD: 'KD'
    };

    window.fetchExchangeRates = async function () {
        try {
            const cached = localStorage.getItem('app_exchange_rates');
            const cachedTime = localStorage.getItem('app_exchange_rates_time');
            if (cached && cachedTime && (Date.now() - Number(cachedTime) < 3600000)) {
                return JSON.parse(cached);
            }
        } catch (e) {}

        try {
            const res = await fetch('https://open.er-api.com/v6/latest/INR', { cache: 'no-cache' });
            if (res.ok) {
                const data = await res.json();
                if (data && data.rates) {
                    localStorage.setItem('app_exchange_rates', JSON.stringify(data.rates));
                    localStorage.setItem('app_exchange_rates_time', Date.now().toString());
                    return data.rates;
                }
            }
        } catch (err) {
            console.warn('Live exchange rates API unavailable, using fallback rates:', err);
        }

        return FALLBACK_INR_RATES;
    };

    window.getUserCurrency = function () {
        try {
            const saved = sessionStorage.getItem('user_currency');
            if (saved) {
                const parsed = JSON.parse(saved);
                if (parsed && parsed.code) return parsed;
            }
        } catch (e) {}
        return DEFAULT_CURRENCY;
    };

    window.getUserCurrencySymbol = function () {
        return window.getUserCurrency().symbol || '₹';
    };

    window.setUserCurrency = function (code, symbol, rate, inrCost) {
        code = code || 'INR';
        symbol = symbol || CURRENCY_SYMBOLS[code] || '$';

        if (!rate || rate <= 0) {
            let rates = FALLBACK_INR_RATES;
            try {
                const cached = localStorage.getItem('app_exchange_rates');
                if (cached) rates = JSON.parse(cached);
            } catch (e) {}
            rate = rates[code] || FALLBACK_INR_RATES[code] || 1.0;
        }

        if (!inrCost || inrCost <= 0) {
            inrCost = rate > 0 ? (1.0 / rate) : 1.0;
        }

        const cur = {
            code: code,
            symbol: symbol,
            rate: Number(rate),
            inrCost: Number(inrCost)
        };

        sessionStorage.setItem('user_currency', JSON.stringify(cur));
        updateDomCurrencySymbols(cur.symbol);
        window.dispatchEvent(new CustomEvent('currencyChanged', { detail: cur }));
        return cur;
    };

    window.convertAmount = function (amountInINR) {
        const num = Number(amountInINR || 0);
        const cur = window.getUserCurrency();
        if (!cur || cur.code === 'INR') return num;
        const rate = Number(cur.rate || 0);
        if (rate > 0) return num * rate;
        const inrCost = Number(cur.inrCost || 0);
        if (inrCost > 0) return num / inrCost;
        return num;
    };

    window.formatCurrency = function (amountInINR) {
        const cur = window.getUserCurrency();
        const sym = cur.symbol || '₹';
        const converted = window.convertAmount(amountInINR);
        return sym + converted.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    };

    function updateDomCurrencySymbols(symbol) {
        document.querySelectorAll('.currency-symbol-label, [data-currency-symbol]').forEach(el => {
            el.textContent = symbol;
        });
    }

    /* ==========================================================================
       2. Theme Management (Light / Dark)
       ========================================================================== */
    function initTheme() {
        const savedTheme = localStorage.getItem('theme') || 
            (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
        setTheme(savedTheme);

        const toggleButtons = document.querySelectorAll('#themeToggle, .theme-toggle-btn');
        toggleButtons.forEach(btn => {
            btn.addEventListener('click', () => {
                const currentTheme = document.documentElement.getAttribute('data-bs-theme') || 'light';
                const newTheme = currentTheme === 'dark' ? 'light' : 'dark';
                setTheme(newTheme);
            });
        });
    }

    function setTheme(theme) {
        document.documentElement.setAttribute('data-bs-theme', theme);
        localStorage.setItem('theme', theme);
        updateThemeIcons(theme);
    }

    function updateThemeIcons(theme) {
        const icons = document.querySelectorAll('#themeIcon, .theme-icon');
        icons.forEach(icon => {
            if (theme === 'dark') {
                icon.className = 'fa-solid fa-sun text-warning';
            } else {
                icon.className = 'fa-solid fa-moon text-secondary';
            }
        });
    }

    /* ==========================================================================
       3. Session & User Profile Verification
       ========================================================================== */
    const isOldDir = window.location.pathname.includes('/Old/');
    const basePath = isOldDir ? '../' : '';

    async function checkAuthSession() {
        // Skip session check on public pages (e.g. login.html, index.html)
        if (document.body.getAttribute('data-no-auth') === 'true') {
            return;
        }

        try {
            const response = await fetch(basePath + 'GetLoggedInUserServlet', {
                headers: { 'Accept': 'application/json' }
            });

            if (response.status === 401) {
                window.location.href = basePath + 'login';
                return;
            }

            const data = await response.json();

            if (data.status === 'success') {
                const fullName = data.fullName || 'User';
                const email = data.email || '';
                const initial = fullName.trim().charAt(0).toUpperCase() || 'U';
                const profilePic = data.profilePic || '';
                const currency = data.currency || 'INR';
                const currencySymbol = data.currencySymbol || '₹';

                // Save currency state and asynchronously fetch/refresh exchange rates
                const existing = window.getUserCurrency();
                const rateToUse = (existing && existing.code === currency && existing.rate > 0) ? existing.rate : null;
                const inrCostToUse = (existing && existing.code === currency && existing.inrCost > 0) ? existing.inrCost : null;
                window.setUserCurrency(currency, currencySymbol, rateToUse, inrCostToUse);
                window.fetchExchangeRates().then(rates => {
                    if (rates && rates[currency] && currency !== 'INR') {
                        const r = rates[currency];
                        window.setUserCurrency(currency, currencySymbol, r, 1 / r);
                    }
                }).catch(() => {});

                // Update UI elements
                document.querySelectorAll('#loggedUserName, #navbarUserName, #sidebarUserName').forEach(el => {
                    el.textContent = fullName;
                });

                document.querySelectorAll('#loggedUserEmail, #navbarUserEmail, #sidebarUserEmail').forEach(el => {
                    el.textContent = email;
                });

                // Update Avatar images / initials
                document.querySelectorAll('.sidebar-user-avatar, .navbar-user-avatar, .user-avatar-initial').forEach(el => {
                    if (profilePic && profilePic.trim().length > 10) {
                        el.innerHTML = `<img src="${profilePic}" alt="${escapeHtml(fullName)}" style="width: 100%; height: 100%; object-fit: cover; border-radius: 50%;">`;
                    } else {
                        el.textContent = initial;
                    }
                });

            } else {
                window.location.href = basePath + 'login';
            }
        } catch (error) {
            console.error('Session check error:', error);
            window.location.href = basePath + 'login';
        }
    }

    /* ==========================================================================
       4. Asynchronous Logout
       ========================================================================== */
    window.logoutUser = async function (e) {
        if (e && e.preventDefault) e.preventDefault();
        try {
            await fetch(basePath + 'LogoutServlet', {
                method: 'POST',
                headers: { 'Accept': 'application/json' }
            });
        } catch (err) {
            console.error('Logout error:', err);
        } finally {
            sessionStorage.removeItem('user_currency');
            window.location.href = basePath + 'login';
        }
    };

    /* ==========================================================================
       5. Mobile Sidebar Drawer Controls
       ========================================================================== */
    function initSidebarControls() {
        const sidebar = document.querySelector('.app-sidebar');
        const backdrop = document.querySelector('.sidebar-backdrop');
        const toggleBtn = document.getElementById('sidebarToggleBtn');

        if (!sidebar || !toggleBtn) return;

        toggleBtn.addEventListener('click', () => {
            sidebar.classList.toggle('show');
            if (backdrop) backdrop.classList.toggle('show');
        });

        if (backdrop) {
            backdrop.addEventListener('click', () => {
                sidebar.classList.remove('show');
                backdrop.classList.remove('show');
            });
        }
    }

    /* ==========================================================================
       6. Active Navigation Auto-Highlight
       ========================================================================== */
    function highlightActiveNavLink() {
        const cleanPage = (p) => (p || '').split('?')[0].split('#')[0].replace(/\.html$/i, '');
        const currentPath = cleanPage(window.location.pathname.split('/').pop()) || 'dashboard';
        const navLinks = document.querySelectorAll('.sidebar-nav .nav-link');

        navLinks.forEach(link => {
            const href = cleanPage(link.getAttribute('href'));
            const isTransMatch = (href === 'transHistory' || href === 'transaction') &&
                                 (currentPath === 'transHistory' || currentPath === 'transaction');
            if (href && (href === currentPath || isTransMatch)) {
                link.classList.add('active');
            } else if (href && !link.getAttribute('href').startsWith('#')) {
                link.classList.remove('active');
            }
        });
    }

    /* ==========================================================================
       7. Global Toast / Alert Notifications
       ========================================================================== */
    window.showToast = function (message, type = 'success') {
        let toastContainer = document.getElementById('appToastContainer');
        if (!toastContainer) {
            toastContainer = document.createElement('div');
            toastContainer.id = 'appToastContainer';
            toastContainer.className = 'toast-container position-fixed top-0 end-0 p-3';
            toastContainer.style.zIndex = '1090';
            document.body.appendChild(toastContainer);
        }

        const iconClass = type === 'success' ? 'fa-check-circle text-success' :
            type === 'danger' || type === 'error' ? 'fa-exclamation-circle text-danger' :
            type === 'warning' ? 'fa-triangle-exclamation text-warning' : 'fa-info-circle text-info';

        const toastEl = document.createElement('div');
        toastEl.className = 'toast align-items-center shadow-lg border-0';
        toastEl.setAttribute('role', 'alert');
        toastEl.setAttribute('aria-live', 'assertive');
        toastEl.setAttribute('aria-atomic', 'true');

        toastEl.innerHTML = `
            <div class="d-flex p-2">
                <div class="toast-body d-flex align-items-center gap-2">
                    <i class="fa-solid ${iconClass} fs-5"></i>
                    <span>${escapeHtml(message)}</span>
                </div>
                <button type="button" class="btn-close me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
            </div>
        `;

        toastContainer.appendChild(toastEl);
        if (window.bootstrap && window.bootstrap.Toast) {
            const bsToast = new bootstrap.Toast(toastEl, { delay: 4000 });
            bsToast.show();
            toastEl.addEventListener('hidden.bs.toast', () => toastEl.remove());
        } else {
            setTimeout(() => toastEl.remove(), 4000);
        }
    };

    function escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }

    /* ==========================================================================
       8. Category Icon Mapping System
       ========================================================================== */
    const INCOME_ICON_MAP = {
        'salary': 'fa-money-bill-wave',
        'pocket money': 'fa-wallet',
        'scholarship': 'fa-graduation-cap',
        'freelancing': 'fa-laptop',
        'freelance': 'fa-laptop',
        'internship': 'fa-briefcase',
        'gift': 'fa-gift',
        'interest': 'fa-chart-line',
        'investment': 'fa-chart-line',
        'dividend': 'fa-building-columns',
        'bonus': 'fa-award',
        'rental': 'fa-house',
        'rent': 'fa-house',
        'other': 'fa-coins',
        'other income': 'fa-coins'
    };

    const EXPENSE_ICON_MAP = {
        'food & dining': 'fa-utensils',
        'food': 'fa-utensils',
        'dining': 'fa-utensils',
        'groceries': 'fa-cart-shopping',
        'grocery': 'fa-cart-shopping',
        'transportation': 'fa-car',
        'transport': 'fa-car',
        'travel': 'fa-plane',
        'fuel': 'fa-gas-pump',
        'housing & utilities': 'fa-house',
        'housing': 'fa-house',
        'utilities': 'fa-bolt',
        'electricity': 'fa-bolt',
        'water': 'fa-faucet-drip',
        'internet': 'fa-wifi',
        'entertainment': 'fa-film',
        'movies': 'fa-film',
        'games': 'fa-gamepad',
        'shopping': 'fa-bag-shopping',
        'clothes': 'fa-shirt',
        'healthcare': 'fa-heart-pulse',
        'health': 'fa-heart-pulse',
        'medical': 'fa-notes-medical',
        'pharmacy': 'fa-pills',
        'education': 'fa-book-open',
        'books': 'fa-book',
        'tuition': 'fa-graduation-cap',
        'bills': 'fa-file-invoice-dollar',
        'other': 'fa-tag',
        'other expense': 'fa-tag'
    };

    window.getCategoryIcon = function (name, type) {
        const cleanName = (name || '').toLowerCase().trim();
        const isIncome = (type || '').toLowerCase() === 'income' || (type || '').toLowerCase() === 'credit';

        if (isIncome) {
            if (INCOME_ICON_MAP[cleanName]) return INCOME_ICON_MAP[cleanName];
            for (const [key, icon] of Object.entries(INCOME_ICON_MAP)) {
                if (cleanName.includes(key) || key.includes(cleanName)) return icon;
            }
            return 'fa-wallet'; // Fallback for unknown Income category
        } else {
            if (EXPENSE_ICON_MAP[cleanName]) return EXPENSE_ICON_MAP[cleanName];
            for (const [key, icon] of Object.entries(EXPENSE_ICON_MAP)) {
                if (cleanName.includes(key) || key.includes(cleanName)) return icon;
            }
            return 'fa-tag'; // Fallback for unknown Expense category
        }
    };

    /* ==========================================================================
       10. Universal Notification Bell & Financial Alerts System
       ========================================================================== */
    function initNotificationBell() {
        const navbarActions = document.querySelector('.navbar-actions');
        if (!navbarActions || document.getElementById('notificationDropdown')) return;

        const bellWrapper = document.createElement('div');
        bellWrapper.className = 'dropdown';
        bellWrapper.id = 'notificationDropdown';
        bellWrapper.innerHTML = `
            <button class="nav-icon-btn position-relative" type="button" data-bs-toggle="dropdown" aria-expanded="false" title="Financial Alerts & Notifications" id="notificationBellBtn">
                <i class="fa-solid fa-bell text-secondary"></i>
                <span class="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger d-none" id="notificationBadge" style="font-size: 0.65rem; padding: 0.25em 0.5em;">
                    0
                </span>
            </button>
            <div class="dropdown-menu dropdown-menu-end shadow-lg border-0 rounded-4 mt-2 p-0" style="width: 330px; max-height: 440px; overflow: hidden; z-index: 1060;">
                <div class="p-3 border-bottom d-flex justify-content-between align-items-center bg-body-tertiary">
                    <div class="d-flex align-items-center gap-2">
                        <i class="fa-solid fa-bell text-primary"></i>
                        <span class="fw-bold small mb-0">Financial Notifications</span>
                    </div>
                    <span class="badge badge-soft-primary rounded-pill px-2 py-1" id="notificationCountBadge" style="font-size: 0.7rem;">0 alerts</span>
                </div>
                <div class="overflow-y-auto" style="max-height: 340px;" id="notificationList">
                    <div class="text-center py-4 text-muted small">
                        <div class="spinner-border spinner-border-sm text-primary me-2"></div>
                        Checking financial alerts...
                    </div>
                </div>
            </div>
        `;

        const themeToggle = document.getElementById('themeToggle');
        if (themeToggle) {
            navbarActions.insertBefore(bellWrapper, themeToggle);
        } else {
            navbarActions.prepend(bellWrapper);
        }

        window.loadFinancialNotifications();
    }

    window.loadFinancialNotifications = async function () {
        if (document.body.getAttribute('data-no-auth') === 'true') return;

        const badge = document.getElementById('notificationBadge');
        const countBadge = document.getElementById('notificationCountBadge');
        const list = document.getElementById('notificationList');
        if (!list) return;

        try {
            const [statsRes, budgetRes, txRes] = await Promise.all([
                fetch(basePath + 'DashboardStatsServlet', { headers: { 'Accept': 'application/json' }, cache: 'no-store' }),
                fetch(basePath + 'GetBudgetServlet', { headers: { 'Accept': 'application/json' }, cache: 'no-store' }),
                fetch(basePath + 'GetExpenseTransactionServlet', { headers: { 'Accept': 'application/json' }, cache: 'no-store' })
            ]);

            const stats = statsRes.ok ? await statsRes.json() : null;
            const budget = budgetRes.ok ? await budgetRes.json() : null;
            const txData = txRes.ok ? await txRes.json() : null;

            const sym = window.getUserCurrencySymbol();
            const notifications = [];

            // 1. Overall Monthly Budget Check
            if (budget && budget.status === 'success' && Number(budget.monthlyBudget || 0) > 0) {
                const limit = Number(budget.monthlyBudget);
                const spent = Number(budget.actualSpent || 0);
                const pct = budget.percentUsed || Math.round((spent / limit) * 100);
                const rem = limit - spent;

                if (pct >= 100) {
                    notifications.push({
                        type: 'danger',
                        icon: 'fa-triangle-exclamation',
                        title: 'Monthly Budget Exceeded!',
                        text: `You have spent ${sym}${spent.toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2})} of your ${sym}${limit.toLocaleString()} budget (${pct}% used).`,
                        link: basePath + 'budget'
                    });
                } else if (pct >= 80) {
                    notifications.push({
                        type: 'warning',
                        icon: 'fa-triangle-exclamation',
                        title: 'Budget Alert (80%+ Reached)',
                        text: `You have used ${pct}% of your budget. Only ${sym}${rem.toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2})} remaining.`,
                        link: basePath + 'budget'
                    });
                }
            }

            // 2. Category Budget Checks
            if (budget && budget.status === 'success' && Array.isArray(budget.categories)) {
                budget.categories.forEach(c => {
                    if (c.hasBudget) {
                        const cBudget = Number(c.budgetAmount || 0);
                        const cSpent = Number(c.spentAmount || 0);
                        const cPct = c.percentUsed || Math.round((cSpent / cBudget) * 100);

                        if (c.isExceeded || cPct >= 100) {
                            notifications.push({
                                type: 'danger',
                                icon: 'fa-circle-exclamation',
                                title: `Category Limit Exceeded: ${c.categoryName}`,
                                text: `${sym}${cSpent.toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2})} spent of ${sym}${cBudget.toLocaleString()} limit.`,
                                link: basePath + 'budget'
                            });
                        } else if (cPct >= 80) {
                            notifications.push({
                                type: 'warning',
                                icon: 'fa-triangle-exclamation',
                                title: `Category Warning: ${c.categoryName}`,
                                text: `${cPct}% of category spending cap consumed.`,
                                link: basePath + 'budget'
                            });
                        }
                    }
                });
            }

            // 3. Unusual / High Spending Transaction Alert
            if (txData && txData.status === 'success' && Array.isArray(txData.transactions) && txData.transactions.length > 0) {
                const debitTxs = txData.transactions.filter(t => t.transactionType === 'Debit');
                if (debitTxs.length > 0) {
                    const totalDebit = debitTxs.reduce((acc, t) => acc + Number(t.amount || 0), 0);
                    const highTx = debitTxs.find(t => totalDebit > 0 && (Number(t.amount) / totalDebit) >= 0.35 && Number(t.amount) >= 1000);
                    if (highTx) {
                        notifications.push({
                            type: 'info',
                            icon: 'fa-receipt',
                            title: 'High Spending Notice',
                            text: `Recent transaction of ${window.formatCurrency(highTx.amount)} on ${highTx.categoryName || 'Expense'}.`,
                            link: basePath + 'transHistory'
                        });
                    }
                }
            }

            // 4. Monthly Savings / Financial Health Update
            if (stats && stats.status === 'success') {
                const inc = Number(stats.totalIncome || 0);
                const exp = Number(stats.totalExpense || 0);
                const sav = Number(stats.netSavings || 0);

                if (inc > 0 && sav > 0) {
                    const rate = Math.round((sav / inc) * 100);
                    notifications.push({
                        type: 'success',
                        icon: 'fa-piggy-bank',
                        title: 'Savings Update',
                        text: `You have retained ${sym}${sav.toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2})} (${rate}% savings rate) this period.`,
                        link: basePath + 'reports'
                    });
                } else if (exp > inc && exp > 0) {
                    notifications.push({
                        type: 'danger',
                        icon: 'fa-chart-line-down',
                        title: 'Negative Cash Flow',
                        text: `Expenses exceed income by ${sym}${Math.abs(sav).toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2})}.`,
                        link: basePath + 'reports'
                    });
                }
            }

            // Render Notifications in Dropdown
            list.innerHTML = '';
            const actionAlerts = notifications.filter(n => n.type === 'danger' || n.type === 'warning');

            if (notifications.length === 0) {
                list.innerHTML = `
                    <div class="text-center py-4 px-3 text-muted">
                        <i class="fa-solid fa-circle-check text-success fs-3 mb-2 d-block"></i>
                        <div class="fw-semibold small text-body">All caught up!</div>
                        <span class="small" style="font-size: 0.8rem;">Your budget and spending are on track with no alerts.</span>
                    </div>
                `;
                if (badge) badge.classList.add('d-none');
                if (countBadge) countBadge.textContent = '0 alerts';
            } else {
                if (badge && actionAlerts.length > 0) {
                    badge.textContent = actionAlerts.length;
                    badge.classList.remove('d-none');
                } else if (badge) {
                    badge.classList.add('d-none');
                }

                if (countBadge) countBadge.textContent = `${notifications.length} update${notifications.length > 1 ? 's' : ''}`;

                notifications.forEach(n => {
                    const item = document.createElement('a');
                    item.href = n.link || '#';
                    item.className = 'notification-item';

                    const iconColor = n.type === 'danger' ? 'var(--soft-danger)' :
                                      n.type === 'warning' ? 'var(--soft-warning)' :
                                      n.type === 'success' ? 'var(--soft-success)' : 'var(--app-primary)';
                    const iconBg = n.type === 'danger' ? 'var(--soft-danger-bg)' :
                                   n.type === 'warning' ? 'var(--soft-warning-bg)' :
                                   n.type === 'success' ? 'var(--soft-success-bg)' : 'var(--app-primary-subtle)';

                    item.innerHTML = `
                        <div class="notification-icon-box" style="background-color: ${iconBg}; color: ${iconColor};">
                            <i class="fa-solid ${n.icon}"></i>
                        </div>
                        <div class="flex-grow-1 overflow-hidden">
                            <div class="d-flex justify-content-between align-items-center mb-1">
                                <span class="fw-bold small text-truncate text-body">${escapeHtml(n.title)}</span>
                            </div>
                            <p class="mb-0 text-muted small" style="font-size: 0.78rem; line-height: 1.35;">${escapeHtml(n.text)}</p>
                        </div>
                    `;
                    list.appendChild(item);
                });
            }

        } catch (err) {
            console.error('Failed to load notifications:', err);
            list.innerHTML = `<div class="text-center py-3 text-muted small">Unable to load notifications.</div>`;
        }
    };

    /* ==========================================================================
       11. Responsive Table Data-Label Sync (for Stacked Mobile Cards)
       ========================================================================== */
    function initResponsiveTables() {
        document.querySelectorAll('.table-responsive').forEach(wrapper => {
            if (!wrapper.hasAttribute('tabindex')) wrapper.setAttribute('tabindex', '0');
            if (!wrapper.hasAttribute('role')) wrapper.setAttribute('role', 'region');
            if (!wrapper.hasAttribute('aria-label')) wrapper.setAttribute('aria-label', 'Data table');

            const table = wrapper.querySelector('table');
            if (!table) return;

            const syncLabels = () => {
                const headers = Array.from(table.querySelectorAll('thead th')).map(th => th.textContent.trim());
                if (!headers.length) return;
                table.querySelectorAll('tbody tr').forEach(tr => {
                    const cells = tr.querySelectorAll('td');
                    cells.forEach((td, idx) => {
                        if (td.hasAttribute('colspan')) {
                            td.removeAttribute('data-label');
                            return;
                        }
                        if (headers[idx] && !td.getAttribute('data-label')) {
                            td.setAttribute('data-label', headers[idx]);
                        }
                    });
                });
            };

            syncLabels();
            const tbody = table.querySelector('tbody');
            if (tbody && typeof MutationObserver !== 'undefined') {
                const observer = new MutationObserver(syncLabels);
                observer.observe(tbody, { childList: true, subtree: true });
            }
        });
    }

    /* ==========================================================================
       12. DOM Ready Initializer
       ========================================================================== */
    document.addEventListener('DOMContentLoaded', () => {
        initTheme();
        checkAuthSession();
        initSidebarControls();
        highlightActiveNavLink();
        initNotificationBell();
        initResponsiveTables();

        // Bind any logout buttons with data-action="logout"
        document.querySelectorAll('[data-action="logout"]').forEach(btn => {
            btn.addEventListener('click', window.logoutUser);
        });

        // Global search input redirects to search.html?keyword=
        const globalSearch = document.getElementById('globalSearchInput');
        if (globalSearch) {
            globalSearch.addEventListener('keydown', (e) => {
                if (e.key === 'Enter') {
                    const q = globalSearch.value.trim();
                    window.location.href = basePath + 'search' + (q ? '?keyword=' + encodeURIComponent(q) : '');
                }
            });
        }

        // Auto reload notifications on storage or currency changes
        window.addEventListener('storage', (e) => {
            if (e.key === 'expense_tracker_crud_event') {
                window.loadFinancialNotifications();
            }
        });
        window.addEventListener('currencyChanged', () => {
            window.loadFinancialNotifications();
        });
    });
})();
