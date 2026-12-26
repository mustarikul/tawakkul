import type {
  CalculationMethodId,
  CityPreset,
  CurrentWaqtInfo,
  DailyPrayerSchedule,
  MadhabId,
  PrayerPhase,
  ProhibitedReason,
  WaqtId,
} from './types';

export const WAQT_ORDER: WaqtId[] = ['fajr', 'dhuhr', 'asr', 'maghrib', 'isha'];

export const KAABA_LAT = 21.422487;
export const KAABA_LNG = 39.826206;

export interface MethodParams {
  id: CalculationMethodId;
  label: string;
  region: string;
  fajrAngle: number;
  ishaAngle?: number;
  ishaMinutes?: number;
  maghribMinutes?: number;
}

export const CALCULATION_METHODS: MethodParams[] = [
  { id: 'Karachi', label: 'University of Islamic Sciences, Karachi', region: 'South Asia / Bangladesh', fajrAngle: 18, ishaAngle: 18 },
  { id: 'MWL', label: 'Muslim World League', region: 'Global / Europe', fajrAngle: 18, ishaAngle: 17 },
  { id: 'ISNA', label: 'Islamic Society of North America', region: 'North America', fajrAngle: 15, ishaAngle: 15 },
  { id: 'Makkah', label: 'Umm al-Qura University, Makkah', region: 'Arabian Peninsula', fajrAngle: 18.5, ishaMinutes: 90 },
  { id: 'Egypt', label: 'Egyptian General Authority of Survey', region: 'Africa / Middle East', fajrAngle: 19.5, ishaAngle: 17.5 },
  { id: 'Singapore', label: 'Majlis Ugama Islam Singapura', region: 'Southeast Asia', fajrAngle: 20, ishaAngle: 18 },
  { id: 'Turkey', label: 'Diyanet İşleri Başkanlığı', region: 'Türkiye', fajrAngle: 18, ishaAngle: 17 },
  { id: 'Tehran', label: 'Institute of Geophysics, Tehran', region: 'Iran', fajrAngle: 17.7, ishaAngle: 14 },
  { id: 'Jafari', label: 'Shia Ithna-Ashari (Jafari)', region: 'Global', fajrAngle: 16, ishaAngle: 14 },
];

export const CITY_PRESETS: CityPreset[] = [
  { id: 'dhaka', name: 'Dhaka', country: 'Bangladesh', lat: 23.8103, lng: 90.4125, tzOffset: 6 },
  { id: 'chattogram', name: 'Chattogram', country: 'Bangladesh', lat: 22.3569, lng: 91.7832, tzOffset: 6 },
  { id: 'sylhet', name: 'Sylhet', country: 'Bangladesh', lat: 24.8949, lng: 91.8687, tzOffset: 6 },
  { id: 'rajshahi', name: 'Rajshahi', country: 'Bangladesh', lat: 24.3745, lng: 88.6042, tzOffset: 6 },
  { id: 'makkah', name: 'Makkah', country: 'Saudi Arabia', lat: 21.3891, lng: 39.8579, tzOffset: 3 },
  { id: 'madinah', name: 'Madinah', country: 'Saudi Arabia', lat: 24.5247, lng: 39.5692, tzOffset: 3 },
  { id: 'london', name: 'London', country: 'United Kingdom', lat: 51.5072, lng: -0.1276, tzOffset: 0 },
  { id: 'new_york', name: 'New York', country: 'United States', lat: 40.7128, lng: -74.006, tzOffset: -5 },
  { id: 'istanbul', name: 'Istanbul', country: 'Türkiye', lat: 41.0082, lng: 28.9784, tzOffset: 3 },
  { id: 'kuala_lumpur', name: 'Kuala Lumpur', country: 'Malaysia', lat: 3.139, lng: 101.6869, tzOffset: 8 },
  { id: 'tokyo', name: 'Tokyo', country: 'Japan', lat: 35.6762, lng: 139.6503, tzOffset: 9 },
  { id: 'dubai', name: 'Dubai', country: 'UAE', lat: 25.2048, lng: 55.2708, tzOffset: 4 },
];

