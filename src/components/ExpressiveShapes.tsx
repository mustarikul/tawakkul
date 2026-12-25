import { motion } from 'framer-motion';
import { Moon, Sun } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import type { TranslationPack } from '../lib/i18n';
import { formatDurationHMS, formatNumber, formatTime } from '../lib/prayerEngine';
import type { CurrentWaqtInfo, LanguageId } from '../lib/types';

export const M3_SPATIAL_SPRING = {
  type: 'spring' as const,
  stiffness: 340,
  damping: 25,
  mass: 0.9,
};

export const M3_FAST_SPRING = {
  type: 'spring' as const,
  stiffness: 520,
  damping: 34,
};

/**
 * Generates a smooth Material 3 Expressive scalloped polygon SVG path
 * (inspired by MaterialShapes.Cookie12Sided / Cookie9Sided / Sunny).
 */
export function buildScallopPath(
  cx: number,
  cy: number,
  outerR: number,
  innerR: number,
  lobes: number
): string {
  const steps = lobes * 18;
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const theta = (i / steps) * Math.PI * 2;
    const wave = (Math.cos(theta * lobes) + 1) / 2;
    const r = innerR + (outerR - innerR) * wave;
    const x = cx + r * Math.cos(theta);
    const y = cy + r * Math.sin(theta);
    pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return pts.join(' ') + ' Z';
}

/**
 * Strict Material 3 Expressive Circular Wavy Arc:
 * - Spacious wavelength (7 calm undulations per 360°)
 * - Gentle amplitude (3.4px on r=104) tapering smoothly to 0 near 0%/100%
 * - Uniform round-capped stroke matching M3 spec proportions
 */
function buildCircularWavyPath(
  cx: number,
  cy: number,
  radius: number,
  startDeg: number,
  endDeg: number,
  amplitude: number,
  wavesPerCircle: number,
  phaseRad: number
): string {
  const sweep = Math.max(2, endDeg - startDeg);
  const steps = Math.max(36, Math.round(sweep * 1.2));
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const f = i / steps;
    const deg = startDeg + f * sweep;
    const rad = ((deg - 90) * Math.PI) / 180;
    // Crisp short taper right at the endpoints so the wave stays even across the arc
    const endFade = Math.min(1, f * 14, (1 - f) * 14);
    const waveAngle = (deg / 360) * wavesPerCircle * Math.PI * 2 - phaseRad;
    const r = radius + Math.sin(waveAngle) * amplitude * endFade;
    const x = cx + r * Math.cos(rad);
    const y = cy + r * Math.sin(rad);
    pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return pts.join(' ');
}

function buildCleanArcPath(
  cx: number,
  cy: number,
  radius: number,
  startDeg: number,
  endDeg: number
): string {
  if (endDeg - startDeg <= 2) return '';
  const steps = Math.max(16, Math.round((endDeg - startDeg) * 0.6));
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const deg = startDeg + (i / steps) * (endDeg - startDeg);
    const rad = ((deg - 90) * Math.PI) / 180;
    const x = cx + radius * Math.cos(rad);
    const y = cy + radius * Math.sin(rad);
    pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return pts.join(' ');
}

/**
 * THE SIGNATURE HERO CENTERPIECE:
 * Sculptural Material 3 Expressive Celestial Sun-Arc Dial + Spec-Accurate
 * Circular Wavy Progress Ring (spacious 7-wave period, calm drift, explicit track gaps).
 */
