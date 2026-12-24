# TelaTraduz

Aplicativo Android nativo de tradução instantânea na tela (**Kotlin + Jetpack Compose Material 3 + Google ML Kit Offline**), criado como alternativa **gratuita, sem anúncios e focada em privacidade** ao *Tradutor de tela (EZ Screen Translator)*.

## Download rápido (Android)
Baixe a versão mais recente na aba **Releases**:
- **`TelaTraduz-arm64.apk`** *(50 MB)* — Recomendado para celulares Android modernos (`arm64-v8a`)
- **`TelaTraduz-armv7.apk`** *(41 MB)* — Celulares 32-bit mais antigos (`armeabi-v7a`)

> Para instalar: abra o `.apk` baixado, permita *Instalar apps desconhecidos* se solicitado, conceda **Sobrepor a outros apps** e toque em **ATIVAR**.

## Principais recursos
- **Bolha flutuante magnética** sobre qualquer app (`MediaProjection` compatível com Android 14/15/16).
  - **1 toque:** traduz a tela inteira instantaneamente.
  - **Segurar:** abre o menu rápido (**Tela Inteira**, **Selecionar Área**, **Mangá & HQ**, **Modo Chat**).
  - **Toque em um balão traduzido:** alterna entre original e traduzido. **Segurar:** copia o trecho.
- **Motor Anti-Sobreposição (`OverlayLayoutEngine`)** para quadrinhos, mangás verticais, jogos e lojas — agrupa falas em balões, resolve colisões e ajusta a fonte automaticamente com cor de fundo adaptativa.
- **Pré-processamento OCR para letras pequenas** (`1.35×–1.75×` + reforço de contraste) com suporte offline a **Latino, Japonês, Chinês e Coreano**.
- **3 motores liberados (sem paywall e sem anúncios):**
  1. **ML Kit Offline** (59+ idiomas no aparelho, 100% privado)
  2. **MyMemory Online** (101 idiomas, sem chave API)
  3. **IA Contextual** (OpenAI / Gemini compatível com sua própria chave API)
- **Trava de idioma de origem (`🔒`)** para impedir trocas automáticas indesejadas.
- **Texto & Voz** (microfone + TTS + comparação lado a lado entre motores), **Imagem & Câmera** (zoom 1x/2x/3x), **Gerenciador de Modelos Offline** e **Histórico Local com Favoritos**.
- **Modo Chat opcional** via `AccessibilityService` para preencher automaticamente o campo de mensagem com a tradução.

## Compilar do código-fonte
Requisitos: JDK 17+, Android SDK 35 e Gradle 8.8.

```bash
gradle testDebugUnitTest assembleDebug
```
