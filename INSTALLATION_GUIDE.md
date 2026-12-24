# Guia de Instalação e Solução de Erros de Pacote (APK)

## 📁 Qual arquivo baixar no File Explorer?
Você pode baixar qualquer um dos seguintes arquivos no painel de arquivos (todos são idênticos e contêm o aplicativo completo e assinado):
- **`aplicativo.apk`** (na raiz do projeto - Recomendado)
- **`planner.apk`** (na raiz do projeto)
- **`outputs/apk/release/app-release-signed.apk`**

---

## 🛠️ Diagnóstico do "Erro ao analisar o pacote" (Parse Error)

Se o seu dispositivo Android exibe a mensagem *"Erro ao analisar o pacote"* ou *"O pacote parece estar corrompido"*, siga os passos abaixo para resolver:

### 1. Conflito com Versão Anterior Instalada (Causa Mais Comum)
Se você instalou uma versão prévia do aplicativo no seu celular (por exemplo, via preview ou download anterior), o Android recusa a instalação caso as chaves de assinatura do APK tenham mudado.
- **Solução:** **Desinstale completamente a versão antiga do aplicativo** no seu celular antes de instalar o novo arquivo `aplicativo.apk`.

### 2. Flag `testOnly` Desativada
Configuramos `android.injected.testOnly=false` no arquivo `gradle.properties` para garantir que o instalador do Android trate o APK como um aplicativo instalável de produção, sem exigências de sinalização de teste do ecossistema de desenvolvimento.

### 3. Verificação da Integridade da Assinatura (V2 e V3)
O aplicativo foi configurado para suporte completo às assinaturas **v1, v2, v3 e v4** da Google Play / Android Package Installer.

Para verificar a validade e integridade do APK no terminal, utilize o comando `apksigner`:
```bash
$ANDROID_SDK_ROOT/build-tools/36.0.0/apksigner verify --verbose aplicativo.apk
```
*Saída esperada:*
```text
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): true
Number of signers: 1
```

### 4. Regras de Otimização R8 / ProGuard
Atualizamos o arquivo `app/proguard-rules.pro` garantindo que as classes essenciais do **Room Database**, **Retrofit**, **Moshi**, **OkHttp** e **Coroutines** permaneçam preservadas e sem exceções de runtime em modo de produção.

---

## 📱 Como instalar o APK via ADB (Comando Recomendado)

Se estiver utilizando o Android Debug Bridge (ADB) conectado via cabo USB ou Wi-Fi:

```bash
# Permite sobrescrever (-r), permitir downgrade se necessário (-d) e conceder permissões (-g)
adb install -r -d -g aplicativo.apk
```

Se houver conflito persistente de chave de assinatura, force a desinstalação prévia:
```bash
adb uninstall com.aistudio.planner.jkvmzl
adb install -g aplicativo.apk
```
