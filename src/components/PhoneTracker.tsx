import { AnimatePresence, motion } from 'framer-motion';
import { Check, Clock3, Flame, RotateCcw, X } from 'lucide-react';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import type { TranslationPack } from '../lib/i18n';
import { haptics } from '../lib/audio';
import {
  WAQT_ORDER,
  formatDateKey,
  formatNumber,
  getWaqtLabel,
  gregorianToHijri,
  isWaqtEnded,
  isWaqtStarted,
} from '../lib/prayerEngine';
import type {
  DailyPrayerSchedule,
  LanguageId,
  PrayerLog,
  PrayerStatus,
  WaqtId,
} from '../lib/types';
import { M3_FAST_SPRING, buildScallopPath } from './ExpressiveShapes';

interface PhoneTrackerProps {
  now: Date;
  schedule: DailyPrayerSchedule;
  log: PrayerLog;
  trackingStartDate: string;
  lang: LanguageId;
  t: TranslationPack;
  onSetStatus: (dateKey: string, waqt: WaqtId, status: PrayerStatus) => void;
  onClearStatus: (dateKey: string, waqt: WaqtId) => void;
}

export function PhoneTracker({
  now,
  schedule,
  log,
  trackingStartDate,
  lang,
  t,
  onSetStatus,
  onClearStatus,
}: PhoneTrackerProps) {
  const [days, setDays] = useState<7 | 30>(7);
  const [sheetDateKey, setSheetDateKey] = useState<string | null>(null);
  const longPressTimerRef = useRef<number | null>(null);
  const didLongPressRef = useRef(false);

  const getEffective = useCallback(
    (dateKey: string, waqt: WaqtId, isToday: boolean): PrayerStatus | null => {
      if (isToday && !isWaqtStarted(waqt, now, schedule)) return null;
      const val = log[dateKey]?.[waqt];
      if (val === 'in_time' || val === 'qaza' || val === 'missed') return val;
      if (val === 'blank') return null;
      if (dateKey < trackingStartDate) return null;
      if (isToday && !isWaqtEnded(waqt, now, schedule)) return null;
      return 'missed';
    },
    [log, trackingStartDate, now, schedule]
  );

  const cancelLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const makePressHandlers = (dateKey: string, waqt: WaqtId, isToday: boolean) => ({
    onPointerDown: () => {
      didLongPressRef.current = false;
      cancelLongPress();
      longPressTimerRef.current = window.setTimeout(() => {
        didLongPressRef.current = true;
        onClearStatus(dateKey, waqt);
      }, 450);
    },
    onPointerUp: cancelLongPress,
    onPointerLeave: cancelLongPress,
    onPointerCancel: cancelLongPress,
    onContextMenu: (e: React.MouseEvent) => {
      e.preventDefault();
      cancelLongPress();
      onClearStatus(dateKey, waqt);
    },
    onClick: () => {
      if (didLongPressRef.current) {
        didLongPressRef.current = false;
        return;
      }
      cycle(dateKey, waqt, isToday);
    },
  });

  const dayList = useMemo(() => {
    const arr: { key: string; label: string; isToday: boolean }[] = [];
    for (let i = days - 1; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      arr.push({
        key: formatDateKey(d),
        label: `${t.days[d.getDay()].slice(0, 2)} ${formatNumber(d.getDate(), lang)}`,
        isToday: i === 0,
      });
    }
    return arr;
  }, [days, now, t.days, lang]);

  const stats = useMemo(() => {
    let inTime = 0;
    let qaza = 0;
    let missed = 0;
    dayList.forEach(({ key, isToday }) => {
      WAQT_ORDER.forEach((w) => {
        const eff = getEffective(key, w, isToday);
        if (eff === 'in_time') inTime++;
        else if (eff === 'qaza') qaza++;
        else if (eff === 'missed') missed++;
      });
    });
    const rawTotal = inTime + qaza + missed;
    const total = Math.max(1, rawTotal);
    const rate = rawTotal === 0 ? 0 : Math.round((inTime / rawTotal) * 100);

    let streak = 0;
    const todayKey = formatDateKey(now);
    const todayHasMissed = WAQT_ORDER.some((w) => getEffective(todayKey, w, true) === 'missed');
    if (!todayHasMissed) {
      for (let i = 0; i < 60; i++) {
        const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
        const row = log[formatDateKey(d)] || {};
        const ok = WAQT_ORDER.every((w) => row[w] === 'in_time' || row[w] === 'qaza');
        if (ok) streak++;
        else if (i > 0) break;
      }
    }

    return { inTime, qaza, missed, total, rate, streak };
  }, [dayList, log, now, getEffective]);

  const isMilestone = stats.streak >= 7 && (stats.streak % 7 === 0 || stats.streak >= 30);
  const prevStreakRef = useRef(stats.streak);
  useEffect(() => {
    if (
      stats.streak > prevStreakRef.current &&
      (stats.streak === 7 || stats.streak === 14 || stats.streak === 21 || stats.streak === 30)
    ) {
      haptics.confirm();
    }
    prevStreakRef.current = stats.streak;
  }, [stats.streak]);

  const scallop = useMemo(
    () => buildScallopPath(50, 50, 47, isMilestone ? 40 : 42, isMilestone ? 12 : 9),
    [isMilestone]
  );

  const cycle = (dateKey: string, waqt: WaqtId, isToday: boolean) => {
    const effective = getEffective(dateKey, waqt, isToday);
    const next: PrayerStatus =
      effective === null ? 'in_time' : effective === 'in_time' ? 'qaza' : effective === 'qaza' ? 'missed' : 'in_time';
    onSetStatus(dateKey, waqt, next);
  };

  return (
    <div className="space-y-4 pb-6">
      <div className="flex items-center justify-between gap-2 pt-1">
        <h1 className="font-display text-2xl font-extrabold">{t.tracker.title}</h1>
        <div className="inline-flex gap-[3px]">
          {([7, 30] as const).map((d, idx) => {
            const active = days === d;
            return (
              <motion.button
                key={d}
                type="button"
                whileTap={{ scale: 0.92 }}
                animate={{
                  borderTopLeftRadius: active || idx === 0 ? 20 : 6,
                  borderBottomLeftRadius: active || idx === 0 ? 20 : 6,
                  borderTopRightRadius: active || idx === 1 ? 20 : 6,
                  borderBottomRightRadius: active || idx === 1 ? 20 : 6,
                }}
                transition={M3_FAST_SPRING}
                onClick={() => {
                  if (days !== d) {
                    haptics.segment();
                    setDays(d);
                  } else {
                    haptics.tick();
                  }
                }}
                className="h-8 px-3 text-[11px] font-bold cursor-pointer whitespace-nowrap"
                style={{
                  backgroundColor: active ? 'var(--m3-primary)' : 'var(--m3-surface-container-high)',
                  color: active ? 'var(--m3-on-primary)' : 'var(--m3-on-surface)',
                }}
              >
                {d === 7 ? t.tracker.last7Days : t.tracker.last30Days}
              </motion.button>
            );
          })}
        </div>
      </div>

      {/* Expressive Scalloped Streak + Green On-Time Completion Ring */}
      <div className="grid grid-cols-2 gap-3">
        <div className="rounded-[32px] p-4 m3-primary-container-block flex flex-col items-center justify-center text-center">
          <motion.div
            animate={isMilestone ? { scale: [1, 1.07, 1] } : { scale: 1 }}
            transition={M3_FAST_SPRING}
            className="relative flex h-20 w-20 items-center justify-center"
          >
            <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full m3-spin-slow">
              <path d={scallop} fill="var(--m3-primary)" />
            </svg>
            <div className="relative z-10 flex flex-col items-center" style={{ color: 'var(--m3-on-primary)' }}>
              <Flame className="h-4 w-4" />
              <span className="font-display text-xl font-extrabold leading-none">
                {formatNumber(stats.streak, lang)}
              </span>
            </div>
          </motion.div>
          <p className="mt-2 text-[11px] font-bold opacity-85">
            {isMilestone
              ? lang === 'bn'
                ? 'দারুণ ধারাবাহিকতা!'
                : 'Milestone streak!'
              : `${t.tracker.streak} (${t.tracker.days})`}
          </p>
        </div>

        <div
          className="rounded-[32px] p-4 flex flex-col items-center justify-center text-center"
          style={{
            backgroundColor: 'var(--status-in-time-container)',
            color: 'var(--status-in-time-on-container)',
          }}
        >
          <div className="relative flex h-20 w-20 items-center justify-center">
            <svg viewBox="0 0 100 100" className="h-full w-full -rotate-90">
              <circle
                cx="50"
                cy="50"
                r="40"
                fill="none"
                stroke="currentColor"
                strokeOpacity="0.16"
                strokeWidth="9"
              />
              <motion.circle
                cx="50"
                cy="50"
                r="40"
                fill="none"
                stroke="var(--status-in-time)"
                strokeWidth="9"
                strokeLinecap="round"
                strokeDasharray={251.2}
                animate={{ strokeDashoffset: 251.2 * (1 - stats.rate / 100) }}
                transition={M3_FAST_SPRING}
              />
            </svg>
            <span className="absolute font-display text-lg font-extrabold tabular-nums">
              {formatNumber(stats.rate, lang)}%
            </span>
          </div>
          <p className="mt-2 text-[11px] font-bold opacity-90">{t.tracker.onTimeRate}</p>
        </div>
      </div>

      {/* Green / Yellow / Red Stacked Distribution Bar */}
      <div className="rounded-[26px] p-4 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between text-[11px] font-bold">
          <span style={{ color: 'var(--status-in-time)' }}>
            {t.statuses.in_time} {formatNumber(stats.inTime, lang)}
          </span>
          <span style={{ color: 'var(--status-qaza)' }}>
            {t.statuses.qaza} {formatNumber(stats.qaza, lang)}
          </span>
          <span style={{ color: 'var(--status-missed)' }}>
            {t.statuses.missed} {formatNumber(stats.missed, lang)}
          </span>
        </div>
        <div className="flex h-3.5 w-full gap-1 overflow-hidden rounded-full bg-black/10 dark:bg-white/10">
          <motion.div
            layout
            style={{
              width: `${(stats.inTime / stats.total) * 100}%`,
              backgroundColor: 'var(--status-in-time)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            style={{
              width: `${(stats.qaza / stats.total) * 100}%`,
              backgroundColor: 'var(--status-qaza)',
            }}
            className="h-full rounded-full"
          />
          <motion.div
            layout
            style={{
              width: `${(stats.missed / stats.total) * 100}%`,
              backgroundColor: 'var(--status-missed)',
            }}
            className="h-full rounded-full"
          />
        </div>
        <p className="text-[11px] m3-text-muted">{t.tracker.autoMissedNote}</p>
      </div>

      {/* Today's Expressive Connected Waqt Rail */}
      <div className="rounded-[28px] p-3.5 m3-tonal-high space-y-2.5">
        <div className="flex items-center justify-between px-1">
          <span className="font-display text-xs font-extrabold">
            {lang === 'bn' ? 'আজকের ৫ ওয়াক্ত' : "Today's Prayers"}
          </span>
          <span className="text-[10px] font-semibold m3-text-muted">
            {t.tracker.modifyAnytime}
          </span>
        </div>
        <div className="grid grid-cols-5 gap-1.5">
          {WAQT_ORDER.map((w, idx) => {
            const eff = getEffective(schedule.dateKey, w, true);
            const locked = !isWaqtStarted(w, now, schedule);
            const isFirst = idx === 0;
            const isLast = idx === WAQT_ORDER.length - 1;
            return (
              <motion.button
                key={w}
                type="button"
                whileTap={{ scale: locked ? 1 : 0.9 }}
                {...makePressHandlers(schedule.dateKey, w, true)}
                aria-disabled={locked}
                className={`flex flex-col items-center justify-center gap-1.5 py-2.5 px-1 select-none ${
                  locked ? 'opacity-45 cursor-not-allowed' : 'cursor-pointer'
                }`}
                style={{
                  borderTopLeftRadius: isFirst ? 20 : 10,
                  borderBottomLeftRadius: isFirst ? 20 : 10,
                  borderTopRightRadius: isLast ? 20 : 10,
                  borderBottomRightRadius: isLast ? 20 : 10,
                  backgroundColor:
                    eff === 'in_time'
                      ? 'var(--status-in-time-container)'
                      : eff === 'qaza'
                        ? 'var(--status-qaza-container)'
                        : eff === 'missed'
                          ? 'var(--status-missed-container)'
                          : 'var(--m3-surface)',
                  color:
                    eff === 'in_time'
                      ? 'var(--status-in-time-on-container)'
                      : eff === 'qaza'
                        ? 'var(--status-qaza-on-container)'
                        : eff === 'missed'
                          ? 'var(--status-missed-on-container)'
                          : 'var(--m3-on-surface)',
                }}
              >
                <span className="font-display text-[10px] font-bold leading-none">
                  {getWaqtLabel(w, schedule.isFriday, t.waqts, t.jumma).slice(0, 3)}
                </span>
                <span
                  className="flex h-6 w-6 items-center justify-center"
                  style={{
                    borderRadius: eff === 'in_time' ? '999px' : eff === 'qaza' ? '8px' : '5px',
                    backgroundColor:
                      eff === 'in_time'
                        ? 'var(--status-in-time)'
                        : eff === 'qaza'
                          ? 'var(--status-qaza)'
                          : eff === 'missed'
                            ? 'var(--status-missed)'
                            : 'var(--m3-surface-container-highest)',
                    color:
                      eff === 'in_time'
                        ? 'var(--status-in-time-fg)'
                        : eff === 'qaza'
                          ? 'var(--status-qaza-fg)'
                          : eff === 'missed'
                            ? 'var(--status-missed-fg)'
                            : 'var(--m3-on-surface-variant)',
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
      </div>

      {/* Editable Green / Yellow / Red History Matrix */}
      <div className="rounded-[28px] p-3.5 m3-tonal-low space-y-1.5">
        <div className="grid grid-cols-[54px_repeat(5,1fr)] gap-1.5 px-1 text-[10px] font-bold m3-text-muted text-center pb-1">
          <span className="text-left pl-1">{lang === 'bn' ? 'দিন' : 'Day'}</span>
          {WAQT_ORDER.map((w) => (
            <span key={w}>{t.waqts[w].slice(0, 3)}</span>
          ))}
        </div>

        {[...dayList].reverse().map(({ key, label, isToday }) => {
          return (
            <div
              key={key}
              className="grid grid-cols-[54px_repeat(5,1fr)] items-center gap-1.5 rounded-2xl px-1 py-1"
              style={
                isToday
                  ? { backgroundColor: 'color-mix(in srgb, var(--m3-primary-container) 55%, transparent)' }
                  : undefined
              }
            >
              <motion.button
                type="button"
                whileTap={{ scale: 0.9 }}
                onClick={() => {
                  haptics.segment();
                  setSheetDateKey(key);
                }}
                className={`font-mono-num text-[11px] text-left pl-1 py-1 rounded-lg cursor-pointer ${
                  isToday ? 'font-extrabold m3-text-primary' : 'font-semibold m3-text-muted'
                }`}
              >
                {label}
              </motion.button>
              {WAQT_ORDER.map((w) => {
                const eff = getEffective(key, w, isToday);
                const locked = isToday && !isWaqtStarted(w, now, schedule);
                return (
                  <motion.button
                    key={w}
                    type="button"
                    whileTap={{ scale: locked ? 1 : 0.85 }}
                    {...makePressHandlers(key, w, isToday)}
                    aria-disabled={locked}
                    aria-label={`${label} ${t.waqts[w]}`}
                    className={`h-8 w-full flex items-center justify-center select-none ${
                      locked ? 'opacity-40 cursor-not-allowed' : 'cursor-pointer'
                    }`}
                    style={{
                      borderRadius: eff === 'in_time' ? '999px' : eff === 'qaza' ? '10px' : eff === 'missed' ? '6px' : '8px',
                      backgroundColor:
                        eff === 'in_time'
                          ? 'var(--status-in-time)'
                          : eff === 'qaza'
                            ? 'var(--status-qaza)'
                            : eff === 'missed'
                              ? 'var(--status-missed)'
                              : 'var(--m3-surface-container)',
                      color:
                        eff === 'in_time'
                          ? 'var(--status-in-time-fg)'
                          : eff === 'qaza'
                            ? 'var(--status-qaza-fg)'
                            : eff === 'missed'
                              ? 'var(--status-missed-fg)'
                              : 'var(--m3-on-surface-variant)',
                    }}
                  >
                    {eff === 'in_time' ? (
                      <Check className="h-3.5 w-3.5 stroke-[3]" />
                    ) : eff === 'qaza' ? (
                      <Clock3 className="h-3 w-3 stroke-[2.8]" />
                    ) : eff === 'missed' ? (
                      <X className="h-3.5 w-3.5 stroke-[3]" />
                    ) : (
                      <span className="h-1.5 w-1.5 rounded-full bg-current opacity-40" />
                    )}
                  </motion.button>
                );
              })}
            </div>
          );
        })}
      </div>

      {/* Expressive Day Detail Bottom Sheet (portaled inside Pixel 8a screen frame) */}
      {(() => {
        const sheetContent = (
          <AnimatePresence>
            {sheetDateKey ? (() => {
              const [yy, mm, dd] = sheetDateKey.split('-').map(Number);
              const dateObj = new Date(yy, (mm || 1) - 1, dd || 1);
              const isToday = sheetDateKey === schedule.dateKey;
              const isFriday = dateObj.getDay() === 5;
              const hijri = gregorianToHijri(dateObj);
              const gregFull = `${t.days[dateObj.getDay()]}, ${formatNumber(dateObj.getDate(), lang)} ${t.months[dateObj.getMonth()]} ${formatNumber(dateObj.getFullYear(), lang)}`;
              const hijriFull = `${formatNumber(hijri.day, lang)} ${t.hijriMonths[hijri.monthIndex]} ${formatNumber(hijri.year, lang)}`;
              return (
                <motion.div
                  key="tracker-sheet-backdrop"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                  exit={{ opacity: 0 }}
                  onClick={() => setSheetDateKey(null)}
                  className="pointer-events-auto absolute inset-0 z-40 flex items-end justify-center bg-black/50 p-2 pb-4"
                >
                  <motion.div
                    initial={{ y: 80, opacity: 0 }}
                    animate={{ y: 0, opacity: 1 }}
                    exit={{ y: 80, opacity: 0 }}
                    transition={M3_FAST_SPRING}
                    onClick={(e) => e.stopPropagation()}
                    className="w-full max-w-[360px] rounded-[30px] p-4 m3-tonal-high shadow-2xl space-y-2.5 max-h-[82%] overflow-y-auto no-scrollbar"
                  >
                    <div className="mx-auto h-1 w-10 rounded-full bg-current opacity-20" />
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-display text-base font-extrabold leading-tight">{gregFull}</p>
                        <p className="text-[11px] m3-text-muted">{hijriFull}</p>
                      </div>
                      <button
                        type="button"
                        onClick={() => setSheetDateKey(null)}
                        className="flex h-7 w-7 items-center justify-center rounded-full m3-tonal-low cursor-pointer"
                        aria-label="Close"
                      >
                        <X className="h-3.5 w-3.5" />
                      </button>
                    </div>

                    <div className="space-y-2">
                      {WAQT_ORDER.map((w) => {
                        const eff = getEffective(sheetDateKey, w, isToday);
                        const explicit = log[sheetDateKey]?.[w];
                        const locked = isToday && !isWaqtStarted(w, now, schedule);
                        return (
                          <div key={w} className="rounded-[20px] p-2.5 m3-tonal-low space-y-2">
                            <div className="flex items-center justify-between">
                              <span className="font-display text-xs font-extrabold">
                                {getWaqtLabel(w, isFriday, t.waqts, t.jumma)}
                              </span>
                              {!locked && eff !== null ? (
                                <button
                                  type="button"
                                  onClick={() => {
                                    haptics.tick();
                                    onClearStatus(sheetDateKey, w);
                                  }}
                                  className="inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[10px] font-semibold m3-text-muted cursor-pointer"
                                >
                                  <RotateCcw className="h-3 w-3" />
                                  {lang === 'bn' ? 'খালি' : 'Blank'}
                                </button>
                              ) : null}
                            </div>

                            {locked ? (
                              <p className="text-[10px] m3-text-muted">
                                {lang === 'bn' ? 'ওয়াক্ত এখনও শুরু হয়নি' : 'Not started yet'}
                              </p>
                            ) : (
                              <div className="flex gap-[3px]">
                                {(['in_time', 'qaza', 'missed'] as PrayerStatus[]).map((st, idx) => {
                                  const selected = explicit === st || (explicit === undefined && eff === st);
                                  return (
                                    <motion.button
                                      key={st}
                                      type="button"
                                      whileTap={{ scale: 0.92 }}
                                      animate={{
                                        borderTopLeftRadius: selected || idx === 0 ? 18 : 6,
                                        borderBottomLeftRadius: selected || idx === 0 ? 18 : 6,
                                        borderTopRightRadius: selected || idx === 2 ? 18 : 6,
                                        borderBottomRightRadius: selected || idx === 2 ? 18 : 6,
                                      }}
                                      transition={M3_FAST_SPRING}
                                      onClick={() => {
                                        haptics.forStatus(st);
                                        onSetStatus(sheetDateKey, w, st);
                                      }}
                                      className="h-8 flex-1 text-[10px] font-bold cursor-pointer"
                                      style={
                                        selected
                                          ? {
                                              backgroundColor: `var(--status-${st.replace('_', '-')})`,
                                              color: `var(--status-${st.replace('_', '-')}-fg)`,
                                            }
                                          : {
                                              backgroundColor: `var(--status-${st.replace('_', '-')}-container)`,
                                              color: `var(--status-${st.replace('_', '-')}-on-container)`,
                                            }
                                      }
                                    >
                                      {t.statuses[st]}
                                    </motion.button>
                                  );
                                })}
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  </motion.div>
                </motion.div>
              );
            })() : null}
          </AnimatePresence>
        );
        const target = typeof document !== 'undefined' ? document.getElementById('pixel-screen-overlay') : null;
        return target ? createPortal(sheetContent, target) : sheetContent;
      })()}
    </div>
  );
}
