// Dedicated Web Worker for 100% local Whisper transcription via Transformers.js v3 + ONNX WASM.
// Only static read-only model weights are downloaded once into browser cache.
// User voice audio stays strictly inside browser RAM and is never uploaded anywhere.

import { pipeline, env } from "https://cdn.jsdelivr.net/npm/@huggingface/transformers@3";

env.allowLocalModels = false;
env.useBrowserCache = true;

const MODEL_ID = "Xenova/whisper-tiny";
let transcriberPromise = null;

async function getTranscriber() {
  if (!transcriberPromise) {
    postMessage({ status: "loading", progress: 0, message: "Preparando Whisper local…" });
    transcriberPromise = pipeline("automatic-speech-recognition", MODEL_ID, {
      device: "wasm",
      dtype: "q8",
      progress_callback: (info) => {
        if (info?.status === "progress" && typeof info.progress === "number") {
          postMessage({
            status: "loading",
            progress: Math.round(info.progress),
            message: `Baixando modelo local (${Math.round(info.progress)}%)…`,
          });
        } else if (info?.status === "ready") {
          postMessage({ status: "ready", progress: 100, message: "Modelo local pronto!" });
        }
      },
    }).catch((err) => {
      transcriberPromise = null;
      throw err;
    });
  }
  return transcriberPromise;
}

self.onmessage = async (event) => {
  const { type, audio } = event.data || {};
  if (type === "preload") {
    try {
      await getTranscriber();
      postMessage({ status: "ready", progress: 100, message: "Modelo local pronto!" });
    } catch (err) {
      postMessage({
        status: "error",
        message: `Não foi possível carregar o modelo local: ${err?.message || err}`,
      });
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
      postMessage({
        status: "error",
        message: `Falha ao transcrever localmente: ${err?.message || err}`,
      });
    }
  }
};
