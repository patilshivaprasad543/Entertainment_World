# Entertainment World — Root CSS Template Architecture

All **Home**, **Login**, and **Dashboard** pages share one consolidated **Cream & Crimson** root CSS system rooted in [`ew-root-tokens.css`](file:///../css/ew-root-tokens.css) (no separate theme or chrome CSS files needed):

```text
/css/ew-root-tokens.css?v=2          ← Single source of truth: tokens, scrollbars, pills, focus, shared header & footer
 ├── /css/ew-home-template.css?v=2   ← Home page root template (index.jsp + index.html)
 ├── /css/ew-login-template.css?v=2  ← ALL login portals (self-contained: includes former landing-login-theme.css)
 └── /css/ew-root-template.css?v=3   ← ALL dashboards (self-contained: includes former landing-dashboard-theme.css
                                        + scoped Casting overrides via body[data-ew-portal="casting"])
```

`ew-site-chrome.js?v=5` runs on every page and **automatically detects** `home`, `login`, or `dashboard` — setting `data-ew-page="home|login|dashboard"` on `<body>` and injecting the matching root template even if a future page omits the `<link>`.

## Removed Individual CSS Files (9)
- **Merged into root templates:** `ew-site-chrome.css`, `landing-login-theme.css`, `landing-dashboard-theme.css`, `casting-cream-theme.css`
- **Removed unused legacy files:** `admin-book-login.css`, `admin-special.css`, `brand-megaphone-jsp.css`, `event-login.css`, `users-cinema-login.css`

## 1. Adding a New Login Portal
Copy [`_login-template.html`](file:///../_login-template.html) to `src/main/resources/static/<portal>-login.html` and keep:
```html
<link rel="stylesheet" href="/css/ew-login-template.css?v=2">
<script src="/js/ew-site-chrome.js?v=5" defer></script>
<body data-ew-login data-role="NEW_ROLE" data-endpoint="/api/auth/new-portal">
```

## 2. Adding a New Dashboard
Copy [`_template.html`](file:///./_template.html) to `src/main/resources/static/dashboards/<portal>.html` and keep:
```html
<link rel="stylesheet" href="/css/professional-dashboard.css?v=20">
<link rel="stylesheet" href="/css/ew-root-template.css?v=3">
<script src="/js/ew-site-chrome.js?v=5" defer></script>
<body data-ew-dashboard data-role="NEW_ROLE" data-login="/index.html">
```
