// Procedural 8-bit Web Audio API synthesizer for Battle City style SFX & music
// 100% offline-capable (no external audio files needed)

class RetroSoundEngine {
  private ctx: AudioContext | null = null;
  private muted: boolean = false;
  private noiseBuffer: AudioBuffer | null = null;
  private engineOsc: OscillatorNode | null = null;
  private engineGain: GainNode | null = null;
  private engineMoving: boolean = false;

  public isMuted(): boolean {
    return this.muted;
  }

  public setMuted(mute: boolean): void {
    this.muted = mute;
    if (mute) {
      this.stopEngine();
    }
  }

  public toggleMute(): boolean {
    this.setMuted(!this.muted);
    return this.muted;
  }

  public unlock(): void {
    if (!this.ctx) {
      const AudioCtx =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      if (AudioCtx) {
        this.ctx = new AudioCtx();
        this.createNoiseBuffer();
      }
    }
    if (this.ctx && this.ctx.state === 'suspended') {
      this.ctx.resume().catch(() => {});
    }
  }

  private ensureContext(): AudioContext | null {
    if (this.muted) return null;
    if (!this.ctx) this.unlock();
    if (!this.ctx) return null;
    if (this.ctx.state === 'suspended') {
      this.ctx.resume().catch(() => {});
    }
    return this.ctx;
  }

  private createNoiseBuffer(): void {
    if (!this.ctx) return;
    const sampleRate = this.ctx.sampleRate;
    const length = sampleRate * 1.0;
    const buffer = this.ctx.createBuffer(1, length, sampleRate);
    const data = buffer.getChannelData(0);
    for (let i = 0; i < length; i++) {
      // Stepped NES-like LFSR crunch
      if (i % 4 === 0) {
        data[i] = Math.random() * 2 - 1;
      } else {
        data[i] = data[i - 1];
      }
    }
    this.noiseBuffer = buffer;
  }

