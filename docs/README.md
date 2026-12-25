# Planner Web (PWA) — GitHub Pages

Versão web gratuita do **Planner** sincronizada em tempo real com o app Android via **Firebase Firestore + Login Google**, pronta para qualquer navegador, aba anônima ou conta Google (cada usuário acessa apenas seus próprios dados).

## Checklist de segurança e liberação pública

1. **Restringir a chave do app Web (Google Cloud Console)**
   - Em **APIs e serviços → Credenciais** no projeto **`gen-lang-client-0870761917`**, clique na **Browser key** do Firebase.
   - Em **Restrições de aplicativo**, selecione **Sites (referenciadores HTTP)** e adicione:
     - `https://orafacruz.github.io/*`
     - `https://gen-lang-client-0870761917.firebaseapp.com/*`
   - Salve.

2. **Liberar login para qualquer conta Google (Tela de permissão OAuth)**
   - No Google Cloud Console, abra **APIs e serviços → Tela de permissão OAuth** (ou **Google Auth Platform → Público-alvo**).
   - Se estiver em **Teste**, clique em **Publicar app** (Produção) ou adicione manualmente os e-mails de teste.

3. **Domínio autorizado no Firebase**
   - Em **Authentication → Settings → Authorized domains**, confirme que **`orafacruz.github.io`** está listado.

> **Banco compartilhado:** `ai-studio-android-planner-55d2e5bd-70b2-47eb-945c-19e75aa6d16b`. As regras do Firestore exigem **login Google verificado** e isolam cada usuário estritamente em `users/{uid}/...`.

## Documentação adicional
- [Regras de Elegibilidade, Meta Semanal, Streak e Bônus](./REGRAS_ROTINAS.md)
- [Testes e Revisão das Rotinas](./TESTES_ROTINAS.md)
