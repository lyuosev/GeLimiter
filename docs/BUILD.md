# Сборка и проверка GeLimiter

## Готовый APK

В релизе 2.0.2 пакет называется `app.geelimiter`, код версии — `20002`. Минимальная версия Android — 8.0 (API 26), целевая — 11 (API 30).

| Что проверяем | SHA-256 |
| --- | --- |
| Файл GeLimiter-2.0.2.apk | `1c6ff4b91f6033e658aba2b9c9f66783ddae3bf6ec7eb573a97f18554962c65b` |
| Сертификат подписи APK | `af5624bd7e301e7d57a4f493b8a7f5856e97d6a7ee2c501056b03a3b52ddd8ca` |

В Linux скачайте из одного релиза APK и файл `SHA256SUMS.txt` в одну папку и выполните `sha256sum -c SHA256SUMS.txt`. В PowerShell используйте `Get-FileHash .\GeLimiter-2.0.2.apk -Algorithm SHA256`. Для проверки сертификата в Android SDK Build Tools есть команда `apksigner verify --print-certs GeLimiter-2.0.2.apk`.

## Локальная сборка

Откройте корневую папку проекта в Android Studio. Используйте JDK 17 и Android SDK Platform 35. В проект включены Gradle Wrapper 8.9 и Android Gradle Plugin 8.7.3. Для первого запуска Gradle нужен интернет, чтобы получить инструменты сборки и тестовую зависимость JUnit.

Linux и macOS

```sh
sh gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows PowerShell

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Отладочный файл появится в `app/build/outputs/apk/debug/app-debug.apk`. Ключ подписи опубликованного APK хранится отдельно. Своя сборка с другим ключом не обновит установленный релиз. Для разработки используйте эмулятор или отдельное устройство.

## Устройство приложения

| Файл | Назначение |
| --- | --- |
| [SpeedService.java](../app/src/main/java/app/geelimiter/SpeedService.java) | Получение скорости GPS раз в секунду, проверка свежести и точности, управление уведомлением. |
| [Threshold.java](../app/src/main/java/app/geelimiter/Threshold.java) | Независимая обработка порогов и повторных предупреждений. |
| [Options.java](../app/src/main/java/app/geelimiter/Options.java) | Сохранение параметров, сопоставление дисплеев после перезагрузки. |
| [Output.java](../app/src/main/java/app/geelimiter/Output.java) | Таймер показа, перенос окна между ГУ и проекцией. |
| [Signal.java](../app/src/main/java/app/geelimiter/Signal.java) | Аудиофокус и воспроизведение через канал навигационных подсказок. |
| [BootReceiver.java](../app/src/main/java/app/geelimiter/BootReceiver.java) | Условия запуска при загрузке и обновлении приложения. |
| [ThresholdTest.java](../app/src/test/java/app/geelimiter/ThresholdTest.java) | Регрессионные тесты порогов без Android-устройства. |

## Проверка на эмуляторе

1. Создайте эмулятор Android 11, установите APK и выдайте необходимые разрешения. В параметрах разработчика включите симуляцию дополнительного дисплея 800 × 480.
2. Выберите HUD и подтвердите тест на втором экране. Включите контроль и автозапуск.
3. На тестовом источнике GPS подайте скорости 75, 80, 120 и 150 км/ч, выдерживая каждую более пяти секунд. Убедитесь, что при остановке роста скорости сигнал не повторяется.
4. Удалите и создайте дополнительный дисплей заново. Проверьте, что при изменившемся номере экрана предупреждения возвращаются на проекцию.
5. Перезагрузите эмулятор. Не открывая приложение, повторите маршрут и проверьте первый знак.

Эмулятор позволяет проверить выбор Android-дисплея и запуск аудиоплеера. Видимость на лобовом стекле и маршрутизацию звука проверяйте отдельно на конкретном ГУ.
