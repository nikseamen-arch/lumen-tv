# Lumen

Домашний экран для Android TV. Тёмный стеклянный док, hero-баннер на ~60% высоты, часы и фокус с пульта. Это не интерфейс Apple и не использует их названия, логотипы или картинки.

Пакет: `dev.lumen.tv`. minSdk 28, targetSdk 34, compileSdk 34. Kotlin, Jetpack Compose for TV, один Activity, без фрагментов.

Ключ подписи в репозитории не хранится. Для сборки на GitHub добавьте секрет `KEYSTORE_B64` (Settings → Secrets and variables → Actions): это файл `debug.keystore` в base64. Для локальной сборки положите `debug.keystore` в корень проекта.

## Пульт

- Влево / вправо / вниз — фокус по плиткам. Сфокусированная растёт, под ней имя.
- Вверх с первого ряда — баннер на весь экран. Влево / вправо листают кадры. Назад возвращает док.
- Подсказка на баннере: «Смахните вверх, чтобы перейти в полноэкранный режим».
- OK — запуск. Долгий OK — меню: Переместить, Скрыть, О приложении, Удалить.
- В режиме перестановки влево / вправо меняют соседей, OK сохраняет, Назад отменяет. Порядок пишется в DataStore.
- Долгий OK на «Настройки» открывает список скрытых приложений.
- Назад на главном экране лаунчер не закрывает.
- В доке три быстрых действия: Настройки, Wi-Fi, Источники сигнала (HDMI).
- Свой кадр баннера выбирается из полного экрана (Storage Access Framework, persistable URI).

Интерфейс русский (`values/strings.xml`). Английский — в `values-en`.

## Поставить с телефона, без компьютера

APK берётся из Actions → Artifacts.

1. Скачайте `lumen-debug.apk` на телефон.
2. Отправьте его на телевизор одним из способов:
   - приложение **Send Files to TV** (телефон и ТВ в одной Wi-Fi);
   - флешка: скопируйте APK и откройте её файловым менеджером на ТВ;
   - adb по Wi-Fi. На ТВ: Настройки → О телевизоре → семь нажатий на «Сборка», затем Параметры разработчика → Отладка по сети. На телефоне (Termux): `pkg install android-tools`, затем `adb connect IP:ПОРТ` и `adb install -r lumen-debug.apk`.
3. На ТВ разрешите установку из этого источника.
4. Назначьте главный экран:
   - нажмите Home и выберите **Lumen** → **Всегда**;
   - Google TV: Настройки → Приложения → Приложения по умолчанию → Главный экран;
   - Android TV: Настройки → Устройство → Дополнительно → Приложение главного экрана.
5. Вернуть прежний лаунчер: то же меню приложений по умолчанию.

## Сборка

Actions → **Build debug APK** → Artifacts → `lumen-tv-debug`.

Локально: JDK 17, Android SDK 34, `./gradlew :app:assembleDebug`.

## Дерево

```
lumen-tv/
  .github/workflows/build.yml
  .gitignore
  README.md
  build.gradle.kts
  settings.gradle.kts
  gradle.properties
  gradlew
  gradlew.bat
  gradle/libs.versions.toml
  gradle/wrapper/gradle-wrapper.jar
  gradle/wrapper/gradle-wrapper.properties
  app/build.gradle.kts
  app/proguard-rules.pro
  app/src/main/AndroidManifest.xml
  app/src/main/assets/heroes/{aurora,horizon,city,nebula}.jpg
  app/src/main/java/dev/lumen/tv/MainActivity.kt
  app/src/main/java/dev/lumen/tv/data/{App,Hero,Preferences}Repository.kt
  app/src/main/java/dev/lumen/tv/model/Models.kt
  app/src/main/java/dev/lumen/tv/ui/HomeScreen.kt
  app/src/main/java/dev/lumen/tv/ui/HomeViewModel.kt
  app/src/main/java/dev/lumen/tv/ui/theme/Theme.kt
  app/src/main/java/dev/lumen/tv/ui/components/{Tiles,Hero,Overlays,ClockCapsule}.kt
  app/src/main/java/dev/lumen/tv/util/{Images,SystemIntents,DockOrder}.kt
  app/src/main/res/font/inter.ttf
  app/src/main/res/drawable/{tv_banner.png,ic_*.xml}
  app/src/main/res/mipmap-anydpi/ic_launcher.xml
  app/src/main/res/values/{strings,colors,themes}.xml
  app/src/main/res/values-en/strings.xml
```

## Возможные проблемы

- **Мало приложений в списке.** На Android 11+ без `QUERY_ALL_PACKAGES` система прячет чужие пакеты. Разрешение уже в манифесте. В Play Store его могут отклонить; для установки APK вручную это нормально.
- **APK не ставится на телефон.** `android.software.leanback` стоит `required="true"`, так и заказано. Ставьте на телевизор или приставку. Если приставка не объявляет leanback и установка отклоняется, в манифесте поставьте `required="false"`.
- **Нет пункта «Источники» или Wi-Fi.** У Sony, Philips и Google TV эти экраны называются по-разному. Лаунчер пробует несколько intent и в конце открывает обычные настройки.
- **Размытие фона слабое.** На Android 9–11 (API 28–30) нет RenderEffect. Фон затемняется без блюра, фокус и док работают.
- **Серая или буквенная плитка.** У приложения нет TV-баннера и нормальной иконки. Берётся `loadBanner`, затем `loadIcon`, затем градиент с буквой.
- **Не удаляется.** Системные пакеты удалять нельзя, это ограничение прошивки.
- **Назад не уходит с Lumen.** Так и должно быть у домашнего экрана. Вернуть старый лаунчер: настройки приложений по умолчанию → главный экран.
- **Своя картинка пропала после перезагрузки.** Система могла сбросить persistable permission. Выберите изображение ещё раз из полного экрана баннера.
- **В первом ряду не больше 12 иконок.** Остальные остаются в нижних рядах.
- **Обновление APK не ставится.** Debug-сборка подписана отладочным ключом. Если подпись другая, сначала удалите старый Lumen.
- **GitHub Actions красный.** Откройте лог. Чаще всего не приняты лицензии SDK или нет `gradle/wrapper/gradle-wrapper.jar` в репозитории. Workflow уже ставит platform 34 и build-tools 34.0.0.
