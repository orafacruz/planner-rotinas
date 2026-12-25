# Planner Web (PWA) — GitHub Pages

Esta pasta (`/docs`) publica a versão web gratuita do **Planner** sincronizada em tempo real com o app Android pelo **Firebase Firestore + Login Google** (nenhuma chave secreta fica salva neste repositório).

## Como ativar em 3 passos

1. **Criar o app Web no Firebase**
   - Acesse o projeto **`gen-lang-client-0870761917`** no Firebase Console.
   - Em **Configurações do projeto → Seus aplicativos**, clique em **`</>` (Web)**, registre o app (ex.: `planner-web`) e copie o bloco `firebaseConfig`.
   - Em **Authentication → Sign-in method**, confira se **Google** está ativado.
   - Em **Authentication → Settings → Authorized domains**, adicione o domínio do seu GitHub Pages: `SEU-USUARIO.github.io`.

2. **Ativar o GitHub Pages no repositório**
   - No GitHub, abra **Settings → Pages**.
   - Em **Build and deployment**, selecione **Deploy from a branch**.
   - Escolha a branch `main` e a pasta **`/docs`**, depois clique em **Save**.

3. **Abrir e instalar como app**
   - Abra o link gerado (`https://SEU-USUARIO.github.io/NOME-DO-REPO/`).
   - Cole o `firebaseConfig` na tela inicial (fica salvo só no seu navegador) e clique em **Entrar com Google** com a mesma conta usada no Android.
   - Para usar como aplicativo, clique em **Instalar** (Chrome/Edge no notebook) ou em **Adicionar à tela inicial** no celular.

> **Banco compartilhado:** tanto o app Android quanto esta versão Web usam automaticamente o mesmo banco Firestore `ai-studio-android-planner-55d2e5bd-70b2-47eb-945c-19e75aa6d16b`.
