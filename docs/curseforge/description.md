## Read the chat. Keep the original one hover away.

A teammate asks **“Where is the village?”** and the same line becomes **AlexBot [T]: Где находится деревня?** Open chat and hover over the name, the turquoise **[T]** or the translation to see exactly what they wrote.

![AlexBot's message is translated in place. Hover to reveal the original.](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/chat.gif)

**Client-side · NeoForge · Java 21**<br>
Minecraft **1.21.1 · 1.21.4 · 1.21.5 · 1.21.8 · 1.21.11**

## Get started

1. Put the **one JAR matching your Minecraft version** in your client’s `mods` folder. Other players and the server need no installation.
2. On a fresh profile, the CurseForge build downloads **OPUS-MT** (about 228 MB) from Hugging Face. Wait until it is ready, then type `/ct test` to try a message from AlexBot.
3. Press **K** or run `/ct` to open settings. The interface is in Russian. **Входящие** controls messages you read, **Исходящие** controls messages you send, and **Сохранить** saves changes.

Incoming messages translate into Russian by default. To reply in another language, pick a target under **Исходящие** and turn on outgoing translation. It starts off. Once enabled, the mod sends the translated text on your behalf. Commands and links pass through unchanged.

## Pick a translator

- **OPUS-MT** runs on the CPU and translates between English and Russian. A good starting point for a small download.
- **WMT19** handles the same two languages on the CPU. The initial download is about 2.35 GB, with about 602 MB of model data left after compression.
- **Qwen3 4B and Huihui Qwen3 4B** offer 30 target languages, including Ukrainian, Spanish, Japanese and Arabic. Each model takes about 2.5 GB. Quality varies by language.
- **HTTP API** lets you set separate incoming and outgoing endpoints, including a LibreTranslate-compatible server.

![All three pages of the language picker](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/languages.gif)

## Optional GPU setup for Qwen

Qwen requires **Windows x64, Vulkan and llama.cpp b13810**. Download `llama-b13810-bin-win-vulkan-x64.zip` from the [official llama.cpp release](https://github.com/ggml-org/llama.cpp/releases/tag/b13810). Extract the archive so the executable is at `%USERPROFILE%\ChatTranslate\llama-b13810\llama-server.exe`, alongside its DLLs. Select Qwen under **Переводчик** and save. The model weights download automatically.

**llama.cpp is an independent third-party program.** Install it only if you want to use Qwen. The CurseForge edition checks the required files against SHA-256 hashes and starts the local server on 127.0.0.1 for inference. The CPU models work without it.

Under **Контекст**, give Qwen separate instructions for incoming and outgoing messages. For example, ask it to keep player names and coordinates unchanged. Choose 0–20 previous messages for context. Five is the default. Use `/ct clear` to clear the history.

![Separate translation instructions and the chat history setting](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/context.png)

## Privacy and troubleshooting

After the initial downloads, local models translate on your computer. There is no automatic fallback to an external service. **Online translation is off by default.** If you choose API mode, your configured service receives the messages selected for translation. Enabling server messages can include private chat. Keep secrets out of endpoint URLs.

Use `/ct retry` after a failed download or `/ct off` to stop translation in both directions. The chat animation demonstrates a preset translation in a Minecraft 1.21.1 test world. Live wording and response times vary.

## По-русски

Откройте настройки клавишей **K** или командой `/ct`. Выберите языки для входящих и исходящих сообщений отдельно. Чтобы увидеть оригинал, откройте чат и наведите курсор на перевод. Проверить работу модели можно командой `/ct test`.

В сборке CurseForge по умолчанию используется **OPUS-MT** для английского и русского. Для 30 языков выберите одну из двух Qwen. Сначала установите llama.cpp по инструкции выше. Онлайн-перевод выключен по умолчанию. При его включении выбранный сервис получает текст сообщений.

**By kameker** · [Source code](https://github.com/kameker/chat-translate) · [Report an issue](https://github.com/kameker/chat-translate/issues)