  private playTone(
    freq: number,
    endFreq: number,
    duration: number,
    type: OscillatorType = 'square',
    volume: number = 0.14,
    delay: number = 0
  ): void {
    const ctx = this.ensureContext();
    if (!ctx) return;
    const now = ctx.currentTime + delay;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, now);
    if (endFreq !== freq) {
      osc.frequency.exponentialRampToValueAtTime(Math.max(20, endFreq), now + duration);
    }
    gain.gain.setValueAtTime(volume, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + duration);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(now);
    osc.stop(now + duration + 0.01);
  }

  private playNoise(duration: number, filterFreq: number, volume: number = 0.2, delay: number = 0): void {
    const ctx = this.ensureContext();
    if (!ctx || !this.noiseBuffer) return;
    const now = ctx.currentTime + delay;
    const src = ctx.createBufferSource();
    src.buffer = this.noiseBuffer;

    const filter = ctx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(filterFreq, now);
    filter.frequency.exponentialRampToValueAtTime(120, now + duration);

    const gain = ctx.createGain();
    gain.gain.setValueAtTime(volume, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + duration);

    src.connect(filter);
    filter.connect(gain);
    gain.connect(ctx.destination);
    src.start(now);
    src.stop(now + duration + 0.01);
  }

  // Continuous subtle 8-bit tank tread rumble
  public updateEngine(active: boolean, moving: boolean): void {
    if (this.muted || !active) {
      this.stopEngine();
      return;
    }
    const ctx = this.ensureContext();
    if (!ctx) return;

    if (!this.engineOsc || !this.engineGain) {
      try {
        const osc = ctx.createOscillator();
        const filter = ctx.createBiquadFilter();
        const gain = ctx.createGain();
        osc.type = 'sawtooth';
        osc.frequency.value = moving ? 62 : 42;
        filter.type = 'lowpass';
        filter.frequency.value = 180;
        gain.gain.value = moving ? 0.032 : 0.014;
        osc.connect(filter);
        filter.connect(gain);
        gain.connect(ctx.destination);
        osc.start();
        this.engineOsc = osc;
        this.engineGain = gain;
        this.engineMoving = moving;
      } catch {
        // Ignore audio setup errors
      }
    } else if (this.engineMoving !== moving) {
      this.engineMoving = moving;
      const now = ctx.currentTime;
      this.engineOsc.frequency.setTargetAtTime(moving ? 64 : 42, now, 0.04);
      this.engineGain.gain.setTargetAtTime(moving ? 0.032 : 0.014, now, 0.04);
    }
  }

  public stopEngine(): void {
    if (this.engineOsc) {
      try {
        this.engineOsc.stop();
        this.engineOsc.disconnect();
      } catch {
        // ignore
      }
      this.engineOsc = null;
    }
    if (this.engineGain) {
      try {
        this.engineGain.disconnect();
      } catch {
        // ignore
      }
      this.engineGain = null;
    }
  }

  // Classic Battle City Stage Start Fanfare
  public playStageStart(): void {
    const notes: Array<[number, number, number]> = [
      // freq, delay, dur
      [392.0, 0.0, 0.13], // G4
      [440.0, 0.14, 0.13], // A4
      [493.88, 0.28, 0.13], // B4
      [392.0, 0.44, 0.13], // G4
      [440.0, 0.58, 0.13], // A4
      [493.88, 0.72, 0.13], // B4
      [587.33, 0.88, 0.13], // D5
      [523.25, 1.02, 0.13], // C5
      [493.88, 1.16, 0.13], // B4
      [440.0, 1.3, 0.14], // A4
      [392.0, 1.46, 0.32], // G4
    ];
    for (const [f, d, dur] of notes) {
      this.playTone(f, f, dur, 'square', 0.12, d);
      this.playTone(f * 0.5, f * 0.5, dur, 'triangle', 0.1, d);
    }
  }

  public playShoot(highPower: boolean = false): void {
    this.playTone(highPower ? 740 : 580, 140, 0.09, 'square', 0.12);
    this.playNoise(0.05, 1200, 0.06);
  }

  public playBrickHit(): void {
    this.playNoise(0.08, 700, 0.15);
    this.playTone(180, 80, 0.06, 'triangle', 0.12);
  }

  // Classic "Keng keng" metallic bounce when hitting steel wall or armor
  public playSteelClink(): void {
    this.playTone(1240, 1180, 0.05, 'square', 0.12, 0);
    this.playTone(1760, 1520, 0.07, 'square', 0.1, 0.03);
  }

  public playExplosion(big: boolean = false): void {
    if (big) {
      this.playNoise(0.55, 650, 0.34, 0);
      this.playTone(160, 32, 0.45, 'sawtooth', 0.22, 0);
      this.playNoise(0.35, 450, 0.22, 0.1);
    } else {
      this.playNoise(0.26, 850, 0.24, 0);
      this.playTone(210, 45, 0.22, 'sawtooth', 0.14, 0);
    }
  }

  public playPowerUpSpawn(): void {
    this.playTone(523.25, 659.25, 0.08, 'square', 0.1, 0);
    this.playTone(783.99, 1046.5, 0.12, 'square', 0.1, 0.08);
  }

  public playPowerUpPickup(): void {
    const arp = [523.25, 659.25, 783.99, 1046.5, 1318.5];
    arp.forEach((f, idx) => {
      this.playTone(f, f, 0.08, 'square', 0.12, idx * 0.055);
    });
  }

  public playOverdriveLaser(): void {
    this.playTone(110, 1320, 0.18, 'sawtooth', 0.2, 0);
    this.playTone(880, 220, 0.4, 'square', 0.16, 0.06);
    this.playNoise(0.38, 2400, 0.24, 0.04);
  }

  public playBossWarning(): void {
    for (let i = 0; i < 3; i++) {
      this.playTone(220, 165, 0.18, 'sawtooth', 0.16, i * 0.24);
    }
  }

  public playMineBeep(): void {
    this.playTone(980, 980, 0.04, 'square', 0.07, 0);
  }

  public playStageClear(): void {
    const notes: Array<[number, number, number]> = [
      [523.25, 0, 0.11],
      [659.25, 0.11, 0.11],
      [783.99, 0.22, 0.11],
      [1046.5, 0.34, 0.28],
      [783.99, 0.64, 0.11],
      [1046.5, 0.76, 0.36],
    ];
    for (const [f, d, dur] of notes) {
      this.playTone(f, f, dur, 'square', 0.12, d);
    }
  }

  public playGameOver(): void {
    const notes: Array<[number, number, number]> = [
      [392.0, 0.0, 0.22],
      [369.99, 0.24, 0.22],
      [349.23, 0.48, 0.22],
      [329.63, 0.72, 0.45],
      [261.63, 1.2, 0.55],
    ];
    for (const [f, d, dur] of notes) {
      this.playTone(f, f * 0.96, dur, 'square', 0.13, d);
      this.playTone(f * 0.5, f * 0.48, dur, 'triangle', 0.12, d);
    }
  }
}

export const sound = new RetroSoundEngine();
