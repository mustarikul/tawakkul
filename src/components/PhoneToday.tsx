import { AnimatePresence, motion } from 'framer-motion';
import {
  CheckCircle2,
  Clock3,
  MapPin,
  MoonStar,
  Sun,
  Sunrise,
  Sunset,
  XCircle,
} from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import type { TranslationPack } from '../lib/i18n';
import { haptics } from '../lib/audio';
import {
  WAQT_ORDER,
  formatNumber,
  formatTime,
  getSolarArcPosition,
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
  UserSettings,
  WaqtId,
} from '../lib/types';
import { CelestialSunArcDial, M3_FAST_SPRING, M3_SPATIAL_SPRING } from './ExpressiveShapes';

interface PhoneTodayProps {
  now: Date;
  schedule: DailyPrayerSchedule;
  current: CurrentWaqtInfo;
  settings: UserSettings;
  log: PrayerLog;
  isDark: boolean;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
  onClearStatus: (dateKey: string, waqt: WaqtId) => void;
  onOpenSettings: () => void;
}

const STATUS_ICONS = {
  in_time: CheckCircle2,
  qaza: Clock3,
  missed: XCircle,
};

function getStatusColors(status: PrayerStatus) {
  if (status === 'in_time') {
    return {
      solidBg: 'var(--status-in-time)',
      solidFg: 'var(--status-in-time-fg)',
      softBg: 'var(--status-in-time-container)',
      softFg: 'var(--status-in-time-on-container)',
    };
  }
  if (status === 'qaza') {
    return {
      solidBg: 'var(--status-qaza)',
      solidFg: 'var(--status-qaza-fg)',
      softBg: 'var(--status-qaza-container)',
      softFg: 'var(--status-qaza-on-container)',
    };
  }
  return {
    solidBg: 'var(--status-missed)',
    solidFg: 'var(--status-missed-fg)',
    softBg: 'var(--status-missed-container)',
    softFg: 'var(--status-missed-on-container)',
  };
}

