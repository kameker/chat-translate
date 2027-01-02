# Chat Translate

[Русский](../README.md) · [Download](https://github.com/kameker/chat-translate/releases/latest) · [Report an issue](https://github.com/kameker/chat-translate/issues)

Chat Translate is a client-side Fabric, Forge and NeoForge mod for Minecraft Java Edition. It replaces incoming chat messages in place and marks translations with **[T]**. Open chat and hover over the sender, marker or translated text to see the original.

![An English message from AlexBot translated into Russian, with the original shown on hover](chat-hover-end.png)

## Install

1. Choose your loader and Java version in the [download table](../README.md#скачать-chat-translate-181). Fabric also requires Fabric API.
2. Download the matching JAR from [Releases](https://github.com/kameker/chat-translate/releases/latest) and place it in your profile’s `mods` folder. Remove older copies. No server installation is needed.
3. **Forge 1.16.5** supports client-only English ↔ Russian OPUS-MT (~228 MB), translation choices and hover for your messages. It has no GGUF, WMT19, HTTP API, context or server relay. The following instructions apply to 1.19.2 and later.
4. On first launch the default Qwen3 4B model downloads about **2.5 GB**. The CurseForge build defaults to OPUS-MT (228 MB). Both builds include the llama.cpp libraries. GPU models require Windows x64 and a Vulkan-capable GPU.
5. Join a world and press **K** or type `/ct`. Settings follow your game language. Open **Chat** and click the language next to **Incoming** to search by name or code. Select an engine under **Models** and confirm with the bottom-right button. Once the model is ready, run `/ct test`.

## Translation options

| Engine | Languages | Runtime |
| --- | --- | --- |
| Qwen3 4B or Huihui Qwen3 4B | 30 targets | Local GPU via llama.cpp |
| Hy-MT2 1.8B Abliterated (1.13 GB) | 23 targets | Local GPU via llama.cpp |
| Translate Gemma 4 Sub E2B (3.18 GB) | 30 targets | Local GPU via llama.cpp |
| WMT19 or OPUS-MT | English ↔ Russian | Local CPU via ONNX Runtime |
| HTTP API | Provider dependent | Configurable endpoints |

All GPU models support separate instructions for incoming and outgoing messages and up to 20 previous chat messages. The default is five. Use `/ct clear` to clear the context.

Incoming translation defaults to Russian. **Outgoing translation is off by default.** Choose the target under **Outgoing** before enabling it with `/ct out on`. Press Enter and click a numbered translation in chat to send it. Only you see the suggestions. Hover over your own [T] message to see the original when the server echoes the translation unchanged. Use `/ct out off` to turn it off or `/ct off` to disable both directions.

Local models download from Hugging Face and run on your computer. There is no automatic fallback to an external API. In API mode, the configured service receives the text. Translating server messages may include private messages. Keep credentials out of endpoint URLs.

## Build

Run `./build-matrix.ps1` on Windows for all 12 builds in `build/multiloader/`. For a single NeoForge build, use JDK 21 and `./gradlew -Pmc=1.21.1 build`.

All rights reserved for Chat Translate. See [third-party notices and model sources](../README.md#лицензии).


## Translation choices and optional server support

Open **K → Send** to choose 1–5 suggestions (default 3), or 0 to send automatically. Escape cancels. Some phrases and APIs offer fewer distinct translations.

For original text on hover, install the same JAR on the matching server and on both clients. **Share original text** is off by default. Enabling it sends the original to compatible servers in this profile alongside the chosen translation. Recipients with the mod can hover to read it in ordinary player chat. Server filtering or formatting can prevent sharing. The original is supplied by the sender and is unsigned. Translation alone works without server installation.
