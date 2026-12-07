# CraveKart Motion Specification (`MOTION_SPEC.md`)

## 1. Timing & Easing Tokens
- `--dur-instant`: `100ms` (tap compress, ripple start)
- `--dur-fast`: `180ms` (chip toggles, tooltip, underline slide)
- `--dur-base`: `300ms` (cards, drawers, filter FLIP, sheet settle)
- `--dur-slow`: `600ms` (hero reveal, page crossfade, checkmark draw)
- `--dur-hero`: `900ms` (splash curtain lift, cinematic headline entrance)
- `--ease-out`: `cubic-bezier(0.22, 1, 0.36, 1)`
- `--ease-spring`: `cubic-bezier(0.34, 1.56, 0.64, 1)`
- `--ease-in-out`: `cubic-bezier(0.65, 0, 0.35, 1)`
- Stagger step: `55ms` per card/row (capped at `440ms`).

## 2. Core Principles
1. Animate `transform` and `opacity` (and GPU-friendly `clip-path` selectively) at 60fps; avoid layout thrashing.
2. **IntersectionObserver** triggers scroll reveals and pauses off-screen ambient motion/video.
3. **FLIP technique** (`First -> Last -> Invert -> Play`) powers Mood Engine card reordering.
4. **`prefers-reduced-motion: reduce`**: disables parallax, 3D tilt, particles, marquee, and collapses transitions to calm crossfades (`0.01ms`..`150ms`).

## 3. Signature Animation Catalogue (16 Modules)
1. **Splash Curtain**: rotating plate SVG + rising CSS steam wisps on initial session visit -> smooth upward curtain reveal.
2. **Hero Theatre**: Ken-Burns + video slow-mo toggle, word-by-word mask-up headline, shimmering gradient keyword, cursor-reactive parallax ingredient layer (`🍅 🌿 🌶️ 🧀`).
3. **Search Sheet**: glass pill bar expands smoothly into focused search sheet with typewriter dish placeholder cycle, pulsing voice ring, and staggered suggestions.
4. **Mood Engine**: 7 moods retint `--brand` CSS accent + morph backdrop blobs + FLIP-reorder restaurant cards cleanly.
5. **Card Craft**: staggered `reveal-on-scroll`, hover lift + photo zoom + diagonal `.shine-sweep`, subtle 3D pointer tilt (`perspective(800px)`), heart particle burst (`8` embers), hot badge pulse.
6. **Craving Carousels**: snap scroll with edge-fade gradient masks and magnetic arrow controls.
7. **Add-to-Cart Choreography**: thumbnail clone shrinks and arcs along quadratic Bezier curve via `requestAnimationFrame` -> cart pill spring bounce + badge pop + digit odometer roll + optional WebAudio pop + haptic buzz + `ADD` morphs into `- 1 +` spring stepper.
8. **Menu Theatre**: hero parallax + overlapping glass summary card, sticky category bar with sliding indicator pill, draggable swipe-to-dismiss customization bottom sheet + live price tween.
9. **Checkout Delight**: smooth step-progress fill, coupon ticket-tear celebration + bill count-up roll, pay button spinner -> checkmark morph.
10. **Order Placed Celebration**: canvas confetti burst + SVG `stroke-dashoffset` checkmark draw + riding scooter banner.
11. **Live Tracking Theatre**: progressive route polyline draw, eased RAF glider marker aligned to route bearing, pulsing destination beacon, depleting circular SVG ETA ring, animated stage icons, text-roll live status sentence.
12. **Empty/Offline/Error Art**: looping bespoke SVG mini-animations (fork wobble, wandering scooter, sleeping cloud) with single clear action.
13. **View Transitions**: `@view-transition { navigation: auto; }` + CSS transition names on restaurant hero images where supported.
14. **Micro-Interactions**: `.ripple-host` ink ripples, magnetic primary buttons, floating spring labels, squash-stretch switches, progress-bar toasts, swipe-to-dismiss cart items with Undo snackbar, scroll progress meter + back-to-top FAB.
15. **Ambient Life**: dark-mode toggle circular reveal via `clip-path` View Transitions / fallback halo, trending live marquee ticker, steam wisps on hot dishes.
16. **Scroll Storytelling**: `animation-timeline: view()` parallax reveals with automatic IntersectionObserver fallback.