export function CelestialSunArcDial({
  current,
  solar,
  lang,
  t,
  onQuickLog,
}: {
  current: CurrentWaqtInfo;
  solar: { ratio: number; isDaytime: boolean; zawalStartRatio: number; zawalEndRatio: number };
  lang: LanguageId;
  t: TranslationPack;
  onQuickLog: () => void;
}) {
  const isProhibited = Boolean(current.prohibited);
  const pct = Math.max(0.04, Math.min(0.98, current.progress));

  // Calm meditative phase drift matching M3 Expressive guidelines (~1 wave every ~10s)
  const [phaseRad, setPhaseRad] = useState(0);
  useEffect(() => {
    const mq = window.matchMedia?.('(prefers-reduced-motion: reduce)');
    if (mq?.matches) return;
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const dt = (now - last) / 1000;
      last = now;
      setPhaseRad((p) => (p + dt * 1.45) % (Math.PI * 2));
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, []);

  const ringCx = 128;
  const ringCy = 128;
  const ringR = 100;
  const gapDeg = 9; // Explicit M3 track gap at both ends
  const activeEndDeg = pct * 360;

  // Even, lively M3 Expressive wave amplitude (gentle fade only near 0%/100%)
  const ampScale = Math.min(1, pct * 10, (1 - pct) * 10);
  const amplitude = 7.4 * ampScale;

  const wavyActivePath = buildCircularWavyPath(
    ringCx,
    ringCy,
    ringR,
    0,
    Math.max(10, activeEndDeg),
    amplitude,
    10, // Even, balanced expressive wave rhythm
    phaseRad
  );

  const trackPath = buildCleanArcPath(
    ringCx,
    ringCy,
    ringR,
    activeEndDeg + gapDeg,
    360 - gapDeg
  );

  const scallopPath = useMemo(
    () => buildScallopPath(100, 100, 96, 87, 12),
    []
  );

  const arcX = (ratio: number) => 22 + ratio * 236;
  const arcY = (ratio: number) => 62 - Math.sin(ratio * Math.PI) * 44;
  const orbX = arcX(solar.ratio);
  const orbY = arcY(solar.ratio);

  const zawalPath = useMemo(() => {
    const pts: string[] = [];
    for (let i = 0; i <= 12; i++) {
      const r = solar.zawalStartRatio + (i / 12) * (solar.zawalEndRatio - solar.zawalStartRatio);
      pts.push(`${i === 0 ? 'M' : 'L'} ${arcX(r).toFixed(1)} ${arcY(r).toFixed(1)}`);
    }
    return pts.join(' ');
  }, [solar.zawalStartRatio, solar.zawalEndRatio]);

  return (
    <motion.section
      layout
      transition={M3_SPATIAL_SPRING}
      className="relative overflow-hidden rounded-[36px] p-5 m3-primary-container-block"
    >
      <div className="relative z-10 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2.5">
          <span
            className="inline-flex h-8 w-8 items-center justify-center rounded-full"
            style={{
              backgroundColor: 'var(--m3-primary)',
              color: 'var(--m3-on-primary)',
            }}
          >
            {solar.isDaytime ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </span>
          <div>
            <p className="font-display text-lg font-extrabold leading-none">
              {t.waqts[current.activeWaqt]}
            </p>
            <p className="text-[11px] font-medium opacity-80">
              {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
            </p>
          </div>
        </div>

        <span
          className="rounded-full px-3 py-1 font-mono-num text-[11px] font-bold"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--m3-primary) 16%, transparent)',
            color: 'var(--m3-on-primary-container)',
          }}
        >
          {formatNumber(Math.round(current.progress * 100), lang)}%
        </span>
      </div>

      {/* Live Celestial Solar Dome Arc */}
      <div className="relative z-10 mt-2">
        <svg viewBox="0 0 280 72" className="w-full h-[60px] overflow-visible" aria-hidden="true">
          <line
            x1="14"
            y1="62"
            x2="266"
            y2="62"
            stroke="currentColor"
            strokeOpacity="0.16"
            strokeWidth="1.5"
            strokeDasharray="4 4"
          />
          <path
            d="M 22 62 Q 140 -26 258 62"
            fill="none"
            stroke="currentColor"
            strokeOpacity="0.22"
            strokeWidth="3"
            strokeLinecap="round"
          />
          <circle cx="26" cy="58" r="3.2" fill="#7B112B" />
          <circle cx="254" cy="58" r="3.2" fill="#7B112B" />
          <path
            d={zawalPath}
            fill="none"
            stroke="#7B112B"
            strokeWidth="5"
            strokeLinecap="round"
          />
          <motion.g animate={{ x: orbX, y: orbY }} transition={M3_SPATIAL_SPRING}>
            <circle r="13" fill="var(--m3-primary)" fillOpacity="0.22" />
            <circle r="8" fill="var(--m3-primary)" />
            {solar.isDaytime ? (
              <circle r="3.4" fill="var(--m3-on-primary)" />
            ) : (
              <path
                d="M 1.4 -4 A 4 4 0 1 0 4.2 2.2 A 3.2 3.2 0 1 1 1.4 -4 Z"
                fill="var(--m3-on-primary)"
              />
            )}
          </motion.g>
        </svg>
      </div>

      {/* Spec-Accurate Circular Wavy Progress Ring + Calm Scalloped Core */}
      <div className="relative mx-auto -mt-2 flex h-[222px] w-[222px] items-center justify-center">
        <svg
          viewBox="0 0 256 256"
          className="h-full w-full"
          role="progressbar"
          aria-valuenow={Math.round(current.progress * 100)}
          aria-valuemin={0}
          aria-valuemax={100}
        >
          {/* Inactive Track Arc with explicit M3 gaps at both ends */}
          {trackPath ? (
            <path
              d={trackPath}
              fill="none"
              stroke="currentColor"
              strokeOpacity="0.18"
              strokeWidth="6"
              strokeLinecap="round"
            />
          ) : null}

          {/* Active Spacious Wavy Arc */}
          <path
            d={wavyActivePath}
            fill="none"
            stroke="var(--m3-primary)"
            strokeWidth="6.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>

        {/* Breathing Scalloped Centerpiece */}
        <motion.button
          type="button"
          whileTap={{ scale: 0.94 }}
          whileHover={{ scale: 1.02 }}
          transition={M3_SPATIAL_SPRING}
          onClick={onQuickLog}
          className="absolute flex h-[156px] w-[156px] items-center justify-center cursor-pointer"
          aria-label={`${t.hero.markNow} ${t.waqts[current.activeWaqt]}`}
        >
          <svg
            viewBox="0 0 200 200"
            className="absolute inset-0 h-full w-full m3-spin-slow"
            aria-hidden="true"
          >
            <path d={scallopPath} fill="var(--m3-primary)" />
          </svg>
          <div
            className="relative z-10 flex flex-col items-center justify-center text-center px-2"
            style={{ color: 'var(--m3-on-primary)' }}
          >
            <span className="text-[10px] font-semibold tracking-wide opacity-85">
              {isProhibited ? t.hero.prohibitedTitle.split(' ')[0] : t.hero.timeRemaining}
            </span>
            <span className="mt-0.5 font-display font-extrabold text-[26px] leading-none tabular-nums">
              {formatDurationHMS(current.remainingMs, lang)}
            </span>
            <span className="mt-1.5 text-[10px] font-semibold opacity-90">
              {t.hero.nextWaqt}: {t.waqts[current.nextWaqt]}
            </span>
          </div>
        </motion.button>
      </div>

      {isProhibited && current.prohibited ? (
        <div
          className="mt-1 rounded-2xl px-3.5 py-2 text-center text-xs font-semibold"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--m3-primary) 20%, transparent)',
            color: 'var(--m3-on-primary-container)',
          }}
        >
          {t.hero.prohibitedReasons[current.prohibited]}
        </div>
      ) : null}
    </motion.section>
  );
}

