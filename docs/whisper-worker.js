// Dedicated Web Worker for 100% local Whisper transcription via Transformers.js v3 + ONNX WASM.
// Only static read-only model weights are downloaded once into browser cache.
// User voice audio stays strictly inside browser RAM and is never uploaded anywhere.

const TRANSFORMERS_URL = "https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.5.1";
const MODEL_ID = "Xenova/whisper-tiny";

let transformersModule = null;
let transcriberPromise = null;

async function loadTransformers() {
  if (transformersModule) return transformersModule;
  postMessage({ status: "loading", progress: 5, message: "Carregando motor Whisper local…" });
  const mod = await import(TRANSFORMERS_URL);
  const { env } = mod;
  env.allowLocalModels = false;
  env.useBrowserCache = true;
  // Crucial on GitHub Pages / mobile browsers where crossOriginIsolated is false:
  // single-threaded WASM avoids hanging on SharedArrayBuffer.
  if (env.backends?.onnx?.wasm) {
    if (!self.crossOriginIsolated) {
      env.backends.onnx.wasm.numThreads = 1;
    }
    env.backends.onnx.wasm.proxy = false;
  }
  transformersModule = mod;
  return mod;
}

async function getTranscriber() {
  if (!transcriberPromise) {
    transcriberPromise = (async () => {
      const { pipeline } = await loadTransformers();
      postMessage({ status: "loading", progress: 10, message: "Preparando modelo local…" });
      return pipeline("automatic-speech-recognition", MODEL_ID, {
        device: "wasm",
        dtype: "q8",
        progress_callback: (info) => {
          if (info?.status === "progress" && typeof info.progress === "number") {
            postMessage({
              status: "loading",
              progress: Math.max(10, Math.round(info.progress)),
              message: `Baixando modelo local (${Math.round(info.progress)}%)…`,
            });
          } else if (info?.status === "ready") {
            postMessage({ status: "ready", progress: 100, message: "Modelo local pronto!" });
          }
        },
      });
    })().catch((err) => {
      transcriberPromise = null;
      throw err;
    });
  }
  return transcriberPromise;
}

function formatWorkerError(prefix, err) {
  const raw = String(err?.message || err || "erro desconhecido");
  const hint =
    /fetch|network|import|load|cors|wasm/i.test(raw)
      ? " Se o navegador tiver bloqueador/escudo ativo, libere o download único do modelo local."
      : "";
  return `${prefix}: ${raw}.${hint}`;
}

self.onmessage = async (event) => {
  const { type, audio } = event.data || {};
  if (type === "preload") {
    try {
      await getTranscriber();
      postMessage({ status: "ready", progress: 100, message: "Modelo local pronto!" });
    } catch (err) {
      postMessage({ status: "error", message: formatWorkerError("Não foi possível carregar o modelo local", err) });
    }
    return;
  }

  if (type === "transcribe" && audio) {
    try {
      const transcriber = await getTranscriber();
      postMessage({ status: "transcribing", message: "Transcrevendo localmente no aparelho…" });
      const result = await transcriber(audio, {
        language: "portuguese",
        task: "transcribe",
        chunk_length_s: 30,
        stride_length_s: 5,
        return_timestamps: false,
      });
      const text = String(result?.text || "").trim();
      postMessage({ status: "complete", text });
    } catch (err) {
      postMessage({ status: "error", message: formatWorkerError("Falha ao transcrever localmente", err) });
    }
  }
};
