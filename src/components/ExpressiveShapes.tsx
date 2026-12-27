import { AnimatePresence, motion } from 'framer-motion';
import { Moon, Sun } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import type { TranslationPack } from '../lib/i18n';
import { formatDurationHMS, formatNumber, formatTime, getWaqtLabel } from '../lib/prayerEngine';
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
 * Pure, uniform harmonic circular sine wave path (zero linear pinching/kinks).
 * Every crest and trough is mathematically identical with smooth rounded caps.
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
  const sweep = Math.max(1, endDeg - startDeg);
  const steps = Math.max(48, Math.round(sweep * 1.5));
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const f = i / steps;
    const deg = startDeg + f * sweep;
    const rad = ((deg - 90) * Math.PI) / 180;
    const waveAngle = (deg / 360) * wavesPerCircle * Math.PI * 2 - phaseRad;
    const r = radius + Math.sin(waveAngle) * amplitude;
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
 * Isolated 60fps SVG Ring using direct DOM path mutation (zero React re-renders per frame).
 */
function CircularWavyRing({ progress }: { progress: number }) {
  const activePathRef = useRef<SVGPathElement>(null);
  const progressRef = useRef(progress);
  progressRef.current = progress;

  const ringCx = 128;
  const ringCy = 128;
  const ringR = 108;
  const gapDeg = 9;
  const wavesPerCircle = 12;
  const baseAmplitude = 4.8; // Balanced, unmistakably wavy, never kinks

  const pct = Math.max(0.03, Math.min(0.98, progress));
  const activeEndDeg = pct * 360;
  const trackPath = buildCleanArcPath(ringCx, ringCy, ringR, activeEndDeg + gapDeg, 360 - gapDeg);
  const initialActivePath = buildCircularWavyPath(
    ringCx,
    ringCy,
    ringR,
    0,
    Math.max(8, activeEndDeg),
    pct <= 0.02 || pct >= 0.99 ? 0 : baseAmplitude,
    wavesPerCircle,
    0
  );

  useEffect(() => {
    const el = activePathRef.current;
    if (!el) return;
    const mq = window.matchMedia?.('(prefers-reduced-motion: reduce)');
    let raf = 0;
    let phase = 0;
    let last = performance.now();

    const draw = (p: number) => {
      const clamped = Math.max(0.03, Math.min(0.98, p));
      const amp = clamped <= 0.02 || clamped >= 0.99 ? 0 : baseAmplitude;
      el.setAttribute(
        'd',
        buildCircularWavyPath(
          ringCx,
          ringCy,
          ringR,
          0,
          Math.max(8, clamped * 360),
          amp,
          wavesPerCircle,
          phase
        )
      );
    };

    if (mq?.matches) {
      draw(progressRef.current);
      return;
    }

    const tick = (now: number) => {
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      phase = (phase + dt * 3.1) % (Math.PI * 2);
      draw(progressRef.current);
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, []);

  return (
    <svg
      viewBox="0 0 256 256"
      className="h-full w-full"
      role="progressbar"
      aria-valuenow={Math.round(progress * 100)}
      aria-valuemin={0}
      aria-valuemax={100}
    >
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
      <path
        ref={activePathRef}
        d={initialActivePath}
        fill="none"
        stroke="var(--m3-primary)"
        strokeWidth="6.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

/**
 * THE SIGNATURE HERO CENTERPIECE:
 * Sculptural Material 3 Expressive Celestial Sun-Arc Dial + Buttery 60fps
 * Circular Wavy Progress Ring.
 */
export function CelestialSunArcDial({
  current,
  solar,
  isFriday = false,
  isDark = false,
  allFiveInTime = false,
  lang,
  t,
  onQuickLog,
}: {
  current: CurrentWaqtInfo;
  solar: {
    ratio: number;
    isDaytime: boolean;
    sunriseEndRatio: number;
    zawalStartRatio: number;
    zawalEndRatio: number;
    sunsetStartRatio: number;
  };
  isFriday?: boolean;
  isDark?: boolean;
  allFiveInTime?: boolean;
  lang: LanguageId;
  t: TranslationPack;
  onQuickLog: () => void;
}) {
  const isProhibited = Boolean(current.prohibited);
  const isNafl = current.isNafl && !isProhibited;
  const isUrgent = !isProhibited && !isNafl && current.remainingMs > 0 && current.remainingMs <= 15 * 60_000;
  const activeTitle = isProhibited
    ? current.prohibited === 'sunrise'
      ? `${t.extras.sunrise} (${t.hero.prohibitedTitle.split(' ')[0]})`
      : current.prohibited === 'zawal'
        ? `${t.extras.zawal} (${t.hero.prohibitedTitle.split(' ')[0]})`
        : `${t.extras.sunset} (${t.hero.prohibitedTitle.split(' ')[0]})`
    : isNafl
      ? t.nafl
      : getWaqtLabel(current.activeWaqt, isFriday, t.waqts, t.jumma);
  const nextTitle = getWaqtLabel(current.nextWaqt, isFriday, t.waqts, t.jumma);

  const scallopPath = useMemo(
    () => buildScallopPath(100, 100, 96, allFiveInTime ? 86 : 87, allFiveInTime ? 16 : 12),
    [allFiveInTime]
  );

  // Exact quadratic Bézier curve B(t) = (1-t)²P0 + 2(1-t)tP1 + t²P2
  // P0=(22,64), P1=(140,-28), P2=(258,64) → apexY = 0.5*64 + 0.5*(-28) = 18
  const baseLineY = 64;
  const ctrlY = -28;
  const bezier = (r: number) => {
    const u = 1 - r;
    return {
      x: u * u * 22 + 2 * u * r * 140 + r * r * 258,
      y: u * u * baseLineY + 2 * u * r * ctrlY + r * r * baseLineY,
    };
  };
  const subArcPath = (t0: number, t1: number, steps = 20) => {
    const pts: string[] = [];
    for (let i = 0; i <= steps; i++) {
      const pt = bezier(t0 + (t1 - t0) * (i / steps));
      pts.push(`${i === 0 ? 'M' : 'L'} ${pt.x.toFixed(1)} ${pt.y.toFixed(1)}`);
    }
    return pts.join(' ');
  };

  const orb = bezier(solar.ratio);
  const prohibitedColor = isDark ? '#FF6B8A' : '#8C1533';

  const dayProgressPath = useMemo(() => subArcPath(0, solar.ratio, 28), [solar.ratio]);
  const sunrisePath = useMemo(() => subArcPath(0, solar.sunriseEndRatio, 10), [solar.sunriseEndRatio]);
  const zawalPath = useMemo(
    () => subArcPath(solar.zawalStartRatio, solar.zawalEndRatio, 14),
    [solar.zawalStartRatio, solar.zawalEndRatio]
  );
  const sunsetPath = useMemo(() => subArcPath(solar.sunsetStartRatio, 1, 10), [solar.sunsetStartRatio]);

  return (
    <motion.section
      layout
      transition={M3_SPATIAL_SPRING}
      className="relative overflow-hidden rounded-[36px] p-5 m3-primary-container-block"
    >
      <div className="relative z-10 flex items-center justify-between gap-2">
        <div className="flex min-w-0 flex-1 items-center gap-2.5">
          <span
            className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-full"
            style={{
              backgroundColor: 'var(--m3-primary)',
              color: 'var(--m3-on-primary)',
            }}
          >
            {solar.isDaytime ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </span>
          <div className="min-w-0 flex-1">
            <p className="font-display text-lg font-extrabold leading-tight truncate">
              {activeTitle}
            </p>
            <p className="text-[11px] font-medium opacity-80 truncate">
              {isNafl ? `${t.naflNote} · ` : ''}
              {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
            </p>
          </div>
        </div>

        <span
          className="shrink-0 rounded-full px-3 py-1 font-mono-num text-[11px] font-bold transition-colors"
          style={
            isUrgent
              ? {
                  backgroundColor: 'var(--status-missed-container)',
                  color: 'var(--status-missed-on-container)',
                }
              : {
                  backgroundColor: 'color-mix(in srgb, var(--m3-primary) 16%, transparent)',
                  color: 'var(--m3-on-primary-container)',
                }
          }
        >
          {formatNumber(Math.round(current.progress * 100), lang)}%
        </span>
      </div>

      {/* Live Celestial Solar/Lunar Dome Arc — red prohibited zones appear ONLY in daytime */}
      <div className="relative z-10 mt-2">
        <svg viewBox="0 0 280 74" className="w-full h-[70px] overflow-visible" aria-hidden="true">
          <line
            x1="12"
            y1={baseLineY}
            x2="268"
            y2={baseLineY}
            stroke="currentColor"
            strokeOpacity="0.2"
            strokeWidth="1.5"
            strokeDasharray="4 4"
          />
          <path
            d={`M 22 ${baseLineY} Q 140 ${ctrlY} 258 ${baseLineY}`}
            fill="none"
            stroke="currentColor"
            strokeOpacity="0.24"
            strokeWidth="3"
            strokeLinecap="round"
          />
          {solar.isDaytime ? (
            <>
              <path
                d={dayProgressPath}
                fill="none"
                stroke="var(--m3-primary)"
                strokeOpacity="0.5"
                strokeWidth="3.2"
                strokeLinecap="round"
              />
              <path d={sunrisePath} fill="none" stroke={prohibitedColor} strokeWidth="5.2" strokeLinecap="round" />
              <path d={zawalPath} fill="none" stroke={prohibitedColor} strokeWidth="5.2" strokeLinecap="round" />
              <path d={sunsetPath} fill="none" stroke={prohibitedColor} strokeWidth="5.2" strokeLinecap="round" />
            </>
          ) : (
            <>
              <circle cx="62" cy="24" r="1.6" fill="currentColor" fillOpacity="0.42" />
              <circle cx="118" cy="10" r="1.2" fill="currentColor" fillOpacity="0.38" />
              <circle cx="202" cy="16" r="1.8" fill="currentColor" fillOpacity="0.45" />
              <circle cx="235" cy="30" r="1.3" fill="currentColor" fillOpacity="0.35" />
            </>
          )}
          <motion.g animate={{ x: orb.x, y: orb.y }} transition={M3_SPATIAL_SPRING}>
            <circle r="15.5" fill="var(--m3-primary)" fillOpacity="0.24" />
            <circle r="10" fill="var(--m3-primary)" />
            {solar.isDaytime ? (
              <>
                {[0, 45, 90, 135, 180, 225, 270, 315].map((deg) => {
                  const rad = (deg * Math.PI) / 180;
                  return (
                    <line
                      key={deg}
                      x1={(Math.cos(rad) * 5.1).toFixed(2)}
                      y1={(Math.sin(rad) * 5.1).toFixed(2)}
                      x2={(Math.cos(rad) * 7.0).toFixed(2)}
                      y2={(Math.sin(rad) * 7.0).toFixed(2)}
                      stroke="var(--m3-on-primary)"
                      strokeWidth="1.5"
                      strokeLinecap="round"
                    />
                  );
                })}
                <circle r="3.5" fill="var(--m3-on-primary)" />
              </>
            ) : (
              <>
                <circle r="4.9" fill="var(--m3-on-primary)" />
                <circle cx="2.4" cy="-1.5" r="4.1" fill="var(--m3-primary)" />
              </>
            )}
          </motion.g>
        </svg>
      </div>

      {/* Silky 60fps Circular Wavy Progress Ring + Calm Scalloped Core */}
      <div className="relative mx-auto mt-1 flex h-[222px] w-[222px] items-center justify-center">
        <CircularWavyRing progress={current.progress} />

        {/* Breathing Scalloped Centerpiece */}
        <motion.button
          type="button"
          animate={allFiveInTime ? { scale: [1, 1.09, 1] } : { scale: 1 }}
          whileTap={{ scale: 0.93 }}
          whileHover={{ scale: 1.02 }}
          transition={M3_SPATIAL_SPRING}
          onClick={onQuickLog}
          className="absolute flex h-[156px] w-[156px] items-center justify-center cursor-pointer"
          aria-label={isProhibited || isNafl ? activeTitle : `${t.hero.markNow} ${activeTitle}`}
        >
          <svg
            viewBox="0 0 200 200"
            className="absolute inset-0 h-full w-full m3-spin-slow"
            aria-hidden="true"
          >
            <path
              d={scallopPath}
              fill={allFiveInTime ? 'var(--status-in-time)' : 'var(--m3-primary)'}
              style={{ transition: 'fill 260ms ease' }}
            />
          </svg>
          <div
            className="relative z-10 flex flex-col items-center justify-center text-center px-2"
            style={{ color: allFiveInTime ? 'var(--status-in-time-fg)' : 'var(--m3-on-primary)' }}
          >
            <span className={`text-[10px] tracking-wide opacity-90 ${allFiveInTime || isUrgent ? 'font-extrabold' : 'font-semibold'}`}>
              {allFiveInTime
                ? lang === 'bn'
                  ? '৫/৫ সম্পন্ন ✓'
                  : '5/5 Complete ✓'
                : isProhibited
                  ? t.hero.prohibitedTitle.split(' ')[0]
                  : isNafl
                    ? t.nafl
                    : isUrgent
                      ? lang === 'bn'
                        ? 'শীঘ্রই শেষ'
                        : 'Ending soon'
                      : t.hero.timeRemaining}
            </span>
            <KineticCountdown
              value={formatDurationHMS(current.remainingMs, lang)}
              urgent={isUrgent}
            />
            <span className="mt-1.5 text-[10px] font-semibold opacity-90">
              {t.hero.nextWaqt}: {nextTitle}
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

export function KineticCountdown({ value, urgent = false }: { value: string; urgent?: boolean }) {
  return (
    <span
      className={`mt-0.5 inline-flex items-center font-display leading-none tabular-nums ${
        urgent ? 'text-[24px] font-black tracking-tight' : 'text-[22px] font-extrabold tracking-tight'
      }`}
    >
      {Array.from(value).map((ch, idx) =>
        ch === ':' ? (
          <span key={`sep-${idx}`} className="opacity-70 px-[1px]">
            :
          </span>
        ) : (
          <span key={idx} className="relative inline-flex h-[1.24em] w-[0.68em] items-center justify-center overflow-hidden">
            <AnimatePresence mode="popLayout" initial={false}>
              <motion.span
                key={`${idx}-${ch}`}
                initial={{ y: '55%', opacity: 0 }}
                animate={{ y: '0%', opacity: 1 }}
                exit={{ y: '-55%', opacity: 0 }}
                transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
                className="absolute inset-0 flex items-center justify-center"
              >
                {ch}
              </motion.span>
            </AnimatePresence>
          </span>
        )
      )}
    </span>
  );
}

function buildLinearWavePath(
  startX: number,
  endX: number,
  midY: number,
  amplitude: number,
  wavelength: number,
  phaseRad: number
): string {
  const span = Math.max(1, endX - startX);
  const steps = Math.max(36, Math.round(span / 1.5));
  const pts: string[] = [];
  for (let i = 0; i <= steps; i++) {
    const x = startX + (i / steps) * span;
    const y = midY + Math.sin((x / wavelength) * Math.PI * 2 - phaseRad) * amplitude;
    pts.push(`${i === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`);
  }
  return pts.join(' ');
}

/**
 * Silky 60fps Material 3 Expressive Linear Wavy Progress Indicator:
 * - Pure uniform harmonic sine wave (zero pinching/kinks anywhere)
 * - Direct SVG path mutation via ref (zero React re-renders per frame)
 * - True semicircular rounded stroke caps on BOTH beginning and end (no clipping!)
 */
export function WavyLinearBar({
  progress,
  height = 22,
  color = 'var(--m3-primary)',
}: {
  progress: number;
  height?: number;
  color?: string;
}) {
  const containerRef = useRef<HTMLDivElement>(null);
  const wavePathRef = useRef<SVGPathElement>(null);
  const [width, setWidth] = useState(260);
  const stateRef = useRef({ progress, width: 260 });
  stateRef.current.progress = progress;
  stateRef.current.width = width;

  const strokeW = 5;
  const pad = strokeW / 2 + 0.5;
  const midY = height / 2;
  const wavelength = 36;
  const baseAmp = Math.min(4.8, (height - strokeW - 2) / 2);
  const gapPx = 10;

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
    const pathEl = wavePathRef.current;
    if (!pathEl) return;
    const mq = window.matchMedia?.('(prefers-reduced-motion: reduce)');
    let raf = 0;
    let phase = 0;
    let last = performance.now();

    const draw = () => {
      const { progress: p, width: w } = stateRef.current;
      const clamped = Math.max(0.04, Math.min(0.96, p));
      const endX = Math.max(pad + 6, clamped * w - pad);
      const amp = clamped <= 0.02 || clamped >= 0.99 ? 0 : baseAmp;
      pathEl.setAttribute('d', buildLinearWavePath(pad, endX, midY, amp, wavelength, phase));
    };

    if (mq?.matches) {
      draw();
      return;
    }

    const tick = (now: number) => {
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      phase = (phase + dt * 3.4) % (Math.PI * 2);
      draw();
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [pad, midY, baseAmp, wavelength]);

  const clampedPct = Math.max(0.04, Math.min(0.96, progress));
  const activeEndX = Math.max(pad + 6, clampedPct * width - pad);
  const trackStartX = Math.min(width - pad, activeEndX + gapPx);
  const trackEndX = width - pad;
  const initialWavePath = buildLinearWavePath(pad, activeEndX, midY, baseAmp, wavelength, 0);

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
        {trackEndX - trackStartX > 6 ? (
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

        <circle cx={trackEndX} cy={midY} r={2.5} fill={color} />

        <path
          ref={wavePathRef}
          d={initialWavePath}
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
