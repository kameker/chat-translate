# Chat Translate

[Русский](../README.md) · [Download](https://github.com/kameker/chat-translate/releases/latest) · [Report an issue](https://github.com/kameker/chat-translate/issues)

Chat Translate is a client-side NeoForge mod for Minecraft Java Edition. It replaces incoming chat messages in place and marks translations with **[T]**. Open chat and hover over the sender, marker or translated text to see the original.

![An English message from AlexBot translated into Russian, with the original shown on hover](chat-hover-end.png)

## Install

1. Install Java 21 and NeoForge for Minecraft **1.21.1, 1.21.4, 1.21.5, 1.21.8 or 1.21.11**.
2. Download the matching JAR from [Releases](https://github.com/kameker/chat-translate/releases/latest) and place it in your profile’s `mods` folder. Remove older copies. No server installation is needed.
3. On first launch the default Qwen3 4B model downloads about **2.5 GB**. It requires Windows x64 and a Vulkan-capable GPU.
4. Join a world and press **K** or type `/ct`. Settings are in Russian. Choose your incoming language under **Входящие** and your engine under **Переводчик**. Click **Сохранить** to save. Once the model is ready, run `/ct test`.

## Translation options

| Engine | Languages | Runtime |
| --- | --- | --- |
| Qwen3 4B or Huihui Qwen3 4B | 30 targets | Local GPU via llama.cpp |
| WMT19 or OPUS-MT | English ↔ Russian | Local CPU via ONNX Runtime |
| HTTP API | Provider dependent | Configurable endpoints |

Both Qwen models support separate instructions for incoming and outgoing messages and up to 20 previous chat messages. The default is five. Use `/ct clear` to clear the context.

Incoming translation defaults to Russian. **Outgoing translation is off by default.** Choose the target under **Исходящие** before enabling it with `/ct out on`. The mod will then send translated messages on your behalf. Use `/ct out off` to turn it off or `/ct off` to disable both directions.

Local models download from Hugging Face and run on your computer. There is no automatic fallback to an external API. In API mode, the configured service receives the text. Translating server messages may include private messages. Keep credentials out of endpoint URLs.

## Build

Use JDK 21 and the included Gradle Wrapper. Run `./gradlew -Pmc=1.21.1 build` for one version or `.\build-all.bat` on Windows for all five. Find the JARs in `build/libs/`.

All rights reserved for Chat Translate. See [third-party notices and model sources](../README.md#лицензии).
