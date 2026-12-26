// Manages local microphone capture, noise/gain filtering, silence trimming/normalization,
// and resampling to 16kHz mono Float32Array inside browser RAM before sending audio
// strictly to the local Whisper Web Worker.

const TARGET_SAMPLE_RATE = 16000;
const DECODE_TIMEOUT_MS = 15000;
const TRIM_PADDING_SEC = 0.15;
const MIN_SPEECH_PEAK = 0.015;
const MIN_SPEECH_RMS = 0.008;
const MIN_SPEECH_DURATION_SEC = 0.25;
const NORMALIZE_TARGET_PEAK = 0.9;
const MAX_NORMALIZE_GAIN = 6.0;

export const WHISPER_MODEL_OPTIONS = [
  { key: "base", label: "Base (leve)", sizeHint: "~75 MB" },
  { key: "small", label: "Small (mais fiel)", sizeHint: "~240 MB" },
];

export function normalizeWhisperModelKey(key) {
  return key === "small" ? "small" : "base";
}

function withTimeout(promise, ms, message) {
  let timer;
  return Promise.race([
    promise.finally(() => clearTimeout(timer)),
    new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error(message)), ms);
    }),
  ]);
}

/**
 * Pure PCM preprocessor for Whisper (16kHz mono Float32Array):
 * 1. Removes DC offset so energy checks are accurate.
 * 2. Detects active speech bounds, rejecting near-silent or too-short clips.
 * 3. Trims leading/trailing silence while retaining ~150 ms of padding.
 * 4. Peak-normalizes speech up to 0.9 with capped gain so background hiss isn't amplified.
 */
export function preparePcmForWhisper(rawPcm, sampleRate = TARGET_SAMPLE_RATE) {
  if (!rawPcm || !rawPcm.length) {
    return { ok: false, reason: "empty" };
  }

  const len = rawPcm.length;
  let sum = 0;
  for (let i = 0; i < len; i++) {
    sum += rawPcm[i];
  }
  const dcOffset = sum / len;

  const centered = new Float32Array(len);
  let peak = 0;
  for (let i = 0; i < len; i++) {
    const v = rawPcm[i] - dcOffset;
    centered[i] = v;
    const abs = Math.abs(v);
    if (abs > peak) peak = abs;
  }

  if (!Number.isFinite(peak) || peak < MIN_SPEECH_PEAK) {
    return { ok: false, reason: "silent", peak };
  }

  const threshold = Math.max(0.012, peak * 0.08);
  let start = -1;
  let end = -1;
  for (let i = 0; i < len; i++) {
    if (Math.abs(centered[i]) >= threshold) {
      start = i;
      break;
    }
  }
  for (let i = len - 1; i >= 0; i--) {
    if (Math.abs(centered[i]) >= threshold) {
      end = i;
      break;
    }
  }

  if (start === -1 || end === -1 || end <= start) {
    return { ok: false, reason: "silent", peak };
  }

  const activeDurationSec = (end - start + 1) / sampleRate;
  if (activeDurationSec < MIN_SPEECH_DURATION_SEC) {
    return { ok: false, reason: "too_short", durationSec: activeDurationSec };
  }

  const pad = Math.round(sampleRate * TRIM_PADDING_SEC);
  const sliceStart = Math.max(0, start - pad);
  const sliceEnd = Math.min(len, end + pad + 1);
  const outLen = sliceEnd - sliceStart;
  const durationSec = outLen / sampleRate;

  let sqSum = 0;
  let trimmedPeak = 0;
  for (let i = sliceStart; i < sliceEnd; i++) {
    const v = centered[i];
    sqSum += v * v;
    const abs = Math.abs(v);
    if (abs > trimmedPeak) trimmedPeak = abs;
  }
  const rms = Math.sqrt(sqSum / outLen);

  if (!Number.isFinite(rms) || rms < MIN_SPEECH_RMS) {
    return { ok: false, reason: "silent", rms, peak: trimmedPeak };
  }

  const gain =
    trimmedPeak > 0
      ? Math.min(MAX_NORMALIZE_GAIN, NORMALIZE_TARGET_PEAK / trimmedPeak)
      : 1;

  const pcm = new Float32Array(outLen);
  for (let i = 0; i < outLen; i++) {
    const scaled = centered[sliceStart + i] * gain;
    pcm[i] = scaled > 1 ? 1 : scaled < -1 ? -1 : scaled;
  }

  return { ok: true, pcm, durationSec, rms, peak: trimmedPeak, gain };
}

