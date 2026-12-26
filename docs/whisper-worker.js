// Dedicated Web Worker for 100% local Whisper transcription via Transformers.js v3 + ONNX WASM.
// Only static read-only model weights are downloaded once into browser cache.
// User voice audio stays strictly inside browser RAM and is never uploaded anywhere.

const TRANSFORMERS_URL = "https://cdn.jsdelivr.net/npm/@huggingface/transformers@3.5.1";

const MODEL_SPECS = {
  base: {
    id: "onnx-community/whisper-base",
    label: "Whisper Base",
    sizeHint: "~75 MB",
  },
  small: {
    id: "onnx-community/whisper-small",
    label: "Whisper Small",
    sizeHint: "~240 MB",
  },
};

function resolveModelSpec(modelKey) {
  return modelKey === "small" ? MODEL_SPECS.small : MODEL_SPECS.base;
}

let transformersModule = null;
let transcriberPromise = null;
let loadedModelKey = null;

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

async function getTranscriber(modelKey) {
  const safeKey = modelKey === "small" ? "small" : "base";
  const spec = resolveModelSpec(safeKey);

  if (transcriberPromise && loadedModelKey !== safeKey) {
    const previous = transcriberPromise;
    transcriberPromise = null;
    loadedModelKey = null;
    previous
      .then((pipe) => pipe?.dispose?.())
      .catch(() => {});
  }

  if (!transcriberPromise) {
    loadedModelKey = safeKey;
    transcriberPromise = (async () => {
      const { pipeline } = await loadTransformers();
      postMessage({
        status: "loading",
        progress: 10,
        message: `Preparando ${spec.label} (${spec.sizeHint})…`,
      });
      return pipeline("automatic-speech-recognition", spec.id, {
        device: "wasm",
        dtype: "q8",
        progress_callback: (info) => {
          if (info?.status === "progress" && typeof info.progress === "number") {
            const pct = Math.round(info.progress);
            postMessage({
              status: "loading",
              progress: Math.max(10, Math.min(99, pct)),
              message: `Baixando ${spec.label} (${spec.sizeHint}) — ${pct}%…`,
            });
          } else if (info?.status === "ready") {
            postMessage({
              status: "ready",
              progress: 100,
              message: `${spec.label} pronto localmente!`,
            });
          }
        },
      });
    })().catch((err) => {
      transcriberPromise = null;
      loadedModelKey = null;
      throw err;
    });
  }
  return transcriberPromise;
}

function formatWorkerError(prefix, err) {
  const raw = String(err?.message || err || "erro desconhecido");
  const hint = /fetch|network|import|load|cors|wasm/i.test(raw)
    ? " Se o navegador tiver bloqueador/escudo ativo, libere o download único do modelo local."
    : "";
  return `${prefix}: ${raw}.${hint}`;
}

self.onmessage = async (event) => {
  const { type, audio, model } = event.data || {};
  const modelKey = model === "small" ? "small" : "base";
  const spec = resolveModelSpec(modelKey);

  if (type === "preload") {
    try {
      await getTranscriber(modelKey);
      postMessage({
        status: "ready",
        progress: 100,
        message: `${spec.label} pronto localmente!`,
      });
    } catch (err) {
      postMessage({
        status: "error",
        message: formatWorkerError(`Não foi possível carregar ${spec.label}`, err),
      });
    }
    return;
  }

  if (type === "transcribe" && audio) {
    try {
      const transcriber = await getTranscriber(modelKey);
      postMessage({
        status: "transcribing",
        message: `Transcrevendo localmente com ${spec.label}…`,
      });
      // Deterministic decoding + repetition guards cut down Whisper hallucinations in PT-BR.
      const result = await transcriber(audio, {
        language: "portuguese",
        task: "transcribe",
        chunk_length_s: 30,
        stride_length_s: 5,
        return_timestamps: false,
        temperature: 0,
        no_repeat_ngram_size: 3,
        repetition_penalty: 1.15,
        condition_on_previous_text: false,
      });
      const text = String(result?.text || "").trim();
      postMessage({ status: "complete", text });
    } catch (err) {
      postMessage({
        status: "error",
        message: formatWorkerError(`Falha ao transcrever com ${spec.label}`, err),
      });
    }
  }
};
