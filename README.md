# TCP Lobby Messenger

Курсовая работа по дисциплине «Разработка защищенных сетевых приложений», вариант 21. Сервер регистрирует и аутентифицирует пользователей, определяет список разрешённых лобби и доставляет сообщения по TCP/IP. Для клиента используется JavaFX.

## Сборка

Требуется JDK 17. Команды запускаются из корня проекта.

- Windows PowerShell — `.\gradlew.bat courseworkBuild`.
- Linux и macOS — `./gradlew courseworkBuild`.

Задача выполняет тесты JUnit и собирает серверный JAR, клиентские JAR для Windows x64, Linux x64, macOS Intel и macOS Apple Silicon и HTML JavaDoc. JAR находятся в `build/libs/`. Отчёт JUnit открывается из `build/reports/tests/test/index.html`, JavaDoc — из `build/docs/javadoc/index.html`.

## Локальный запуск

В Windows выполните `.\launchers\windows-x64\start-server.cmd 127.0.0.1 5050`, затем запустите `.\launchers\windows-x64\start-client.cmd` в двух отдельных терминалах. Для Linux и macOS выберите скрипты в `launchers/` для своей системы и архитектуры. Сервер и клиент загружают параметры из `config/server.properties`.

В обоих окнах укажите `127.0.0.1:5050`. Зарегистрируйте разных пользователей, например `alice` и `bob`, войдите в `general` и обменяйтесь сообщениями. При попытке Bob войти в `secret` сервер должен вернуть `ACCESS_DENIED`.

Формат обмена и типы сообщений описаны в [документации протокола](docs/PROTOCOL.md).
