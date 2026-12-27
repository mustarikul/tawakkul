import type { LanguageId, WaqtId } from './types';

export interface TranslationPack {
  appName: string;
  nav: {
    today: string;
    tracker: string;
    qibla: string;
    widgets: string;
    settings: string;
  };
  waqts: Record<WaqtId, string>;
  jumma: string;
  jummaNote: string;
  nafl: string;
  naflNote: string;
  startsAt: string;
  extras: {
    sunrise: string;
    sunset: string;
    sahri: string;
    iftar: string;
    zawal: string;
  };
  statuses: {
    in_time: string;
    qaza: string;
    missed: string;
    unmarked: string;
    active: string;
    upcoming: string;
  };
  hero: {
    timeRemaining: string;
    endsAt: string;
    nextWaqt: string;
    prohibitedTitle: string;
    prohibitedReasons: {
      sunrise: string;
      zawal: string;
      sunset: string;
    };
    markNow: string;
    waqtProgress: string;
  };
  tracker: {
    title: string;
    subtitle: string;
    streak: string;
    days: string;
    onTimeRate: string;
    last7Days: string;
    last30Days: string;
    autoMissedNote: string;
    modifyAnytime: string;
    totalLogged: string;
  };
  qibla: {
    title: string;
    subtitle: string;
    bearing: string;
    distance: string;
    aligned: string;
    turnLeft: string;
    turnRight: string;
    enableCompass: string;
    manualHeading: string;
    kaabaCoords: string;
    km: string;
  };
  widgets: {
    title: string;
    subtitle: string;
    quickTracker: string;
    countdownWidget: string;
    timetableWidget: string;
    compactQibla: string;
    adaptiveIcon: string;
    adaptiveIconNote: string;
  };
  settings: {
    title: string;
    appearance: string;
    themeMode: string;
    system: string;
    light: string;
    dark: string;
    colorSource: string;
    prayerTimeColor: string;
    customColor: string;
    previewBurgundy: string;
    fontSize: string;
    small: string;
    standard: string;
    large: string;
    language: string;
    location: string;
    autoGps: string;
    gpsActive: string;
    useGps: string;
    manualLocation: string;
    detectGps: string;
    calculation: string;
    method: string;
    madhab: string;
    shafi: string;
    hanafi: string;
    reminders: string;
    enableReminder: string;
    minutesBefore: string;
    alertMode: string;
    sound: string;
    vibrate: string;
    silent: string;
    respectRinger: string;
    previewNotification: string;
    updates: string;
    checkUpdates: string;
    downloadUpdate: string;
    installUpdate: string;
    downloading: string;
    upToDate: string;
    updateAvailable: string;
    githubRepo: string;
    releasePipeline: string;
    dataBackup: string;
    backupNote: string;
    exportBackup: string;
    restoreBackup: string;
    driveBackupTitle: string;
    driveBackupDesc: string;
    driveSignIn: string;
    driveDisconnect: string;
    driveBackupNow: string;
    driveRestore: string;
    driveDelete: string;
    driveRefresh: string;
    driveNoBackup: string;
    driveLastBackup: string;
    driveLocalFiles: string;
    driveReconnect: string;
    driveCancel: string;
    driveConfirmOverwriteTitle: string;
    driveConfirmOverwriteBody: string;
    driveConfirmRestoreTitle: string;
    driveConfirmRestoreBody: string;
    driveConfirmDeleteTitle: string;
    driveConfirmDeleteBody: string;
  };
  days: string[];
  months: string[];
  hijriMonths: string[];
  fab: {
    quickLog: string;
    testReminder: string;
    toggleTheme: string;
    findQibla: string;
  };
}

