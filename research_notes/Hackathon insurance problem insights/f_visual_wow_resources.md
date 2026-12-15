# Visual "wow" resources for a 3-hour insurance hackathon demo and pitch (React/Next.js or React+Vite, optional FastAPI)

Research date: 2026-12-15. Method notes for the report writer:
- Licence and latest-version data for every npm package below came from a live query of the npm registry (`https://registry.npmjs.org/<package>/latest`) on 2026-12-15. That is the most reliable data in these notes. It is cited as "npm registry".
- GitHub star counts could NOT be collected: the GitHub API was blocked for this session, and direct fetches of vercel.com and ui.aceternity.com also failed (network allowlist). Star counts are therefore a gap throughout. Where a source quoted stars, it is noted.
- Statements marked "(prior knowledge, not re-verified)" in Inferences come from the researcher's background knowledge and were not checked against a source this session.

## 1. UI component libraries: polish, setup speed, licences and quirks

### Takeaway
shadcn/ui (MIT) is the base to build on: it is the shared foundation for Magic UI, Tremor's copy-paste components and many "blocks" sites, and its CLI pulls in components from other registries. Add Magic UI (MIT free tier) for animated hero/number effects and Tremor (free since the Vercel acquisition) for dashboard cards and charts. Aceternity's free tier is usable but smaller, with a paid Pro tier. Origin UI has become coss ui, whose new code is AGPLv3, so use it with care in a public repo.

