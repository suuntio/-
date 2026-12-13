# TCP Lobby Messenger

Курсовая работа по дисциплине «Разработка защищенных сетевых приложений», вариант 21. Сервер регистрирует и аутентифицирует пользователей, определяет список разрешённых лобби и доставляет сообщения по TCP/IP. Для клиента используется JavaFX.

## Скачать и подготовить проект

На странице репозитория выберите **Code → Download ZIP**. Распакуйте архив целиком и откройте терминал в папке, где лежат `gradlew.bat` и `build.gradle`.

Нужен **JDK 17** под архитектуру системы. Проверьте его командой `java -version`. Если терминал использует другую версию, укажите путь к JDK 17 в `JAVA_HOME` и откройте новый терминал. Первая сборка скачивает Gradle и библиотеки, поэтому потребуется интернет. Отдельно устанавливать Gradle и JavaFX не нужно.

## Windows x64

Соберите проект в PowerShell.

```powershell
.\gradlew.bat courseworkBuild
```

В одном PowerShell запустите сервер. Оставьте это окно открытым.

```powershell
.\launchers\windows-x64\start-server.cmd 127.0.0.1 5050
```

В другом PowerShell из той же папки запустите клиент. Для двух окон запустите эту команду в двух отдельных терминалах.

```powershell
.\launchers\windows-x64\start-client.cmd
```

## Linux x64

Для JavaFX нужна графическая сессия и системные библиотеки GTK 3.

```bash
bash ./gradlew courseworkBuild
```

Сервер в первом терминале.

```bash
bash ./launchers/linux-x64/start-server.sh 127.0.0.1 5050
```

Клиент во втором терминале. Для второго окна повторите команду в новом терминале.

```bash
bash ./launchers/linux-x64/start-client.sh
```

## macOS Intel и Apple Silicon

Команда `uname -m` показывает архитектуру терминала. Для Intel используйте `x86_64` и JDK 17 x64. Для Apple Silicon используйте нативный терминал `arm64` и JDK 17 ARM64.

Сборка для обеих архитектур.

```bash
bash ./gradlew courseworkBuild
```

На Intel запустите сервер и клиент в отдельных терминалах.

```bash
bash ./launchers/macos-x64/start-server.command 127.0.0.1 5050
bash ./launchers/macos-x64/start-client.command
```

На Apple Silicon запустите сервер и клиент в отдельных терминалах.

```bash
bash ./launchers/macos-aarch64/start-server.command 127.0.0.1 5050
bash ./launchers/macos-aarch64/start-client.command
```

На Linux и macOS запуск через `bash` работает и после распаковки ZIP, даже если распаковщик не сохранил права на выполнение скриптов.

## Проверить работу

Оставьте сервер запущенным. Откройте два клиента, укажите в каждом адрес `127.0.0.1` и порт `5050`, нажмите «Подключиться». Зарегистрируйте `alice` и `bob` с разными паролями длиной от шести символов. В обеих сессиях войдите в `general` и обменяйтесь сообщениями. При попытке Bob войти в `secret` сервер должен вернуть `ACCESS_DENIED`.

Если порт 5050 занят, укажите при запуске сервера другой свободный порт, например 5051, и введите его в обоих клиентах.

После сборки исполняемые JAR находятся в `build/libs/`, отчёт JUnit — в `build/reports/tests/test/index.html`, JavaDoc — в `build/docs/javadoc/index.html`. Сервер и клиент загружают параметры из `config/server.properties`.

Формат обмена и типы сообщений описаны в [документации протокола](docs/PROTOCOL.md).
