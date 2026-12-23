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
        <radialGradient id="ebAuroraA" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#4f7dff" stop-opacity=".26" />
          <stop offset="60%" stop-color="#3157d6" stop-opacity=".08" />
          <stop offset="100%" stop-color="#3157d6" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="ebAuroraB" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#19c6b3" stop-opacity=".16" />
          <stop offset="65%" stop-color="#1496a0" stop-opacity=".04" />
          <stop offset="100%" stop-color="#1496a0" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebRibbon" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="35%" stop-color="#7fb8ff" stop-opacity=".22" />
          <stop offset="70%" stop-color="#b9a7ff" stop-opacity=".16" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <linearGradient id="ebWave" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="20%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="50%" stop-color="#c4b5ff" stop-opacity=".9" />
          <stop offset="80%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <radialGradient id="ebAuroraA" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#4f7dff" stop-opacity=".26" />
          <stop offset="60%" stop-color="#3157d6" stop-opacity=".08" />
          <stop offset="100%" stop-color="#3157d6" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="ebAuroraB" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#19c6b3" stop-opacity=".16" />
          <stop offset="65%" stop-color="#1496a0" stop-opacity=".04" />
          <stop offset="100%" stop-color="#1496a0" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebRibbon" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="35%" stop-color="#7fb8ff" stop-opacity=".22" />
          <stop offset="70%" stop-color="#b9a7ff" stop-opacity=".16" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <linearGradient id="ebWave" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="20%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="50%" stop-color="#c4b5ff" stop-opacity=".9" />
          <stop offset="80%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <linearGradient id="ebPulse" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#e2f9ff" stop-opacity="0" />
          <stop offset="32%" stop-color="#c8f4ff" stop-opacity=".4" />
          <stop offset="50%" stop-color="#ffffff" stop-opacity="1" />
          <stop offset="68%" stop-color="#c8f4ff" stop-opacity=".4" />
          <stop offset="100%" stop-color="#e2f9ff" stop-opacity="0" />
        </linearGradient>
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
        <radialGradient id="ebAuroraA" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#4f7dff" stop-opacity=".26" />
          <stop offset="60%" stop-color="#3157d6" stop-opacity=".08" />
          <stop offset="100%" stop-color="#3157d6" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="ebAuroraB" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#19c6b3" stop-opacity=".16" />
          <stop offset="65%" stop-color="#1496a0" stop-opacity=".04" />
          <stop offset="100%" stop-color="#1496a0" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebRibbon" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="35%" stop-color="#7fb8ff" stop-opacity=".22" />
          <stop offset="70%" stop-color="#b9a7ff" stop-opacity=".16" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <linearGradient id="ebWave" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="20%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="50%" stop-color="#c4b5ff" stop-opacity=".9" />
          <stop offset="80%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <radialGradient id="ebAuroraA" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#4f7dff" stop-opacity=".26" />
          <stop offset="60%" stop-color="#3157d6" stop-opacity=".08" />
          <stop offset="100%" stop-color="#3157d6" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="ebAuroraB" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#19c6b3" stop-opacity=".16" />
          <stop offset="65%" stop-color="#1496a0" stop-opacity=".04" />
          <stop offset="100%" stop-color="#1496a0" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebRibbon" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="35%" stop-color="#7fb8ff" stop-opacity=".22" />
          <stop offset="70%" stop-color="#b9a7ff" stop-opacity=".16" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
        <linearGradient id="ebWave" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity="0" />
          <stop offset="20%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="50%" stop-color="#c4b5ff" stop-opacity=".9" />
          <stop offset="80%" stop-color="#6fd0ff" stop-opacity=".7" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </linearGradient>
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
      <ellipse cx="1560" cy="150" rx="640" ry="430" fill="url(#ebAuroraA)" />
      <ellipse cx="260" cy="960" rx="600" ry="360" fill="url(#ebAuroraB)" />
      <rect width="1920" height="1080" fill="url(#ebDots)" opacity=".34" />
      <path d="M-120 1040 L720 60 L900 60 L60 1080 Z" fill="url(#ebBeam)" opacity=".55" />
      <path d="M420 1080 L1240 40 L1280 40 L500 1080 Z" fill="url(#ebBeam)" opacity=".32" />
      <path d="M980 1080 L1760 120 L1810 120 L1060 1080 Z" fill="url(#ebBeam)" opacity=".24" />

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
      <ellipse cx="1560" cy="150" rx="640" ry="430" fill="url(#ebAuroraA)" />
      <ellipse cx="260" cy="960" rx="600" ry="360" fill="url(#ebAuroraB)" />
      <rect width="1920" height="1080" fill="url(#ebDots)" opacity=".34" />
      <path d="M-120 1040 L720 60 L900 60 L60 1080 Z" fill="url(#ebBeam)" opacity=".55" />
      <path d="M420 1080 L1240 40 L1280 40 L500 1080 Z" fill="url(#ebBeam)" opacity=".32" />
      <path d="M980 1080 L1760 120 L1810 120 L1060 1080 Z" fill="url(#ebBeam)" opacity=".24" />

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

      <g class="ribbons" fill="none" stroke="url(#ebRibbon)" stroke-linecap="round">
        <path d="M-180 700 C 240 560, 520 700, 860 560 S 1420 380, 2100 470" stroke-width="12" opacity=".34" />
        <path d="M-180 820 C 260 700, 560 840, 920 690 S 1460 520, 2100 590" stroke-width="7" opacity=".26" />
        <path d="M-160 420 C 280 330, 600 470, 930 330 S 1420 180, 2100 260" stroke-width="5" opacity=".22" />
      </g>

      <g class="network" fill="none" stroke="#8fdcff" stroke-width="1" opacity=".28">
        <path d="M1010 120 L1140 190 L1290 150 L1440 230 L1600 170" />
        <path d="M1140 190 L1180 320 L1290 150" />
        <path d="M1290 150 L1350 300 L1440 230" />
        <path d="M1440 230 L1540 340 L1600 170" />
      </g>
      <g class="network-nodes" fill="#bff0ff" filter="url(#ebGlow)" opacity=".8">
        <circle cx="1010" cy="120" r="3" /><circle cx="1140" cy="190" r="3.4" />
        <circle cx="1290" cy="150" r="3" /><circle cx="1440" cy="230" r="3.6" />
        <circle cx="1600" cy="170" r="3" /><circle cx="1180" cy="320" r="2.6" />
        <circle cx="1350" cy="300" r="2.6" /><circle cx="1540" cy="340" r="2.8" />
      </g>

      <g class="floor" fill="none" stroke="#6fd0ff" opacity=".10">
        <path d="M0 760 H1920 M0 820 H1920 M0 900 H1920 M0 1000 H1920" />
        <path d="M960 620 L-260 1080 M960 620 L120 1080 M960 620 L520 1080 M960 620 L960 1080 M960 620 L1400 1080 M960 620 L1800 1080 M960 620 L2180 1080" />
      </g>

      <g class="wave" fill="none" stroke-linecap="round" stroke-linejoin="round">
        <path d="M-40 948 L180 948 L250 940 L330 948 L430 946 L500 948 L560 936 L610 948 L700 948 L760 942 L830 948 L900 946 L960 948 L1010 920 L1050 948 L1120 948 L1190 940 L1260 948 L1360 948 L1430 944 L1500 948 L1600 946 L1700 948 L1960 948" stroke="url(#ebWave)" stroke-width="2.4" filter="url(#ebGlow)" opacity=".85" />
      </g>

      <g class="ribbons" fill="none" stroke="url(#ebRibbon)" stroke-linecap="round">
        <path d="M-180 700 C 240 560, 520 700, 860 560 S 1420 380, 2100 470" stroke-width="12" opacity=".34" />
        <path d="M-180 820 C 260 700, 560 840, 920 690 S 1460 520, 2100 590" stroke-width="7" opacity=".26" />
        <path d="M-160 420 C 280 330, 600 470, 930 330 S 1420 180, 2100 260" stroke-width="5" opacity=".22" />
      </g>

      <g class="network" fill="none" stroke="#8fdcff" stroke-width="1" opacity=".28">
        <path d="M1010 120 L1140 190 L1290 150 L1440 230 L1600 170" />
        <path d="M1140 190 L1180 320 L1290 150" />
        <path d="M1290 150 L1350 300 L1440 230" />
        <path d="M1440 230 L1540 340 L1600 170" />
      </g>
      <g class="network-nodes" fill="#bff0ff" filter="url(#ebGlow)" opacity=".8">
        <circle cx="1010" cy="120" r="3" /><circle cx="1140" cy="190" r="3.4" />
        <circle cx="1290" cy="150" r="3" /><circle cx="1440" cy="230" r="3.6" />
        <circle cx="1600" cy="170" r="3" /><circle cx="1180" cy="320" r="2.6" />
        <circle cx="1350" cy="300" r="2.6" /><circle cx="1540" cy="340" r="2.8" />
      </g>

      <g class="floor" fill="none" stroke="#6fd0ff" opacity=".10">
        <path d="M0 760 H1920 M0 820 H1920 M0 900 H1920 M0 1000 H1920" />
        <path d="M960 620 L-260 1080 M960 620 L120 1080 M960 620 L520 1080 M960 620 L960 1080 M960 620 L1400 1080 M960 620 L1800 1080 M960 620 L2180 1080" />
      </g>

      <g class="wave" fill="none" stroke-linecap="round" stroke-linejoin="round">
        <path d="M-40 948 L180 948 L250 940 L330 948 L430 946 L500 948 L560 936 L610 948 L700 948 L760 942 L830 948 L900 946 L960 948 L1010 920 L1050 948 L1120 948 L1190 940 L1260 948 L1360 948 L1430 944 L1500 948 L1600 946 L1700 948 L1960 948" stroke="url(#ebWave)" stroke-width="2.4" filter="url(#ebGlow)" opacity=".85" />
      </g>

      <g class="flows" fill="none" stroke="url(#ebFlow)" stroke-linecap="round" opacity=".9">
        <path class="flow f1" d="M-120 760 C 330 700, 610 520, 980 560 S 1520 420, 2040 300" />
        <path class="flow f2" d="M-120 620 C 300 560, 700 700, 1100 520 S 1700 360, 2040 420" />
        <path class="flow f3" d="M-120 900 C 400 840, 800 760, 1200 820 S 1700 700, 2040 760" />
        <path class="flow f4" d="M-120 320 C 380 390, 720 240, 1100 340 S 1640 220, 2040 280" />
        <path class="flow f5" d="M1080 1080 C 1220 920, 1380 820, 1620 700 S 1880 420, 2040 360" />
        <path class="flow f6" d="M1080 -60 C 1240 120, 1440 220, 1660 360 S 1920 620, 2040 700" />
      </g>

      <g class="trails" fill="none" stroke="#8fdcff" stroke-linecap="round" opacity=".34">
        <path d="M230 724 L260 720" /><path d="M400 614 L430 610" /><path d="M620 564 L650 560" />
        <path d="M790 474 L820 470" /><path d="M980 544 L1010 540" /><path d="M1180 434 L1210 430" />
        <path d="M1400 504 L1430 500" /><path d="M1610 384 L1640 380" /><path d="M1150 804 L1180 800" />
      </g>

      <g class="trails" fill="none" stroke="#8fdcff" stroke-linecap="round" opacity=".34">
        <path d="M230 724 L260 720" /><path d="M400 614 L430 610" /><path d="M620 564 L650 560" />
        <path d="M790 474 L820 470" /><path d="M980 544 L1010 540" /><path d="M1180 434 L1210 430" />
        <path d="M1400 504 L1430 500" /><path d="M1610 384 L1640 380" /><path d="M1150 804 L1180 800" />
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

      <g class="network-flow" fill="none" stroke="url(#ebPulse)" stroke-width="4" stroke-linecap="round" stroke-dasharray="110 380">
        <path d="M1010 120 L1140 190 L1290 150 L1440 230 L1600 170" />
        <path d="M1140 190 L1180 320 L1290 150" />
        <path d="M1290 150 L1350 300 L1440 230" />
        <path d="M1440 230 L1540 340 L1600 170" />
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
    linear-gradient(90deg, rgba(3, 16, 34, 0.56) 0%, rgba(4, 18, 38, 0.26) 48%, rgba(4, 18, 38, 0.08) 72%, rgba(4, 18, 38, 0.24) 100%),
    radial-gradient(1000px 760px at 10% 0%, transparent 42%, rgba(3, 14, 30, 0.18) 100%);
  pointer-events: none;
}

