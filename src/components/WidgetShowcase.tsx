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
    if (!isWaqtStarted(w, now, schedule)) return null;
    const v = todayLog[w];
    if (v === 'in_time' || v === 'qaza' || v === 'missed') return v;
    if (v === 'blank') return null;
    if (isWaqtEnded(w, now, schedule)) return 'missed';
    return null;
  };

  const isProhibited = Boolean(current.prohibited);
  const isNafl = current.isNafl && !isProhibited;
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

        {/* Remaining 3 Sculptural Widgets */}
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-12 items-stretch">
          {/* 2. Countdown Expressive Block (4x2) */}
          <article className="lg:col-span-6 rounded-[34px] p-5 m3-primary-container-block flex flex-col justify-between gap-3">
            <div className="flex items-start justify-between">
              <div>
                <p className="font-display text-xl font-extrabold leading-none">
                  {activePeriodTitle}
                </p>
                <p className="mt-1 text-[11px] font-semibold opacity-75">
                  {isNafl ? `${t.naflNote} · ` : ''}
                  {t.hero.endsAt} {formatTime(current.windowEnd, lang)}
                </p>
              </div>
              <span className="font-mono-num text-xs font-bold opacity-80">
                {formatNumber(Math.round(current.progress * 100), lang)}%
              </span>
            </div>

            <p className="font-display text-3xl xl:text-4xl font-extrabold leading-none tabular-nums">
              {formatDurationHMS(current.remainingMs, lang)}
            </p>

            <WavyLinearBar progress={current.progress} height={22} />

            <div className="flex items-center justify-between text-[11px] font-bold opacity-80">
              <span>{t.extras.sunrise} {formatTime(schedule.sunrise, lang)}</span>
              <span>{t.extras.iftar} {formatTime(schedule.iftar, lang)}</span>
            </div>
          </article>

          {/* 3. Sculptural Scallop Qibla + Adaptive Icon Pair */}
          <article className="lg:col-span-6 flex flex-col gap-3.5">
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
          <article className="lg:col-span-12 rounded-[34px] p-4 m3-tonal-highest grid grid-cols-1 lg:grid-cols-12 gap-3 items-stretch">
            <div
              className="lg:col-span-5 rounded-t-[32px] rounded-b-[18px] p-5 flex flex-col justify-between"
              style={{ backgroundColor: 'var(--m3-primary)', color: 'var(--m3-on-primary)' }}
            >
              <span className="text-[11px] font-bold opacity-85">
                {isProhibited
                  ? t.hero.prohibitedTitle.split(' ')[0]
                  : isNafl
                    ? t.naflNote
                    : t.statuses.active}
              </span>
              <div>
                <p className="font-display text-2xl font-extrabold leading-tight">
                  {activePeriodTitle}
                </p>
                <p className="font-mono-num text-sm font-bold opacity-90">
                  {isProhibited || isNafl
                    ? `${t.hero.endsAt} ${formatTime(current.windowEnd, lang)}`
                    : formatTime(waqtTimes[current.activeWaqt], lang)}
                </p>
              </div>
            </div>

            <div className="lg:col-span-7 grid grid-cols-2 gap-2">
              {otherWaqts.map((w) => {
                const eff = getEff(w);
                const bs = statusBadgeStyle(eff);
                return (
                  <div
                    key={w}
                    className="flex flex-col justify-between rounded-[22px] p-3 m3-tonal-low"
                  >
                    <div className="flex items-center justify-between gap-1">
                      <span className="font-display text-xs font-bold">
                        {getWaqtLabel(w, schedule.isFriday, t.waqts, t.jumma)}
                      </span>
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
