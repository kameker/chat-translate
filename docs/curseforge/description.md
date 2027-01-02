# Chat Translate

**Type in your language. Pick the reply that sounds like you.**

Type `Где находится деревня?` and press **Enter**. Chat Translate shows private, numbered options in the Minecraft chat. Click **Where’s the village?** to send it, or press **Esc** to cancel. The other options stay on your screen.

![Typing a question in Russian, choosing the second English translation and hovering over the sent message](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/choices.gif)

## Read the original with one hover

Incoming translations replace the original line and carry a turquoise **[T]**. Open chat and hover over the name, tag or text to read the original. You can also check what you typed after sending a translated reply.

![Alex asks a question in English. The same line changes to Russian and a tooltip shows the English text.](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/chat.gif)

## Start playing

1. Install the JAR that matches your Minecraft version and loader. **Fabric also requires Fabric API.** For translation alone, only your client needs the mod.
2. Press **K** or type `/ct`. In **Chat**, choose the language you want to read and the language you want to send. Turn on **Outgoing** to translate replies.
3. In **Models**, choose a translator and wait for it to be ready. Click **Save**, then try `/ct test` in a world.

| Loader | Minecraft versions |
| --- | --- |
| Fabric | 1.20.1, 1.21.1, 1.21.11, 26.3 |
| NeoForge | 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.11 |
| Forge | 1.16.5, 1.19.2, 1.20.1 |

**Forge 1.16.5** has a smaller, client-only menu. It uses OPUS-MT for English → Russian incoming chat and Russian → English replies. Press **K** or type `/ct` to toggle translation and set the number of choices. The model picker, API, context, original sharing and `/ct test` are available on the newer builds.

## Choose how replies are sent

Under **K → Send**, choose **1–5** suggestions. The default is **3**. The model may return fewer unique options. Set **0** for automatic sending without a preview.

**Share original text** is off by default. To use it, install matching builds on the server and both clients. When the sender enables sharing, the server receives the original alongside the chosen translation. Recipients with the mod can hover to read the sender’s original in regular player chat. Server filtering or formatting can prevent sharing. The original is supplied by the sender and is unsigned.

![Changing the number of translations from three to five and enabling optional original sharing](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/sending.gif)

## Pick a translator

| Option | Best for |
| --- | --- |
| OPUS-MT · CPU | English ↔ Russian with a small first download of about 228 MB |
| WMT19 · CPU | An alternative English ↔ Russian model |
| Qwen3 4B, Huihui Qwen3 4B, Translate Gemma 4 Sub E2B · GPU | Up to 30 target languages and instructions for game chat |
| Hy-MT2 1.8B Abliterated · GPU | 23 target languages with a download of about 1.13 GB |
| Custom GGUF · GPU | Adding a compatible local file via **+ GGUF** or drag and drop |
| HTTP API | Separate services for incoming and outgoing translation |

GPU translation requires **Windows x64 and Vulkan**. The native llama.cpp libraries are bundled. Removing a custom model from the list keeps its file on disk.

Use **Models** to check download progress, speed and time remaining. Pause, resume or cancel from the same screen.

![Downloading a model, pausing and resuming it in Minecraft](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/download.gif)

*This recording uses a local test server. Download speed varies by connection.*

## Keep names and coordinates intact

In **Context**, give your GPU model different instructions for reading and replying. Try *Keep player names, coordinates and item names unchanged.* Include **0–20** previous messages, or use `/ct clear` to clear the history.

![Selecting a model and switching between incoming and outgoing instructions](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/models.gif)

**Privacy.** After downloading the weights, local models translate on your computer. API mode sends text to the service you configure. Translating server messages can include private messages. You can leave both options off.

**Interface languages** include English, Russian, Spanish, German, Brazilian Portuguese and Simplified Chinese. Translation languages depend on your model.

![Browsing three pages of translation languages](https://raw.githubusercontent.com/kameker/chat-translate/main/docs/curseforge/languages.gif)

## По-русски

Откройте настройки через **K** или `/ct`. Включите **Исходящие**, напишите сообщение и нажмите **Enter**. Нажмите на понравившийся перевод в чате, чтобы отправить его. На вкладке **Отправка** можно выбрать до пяти вариантов или включить автоматическую отправку. Наведите курсор на строку **[T]**, чтобы увидеть оригинал.

[Source code](https://github.com/kameker/chat-translate) · [Report an issue](https://github.com/kameker/chat-translate/issues) · [Русское руководство](https://github.com/kameker/chat-translate/blob/main/docs/guide.ru.md)