export class LocalWhisperVoice {
  constructor({ onStatus, onText, onTimer, modelKey = "base" }) {
    this.onStatus = onStatus || (() => {});
    this.onText = onText || (() => {});
    this.onTimer = onTimer || (() => {});
    this.modelKey = normalizeWhisperModelKey(modelKey);
    this.worker = null;
    this.mediaRecorder = null;
    this.mediaStream = null;
    this.audioCtx = null;
    this.chunks = [];
    this.timerInterval = null;
    this.startedAt = 0;
    this.isRecording = false;
    this.isCancelled = false;
    this.mimeType = "";
  }

  setModel(modelKey) {
    this.modelKey = normalizeWhisperModelKey(modelKey);
  }

  ensureWorker() {
    if (this.worker) return this.worker;
    this.worker = new Worker(new URL("./whisper-worker.js", import.meta.url), {
      type: "module",
    });
    this.worker.onmessage = (event) => {
      if (this.isCancelled) return;
      const data = event.data || {};
      if (data.status === "loading") {
        this.onStatus({ phase: "loading", progress: data.progress || 0, message: data.message });
      } else if (data.status === "ready") {
        if (!this.isRecording) {
          this.onStatus({ phase: "ready", progress: 100, message: data.message });
        }
      } else if (data.status === "transcribing") {
        this.onStatus({ phase: "transcribing", progress: 100, message: data.message });
      } else if (data.status === "complete") {
        this.onText(String(data.text || "").trim());
        this.onStatus({ phase: "idle", progress: 100, message: "" });
      } else if (data.status === "error") {
        this.onStatus({ phase: "error", progress: 0, message: data.message });
      }
    };
    this.worker.onerror = (err) => {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: `Erro no worker de voz local: ${err?.message || "falha ao inicializar (verifique se o escudo do navegador bloqueou o módulo)"}.`,
      });
    };
    this.worker.onmessageerror = () => {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Falha ao trocar dados com o worker de voz local.",
      });
    };
    return this.worker;
  }

  unlockAudioContext() {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return null;
    if (!this.audioCtx || this.audioCtx.state === "closed") {
      // Avoid forcing 16kHz here because some Android Chromium HALs hang on unsupported rates
      this.audioCtx = new AudioCtx();
    }
    if (this.audioCtx.state === "suspended") {
      this.audioCtx.resume().catch(() => {});
    }
    return this.audioCtx;
  }

  async _openMicrophoneStream() {
    const preferredConstraints = {
      audio: {
        echoCancellation: true,
        noiseSuppression: true,
        autoGainControl: true,
        channelCount: 1,
      },
    };
    try {
      return await navigator.mediaDevices.getUserMedia(preferredConstraints);
    } catch (err) {
      if (err?.name === "OverconstrainedError" || err?.name === "TypeError") {
        return navigator.mediaDevices.getUserMedia({ audio: true });
      }
      throw err;
    }
  }

  async startRecording() {
    if (this.isRecording) return;
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === "undefined") {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Este navegador não suporta gravação de áudio local.",
      });
      return;
    }

    this.isCancelled = false;
    try {
      // Unlock AudioContext right inside the user gesture for reliable mobile decoding
      this.unlockAudioContext();
      this.mediaStream = await this._openMicrophoneStream();
      this.chunks = [];
      const candidates = [
        "audio/webm;codecs=opus",
        "audio/webm",
        "audio/ogg;codecs=opus",
        "audio/mp4",
      ];
      this.mimeType = candidates.find((t) => MediaRecorder.isTypeSupported(t)) || "";
      this.mediaRecorder = this.mimeType
        ? new MediaRecorder(this.mediaStream, { mimeType: this.mimeType })
        : new MediaRecorder(this.mediaStream);

      this.mediaRecorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) this.chunks.push(ev.data);
      };
      this.mediaRecorder.onstop = () => {
        if (this.isCancelled) return;
        this._handleRecordingStopped().catch((err) => {
          this.onStatus({
            phase: "error",
            progress: 0,
            message: `Não foi possível processar o áudio local: ${err?.message || err}`,
          });
        });
      };

      // Use timeslice so mobile Chromium/Vivaldi reliably flushes chunks even on short clips
      this.mediaRecorder.start(250);
      this.isRecording = true;
      this.startedAt = Date.now();
      this.onTimer(0);
      this.timerInterval = setInterval(() => {
        const secs = Math.floor((Date.now() - this.startedAt) / 1000);
        this.onTimer(secs);
      }, 250);
      this.onStatus({
        phase: "recording",
        progress: 0,
        message: "Gravando localmente (nada sai do aparelho)…",
      });
    } catch (err) {
      this._releaseStream();
      const msg =
        err?.name === "NotAllowedError"
          ? "Permissão de microfone negada no navegador."
          : `Falha ao acessar microfone: ${err?.message || err}`;
      this.onStatus({ phase: "error", progress: 0, message: msg });
    }
  }

  stopRecording() {
    if (!this.isRecording || !this.mediaRecorder) return;
    this.isRecording = false;
    clearInterval(this.timerInterval);
    this.timerInterval = null;
    try {
      if (this.mediaRecorder.state !== "inactive") {
        this.mediaRecorder.requestData?.();
        this.mediaRecorder.stop();
      }
    } catch {
      this._releaseStream();
    }
  }

  cancel() {
    this.isCancelled = true;
    this.isRecording = false;
    clearInterval(this.timerInterval);
    this.timerInterval = null;
    this.chunks = [];
    try {
      if (this.mediaRecorder && this.mediaRecorder.state !== "inactive") {
        this.mediaRecorder.onstop = null;
        this.mediaRecorder.stop();
      }
    } catch {
      // ignore teardown errors
    }
    this._releaseStream();
    if (this.worker) {
      this.worker.terminate();
      this.worker = null;
    }
    this.onStatus({ phase: "idle", progress: 0, message: "" });
  }

  async _handleRecordingStopped() {
    const rawChunks = this.chunks.slice();
    this.chunks = [];
    this._releaseStream();

    if (!rawChunks.length) {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Nenhum áudio foi capturado. Segure a gravação por pelo menos 1 segundo.",
      });
      return;
    }

    this.onStatus({ phase: "transcribing", progress: 0, message: "Decodificando áudio local…" });
    const blob = new Blob(rawChunks, { type: rawChunks[0].type || this.mimeType || "audio/webm" });
    if (blob.size < 200) {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Áudio muito curto. Tente gravar novamente.",
      });
      return;
    }

    const arrayBuffer = await blob.arrayBuffer();
    const audioCtx = this.unlockAudioContext();
    if (!audioCtx) {
      throw new Error("AudioContext indisponível neste navegador.");
    }

    const decoded = await withTimeout(
      audioCtx.decodeAudioData(arrayBuffer.slice(0)),
      DECODE_TIMEOUT_MS,
      "Tempo esgotado ao decodificar o áudio gravado neste navegador."
    );

    if (!decoded || decoded.duration < 0.2) {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Áudio muito curto. Grave pelo menos 1 segundo de fala.",
      });
      return;
    }

    const rawPcm = await this._resampleTo16kMono(decoded);
    if (this.isCancelled) return;

    const prepared = preparePcmForWhisper(rawPcm, TARGET_SAMPLE_RATE);
    if (!prepared.ok) {
      this.onStatus({
        phase: "error",
        progress: 0,
        message:
          prepared.reason === "too_short"
            ? "Fala muito curta detectada. Fale por pelo menos 1 segundo e tente novamente."
            : "Não detectei voz clara no áudio. Fale mais perto do microfone e tente novamente.",
      });
      return;
    }

    const label = this.modelKey === "small" ? "Whisper Small" : "Whisper Base";
    this.onStatus({ phase: "loading", progress: 5, message: `Iniciando ${label} local…` });
    const worker = this.ensureWorker();
    worker.postMessage(
      { type: "transcribe", audio: prepared.pcm, model: this.modelKey },
      [prepared.pcm.buffer]
    );
  }

  async _resampleTo16kMono(audioBuffer) {
    if (audioBuffer.sampleRate === TARGET_SAMPLE_RATE && audioBuffer.numberOfChannels === 1) {
      return new Float32Array(audioBuffer.getChannelData(0));
    }

    const targetLength = Math.max(1, Math.ceil(audioBuffer.duration * TARGET_SAMPLE_RATE));
    const OfflineCtx = window.OfflineAudioContext || window.webkitOfflineAudioContext;
    if (OfflineCtx) {
      const offline = new OfflineCtx(1, targetLength, TARGET_SAMPLE_RATE);
      const source = offline.createBufferSource();
      source.buffer = audioBuffer;
      source.connect(offline.destination);
      source.start(0);
      const rendered = await offline.startRendering();
      return new Float32Array(rendered.getChannelData(0));
    }

    // Simple linear fallback if OfflineAudioContext is unavailable
    const ch0 = audioBuffer.getChannelData(0);
    const ratio = audioBuffer.sampleRate / TARGET_SAMPLE_RATE;
    const out = new Float32Array(targetLength);
    for (let i = 0; i < targetLength; i++) {
      const idx = Math.min(ch0.length - 1, Math.floor(i * ratio));
      out[i] = ch0[idx];
    }
    return out;
  }

  _releaseStream() {
    if (this.mediaStream) {
      this.mediaStream.getTracks().forEach((t) => t.stop());
      this.mediaStream = null;
    }
    this.mediaRecorder = null;
  }

  dispose() {
    this.cancel();
    if (this.audioCtx) {
      this.audioCtx.close().catch(() => {});
      this.audioCtx = null;
    }
  }
}
