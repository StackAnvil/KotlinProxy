# KotlinProxy

KotlinProxy is a standalone Minecraft proxy that lets players join servers on
different Minecraft versions. The current build supports Java Edition servers
through 26.3. This Kotlin rewrite of [ViaProxy](https://github.com/ViaVersion/ViaProxy) uses
[SpongePowered Mixin](https://github.com/SpongePowered/Mixin) for runtime patches.

## Features

- Connects clients and servers on different Minecraft versions
- Supports Java Edition, Bedrock Edition and legacy Classic servers
- Runs as a GUI, a CLI, or from a YAML configuration file
- Loads plugins from the `plugins` directory
- Works with servers in offline mode
- Ships a Java 8 compatible build

KotlinProxy is a protocol proxy. It does not modify the client or the server.
It applies its patches with the SpongePowered Mixin runtime from a child-first
class loader, so no `-javaagent` flag or launcher wrapper is required.

## Requirements

- Java 17 or newer to run the regular build
- Java 8 or newer to run the `+java8` build
- A writable working directory

## Usage

```text
java -jar KotlinProxy.jar
java -jar KotlinProxy.jar config <config file>
java -jar KotlinProxy.jar cli --help
```

For a local test, start a 26.3 server in offline mode on the loopback address.
Start the proxy with the following command and connect a 1.8 client to
`127.0.0.1:25568`. Keep both services local for this test.

```text
java -jar KotlinProxy.jar cli \
  --bind-address 127.0.0.1:25568 \
  --target-address 127.0.0.1:25565 \
  --target-version 26.3 \
  --auth-method NONE \
  --proxy-online-mode false
```

Set `target-version` to `Auto Detect (1.7+ servers)` to let the proxy detect the
server version.

## Plugins

Plugins are JAR files in the `plugins` folder. Each plugin contains a
`viaproxy.yml` with `name`, `author`, `version`, `main`, and optional `depends`.
Plugin classes can listen to the events in
`net.raphimc.viaproxy.plugins.events`.

Runtime patches use SpongePowered Mixin. A plugin that needs to patch proxy or
ViaVersion classes can ship a standard mixin configuration and register it from
its plugin entry point.

## Building

Run Gradle with JDK 25. The build uses Java 17 and Java 8 toolchains to test
both packages. Gradle can download missing toolchains on the first build.

```text
./gradlew build
```

The build produces `build/libs/KotlinProxy-<version>.jar` and
`build/libs/KotlinProxy-<version>+java8.jar`, a variant downgraded to Java 8
bytecode. Both variants apply the same mixins.

Run `./gradlew smokeJava17 smokeJava8` to repeat the package checks. Each
check starts the JAR in a temporary directory, loads a test plugin, exercises
packet handling and verifies that the proxy wrote its first configuration.

To build the image from the same files, run `docker build -t kotlinproxy .`
after a clean build. The image uses the regular JAR and Java 25. On the first
start, it writes `viaproxy.yml` to `/app/run` and exits. Mount a writable
directory there, edit the configuration and restart the container.

## Differences from ViaProxy

- All source files are Kotlin.
- Runtime patches are applied by the SpongePowered Mixin runtime instead of
  ClassTransform.
- The plugin loader uses plain URL class loaders. Plugins that relied on
  ClassTransform transformers must provide a Mixin configuration instead.

## License

KotlinProxy is licensed under the GNU General Public License v3.0. It is derived
from ViaProxy, copyright RK_01/RaphiMC and contributors.