/* 网络几何体：节点呼吸、连线游走、整体轻微漂移 */
.network,
.network-nodes {
  animation: net-drift 7s ease-in-out infinite alternate;
  transform-box: view-box;
}
.network path {
  animation: net-breathe 3.2s ease-in-out infinite;
}
.network-nodes circle {
  transform-box: fill-box;
  transform-origin: center;
  animation: node-breathe 2.2s ease-in-out infinite;
}
.network-nodes circle:nth-child(2n) { animation-delay: -0.55s; }
.network-nodes circle:nth-child(3n) { animation-delay: -1.1s; }
.network-flow path {
  animation: net-travel 3.2s linear infinite;
}
.network-flow path:nth-child(2) { animation-delay: -0.8s; }
.network-flow path:nth-child(3) { animation-delay: -1.6s; }
.network-flow path:nth-child(4) { animation-delay: -2.4s; }
.particles circle {
  transform-box: fill-box;
  transform-origin: center;
  animation: particle-float 4s ease-in-out infinite alternate;
}
.particles circle:nth-child(2n) { animation-delay: -1.3s; }
.particles circle:nth-child(3n) { animation-delay: -2.6s; }
@keyframes net-drift {
  from { transform: translate(0, 0); }
  to { transform: translate(18px, -12px); }
}
@keyframes net-breathe {
  0%, 100% { opacity: 0.18; }
  50% { opacity: 0.55; }
}
@keyframes node-breathe {
  0%, 100% { transform: scale(0.6); opacity: 0.25; }
  50% { transform: scale(1.65); opacity: 1; }
}
@keyframes net-travel {
  from { stroke-dashoffset: 0; }
  to { stroke-dashoffset: -490; }
}
@keyframes particle-float {
  from { transform: translate(0, 0); opacity: 0.55; }
  to { transform: translate(11px, -13px); opacity: 1; }
}
@media (prefers-reduced-motion: reduce) {
  /* 系统开启「减少动态效果」时：不做快速闪烁，但保留慢速、轻微的登录背景动效。
     使用 .electron-bg 前缀 + !important 覆盖 tokens.css 的全局重置
     （`* { animation-duration: 0.01ms !important; animation-iteration-count: 1 !important }`），
     否则背景会完全静止（原意是保留极慢的整体漂移）。 */
  .electron-bg .network,
  .electron-bg .network-nodes { animation: net-drift 24s ease-in-out infinite alternate !important; }
  .electron-bg .network path { animation: net-breathe 10s ease-in-out infinite !important; }
  .electron-bg .network-nodes circle { animation: node-breathe 8s ease-in-out infinite !important; }
  .electron-bg .network-flow path { animation: net-travel 12s linear infinite !important; }
  .electron-bg .particles circle { animation: particle-float 14s ease-in-out infinite alternate !important; }
}
</style>
