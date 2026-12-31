# Lumen

Домашний экран (лаунчер) для Android TV. Пакет `dev.lumen.tv`, minSdk 28, targetSdk 34, Kotlin, Compose for TV.

- Описание и управление с пульта: README.md.
- Сборка: GitHub Actions, `.github/workflows/build.yml`.
- Подпись: секрет `KEYSTORE_B64`. SHA-256 сертификата начинается с 02:15:6C:5B.
- Локальные проверки `*Check.kt` запускаются в сборке; вид и пульт проверяются на приставке.
