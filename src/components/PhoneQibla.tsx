import { motion } from 'framer-motion';
import { Check, Compass, Navigation2, RotateCw } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import { triggerHaptic } from '../lib/audio';
import type { TranslationPack } from '../lib/i18n';
import { calculateQibla, formatNumber } from '../lib/prayerEngine';
import type { CityPreset, LanguageId } from '../lib/types';
import { M3_SPATIAL_SPRING, buildScallopPath } from './ExpressiveShapes';

interface PhoneQiblaProps {
  city: CityPreset;
  lang: LanguageId;
  t: TranslationPack;
}

export function PhoneQibla({ city, lang, t }: PhoneQiblaProps) {
  const { bearing, distanceKm } = useMemo(
    () => calculateQibla(city.lat, city.lng),
    [city.lat, city.lng]
  );

  const [heading, setHeading] = useState<number>(Math.round(bearing));
  const [sensorOn, setSensorOn] = useState(false);
  const wasAlignedRef = useRef(false);

  const delta = ((bearing - heading + 540) % 360) - 180;
  const absDelta = Math.abs(delta);
  const aligned = absDelta <= 4;
  const proximityTier = aligned ? 3 : absDelta <= 8 ? 2 : absDelta <= 15 ? 1 : 0;

  const scallopDial = useMemo(() => buildScallopPath(110, 110, 106, 96, 16), []);
  const coreBurst = useMemo(
    () => buildScallopPath(50, 50, 48, aligned ? 40 : 42, aligned ? 14 : 10),
    [aligned]
  );

  useEffect(() => {
    const prev = wasAlignedRef.current ? 3 : 0;
    if (proximityTier > prev && proximityTier === 3) triggerHaptic([16, 26, 22]);
    else if (proximityTier === 2 && !wasAlignedRef.current) triggerHaptic(18);
    else if (proximityTier === 1 && !wasAlignedRef.current) triggerHaptic(12);
    wasAlignedRef.current = aligned;
  }, [aligned, proximityTier]);

  useEffect(() => {
    if (!sensorOn) return;
    const listener = (ev: DeviceOrientationEvent) => {
      const wk = (ev as unknown as { webkitCompassHeading?: number }).webkitCompassHeading;
      if (typeof wk === 'number') setHeading(wk);
      else if (typeof ev.alpha === 'number') setHeading((360 - ev.alpha) % 360);
    };
    window.addEventListener('deviceorientation', listener, true);
    return () => window.removeEventListener('deviceorientation', listener, true);
  }, [sensorOn]);

  const startCompass = async () => {
    try {
      const dObj = DeviceOrientationEvent as unknown as {
        requestPermission?: () => Promise<'granted' | 'denied'>;
      };
      if (typeof dObj !== 'undefined' && typeof dObj.requestPermission === 'function') {
        const res = await dObj.requestPermission();
        if (res !== 'granted') return;
      }
      setSensorOn(true);
    } catch {
      setHeading(Math.round(bearing));
    }
  };

  return (
    <div className="space-y-4 pb-6">
      <div className="pt-1">
        <h1 className="font-display text-2xl font-extrabold">{t.qibla.title}</h1>
        <p className="text-xs m3-text-muted">{city.name} · {t.qibla.kaabaCoords}</p>
      </div>

      {/* Sculptural Astrolabe Scalloped Dial */}
      <div
        className="relative flex flex-col items-center justify-center rounded-[36px] py-8 px-4 overflow-hidden"
        style={{
          backgroundColor: aligned ? 'var(--m3-primary-container)' : 'var(--m3-surface-container-high)',
          color: aligned ? 'var(--m3-on-primary-container)' : 'var(--m3-on-surface)',
        }}
      >
        <div className="relative flex h-[232px] w-[232px] items-center justify-center">
          {/* Outer Scallop Ring */}
          <svg viewBox="0 0 220 220" className="absolute inset-0 h-full w-full">
            <path
              d={scallopDial}
              fill="var(--m3-surface-container-low)"
              opacity={aligned ? 0.9 : 0.85}
            />
          </svg>

          {/* Rotating Compass Plane */}
          <motion.div
            className="absolute inset-3 rounded-full"
            animate={{ rotate: -heading }}
            transition={{ type: 'spring', stiffness: 120, damping: 19 }}
          >
            <span className="absolute top-3 left-1/2 -translate-x-1/2 font-display text-xs font-extrabold m3-text-primary">
              N
            </span>
            <span className="absolute right-3 top-1/2 -translate-y-1/2 text-[11px] font-bold opacity-50">
              E
            </span>
            <span className="absolute bottom-3 left-1/2 -translate-x-1/2 text-[11px] font-bold opacity-50">
              S
            </span>
            <span className="absolute left-3 top-1/2 -translate-y-1/2 text-[11px] font-bold opacity-50">
              W
            </span>

            {/* Kaaba Vector Needle */}
            <div
              className="absolute inset-0 flex justify-center"
              style={{ transform: `rotate(${bearing}deg)` }}
            >
              <div className="flex flex-col items-center -mt-1">
                <div
                  className="flex h-9 w-9 items-center justify-center rounded-full shadow-md"
                  style={{
                    backgroundColor: 'var(--m3-primary)',
                    color: 'var(--m3-on-primary)',
                  }}
                >
                  <Navigation2 className="h-4 w-4" />
                </div>
                <div
                  className="h-12 w-1 rounded-full opacity-70"
                  style={{ backgroundColor: 'var(--m3-primary)' }}
                />
              </div>
            </div>
          </motion.div>

          {/* Morphing Center Starburst */}
          <motion.div
            animate={{
              scale: proximityTier === 3 ? 1.11 : proximityTier === 2 ? 1.06 : proximityTier === 1 ? 1.03 : 1,
              rotate: aligned ? 15 : 0,
            }}
            transition={M3_SPATIAL_SPRING}
            className="relative z-10 flex h-24 w-24 items-center justify-center"
          >
            <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full">
              <path
                d={coreBurst}
                fill={aligned ? 'var(--m3-primary)' : 'var(--m3-surface-container-highest)'}
              />
            </svg>
            <div
              className="relative z-10 flex flex-col items-center"
              style={{ color: aligned ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)' }}
            >
              {aligned ? <Check className="h-5 w-5" /> : <Compass className="h-5 w-5 m3-text-primary" />}
              <span className="mt-0.5 font-mono-num text-xs font-bold">
                {formatNumber(Math.round(heading), lang)}°
              </span>
            </div>
          </motion.div>
        </div>

        <p className="mt-4 font-display text-base font-extrabold">
          {aligned
            ? t.qibla.aligned
            : delta > 0
              ? `${t.qibla.turnRight} ${formatNumber(Math.round(Math.abs(delta)), lang)}°`
              : `${t.qibla.turnLeft} ${formatNumber(Math.round(Math.abs(delta)), lang)}°`}
        </p>
      </div>

      {/* Bearing & Distance Tonal Pair */}
      <div className="grid grid-cols-2 gap-2.5">
        <div className="rounded-[26px] p-4 m3-secondary-container-block">
          <p className="text-[11px] font-medium opacity-80">{t.qibla.bearing}</p>
          <p className="mt-1 font-display text-2xl font-extrabold tabular-nums">
            {formatNumber(bearing.toFixed(1), lang)}°
          </p>
        </div>
        <div className="rounded-[26px] p-4 m3-tertiary-container-block">
          <p className="text-[11px] font-medium opacity-80">{t.qibla.distance}</p>
          <p className="mt-1 font-display text-2xl font-extrabold tabular-nums">
            {formatNumber(distanceKm.toLocaleString(), lang)} {t.qibla.km}
          </p>
        </div>
      </div>

      {/* Heading Slider & Sensor Actions */}
      <div className="rounded-[28px] p-4 m3-tonal-high space-y-3">
        <div className="flex items-center justify-between text-xs font-semibold">
          <label htmlFor="phone-qibla-range">{t.qibla.manualHeading}</label>
          <span className="font-mono-num m3-text-muted">
            {formatNumber(Math.round(heading), lang)}°
          </span>
        </div>
        <input
          id="phone-qibla-range"
          type="range"
          min={0}
          max={359}
          value={heading}
          onChange={(e) => setHeading(Number(e.target.value))}
          className="w-full accent-[var(--m3-primary)] cursor-pointer"
        />
        <div className="flex gap-2">
          <button
            type="button"
            onClick={startCompass}
            className="flex h-11 flex-1 items-center justify-center gap-2 rounded-full text-xs font-bold m3-primary-block cursor-pointer active:scale-95 transition-transform"
          >
            <Compass className="h-4 w-4" />
            <span>{t.qibla.enableCompass}</span>
          </button>
          <button
            type="button"
            onClick={() => setHeading(Math.round(bearing))}
            aria-label="Snap to Qibla"
            className="flex h-11 w-11 items-center justify-center rounded-full m3-tonal-low cursor-pointer active:scale-95 transition-transform"
          >
            <RotateCw className="h-4 w-4" />
          </button>
        </div>
      </div>
    </div>
  );
}
