import { motion } from 'framer-motion';
import {
  Check,
  Clock3,
  Moon,
  Navigation2,
  Sun,
  X,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import type { TranslationPack } from '../lib/i18n';
import {
  WAQT_ORDER,
  calculateQibla,
  formatDurationHMS,
  formatNumber,
  formatTime,
  isWaqtEnded,
} from '../lib/prayerEngine';
import type {
  CurrentWaqtInfo,
  DailyPrayerSchedule,
  LanguageId,
  PrayerLog,
  PrayerStatus,
  ScenePreviewId,
  UserSettings,
  WaqtId,
} from '../lib/types';
import {
  M3_FAST_SPRING,
  M3_SPATIAL_SPRING,
  MosqueArchGlyph,
  WavyLinearBar,
  buildScallopPath,
} from './ExpressiveShapes';

const ICON_SRC = '/assets/aistudio/Gemini_Generated_Image_32b1565574db5f57_d19212eb.jpeg';

interface WidgetShowcaseProps {
  now: Date;
  schedule: DailyPrayerSchedule;
  current: CurrentWaqtInfo;
  settings: UserSettings;
  log: PrayerLog;
  lang: LanguageId;
  t: TranslationPack;
  scene: ScenePreviewId;
  isDark: boolean;
  onSceneChange: (scene: ScenePreviewId) => void;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
  onToggleDark: () => void;
  onToggleLang: () => void;
}

const SCENES: Array<{ id: ScenePreviewId; label: string; isProhibited?: boolean }> = [
  { id: 'live', label: 'Live' },
  { id: 'fajr', label: 'Fajr' },
  { id: 'sunrise', label: 'Sunrise', isProhibited: true },
  { id: 'dhuhr', label: 'Dhuhr' },
  { id: 'zawal', label: 'Zawal', isProhibited: true },
  { id: 'asr', label: 'Asr' },
  { id: 'maghrib', label: 'Maghrib' },
  { id: 'isha', label: 'Isha' },
];

function statusBadgeStyle(status: PrayerStatus | null) {
  if (status === 'in_time') {
    return { bg: 'var(--status-in-time)', fg: 'var(--status-in-time-fg)' };
  }
  if (status === 'qaza') {
    return { bg: 'var(--status-qaza)', fg: 'var(--status-qaza-fg)' };
  }
  if (status === 'missed') {
    return { bg: 'var(--status-missed)', fg: 'var(--status-missed-fg)' };
  }
  return { bg: 'var(--m3-surface)', fg: 'var(--m3-on-surface-variant)' };
}

export function WidgetShowcase({
  now,
  schedule,
  current,
  settings,
  log,
  lang,
  t,
  scene,
  isDark,
  onSceneChange,
  onSetStatus,
  onToggleDark,
  onToggleLang,
}: WidgetShowcaseProps) {
  const todayLog = log[schedule.dateKey] || {};
  const [widgetSelectedWaqt, setWidgetSelectedWaqt] = useState<WaqtId>(current.activeWaqt);

  const qibla = useMemo(
    () => calculateQibla(settings.selectedCity.lat, settings.selectedCity.lng),
    [settings.selectedCity.lat, settings.selectedCity.lng]
  );
  const scallopIcon = useMemo(() => buildScallopPath(50, 50, 48, 41, 10), []);

  const waqtTimes: Record<WaqtId, Date> = {
    fajr: schedule.fajr,
    dhuhr: schedule.dhuhr,
    asr: schedule.asr,
    maghrib: schedule.maghrib,
    isha: schedule.isha,
  };

  const getEff = (w: WaqtId): PrayerStatus | null => {
    if (todayLog[w]) return todayLog[w]!;
    if (isWaqtEnded(w, now, schedule)) return 'missed';
    return null;
  };

  const selectedWaqtStatus = getEff(widgetSelectedWaqt);
  const otherWaqts = WAQT_ORDER.filter((w) => w !== current.activeWaqt);

  return (
    <div className="space-y-5">
      {/* Live Scene & Color Mood Switcher */}
      <section className="rounded-[32px] p-5 m3-tonal space-y-3.5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-lg font-extrabold">
              {lang === 'bn' ? 'লাইভ সময় ও রঙ প্রিভিউ' : 'Live Scene & Color Preview'}
            </h2>
            <p className="text-xs m3-text-muted">
              {current.prohibited
                ? `${t.hero.prohibitedTitle} · Deep Burgundy`
                : `${t.waqts[current.activeWaqt]} · ${settings.colorSource === 'prayer_time' ? 'Prayer' : settings.colorSource === 'custom' ? settings.customPalette.replace('_', ' ') : 'System'}`}
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onToggleLang}
              className="h-9 rounded-full px-3.5 text-xs font-bold m3-tonal-highest cursor-pointer active:scale-95 transition-transform"
            >
              {lang === 'en' ? 'বাংলা' : 'EN'}
            </button>
            <button
              type="button"
              onClick={onToggleDark}
              aria-label="Toggle theme"
              className="flex h-9 w-9 items-center justify-center rounded-full m3-primary-container-block cursor-pointer active:scale-95 transition-transform"
            >
              {isDark ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5">
          {SCENES.map((s) => {
            const active = scene === s.id;
            return (
              <motion.button
                key={s.id}
                type="button"
                whileTap={{ scale: 0.92 }}
                animate={{ borderRadius: active ? 12 : 999 }}
                transition={M3_FAST_SPRING}
                onClick={() => onSceneChange(s.id)}
                className="h-9 px-3.5 text-xs font-bold cursor-pointer whitespace-nowrap"
                style={
                  active
                    ? {
                        backgroundColor: s.isProhibited ? '#7B112B' : 'var(--m3-primary)',
                        color: '#FFFFFF',
                      }
                    : s.isProhibited
                      ? {
                          backgroundColor: 'color-mix(in srgb, #7B112B 14%, transparent)',
                          color: isDark ? '#FFB2C0' : '#7B112B',
                        }
                      : {
                          backgroundColor: 'var(--m3-surface-container-highest)',
                          color: 'var(--m3-on-surface)',
                        }
                }
              >
                {s.label}
              </motion.button>
            );
          })}
        </div>
      </section>

      {/* GENIUS Reworked Material 3 Expressive Widget Canvas */}
      <section className="rounded-[36px] p-5 sm:p-6 m3-tonal-low space-y-5">
        <div className="flex items-center justify-between">
          <h2 className="font-display text-lg font-extrabold">{t.widgets.title}</h2>
          <span className="font-mono-num text-[11px] m3-text-muted">Pixel 8a · Live Sync</span>
        </div>

        {/* 1. COMPACT GENIUS WAQT TRACKER (4x1 Bead Rail + Instant Mark) */}
        <article className="space-y-2">
          <p className="text-[11px] font-bold m3-text-muted px-1">
            Quick Waqt Tracker (Compact 4×1)
          </p>
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-full p-2.5 pl-4 m3-tonal-highest shadow-sm">
            {/* 5 Sculptural Bead Tokens (tap any prayer to target it!) */}
            <div className="flex items-center gap-1.5">
              {WAQT_ORDER.map((w) => {
                const eff = getEff(w);
                const bs = statusBadgeStyle(eff);
                const isSelected = w === widgetSelectedWaqt;
                const isCurrent = w === current.activeWaqt;
                return (
                  <motion.button
                    key={w}
                    type="button"
                    whileTap={{ scale: 0.88 }}
                    onClick={() => setWidgetSelectedWaqt(w)}
                    title={`${t.waqts[w]} · ${eff ? t.statuses[eff] : t.statuses.unmarked}`}
                    className="relative flex h-10 w-10 items-center justify-center font-display text-xs font-extrabold cursor-pointer transition-transform"
                    style={{
                      borderRadius:
                        eff === 'in_time' ? '999px' : eff === 'qaza' ? '13px' : eff === 'missed' ? '8px' : '999px',
                      backgroundColor: eff ? bs.bg : isCurrent ? 'var(--m3-primary-container)' : 'var(--m3-surface)',
                      color: eff ? bs.fg : isCurrent ? 'var(--m3-on-primary-container)' : 'var(--m3-on-surface)',
                      boxShadow: isSelected ? '0 0 0 2.5px var(--m3-on-surface)' : 'none',
                    }}
                  >
                    {t.waqts[w].slice(0, 1)}
                  </motion.button>
                );
              })}
            </div>

            {/* Right: Instant 3-Icon Action Cluster (Green Check / Yellow Q / Red Cross) */}
            <div className="flex items-center gap-1.5 rounded-full p-1 m3-tonal-low">
              <span className="hidden sm:inline text-[11px] font-bold pl-2.5 pr-1">
                {t.waqts[widgetSelectedWaqt]}
              </span>
              {([
                { id: 'in_time' as const, icon: Check, bg: 'var(--status-in-time)', fg: 'var(--status-in-time-fg)' },
                { id: 'qaza' as const, icon: Clock3, bg: 'var(--status-qaza)', fg: 'var(--status-qaza-fg)' },
                { id: 'missed' as const, icon: X, bg: 'var(--status-missed)', fg: 'var(--status-missed-fg)' },
              ]).map((act) => {
                const Icon = act.icon;
                const active = selectedWaqtStatus === act.id;
                return (
                  <motion.button
                    key={act.id}
                    type="button"
                    whileTap={{ scale: 0.85 }}
                    onClick={() => onSetStatus(schedule.dateKey, widgetSelectedWaqt, act.id)}
                    aria-label={`Mark ${t.waqts[widgetSelectedWaqt]} as ${t.statuses[act.id]}`}
                    className="flex h-9 w-9 items-center justify-center rounded-full cursor-pointer"
                    style={{
                      backgroundColor: active ? act.bg : 'transparent',
                      color: active ? act.fg : act.bg,
                    }}
                  >
                    <Icon className="h-4 w-4 stroke-[2.8]" />
                  </motion.button>
                );
              })}
            </div>
          </div>
        </article>

        {/* Remaining 3 Sculptural Widgets */}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-12 items-stretch">
          {/* 2. Countdown Expressive Block (4x2) */}
          <article className="sm:col-span-6 rounded-[34px] p-5 m3-primary-container-block flex flex-col justify-between gap-3">
            <div className="flex items-start justify-between">
              <div>
                <p className="font-display text-xl font-extrabold leading-none">
                  {t.waqts[current.activeWaqt]}
                </p>
                <p className="mt-1 text-[11px] font-semibold opacity-75">
                  {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
                </p>
              </div>
              <span className="font-mono-num text-xs font-bold opacity-80">
                {formatNumber(Math.round(current.progress * 100), lang)}%
              </span>
            </div>

            <p className="font-display text-4xl font-extrabold leading-none tabular-nums">
              {formatDurationHMS(current.remainingMs, lang)}
            </p>

            <WavyLinearBar progress={current.progress} height={18} />

            <div className="flex items-center justify-between text-[11px] font-bold opacity-80">
              <span>{t.extras.sunrise} {formatTime(schedule.sunrise, lang)}</span>
              <span>{t.extras.iftar} {formatTime(schedule.iftar, lang)}</span>
            </div>
          </article>

          {/* 3. Sculptural Scallop Qibla + Adaptive Icon Pair */}
          <article className="sm:col-span-6 flex flex-col gap-3.5">
            <div className="rounded-[34px] p-5 m3-tertiary-container-block flex items-center justify-between flex-1">
              <div>
                <p className="text-[11px] font-bold opacity-75">{t.nav.qibla}</p>
                <p className="font-display text-3xl font-extrabold tabular-nums">
                  {formatNumber(Math.round(qibla.bearing), lang)}°
                </p>
                <p className="text-xs font-semibold opacity-80">
                  {formatNumber(schedule.hijri.day, lang)} {t.hijriMonths[schedule.hijri.monthIndex]}
                </p>
              </div>
              <div className="relative flex h-20 w-20 items-center justify-center shrink-0">
                <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full m3-spin-slow">
                  <path d={scallopIcon} fill="var(--m3-tertiary)" />
                </svg>
                <Navigation2
                  className="relative z-10 h-7 w-7"
                  style={{
                    color: 'var(--m3-on-tertiary)',
                    transform: `rotate(${qibla.bearing}deg)`,
                  }}
                />
              </div>
            </div>

            {/* Adaptive & Monochrome Mosque Arch Icon Trio */}
            <div className="rounded-[28px] p-4 m3-tonal-highest flex items-center justify-between gap-2">
              <div className="min-w-0">
                <p className="font-display text-xs font-extrabold truncate">
                  {t.widgets.adaptiveIcon}
                </p>
                <p className="text-[10px] m3-text-muted truncate">Default · Themed · Mono</p>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <div className="h-11 w-11 overflow-hidden rounded-[14px] shadow-sm bg-[#b67b36]">
                  <img
                    src={ICON_SRC}
                    alt="Tawakkul adaptive icon"
                    referrerPolicy="no-referrer"
                    className="h-full w-full object-cover scale-125"
                  />
                </div>
                <div
                  className="flex h-11 w-11 items-center justify-center rounded-full"
                  style={{
                    backgroundColor: 'var(--m3-primary-container)',
                    color: 'var(--m3-on-primary-container)',
                  }}
                >
                  <MosqueArchGlyph className="h-7 w-7" color="currentColor" />
                </div>
                <div
                  className="flex h-11 w-11 items-center justify-center rounded-[14px]"
                  style={{
                    backgroundColor: 'var(--m3-primary)',
                    color: 'var(--m3-on-primary)',
                  }}
                >
                  <MosqueArchGlyph className="h-7 w-7" color="currentColor" />
                </div>
              </div>
            </div>
          </article>

          {/* 4. Bento Expressive Timetable Widget (4x3) */}
          <article className="sm:col-span-12 rounded-[34px] p-4 m3-tonal-highest grid grid-cols-1 sm:grid-cols-12 gap-3 items-stretch">
            <div
              className="sm:col-span-5 rounded-t-[32px] rounded-b-[18px] p-5 flex flex-col justify-between"
              style={{ backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }}
            >
              <span className="text-[11px] font-bold opacity-85">{t.statuses.active}</span>
              <div>
                <p className="font-display text-2xl font-extrabold leading-tight">
                  {t.waqts[current.activeWaqt]}
                </p>
                <p className="font-mono-num text-sm font-bold opacity-90">
                  {formatTime(waqtTimes[current.activeWaqt], lang)}
                </p>
              </div>
            </div>

            <div className="sm:col-span-7 grid grid-cols-2 gap-2">
              {otherWaqts.map((w) => {
                const eff = getEff(w);
                const bs = statusBadgeStyle(eff);
                return (
                  <div
                    key={w}
                    className="flex flex-col justify-between rounded-[22px] p-3 m3-tonal-low"
                  >
                    <div className="flex items-center justify-between gap-1">
                      <span className="font-display text-xs font-bold">{t.waqts[w]}</span>
                      {eff ? (
                        <span
                          className="h-2.5 w-2.5 rounded-full shrink-0"
                          style={{ backgroundColor: bs.bg }}
                          title={t.statuses[eff]}
                        />
                      ) : null}
                    </div>
                    <span className="mt-1 font-mono-num text-xs font-bold m3-text-muted">
                      {formatTime(waqtTimes[w], lang)}
                    </span>
                  </div>
                );
              })}
            </div>
          </article>
        </div>
      </section>
    </div>
  );
}
