import { motion } from 'framer-motion';
import { Check, Compass, Navigation2, RotateCw } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import { triggerHaptic } from '../lib/audio';
import type { TranslationPack } from '../lib/i18n';
import { calculateQibla, formatNumber } from '../lib/prayerEngine';
import type { CityPreset, LanguageId } from '../lib/types';
import { M3_SPRING } from './ExpressiveMotion';

interface QiblaViewProps {
  city: CityPreset;
  lang: LanguageId;
  t: TranslationPack;
}

export function QiblaView({ city, lang, t }: QiblaViewProps) {
  const { bearing, distanceKm } = useMemo(
    () => calculateQibla(city.lat, city.lng),
    [city.lat, city.lng]
  );

  const [heading, setHeading] = useState<number>(Math.round(bearing));
  const [sensorActive, setSensorActive] = useState(false);
  const [sensorNote, setSensorNote] = useState<string | null>(null);
  const wasAlignedRef = useRef(false);

  // Shortest signed angular delta (-180..180)
  const delta = useMemo(() => {
    const raw = ((bearing - heading + 540) % 360) - 180;
    return raw;
  }, [bearing, heading]);

  const isAligned = Math.abs(delta) <= 4;

  useEffect(() => {
    if (isAligned && !wasAlignedRef.current) {
      triggerHaptic([18, 30, 18]);
    }
    wasAlignedRef.current = isAligned;
  }, [isAligned]);

  useEffect(() => {
    if (!sensorActive) return;

    const handleOrientation = (ev: DeviceOrientationEvent) => {
      const webkitHeading = (ev as unknown as { webkitCompassHeading?: number }).webkitCompassHeading;
      if (typeof webkitHeading === 'number') {
        setHeading(webkitHeading);
      } else if (typeof ev.alpha === 'number') {
        setHeading((360 - ev.alpha) % 360);
      }
    };

    window.addEventListener('deviceorientation', handleOrientation, true);
    return () => {
      window.removeEventListener('deviceorientation', handleOrientation, true);
    };
  }, [sensorActive]);

  const enableCompass = async () => {
    try {
      const devOrient = DeviceOrientationEvent as unknown as {
        requestPermission?: () => Promise<'granted' | 'denied'>;
      };
      if (typeof devOrient !== 'undefined' && typeof devOrient.requestPermission === 'function') {
        const perm = await devOrient.requestPermission();
        if (perm !== 'granted') {
          setSensorNote(lang === 'bn' ? 'কম্পাস অনুমতি প্রত্যাখ্যান করা হয়েছে।' : 'Compass permission denied.');
          return;
        }
      }
      setSensorActive(true);
      setSensorNote(
        lang === 'bn'
          ? 'ডিভাইস কম্পাস সক্রিয় হয়েছে। ফোন সমানভাবে ধরে ঘোরান।'
          : 'Device compass active. Hold your phone flat and rotate gently.'
      );
    } catch {
      setSensorNote(
        lang === 'bn'
          ? 'এই ব্রাউজারে সেন্সর পাওয়া যায়নি। নিচের স্লাইডার ব্যবহার করুন।'
          : 'Hardware compass unavailable here — use the heading slider below to preview.'
      );
    }
  };

  return (
    <div className="space-y-6 pb-8">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{t.qibla.title}</h1>
          <p className="mt-1 max-w-2xl text-sm m3-text-muted">{t.qibla.subtitle}</p>
        </div>
        <div className="text-xs m3-text-muted">
          {city.name} · {t.qibla.kaabaCoords}
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 items-stretch">
        {/* Expressive Compass Dial */}
        <section className="lg:col-span-7 flex flex-col items-center justify-center rounded-[2.25rem] p-8 sm:p-10 m3-card-elevated">
          <div className="relative flex h-72 w-72 sm:h-80 sm:w-80 items-center justify-center">
            {/* Outer scalloped / morphing ring */}
            <motion.div
              animate={{
                scale: isAligned ? 1.04 : 1,
                borderColor: isAligned ? 'var(--m3-primary)' : 'var(--m3-outline-variant)',
              }}
              transition={M3_SPRING}
              className="absolute inset-0 rounded-full border-2"
              style={{
                backgroundColor: isAligned
                  ? 'color-mix(in srgb, var(--m3-primary-container) 45%, transparent)'
                  : 'var(--m3-surface)',
              }}
            />

            {/* Rotating degree dial */}
            <motion.div
              className="absolute inset-4 rounded-full"
              animate={{ rotate: -heading }}
              transition={{ type: 'spring', stiffness: 120, damping: 20, mass: 0.8 }}
            >
              {[0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330].map((deg) => (
                <div
                  key={deg}
                  className="absolute inset-0 flex justify-center"
                  style={{ transform: `rotate(${deg}deg)` }}
                >
                  <div
                    className={`rounded-full ${deg % 90 === 0 ? 'h-4 w-1' : 'h-2.5 w-0.5'}`}
                    style={{
                      backgroundColor:
                        deg === 0 ? 'var(--m3-primary)' : 'var(--m3-outline-variant)',
                    }}
                  />
                </div>
              ))}

              {/* Cardinal Labels */}
              <span className="absolute top-6 left-1/2 -translate-x-1/2 text-xs font-bold m3-text-primary">
                N
              </span>
              <span className="absolute right-6 top-1/2 -translate-y-1/2 text-xs font-semibold m3-text-muted">
                E
              </span>
              <span className="absolute bottom-6 left-1/2 -translate-x-1/2 text-xs font-semibold m3-text-muted">
                S
              </span>
              <span className="absolute left-6 top-1/2 -translate-y-1/2 text-xs font-semibold m3-text-muted">
                W
              </span>

              {/* Kaaba Marker at true Qibla bearing */}
              <div
                className="absolute inset-0 flex justify-center"
                style={{ transform: `rotate(${bearing}deg)` }}
              >
                <div className="flex flex-col items-center -mt-1">
                  <div
                    className="flex h-10 w-10 items-center justify-center rounded-2xl shadow-md"
                    style={{
                      backgroundColor: 'var(--m3-primary)',
                      color: 'var(--m3-on-primary)',
                    }}
                  >
                    <Navigation2 className="h-5 w-5" />
                  </div>
                  <div
                    className="h-16 w-0.5 opacity-60"
                    style={{ backgroundColor: 'var(--m3-primary)' }}
                  />
                </div>
              </div>
            </motion.div>

            {/* Center Alignment Status */}
            <motion.div
              animate={{
                scale: isAligned ? 1.08 : 1,
                borderRadius: isAligned ? 999 : 28,
              }}
              transition={M3_SPRING}
              className="relative z-10 flex h-24 w-24 flex-col items-center justify-center text-center shadow-sm"
              style={
                isAligned
                  ? {
                      backgroundColor: 'var(--m3-primary)',
                      color: 'var(--m3-on-primary)',
                    }
                  : {
                      backgroundColor: 'var(--m3-surface-container-highest)',
                      color: 'var(--m3-on-surface)',
                    }
              }
            >
              {isAligned ? (
                <Check className="h-7 w-7" />
              ) : (
                <Compass className="h-6 w-6 m3-text-primary" />
              )}
              <span className="mt-1 font-mono-num text-xs font-semibold">
                {formatNumber(Math.round(heading), lang)}°
              </span>
            </motion.div>
          </div>

          <p
            className="mt-6 text-base font-bold"
            style={{ color: isAligned ? 'var(--m3-primary)' : 'var(--m3-on-surface)' }}
          >
            {isAligned
              ? t.qibla.aligned
              : delta > 0
                ? `${t.qibla.turnRight} ${formatNumber(Math.round(Math.abs(delta)), lang)}°`
                : `${t.qibla.turnLeft} ${formatNumber(Math.round(Math.abs(delta)), lang)}°`}
          </p>
        </section>

        {/* Bearing Telemetry & Controls */}
        <section className="lg:col-span-5 flex flex-col justify-between gap-5 rounded-[2.25rem] p-6 sm:p-8 m3-card">
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-4">
              <div
                className="rounded-3xl p-5"
                style={{ backgroundColor: 'var(--m3-surface-container)' }}
              >
                <p className="text-xs font-medium m3-text-muted">{t.qibla.bearing}</p>
                <p className="mt-2 font-mono-num text-2xl font-semibold">
                  {formatNumber(bearing.toFixed(1), lang)}°
                </p>
              </div>
              <div
                className="rounded-3xl p-5"
                style={{ backgroundColor: 'var(--m3-surface-container)' }}
              >
                <p className="text-xs font-medium m3-text-muted">{t.qibla.distance}</p>
                <p className="mt-2 font-mono-num text-2xl font-semibold">
                  {formatNumber(distanceKm.toLocaleString(), lang)} {t.qibla.km}
                </p>
              </div>
            </div>

            <div className="space-y-3">
              <div className="flex items-center justify-between text-sm">
                <label htmlFor="qibla-slider" className="font-medium">
                  {t.qibla.manualHeading}
                </label>
                <span className="font-mono-num text-xs m3-text-muted">
                  {formatNumber(Math.round(heading), lang)}°
                </span>
              </div>
              <input
                id="qibla-slider"
                type="range"
                min={0}
                max={359}
                value={heading}
                onChange={(e) => setHeading(Number(e.target.value))}
                className="w-full accent-[var(--m3-primary)] cursor-pointer h-2"
              />
            </div>

            {sensorNote ? <p className="text-xs m3-text-muted">{sensorNote}</p> : null}
          </div>

          <div className="flex flex-wrap gap-3 pt-4 border-t m3-border">
            <button
              type="button"
              onClick={enableCompass}
              className="flex min-h-[48px] flex-1 items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold whitespace-nowrap shrink-0 cursor-pointer active:scale-[0.98] transition-transform"
              style={{
                backgroundColor: 'var(--m3-primary)',
                color: 'var(--m3-on-primary)',
              }}
            >
              <Compass className="h-4 w-4 shrink-0" />
              <span>{t.qibla.enableCompass}</span>
            </button>

            <button
              type="button"
              onClick={() => setHeading(Math.round(bearing))}
              className="flex min-h-[48px] items-center justify-center gap-2 rounded-full px-4 py-2.5 text-sm font-semibold whitespace-nowrap shrink-0 cursor-pointer active:scale-[0.98] transition-transform"
              style={{
                backgroundColor: 'var(--m3-surface-container-highest)',
                color: 'var(--m3-on-surface)',
              }}
              aria-label="Snap to Qibla bearing"
            >
              <RotateCw className="h-4 w-4" />
            </button>
          </div>
        </section>
      </div>
    </div>
  );
}
