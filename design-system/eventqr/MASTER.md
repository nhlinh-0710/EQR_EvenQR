# EventQR Design System — Master Specification (`ui-ux-pro-max`)

> Generated via `ui-ux-pro-max` (`SaaS analytics dashboard clean minimal enterprise`, Variance: 4, Motion: 3, Density: 7) and adapted for EventQR (Bilingual Vietnamese/English Event Operations & QR Check-in Platform).

## 1. Visual Direction & Principles
- **Style**: Data-Dense Enterprise SaaS Dashboard + Crisp Modern Editorial Landing
- **Mode**: Light-first high-contrast workspace (WCAG 2.2 AA ≥ 4.5:1 body text, ≥ 3:1 UI & focus indicators)
- **Anti-Patterns Strictly Forbidden**:
  - No generic purple-indigo hero gradients (`#667eea -> #764ba2`)
  - No emojis used as structural icons (use consistent vector/icon set with `aria-hidden="true"` on decorative icons)
  - No duplicate `:root` token blocks across page stylesheets
  - No `!important` override wars between page CSS and `design-system.css`
  - No user pages importing admin stylesheets (`admin/dashboard.css`)

## 2. Color Tokens (`:root` in `frontend/css/design-system.css`)

| Role | Token | Hex | Contrast / Usage |
|---|---|---|---|
| Primary Brand | `--eqr-primary` | `#1E40AF` | Primary CTAs, active nav, focus rings (8.5:1 on white) |
| Primary Hover | `--eqr-primary-hover` | `#1D4ED8` | Hover state for primary interactive elements |
| Primary Deep | `--eqr-primary-deep` | `#1E3A8A` | Headings, emphasis ink, dark navy hero accents |
| Primary Soft | `--eqr-primary-soft` | `#EFF6FF` | Active nav pill, info callout tint |
| Secondary | `--eqr-secondary` | `#2563EB` | Secondary interactive links & chart series |
| Accent / Highlight | `--eqr-accent` | `#D97706` | Amber highlight, VIP badges, urgency callouts |
| Accent Soft | `--eqr-accent-soft` | `#FFFBEB` | Warning / VIP soft container background |
| Success | `--eqr-success` | `#059669` | Verified QR check-in, active/ongoing status |
| Success Soft | `--eqr-success-soft` | `#ECFDF5` | Success badge & confirmation banners |
| Warning | `--eqr-warning` | `#D97706` | Pending / capacity warnings |
| Warning Soft | `--eqr-warning-soft` | `#FEF3C7` | Warning badge tint |
| Danger / Destructive | `--eqr-danger` | `#DC2626` | Cancel, delete, invalid QR, error alerts |
| Danger Soft | `--eqr-danger-soft` | `#FEF2F2` | Danger badge & error alert container |
| Canvas Background | `--eqr-bg` | `#F8FAFC` | Application page canvas |
| Card / Surface | `--eqr-surface` | `#FFFFFF` | Cards, sidebar, modals, tables |
| Subtle Surface | `--eqr-surface-subtle` | `#F1F5F9` | Table headers, secondary buttons, input hover |
| Muted Surface | `--eqr-muted` | `#E9EEF6` | Subtle dividers & tinted containers |
| Border Default | `--eqr-border` | `#E2E8F0` | Card borders, inputs, section dividers |
| Border Accent | `--eqr-border-accent` | `#BFDBFE` | Active card highlights & info borders |
| Border Strong | `--eqr-border-strong` | `#CBD5E1` | Hover borders, inputs |
| Ink Primary | `--eqr-text` | `#0F172A` | Primary body & heading text (16.5:1 on white) |
| Ink Secondary | `--eqr-text-secondary` | `#475569` | Labels, metadata, descriptions (7.5:1 on white) |
| Ink Muted | `--eqr-text-muted` | `#64748B` | Captions, placeholders (4.7:1 on white — AA safe) |
| Focus Ring | `--eqr-ring` | `#1E40AF` | `2px solid var(--eqr-ring); outline-offset: 2px` |

