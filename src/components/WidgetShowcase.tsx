import { motion } from 'framer-motion';
import {
  Ban,
  Check,
  Clock3,
  Moon,
  Sparkles,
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
  getWaqtLabel,
  isWaqtEnded,
  isWaqtStarted,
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
  const scallopMedallion = useMemo(() => buildScallopPath(50, 50, 48.5, 43.5, 12), []);

  const waqtTimes: Record<WaqtId, Date> = {
    fajr: schedule.fajr,
    dhuhr: schedule.dhuhr,
    asr: schedule.asr,
    maghrib: schedule.maghrib,
    isha: schedule.isha,
  };

  const getEff = (w: WaqtId): PrayerStatus | null => {
    if (!isWaqtStarted(w, now, schedule)) return null;
    const v = todayLog[w];
    if (v === 'in_time' || v === 'qaza' || v === 'missed') return v;
    if (v === 'blank') return null;
    if (isWaqtEnded(w, now, schedule)) return 'missed';
    return null;
  };

  const isProhibited = Boolean(current.prohibited);
  const isNafl = current.isNafl && !isProhibited;
  const isDayFard = !isProhibited && !isNafl && (current.activeWaqt === 'dhuhr' || current.activeWaqt === 'asr');
  const activePeriodTitle = isProhibited
    ? current.prohibited === 'sunrise'
      ? `${t.extras.sunrise} (${t.hero.prohibitedTitle.split(' ')[0]})`
      : current.prohibited === 'zawal'
        ? `${t.extras.zawal} (${t.hero.prohibitedTitle.split(' ')[0]})`
        : `${t.extras.sunset} (${t.hero.prohibitedTitle.split(' ')[0]})`
    : isNafl
      ? t.nafl
      : getWaqtLabel(current.activeWaqt, schedule.isFriday, t.waqts, t.jumma);

  const selectedStarted = isWaqtStarted(widgetSelectedWaqt, now, schedule);
  const selectedWaqtStatus = getEff(widgetSelectedWaqt);
  const formatCompactTime = (d: Date) => {
    const h = d.getHours();
    const m = d.getMinutes().toString().padStart(2, '0');
    const h12 = h % 12 === 0 ? 12 : h % 12;
    const suffix = lang === 'bn' ? (h < 12 ? ' সকাল' : ' বি') : h < 12 ? 'a' : 'p';
    return `${formatNumber(h12, lang)}:${formatNumber(m, lang)}${suffix}`;
  };
  const pct = Math.max(3, Math.min(100, Math.round(current.progress * 100)));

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
                ? `${activePeriodTitle} · Deep Burgundy`
                : `${activePeriodTitle} · ${settings.colorSource === 'prayer_time' ? 'Prayer' : settings.colorSource === 'custom' ? settings.customPalette.replace('_', ' ') : 'System'}`}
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

        {/* 1. Expressive Material 3 Quick Waqt Tracker (4x2) */}
        <article className="space-y-2">
          <p className="text-[11px] font-bold m3-text-muted px-1">
            {t.widgets.quickTracker}
          </p>
          <div className="rounded-[34px] p-4 sm:p-5 m3-tonal-highest space-y-3.5">
            {/* Header row: Selected Waqt + Daily Completion Fraction */}
            <div className="flex items-center justify-between gap-3 px-0.5">
              <div className="flex items-center gap-2.5 min-w-0">
                <span
                  className="flex h-9 w-9 shrink-0 items-center justify-center font-display text-sm font-extrabold"
                  style={{
                    borderRadius:
                      selectedWaqtStatus === 'in_time'
                        ? '999px'
                        : selectedWaqtStatus === 'qaza'
                          ? '12px'
                          : selectedWaqtStatus === 'missed'
                            ? '8px'
                            : '999px',
                    backgroundColor: selectedWaqtStatus
                      ? statusBadgeStyle(selectedWaqtStatus).bg
                      : 'var(--m3-primary-container)',
                    color: selectedWaqtStatus
                      ? statusBadgeStyle(selectedWaqtStatus).fg
                      : 'var(--m3-on-primary-container)',
                  }}
                >
                  {selectedWaqtStatus === 'in_time' ? (
                    <Check className="h-4.5 w-4.5 stroke-[2.8]" />
                  ) : selectedWaqtStatus === 'qaza' ? (
                    <Clock3 className="h-4.5 w-4.5 stroke-[2.6]" />
                  ) : selectedWaqtStatus === 'missed' ? (
                    <X className="h-4.5 w-4.5 stroke-[2.8]" />
                  ) : (
                    getWaqtLabel(widgetSelectedWaqt, schedule.isFriday, t.waqts, t.jumma).slice(0, 1)
                  )}
                </span>
                <div className="min-w-0">
                  <p className="font-display text-base font-extrabold leading-tight truncate">
                    {getWaqtLabel(widgetSelectedWaqt, schedule.isFriday, t.waqts, t.jumma)}
                  </p>
                  <p className="font-mono-num text-[11px] font-semibold m3-text-muted truncate">
                    {formatTime(waqtTimes[widgetSelectedWaqt], lang)} ·{' '}
                    {!selectedStarted
                      ? lang === 'bn'
                        ? 'এখনও শুরু হয়নি'
                        : 'Starts later'
                      : selectedWaqtStatus
                        ? t.statuses[selectedWaqtStatus]
                        : t.statuses.unmarked}
                  </p>
                </div>
              </div>

              <div
                className="inline-flex h-8 shrink-0 items-center rounded-full px-3 font-mono-num text-xs font-extrabold"
                style={{
                  backgroundColor: 'var(--m3-surface)',
                  color: 'var(--m3-on-surface)',
                }}
              >
                {formatNumber(
                  WAQT_ORDER.filter((w) => {
                    const e = getEff(w);
                    return e === 'in_time' || e === 'qaza';
                  }).length,
                  lang
                )}
                /{formatNumber(5, lang)}
              </div>
            </div>

            {/* 5 Connected Expressive Waqt Selector Tiles */}
            <div className="grid grid-cols-5 gap-1.5">
              {WAQT_ORDER.map((w, idx) => {
                const eff = getEff(w);
                const bs = statusBadgeStyle(eff);
                const isSelected = w === widgetSelectedWaqt;
                const isFirst = idx === 0;
                const isLast = idx === WAQT_ORDER.length - 1;
                const outerLeft = isFirst ? 22 : 10;
                const outerRight = isLast ? 22 : 10;
                return (
                  <motion.button
                    key={w}
                    type="button"
                    whileTap={{ scale: 0.93 }}
                    animate={{
                      borderTopLeftRadius: isSelected ? 18 : outerLeft,
                      borderBottomLeftRadius: isSelected ? 18 : outerLeft,
                      borderTopRightRadius: isSelected ? 18 : outerRight,
                      borderBottomRightRadius: isSelected ? 18 : outerRight,
                    }}
                    transition={M3_SPATIAL_SPRING}
                    onClick={() => setWidgetSelectedWaqt(w)}
                    className="flex flex-col items-center justify-center gap-1.5 py-2.5 px-1 cursor-pointer"
                    style={{
                      backgroundColor: isSelected
                        ? 'var(--m3-primary-container)'
                        : 'var(--m3-surface-container-low)',
                      color: isSelected
                        ? 'var(--m3-on-primary-container)'
                        : 'var(--m3-on-surface)',
                    }}
                  >
                    <span className="font-display text-[11px] font-bold leading-none truncate max-w-full">
                      {getWaqtLabel(w, schedule.isFriday, t.waqts, t.jumma).slice(0, 3)}
                    </span>
                    <span
                      className="flex h-6 w-6 items-center justify-center text-[10px] font-extrabold transition-all"
                      style={{
                        borderRadius:
                          eff === 'in_time' ? '999px' : eff === 'qaza' ? '8px' : eff === 'missed' ? '5px' : '999px',
                        backgroundColor: eff ? bs.bg : 'var(--m3-surface-container-highest)',
                        color: eff ? bs.fg : 'var(--m3-on-surface-variant)',
                      }}
                    >
                      {eff === 'in_time' ? (
                        <Check className="h-3.5 w-3.5 stroke-[3]" />
                      ) : eff === 'qaza' ? (
                        <Clock3 className="h-3 w-3 stroke-[2.8]" />
                      ) : eff === 'missed' ? (
                        <X className="h-3.5 w-3.5 stroke-[3]" />
                      ) : (
                        <span className="h-1.5 w-1.5 rounded-full bg-current opacity-50" />
                      )}
                    </span>
                  </motion.button>
                );
              })}
            </div>

            {/* Material 3 Expressive Connected Morphing Action Group */}
            <div className="flex items-center gap-1.5">
              {([
                {
                  id: 'in_time' as const,
                  label: t.statuses.in_time,
                  icon: Check,
                  solidBg: 'var(--status-in-time)',
                  solidFg: 'var(--status-in-time-fg)',
                  softBg: 'var(--status-in-time-container)',
                  softFg: 'var(--status-in-time-on-container)',
                },
                {
                  id: 'qaza' as const,
                  label: t.statuses.qaza,
                  icon: Clock3,
                  solidBg: 'var(--status-qaza)',
                  solidFg: 'var(--status-qaza-fg)',
                  softBg: 'var(--status-qaza-container)',
                  softFg: 'var(--status-qaza-on-container)',
                },
                {
                  id: 'missed' as const,
                  label: t.statuses.missed,
                  icon: X,
                  solidBg: 'var(--status-missed)',
                  solidFg: 'var(--status-missed-fg)',
                  softBg: 'var(--status-missed-container)',
                  softFg: 'var(--status-missed-on-container)',
                },
              ]).map((act, idx) => {
                const Icon = act.icon;
                const active = selectedWaqtStatus === act.id;
                const isFirst = idx === 0;
                const isLast = idx === 2;
                return (
                  <motion.button
                    key={act.id}
                    type="button"
                    layout
                    disabled={!selectedStarted}
                    whileTap={{ scale: selectedStarted ? 0.94 : 1 }}
                    animate={{
                      flex: active ? 1.4 : 1,
                      borderTopLeftRadius: active ? 999 : isFirst ? 20 : 8,
                      borderBottomLeftRadius: active ? 999 : isFirst ? 20 : 8,
                      borderTopRightRadius: active ? 999 : isLast ? 20 : 8,
                      borderBottomRightRadius: active ? 999 : isLast ? 20 : 8,
                    }}
                    transition={M3_SPATIAL_SPRING}
                    onClick={() => onSetStatus(schedule.dateKey, widgetSelectedWaqt, act.id)}
                    className={`flex h-11 items-center justify-center gap-1.5 px-2.5 text-xs font-extrabold whitespace-nowrap ${
                      selectedStarted ? 'cursor-pointer' : 'opacity-40 cursor-not-allowed'
                    }`}
                    style={{
                      backgroundColor: active ? act.solidBg : act.softBg,
                      color: active ? act.solidFg : act.softFg,
                    }}
                  >
                    <Icon className="h-4 w-4 shrink-0 stroke-[2.7]" />
                    <span className="truncate">{act.label}</span>
                  </motion.button>
                );
              })}
            </div>
          </div>
        </article>

        {/* Reimagined Compact Secondary Widgets */}
        <div className="space-y-4">
          {/* 2. Reimagined Live Waqt Strip (4x1) */}
          <article className="space-y-2">
            <p className="text-[11px] font-bold m3-text-muted px-1">
              {lang === 'bn' ? 'লাইভ ওয়াক্ত স্ট্রিপ (৪×১)' : 'Live Waqt Strip (4×1)'}
            </p>
            <div className="rounded-full px-3.5 py-2.5 m3-primary-container-block flex items-center gap-3">
              <span
                className="flex h-11 w-11 shrink-0 items-center justify-center"
                style={{
                  borderRadius: isProhibited ? '12px' : isNafl ? '15px' : '999px',
                  backgroundColor: 'var(--m3-primary)',
                  color: 'var(--m3-on-primary)',
                }}
              >
                {isProhibited ? (
                  <Ban className="h-5 w-5 stroke-[2.4]" />
                ) : isNafl ? (
                  <Sparkles className="h-5 w-5 stroke-[2.3]" />
                ) : isDayFard ? (
                  <Sun className="h-5 w-5 stroke-[2.3]" />
                ) : (
                  <Moon className="h-5 w-5 stroke-[2.3]" />
                )}
              </span>

              <div className="min-w-0 flex-1">
                <p className="font-display text-lg font-extrabold leading-tight truncate">
                  {activePeriodTitle}
                </p>
                <p className="font-mono-num text-[11px] font-semibold opacity-80 truncate">
                  {t.hero.endsAt} {formatTime(current.windowEnd, lang)} · {formatNumber(pct, lang)}%
                </p>
              </div>

              <div className="flex flex-col items-end gap-1.5 shrink-0 w-28 sm:w-32">
                <p className="font-display text-lg sm:text-xl font-extrabold leading-none tabular-nums">
                  {formatDurationHMS(current.remainingMs, lang)}
                </p>
                {/* Clean non-distorted capsule progress bar with end pip */}
                <div className="relative h-2 w-full flex items-center">
                  <div
                    className="h-full rounded-full transition-all duration-300"
                    style={{
                      width: `${pct}%`,
                      backgroundColor: 'var(--m3-primary)',
                    }}
                  />
                  {pct < 94 ? (
                    <div
                      className="h-full flex-1 rounded-full ml-1"
                      style={{ backgroundColor: 'color-mix(in srgb, var(--m3-on-primary-container) 22%, transparent)' }}
                    />
                  ) : null}
                  {pct < 92 ? (
                    <span
                      className="absolute right-0.5 h-1.5 w-1.5 rounded-full"
                      style={{ backgroundColor: 'var(--m3-primary)' }}
                    />
                  ) : null}
                </div>
              </div>
            </div>
          </article>

          {/* 3. Reimagined Daily Timetable Dock (4x1) */}
          <article className="space-y-2">
            <p className="text-[11px] font-bold m3-text-muted px-1">
              {lang === 'bn' ? 'দৈনিক সময়সূচি ডক (৪×১)' : 'Daily Timetable Dock (4×1)'}
            </p>
            <div className="rounded-[28px] p-2.5 sm:p-3 m3-tonal-highest space-y-2">
              <div className="flex items-center justify-between px-1.5">
                <span className="font-mono-num text-[11px] font-bold m3-text-muted">
                  {formatNumber(schedule.hijri.day, lang)} {t.hijriMonths[schedule.hijri.monthIndex].slice(0, 6)}{' '}
                  {formatNumber(schedule.hijri.year, lang)}
                </span>
                <span
                  className="rounded-full px-2 py-0.5 text-[9px] font-extrabold tracking-wider uppercase"
                  style={
                    isProhibited
                      ? { backgroundColor: 'var(--status-missed-container)', color: 'var(--status-missed-on-container)' }
                      : isNafl
                        ? { backgroundColor: 'var(--m3-secondary-container)', color: 'var(--m3-on-secondary-container)' }
                        : schedule.isFriday
                          ? { backgroundColor: 'var(--m3-primary-container)', color: 'var(--m3-on-primary-container)' }
                          : { backgroundColor: 'var(--m3-surface)', color: 'var(--m3-on-surface-variant)' }
                  }
                >
                  {isProhibited
                    ? lang === 'bn'
                      ? 'নিষিদ্ধ'
                      : 'Prohibited'
                    : isNafl
                      ? lang === 'bn'
                        ? 'নফল'
                        : 'Nafl'
                      : schedule.isFriday
                        ? lang === 'bn'
                          ? 'জুম্মা'
                          : 'Jumma'
                        : settings.selectedCity.name}
                </span>
              </div>

              <div className="grid grid-cols-5 gap-1.5">
                {WAQT_ORDER.map((w) => {
                  const isCurrent = !isNafl && !isProhibited && w === current.activeWaqt;
                  const eff = getEff(w);
                  const bs = statusBadgeStyle(eff);
                  const shortName =
                    w === 'dhuhr' && schedule.isFriday
                      ? t.jumma
                      : w === 'maghrib'
                        ? lang === 'bn'
                          ? 'মাগরিব'
                          : 'Magh'
                        : getWaqtLabel(w, schedule.isFriday, t.waqts, t.jumma);
                  return (
                    <div
                      key={w}
                      className="rounded-[16px] py-2 px-1 flex flex-col items-center justify-center gap-0.5"
                      style={{
                        backgroundColor: isCurrent ? 'var(--m3-primary)' : 'var(--m3-surface-container-low)',
                        color: isCurrent ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
                      }}
                    >
                      <span className="font-display text-[11px] font-extrabold leading-tight truncate max-w-full">
                        {shortName}
                      </span>
                      <span
                        className="font-mono-num text-[11px] font-extrabold leading-tight"
                        style={{ opacity: isCurrent ? 0.9 : 0.72 }}
                      >
                        {formatCompactTime(waqtTimes[w])}
                      </span>
                      <span
                        className="mt-0.5 h-1.5 w-1.5 rounded-full"
                        style={{
                          backgroundColor: eff
                            ? bs.bg
                            : isCurrent
                              ? 'color-mix(in srgb, var(--m3-on-primary) 48%, transparent)'
                              : 'color-mix(in srgb, var(--m3-on-surface-variant) 24%, transparent)',
                        }}
                      />
                    </div>
                  );
                })}
              </div>
            </div>
          </article>

          {/* 4. Reimagined Qibla Compass Medallion (2x2) + Adaptive Icon Trio */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-12 items-center">
            <article className="sm:col-span-5 flex flex-col items-start gap-2">
              <p className="text-[11px] font-bold m3-text-muted px-1">
                {lang === 'bn' ? 'কিবলা কম্পাস (২×২)' : 'Qibla Compass (2×2)'}
              </p>
              <div className="relative h-40 w-40 shrink-0 mx-auto sm:mx-0">
                <svg viewBox="0 0 100 100" className="h-full w-full">
                  <path d={scallopMedallion} fill="var(--m3-tertiary-container)" />
                  <circle
                    cx="50"
                    cy="50"
                    r="34.5"
                    fill="none"
                    stroke="var(--m3-on-tertiary-container)"
                    strokeOpacity="0.24"
                    strokeWidth="0.9"
                  />
                  {Array.from({ length: 24 }).map((_, i) => {
                    if (i === 0) return null;
                    const rad = ((i * 15 - 90) * Math.PI) / 180;
                    const isCard = i % 6 === 0;
                    const r2 = 34.5;
                    const r1 = isCard ? 30.2 : 32.3;
                    return (
                      <line
                        key={i}
                        x1={50 + Math.cos(rad) * r1}
                        y1={50 + Math.sin(rad) * r1}
                        x2={50 + Math.cos(rad) * r2}
                        y2={50 + Math.sin(rad) * r2}
                        stroke="var(--m3-on-tertiary-container)"
                        strokeOpacity="0.28"
                        strokeWidth={isCard ? 1.2 : 0.7}
                        strokeLinecap="round"
                      />
                    );
                  })}
                  {/* North pip */}
                  <circle cx="50" cy="15.5" r="2.2" fill="var(--status-missed)" />
                  {/* Exact bearing Qibla pointer orbiting the dial ring */}
                  <g transform={`rotate(${qibla.bearing} 50 50)`}>
                    <path d="M50 9.5 L55.2 21.5 L50 18.8 L44.8 21.5 Z" fill="var(--m3-tertiary)" />
                  </g>
                </svg>
                <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
                  <span
                    className="font-display text-3xl font-extrabold leading-none tabular-nums -mt-2"
                    style={{ color: 'var(--m3-on-tertiary-container)' }}
                  >
                    {formatNumber(Math.round(qibla.bearing), lang)}°
                  </span>
                  <span
                    className="mt-2 rounded-full px-2.5 py-0.5 text-[9px] font-extrabold tracking-wider uppercase max-w-[92px] truncate"
                    style={{
                      backgroundColor: 'color-mix(in srgb, var(--m3-on-tertiary-container) 14%, transparent)',
                      color: 'var(--m3-on-tertiary-container)',
                    }}
                  >
                    {settings.selectedCity.name}
                  </span>
                </div>
              </div>
            </article>

            {/* Adaptive & Monochrome Mosque Arch Icon Trio */}
            <article className="sm:col-span-7 rounded-[28px] p-4 m3-tonal-highest flex items-center justify-between gap-2">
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
            </article>
          </div>
        </div>
      </section>
    </div>
  );
}
