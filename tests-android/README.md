# Проверки пульта на имитации Android 14

`RemoteTest.kt` запускает настоящий экран в Robolectric 4.14.1 и нажимает кнопки: «Домой», «Назад», часы, обои, настройки. Приставку и системную заставку это не заменяет. В обычную сборку тест не входит.

Чтобы запустить: скопировать файл в `app/src/test/java/dev/lumen/tv/`, добавить `testImplementation` для `org.robolectric:robolectric:4.14.1` и `junit:junit:4.13.2`, включить `testOptions.unitTests.isIncludeAndroidResources`, затем `gradlew :app:testReleaseUnitTest`.
