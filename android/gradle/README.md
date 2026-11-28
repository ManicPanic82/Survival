# Gradle wrapper

The wrapper JAR and launcher scripts are intentionally not included in this snapshot. Generate them from an installed Gradle 8.13 distribution in the android project root:

```powershell
gradle wrapper --gradle-version 8.13
```

Commit the resulting `gradlew`, `gradlew.bat`, and `gradle/wrapper/` files after verifying the wrapper distribution URL and checksum.
