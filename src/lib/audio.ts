import type { ReminderAlertMode } from './types';

export function triggerHaptic(pattern: number | number[] = 12): void {
  if (typeof navigator !== 'undefined' && 'vibrate' in navigator) {
    try {
      navigator.vibrate(pattern);
    } catch {
      // Ignore if blocked by browser policy
    }
  }
}

/**
 * Plays an expressive preview of the waqt-end "Allahu Akbar" reminder while
 * respecting the simulated/device ringer state and alert mode.
 */
export function playTakbirPreview(
  mode: ReminderAlertMode,
  respectRinger: boolean,
  ringerState: 'normal' | 'vibrate' | 'silent'
): { outcome: 'sound' | 'vibrate' | 'silent'; note: string } {
  const effective: 'sound' | 'vibrate' | 'silent' = respectRinger
    ? ringerState === 'silent'
      ? 'silent'
      : ringerState === 'vibrate'
        ? mode === 'silent'
          ? 'silent'
          : 'vibrate'
        : mode
    : mode;

  if (effective === 'silent') {
    return {
      outcome: 'silent',
      note: 'Suppressed silently to respect phone ringer mode.',
    };
  }

  if (effective === 'vibrate') {
    triggerHaptic([80, 60, 120]);
    return {
      outcome: 'vibrate',
      note: 'Vibration pulse sent (ringer set to Vibrate or alert mode is Vibrate).',
    };
  }

  // Sound mode: gentle mosque chime + Arabic/Takbir utterance when speech synthesis is available
  triggerHaptic([40, 40, 60]);
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (AudioCtx) {
      const ctx = new AudioCtx();
      const now = ctx.currentTime;
      const notes = [293.66, 369.99, 440]; // D major warm resonant chord
      notes.forEach((freq, i) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.setValueAtTime(freq, now + i * 0.14);
        gain.gain.setValueAtTime(0.0001, now + i * 0.14);
        gain.gain.exponentialRampToValueAtTime(0.08, now + i * 0.14 + 0.08);
        gain.gain.exponentialRampToValueAtTime(0.0001, now + i * 0.14 + 1.1);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now + i * 0.14);
        osc.stop(now + i * 0.14 + 1.15);
      });
    }
  } catch {
    // Fallback silently if audio context blocked
  }

  try {
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance('Allahu Akbar');
      utter.rate = 0.78;
      utter.pitch = 0.85;
      utter.volume = 0.9;
      window.speechSynthesis.speak(utter);
    }
  } catch {
    // Ignore if speech synthesis unavailable
  }

  return {
    outcome: 'sound',
    note: 'Played "Allahu Akbar" reminder preview. On Android, the app uses res/raw/allahu_akbar_imam.wav via AudioManager.',
  };
}
