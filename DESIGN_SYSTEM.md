# CraveKart Design System (`DESIGN_SYSTEM.md`)

## 1. Foundations & Tokens
All tokens live in `:root` in `src/main/webapp/css/style.css` with automatic system + manual light/dark override via `[data-theme="dark"]` set inline before first paint to prevent FOUC, plus dynamic `[data-mood="..."]` accent themes.

### Palette
- **Light (`:root`)**: `--canvas: #FFF8F1`, `--canvas-soft: #FFEFE0`, `--surface: #FFFFFF`, `--ink: #1A120E`, `--ink-2: #4A3B33`, `--ink-muted: #7C6A60`.
- **Dark (`[data-theme="dark"]`)**: `--canvas: #14100E`, `--canvas-soft: #1E1815`, `--surface: #261F1B`, `--ink: #FFF8F1`, `--ink-2: #E6D7CC`, `--ink-muted: #A8978D`.
- **Mood Accents**: `fire` (`#FF5200`), `volt` (`#6D28D9`), `rose` (`#E11D48`), `leaf` (`#16A34A`), `sky` (`#0284C7`), `amber` (`#D97706`).

### Spacing, Radius, Z-Index & Elevation
- **4/8 Spacing**: `--sp-1: 4px`, `--sp-2: 8px`, `--sp-3: 12px`, `--sp-4: 16px`, `--sp-5: 20px`, `--sp-6: 24px`, `--sp-8: 32px`, `--sp-12: 48px`.
- **Radius**: `--r-sm: 10px`, `--r-md: 16px`, `--r-lg: 22px`, `--r-xl: 28px`, `--r-pill: 999px`.
- **Z-Index**: `--z-base: 1`, `--z-sticky: 900`, `--z-nav: 1000`, `--z-fab: 2200`, `--z-drawer: 3000`, `--z-modal: 3500`, `--z-toast: 4200`, `--z-splash: 5000`.
- **Elevation (1–5)**: `--shadow-1` (hairline ambient) to `--shadow-5` (hero float + warm glow `--glow-brand`).

### Fluid Typography Scale
- `--fs-display: clamp(1.9rem, 3.6vw, 3.1rem)` (`Outfit`)
- `--fs-h1: clamp(1.5rem, 2.5vw, 2.2rem)`
- `--fs-h2: clamp(1.22rem, 1.8vw, 1.65rem)`
- `--fs-body: 0.96rem` (`Plus Jakarta Sans`)
- `--fs-sm: 0.84rem`, `--fs-xs: 0.74rem`

---

## 2. Core Components (Living Showcase at `/styleguide`)
- **Buttons**: `.btn`, `.btn-primary`, `.btn-secondary`, `.btn-ghost`, `.btn-danger`, `.btn-icon`, `.is-loading`, `.is-success` morph + `.ripple-host` + `.magnetic-btn`.
- **Forms**: `.fl-field` floating label inputs (`:placeholder-shown` + spring label + inline error), `.otp-box-row` / `.otp-digit`, `.pw-meter`, `.ck-switch` (squash-stretch toggle), `.select`, `.ck-check`.
- **Navigation & Containers**: `.cw-navbar` glass shell, `.ck-tabs` with sliding `.ck-tab-ink`, `.ck-seg` segmented control, `.ck-accordion`, `.ck-modal`, `.ck-sheet` drag-to-dismiss bottom sheet, `.ck-popover`, `.ck-tooltip`, `.ck-breadcrumb`.
- **Feedback & Progress**: `.toast-item` with depleting `.toast-bar`, `.ck-snackbar` with Undo CTA, `.skeleton-card`, `.ck-stepper`, `.ck-progress-ring` SVG circular progress.
- **Data & Cards**: `.sw-rest-card` (tilt + specular shine + badge shimmer), `.ck-kpi-card` with inline SVG sparkline, `.ck-table` sticky sortable/searchable wrapper, `.ck-avatar`, `.ck-stars`, `.ck-empty-state` animated SVG blocks.
