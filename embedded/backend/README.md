# Backend

This directory contains the Spring Boot application for the local backend.

## Production Deployment and Optimization

Running `./gradlew bootRun` is great for local development, but it carries overhead. When deploying to a resource-constrained environment (like a Raspberry Pi), it is highly recommended to build an executable JAR and use **Application Class-Data Sharing (AppCDS)** to significantly decrease the startup time and improve efficiency.

Follow these steps to optimize the launch process:

### 1. Build an Executable "Fat" JAR

Instead of running the application via Gradle, compile the application(from /embedded/backend) into a single executable JAR file.

```bash
./gradlew bootJar
```
This will create a `.jar` file in the `build/libs/` directory (e.g., `build/libs/localbackend-0.0.1-SNAPSHOT.jar`). You can now copy this JAR over to the target deployment device(or git clone the repo to the target device and run the build command there)

### 2. Create the AppCDS Archive (Training Run)

AppCDS (Application Class-Data Sharing) creates an archive of loaded classes so the JVM doesn't have to parse them on every startup, dramatically improving startup time.

Run the following command to perform a "training run". This will start the application, generate the archive file (`app.jsa`), and then immediately exit:

```bash
java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit-on-refresh=true -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar
```

You should see logs indicating a graceful shutdown immediately after startup. A new file named `app.jsa` will be generated in the current directory.

### 3. Run the Application using the Cached Archive

Now you can run the application normally, instructing the JVM to use the shared archive you just generated. This completely bypasses the Gradle overhead and utilizes the cached classes:

```bash
java -XX:SharedArchiveFile=app.jsa -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar
```

> **Note:** If running on a resource-constrained device like a Raspberry Pi, consider adding JVM flags to limit memory usage and use a more suitable Garbage Collector, such as:
> `java -Xms128m -Xmx256m -XX:+UseSerialGC -XX:SharedArchiveFile=app.jsa -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar`
