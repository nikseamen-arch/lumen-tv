# Debug builds are not minified. Kept so release builds have a rules file.
-keep class dev.lumen.tv.** { *; }

# DataStore Preferences читает поля protobuf через рефлексию: R8 не должен их удалять.
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
# Читаемые имена в тексте ошибки на экране.
-dontobfuscate