const D2R = Math.PI / 180;
const R2D = 180 / Math.PI;

function fixAngle(a: number): number {
  return a - 360 * Math.floor(a / 360);
}

function fixHour(h: number): number {
  return h - 24 * Math.floor(h / 24);
}

function julianDay(year: number, month: number, day: number): number {
  let y = year;
  let m = month;
  if (m <= 2) {
    y -= 1;
    m += 12;
  }
  const A = Math.floor(y / 100);
  const B = 2 - A + Math.floor(A / 4);
  return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + B - 1524.5;
}

function sunPosition(jd: number): { declination: number; equation: number } {
  const D = jd - 2451545.0;
  const g = fixAngle(357.529 + 0.98560028 * D);
  const q = fixAngle(280.459 + 0.98564736 * D);
  const L = fixAngle(q + 1.915 * Math.sin(g * D2R) + 0.02 * Math.sin(2 * g * D2R));
  const e = 23.439 - 0.00000036 * D;
  const RA =
    Math.atan2(Math.cos(e * D2R) * Math.sin(L * D2R), Math.cos(L * D2R)) * R2D / 15;
  const eqt = q / 15 - fixHour(RA);
  const decl = Math.asin(Math.sin(e * D2R) * Math.sin(L * D2R)) * R2D;
  return { declination: decl, equation: eqt };
}

function midDay(jd: number, timeFraction: number): number {
  const eqt = sunPosition(jd + timeFraction).equation;
  return fixHour(12 - eqt);
}

function sunAngleTime(
  jd: number,
  lat: number,
  angle: number,
  timeFraction: number,
  ccw: boolean
): number {
  const decl = sunPosition(jd + timeFraction).declination;
  const noon = midDay(jd, timeFraction);
  const cosVal =
    (-Math.sin(angle * D2R) - Math.sin(decl * D2R) * Math.sin(lat * D2R)) /
    (Math.cos(decl * D2R) * Math.cos(lat * D2R));
  const clamped = Math.max(-1, Math.min(1, cosVal));
  const t = (Math.acos(clamped) * R2D) / 15;
  return noon + (ccw ? -t : t);
}

function asrTime(jd: number, lat: number, factor: number, timeFraction: number): number {
  const decl = sunPosition(jd + timeFraction).declination;
  const angle = -Math.atan(1 / (factor + Math.tan(Math.abs(lat - decl) * D2R))) * R2D;
  return sunAngleTime(jd, lat, angle, timeFraction, false);
}

