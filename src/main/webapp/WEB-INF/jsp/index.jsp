<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <link rel="icon" type="image/png" href="${pageContext.request.contextPath}/images/ew-logo.png" />
    <title>Entertainment World™ — The Complete Entertainment Business Platform</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/tailwind-bundle.css" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/home-light.css" />
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/ew-home-template.css?v=2" />
    <script src="${pageContext.request.contextPath}/js/ew-site-chrome.js?v=13" defer></script>
    <style>
        html { scroll-behavior: smooth; }
        #ew-rope-stars-canvas {
            position: fixed;
            inset: 0;
            width: 100%;
            height: 100%;
            z-index: 0;
            pointer-events: none;
        }
        /* 3D Pop-Out Cutout Card Effect (CSS-only backdrops, no external images) */
        @font-face {
            font-family: "Exoct";
            src: url("https://assets.codepen.io/1480814/films.EXH_____.ttf");
        }
        .jsp-role-row, #how-it-works {
            overflow-x: clip !important;
            overflow-y: visible !important;
        }
        .ew-pop-figure {
            width: min(330px, 100%);
            aspect-ratio: 1;
            margin: 18px auto 54px;
            padding: 5px 20px 0;
            box-sizing: border-box;
            display: grid;
            grid-template-rows: 100%;
            cursor: pointer;
            position: relative;
            z-index: 1;
            filter: drop-shadow(0 0 20px rgb(0 0 0 / 32%));
        }
        .ew-pop-figure:hover { z-index: 15; }
        .ew-pop-figure::before {
            content: "";
            position: absolute;
            z-index: -1;
            inset: 0;
            border-radius: 22px;
            border: 1px solid rgba(255, 255, 255, 0.22);
            background:
                radial-gradient(circle at 50% 25%, rgba(251, 191, 36, 0.28), transparent 60%),
                linear-gradient(155deg, #1e1b4b 0%, #312e81 52%, #0f172a 100%);
            transform-origin: bottom;
            filter: brightness(.95);
            transition: .5s;
        }
        .ew-pop-figure.is-role-1::before {
            background:
                radial-gradient(circle at 50% 25%, rgba(244, 63, 94, 0.38), transparent 62%),
                linear-gradient(155deg, #4c0519 0%, #9f1239 50%, #1e1b4b 100%);
        }
        .ew-pop-figure.is-role-2::before {
            background:
                radial-gradient(circle at 50% 25%, rgba(168, 85, 247, 0.38), transparent 62%),
                linear-gradient(155deg, #2e1065 0%, #6d28d9 50%, #0f172a 100%);
        }
        .ew-pop-figure.is-role-3::before {
            background:
                radial-gradient(circle at 50% 25%, rgba(56, 189, 248, 0.38), transparent 62%),
                linear-gradient(155deg, #082f49 0%, #0369a1 50%, #0f172a 100%);
        }
        .ew-pop-figure.is-role-4::before {
            background:
                radial-gradient(circle at 50% 25%, rgba(245, 158, 11, 0.38), transparent 62%),
                linear-gradient(155deg, #451a03 0%, #b45309 50%, #1c1917 100%);
        }
        .ew-pop-figure.is-role-5::before {
            background:
                radial-gradient(circle at 50% 25%, rgba(16, 185, 129, 0.38), transparent 62%),
                linear-gradient(155deg, #022c22 0%, #047857 50%, #0f172a 100%);
        }
        .ew-pop-figure img {
            grid-area: 1 / 1;
            width: 100% !important;
            height: 100% !important;
            max-width: none !important;
            object-fit: contain !important;
            object-position: bottom center !important;
            filter: contrast(.85) brightness(.82);
            place-self: end center;
            transition: .5s;
        }
        .ew-pop-figure figcaption {
            grid-area: 1 / 1;
            width: calc(100% + 40px);
            padding: 8px 12px;
            font-family: "Exoct", "Plus Jakarta Sans", sans-serif;
            color: #fff;
            font-size: min(26px, 4.4vmin);
            letter-spacing: 0.06em;
            text-align: center;
            place-self: end center;
            transform: perspective(500px) translateY(100%) rotateX(-90deg);
            backface-visibility: hidden;
            transform-origin: top;
            background: #000;
            border-radius: 0 0 12px 12px;
            transition: .5s;
        }
        .ew-pop-figure:hover img {
            width: 128% !important;
            height: 136% !important;
            filter: contrast(1) brightness(1);
        }
        .ew-pop-figure:hover::before {
            filter: brightness(.35);
            transform: perspective(500px) rotateX(60deg);
        }
        .ew-pop-figure:hover figcaption {
            transform: perspective(500px) translateY(100%) rotateX(-30deg);
        }
        @media (prefers-reduced-motion: reduce) {
            .ew-pop-figure::before,
            .ew-pop-figure img,
            .ew-pop-figure figcaption {
                transition: none !important;
            }
        }
    </style>
</head>
<body data-ew-page="home" class="bg-white text-slate-900 antialiased">
    <div id="top" class="relative min-h-screen text-slate-900">
        <div class="relative z-10">
            <jsp:include page="/WEB-INF/jsp/includes/navbar.jsp" />

            <main>
                <jsp:include page="/WEB-INF/jsp/includes/hero-slider.jsp" />
                <jsp:include page="/WEB-INF/jsp/includes/workspace-dashboards.jsp" />
                <jsp:include page="/WEB-INF/jsp/includes/how-it-works-roles.jsp" />
                <jsp:include page="/WEB-INF/jsp/includes/stats-testimonials.jsp" />
            </main>

            <jsp:include page="/WEB-INF/jsp/includes/footer-modals.jsp" />
        </div>
    </div>

    <script src="${pageContext.request.contextPath}/js/ew-unified-rope-bg.js"></script>
    <script src="${pageContext.request.contextPath}/js/home-jsp.js?v=2"></script>
<script src="${pageContext.request.contextPath}/js/ew-logo-lightbox.js?v=3"></script>
</body>
</html>
