<template>
  <div class="electron-bg" aria-hidden="true">
    <svg viewBox="0 0 1920 1080" preserveAspectRatio="xMidYMid slice">
      <defs>
        <radialGradient id="ebDeep" cx="18%" cy="8%" r="90%">
          <stop offset="0%" stop-color="#1d5fbd" />
          <stop offset="52%" stop-color="#0a2c60" />
          <stop offset="100%" stop-color="#04152e" />
        </radialGradient>
        <radialGradient id="ebCyan" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity=".32" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebFlow" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity=".05" />
          <stop offset="45%" stop-color="#8fdcff" stop-opacity=".38" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity=".04" />
        </linearGradient>
        <linearGradient id="ebBeam" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="45%" stop-color="#6fd0ff" stop-opacity=".10" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <radialGradient id="ebHalo" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#9fe6ff" stop-opacity=".20" />
          <stop offset="55%" stop-color="#6fd0ff" stop-opacity=".06" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </radialGradient>
        <pattern id="ebDots" width="28" height="28" patternUnits="userSpaceOnUse">
          <circle cx="1.6" cy="1.6" r="1.1" fill="#8fdcff" opacity=".38" />
        </pattern>
        <linearGradient id="ebBeam" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="45%" stop-color="#6fd0ff" stop-opacity=".10" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <radialGradient id="ebHalo" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#9fe6ff" stop-opacity=".20" />
          <stop offset="55%" stop-color="#6fd0ff" stop-opacity=".06" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </radialGradient>
        <pattern id="ebDots" width="28" height="28" patternUnits="userSpaceOnUse">
          <circle cx="1.6" cy="1.6" r="1.1" fill="#8fdcff" opacity=".38" />
        </pattern>
        <filter id="ebGlow" x="-200%" y="-200%" width="500%" height="500%">
          <feGaussianBlur stdDeviation="4" result="b" />
          <feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge>
        </filter>
      </defs>

      <rect width="1920" height="1080" fill="url(#ebDeep)" />
      <circle cx="250" cy="180" r="520" fill="url(#ebCyan)" opacity=".55" />
      <circle cx="1540" cy="900" r="460" fill="url(#ebCyan)" opacity=".35" />
      <circle cx="440" cy="620" r="430" fill="url(#ebHalo)" />
      <rect width="1920" height="1080" fill="url(#ebDots)" opacity=".34" />
      <path d="M-80 980 L760 120 L1030 120 L140 1080 Z" fill="url(#ebBeam)" opacity=".55" />

      <g class="orbits" fill="none" stroke="#6fd0ff" opacity=".22">
        <ellipse cx="430" cy="610" rx="390" ry="250" transform="rotate(-18 430 610)" stroke-dasharray="1 11" />
        <ellipse cx="430" cy="610" rx="290" ry="185" transform="rotate(-18 430 610)" stroke-dasharray="1 8" opacity=".7" />
        <ellipse cx="430" cy="610" rx="520" ry="330" transform="rotate(-18 430 610)" stroke-dasharray="1 16" opacity=".45" />
      </g>

      <g class="contours" fill="none" stroke="#8fdcff" opacity=".16" stroke-width="1">
        <path d="M-80 890 C 230 840, 330 760, 520 760 S 830 840, 1080 790 S 1450 700, 1980 760" />
        <path d="M-80 930 C 260 880, 370 800, 560 805 S 860 880, 1100 825 S 1480 745, 1980 800" />
        <path d="M-80 970 C 300 920, 410 850, 600 850 S 900 915, 1140 865 S 1520 790, 1980 845" />
        <path d="M-80 1010 C 340 970, 460 900, 650 905 S 940 955, 1180 910 S 1570 835, 1980 890" />
      </g>
      <circle cx="440" cy="620" r="430" fill="url(#ebHalo)" />
      <rect width="1920" height="1080" fill="url(#ebDots)" opacity=".34" />
      <path d="M-80 980 L760 120 L1030 120 L140 1080 Z" fill="url(#ebBeam)" opacity=".55" />

      <g class="orbits" fill="none" stroke="#6fd0ff" opacity=".22">
        <ellipse cx="430" cy="610" rx="390" ry="250" transform="rotate(-18 430 610)" stroke-dasharray="1 11" />
        <ellipse cx="430" cy="610" rx="290" ry="185" transform="rotate(-18 430 610)" stroke-dasharray="1 8" opacity=".7" />
        <ellipse cx="430" cy="610" rx="520" ry="330" transform="rotate(-18 430 610)" stroke-dasharray="1 16" opacity=".45" />
      </g>

      <g class="contours" fill="none" stroke="#8fdcff" opacity=".16" stroke-width="1">
        <path d="M-80 890 C 230 840, 330 760, 520 760 S 830 840, 1080 790 S 1450 700, 1980 760" />
        <path d="M-80 930 C 260 880, 370 800, 560 805 S 860 880, 1100 825 S 1480 745, 1980 800" />
        <path d="M-80 970 C 300 920, 410 850, 600 850 S 900 915, 1140 865 S 1520 790, 1980 845" />
        <path d="M-80 1010 C 340 970, 460 900, 650 905 S 940 955, 1180 910 S 1570 835, 1980 890" />
      </g>

      <g class="flows" fill="none" stroke="url(#ebFlow)" stroke-linecap="round" opacity=".9">
        <path class="flow f1" d="M-120 760 C 330 700, 610 520, 980 560 S 1520 420, 2040 300" />
        <path class="flow f2" d="M-120 620 C 300 560, 700 700, 1100 520 S 1700 360, 2040 420" />
        <path class="flow f3" d="M-120 900 C 400 840, 800 760, 1200 820 S 1700 700, 2040 760" />
        <path class="flow f4" d="M-120 320 C 380 390, 720 240, 1100 340 S 1640 220, 2040 280" />
        <path class="flow f5" d="M1080 1080 C 1220 920, 1380 820, 1620 700 S 1880 420, 2040 360" />
        <path class="flow f6" d="M1080 -60 C 1240 120, 1440 220, 1660 360 S 1920 620, 2040 700" />
      </g>

      <g class="particles" fill="#bff0ff" filter="url(#ebGlow)">
        <circle cx="260" cy="720" r="3.4" opacity=".9" />
        <circle cx="430" cy="610" r="2.4" opacity=".75" />
        <circle cx="650" cy="560" r="3" opacity=".85" />
        <circle cx="820" cy="470" r="2.2" opacity=".7" />
        <circle cx="1010" cy="540" r="3.6" opacity=".9" />
        <circle cx="1210" cy="430" r="2.5" opacity=".7" />
        <circle cx="1430" cy="500" r="2.8" opacity=".8" />
        <circle cx="1640" cy="380" r="3.8" opacity=".9" />
        <circle cx="1180" cy="800" r="2.6" opacity=".75" />
        <circle cx="1420" cy="690" r="3.2" opacity=".85" />
        <circle cx="1700" cy="650" r="2.2" opacity=".65" />
        <circle cx="300" cy="260" r="2" opacity=".55" />
      </g>

      <g class="diamonds" fill="#8fdcff" opacity=".5">
        <path d="M520 760 l5 5 -5 5 -5 -5Z" />
        <path d="M980 560 l4 4 -4 4 -4 -4Z" />
        <path d="M1500 408 l5 5 -5 5 -5 -5Z" />
        <path d="M1200 820 l4 4 -4 4 -4 -4Z" />
        <path d="M760 640 l3 3 -3 3 -3 -3Z" opacity=".7" />
      </g>

      <g class="diamonds" fill="#8fdcff" opacity=".5">
        <path d="M520 760 l5 5 -5 5 -5 -5Z" />
        <path d="M980 560 l4 4 -4 4 -4 -4Z" />
        <path d="M1500 408 l5 5 -5 5 -5 -5Z" />
        <path d="M1200 820 l4 4 -4 4 -4 -4Z" />
        <path d="M760 640 l3 3 -3 3 -3 -3Z" opacity=".7" />
      </g>

      <g class="nodes" fill="#8fdcff">
        <circle cx="300" cy="716" r="2" opacity=".45" />
        <circle cx="980" cy="560" r="2.4" opacity=".55" />
        <circle cx="1510" cy="405" r="1.8" opacity=".4" />
        <circle cx="1100" cy="520" r="2" opacity=".5" />
        <circle cx="1200" cy="820" r="2" opacity=".4" />
      </g>
    </svg>
    <div class="vignette" />
  </div>
</template>


<style scoped>
.electron-bg {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background: #04152e;
  z-index: 0;
  pointer-events: none;
}
.electron-bg svg {
  position: relative;
  z-index: 0;
  width: 100%;
  height: 100%;
  display: block;
}
.flow {
  stroke-width: 1.8;
  stroke-dasharray: 4 15;
}
.f2 {
  stroke-width: 2;
  opacity: 0.75;
}
.f3 {
  opacity: 0.55;
}
.f4 {
  stroke-width: 1.4;
  opacity: 0.45;
}
.f5 {
  stroke-width: 2;
  opacity: 0.7;
}
.f6 {
  stroke-width: 1.6;
  opacity: 0.6;
}
.vignette {
  position: absolute;
  inset: 0;
  z-index: 2;
  background:
    linear-gradient(90deg, rgba(3, 16, 34, 0.72) 0%, rgba(4, 18, 38, 0.35) 48%, rgba(4, 18, 38, 0.1) 72%, rgba(4, 18, 38, 0.3) 100%),
    radial-gradient(900px 700px at 12% 0%, transparent 40%, rgba(3, 14, 30, 0.25) 100%);
  pointer-events: none;
}
</style>