export function formatDateKey(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function hoursToLocalDate(baseDate: Date, hours: number): Date {
  const d = new Date(baseDate.getFullYear(), baseDate.getMonth(), baseDate.getDate(), 0, 0, 0, 0);
  const totalMinutes = Math.round(fixHour(hours) * 60);
  d.setMinutes(totalMinutes);
  return d;
}

export function gregorianToHijri(date: Date): { day: number; monthIndex: number; year: number } {
  const day = date.getDate();
  const month = date.getMonth() + 1;
  const year = date.getFullYear();

  let m = month;
  let y = year;
  if (m < 3) {
    y -= 1;
    m += 12;
  }
  const a = Math.floor(y / 100);
  let b = 2 - a + Math.floor(a / 4);
  if (y < 1583) b = 0;
  const jd = Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524;

  const iyear = 10631 / 30;
  const epochastro = 1948084;
  const shift1 = 8.01 / 60;

  let z = jd - epochastro;
  const cyc = Math.floor(z / 10631);
  z -= 10631 * cyc;
  const j = Math.floor((z - shift1) / iyear);
  const iy = 30 * cyc + j;
  z -= Math.floor(j * iyear + shift1);
  let im = Math.floor((z + 28.5001) / 29.5);
  if (im === 13) im = 12;
  const id = Math.floor(z - Math.floor(29.5001 * im - 29));

  return {
    day: Math.max(1, Math.min(30, id)),
    monthIndex: Math.max(0, Math.min(11, im - 1)),
    year: iy,
  };
}

export function calculateDailySchedule(
  date: Date,
  city: CityPreset,
  methodId: CalculationMethodId,
  madhab: MadhabId
): DailyPrayerSchedule {
  const method = CALCULATION_METHODS.find((m) => m.id === methodId) || CALCULATION_METHODS[0];
  const jdBase = julianDay(date.getFullYear(), date.getMonth() + 1, date.getDate()) - city.lng / (15 * 24);
  const tzDiff = city.tzOffset - city.lng / 15;
  const asrFactor = madhab === 'hanafi' ? 2 : 1;

  // Two-iteration refinement for accurate solar times
  let fajrH = sunAngleTime(jdBase, city.lat, method.fajrAngle, 5 / 24, true) + tzDiff;
  let sunriseH = sunAngleTime(jdBase, city.lat, 0.833, 6 / 24, true) + tzDiff;
  let dhuhrH = midDay(jdBase, 12 / 24) + tzDiff;
  let asrH = asrTime(jdBase, city.lat, asrFactor, 13 / 24) + tzDiff;
  let sunsetH = sunAngleTime(jdBase, city.lat, 0.833, 18 / 24, false) + tzDiff;
  let ishaH = method.ishaAngle
    ? sunAngleTime(jdBase, city.lat, method.ishaAngle, 18 / 24, false) + tzDiff
    : sunsetH + (method.ishaMinutes || 90) / 60;

  // Second pass
  fajrH = sunAngleTime(jdBase, city.lat, method.fajrAngle, fixHour(fajrH - tzDiff) / 24, true) + tzDiff;
  sunriseH = sunAngleTime(jdBase, city.lat, 0.833, fixHour(sunriseH - tzDiff) / 24, true) + tzDiff;
  dhuhrH = midDay(jdBase, fixHour(dhuhrH - tzDiff) / 24) + tzDiff;
  asrH = asrTime(jdBase, city.lat, asrFactor, fixHour(asrH - tzDiff) / 24) + tzDiff;
  sunsetH = sunAngleTime(jdBase, city.lat, 0.833, fixHour(sunsetH - tzDiff) / 24, false) + tzDiff;
  ishaH = method.ishaAngle
    ? sunAngleTime(jdBase, city.lat, method.ishaAngle, fixHour(ishaH - tzDiff) / 24, false) + tzDiff
    : sunsetH + (method.ishaMinutes || 90) / 60;

  const fajr = hoursToLocalDate(date, fajrH);
  const sunrise = hoursToLocalDate(date, sunriseH);
  const solarNoon = hoursToLocalDate(date, dhuhrH);
  // Zawal prohibited window: 10 minutes before solar noon until Dhuhr begins (+1 min buffer)
  const zawalStart = new Date(solarNoon.getTime() - 10 * 60_000);
  const dhuhr = new Date(solarNoon.getTime() + 2 * 60_000);
  const asr = hoursToLocalDate(date, asrH);
  const maghrib = hoursToLocalDate(date, sunsetH + 1 / 60);
  const sunsetStart = new Date(maghrib.getTime() - 15 * 60_000);
  const isha = hoursToLocalDate(date, ishaH);

  const nextDay = new Date(date.getFullYear(), date.getMonth(), date.getDate() + 1);
  const jdNext = julianDay(nextDay.getFullYear(), nextDay.getMonth() + 1, nextDay.getDate()) - city.lng / (15 * 24);
  const nextFajrH = sunAngleTime(jdNext, city.lat, method.fajrAngle, 5 / 24, true) + tzDiff;
  const nextFajr = hoursToLocalDate(nextDay, nextFajrH);

  return {
    dateKey: formatDateKey(date),
    fajr,
    sunrise,
    zawalStart,
    dhuhr,
    asr,
    sunsetStart,
    maghrib,
    isha,
    sahriEnd: new Date(fajr.getTime()),
    iftar: new Date(maghrib.getTime()),
    nextFajr,
    hijri: gregorianToHijri(date),
    isFriday: date.getDay() === 5,
  };
}

export function getWaqtLabel(
  waqt: WaqtId,
  isFriday: boolean,
  waqts: Record<WaqtId, string>,
  jummaLabel: string
): string {
  if (waqt === 'dhuhr' && isFriday) return jummaLabel;
  return waqts[waqt];
}

export function getCurrentWaqtInfo(
  now: Date,
  schedule: DailyPrayerSchedule,
  forceProhibited = false
): CurrentWaqtInfo {
  const t = now.getTime();
  const fajr = schedule.fajr.getTime();
  const sunrise = schedule.sunrise.getTime();
  const sunriseEnd = sunrise + 15 * 60_000;
  const zawalStart = schedule.zawalStart.getTime();
  const dhuhr = schedule.dhuhr.getTime();
  const asr = schedule.asr.getTime();
  const sunsetStart = schedule.sunsetStart.getTime();
  const maghrib = schedule.maghrib.getTime();
  const isha = schedule.isha.getTime();
  const nextFajr = schedule.nextFajr.getTime();

  let prohibited: ProhibitedReason = null;
  let prohibitedEndsAt: Date | null = null;

  if (t >= sunrise && t < sunriseEnd) {
    prohibited = 'sunrise';
    prohibitedEndsAt = new Date(sunriseEnd);
  } else if (t >= zawalStart && t < dhuhr) {
    prohibited = 'zawal';
    prohibitedEndsAt = new Date(dhuhr);
  } else if (t >= sunsetStart && t < maghrib) {
    prohibited = 'sunset';
    prohibitedEndsAt = new Date(maghrib);
  }

  if (forceProhibited && !prohibited) {
    prohibited = 'zawal';
    prohibitedEndsAt = new Date(t + 7 * 60_000);
  }

  let activeWaqt: WaqtId = 'isha';
  let phase: PrayerPhase = 'night';
  let windowStart = schedule.isha;
  let windowEnd = schedule.nextFajr;
  let nextWaqt: WaqtId = 'fajr';
  let nextWaqtStart = schedule.nextFajr;
  let isNafl = false;

  if (prohibited === 'sunrise') {
    activeWaqt = 'dhuhr';
    phase = 'sunrise';
    windowStart = schedule.sunrise;
    windowEnd = new Date(sunriseEnd);
    nextWaqt = 'dhuhr';
    nextWaqtStart = schedule.dhuhr;
  } else if (prohibited === 'zawal') {
    activeWaqt = 'dhuhr';
    phase = 'dhuhr';
    windowStart = forceProhibited && !(t >= zawalStart && t < dhuhr) ? new Date(t - 3 * 60_000) : schedule.zawalStart;
    windowEnd = prohibitedEndsAt || schedule.dhuhr;
    nextWaqt = 'dhuhr';
    nextWaqtStart = schedule.dhuhr;
  } else if (prohibited === 'sunset') {
    activeWaqt = 'maghrib';
    phase = 'asr';
    windowStart = schedule.sunsetStart;
    windowEnd = schedule.maghrib;
    nextWaqt = 'maghrib';
    nextWaqtStart = schedule.maghrib;
  } else if (t >= fajr && t < sunrise) {
    activeWaqt = 'fajr';
    phase = 'fajr';
    windowStart = schedule.fajr;
    windowEnd = schedule.sunrise;
    nextWaqt = 'dhuhr';
    nextWaqtStart = schedule.dhuhr;
  } else if (t >= sunriseEnd && t < zawalStart) {
    // After Fajr ends and sunrise prohibited window passes, the period until Zawal/Dhuhr is Nafl (Ishraq & Duha)
    isNafl = true;
    activeWaqt = 'dhuhr';
    phase = 'sunrise';
    windowStart = new Date(sunriseEnd);
    windowEnd = schedule.zawalStart;
    nextWaqt = 'dhuhr';
    nextWaqtStart = schedule.dhuhr;
  } else if (t >= dhuhr && t < asr) {
    activeWaqt = 'dhuhr';
    phase = 'dhuhr';
    windowStart = schedule.dhuhr;
    windowEnd = schedule.asr;
    nextWaqt = 'asr';
    nextWaqtStart = schedule.asr;
  } else if (t >= asr && t < sunsetStart) {
    activeWaqt = 'asr';
    phase = 'asr';
    windowStart = schedule.asr;
    windowEnd = schedule.sunsetStart;
    nextWaqt = 'maghrib';
    nextWaqtStart = schedule.maghrib;
  } else if (t >= maghrib && t < isha) {
    activeWaqt = 'maghrib';
    phase = 'maghrib';
    windowStart = schedule.maghrib;
    windowEnd = schedule.isha;
    nextWaqt = 'isha';
    nextWaqtStart = schedule.isha;
  } else if (t >= isha) {
    activeWaqt = 'isha';
    phase = 'isha';
    windowStart = schedule.isha;
    windowEnd = schedule.nextFajr;
    nextWaqt = 'fajr';
    nextWaqtStart = schedule.nextFajr;
  } else {
    // Between midnight and Fajr — still Isha window from previous night
    const prevIsha = new Date(schedule.isha.getTime() - 24 * 60 * 60_000);
    activeWaqt = 'isha';
    phase = 'night';
    windowStart = prevIsha;
    windowEnd = schedule.fajr;
    nextWaqt = 'fajr';
    nextWaqtStart = schedule.fajr;
  }

  const totalMs = Math.max(1, windowEnd.getTime() - windowStart.getTime());
  const elapsedMs = Math.max(0, Math.min(totalMs, t - windowStart.getTime()));
  const remainingMs = Math.max(0, windowEnd.getTime() - t);
  const progress = Math.max(0, Math.min(1, elapsedMs / totalMs));

  return {
    activeWaqt,
    phase,
    windowStart,
    windowEnd,
    remainingMs,
    elapsedMs,
    progress,
    nextWaqt,
    nextWaqtStart,
    prohibited,
    prohibitedEndsAt,
    isNafl,
  };
}

export function isWaqtStarted(waqt: WaqtId, now: Date, schedule: DailyPrayerSchedule): boolean {
  const t = now.getTime();
  switch (waqt) {
    case 'fajr':
      return t >= schedule.fajr.getTime();
    case 'dhuhr':
      return t >= schedule.dhuhr.getTime();
    case 'asr':
      return t >= schedule.asr.getTime();
    case 'maghrib':
      return t >= schedule.maghrib.getTime();
    case 'isha':
      return t >= schedule.isha.getTime();
  }
}

export function isWaqtEnded(waqt: WaqtId, now: Date, schedule: DailyPrayerSchedule): boolean {
  const t = now.getTime();
  switch (waqt) {
    case 'fajr':
      return t >= schedule.sunrise.getTime();
    case 'dhuhr':
      return t >= schedule.asr.getTime();
    case 'asr':
      return t >= schedule.maghrib.getTime();
    case 'maghrib':
      return t >= schedule.isha.getTime();
    case 'isha':
      return t >= schedule.nextFajr.getTime();
  }
}

export function calculateQibla(lat: number, lng: number): { bearing: number; distanceKm: number } {
  const phi1 = lat * D2R;
  const phi2 = KAABA_LAT * D2R;
  const dLambda = (KAABA_LNG - lng) * D2R;

  const y = Math.sin(dLambda);
  const x = Math.cos(phi1) * Math.tan(phi2) - Math.sin(phi1) * Math.cos(dLambda);
  const bearing = fixAngle(Math.atan2(y, x) * R2D);

  // Haversine distance
  const R = 6371;
  const dPhi = (KAABA_LAT - lat) * D2R;
  const a =
    Math.sin(dPhi / 2) ** 2 +
    Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) ** 2;
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  const distanceKm = Math.round(R * c);

  return { bearing, distanceKm };
}

