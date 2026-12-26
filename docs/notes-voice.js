// Manages local microphone capture and resamples audio to 16kHz mono Float32Array
// inside browser RAM before sending it only to the local Whisper Web Worker.

const TARGET_SAMPLE_RATE = 16000;
const DECODE_TIMEOUT_MS = 15000;

function withTimeout(promise, ms, message) {
  let timer;
  return Promise.race([
    promise.finally(() => clearTimeout(timer)),
    new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error(message)), ms);
    }),
  ]);
}

export class LocalWhisperVoice {
  constructor({ onStatus, onText, onTimer }) {
    this.onStatus = onStatus || (() => {});
    this.onText = onText || (() => {});
    this.onTimer = onTimer || (() => {});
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
      this.mediaStream = await navigator.mediaDevices.getUserMedia({ audio: true });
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

    if (!decoded || decoded.duration < 0.15) {
      this.onStatus({
        phase: "error",
        progress: 0,
        message: "Áudio muito curto. Grave pelo menos 1 segundo de fala.",
      });
      return;
    }

    const pcm = await this._resampleTo16kMono(decoded);
    if (this.isCancelled) return;

    this.onStatus({ phase: "loading", progress: 5, message: "Iniciando Whisper local…" });
    const worker = this.ensureWorker();
    worker.postMessage({ type: "transcribe", audio: pcm }, [pcm.buffer]);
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
