// Manages local microphone capture and hands 16kHz mono Float32Array buffers
// directly to the local Whisper Web Worker (zero external audio uploads).

export class LocalWhisperVoice {
  constructor({ onStatus, onText, onTimer }) {
    this.onStatus = onStatus || (() => {});
    this.onText = onText || (() => {});
    this.onTimer = onTimer || (() => {});
    this.worker = null;
    this.mediaRecorder = null;
    this.mediaStream = null;
    this.chunks = [];
    this.timerInterval = null;
    this.startedAt = 0;
    this.isRecording = false;
  }

  ensureWorker() {
    if (this.worker) return this.worker;
    this.worker = new Worker(new URL("./whisper-worker.js", import.meta.url), {
      type: "module",
    });
    this.worker.onmessage = (event) => {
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
        message: `Erro no worker de voz local: ${err?.message || "falha ao inicializar"}.`,
      });
    };
    return this.worker;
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

    try {
      // Lazy-initialize worker on first mic tap so initial app load stays light
      this.ensureWorker();
      this.mediaStream = await navigator.mediaDevices.getUserMedia({ audio: true });
      this.chunks = [];
      const mimeType = MediaRecorder.isTypeSupported("audio/webm;codecs=opus")
        ? "audio/webm;codecs=opus"
        : MediaRecorder.isTypeSupported("audio/webm")
          ? "audio/webm"
          : "";
      this.mediaRecorder = mimeType
        ? new MediaRecorder(this.mediaStream, { mimeType })
        : new MediaRecorder(this.mediaStream);

      this.mediaRecorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) this.chunks.push(ev.data);
      };
      this.mediaRecorder.onstop = () => {
        this._handleRecordingStopped().catch((err) => {
          this.onStatus({
            phase: "error",
            progress: 0,
            message: `Não foi possível processar o áudio local: ${err?.message || err}`,
          });
        });
      };

      this.mediaRecorder.start();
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
      this.mediaRecorder.stop();
    } catch {
      this._releaseStream();
    }
  }

  cancel() {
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
    this.onStatus({ phase: "idle", progress: 0, message: "" });
  }

  async _handleRecordingStopped() {
    const rawChunks = this.chunks.slice();
    this.chunks = [];
    this._releaseStream();

    if (!rawChunks.length) {
      this.onStatus({ phase: "idle", progress: 0, message: "" });
      return;
    }

    this.onStatus({ phase: "transcribing", progress: 0, message: "Preparando áudio local…" });
    const blob = new Blob(rawChunks, { type: rawChunks[0].type || "audio/webm" });
    const arrayBuffer = await blob.arrayBuffer();

    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    const audioCtx = new AudioCtx({ sampleRate: 16000 });
    try {
      const decoded = await audioCtx.decodeAudioData(arrayBuffer);
      // Mix down to mono Float32Array (Whisper requires 16kHz mono)
      const pcm =
        decoded.numberOfChannels > 1
          ? this._mixToMono(decoded)
          : new Float32Array(decoded.getChannelData(0));
      const worker = this.ensureWorker();
      worker.postMessage({ type: "transcribe", audio: pcm }, [pcm.buffer]);
    } finally {
      await audioCtx.close().catch(() => {});
    }
  }

  _mixToMono(audioBuffer) {
    const len = audioBuffer.length;
    const out = new Float32Array(len);
    const chCount = audioBuffer.numberOfChannels;
    for (let ch = 0; ch < chCount; ch++) {
      const data = audioBuffer.getChannelData(ch);
      for (let i = 0; i < len; i++) {
        out[i] += data[i] / chCount;
      }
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
    if (this.worker) {
      this.worker.terminate();
      this.worker = null;
    }
  }
}
