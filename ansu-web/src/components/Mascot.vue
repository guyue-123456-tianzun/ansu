<template>
  <svg
    class="mascot-svg"
    :viewBox="head ? '92 8 328 336' : '96 24 320 480'"
    role="presentation"
    aria-hidden="true"
  >

  <defs>
    <linearGradient id="mShell" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0%" stop-color="#fdfaf4"/><stop offset="62%" stop-color="#f4efe6"/><stop offset="100%" stop-color="#e3dac9"/>
    </linearGradient>
    <linearGradient id="mShellShade" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0%" stop-color="#b8ab95" stop-opacity="0"/><stop offset="100%" stop-color="#b8ab95" stop-opacity=".35"/>
    </linearGradient>
    <linearGradient id="mVisor" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0%" stop-color="#17324f"/><stop offset="55%" stop-color="#0c1f33"/><stop offset="100%" stop-color="#07131f"/>
    </linearGradient>
    <linearGradient id="mBody" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0%" stop-color="#1d4064"/><stop offset="100%" stop-color="#0d2035"/>
    </linearGradient>
    <linearGradient id="mOrange" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="#f8bd85"/><stop offset="100%" stop-color="#e08a3e"/>
    </linearGradient>
    <radialGradient id="mEyeGlow" cx="50%" cy="50%" r="50%">
      <stop offset="0%" stop-color="#9fe8ff" stop-opacity=".55"/><stop offset="100%" stop-color="#9fe8ff" stop-opacity="0"/>
    </radialGradient>
    <filter id="mSoft" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="8"/></filter>
    <filter id="mLift" x="-25%" y="-25%" width="150%" height="160%"><feDropShadow dx="0" dy="10" stdDeviation="16" flood-color="#0b2545" flood-opacity=".18"/></filter>
    <clipPath id="mHeadClip"><rect x="126" y="92" width="260" height="228" rx="76"/></clipPath>
  </defs>

  <ellipse v-if="!head" class="m-shadow" cx="256" cy="486" rx="86" ry="14" fill="#0b2545" opacity=".10" filter="url(#mSoft)"/>

  <g class="m-float" filter="url(#mLift)">
    <g class="m-antenna">
      <rect x="250" y="66" width="12" height="34" rx="6" fill="#cfc6b6"/>
      <ellipse cx="256" cy="99" rx="17" ry="6" fill="#e08a3e" opacity=".85"/>
      <circle cx="256" cy="54" r="27" fill="url(#mEyeGlow)"/>
      <circle cx="256" cy="54" r="15" fill="url(#mOrange)"/>
      <circle cx="251" cy="49" r="5" fill="#ffffff" opacity=".75"/>
    </g>

    <rect x="108" y="192" width="28" height="54" rx="14" fill="#17324f"/>
    <circle cx="122" cy="219" r="10" fill="#6fd3ff"/><circle cx="122" cy="219" r="16" fill="url(#mEyeGlow)"/>
    <rect x="376" y="192" width="28" height="54" rx="14" fill="#17324f"/>
    <circle cx="390" cy="219" r="10" fill="#6fd3ff"/><circle cx="390" cy="219" r="16" fill="url(#mEyeGlow)"/>

    <g v-if="!head">
      <rect x="238" y="306" width="36" height="30" rx="10" fill="#0e2138"/>
      <path d="M172 350 L138 404" stroke="#17324f" stroke-width="38" stroke-linecap="round"/>
      <path d="M340 350 L374 404" stroke="#17324f" stroke-width="38" stroke-linecap="round"/>
      <circle cx="134" cy="408" r="21" fill="url(#mShell)"/><circle cx="378" cy="408" r="21" fill="url(#mShell)"/>
      <circle cx="128" cy="402" r="7" fill="#e3dac9"/><circle cx="384" cy="402" r="7" fill="#e3dac9"/>
      <ellipse cx="212" cy="474" rx="32" ry="15" fill="#e3dac9"/><ellipse cx="300" cy="474" rx="32" ry="15" fill="#e3dac9"/>

      <rect x="158" y="316" width="196" height="160" rx="78" fill="url(#mBody)"/>
      <ellipse cx="256" cy="330" rx="66" ry="12" fill="#0b1a2b" opacity=".45"/>
      <circle cx="322" cy="346" r="13" fill="url(#mEyeGlow)"/><circle cx="322" cy="346" r="5.5" fill="#6fd3ff"/>

      <circle cx="256" cy="396" r="44" fill="url(#mShell)"/>
      <circle cx="256" cy="396" r="44" fill="none" stroke="#f2a35c" stroke-width="4"/>
      <path d="M264 374 L285 374 L272 394 L283 394 L251 422 L260 399 L245 399 Z" fill="url(#mOrange)"/>
    </g>

    <rect x="126" y="92" width="260" height="228" rx="76" fill="url(#mShell)"/>
    <g clip-path="url(#mHeadClip)">
      <rect x="126" y="236" width="260" height="84" fill="url(#mShellShade)"/>
      <ellipse cx="206" cy="140" rx="92" ry="42" fill="#ffffff" opacity=".5" filter="url(#mSoft)"/>
    </g>

    <rect x="150" y="156" width="212" height="146" rx="60" fill="url(#mVisor)"/>
    <rect x="150" y="156" width="212" height="146" rx="60" fill="none" stroke="#2b5c7a" stroke-opacity=".55" stroke-width="3"/>
    <ellipse cx="208" cy="184" rx="54" ry="17" fill="#bfe9ff" opacity=".12" transform="rotate(-7 208 184)"/>

    <g class="m-eye m-eye-l">
      <circle cx="214" cy="228" r="28" fill="url(#mEyeGlow)"/><circle cx="214" cy="228" r="19" fill="#7cdcff"/>
      <circle cx="207" cy="220" r="7" fill="#ffffff" opacity=".95"/><circle cx="221" cy="236" r="3" fill="#ffffff" opacity=".55"/>
    </g>
    <g class="m-eye m-eye-r">
      <circle cx="298" cy="228" r="28" fill="url(#mEyeGlow)"/><circle cx="298" cy="228" r="19" fill="#7cdcff"/>
      <circle cx="291" cy="220" r="7" fill="#ffffff" opacity=".95"/><circle cx="305" cy="236" r="3" fill="#ffffff" opacity=".55"/>
    </g>

    <path class="m-mouth" d="M238 260 Q 256 277 274 260" fill="none" stroke="#7cdcff" stroke-width="7" stroke-linecap="round"/>
    <ellipse cx="184" cy="256" rx="13" ry="6" fill="#f2a35c" opacity=".5"/>
    <ellipse cx="328" cy="256" rx="13" ry="6" fill="#f2a35c" opacity=".5"/>
  </g>
  </svg>
</template>

<script setup lang="ts">
defineProps<{ head?: boolean }>()
</script>

<style scoped>
.mascot-svg {
  display: block;
  width: 100%;
  height: 100%;
  overflow: visible;
}
.m-float {
  animation: m-float 5.2s ease-in-out infinite;
  transform-box: fill-box;
  transform-origin: center bottom;
}
.m-eye {
  animation: m-blink 5.6s infinite;
  transform-box: fill-box;
  transform-origin: center;
}
.m-eye-r { animation-delay: .07s; }
.m-antenna {
  animation: m-antenna 2.8s ease-in-out infinite;
  transform-box: fill-box;
  transform-origin: center bottom;
}
@keyframes m-float {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-5px); }
}
@keyframes m-blink {
  0%, 93%, 100% { transform: scaleY(1); }
  96% { transform: scaleY(.08); }
}
@keyframes m-antenna {
  0%, 100% { opacity: 1; }
  50% { opacity: .72; }
}
@media (prefers-reduced-motion: reduce) {
  .m-float, .m-eye, .m-antenna { animation: none; }
}
</style>