export function formatTime(date: Date, lang: 'en' | 'bn' = 'en'): string {
  const h24 = date.getHours();
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  const m = String(date.getMinutes()).padStart(2, '0');
  const suffix = lang === 'bn' ? (h24 < 12 ? 'পূর্বাহ্ণ' : 'অপরাহ্ণ') : h24 < 12 ? 'AM' : 'PM';
  const raw = `${h12}:${m}`;
  return lang === 'bn' ? `${toBanglaDigits(raw)} ${suffix}` : `${raw} ${suffix}`;
}

export function formatDurationHMS(ms: number, lang: 'en' | 'bn' = 'en'): string {
  const totalSec = Math.max(0, Math.floor(ms / 1000));
  const h = String(Math.floor(totalSec / 3600)).padStart(2, '0');
  const m = String(Math.floor((totalSec % 3600) / 60)).padStart(2, '0');
  const s = String(totalSec % 60).padStart(2, '0');
  const raw = `${h}:${m}:${s}`;
  return lang === 'bn' ? toBanglaDigits(raw) : raw;
}

const BN_DIGITS = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'];

export function toBanglaDigits(input: string | number): string {
  return String(input).replace(/\d/g, (d) => BN_DIGITS[Number(d)]);
}

export function formatNumber(input: string | number, lang: 'en' | 'bn'): string {
  return lang === 'bn' ? toBanglaDigits(input) : String(input);
}

