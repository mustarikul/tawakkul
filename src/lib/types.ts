export type WaqtId = 'fajr' | 'dhuhr' | 'asr' | 'maghrib' | 'isha';

export type PrayerPhase =
  | 'fajr'
  | 'sunrise'
  | 'dhuhr'
  | 'asr'
  | 'maghrib'
  | 'isha'
  | 'night';

export type ProhibitedReason = 'sunrise' | 'zawal' | 'sunset' | null;

export type ScenePreviewId =
  | 'live'
  | 'fajr'
  | 'sunrise'
  | 'dhuhr'
  | 'zawal'
  | 'asr'
  | 'maghrib'
  | 'isha';

export type PrayerStatus = 'in_time' | 'qaza' | 'missed';

export type ThemeMode = 'system' | 'light' | 'dark';

export type ColorSource = 'system' | 'prayer_time' | 'custom';

export type CustomPaletteId =
  | 'bronze_mosque'
  | 'emerald_sanctuary'
  | 'twilight_indigo'
  | 'desert_sage'
  | 'damask_rose'
  | 'sandstone_clay';

export type CalculationMethodId =
  | 'MWL'
  | 'ISNA'
  | 'Egypt'
  | 'Makkah'
  | 'Karachi'
  | 'Tehran'
  | 'Jafari'
  | 'Singapore'
  | 'Turkey';

export type MadhabId = 'shafi' | 'hanafi';

export type LanguageId = 'en' | 'bn';

export type FontSizeId = 'small' | 'standard' | 'large';

export type ReminderAlertMode = 'sound' | 'vibrate' | 'silent';

export type NotificationToneId = 'chime' | 'bell' | 'pulse' | 'system';

export type LocationMode = 'auto' | 'manual';

export interface CityPreset {
  id: string;
  name: string;
  country: string;
  lat: number;
  lng: number;
  tzOffset: number; // hours from UTC
}

export interface UserSettings {
  themeMode: ThemeMode;
  colorSource: ColorSource;
  customPalette: CustomPaletteId;
  locationMode: LocationMode;
  selectedCity: CityPreset;
  calculationMethod: CalculationMethodId;
  madhab: MadhabId;
  language: LanguageId;
  fontSize: FontSizeId;
  reminderEnabled: boolean;
  reminderMinutesBefore: number;
  reminderMode: ReminderAlertMode;
  notificationTone: NotificationToneId;
  respectRingerState: boolean;
  currentVersion: string;
  simulateProhibited: boolean;
  simulateRinger: 'normal' | 'vibrate' | 'silent';
}

export interface DailyPrayerSchedule {
  dateKey: string; // YYYY-MM-DD
  fajr: Date;
  sunrise: Date;
  zawalStart: Date;
  dhuhr: Date;
  asr: Date;
  sunsetStart: Date;
  maghrib: Date;
  isha: Date;
  sahriEnd: Date;
  iftar: Date;
  nextFajr: Date;
  hijri: {
    day: number;
    monthIndex: number; // 0..11
    year: number;
  };
  isFriday: boolean;
}

export interface CurrentWaqtInfo {
  activeWaqt: WaqtId;
  phase: PrayerPhase;
  windowStart: Date;
  windowEnd: Date;
  remainingMs: number;
  elapsedMs: number;
  progress: number; // 0..1
  nextWaqt: WaqtId;
  nextWaqtStart: Date;
  prohibited: ProhibitedReason;
  prohibitedEndsAt: Date | null;
  isNafl: boolean;
}

export type PrayerLog = Record<string, Partial<Record<WaqtId, PrayerStatus | 'blank'>>>;
