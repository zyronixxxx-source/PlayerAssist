# Build and delivery

The GitHub Actions workflow builds the Minecraft 26.2 Fabric mod with Java 25 and uploads:
- the compiled mod JAR(s)
- the complete source archive `MOLEFIGHT-1.1.0-source.zip`

The source archive intentionally excludes Git history, Gradle caches, and generated build output.