/**
 * Returns a Date inside the chosen prayer window or prohibited period so users
 * can preview every Time-of-Prayer palette and the Deep Burgundy override live.
 */
export function getSceneDate(
  scene: 'live' | 'fajr' | 'sunrise' | 'dhuhr' | 'zawal' | 'asr' | 'maghrib' | 'isha',
  liveNow: Date,
  schedule: DailyPrayerSchedule
): Date {
  if (scene === 'live') return liveNow;
  const lerp = (a: Date, b: Date, f: number) =>
    new Date(a.getTime() + (b.getTime() - a.getTime()) * f);
  switch (scene) {
    case 'fajr':
      return lerp(schedule.fajr, schedule.sunrise, 0.48);
    case 'sunrise':
      return new Date(schedule.sunrise.getTime() + 6 * 60_000);
    case 'dhuhr':
      return lerp(schedule.dhuhr, schedule.asr, 0.35);
    case 'zawal':
      return new Date(schedule.zawalStart.getTime() + 4 * 60_000);
    case 'asr':
      return lerp(schedule.asr, schedule.maghrib, 0.42);
    case 'maghrib':
      return lerp(schedule.maghrib, schedule.isha, 0.38);
    case 'isha':
      return lerp(schedule.isha, schedule.nextFajr, 0.25);
  }
}

