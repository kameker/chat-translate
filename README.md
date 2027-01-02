<div align="center">

# Chat Translate

**Перевод входящих и исходящих сообщений в Minecraft Java Edition**

[Скачать мод](https://github.com/kameker/chat-translate/releases/latest) · [Руководство](docs/guide.ru.md) · [English](docs/README.en.md) · [Сообщить об ошибке](https://github.com/kameker/chat-translate/issues)

![NeoForge](https://img.shields.io/badge/NeoForge-1.21.x-EA7625?style=flat-square) ![Fabric](https://img.shields.io/badge/Fabric-4_versions-C8A86C?style=flat-square) ![Forge](https://img.shields.io/badge/Forge-3_versions-2673A6?style=flat-square) ![Client side](https://img.shields.io/badge/Сервер-опционально-238636?style=flat-square)

</div>

Chat Translate заменяет реплику переводом прямо в чате. Ник остаётся на месте, а бирюзовая метка **[T]** отмечает переведённый текст. Откройте чат и наведите курсор на любую часть строки, чтобы прочитать оригинал.

![В Minecraft 1.21.1 над переводом сообщения AlexBot виден английский оригинал](docs/chat-hover-end.png)

<details>
<summary>Посмотреть, как меняется строка чата</summary>

| Сообщение AlexBot | Перевод на русский |
| --- | --- |
| ![Исходная фраза](docs/chat-original.png) | ![Перевод на месте](docs/chat-translated.png) |

Снимки сделаны в тестовом клиенте Minecraft 1.21.1 с заранее заданной парой фраз. Проверить работу выбранного переводчика в игре можно командой **/ct test**.

</details>

## Установка

Выберите один JAR для вашей версии игры и загрузчика. Результаты локальной сборки 1.8.1 находятся в `build/multiloader/`. Для Fabric также установите Fabric API той же версии Minecraft.

| Загрузчик | Minecraft | Java для игры |
| --- | --- | --- |
| Forge | 1.16.5 | 8 |
| Forge | 1.19.2, 1.20.1 | 17 |
| NeoForge | 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.11 | 21 |
| Fabric | 1.20.1 | 17 |
| Fabric | 1.21.1, 1.21.11 | 21 |
| Fabric | 26.3 | 25 |

**Forge 1.16.5** использует отдельный клиентский интерфейс на Java 8. Входящие сообщения обычного чата переводятся с английского на русский, исходящие с русского на английский. Есть локальная модель OPUS-MT, выбор до пяти вариантов в чате, показ оригинала своего перевода, настройки по K или `/ct` и повтор загрузки через `/ct retry`. Конфигурация хранится в `config/chatranslate-116.properties`. В этой версии нет GGUF, WMT19, HTTP API, контекста и обмена оригиналами через сервер. Дальнейшее описание относится к версии 1.19.2 и новее.

> Для сборки **CurseForge** с суффиксом `-curseforge.jar` по умолчанию используется OPUS-MT (228 МБ). В обеих сборках библиотеки llama.cpp входят в JAR. Отдельная установка не нужна. Инструкция ниже относится к обычной сборке с GitHub.

1. Установите Java и загрузчик по таблице выше. Серверу мод для локального перевода не требуется.
2. Выберите **один** JAR из папки сборки или релиза и положите в папку `mods` игрового профиля. При обновлении удалите предыдущий JAR мода.
3. Запустите Minecraft. При первом запуске по умолчанию загружается **Qwen3 4B** (около **2,5 ГБ**). Для этой модели нужны **Windows x64 и Vulkan**.
4. В мире нажмите **K** или введите `/ct`. Выберите переводчик, настройте языки и нажмите **Сохранить**. Дождитесь готовности модели и выполните `/ct test`.

### Скачать Chat Translate 1.8.1

Нажмите на версию Minecraft в строке своего загрузчика.

| Загрузчик | Minecraft | Java |
|---|---|---|
| Fabric | [1.20.1](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-fabric-mc1.20.1.jar) | 17 |
| Fabric | [1.21.1](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-fabric-mc1.21.1.jar) | 21 |
| Fabric | [1.21.11](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-fabric-mc1.21.11.jar) | 21 |
| Fabric | [26.3](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-fabric-mc26.3.jar) | 25 |
| Forge | [1.16.5](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-forge-mc1.16.5.jar) | 8 |
| Forge | [1.19.2](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-forge-mc1.19.2.jar) | 17 |
| Forge | [1.20.1](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-forge-mc1.20.1.jar) | 17 |
| NeoForge | [1.21.1](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-neoforge-mc1.21.1.jar) | 21 |
| NeoForge | [1.21.4](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-neoforge-mc1.21.4.jar) | 21 |
| NeoForge | [1.21.5](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-neoforge-mc1.21.5.jar) | 21 |
| NeoForge | [1.21.8](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-neoforge-mc1.21.8.jar) | 21 |
| NeoForge | [1.21.11](https://github.com/kameker/chat-translate/releases/download/v1.8.1/chatranslate-1.8.1-neoforge-mc1.21.11.jar) | 21 |

![Выбор перевода в чате](docs/curseforge/choices.gif)

## Выбор переводчика

| Режим | Языки | Где работает | Первая загрузка |
| --- | --- | --- | --- |
| Qwen3 4B | 30 | Видеокарта, Vulkan | 2,5 ГБ |
| Huihui Qwen3 4B | 30 | Видеокарта, Vulkan | 2,5 ГБ |
| Hy-MT2 1.8B Abliterated | 23 | Видеокарта, Vulkan | 1,13 ГБ |
| Translate Gemma 4 Sub E2B | 30 | Видеокарта, Vulkan | 3,18 ГБ |
| WMT19 | Английский ↔ русский | Процессор | 602 МБ при наличии INT8 на GitHub, иначе 2,35 ГБ |
| OPUS-MT | Английский ↔ русский | Процессор | 228 МБ |
| HTTP API | Зависит от сервиса | Выбранный сервер | Без загрузки модели |

На вкладке **Чат** можно включить перевод в каждом направлении и найти язык по названию или коду. Для онлайн-перевода откройте **API**, нажмите **Включить API** и сохраните настройки.

На вкладке **Модели** выберите модель и нажмите **Скачать и запустить** или **Применить и запустить**, если файл уже на диске. Под списком видны прогресс, скорость и оставшееся время. Загрузку можно приостановить, продолжить или отменить. Чтобы подключить [свою модель](docs/guide.ru.md#свои-модели-gguf), нажмите **+ Своя GGUF** или перетащите файл в окно. Удаление из списка сохраняет файл на диске.

Для всех моделей GPU можно задать инструкции отдельно для входящих и исходящих сообщений. На вкладке **Контекст** выберите, сколько последних реплик учитывать при переводе. По умолчанию их пять. Значение **0** отключает историю и сохраняет инструкции.

<details>
<summary>Все 30 языков</summary>

Русский, английский, украинский, польский, немецкий, французский, испанский, итальянский, португальский, турецкий, китайский, японский, корейский, арабский, хинди, индонезийский, вьетнамский, тайский, персидский, иврит, нидерландский, шведский, финский, чешский, румынский, венгерский, болгарский, греческий, казахский и белорусский.

Качество зависит от языка и фразы. В тестах обеих Qwen встречались ошибки, в частности на казахском и белорусском.

</details>

## Управление

| Действие | Клавиша или команда |
| --- | --- |
| Открыть настройки | **K** или `/ct` |
| Проверить перевод на сообщении AlexBot | `/ct test` |
| Включить перевод входящих на русский | `/ct lang ru`, затем `/ct on` |
| Включить или отключить перевод своих сообщений | `/ct out on` или `/ct out off` |
| Очистить историю контекста | `/ct clear` |
| Повторить загрузку модели | `/ct retry` |
| Отключить перевод в обоих направлениях | `/ct off` |

**Исходящий перевод выключен по умолчанию.** После включения нажмите Enter и кликните по нужной строке перевода прямо в чате. В **K → Отправка** задайте от 1 до 5 вариантов (по умолчанию 3) или 0 для автоматической отправки. Escape отменяет отправку. В обычном чате наведите на своё сообщение с **[T]**, чтобы увидеть оригинал. Вернуть введённую фразу можно стрелкой вверх в чате.

**Оригиналы от других игроков.** Установите тот же JAR на сервер и на оба клиента с той же версией Minecraft и тем же загрузчиком. У отправителя включите **K → Отправка → Делиться оригиналом**. По умолчанию функция выключена. Сервер получает оригинал вместе с выбранным переводом, а получатели с модом видят исходный текст при наведении в обычном чате. Для работы переводчика без обмена оригиналами достаточно клиентской установки.

## Приватность

Локальные модели загружаются с Hugging Face и проверяются по SHA-256. После загрузки они переводят на компьютере игрока. Мод вызывает встроенную `llama.dll` через JNA в процессе Minecraft. При ошибке автоматического переключения на внешний сервис нет.

В режиме API текст получает выбранный сервис. Входящим и исходящим сообщениям можно назначить разные адреса. Если включить перевод системных строк, сервис может получить личную переписку. Адреса хранятся открытым текстом в `config/chatranslate.properties`. Не включайте в них секретные ключи.

[Настройка API, параметры моделей и решение проблем](docs/guide.ru.md)

## Сборка из исходников

В Windows команда `.\build-matrix.ps1` собирает 12 JAR и проверяет метаданные, версии классов, локализации и встроенные библиотеки. В `build/multiloader/` имя каждого JAR содержит загрузчик и версию игры. Веса моделей в JAR не входят.

Для полной сборки укажите пути к JDK в переменных `JAVA_HOME_8`, `JAVA_HOME_17`, `JAVA_HOME_21` и `JAVA_HOME_25`. Скрипт также ищет их в `.local-ml/java8`, `.local-ml/java17`, `.local-ml/jdk` и `.local-ml/java25`. Для NeoForge нужен JDK 21, для Fabric дополнительно JDK 25, для Forge дополнительно JDK 17 и для 1.16.5 JDK 8. Проекты используют отдельные версии Gradle для совместимости плагинов.

```powershell
.\build-matrix.ps1
.\build-matrix.ps1 -Loader fabric -Minecraft 1.21.1
.\build-matrix.ps1 -Loader forge
.\build-matrix.ps1 -VerifyOnly
```

Если основной Maven-репозиторий Forge недоступен, адрес зеркала можно передать параметром `-ForgeMirror` или переменной `FORGE_MAVEN`. Отдельные инструменты Forge могут запрашивать файлы напрямую у разработчиков.

### Отдельная сборка NeoForge

Понадобится JDK 21. Gradle Wrapper загружает зависимости автоматически, включая ONNX Runtime и сборку llama.cpp для Windows. Для этих двух архивов сборка проверяет SHA-256. Веса моделей скачиваются отдельно при запуске мода.

```powershell
# Все пять версий в Windows
.\build-all.bat

# Все пять версий для CurseForge с OPUS-MT по умолчанию
.\build-all.bat -Pcurseforge

# Одна версия с запуском тестов
.\gradlew.bat "-Pmc=1.21.8" build

# Прогон всех шести встроенных моделей на Windows x64 с Vulkan.
# Недостающие веса будут скачаны. Результаты попадут в build/chat-tests.
.\gradlew.bat -Pcurseforge chatModelCheck "-PchatModel=all" "-PchatFile=src/test/resources/chat-smoke.txt"
```

В Linux и macOS используйте `./gradlew -Pmc=1.21.8 build`. Без параметра `mc` собирается Minecraft 1.21.1. Готовые файлы находятся в `build/libs/`.

## Лицензии

Для кода Chat Translate сохранены все права. У сторонних компонентов свои условия использования.

[llama.cpp](src/main/resources/LLAMA-LICENSE.txt) · [ONNX Runtime](src/main/resources/ONNX-LICENSE.txt) · [WMT19](src/main/resources/wmt/NOTICE.txt) · [Источники моделей](docs/guide.ru.md)