export const TRANSLATIONS: Record<LanguageId, TranslationPack> = {
  en: {
    appName: 'Tawakkul',
    nav: {
      today: 'Today',
      tracker: 'Tracker',
      qibla: 'Qibla',
      widgets: 'Widgets',
      settings: 'Settings',
    },
    waqts: {
      fajr: 'Fajr',
      dhuhr: 'Dhuhr',
      asr: 'Asr',
      maghrib: 'Maghrib',
      isha: 'Isha',
    },
    jumma: 'Jumma',
    jummaNote: 'Congregation · After Zawal until Asr',
    nafl: 'Nafl',
    naflNote: 'Ishraq & Duha',
    startsAt: 'Starts',
    extras: {
      sunrise: 'Sunrise',
      sunset: 'Sunset',
      sahri: 'Sahri Ends',
      iftar: 'Iftar',
      zawal: 'Zawal',
    },
    statuses: {
      in_time: 'In Time',
      qaza: 'Qaza',
      missed: 'Missed',
      unmarked: 'Pending',
      active: 'Now',
      upcoming: 'Upcoming',
    },
    hero: {
      timeRemaining: 'Remaining in',
      endsAt: 'Ends',
      nextWaqt: 'Next',
      prohibitedTitle: 'Prohibited Prayer Time',
      prohibitedReasons: {
        sunrise: 'Sunrise window — refrain from Salah until Ishraq',
        zawal: 'Solar zenith (Zawal) — wait until Dhuhr begins',
        sunset: 'Sunset window — refrain from Salah until Maghrib',
      },
      markNow: 'Mark prayer',
      waqtProgress: 'Waqt progress',
    },
    tracker: {
      title: 'Prayer Tracker',
      subtitle: 'Log In Time, Qaza, or Missed. Unmarked past waqts auto-mark as Missed and remain editable anytime.',
      streak: 'Current Streak',
      days: 'days',
      onTimeRate: 'In-Time Rate',
      last7Days: '7 Days',
      last30Days: '30 Days',
      autoMissedNote: 'Tap to cycle · Hold any cell to leave blank (excluded from stats).',
      modifyAnytime: 'Tap to cycle · Hold to clear',
      totalLogged: 'Logged',
    },
    qibla: {
      title: 'Qibla Finder',
      subtitle: 'Great-circle bearing to the Sacred Kaaba in Makkah with live heading guidance.',
      bearing: 'Bearing',
      distance: 'Distance',
      aligned: 'Aligned with Qibla',
      turnLeft: 'Rotate left',
      turnRight: 'Rotate right',
      enableCompass: 'Use device compass',
      manualHeading: 'Manual heading preview',
      kaabaCoords: '21.4225° N, 39.8262° E',
      km: 'km',
    },
    widgets: {
      title: 'Home Screen Widgets',
      subtitle: 'Interactive Pixel 8a widget previews powered by Android AppWidgetProvider and synced to your active theme.',
      quickTracker: 'Quick Waqt Tracker (4×2)',
      countdownWidget: 'Live Countdown Hero (4×2)',
      timetableWidget: 'Daily Prayer Timetable (4×3)',
      compactQibla: 'Qibla & Dates (2×2)',
      adaptiveIcon: 'Adaptive Themed App Icon',
      adaptiveIconNote: 'Retains the warm bronze mosque silhouette and adapts cleanly to Pixel 8a monochrome home screen themes.',
    },
    settings: {
      title: 'Settings',
      appearance: 'Appearance & Expressive Color',
      themeMode: 'Theme Mode',
      system: 'System',
      light: 'Light',
      dark: 'Dark',
      colorSource: 'Color Palette Source',
      prayerTimeColor: 'Prayer',
      customColor: 'Custom',
      previewBurgundy: 'Preview Prohibited Time (Burgundy)',
      fontSize: 'Font Size',
      small: 'Small',
      standard: 'Standard',
      large: 'Large',
      language: 'App Language',
      location: 'Location',
      autoGps: 'Automatic GPS',
      gpsActive: 'GPS Active',
      useGps: 'Use GPS',
      manualLocation: 'Manual City',
      detectGps: 'Detect current location',
      calculation: 'Prayer Calculation',
      method: 'Calculation Method',
      madhab: 'Asr Juristic Method (Madhab)',
      shafi: "Shafi'i / Maliki / Hanbali (Standard)",
      hanafi: 'Hanafi (2× shadow length)',
      reminders: 'Waqt-End Reminders',
      enableReminder: 'Remind before waqt ends',
      minutesBefore: 'Minutes before waqt ends',
      alertMode: 'Alert style',
      sound: 'Sound',
      vibrate: 'Vibrate',
      silent: 'Silent',
      respectRinger: 'Respect phone ringer mode',
      previewNotification: 'Preview notification',
      updates: 'App Updates',
      checkUpdates: 'Check for updates',
      downloadUpdate: 'Download update',
      installUpdate: 'Install update',
      downloading: 'Downloading update…',
      upToDate: 'You are on the latest release.',
      updateAvailable: 'New release available.',
      githubRepo: 'Repository',
      releasePipeline: 'Release Pipeline',
      dataBackup: 'Data & Backup',
      backupNote: 'Saves only Tawakkul backup data in your Google Drive app data folder (hidden from regular Drive files, like WhatsApp).',
      exportBackup: 'Export file',
      restoreBackup: 'Import file',
      driveBackupTitle: 'Google Drive Backup',
      driveBackupDesc: 'Connect your Google Account to save and restore prayer records privately in Google Drive app data.',
      driveSignIn: 'Sign in with Google',
      driveDisconnect: 'Disconnect',
      driveBackupNow: 'Back up now',
      driveRestore: 'Restore',
      driveDelete: 'Delete',
      driveRefresh: 'Refresh',
      driveNoBackup: 'No backup found in Google Drive yet.',
      driveLastBackup: 'Last backup',
      driveLocalFiles: 'Local backup file',
      driveReconnect: 'Reconnect Google',
      driveCancel: 'Cancel',
      driveConfirmOverwriteTitle: 'Replace Google Drive backup?',
      driveConfirmOverwriteBody: 'This will overwrite your existing tawakkul_backup_v1.json in Google Drive app data with your current records.',
      driveConfirmRestoreTitle: 'Restore from Google Drive?',
      driveConfirmRestoreBody: 'This will merge and replace local prayer records with the backup saved in your Google Drive app data folder.',
      driveConfirmDeleteTitle: 'Delete Google Drive backup?',
      driveConfirmDeleteBody: 'This permanently deletes tawakkul_backup_v1.json from your Google Drive app data folder. Local records stay untouched.',
    },
    days: ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'],
    months: ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'],
    hijriMonths: ['Muharram', 'Safar', "Rabi' al-Awwal", "Rabi' al-Thani", 'Jumada al-Ula', 'Jumada al-Thani', 'Rajab', "Sha'ban", 'Ramadan', 'Shawwal', "Dhu al-Qi'dah", 'Dhu al-Hijjah'],
    fab: {
      quickLog: 'Log active waqt',
      testReminder: 'Preview notification',
      toggleTheme: 'Switch light / dark',
      findQibla: 'Open Qibla Finder',
    },
  },
  bn: {
    appName: 'তাওয়াক্কুল',
    nav: {
      today: 'আজ',
      tracker: 'হিসাব',
      qibla: 'কিবলা',
      widgets: 'উইজেট',
      settings: 'সেটিংস',
    },
    waqts: {
      fajr: 'ফজর',
      dhuhr: 'যোহর',
      asr: 'আসর',
      maghrib: 'মাগরিব',
      isha: 'ইশা',
    },
    jumma: 'জুমুআ',
    jummaNote: 'জুমুআ · যাওয়ালের পর থেকে আসর',
    nafl: 'নফল',
    naflNote: 'ইশরাক ও চাশত',
    startsAt: 'শুরু',
    extras: {
      sunrise: 'সূর্যোদয়',
      sunset: 'সূর্যাস্ত',
      sahri: 'সেহরির শেষ',
      iftar: 'ইফতার',
      zawal: 'যাওয়াল',
    },
    statuses: {
      in_time: 'সময়মতো',
      qaza: 'কাযা',
      missed: 'কাজা / বাদ',
      unmarked: 'বাকি',
      active: 'চলমান',
      upcoming: 'পরবর্তী',
    },
    hero: {
      timeRemaining: 'বাকি সময়',
      endsAt: 'শেষ',
      nextWaqt: 'পরবর্তী',
      prohibitedTitle: 'নামাজের নিষিদ্ধ সময়',
      prohibitedReasons: {
        sunrise: 'সূর্যোদয়ের সময় — ইশরাক পর্যন্ত নামাজ থেকে বিরত থাকুন',
        zawal: 'যাওয়াল (দ্বিপ্রহর) — যোহরের আগ পর্যন্ত অপেক্ষা করুন',
        sunset: 'সূর্যাস্তের সময় — মাগরিব পর্যন্ত নামাজ থেকে বিরত থাকুন',
      },
      markNow: 'নামাজ চিহ্নিত করুন',
      waqtProgress: 'ওয়াক্তের অগ্রগতি',
    },
    tracker: {
      title: 'নামাজ ট্র্যাকার',
      subtitle: 'সময়মতো, কাযা বা বাদ পড়েছে নির্বাচন করুন। ইনপুট না দিলে ওয়াক্ত শেষে বাদ হিসেবে চিহ্নিত হবে, পরে যেকোনো সময় পরিবর্তন করা যাবে।',
      streak: 'ধারাবাহিকতা',
      days: 'দিন',
      onTimeRate: 'সময়মতো হার',
      last7Days: '৭ দিন',
      last30Days: '৩০ দিন',
      autoMissedNote: 'বদলাতে ট্যাপ করুন · খালি রাখতে চেপে ধরুন (হিসাবে ধরা হবে না)।',
      modifyAnytime: 'ট্যাপে বদলান · চেপে ধরে খালি',
      totalLogged: 'মোট হিসাব',
    },
    qibla: {
      title: 'কিবলা নির্ণয়',
      subtitle: 'পবিত্র কাবা শরীফের দিক ও দূরত্ব নির্ণয় করুন লাইভ কম্পাসসহ।',
      bearing: 'কৌণিক দিক',
      distance: 'দূরত্ব',
      aligned: 'কিবলার সঠিক দিকে আছেন',
      turnLeft: 'বামে ঘোরান',
      turnRight: 'ডানে ঘোরান',
      enableCompass: 'ফোনের কম্পাস চালু করুন',
      manualHeading: 'ম্যানুয়াল কম্পাস প্রিভিউ',
      kaabaCoords: '২১.৪২২৫° উত্তর, ৩৯.৮২৬২° পূর্ব',
      km: 'কিমি',
    },
    widgets: {
      title: 'হোম স্ক্রিন উইজেট',
      subtitle: 'পিক্সেল ৮এ হোম স্ক্রিনের জন্য ইন্টারঅ্যাক্টিভ উইজেট প্রিভিউ যা আপনার বর্তমান থিমের সাথে মানিয়ে নেয়।',
      quickTracker: 'দ্রুত ওয়াক্ত ট্র্যাকার (৪×২)',
      countdownWidget: 'লাইভ কাউন্টডাউন (৪×২)',
      timetableWidget: 'দৈনিক নামাজের সময়সূচি (৪×৩)',
      compactQibla: 'কিবলা ও তারিখ (২×২)',
      adaptiveIcon: 'অ্যাডাপ্টিভ থিমড অ্যাপ আইকন',
      adaptiveIconNote: 'মূল সোনালী মসজিদ আইকনের রঙ ঠিক রেখে পিক্সেল ৮এ মনোক্রোম থিমে মানিয়ে নেয়।',
    },
    settings: {
      title: 'সেটিংস',
      appearance: 'থিম ও এক্সপ্রেসিভ রঙ',
      themeMode: 'থিম মোড',
      system: 'সিস্টেম',
      light: 'লাইট',
      dark: 'ডার্ক',
      colorSource: 'রঙের উৎস',
      prayerTimeColor: 'নামাজ',
      customColor: 'কাস্টম',
      previewBurgundy: 'নিষিদ্ধ সময়ের বারগান্ডি থিম দেখুন',
      fontSize: 'ফন্টের আকার',
      small: 'ছোট',
      standard: 'স্বাভাবিক',
      large: 'বড়',
      language: 'অ্যাপের ভাষা',
      location: 'অবস্থান',
      autoGps: 'স্বয়ংক্রিয় জিপিএস',
      gpsActive: 'জিপিএস সক্রিয়',
      useGps: 'জিপিএস ব্যবহার',
      manualLocation: 'ম্যানুয়াল শহর',
      detectGps: 'বর্তমান অবস্থান খুঁজুন',
      calculation: 'সময় হিসাব পদ্ধতি',
      method: 'হিসাব পদ্ধতি',
      madhab: 'আসরের মাজহাব',
      shafi: 'শাফেয়ী / মালেকী / হাম্বলী (১×)',
      hanafi: 'হানাফী (২× ছায়া)',
      reminders: 'ওয়াক্ত শেষের রিমাইন্ডার',
      enableReminder: 'ওয়াক্ত শেষের আগে রিমাইন্ডার',
      minutesBefore: 'কত মিনিট আগে জানাবে',
      alertMode: 'অ্যালার্ট ধরন',
      sound: 'শব্দ',
      vibrate: 'ভাইব্রেশন',
      silent: 'নীরব',
      respectRinger: 'ফোনের রিঙ্গার মোড মানুন',
      previewNotification: 'নোটিফিকেশন প্রিভিউ দেখুন',
      updates: 'অ্যাপ আপডেট',
      checkUpdates: 'আপডেট খুঁজুন',
      downloadUpdate: 'আপডেট ডাউনলোড',
      installUpdate: 'ইনস্টল করুন',
      downloading: 'আপডেট ডাউনলোড হচ্ছে…',
      upToDate: 'আপনি সর্বশেষ সংস্করণ ব্যবহার করছেন।',
      updateAvailable: 'নতুন সংস্করণ পাওয়া গেছে।',
      githubRepo: 'রিপোজিটরি',
      releasePipeline: 'রিলিজ পাইপলাইন',
      dataBackup: 'ডেটা ও ব্যাকআপ',
      backupNote: 'হোয়াটসঅ্যাপের মতো আপনার গুগল ড্রাইভের গোপন অ্যাপ ডেটা ফোল্ডারে শুধু তাওয়াক্কুলের ব্যাকআপ সংরক্ষিত থাকে।',
      exportBackup: 'ফাইল এক্সপোর্ট',
      restoreBackup: 'ফাইল ইমপোর্ট',
      driveBackupTitle: 'গুগল ড্রাইভ ব্যাকআপ',
      driveBackupDesc: 'গুগল অ্যাকাউন্ট সংযুক্ত করে ড্রাইভের গোপন অ্যাপ ডেটা ফোল্ডারে নামাজের হিসাব সংরক্ষণ ও রিস্টোর করুন।',
      driveSignIn: 'গুগল দিয়ে সাইন ইন করুন',
      driveDisconnect: 'বিচ্ছিন্ন করুন',
      driveBackupNow: 'ব্যাকআপ নিন',
      driveRestore: 'রিস্টোর',
      driveDelete: 'মুছে ফেলুন',
      driveRefresh: 'রিফ্রেশ',
      driveNoBackup: 'গুগল ড্রাইভে এখনও কোনো ব্যাকআপ নেই।',
      driveLastBackup: 'সর্বশেষ ব্যাকআপ',
      driveLocalFiles: 'লোকাল ব্যাকআপ ফাইল',
      driveReconnect: 'আবার সংযুক্ত করুন',
      driveCancel: 'বাতিল',
      driveConfirmOverwriteTitle: 'পুরনো ব্যাকআপ প্রতিস্থাপন করবেন?',
      driveConfirmOverwriteBody: 'এতে আপনার গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডারে থাকা tawakkul_backup_v1.json বর্তমান তথ্য দিয়ে প্রতিস্থাপিত হবে।',
      driveConfirmRestoreTitle: 'গুগল ড্রাইভ থেকে রিস্টোর করবেন?',
      driveConfirmRestoreBody: 'গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডারের ব্যাকআপ দিয়ে বর্তমান লোকাল নামাজের হিসাব আপডেট হবে।',
      driveConfirmDeleteTitle: 'গুগল ড্রাইভ ব্যাকআপ মুছবেন?',
      driveConfirmDeleteBody: 'এতে গুগল ড্রাইভের অ্যাপ ডেটা ফোল্ডার থেকে tawakkul_backup_v1.json স্থায়ীভাবে মুছে যাবে। লোকাল ডেটা ঠিক থাকবে।',
    },
    days: ['রবিবার', 'সোমবার', 'মঙ্গলবার', 'বুধবার', 'বৃহস্পতিবার', 'শুক্রবার', 'শনিবার'],
    months: ['জানুয়ারি', 'ফেব্রুয়ারি', 'মার্চ', 'এপ্রিল', 'মে', 'জুন', 'জুলাই', 'আগস্ট', 'সেপ্টেম্বর', 'অক্টোবর', 'নভেম্বর', 'ডিসেম্বর'],
    hijriMonths: ['মুহাররম', 'সফর', 'রবিউল আউয়াল', 'রবিউস সানি', 'জমাদিউল আউয়াল', 'জমাদিউস সানি', 'রজব', 'শাবান', 'রমজান', 'শাওয়াল', 'জিলকদ', 'জিলহজ'],
    fab: {
      quickLog: 'বর্তমান ওয়াক্ত চিহ্নিত করুন',
      testReminder: 'নোটিফিকেশন প্রিভিউ',
      toggleTheme: 'লাইট / ডার্ক পরিবর্তন',
      findQibla: 'কিবলা নির্ণয় খুলুন',
    },
  },
};