## 3. Typography
- **UI Sans (`--eqr-font-sans`)**: `'Plus Jakarta Sans', 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif` (full Vietnamese diacritics support)
- **Data / Monospace (`--eqr-font-mono`)**: `'Fira Code', 'JetBrains Mono', ui-monospace, SFMono-Regular, monospace` (for QR codes, ticket IDs `#12-E4-U9`, KPI numbers)
- **Tabular Numerals**: Apply `font-variant-numeric: tabular-nums` on KPI stat numbers, counts, dates, and table numeric columns.
- **Scale**:
  - `--eqr-text-xs`: `0.75rem` (12px)
  - `--eqr-text-sm`: `0.875rem` (14px)
  - `--eqr-text-base`: `1rem` (16px)
  - `--eqr-text-lg`: `1.125rem` (18px)
  - `--eqr-text-xl`: `1.25rem` (20px)
  - `--eqr-text-2xl`: `1.5rem` (24px)
  - `--eqr-text-3xl`: `1.875rem` (30px)

## 4. Spacing, Radius & Elevation (8px Rhythm)
- **Spacing**: `--eqr-space-1: 4px`, `--eqr-space-2: 8px`, `--eqr-space-3: 12px`, `--eqr-space-4: 16px`, `--eqr-space-5: 20px`, `--eqr-space-6: 24px`, `--eqr-space-8: 32px`, `--eqr-space-12: 48px`
- **Layout Dimensions**: `--eqr-sidebar-width: 264px`, `--eqr-header-height: 68px`, `--eqr-container-max: 1280px`
- **Radii**: `--eqr-radius-sm: 6px`, `--eqr-radius-md: 10px`, `--eqr-radius-lg: 14px`, `--eqr-radius-xl: 20px`, `--eqr-radius-pill: 9999px`
- **Shadows**:
  - `--eqr-shadow-xs: 0 1px 2px rgba(15, 23, 42, 0.05)`
  - `--eqr-shadow-sm: 0 1px 3px rgba(15, 23, 42, 0.08), 0 1px 2px rgba(15, 23, 42, 0.04)`
  - `--eqr-shadow-md: 0 10px 24px -6px rgba(15, 23, 42, 0.08), 0 4px 10px -4px rgba(15, 23, 42, 0.04)`
  - `--eqr-shadow-lg: 0 20px 36px -12px rgba(15, 23, 42, 0.16)`

## 5. Motion & Accessibility
- **Transitions**: `--eqr-ease: cubic-bezier(0.2, 0, 0, 1)`, `--eqr-duration-fast: 150ms`, `--eqr-duration-base: 220ms`
- **Reduced Motion**: Always include `@media (prefers-reduced-motion: reduce)` disabling animations and non-essential transitions.
- **Keyboard & Focus**:
  - `:focus-visible { outline: 2px solid var(--eqr-ring); outline-offset: 2px; }` on all buttons, links, inputs, tabs.
  - Skip-to-content / semantic landmarks (`<aside>`, `<nav>`, `<header>`, `<main>`).
  - Modals close on `Escape` and clicking backdrop.
  - All icon-only buttons have explicit `aria-label` and `type="button"`.
  - All decorative `<i class="fas ...">` icons beside text carry `aria-hidden="true"`.

## 6. CSS Layer Architecture
1. `frontend/css/design-system.css` — Global tokens, reset, typography, buttons, badges, cards, forms, tables, modals, toasts, empty states, accessibility utilities.
2. `frontend/css/layout.css` — Shared App Shell (Sidebar, Sticky Header, Mobile Navigation Drawer, Notification Panel, Main Content grid) for BOTH `pages/admin/*` and `pages/user/*`.
3. `frontend/css/style.css` — Public Landing Page & Auth Modals (`frontend/index.html`).
4. `frontend/css/admin/*.css` & `frontend/css/user/*.css` — Slim page-specific styles referencing ONLY `var(--eqr-*)` tokens.
5. `frontend/css/chatbot.css` — Floating AI Assistant widget styled with `var(--eqr-*)` tokens.
