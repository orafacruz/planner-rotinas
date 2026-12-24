#!/usr/bin/env bash
# Script de verificação e instalação do APK via ADB

set -e

APK_FILE="aplicativo.apk"

if [ ! -f "$APK_FILE" ]; then
    APK_FILE="planner.apk"
fi

if [ ! -f "$APK_FILE" ]; then
    echo "Erro: Nenhum arquivo APK encontrado na raiz."
    exit 1
fi

echo "=== 1. Verificando assinatura do APK ($APK_FILE) ==="
APKSIGNER_BIN=$(find /opt/android/sdk/build-tools /usr/local/android-sdk -name apksigner 2>/dev/null | head -n 1)

if [ -n "$APKSIGNER_BIN" ]; then
    "$APKSIGNER_BIN" verify --verbose "$APK_FILE"
else
    echo "apksigner não encontrado no PATH local, pulando verificação de assinatura."
fi

echo "=== 2. Instruções de Instalação via ADB ==="
echo "Execute o comando abaixo no seu terminal para instalar no dispositivo Android conectado:"
echo "  adb install -r -d -g $APK_FILE"