### Cited Findings
- `shadcn` CLI: latest 4.24.1, licence MIT. — [npm registry](https://registry.npmjs.org/shadcn/latest)
- `radix-ui` (unified Radix primitives package): 1.8.4, MIT. — [npm registry](https://registry.npmjs.org/radix-ui/latest)
- `@mantine/core`: 9.9.1, MIT. — [npm registry](https://registry.npmjs.org/@mantine/core/latest)
- `@heroui/react`: 3.2.9, licence Apache-2.0 (HeroUI is now on major version 3). — [npm registry](https://registry.npmjs.org/@heroui/react/latest)
- `@tremor/react`: 3.18.7, licence field "Apache 2.0" in npm metadata. — [npm registry](https://registry.npmjs.org/@tremor/react/latest)
- Vercel acquired Tremor. All Tremor products, including Tremor Blocks, became free and open source, with Blocks under MIT "alongside the npm package and copy-paste components". The library has about 35 components and 300 copy-paste blocks. — [Vercel blog: Vercel acquires Tremor](https://vercel.com/blog/vercel-acquires-tremor) (via search snippet; the page itself could not be fetched)
  - Licence conflict: the Vercel post says MIT for Blocks, while npm metadata for `@tremor/react` says Apache 2.0. Both are permissive, so there is no practical problem for a public hackathon repo.
- Magic UI: the free library is MIT, with 150+ animated components that are copied into your codebase. The paid "Magic UI Pro" is mainly premium landing-page templates. Pro pricing pages give inconsistent figures: $499/month, $14/month, and a one-off $99–149 in a third-party review. — [designrevision.com Magic UI alternatives (2026)](https://designrevision.com/alternatives/magic-ui); [pro.magicui.design/pricing](https://pro.magicui.design/pricing); [pro.magicui.design/license](https://pro.magicui.design/license)
- Aceternity UI: 100+ free copy-paste components. All-Access Pro costs $169 (1-year), $199 (lifetime) or $1,590 (team of 10), per its brand-facts page dated 2026-12-01. The licence page covers Pro terms; the free-tier licence text could not be retrieved. Marketplace items carry a separate author-to-buyer licence. — [ui.aceternity.com/brand-facts](https://ui.aceternity.com/brand-facts); [ui.aceternity.com/licence](https://ui.aceternity.com/licence); [marketplace.aceternity.com/licence](https://marketplace.aceternity.com/licence)
- Origin UI is now "coss ui" at coss.com/ui. The repository's default licence is AGPLv3. The legacy Origin UI code in `apps/origin/` stays MIT; one fork also lists `apps/ui/` as MIT, so sources disagree. coss ui is built on Base UI primitives rather than Radix, and publishes a shadcn registry with 362 components. Legacy Origin UI components get "limited support and maintenance". — [coss README (jsDelivr mirror)](https://cdn.jsdelivr.net/gh/cosscom/coss@main/README.md); [bestofjs: coss.com (formerly Origin UI)](https://bestofjs.org/projects/originui); [tailkits: coss ui](https://tailkits.com/components/coss-ui/); [coss roadmap](https://coss.com/ui/docs/roadmap)
- Small polish primitives often used with shadcn, all MIT: `sonner` 2.0.8 (toasts), `vaul` 1.1.2 (drawer), `cmdk` 1.1.1 (command palette). — [npm: sonner](https://registry.npmjs.org/sonner/latest); [npm: vaul](https://registry.npmjs.org/vaul/latest); [npm: cmdk](https://registry.npmjs.org/cmdk/latest)

### Inferences
- Fastest path for a 3-hour build: `npx shadcn@latest init`, then add only the components needed (card, badge, tabs, table, chart, skeleton, sonner). Magic UI and Tremor both copy-paste into a shadcn/Tailwind project, so a team does not have to mix design systems.
- Avoid mixing Mantine or HeroUI with shadcn in the same app. They bring their own theming, which costs time and makes the app look inconsistent. Pick one: shadcn is the most common choice and has the most copy-paste "wow" add-ons.
- Aceternity's free effects (for example spotlight, beams and 3D cards) are well suited to a landing or title screen. Do not copy Pro components into a public repo. (Component names are prior knowledge, not re-verified.)
- For coss ui, copy only from the MIT legacy Origin UI set, or accept that AGPLv3 code would make the repo copyleft.
- Quirk (prior knowledge, not re-verified): shadcn has recently moved to Tailwind v4 and React 19 defaults. Older Magic UI or Aceternity snippets written for Tailwind v3 config can need small edits to `tailwind.config` or CSS variables.

### Gaps
- No GitHub star counts were collected (the GitHub API was blocked).
- The text of Aceternity's licence for its free components was not retrieved, so it is unclear whether it carries redistribution limits.
- The current Magic UI Pro price is unresolved because the sources conflict.

## 2. Charts and dataviz: which look best out of the box

### Takeaway
For a dark, premium dashboard in minutes, Tremor or shadcn Charts (both styled wrappers around Recharts) give the cleanest default look. Apache ECharts gives the most "wow" for gauges, animated transitions and dense data (ideal for a risk-score gauge). Nivo has the most distinctive default palette. visx and Observable Plot are powerful, but too low-level or too plain for a 3-hour build.

### Cited Findings
- Licences and versions: `recharts` 3.11.3 MIT; `@nivo/core` 0.99.0 MIT; `echarts` 6.1.0 Apache-2.0; `echarts-for-react` 3.1.0 MIT; `@visx/visx` 4.0.0 MIT; `@observablehq/plot` 0.6.19 ISC. — [npm: recharts](https://registry.npmjs.org/recharts/latest); [npm: @nivo/core](https://registry.npmjs.org/@nivo/core/latest); [npm: echarts](https://registry.npmjs.org/echarts/latest); [npm: echarts-for-react](https://registry.npmjs.org/echarts-for-react/latest); [npm: @visx/visx](https://registry.npmjs.org/@visx/visx/latest); [npm: @observablehq/plot](https://registry.npmjs.org/@observablehq/plot/latest)
- Tremor is described as the best fit for SaaS dashboards, with "pre-styled chart components that match shadcn/ui aesthetics out of the box". The catch is that it "fights you" if your design system uses a different visual language. — [pkgpulse: Recharts v3 vs Tremor vs Nivo (2026)](https://www.pkgpulse.com/guides/recharts-v3-vs-tremor-vs-nivo-react-charting-2026)
- Nivo is "well-designed and has a distinctive visual style", with sensible colour schemes out of the box, but a heavier bundle than Recharts. — [querio.ai: 8 top React chart libraries 2026](https://querio.ai/articles/best-react-chart-libraries-data-visualization); [Speakeasy: Nivo vs Recharts (older post)](https://www.speakeasy.com/blog/nivo-vs-recharts)
- Recharts is the plainest by default but "a breeze to drop into an existing app" to produce clean charts with little code. — [LogRocket: top React chart libraries](https://blog.logrocket.com/top-5-react-chart-libraries/)
- ECharts' built-in animation system is described as "genuinely impressive", and it is recommended for large datasets and a wide variety of chart types. — [chartts: best React chart libraries 2026](https://chartts.pages.dev/blog/best-react-chart-libraries-2026); [DEV: top 7 React chart libraries 2026](https://dev.to/basecampxd/top-7-react-chart-libraries-for-2026-features-use-cases-and-benchmarks-412c)
- Caveat: several of these comparison sources are SEO roundups, and "best looking" is subjective. — (assessment of the sources above)

### Inferences
- Insurance mapping:
  - Loss ratio over time: Tremor or shadcn `AreaChart` with a gradient fill, plus a reference line at a target such as 65%.
  - Claims by status: Tremor `BarList` or `DonutChart`.
  - Risk score: an ECharts `gauge` series with an animated needle and colour bands.
  - Exposure by region: an ECharts or Nivo treemap.
  - Severity calendar: a Nivo `Calendar` heatmap.
  (Component and series names are prior knowledge, not re-verified.)
- Use one chart library for the whole dashboard plus at most one specialist (ECharts for the gauge). This keeps the styling consistent.
- ECharts with `echarts-for-react` has a built-in dark theme (`theme="dark"`) and smooth `setOption` transitions. Live-updating KPIs look strong with a 1–2 second update interval (prior knowledge, not re-verified).

### Gaps
- There is no authoritative visual benchmark; the "best looking" judgements rest on blog roundups.
- shadcn Charts' current version and its underlying Recharts version were not checked directly.

## 3. Maps and geo wow without an API key

### Takeaway
The most cinematic look with no key is deck.gl over a MapLibre GL basemap fed by OpenFreeMap tiles (no registration, no key, no request limits). Use a pitched 3D camera, extruded HexagonLayer columns for exposure, ScatterplotLayer or PolygonLayer circles (built with Turf) for storm radii and cones, and an animated TripsLayer for the storm track. For a "planet" opener, react-globe.gl gives arcs, ripple rings and hex bins in a few lines. Avoid react-leaflet if licence purity matters (Hippocratic-2.1, not OSI-approved). kepler.gl is still an alpha release on npm.

### Cited Findings
- Licences and versions: `deck.gl` 9.4.2 MIT; `@deck.gl/geo-layers` 9.4.2 MIT (contains TripsLayer); `@deck.gl/maplibre` 9.4.2 MIT; `maplibre-gl` 6.22.0 BSD-3-Clause; `react-map-gl` 8.1.3 MIT; `pmtiles` 4.5.0 BSD-3-Clause; `@protomaps/basemaps` 5.7.2 BSD-3-Clause; `@turf/turf` 7.5.1 MIT; `globe.gl` 2.46.2 MIT; `react-globe.gl` 2.38.0 MIT. — [npm: deck.gl](https://registry.npmjs.org/deck.gl/latest); [npm: @deck.gl/geo-layers](https://registry.npmjs.org/@deck.gl/geo-layers/latest); [npm: @deck.gl/maplibre](https://registry.npmjs.org/@deck.gl/maplibre/latest); [npm: maplibre-gl](https://registry.npmjs.org/maplibre-gl/latest); [npm: react-map-gl](https://registry.npmjs.org/react-map-gl/latest); [npm: pmtiles](https://registry.npmjs.org/pmtiles/latest); [npm: @protomaps/basemaps](https://registry.npmjs.org/@protomaps/basemaps/latest); [npm: @turf/turf](https://registry.npmjs.org/@turf/turf/latest); [npm: globe.gl](https://registry.npmjs.org/globe.gl/latest); [npm: react-globe.gl](https://registry.npmjs.org/react-globe.gl/latest)
- `kepler.gl` latest on npm is 3.3.0-alpha.38 (MIT). The "latest" tag is an alpha release. — [npm: kepler.gl](https://registry.npmjs.org/kepler.gl/latest)
- `react-leaflet` 5.0.0 is licensed Hippocratic-2.1. Some organisations replace it with MIT alternatives, and scanners flag a "software distribution restriction". — [npm: react-leaflet](https://registry.npmjs.org/react-leaflet/latest); [UIP special license notes](https://uip-urban-intelligence-platform.github.io/UIP-Urban_Intelligence_Platform/docs/third-party-deps/special-notes); [Spectra Assure](https://secure.software/npm/packages/react-leaflet)
- OpenFreeMap's public instance needs no registration, API keys or cookies, and has no limits on map views or requests. It is provided as-is and may change or be discontinued. — [Simon Willison on OpenFreeMap](https://simonwillison.net/2024/Sep/28/openfreemap); [MapLibre-GL & OpenFreeMap example](https://fil.github.io/pangea/party/maplibre-openfreemap)
- The official MapLibre "3D buildings" example uses a MapTiler key, so do not copy it as-is. An OpenFreeMap-based example uses the OpenFreeMap vector tiles' building layer instead. — [MapLibre 3D buildings example](https://maplibre.org/maplibre-gl-js/docs/examples/3d-buildings/); [MapLibre-GL & OpenFreeMap](https://fil.github.io/pangea/party/maplibre-openfreemap)
- For MapLibre GL v4.5.1+, deck.gl recommends `MapboxOverlay`/`MapLibreOverlay` from `@deck.gl/maplibre`. Interleaved mode makes deck.gl objects occlude correctly with 3D map content. — [deck.gl: Using with MapLibre](https://deck.gl/docs/developer-guide/base-maps/using-with-maplibre)
- TripsLayer visualises data in motion over time. Each item has a path plus matching timestamps, and a `currentTime` prop drives the playhead, looped with `requestAnimationFrame`. — [deck.gl: Animations and Transitions](https://deck.gl/docs/developer-guide/animations-and-transitions); [Google Maps + deck.gl TripsLayer sample](https://developers.google.com/maps/documentation/javascript/examples/deckgl-tripslayer)
- HexagonLayer supports `extruded: true`, `getElevationWeight` and an `elevationScale` transition, so the columns "grow" from the ground on load. — [deck.gl: Animations and Transitions](https://deck.gl/docs/developer-guide/animations-and-transitions); [deck.gl HexagonLayer gallery](https://deck.gl/gallery/hexagon-layer)
- react-globe.gl offers Arcs, Polygons, Hex Bin (H3-based prisms), Hexed Polygons and self-propagating Ripple Rings layers, each with demos. — [react-globe.gl GitHub](https://github.com/vasturiano/react-globe.gl); [npm: react-globe.gl](https://www.npmjs.com/package/react-globe.gl)
- No published example was found that combines OpenFreeMap, MapLibre 3D buildings and deck.gl end to end, or that uses hurricane-track data with TripsLayer. — (search results above)

### Inferences
- Storm wow recipe (about 45–60 min):
  - `react-map-gl/maplibre` with the OpenFreeMap "liberty" or "dark" style URL, `pitch: 50`, `bearing: -20`.
  - deck.gl `HexagonLayer` of insured locations, extruded by sum insured.
  - `turf.circle(center, radiusKm)` rings for wind radii (34/50/64 kt) in a `GeoJsonLayer` with translucent fills.
  - A cone of uncertainty built with `turf.union` of growing circles along the forecast track (turf function names are prior knowledge, not re-verified).
  - A `TripsLayer` animating the storm path with a glowing trail.
  - Clicking a hex opens a side panel with policies and claims inside the cone.
- Synthetic or public data is enough for a demo. Use a hand-made GeoJSON track; do not depend on live feeds during a 3-hour build.
- Protomaps (`pmtiles` with `@protomaps/basemaps`) is the fallback if OpenFreeMap is unreachable: a single static `.pmtiles` file can be self-hosted, which makes the demo work offline.
- react-globe.gl is the quickest "cinematic opener" (rotating dark globe, arcs from HQ to claim locations, ripple rings at storm landfall). It needs no tiles at all if you use its bundled or local textures (prior knowledge, not re-verified).
- deck.gl and MapLibre need WebGL. Test on the demo laptop and projector early.

### Gaps
- Whether the react-globe.gl example textures load from a third-party CDN (an offline risk) was not checked.
- The current OpenFreeMap style URLs and the building source-layer name were not re-verified.
- No GitHub stars were collected for deck.gl, MapLibre or kepler.gl.

## 4. Animation and motion

### Takeaway
Motion (formerly Framer Motion, MIT) is the default for React UI motion: layout animations for a claims timeline, enter/exit for an incident feed. Add NumberFlow or a Magic UI number ticker for animated KPIs, AutoAnimate for one-line list animations, and canvas-confetti for the "claim settled" moment. GSAP is now free including all former Club plugins, but under a custom "no charge" licence rather than an OSI licence. It is fine for a hackathon. LottieFiles' free animations are usable commercially under the Lottie Simple License.

### Cited Findings
- Versions and licences: `motion` 15.0.2 MIT; `@formkit/auto-animate` 0.11.0 MIT; `@react-spring/web` 10.1.2 MIT; `canvas-confetti` 1.9.4 ISC; `@number-flow/react` 0.6.2 MIT; `lottie-react` 3.1.2 MIT; `@lottiefiles/dotlottie-react` 0.22.3 MIT. — [npm: motion](https://registry.npmjs.org/motion/latest); [npm: @formkit/auto-animate](https://registry.npmjs.org/@formkit/auto-animate/latest); [npm: @react-spring/web](https://registry.npmjs.org/@react-spring/web/latest); [npm: canvas-confetti](https://registry.npmjs.org/canvas-confetti/latest); [npm: @number-flow/react](https://registry.npmjs.org/@number-flow/react/latest); [npm: lottie-react](https://registry.npmjs.org/lottie-react/latest); [npm: @lottiefiles/dotlottie-react](https://registry.npmjs.org/@lottiefiles/dotlottie-react/latest)
- `gsap` 3.15.1 licence field: "Standard 'no charge' license: https://gsap.com/standard-license"; `@gsap/react` 2.1.2 "SEE LICENSE AT https://gsap.com/standard-license". — [npm: gsap](https://registry.npmjs.org/gsap/latest); [npm: @gsap/react](https://registry.npmjs.org/@gsap/react/latest)
- Webflow made GSAP free for everyone, including the formerly paid Club plugins (SplitText, MorphSVG and others), effective 2025-04-30. Commercial use is covered. The licence excludes "Competitive Products" (visual animation builders similar to Webflow), and Webflow may amend the licence for newer versions. — [Webflow blog: GSAP becomes free](https://webflow.com/blog/gsap-becomes-free); [GSAP standard licence](https://gsap.com/community/standard-license/); [Webflow help: Use GSAP in Webflow](https://help.webflow.com/hc/en-us/articles/40538857574419-Use-GSAP-in-Webflow)
- LottieFiles free animations fall under the Lottie Simple License: free download and use for personal and commercial purposes. You may not compile them into a competing service or add DRM or extra terms. Premium animations are separate. Attribution is "strongly encouraged" in one source and "required" in another, so this is unresolved. — [LottieFiles help: commercial use of free animations](https://help.lottiefiles.com/hc/en-us/articles/900002438343-Can-I-use-a-free-animation-on-Lottiefiles-for-commercial-business-use); [LottieFiles licensing basics](https://help.lottiefiles.com/animation-licensing-basics-); [LottieFiles commercial-use guide](https://help.lottiefiles.com/commercial-use-guide); [lottiefiles.com/free-animations/licence](https://lottiefiles.com/free-animations/licence)

### Inferences
- Insurance wow moments:
  - Claims timeline: Motion `layout` + `AnimatePresence`, so a new status step slides in and the progress bar fills.
  - Incident feed: AutoAnimate `useAutoAnimate()` on the `<ul>`, so new incidents drop in with one line of code.
  - KPI tiles: `<NumberFlow value={lossRatio} format={{style:'percent'}} />`, so digits roll on every update.
  - Settlement: `confetti({ particleCount: 120, spread: 70 })` when a claim reaches "Paid".
  - Empty states: a small Lottie (for example a shield or house) for "No open claims".
  (API names are prior knowledge, not re-verified.)
- Prefer Motion over GSAP in React unless you need SplitText-style headline reveals for the pitch page. Two animation systems add bundle weight and cognitive load.
- Credit Lottie authors in the README to stay on the safe side of the attribution conflict.
- Respect `prefers-reduced-motion`; Motion supports this (prior knowledge, not re-verified).

### Gaps
- The full Lottie Simple License text on attribution was not read directly.
- The current Magic UI `NumberTicker` registry URL was not verified.

## 5. 3D and visual effects

### Takeaway
React Three Fiber with drei (both MIT) is the open option for a 3D hero, such as a rotating house or car with a risk "shield", but it is a time sink. Spline is faster to design in, but its free plan watermarks web exports, and `@splinetool/react-spline` has no licence field on npm. tsParticles (MIT) gives cheap ambient particles. For a 3-hour build, a react-globe.gl globe or a deck.gl 3D map delivers more insurance-relevant 3D than a generic R3F scene.

### Cited Findings
- `@react-three/fiber` 9.8.2 MIT; `@react-three/drei` 10.7.9 MIT; `@tsparticles/react` 4.6.0 MIT. — [npm: @react-three/fiber](https://registry.npmjs.org/@react-three/fiber/latest); [npm: @react-three/drei](https://registry.npmjs.org/@react-three/drei/latest); [npm: @tsparticles/react](https://registry.npmjs.org/@tsparticles/react/latest)
- `@splinetool/react-spline` 4.2.0: the npm licence field is "None". — [npm: @splinetool/react-spline](https://registry.npmjs.org/@splinetool/react-spline/latest)
- Spline's free plan includes web exports with a watermark. Paid plans remove it; the cheapest tier is reported as about $12/seat/month billed annually, though third-party sites disagree on the tier name and price. — [Spline pricing](https://www.spline.design/pricing); [comparedge Spline pricing](https://comparedge.com/tools/spline/pricing)

### Inferences
- Skip custom R3F modelling. If you want 3D, use drei's `<Float>`, `<Environment>` and `<ContactShadows>` with a free CC0 model (for example from Poly Pizza or Kenney, not verified this session), or reuse the globe/map.
- A Spline watermark on the demo screen looks unpolished. Use Spline only for a pitch-deck image or video capture, or check its licence before embedding.

### Gaps
- Spline's runtime licence terms were not found.
- CC0 3D model sources were not verified this session.

## 6. Icons, illustrations and fonts

### Takeaway
Lucide (ISC; shadcn's default), Phosphor (MIT; has duotone and fill weights for a premium feel) and Tabler (MIT; 5,000+ icons) are all safe. Open Peeps is CC0. unDraw is free for commercial use without attribution, but its own licence bans redistribution as packs or competing services and use for AI training, so it is not MIT despite some listings. Geist and Inter are both SIL OFL 1.1 and install via npm.

### Cited Findings
- `lucide-react` 1.91.0 ISC; `@phosphor-icons/react` 2.1.10 MIT; `@tabler/icons-react` 3.59.0 MIT. — [npm: lucide-react](https://registry.npmjs.org/lucide-react/latest); [npm: @phosphor-icons/react](https://registry.npmjs.org/@phosphor-icons/react/latest); [npm: @tabler/icons-react](https://registry.npmjs.org/@tabler/icons-react/latest)
- `geist` 1.10.0 OFL-1.1; `@fontsource-variable/inter` 5.3.2 OFL-1.1. — [npm: geist](https://registry.npmjs.org/geist/latest); [npm: @fontsource-variable/inter](https://registry.npmjs.org/@fontsource-variable/inter/latest)
- unDraw grants a free, worldwide, commercial licence without attribution. It forbids compiling the assets into a similar or competing service, distributing them in packs, and using them to train AI/ML models. A licenseorg.com listing calling it MIT conflicts with the official page. — [unDraw license](https://undraw.co/license); [licenseorg.com unDraw](https://licenseorg.com/guide/design-graphics/undraw)
- Open Peeps (Pablo Stanley) is CC0: free for commercial and personal use, no attribution. — [Open Peeps](https://openpeeps.com); [licenseorg.com Open Peeps](https://licenseorg.com/guide/design-graphics/open-peeps)

### Inferences
- Pick one icon set. Lucide is free with shadcn; switch to Phosphor "duotone" only if you want a more illustrated look. Insurance-relevant glyphs such as shield-check, car-crash/car, house, cloud-lightning/hurricane, file-text, gavel and siren exist in these sets (glyph availability is prior knowledge, not re-verified).
- Fonts: Geist Sans for UI and Geist Mono for numbers and IDs. Tabular figures make the KPI tickers line up. In Next.js, `import { GeistSans } from 'geist/font/sans'` (prior knowledge, not re-verified).
- unDraw lets you recolour illustrations to your accent colour on its site, which is good for empty states and onboarding screens.

### Gaps
- Tabler and Lucide icon counts were not verified this session.

## 7. Pitch deck, demo recording and diagram tools

### Takeaway
Slidev (MIT) is the strongest code-native deck for developers: Markdown slides with Vue components, code highlighting with animated steps, Mermaid and live demos embedded. reveal.js (MIT, now v6), Marp (MIT, fastest Markdown to PDF/PPTX) and Spectacle (MIT, React-based, good if the team wants React components in slides) are the alternatives. For recording, OBS is the safe free option. Cap is open source but mostly AGPLv3; OpenScreen (MIT) and Recordly target Screen Studio-style auto-zoom. For diagrams, Excalidraw and Mermaid are MIT. Note that the tldraw SDK needs a licence key in production and shows a watermark on the free hobby key.

### Cited Findings
- `@slidev/cli` 53.3.1 MIT; `reveal.js` 6.0.2 MIT; `@marp-team/marp-cli` 4.5.1 MIT; `spectacle` 10.2.4 MIT; `@excalidraw/excalidraw` 0.18.1 MIT; `mermaid` 12.4.1 MIT. — [npm: @slidev/cli](https://registry.npmjs.org/@slidev/cli/latest); [npm: reveal.js](https://registry.npmjs.org/reveal.js/latest); [npm: @marp-team/marp-cli](https://registry.npmjs.org/@marp-team/marp-cli/latest); [npm: spectacle](https://registry.npmjs.org/spectacle/latest); [npm: @excalidraw/excalidraw](https://registry.npmjs.org/@excalidraw/excalidraw/latest); [npm: mermaid](https://registry.npmjs.org/mermaid/latest)
- `tldraw` 5.7.0: licence "SEE LICENSE IN LICENSE.md". The SDK works without a key in development. In production (HTTPS, non-loopback domain, NODE_ENV=production) it needs a key, otherwise the editor stops rendering after 5 seconds. The free hobby licence is for non-commercial use, keeps the "made with tldraw" watermark, and is granted at tldraw's discretion. — [npm: tldraw](https://registry.npmjs.org/tldraw/latest); [tldraw license key docs](https://tldraw.dev/sdk-features/license-key); [tldraw SDK License](https://tldraw.dev/legal/tldraw-license); [tldraw hobby license](https://tldraw.dev/get-a-license/hobby)
- Cap (CapSoftware/Cap) is mostly AGPLv3, with some crates (`cap-camera*`, `scap-*`) under MIT. It is built with Rust and Tauri for macOS and Windows. Its paid licence applies to the cap.so download, not to self-built versions. It is positioned as more of a Loom alternative. — [Cap GitHub](https://github.com/CapSoftware/Cap); [flaviocopes: How Cap makes money](https://flaviocopes.com/cap-business-model/); [openalternative: Screen Studio alternatives](https://openalternative.co/alternatives/screen-studio)
- OpenScreen is an MIT, open-source "sort of" Screen Studio alternative (not a 1:1 clone). Recordly builds on it and adds auto-zoom and cursor animations. OBS is the general-purpose free option but lacks auto-zoom and cursor polish. — [Hongkiat: OpenScreen](https://www.hongkiat.com/blog/openscreen-screen-studio-alternative/); [OpenScreen README](https://cdn.jsdelivr.net/gh/siddharthvaddem/openscreen@main/README.md); [AlternativeTo: Recordly](https://www.alternativeto.net/software/recordly/about/)

### Inferences
- Pitch: Slidev with `theme: seriph` or a dark theme, one slide per "who owes what, to whom, by when" beat, an embedded `<iframe>` or screenshot of the live dashboard, and Mermaid for the architecture diagram. Export a PDF backup with `slidev export`, which needs Playwright (prior knowledge, not re-verified).
- If anyone on the team is weak with Vue, Marp is the lowest-friction option: pure Markdown, one command to a PDF/PPTX.
- Record a 60–90 s backup video of the demo in case Wi-Fi, WebGL or the LLM fails on stage. OBS is safest; on a Mac, OpenScreen or Recordly add zoom polish.
- Use Excalidraw (hand-drawn look) for architecture or flow diagrams in the deck. Avoid embedding tldraw in the app because of the production licence key.

### Gaps
- Recordly's licence was not verified.
- Slidev theme names and the export dependency were not re-verified.

## 8. Generative UI: "the AI builds the screen" moment

### Takeaway
In December 2026 the safe path is the Vercel AI SDK (v7, Apache-2.0) "AI SDK UI" pattern: the model calls typed tools, and the client renders a React component per tool result (for example a `RiskGauge` or `ClaimTimeline` card) in `useChat`. `streamUI`/AI SDK RSC is experimental and paused, so avoid it. For a "model composes the whole dashboard" moment, Vercel Labs' json-render (Apache-2.0) restricts the model to a Zod-defined component catalogue and renders the JSON spec. Google's A2UI (Apache-2.0, v0.9 in April 2026) is a portable protocol with a React renderer. CopilotKit (MIT) and assistant-ui (MIT) give ready chat/agent shells.

### Cited Findings
- `ai` 7.1.5 Apache-2.0; `@ai-sdk/react` 4.0.201 Apache-2.0; `@ai-sdk/rsc` 3.0.196 Apache-2.0; `@copilotkit/react-core` 1.92.1 MIT; `@assistant-ui/react` 0.15.40 MIT; `@json-render/core` and `@json-render/react` 0.24.0 Apache-2.0; `@a2ui/react` 0.17.1 Apache-2.0. — [npm: ai](https://registry.npmjs.org/ai/latest); [npm: @ai-sdk/react](https://registry.npmjs.org/@ai-sdk/react/latest); [npm: @ai-sdk/rsc](https://registry.npmjs.org/@ai-sdk/rsc/latest); [npm: @copilotkit/react-core](https://registry.npmjs.org/@copilotkit/react-core/latest); [npm: @assistant-ui/react](https://registry.npmjs.org/@assistant-ui/react/latest); [npm: @json-render/react](https://registry.npmjs.org/@json-render/react/latest); [npm: @a2ui/react](https://registry.npmjs.org/@a2ui/react/latest)
- AI SDK RSC (`streamUI`) is marked experimental, and its development is paused. The docs recommend AI SDK UI for production. Known problems: streams cannot be aborted via server actions, and components remount and flicker on `.done()`. There is a migration guide from RSC to UI. — [AI SDK: streamUI reference](https://ai-sdk.dev/docs/reference/ai-sdk-rsc/stream-ui); [AI SDK: migrating RSC to UI](https://ai-sdk.dev/v5/docs/ai-sdk-rsc/migrating-to-ui); [Vercel community thread on RSC pause](https://community.vercel.com/t/ai-sdk-rsc-useaistate/29082)
- json-render is Vercel Labs' open-source "Generative UI" framework (Apache-2.0), launched in January 2026, with a reported 13,000+ GitHub stars. Developers define a catalogue of permitted components and actions with Zod schemas, and the LLM generates a JSON spec constrained to that catalogue. — [InfoQ: Vercel json-render](https://www.infoq.com/news/2026/03/vercel-json-render); [The New Stack: json-render](https://thenewstack.io/vercels-json-render-a-step-toward-generative-ui/); [json-render GitHub](https://github.com/vercel-labs/json-render)
- Vercel docs describe two ways to build generative UI with the AI SDK and json-render: map tool results to components, or let the model compose a layout from a catalogue. — [Vercel docs: Generative UI](https://vercel.com/docs/agent-resources/generative-ui) (via search snippet; the page could not be fetched)
- Google's A2UI v0.9 (2026-04-17) is presented as a portable, framework-agnostic generative UI standard. json-render supports A2UI as a proof of concept, and A2UI is integrated into CopilotKit. — [Google Developers Blog: A2UI v0.9](https://developers.googleblog.com/en/a2ui-v0-9-generative-ui/); [zenn.dev: json-render / MCP Apps](https://zenn.dev/tsuboi/articles/json-render-mcp-apps-declarative-generative-ui)

### Inferences
- Best demo moment: the user types "Show me exposure to the storm off the coast and which open claims are at risk". The agent streams back, in order, a map card (the deck.gl cone), a `RiskGauge`, a ranked claim list and a recommended-action card. Each is a pre-built, polished component selected by a tool call. This is AI SDK UI tool rendering: reliable, because the model picks components and fills props but never writes JSX.
- json-render gives a bigger "the AI built the whole screen" moment, but it is riskier:
  - Model latency or bad JSON can stall the live demo.
  - Layouts vary between runs, so the pitch is not repeatable.
  - The catalogue schema takes time to write.
  Mitigations: a small catalogue (6–8 components), low temperature, a cached or "replay" response for the stage run, and a fallback recorded video.
- With FastAPI: keep the LLM call in Python, return a constrained JSON spec or tool-call results, and render on the React side with json-render, or with your own `switch(component.type)` renderer if time is short. Writing your own renderer in about 40 lines is simpler to explain to judges than adopting a framework.
- Security risk: never let the model emit raw HTML/JSX or arbitrary URLs. Validate props with Zod before rendering. Synthetic data only; no real policyholder data in the demo.
- CopilotKit or assistant-ui save time on the chat sidebar (streaming, message list, tool UI slots). Choose one, not both.

### Gaps
- The Vercel generative-UI docs and the json-render README could not be fetched, so the exact current API names (for example how typed tool parts are named in AI SDK v7) were not verified.
- The A2UI React renderer's maturity at 0.17.x was not assessed.

## 9. Designer tips for a premium-looking dashboard fast

### Takeaway
Start dark by default, use one accent colour reserved for interactive and key elements, keep semantic colours (red/amber/green) separate from the brand accent, separate cards with background steps rather than shadows, use skeletons shaped like the real content, and design empty states with icon, title, description and call to action. Big numbers with tabular figures and a small delta badge are the classic "expensive" KPI pattern, but no source was found that states this explicitly.

### Cited Findings
- Choose dark or light before touching colour tokens; default to dark, with near-black backgrounds rather than navy. — [taste-skill SKILL.md](https://raw.githubusercontent.com/bnd-1/taste-skill/main/SKILL.md); [Cloudflare frontend-design-saas skill](https://mcpservers.org/agent-skills/cloudflare/frontend-design-saas)
- In dark mode, lighter surfaces read as "closer", so use background steps to separate cards, because shadows barely register. — [adminlte: dark dashboard templates](https://adminlte.io/blog/dark-dashboard-templates/)
- Common mistakes are oversaturated colours and low text/background contrast. — [adminlte: best admin dashboard color schemes](https://adminlte.io/blog/best-admin-dashboard-color-schemes/)
- Use the accent "for interactive affordance only, never decoration". Semantic colours should never double as brand colours. The brand colour shifts lighter in dark mode to keep contrast. — [DEV: SaaS dashboard design trends 2026](https://dev.to/thekitbase/saas-dashboard-design-trends-in-2026-with-examples-121m); [DEV: modern colour palettes for SaaS dashboards 2026](https://dev.to/danish_khan_2d39d5ccce89b/article-title-10-modern-color-palettes-for-saas-dashboards-2026-edition-4pfm)
- Use skeleton loaders matching layout sizes rather than spinners, and show a skeleton when a load exceeds about 300 ms. A good empty state has an icon, title, description and CTA, not just text. — [claudskills admin-panel skill](https://claudskills.com/skills/admin-panel/SKILL.md); [claudskills add-ux-design skill](https://claudskills.com/skills/add-ux-design/SKILL.md)
- Caveat: these are practitioner blogs and agent-skill files, not peer-reviewed design research. — (assessment of the sources above)

### Inferences
- Concrete recipe for an insurance demo:
  - Background `zinc-950`, cards `zinc-900` with a 1 px `zinc-800` border, one accent (for example cyan or violet) for links, the active nav item and the primary chart series.
  - Red, amber and green only for SLA breach, at-risk and on-time states.
  - KPI tiles in a row: label (small, muted), big number (36–48 px, Geist Mono, tabular), delta badge, sparkline.
  - Exactly one hero visual per screen (the 3D storm map), with everything else quiet.
  - A command palette (`cmdk`) and toasts (`sonner`) for incident events add "product" feel for almost no time.
  - Seed realistic synthetic data: plausible claim IDs, currency formatting, dates relative to an injected "now".
  - Consistent 8 px spacing, `rounded-xl`, no more than two font weights.
- Demo-day polish: a "live" pulse dot on the incident feed, a scripted event emitter (FastAPI SSE or a client-side timer) that pushes a new FNOL every 8–10 s, and a deterministic seed so the demo is identical every run.

### Gaps
- No primary design-authority source (for example a well-known design system guideline) was fetched for "big numbers" KPI typography; that guidance is inference.

## 10. Ranked shortlist for a 3-hour insurance demo (synthesis)

### Takeaway
Ranked by wow per minute of build time for the listed insurance screens. All are free for a public repo, except where flagged.

### Cited Findings
Licence and version data comes from the npm registry queries cited in sections 1–8. Install commands are standard npm/CLI usage; the exact flags are prior knowledge.

| Rank | Resource | Licence (source) | Install | Wow moment for insurance demo |
|---|---|---|---|---|
| 1 | shadcn/ui + Tailwind | MIT ([npm](https://registry.npmjs.org/shadcn/latest)) | `npx shadcn@latest init` then `npx shadcn@latest add card badge tabs table chart skeleton sonner` | Instantly premium dark dashboard shell; skeletons and toasts |
| 2 | deck.gl + MapLibre + OpenFreeMap (+ Turf) | MIT / BSD-3 / free no-key tiles / MIT ([npm deck.gl](https://registry.npmjs.org/deck.gl/latest), [npm maplibre-gl](https://registry.npmjs.org/maplibre-gl/latest), [OpenFreeMap](https://simonwillison.net/2024/Sep/28/openfreemap)) | `npm i deck.gl @deck.gl/maplibre maplibre-gl react-map-gl @turf/turf` | 3D tilted exposure map, extruded hexes of sum insured, storm wind-radius circles and cone, animated TripsLayer storm track |
| 3 | Tremor (or shadcn Charts) on Recharts | Apache-2.0 per npm / MIT per Vercel ([npm](https://registry.npmjs.org/@tremor/react/latest), [Vercel](https://vercel.com/blog/vercel-acquires-tremor)) | `npm i @tremor/react` or copy Tremor Raw components | Loss-ratio area charts, claims-by-status donut, KPI cards that look finished by default |
| 4 | Motion + NumberFlow + AutoAnimate | MIT / MIT / MIT ([npm motion](https://registry.npmjs.org/motion/latest), [npm number-flow](https://registry.npmjs.org/@number-flow/react/latest), [npm auto-animate](https://registry.npmjs.org/@formkit/auto-animate/latest)) | `npm i motion @number-flow/react @formkit/auto-animate` | Claims timeline that animates step to step; rolling KPI digits; incident feed items dropping in |
| 5 | AI SDK UI tool-to-component (optionally json-render) | Apache-2.0 ([npm ai](https://registry.npmjs.org/ai/latest), [npm json-render](https://registry.npmjs.org/@json-render/react/latest)) | `npm i ai @ai-sdk/react zod` (+ `@json-render/core @json-render/react`) | The agent answers by rendering a risk gauge, map and claim list live |
| 6 | Apache ECharts via echarts-for-react | Apache-2.0 / MIT ([npm](https://registry.npmjs.org/echarts/latest)) | `npm i echarts echarts-for-react` | Animated risk-score gauge with colour bands; live-updating series |
| 7 | Magic UI (free) | MIT ([designrevision](https://designrevision.com/alternatives/magic-ui)) | via shadcn registry (`npx shadcn@latest add <magicui registry url>`) | Animated hero, border beams, marquee of incidents, number ticker. Pro templates are paid |
| 8 | react-globe.gl | MIT ([npm](https://registry.npmjs.org/react-globe.gl/latest)) | `npm i react-globe.gl` | Opening shot: rotating globe, arcs to claim sites, ripple rings at landfall |
| 9 | canvas-confetti + LottieFiles free animations | ISC ([npm](https://registry.npmjs.org/canvas-confetti/latest)) / Lottie Simple License ([LottieFiles](https://help.lottiefiles.com/animation-licensing-basics-)) | `npm i canvas-confetti @lottiefiles/dotlottie-react` | "Claim paid" confetti; animated empty states |
| 10 | Lucide or Phosphor + Geist / Inter | ISC/MIT + OFL-1.1 ([npm lucide](https://registry.npmjs.org/lucide-react/latest), [npm geist](https://registry.npmjs.org/geist/latest)) | `npm i lucide-react geist` | Crisp, consistent iconography and tabular numerals |
| 11 | Slidev (or Marp) + Excalidraw/Mermaid | MIT ([npm slidev](https://registry.npmjs.org/@slidev/cli/latest), [npm marp](https://registry.npmjs.org/@marp-team/marp-cli/latest)) | `npm init slidev@latest` | Code-native pitch with embedded live demo and architecture diagram |
| 12 | OBS / OpenScreen for backup video | GPL (OBS) / MIT (OpenScreen) ([Hongkiat](https://www.hongkiat.com/blog/openscreen-screen-studio-alternative/)) | desktop install | Fail-safe recorded demo with zoom polish |

Use with caution, or flag:
- GSAP: free but a custom non-OSI licence. — [npm](https://registry.npmjs.org/gsap/latest)
- Aceternity Pro and Magic UI Pro: paid. — [Aceternity brand facts](https://ui.aceternity.com/brand-facts)
- coss ui (ex-Origin UI): AGPLv3 except the legacy MIT directory. — [coss README](https://cdn.jsdelivr.net/gh/cosscom/coss@main/README.md)
- react-leaflet: Hippocratic-2.1. — [npm](https://registry.npmjs.org/react-leaflet/latest)
- tldraw: production licence key and watermark. — [tldraw](https://tldraw.dev/sdk-features/license-key)
- Spline: free exports are watermarked. — [Spline pricing](https://www.spline.design/pricing)
- kepler.gl: alpha on npm. — [npm](https://registry.npmjs.org/kepler.gl/latest)
- AI SDK RSC `streamUI`: paused and experimental. — [AI SDK](https://ai-sdk.dev/v5/docs/ai-sdk-rsc/migrating-to-ui)
- Cap: AGPLv3. — [Cap](https://github.com/CapSoftware/Cap)

### Inferences
- Suggested 3-hour split for a team of 3–4:
  - Person A: shadcn shell, KPI row and Tremor charts (about 60 min).
  - Person B: deck.gl storm map (about 75 min).
  - Person C: FastAPI mock data, SSE incident feed and an agent endpoint returning tool results (about 75 min).
  - Person D, or whoever finishes first: Motion polish, confetti, a Slidev deck and a recorded backup.
- Wire everything to one deterministic synthetic dataset first, so every screen tells the same story (one storm, one region, about 200 policies, about 30 claims).
- Things not to attempt in 3 hours: kepler.gl embedding, custom R3F scenes, json-render with a large catalogue, or live external weather APIs.

### Gaps
- No GitHub star counts were collected for the ranking (blocked API). The ranking is a judgement based on the cited capabilities and licences, not on popularity data.
- None of the stacks were test-built this session, so the install-to-first-render times are estimates.