export function PhoneToday({
  now,
  schedule,
  current,
  settings,
  log,
  isDark,
  t,
  onSetStatus,
  onClearStatus,
  onOpenSettings,
}: PhoneTodayProps) {
  const lang: LanguageId = settings.language;
  const todayLog = log[schedule.dateKey] || {};
  const [expandedWaqt, setExpandedWaqt] = useState<WaqtId | null>(current.activeWaqt);

  const solar = useMemo(() => getSolarArcPosition(now, schedule), [now, schedule]);
  const allFiveInTime = WAQT_ORDER.every((w) => todayLog[w] === 'in_time');
  const prevAllFiveRef = useRef(allFiveInTime);
  useEffect(() => {
    if (allFiveInTime && !prevAllFiveRef.current) haptics.confirm();
    prevAllFiveRef.current = allFiveInTime;
  }, [allFiveInTime]);

  const gregorianStr = `${t.days[now.getDay()].slice(0, 3)}, ${formatNumber(now.getDate(), lang)} ${t.months[now.getMonth()].slice(0, 3)}`;
  const hijriStr = `${formatNumber(schedule.hijri.day, lang)} ${t.hijriMonths[schedule.hijri.monthIndex]} ${formatNumber(schedule.hijri.year, lang)}`;

  const waqtTimes: Record<WaqtId, Date> = {
    fajr: schedule.fajr,
    dhuhr: schedule.dhuhr,
    asr: schedule.asr,
    maghrib: schedule.maghrib,
    isha: schedule.isha,
  };

  const getEffective = (waqt: WaqtId): PrayerStatus | null => {
    if (!isWaqtStarted(waqt, now, schedule)) return null;
    const v = todayLog[waqt];
    if (v === 'in_time' || v === 'qaza' || v === 'missed') return v;
    if (v === 'blank') return null;
    if (isWaqtEnded(waqt, now, schedule)) return 'missed';
    return null;
  };

  return (
    <div className="space-y-4 pb-6">
      {/* Expressive Header Row */}
      <div className="flex items-start justify-between gap-2 pt-1">
        <div className="min-w-0">
          <h1 className="font-display text-2xl font-extrabold leading-tight truncate">
            {gregorianStr}
          </h1>
          <p className="text-xs font-medium m3-text-muted truncate">{hijriStr}</p>
        </div>

        <button
          type="button"
          onClick={() => {
            haptics.press();
            onOpenSettings();
          }}
          className="inline-flex h-9 max-w-[145px] items-center gap-1 rounded-full px-3 text-xs font-semibold m3-tonal-high cursor-pointer shrink-0 active:scale-95 transition-transform"
        >
          <MapPin className="h-3.5 w-3.5 m3-text-primary shrink-0" />
          <span className="truncate">{settings.selectedCity.name}</span>
        </button>
      </div>

      {/* Signature Hero: Morphing Celestial Sun-Arc Dial + Spec-Accurate Wavy Ring */}
      <CelestialSunArcDial
        current={current}
        solar={solar}
        isFriday={schedule.isFriday}
        isDark={isDark}
        allFiveInTime={allFiveInTime}
        lang={lang}
        t={t}
        onQuickLog={() => {
          if (current.prohibited || current.isNafl) {
            haptics.tick();
            return;
          }
          const cur = todayLog[current.activeWaqt];
          const next: PrayerStatus = cur === 'in_time' ? 'qaza' : cur === 'qaza' ? 'missed' : 'in_time';
          onSetStatus(schedule.dateKey, current.activeWaqt, next);
        }}
      />

      {/* Sculptural Alternating Key-Time Tiles */}
      <div className="grid grid-cols-2 gap-2.5">
        <motion.div
          whileTap={{ scale: 0.96 }}
          className="rounded-t-[34px] rounded-b-[16px] p-3.5 m3-secondary-container-block flex items-center justify-between"
        >
          <div>
            <p className="text-[11px] font-medium opacity-80">{t.extras.sunrise}</p>
            <p className="font-display text-base font-extrabold tabular-nums">
              {formatTime(schedule.sunrise, lang)}
            </p>
          </div>
          <Sunrise className="h-5 w-5 opacity-85 shrink-0" />
        </motion.div>

        <motion.div
          whileTap={{ scale: 0.96 }}
          className="rounded-t-[16px] rounded-b-[34px] p-3.5 m3-tertiary-container-block flex items-center justify-between"
        >
          <div>
            <p className="text-[11px] font-medium opacity-80">{t.extras.sunset}</p>
            <p className="font-display text-base font-extrabold tabular-nums">
              {formatTime(schedule.maghrib, lang)}
            </p>
          </div>
          <Sunset className="h-5 w-5 opacity-85 shrink-0" />
        </motion.div>

        <motion.div
          whileTap={{ scale: 0.96 }}
          className="rounded-[28px] p-3.5 m3-tonal-high flex items-center justify-between"
        >
          <div>
            <p className="text-[11px] font-medium m3-text-muted">{t.extras.sahri}</p>
            <p className="font-display text-base font-extrabold tabular-nums">
              {formatTime(schedule.sahriEnd, lang)}
            </p>
          </div>
          <MoonStar className="h-5 w-5 m3-text-primary shrink-0" />
        </motion.div>

        <motion.div
          whileTap={{ scale: 0.96 }}
          className="rounded-full px-4 py-3.5 m3-tonal-high flex items-center justify-between"
        >
          <div>
            <p className="text-[11px] font-medium m3-text-muted">{t.extras.iftar}</p>
            <p className="font-display text-base font-extrabold tabular-nums">
              {formatTime(schedule.iftar, lang)}
            </p>
          </div>
          <Sun className="h-5 w-5 m3-text-primary shrink-0" />
        </motion.div>
      </div>

      {/* Grouped Material 3 Expressive Waqt Stack with Green / Yellow / Red Status Accents */}
      <div className="space-y-1">
        {WAQT_ORDER.map((waqt, idx) => {
          const isFirst = idx === 0;
          const isLast = idx === WAQT_ORDER.length - 1;
          const isCurrent = !current.isNafl && !current.prohibited && waqt === current.activeWaqt;
          const started = isWaqtStarted(waqt, now, schedule);
          const isExpanded = expandedWaqt === waqt;
          const status = getEffective(waqt);
          const StatusIcon = status ? STATUS_ICONS[status] : Clock3;
          const colors = status ? getStatusColors(status) : null;

          const topR = isExpanded || isFirst ? 26 : 10;
          const bottomR = isExpanded || isLast ? 26 : 10;

          return (
            <motion.div
              key={waqt}
              layout
              animate={{
                borderTopLeftRadius: topR,
                borderTopRightRadius: topR,
                borderBottomLeftRadius: bottomR,
                borderBottomRightRadius: bottomR,
              }}
              transition={M3_SPATIAL_SPRING}
              className="overflow-hidden"
              style={
                isCurrent
                  ? {
                      backgroundColor: 'var(--m3-primary-container)',
                      color: 'var(--m3-on-primary-container)',
                    }
                  : {
                      backgroundColor: 'var(--m3-surface-container-high)',
                      color: 'var(--m3-on-surface)',
                    }
              }
            >
              <motion.button
                type="button"
                whileTap={{ scale: 0.98 }}
                transition={M3_FAST_SPRING}
                onClick={() => {
                  haptics.segment();
                  setExpandedWaqt(isExpanded ? null : waqt);
                }}
                className="flex w-full items-center justify-between gap-2 px-4 py-3.5 text-left cursor-pointer"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <motion.span
                    animate={{ borderRadius: isCurrent || isExpanded ? 18 : 12 }}
                    transition={M3_FAST_SPRING}
                    className="flex h-9 w-9 items-center justify-center font-display text-sm font-extrabold shrink-0"
                    style={{
                      backgroundColor: isCurrent
                        ? 'var(--m3-primary)'
                        : 'var(--m3-surface-container-low)',
                      color: isCurrent ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
                    }}
                  >
                    {getWaqtLabel(waqt, schedule.isFriday, t.waqts, t.jumma).slice(0, 1)}
                  </motion.span>
                  <div className="min-w-0">
                    <p className="font-display text-sm font-bold leading-tight truncate">
                      {getWaqtLabel(waqt, schedule.isFriday, t.waqts, t.jumma)}
                    </p>
                    <p
                      className="text-[11px] font-semibold truncate"
                      style={{ color: colors ? colors.solidBg : undefined, opacity: colors ? 1 : 0.72 }}
                    >
                      {status
                        ? t.statuses[status]
                        : waqt === 'dhuhr' && schedule.isFriday
                          ? t.jummaNote
                          : isCurrent
                            ? t.statuses.active
                            : t.statuses.upcoming}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-2.5 shrink-0">
                  <span className="font-mono-num text-xs font-bold">
                    {formatTime(waqtTimes[waqt], lang)}
                  </span>
                  <StatusIcon
                    className="h-4.5 w-4.5 shrink-0"
                    style={{
                      color: colors ? colors.solidBg : undefined,
                      opacity: colors ? 1 : 0.35,
                    }}
                  />
                </div>
              </motion.button>

              <AnimatePresence initial={false}>
                {isExpanded ? (
                  <motion.div
                    initial={{ opacity: 0, height: 0 }}
                    animate={{ opacity: 1, height: 'auto' }}
                    exit={{ opacity: 0, height: 0 }}
                    transition={M3_FAST_SPRING}
                    className="overflow-hidden"
                  >
                    {!started ? (
                      <div className="flex items-center gap-2 px-4 pb-3.5 text-xs font-semibold opacity-70">
                        <Clock3 className="h-3.5 w-3.5 shrink-0" />
                        <span className="font-mono-num">
                          {t.startsAt} {formatTime(waqtTimes[waqt], lang)}
                        </span>
                      </div>
                    ) : (
                      <div className="grid grid-cols-3 gap-1.5 px-3.5 pb-3.5">
                        {(['in_time', 'qaza', 'missed'] as PrayerStatus[]).map((st) => {
                          const selected = todayLog[waqt] === st;
                          const Icon = STATUS_ICONS[st];
                          const c = getStatusColors(st);
                          return (
                            <motion.button
                              key={st}
                              type="button"
                              whileTap={{ scale: 0.92 }}
                              animate={{ borderRadius: selected ? 14 : 999 }}
                              transition={M3_FAST_SPRING}
                              onClick={() => onSetStatus(schedule.dateKey, waqt, st)}
                              onContextMenu={(e) => {
                                e.preventDefault();
                                onClearStatus(schedule.dateKey, waqt);
                              }}
                              className="flex h-10 items-center justify-center gap-1 px-2 text-[11px] font-bold cursor-pointer whitespace-nowrap"
                              style={
                                selected
                                  ? { backgroundColor: c.solidBg, color: c.solidFg }
                                  : { backgroundColor: c.softBg, color: c.softFg }
                              }
                            >
                              <Icon className="h-3.5 w-3.5 shrink-0" />
                              <span>{t.statuses[st]}</span>
                            </motion.button>
                          );
                        })}
                      </div>
                    )}
                  </motion.div>
                ) : null}
              </AnimatePresence>
            </motion.div>
          );
        })}
      </div>
    </div>
  );
}