/**
 * Strict Material 3 Expressive Linear Wavy Progress Indicator:
 * - Draws an exact pixel-space sine wave with NO edge clipping so BOTH start
 *   and end caps are crisp, true semicircular rounded strokes.
 * - Calm scrolling phase drift matching the hero circular dial.
 * - Explicit M3 gap between active wavy arc and flat inactive track + stop dot.
 */
export function WavyLinearBar({
  progress,
  height = 24,
  color = 'var(--m3-primary)',
}: {
  progress: number;
  height?: number;
  color?: string;
}) {
  const containerRef = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(260);
  const [phaseRad, setPhaseRad] = useState(0);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const update = () => setWidth(Math.max(80, Math.round(el.clientWidth)));
    update();
    const ro = new ResizeObserver(update);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  useEffect(() => {
    const mq = window.matchMedia?.('(prefers-reduced-motion: reduce)');
    if (mq?.matches) return;
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const dt = (now - last) / 1000;
      last = now;
      setPhaseRad((p) => (p + dt * 1.9) % (Math.PI * 2));
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, []);

  const strokeW = 5;
  const pad = strokeW / 2;
  const midY = height / 2;
  const maxAmp = Math.max(4, (height - strokeW - 3) / 2);
  const clampedPct = Math.max(0.06, Math.min(0.96, progress));
  const wavelength = 40; // Even, lively M3 Expressive rhythm
  const gapPx = 10;

  const activeEndX = Math.max(pad + 10, clampedPct * width - pad);
  const trackStartX = Math.min(width - pad, activeEndX + gapPx);
  const trackEndX = width - pad;

  const wavePath = useMemo(() => {
    const span = Math.max(1, activeEndX - pad);
    const steps = Math.max(32, Math.round(span / 1.8));
    const ampScale = Math.min(1, clampedPct * 8, (1 - clampedPct) * 8);
    const amp = maxAmp * ampScale;
    const pts: string[] = [];
    for (let i = 0; i <= steps; i++) {
      const f = i / steps;
      const x = pad + f * span;
      // Short even taper right at the rounded caps so the entire body waves uniformly
      const edgeTaper = Math.min(1, (x - pad) / 6, (activeEndX - x) / 6);
      const y = midY + Math.sin((x / wavelength) * Math.PI * 2 - phaseRad) * amp * Math.max(0, edgeTaper);
      pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
    }
    return pts.join(' ');
  }, [activeEndX, pad, midY, maxAmp, clampedPct, wavelength, phaseRad]);

  return (
    <div ref={containerRef} className="relative w-full" style={{ height }}>
      <svg
        width="100%"
        height={height}
        viewBox={`0 0 ${width} ${height}`}
        className="block overflow-visible"
        role="progressbar"
        aria-valuenow={Math.round(progress * 100)}
        aria-valuemin={0}
        aria-valuemax={100}
      >
        {/* Flat inactive track with true rounded ends */}
        {trackEndX - trackStartX > 4 ? (
          <line
            x1={trackStartX}
            y1={midY}
            x2={Math.max(trackStartX, trackEndX - 9)}
            y2={midY}
            stroke="currentColor"
            strokeOpacity="0.18"
            strokeWidth={strokeW}
            strokeLinecap="round"
          />
        ) : null}

        {/* End stop indicator dot */}
        <circle cx={trackEndX} cy={midY} r={2.5} fill={color} />

        {/* Active wavy line with true semicircular rounded caps at BOTH ends */}
        <path
          d={wavePath}
          fill="none"
          stroke={color}
          strokeWidth={strokeW}
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    </div>
  );
}

/**
 * Material 3 Expressive Contained Loading Indicator (morphing polygon in tinted circle)
 */
export function ContainedLoader({ size = 40, label }: { size?: number; label?: string }) {
  return (
    <div className="inline-flex items-center gap-2.5" role="status">
      <div
        className="flex items-center justify-center rounded-full"
        style={{
          width: size,
          height: size,
          backgroundColor: 'var(--m3-primary-container)',
        }}
      >
        <div
          className="m3-breathe-shape m3-spin-med"
          style={{
            width: Math.round(size * 0.52),
            height: Math.round(size * 0.52),
            backgroundColor: 'var(--m3-primary)',
          }}
        />
      </div>
      {label ? <span className="text-xs font-semibold m3-text-muted">{label}</span> : null}
    </div>
  );
}

/**
 * Crisp monochrome vector silhouette derived directly from the attached Tawakkul icon.
 */
export function MosqueArchGlyph({
  className = 'w-6 h-6',
  color = 'currentColor',
}: {
  className?: string;
  color?: string;
}) {
  return (
    <svg viewBox="0 0 108 108" fill="none" className={className} aria-hidden="true">
      <path
        d="M54 21 C50 26.5 40 31 38.5 39 L34 39 L34 46 L27 46 L27 81 L81 81 L81 46 L74 46 L74 39 L69.5 39 C68 31 58 26.5 54 21 Z"
        stroke={color}
        strokeWidth="4.4"
        strokeLinejoin="miter"
        fill="none"
      />
      <path
        d="M36 79 L36 74 L39.5 74 C36.5 68.5 38.5 60 44.5 56.5 C48.5 54 52 51.5 54 47.5 C56 51.5 59.5 54 63.5 56.5 C69.5 60 71.5 68.5 68.5 74 L72 74 L72 79 Z"
        fill={color}
      />
      <circle cx="54" cy="45.8" r="2.2" fill={color} />
      <rect x="53.1" y="40.5" width="1.8" height="4" fill={color} />
      <path d="M54 32 A5.2 5.2 0 1 0 58.6 34.8 A4.1 4.1 0 1 1 54 32 Z" fill={color} />
    </svg>
  );
}