/**
 * Normalized position along the daytime sky dome (0 = sunrise, 0.5 = solar noon, 1 = sunset).
 * Returns isDaytime=false for night/fajr-pre-sunrise so the dial shows a crescent moon orb.
 */
export function getSolarArcPosition(
  now: Date,
  schedule: DailyPrayerSchedule
): {
  ratio: number;
  isDaytime: boolean;
  sunriseEndRatio: number;
  zawalStartRatio: number;
  zawalEndRatio: number;
  sunsetStartRatio: number;
} {
  const t = now.getTime();
  const rise = schedule.sunrise.getTime();
  const set = schedule.maghrib.getTime();
  const daySpan = Math.max(1, set - rise);
  const sunriseEndRatio = Math.max(0.02, Math.min(0.14, (15 * 60_000) / daySpan));
  const zawalStartRatio = Math.max(0.3, Math.min(0.7, (schedule.zawalStart.getTime() - rise) / daySpan));
  const zawalEndRatio = Math.max(zawalStartRatio + 0.025, Math.min(0.76, (schedule.dhuhr.getTime() - rise) / daySpan));
  const sunsetStartRatio = Math.max(0.86, Math.min(0.98, (schedule.sunsetStart.getTime() - rise) / daySpan));

  if (t >= rise && t <= set) {
    return {
      ratio: Math.max(0.02, Math.min(0.98, (t - rise) / daySpan)),
      isDaytime: true,
      sunriseEndRatio,
      zawalStartRatio,
      zawalEndRatio,
      sunsetStartRatio,
    };
  }

  // Night arc: progress from Maghrib to next Fajr/Sunrise
  const nightStart = t > set ? set : set - 24 * 3_600_000;
  const nightEnd = t > set ? schedule.nextFajr.getTime() : rise;
  const nightSpan = Math.max(1, nightEnd - nightStart);
  return {
    ratio: Math.max(0.04, Math.min(0.96, (t - nightStart) / nightSpan)),
    isDaytime: false,
    sunriseEndRatio,
    zawalStartRatio,
    zawalEndRatio,
    sunsetStartRatio,
  };
}

