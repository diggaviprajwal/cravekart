# CraveKart Creative Brief

## 1. Brand Essence
**"Food you can almost taste."**  
Warm, cinematic, appetite-first, hyper-responsive, playfully human—never cold SaaS grey, never cluttered discount-banner chaos.

---

## 2. Color System
- **Signature Flame Gradient**: `#FF5200 -> #FC8019 -> #FBBF24`
- **Light Theme (Warm Cream Studio)**
  - `--canvas`: `#FFF8F1` (warm brioche cream backdrop)
  - `--canvas-soft`: `#FFEFE0` (toasted parchment tint)
  - `--surface`: `#FFFFFF`
  - `--ink`: `#1A120E` (roasted espresso ink)
  - `--ink-2`: `#4A3B33`
  - `--ink-muted`: `#7C6A60`
  - `--border`: `rgba(124, 106, 96, 0.16)`
- **Dark Theme (Deep Espresso Night Kitchen)**
  - `--canvas`: `#14100E`
  - `--canvas-soft`: `#1E1815`
  - `--surface`: `#261F1B`
  - `--ink`: `#FFF8F1`
  - `--ink-2`: `#E6D7CC`
  - `--ink-muted`: `#A8978D`
  - `--border`: `rgba(255, 248, 241, 0.11)`
- **Mood Accents** (retinted dynamically via `data-mood` on `<html>`):
  - **Fire / Default**: `#FF5200`
  - **Volt (Late-Night / Party)**: `#6D28D9`
  - **Rose (Sweet / Romance)**: `#E11D48`
  - **Leaf (Light / Healthy)**: `#16A34A`
  - **Sky (Hurry / Express)**: `#0284C7`
  - **Amber (Budget / Comfort)**: `#D97706`

---

## 3. Typography & Hierarchy
- **Headings**: `Outfit` (`font-weight: 700..800`, `-0.03em` tracking, fluid `clamp()` sizing).
- **Body & UI**: `Plus Jakarta Sans` (`400..700`).
- **Editorial Hero Accent**: `Fraunces` italic serif highlight for poetic punch words (*"taste"*, *"warmth"*, *"now"*), paired with geometric `Outfit` titles.

---

## 4. Shape, Depth & Materiality
- Card border radius: `22px–28px`; modals/sheets: `28px`; pills: `999px`.
- 5-level elevation tokens mixing soft ambient shadow + subtle warm ember glow on active/interactive cards.
- Frosted glass surfaces (`backdrop-filter: blur(20px) saturate(1.6)`) with `1px` specular hairline borders.
- Subtle organic ambient mesh blobs behind hero/mood areas + delicate film-grain overlay (`opacity: 0.025`).

---

## 5. Photography & Copy Voice
- Warm saturated food framing (`aspect-ratio: 4/3` cards, `16/9` menu banners), blur-up fade on load, custom gradient + dish icon fallback on `onerror`.
- **Voice**: crisp, warm, subtly witty:
  - *"Hungry? Same."*
  - *"Your biryani is doing 40 km/h."*
  - *"Cart's looking lonely."*
  - *"Picked for your craving · 94% match"*
